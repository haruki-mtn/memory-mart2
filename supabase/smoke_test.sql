-- schema.sql 適用後、テスト用プロジェクトの SQL Editor で全体を一括実行する。
-- ランダムな UUID で作る 4 ユーザーだけを操作。最後に全変更を破棄する。
begin;
select set_config('mm.author',gen_random_uuid()::text,true),
       set_config('mm.reader',gen_random_uuid()::text,true),
       set_config('mm.third',gen_random_uuid()::text,true),
       set_config('mm.fourth',gen_random_uuid()::text,true),
       set_config('mm.book',gen_random_uuid()::text,true);
insert into auth.users(id,is_anonymous,aud,role,created_at,updated_at)
  select current_setting('mm.'||label)::uuid,true,'authenticated','authenticated',now(),now()
  from unnest(array['author','reader','third','fourth']) as names(label);
set local role authenticated;
do $$
declare
  u uuid := current_setting('mm.author')::uuid;
  m uuid := current_setting('mm.book')::uuid;
  label text;
  reader uuid;
  n integer;
begin
  perform set_config('request.jwt.claim.sub',u::text,true);
  insert into public.profiles(id,nickname) values(u,'作者');
  if (select count(*) from public.app_settings
      where key in ('max_posts_per_user','max_extra_images','audio_max_seconds','report_threshold'))<>4
    then raise exception 'settings missing'; end if;
  if (select value from public.app_settings where key='report_threshold') <> '3'::jsonb
    then raise exception 'run this test with report_threshold=3'; end if;
  insert into public.memories(id,author_id,title,category,tags,place,memory_year,cover_thumb_path)
    values(m,u,'初夏','旅',array['春','夏','秋','冬',m::text||'%,()'],'湖畔',1900,u::text||'/'||m::text||'/thumb.webp');
  insert into public.memory_images(memory_id,position,path)
    select m,i,u::text||'/'||m::text||'/img_'||(i+1)::text||'.webp' from generate_series(0,3) i;
  update public.memories set place='浜辺',memory_year=2100 where id=m;
  if not exists(select from public.memories where id=m and place='浜辺' and category='旅'
       and to_jsonb(tags)->>4 ilike '%'||m::text||'\%\,\(\)%')
    then raise exception 'place or tag search failed'; end if;
  begin
    perform public.pick_up_memory(m);
    raise exception 'self pickup accepted';
  exception when raise_exception then
    if sqlerrm <> 'CANNOT_PICK_OWN' then raise; end if;
  end;
  begin
    update public.memories set pickup_count=900 where id=m;
    raise exception 'client wrote protected column';
  exception when insufficient_privilege then null;
  end;
  begin
    perform public.report_memory(m,'other','');
    raise exception 'self report accepted';
  exception when raise_exception then
    if sqlerrm <> 'CANNOT_REPORT_OWN' then raise; end if;
  end;
  foreach label in array array['reader','third','fourth'] loop
    reader:=current_setting('mm.'||label)::uuid;
    perform set_config('request.jwt.claim.sub',reader::text,true);
    insert into public.profiles(id,nickname) values(reader,label);
    if label='reader' then
      n:=public.pick_up_memory(m);
      if n<>1 or public.pick_up_memory(m)<>1 then raise exception 'pickup failed'; end if;
      if not exists(select from public.pickups where memory_id=m) then raise exception 'cart empty'; end if;
      delete from public.pickups where memory_id=m and user_id=reader;
      if (select pickup_count from public.memories where id=m)<>0 then raise exception 'return failed'; end if;
      perform public.pick_up_memory(m);
    end if;
    perform public.report_memory(m,'privacy','展示前テスト');
    if label='reader' then
      begin
        perform public.report_memory(m,'spam','');
        raise exception 'duplicate report accepted';
      exception when raise_exception then
        if sqlerrm <> 'ALREADY_REPORTED' then raise; end if;
      end;
    end if;
  end loop;
  if exists(select from public.memories where id=m) then raise exception 'hidden row visible'; end if;
  perform set_config('request.jwt.claim.sub',u::text,true);
  if not exists(select from public.memories where id=m and is_hidden and report_count=3)
    then raise exception 'author cannot review'; end if;
end $$;
reset role;
do $$
begin
  if (select count(*) from public.reports where memory_id=current_setting('mm.book')::uuid
        and reason='privacy' and reporter_id is not null)<>3
    then raise exception 'privacy reports missing'; end if;
end $$;
set local role authenticated;
select set_config('request.jwt.claim.sub',current_setting('mm.author'),true);
select public.delete_my_account();
reset role;
do $$
begin
  if exists(select from auth.users where id=current_setting('mm.author')::uuid)
     or exists(select from public.memories where id=current_setting('mm.book')::uuid)
     or exists(select from public.memory_images where memory_id=current_setting('mm.book')::uuid)
     or exists(select from public.pickups where memory_id=current_setting('mm.book')::uuid)
     or exists(select from public.reports where memory_id=current_setting('mm.book')::uuid)
     then raise exception 'account cleanup failed'; end if;
end $$;
rollback;
