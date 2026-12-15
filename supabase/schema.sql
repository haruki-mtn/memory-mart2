-- =====================================================================
-- MemoryMart2 : Supabase スキーマ
-- 使い方: Supabase ダッシュボード > SQL Editor > New query に全文を貼り付けて Run
-- 何度実行しても壊れないように書いてあります（再実行OK）
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. 設定テーブル（アプリを作り直さずに値を変えられる）
-- ---------------------------------------------------------------------
create table if not exists public.app_settings (
  key         text primary key,
  value       jsonb not null,
  description text
);

insert into public.app_settings (key, value, description) values
  ('report_threshold',   '3',  'この件数の通報で自動的に非表示にする'),
  ('max_posts_per_user', '5',  '1人あたりの最大投稿数'),
  ('audio_max_seconds',  '60', '音声の最大秒数（アプリ側の録音上限）'),
  ('max_extra_images',   '4',  '表紙以外の追加画像の最大枚数')
on conflict (key) do nothing;

alter table public.app_settings enable row level security;
drop policy if exists app_settings_select on public.app_settings;
create policy app_settings_select on public.app_settings
  for select to anon, authenticated using (true);

create or replace function public.get_setting_int(p_key text, p_default int)
returns int
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce(
    (select (value #>> '{}')::int from public.app_settings where key = p_key),
    p_default
  );
$$;

-- ---------------------------------------------------------------------
-- 1. テーブル
-- ---------------------------------------------------------------------
create table if not exists public.profiles (
  id         uuid primary key references auth.users (id) on delete cascade,
  nickname   text not null check (char_length(btrim(nickname)) between 1 and 20),
  created_at timestamptz not null default now()
);

create table if not exists public.memories (
  id                 uuid primary key default gen_random_uuid(),
  author_id          uuid not null references public.profiles (id) on delete cascade,
  title              text not null check (char_length(btrim(title)) between 1 and 40),
  body               text not null default '' check (char_length(body) <= 1000),
  category           text not null default 'その他' check (char_length(category) <= 12),
  tags               text[] not null default '{}' check (cardinality(tags) <= 5),
  memory_year        int check (memory_year between 1900 and 2100),
  place              text check (char_length(place) <= 40),
  cover_path         text,
  cover_thumb_path   text,
  audio_path         text,
  audio_duration_ms  int check (audio_duration_ms between 0 and 61000),
  pickup_count       int not null default 0,
  report_count       int not null default 0,
  is_hidden          boolean not null default false,
  moderation_status  text not null default 'normal'
                     check (moderation_status in ('normal', 'approved')),
  created_at         timestamptz not null default now(),
  updated_at         timestamptz not null default now()
);

create table if not exists public.memory_images (
  id         uuid primary key default gen_random_uuid(),
  memory_id  uuid not null references public.memories (id) on delete cascade,
  path       text not null,
  position   smallint not null check (position between 0 and 3),
  created_at timestamptz not null default now(),
  unique (memory_id, position)
);

create table if not exists public.pickups (
  memory_id  uuid not null references public.memories (id) on delete cascade,
  user_id    uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (memory_id, user_id)
);

create table if not exists public.reports (
  id          uuid primary key default gen_random_uuid(),
  memory_id   uuid not null references public.memories (id) on delete cascade,
  reporter_id uuid references public.profiles (id) on delete set null,
  reason      text not null default 'other'
              check (reason in ('inappropriate', 'privacy', 'spam', 'other')),
  detail      text check (char_length(detail) <= 200),
  created_at  timestamptz not null default now(),
  unique (memory_id, reporter_id)
);

create index if not exists memories_created_idx
  on public.memories (created_at desc) where not is_hidden;
create index if not exists memories_popular_idx
  on public.memories (pickup_count desc, created_at desc) where not is_hidden;
create index if not exists memories_author_idx on public.memories (author_id);
create index if not exists pickups_user_idx on public.pickups (user_id, created_at desc);
create index if not exists reports_memory_idx on public.reports (memory_id);

-- ---------------------------------------------------------------------
-- 2. トリガー
-- ---------------------------------------------------------------------
-- 2-1. 更新日時（内容を編集したときだけ）
create or replace function public.touch_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

drop trigger if exists trg_memories_touch on public.memories;
create trigger trg_memories_touch
  before update of title, body, category, tags, memory_year, place,
                   cover_path, cover_thumb_path, audio_path, audio_duration_ms
  on public.memories
  for each row execute function public.touch_updated_at();

-- 2-2. 1人あたりの投稿数の上限
create or replace function public.enforce_post_limit()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_limit int := public.get_setting_int('max_posts_per_user', 5);
  v_count int;
begin
  select count(*) into v_count from public.memories where author_id = new.author_id;
  if v_count >= v_limit then
    raise exception 'POST_LIMIT_REACHED';
  end if;
  return new;
end;
$$;

drop trigger if exists trg_memories_post_limit on public.memories;
create trigger trg_memories_post_limit
  before insert on public.memories
  for each row execute function public.enforce_post_limit();

-- 2-3. 「手に取った」人数の集計（追加・削除どちらでも合わせる）
create or replace function public.sync_pickup_count()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if tg_op = 'INSERT' then
    update public.memories set pickup_count = pickup_count + 1 where id = new.memory_id;
  elsif tg_op = 'DELETE' then
    update public.memories set pickup_count = greatest(pickup_count - 1, 0) where id = old.memory_id;
  end if;
  return null;
end;
$$;

drop trigger if exists trg_pickups_count on public.pickups;
create trigger trg_pickups_count
  after insert or delete on public.pickups
  for each row execute function public.sync_pickup_count();

-- ---------------------------------------------------------------------
-- 3. RPC（サーバー側の処理）
-- ---------------------------------------------------------------------
-- 3-1. 手に取る（1人1記憶1回・冪等）
create or replace function public.pick_up_memory(p_memory_id uuid)
returns int
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid    uuid := auth.uid();
  v_author uuid;
  v_hidden boolean;
  v_count  int;
begin
  if v_uid is null then
    raise exception 'NOT_AUTHENTICATED';
  end if;

  select author_id, is_hidden into v_author, v_hidden
  from public.memories where id = p_memory_id;

  if not found or v_hidden then
    raise exception 'MEMORY_NOT_FOUND';
  end if;
  if v_author = v_uid then
    raise exception 'CANNOT_PICK_OWN';
  end if;

  insert into public.pickups (memory_id, user_id)
  values (p_memory_id, v_uid)
  on conflict do nothing;

  select pickup_count into v_count from public.memories where id = p_memory_id;
  return v_count;
end;
$$;

-- 3-2. 通報（1人1記憶1回、しきい値で自動非表示）
create or replace function public.report_memory(
  p_memory_id uuid,
  p_reason    text default 'other',
  p_detail    text default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid       uuid := auth.uid();
  v_author    uuid;
  v_threshold int  := public.get_setting_int('report_threshold', 3);
  v_inserted  int;
begin
  if v_uid is null then
    raise exception 'NOT_AUTHENTICATED';
  end if;

  select author_id into v_author from public.memories where id = p_memory_id;
  if not found then
    raise exception 'MEMORY_NOT_FOUND';
  end if;
  if v_author = v_uid then
    raise exception 'CANNOT_REPORT_OWN';
  end if;

  insert into public.reports (memory_id, reporter_id, reason, detail)
  values (
    p_memory_id,
    v_uid,
    case when p_reason in ('inappropriate', 'privacy', 'spam', 'other') then p_reason else 'other' end,
    left(p_detail, 200)
  )
  on conflict (memory_id, reporter_id) do nothing;

  get diagnostics v_inserted = row_count;
  if v_inserted = 0 then
    raise exception 'ALREADY_REPORTED';
  end if;

  update public.memories
     set report_count = report_count + 1
   where id = p_memory_id;

  -- 管理者が「問題なし」と承認済み(approved)の記憶は、再び自動で隠さない
  update public.memories
     set is_hidden = true
   where id = p_memory_id
     and moderation_status <> 'approved'
     and report_count >= v_threshold;
end;
$$;

-- 3-3. アカウント削除（投稿・手に取った記録も連動して消える）
--      ストレージのファイルはアプリ側で先に削除する
create or replace function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then
    raise exception 'NOT_AUTHENTICATED';
  end if;
  delete from auth.users where id = auth.uid();
end;
$$;

-- ---------------------------------------------------------------------
-- 4. 権限（RLS＋列単位の権限）
-- ---------------------------------------------------------------------
alter table public.profiles      enable row level security;
alter table public.memories      enable row level security;
alter table public.memory_images enable row level security;
alter table public.pickups       enable row level security;
alter table public.reports       enable row level security;  -- ポリシーなし = クライアントから直接は触れない

-- いったん全部外してから、必要なものだけ付与する
revoke all on public.profiles, public.memories, public.memory_images,
              public.pickups, public.reports from anon, authenticated;
revoke all on public.app_settings from anon, authenticated;
grant select on public.app_settings to anon, authenticated;

-- profiles
grant select on public.profiles to authenticated;
grant insert (id, nickname) on public.profiles to authenticated;
grant update (nickname) on public.profiles to authenticated;

drop policy if exists profiles_select on public.profiles;
create policy profiles_select on public.profiles
  for select to authenticated using (true);
drop policy if exists profiles_insert on public.profiles;
create policy profiles_insert on public.profiles
  for insert to authenticated with check (id = auth.uid());
drop policy if exists profiles_update on public.profiles;
create policy profiles_update on public.profiles
  for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

-- memories（カウンタ・非表示フラグはクライアントから書けない）
grant select, delete on public.memories to authenticated;
grant insert (id, author_id, title, body, category, tags, memory_year, place,
              cover_path, cover_thumb_path, audio_path, audio_duration_ms)
  on public.memories to authenticated;
grant update (title, body, category, tags, memory_year, place,
              cover_path, cover_thumb_path, audio_path, audio_duration_ms)
  on public.memories to authenticated;

drop policy if exists memories_select on public.memories;
create policy memories_select on public.memories
  for select to authenticated
  using (not is_hidden or author_id = auth.uid());
drop policy if exists memories_insert on public.memories;
create policy memories_insert on public.memories
  for insert to authenticated with check (author_id = auth.uid());
drop policy if exists memories_update on public.memories;
create policy memories_update on public.memories
  for update to authenticated
  using (author_id = auth.uid()) with check (author_id = auth.uid());
drop policy if exists memories_delete on public.memories;
create policy memories_delete on public.memories
  for delete to authenticated using (author_id = auth.uid());

-- memory_images
grant select, delete on public.memory_images to authenticated;
grant insert (id, memory_id, path, position) on public.memory_images to authenticated;

drop policy if exists memory_images_select on public.memory_images;
create policy memory_images_select on public.memory_images
  for select to authenticated
  using (exists (select 1 from public.memories m where m.id = memory_id));
drop policy if exists memory_images_insert on public.memory_images;
create policy memory_images_insert on public.memory_images
  for insert to authenticated
  with check (exists (select 1 from public.memories m
                      where m.id = memory_id and m.author_id = auth.uid()));
drop policy if exists memory_images_delete on public.memory_images;
create policy memory_images_delete on public.memory_images
  for delete to authenticated
  using (exists (select 1 from public.memories m
                 where m.id = memory_id and m.author_id = auth.uid()));

-- pickups（追加はRPC経由のみ。自分の分の閲覧と「棚に戻す」だけ直接可）
grant select, delete on public.pickups to authenticated;

drop policy if exists pickups_select on public.pickups;
create policy pickups_select on public.pickups
  for select to authenticated using (user_id = auth.uid());
drop policy if exists pickups_delete on public.pickups;
create policy pickups_delete on public.pickups
  for delete to authenticated using (user_id = auth.uid());

-- RPCの実行権限（ログイン済みユーザーのみ）
revoke execute on function public.pick_up_memory(uuid) from public, anon;
revoke execute on function public.report_memory(uuid, text, text) from public, anon;
revoke execute on function public.delete_my_account() from public, anon;
revoke execute on function public.get_setting_int(text, int) from public, anon, authenticated;
grant execute on function public.pick_up_memory(uuid) to authenticated;
grant execute on function public.report_memory(uuid, text, text) to authenticated;
grant execute on function public.delete_my_account() to authenticated;

-- ---------------------------------------------------------------------
-- 5. Storage（公開バケット `memories`）
--    パス規約: {uid}/{memoryId}/cover.webp, thumb.webp, img_1..4.webp, audio.m4a
-- ---------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'memories', 'memories', true, 2097152,
  array['image/webp', 'image/jpeg', 'audio/mp4', 'audio/aac', 'audio/x-m4a']
)
on conflict (id) do update
  set public = excluded.public,
      file_size_limit = excluded.file_size_limit,
      allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists memories_objects_insert on storage.objects;
create policy memories_objects_insert on storage.objects
  for insert to authenticated
  with check (bucket_id = 'memories'
              and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists memories_objects_select_own on storage.objects;
create policy memories_objects_select_own on storage.objects
  for select to authenticated
  using (bucket_id = 'memories'
         and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists memories_objects_delete on storage.objects;
create policy memories_objects_delete on storage.objects
  for delete to authenticated
  using (bucket_id = 'memories'
         and (storage.foldername(name))[1] = auth.uid()::text);

-- ---------------------------------------------------------------------
-- 管理者メモ（SQL Editorで必要なときに1行ずつ実行。ダッシュボードはRLSを無視して操作できる）
--
--  非表示中の記憶を確認:
--    select id, title, report_count, author_id from public.memories where is_hidden;
--  通報の内容を確認:
--    select reason, detail, created_at from public.reports where memory_id = '<memory_id>';
--  問題なし → 再表示（以後は自動で隠さない）:
--    update public.memories set is_hidden = false, moderation_status = 'approved' where id = '<memory_id>';
--  問題あり → 削除（画像・音声は Storage 画面で {author_id}/{memory_id} フォルダを削除）:
--    delete from public.memories where id = '<memory_id>';
--  しきい値などの変更（アプリの作り直しは不要）:
--    update public.app_settings set value = '5' where key = 'report_threshold';
-- ---------------------------------------------------------------------