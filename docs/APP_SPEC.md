# MemoryMart アプリ仕様書

## 1. アプリ概要

MemoryMart は、展示の来場者が写真・文章・声で思い出を分け合う Android アプリ。世界観は「大切な記憶を分け合う未来のコンビニ」。来場者自身の端末と会場の貸出端末での利用を想定している。

- **入店**　利用ルールに同意し、匿名アカウントにニックネームを付ける。投稿にはこの名前が表示される。
- **手に取る**　棚から他の人の記憶を選び、¥0 でカートに入れる。同じ記憶を複数人が手に取れ、投稿者の手元にも残る。棚に戻すと自分のカートから外れる。
- **置く**　自分の記憶を投稿するとレシートが出る。写真や声を付けず、タイトルとカテゴリだけでも出品できる。
- **利用を終える**　次の人に端末を渡せるよう、セッションと端末内の利用データを消す。投稿を残すか、アカウントごと削除するかを選べる。

根拠は [README](../README.md)、[展示運用手順書](OPERATION.md)、[画面文言](../app/src/main/res/values/strings.xml)、第3〜6章の実装。対象は作業ツリーの静的調査時点。実機動作、稼働中のサーバー設定、保存済みの実データは未確認。

## 2. 技術構成

以降、`ui/`、`data/` および直下の Kotlin ファイルは [app/src/main/java/jp/ac/memorymart2/](../app/src/main/java/jp/ac/memorymart2/) 相対。その他はプロジェクトルート相対。

| 項目 | 構成 | 根拠 |
|---|---|---|
| アプリ | 単一の `:app`、ID `jp.ac.memorymart2`、バージョン 1.0（1）。minSdk 26、targetSdk 36、compileSdk 37.1 | `settings.gradle.kts`、`app/build.gradle.kts` |
| 言語・ビルド | Kotlin 2.4.21、Kotlin Serialization、AGP 9.2.1、Java ソース・ターゲット互換性 11 | `build.gradle.kts`、`app/build.gradle.kts`、`gradle/libs.versions.toml` |
| UI | 単一 Activity、縦向き指定、Edge-to-edge、Jetpack Compose BOM 2026.02.01、Material 3、Navigation Compose 2.9.8。下部バーは API 31 以上で Haze 2.2.0 によるぼかし、それ未満は半透明の白 | `app/src/main/AndroidManifest.xml`、`MainActivity.kt`、`ui/Store.kt`、`ui/theme/Theme.kt`、`app/build.gradle.kts` |
| 状態・責務 | MartModel がセッション・共通通知・処理中フラグを管理。タブ別の CatalogModel が一覧、ScreenModel が詳細を取得。ViewModel と StateFlow、Compose のローカル状態を併用。投稿フォームの初期取得には produceState を利用 | `ui/MartModel.kt`、`ui/ScreenModel.kt`、`ui/Shelf.kt`、`ui/Details.kt`、`ui/ComposePost.kt` |
| データアクセス | MartApplication 内の AppContainer でクライアントと MartRepository を生成。Supabase Kotlin BOM 3.9.0（Auth・PostgREST・Storage）、Ktor OkHttp 3.6.0、Preferences DataStore 1.1.7 | `MartApplication.kt`、`data/MartRepository.kt`、`gradle/libs.versions.toml` |
| メディア | Coil 3.3.0、ExifInterface、Android MediaRecorder、Media3 ExoPlayer 1.11.1 | `MartApplication.kt`、`data/Images.kt`、`ui/Audio.kt`、`gradle/libs.versions.toml` |

## 3. 画面一覧

**全画面表示は11画面、重ねて表示するダイアログは9種類**。説明用に S と D の ID を付けた。読み込み、空、上限、エラー、終了中、スナックバーは各画面の状態に含める。OS の写真選択・権限要求・設定、IDE プレビューは集計外。

`ui/Store.kt` が入店前と入店後を切り替える。入店後の起点は `Shop`。以下の「店内」は S04〜S07 を指す。下部の「置く」は押すと `Post` を開くため、独立したタブの内容は持たない。

| 画面ID | 画面名 | 役割 | 主な表示要素 | 主な操作 | 遷移元・遷移先 | 担当ファイル |
|---|---|---|---|---|---|---|
| S01 | 入店 | 利用開始・再開 | ブランド、紹介、入店ボタン、処理中・失敗時の案内 | 入店する、再試行 | 起動・利用終了・失効 → S02／S03／S04 | `ui/Welcome.kt`、`ui/MartModel.kt` |
| S02 | 利用ルール | 初回同意 | STORE GUIDE、禁止事項、公開範囲 | 同意して進む、端末で戻る | S01 → S03／登録済みなら S04、戻ると S01 | `ui/Welcome.kt`、`ui/MartModel.kt` |
| S03 | ニックネーム登録 | 投稿者名を設定 | MEMBER CARD、名前欄、入力条件 | 入力、はじめる | S01／S02 → S04、戻ると S01 | `ui/Welcome.kt`、`ui/MartModel.kt` |
| S04 | ホーム | 公開中の記憶を探す | 検索バー、カテゴリ、新着・人気、2列のカード | 絞り込み、並べ替え、更新、カード選択 | 入店完了・店内 → S05〜S07／S08／S10 | `ui/Shelf.kt`、`ui/Store.kt` |
| S05 | さがす | 文字で検索 | 検索欄、最近の検索、カテゴリ、並べ替え、結果 | 入力、履歴再利用・削除、結果選択 | 店内 → 他タブ／S08／S10 | `ui/Shelf.kt`、`ui/Store.kt` |
| S06 | カート | 手に取った記憶を再訪 | 取得順のカード、空の案内 | 更新、カードを開く | 店内 → 他タブ／S08／S10 | `ui/Shelf.kt`、`data/Catalog.kt` |
| S07 | マイページ | 自分の投稿と利用設定を管理 | 名前、投稿数、手に取った件数、メニュー、自分の投稿、「確認中」表示 | メニュー・投稿選択 | 店内 → 他タブ／S08／S10／D06〜D09 | `ui/Shelf.kt`、`ui/Account.kt` |
| S08 | 記憶を置く | 新規投稿 | 表紙、追加写真、文章欄、カテゴリ、年・場所・タグ、ボイス、進捗 | 写真選択、録音、投稿、×・戻る | 店内 → S09、閉じると元タブ。添付時 D01 | `ui/ComposePost.kt`、`ui/Audio.kt` |
| S09 | 投稿レシート | 出品完了を伝える | タイトル、¥0、謝辞、バーコード風の図柄 | 記憶を見る、端末で戻る | S08 → S10、戻ると元タブ | `ui/ComposePost.kt`、`ui/Store.kt` |
| S10 | 記憶の詳細 | 写真・文章・声を鑑賞 | 写真ページ、価格、人数、タイトル、作者、カテゴリ、年、場所、投稿日、音声、本文、タグ | 横スワイプ、再生、他人なら取得・返却・通報、自分なら削除・編集 | 店内／S09／S11 → D02〜D04／S11、戻ると店内 | `ui/Details.kt`、`ui/Audio.kt`、`ui/Pickup.kt`、`ui/Account.kt` |
| S11 | 編集 | 自分の投稿を更新 | 既存の文章・分類・年・場所・タグ、添付維持の案内 | 修正、保存する、戻る | S10 → S10 | `ui/ComposePost.kt`、`ui/Store.kt` |
| D01 | 添付の破棄確認 | 写真・声の消失を告知 | 保存されない旨、閉じる・続ける | 閉じる／続ける | S08 → 元タブ／S08 | `ui/ComposePost.kt` |
| D02 | カート追加レシート | 取得成功を伝える | タイトル、¥0、追加完了の文言 | 自動消去を待つ、閉じる | S10 → S10 | `ui/Pickup.kt`、`ui/ComposePost.kt` |
| D03 | この記憶を通報 | 他人の投稿を報告 | 理由4択、補足、送信ボタン | 選択・送信、閉じる | S10 → 受付・報告済みなら元タブ、閉じると S10 | `ui/Pickup.kt` |
| D04 | 投稿の削除確認 | 自分の1件を削除 | 取り消し不可の警告 | 削除、キャンセル | S10 → 成功で店内、取消で S10 | `ui/Account.kt` |
| D05 | まだ利用中ですか？ | 貸出機の放置対策 | 残り秒数、継続ボタン | 利用を続ける、時間切れ | S04〜S11 → 元画面／S01 | `ui/Idle.kt`、`ui/Store.kt` |
| D06 | ニックネーム変更 | 表示名を更新 | 現在名入りの入力欄 | 保存、キャンセル | S07 → S07 | `ui/Account.kt` |
| D07 | このアプリについて | コンセプト紹介 | ブランド、説明、バージョン | 閉じる | S07 → S07 | `ui/Account.kt` |
| D08 | 利用ルール再表示 | 同意内容を再読 | S02 と同じルール本文 | 閉じる | S07 → S07 | `ui/Account.kt` |
| D09 | 利用を終える | 終了方法を選択 | 復帰不可の警告、全投稿削除チェック | 終了、キャンセル | S07 → 成功で S01、取消で S07 | `ui/Account.kt`、`ui/MartModel.kt` |

## 4. 画面遷移図

「店内4タブ」「入店後の全画面」は共通の操作範囲を表す。通常の戻る操作とダイアログの取消先は第3章を参照。S09 の「記憶を見る」はホームを選択して S10 を開くため、そこから戻ると S04 になる。

```mermaid
flowchart TD
    S01["S01 入店"] -->|未同意| S02["S02 利用ルール"]
    S01 -->|同意済みで名前なし| S03["S03 ニックネーム登録"]
    S02 -->|同意して進む| S03
    S01 -->|登録済み| S04["S04 ホーム"]
    S02 -->|登録済み| S04
    S03 -->|はじめる| S04
    SHOP["店内4タブ"] <--> S04
    SHOP <--> S05["S05 さがす"]
    SHOP <--> S06["S06 カート"]
    SHOP <--> S07["S07 マイページ"]
    S04 -->|検索バー| S05
    SHOP -->|置く| S08["S08 記憶を置く"]
    S08 -->|添付ありで閉じる| D01["D01 添付の破棄確認"]
    D01 -->|続ける| S08
    D01 -->|閉じる| SHOP
    S08 -->|投稿成功| S09["S09 投稿レシート"]
    S09 -->|記憶を見る| S10["S10 記憶の詳細"]
    SHOP -->|カード| S10
    S10 -->|他人の記憶を取得| D02["D02 カート追加レシート"]
    D02 -->|自動消去| S10
    S10 -->|他人の投稿| D03["D03 通報"]
    D03 -->|受付または報告済み| SHOP
    S10 -->|自分の投稿| D04["D04 削除確認"]
    D04 -->|削除成功| SHOP
    S10 -->|自分の投稿| S11["S11 編集"]
    S11 -->|保存または戻る| S10
    S07 <--> D06["D06 ニックネーム変更"]
    S07 <--> D07["D07 このアプリについて"]
    S07 <--> D08["D08 利用ルール再表示"]
    S07 --> D09["D09 利用を終える"]
    D09 -->|終了成功| S01
    READY["入店後の全画面 S04〜S11"] -->|放置設定が有効| D05["D05 利用確認"]
    D05 -->|継続| READY
    D05 -->|時間切れで終了| S01
```

根拠は `ui/Store.kt` の Store・ShopFrame、`ui/MartModel.kt` の Session・enter・end、各画面のコールバック。入店エラーは再入店、終了時の端末クリア失敗は終了処理の再試行を表示する（`ui/Welcome.kt`）。

## 5. 機能一覧

「実装済み」は処理経路をソースで確認できたもの。「モック」は開発用の固定表示。「未実装」は現状の対応範囲を明確にするために挙げた機能で、開発予定を意味しない。

| 機能名 | 概要 | 状態 | 関連画面 | 関連ファイル |
|---|---|---|---|---|
| F01 匿名入店 | 同意を確認し、既存セッションを検証。必要時に匿名サインインし、名前の有無で分岐 | 実装済み | S01〜S04 | `ui/Welcome.kt`、`ui/MartModel.kt`、`data/MartRepository.kt` |
| F02 名前登録・変更 | 前後の空白を除き1〜20文字で登録・更新 | 実装済み | S03、S07、D06 | `ui/Welcome.kt`、`ui/Account.kt`、`data/Rules.kt`、`data/MartRepository.kt` |
| F03 棚の閲覧・更新 | 2列、相対時刻、人数、音声マーク。20件単位で取得し、末尾で追加、下に引いて更新 | 実装済み | S04〜S07 | `ui/Shelf.kt`、`ui/ScreenModel.kt`、`data/Catalog.kt` |
| F04 分類・並べ替え | 全件または9カテゴリ。新着は作成日時降順、人気は取得人数降順の後に新着順 | 実装済み | S04、S05 | `ui/Shelf.kt`、`data/Catalog.kt` |
| F05 キーワード検索 | タイトル・本文・各タグの部分一致。入力停止約400ms後または検索キーで適用。ホーム経由は自動フォーカス | 実装済み | S04、S05 | `ui/Shelf.kt`、`ui/Store.kt`、`data/Rules.kt`、`data/Catalog.kt` |
| F06 検索履歴 | 空欄時に新しい順で重複なし最大10件。再検索、個別削除、全削除直後の復元 | 実装済み | S05 | `ui/Shelf.kt`、`data/MartRepository.kt` |
| F07 詳細閲覧 | 表紙と追加写真を横送り。本文、タグ、端末の時間帯での投稿日などを表示 | 実装済み | S10 | `ui/Details.kt`、`data/Catalog.kt` |
| F08 音声再生 | 投稿前の試聴と公開音声の再生、一時停止、シーク、残り時間表示 | 実装済み | S08、S10 | `ui/Audio.kt`、`ui/Details.kt` |
| F09 手に取る | 他人の公開投稿のみ。成功後に人数と選択を反映し、約0.5秒の演出後に約2.3秒レシート表示 | 実装済み | S10、D02 | `ui/Pickup.kt`、`data/MartRepository.kt`、`supabase/schema.sql` |
| F10 カート・返却 | 取得日時の新しい順。取得済みの詳細で「棚に戻す」と自分の取得行を削除。取得・返却時に一覧へ変更通知 | 実装済み | S06、S10 | `data/Catalog.kt`、`ui/Pickup.kt`、`data/MartRepository.kt`、`ui/Shelf.kt` |
| F11 通報・非表示 | 理由を選び補足は任意。受付・報告済みなら端末で除外。DB でもしきい値に達すると未承認投稿を非表示 | 実装済み | S04〜S07、S10、D03 | `ui/Pickup.kt`、`data/MartRepository.kt`、`supabase/schema.sql` |
| F12 出品 | 投稿数上限と入力を検証。添付を送信し投稿行・追加写真行を作成、進捗表示 | 実装済み | S08 | `ui/ComposePost.kt`、`data/Models.kt`、`data/Posting.kt`、`supabase/schema.sql` |
| F13 下書き | 新規の文章・分類等を変更後約180msで自動保存。再度開くと復元、投稿成功時に消去を試行 | 実装済み | S08、D01 | `ui/MartModel.kt`、`ui/ComposePost.kt`、`data/MartRepository.kt` |
| F14 写真添付・代替表紙 | 表紙と追加写真を選択・除外、向き補正・縮小・WebP化。未選択や表示失敗時は幾何学模様 | 実装済み | S04〜S08、S10 | `ui/ComposePost.kt`、`ui/Shelf.kt`、`data/Images.kt` |
| F15 ボイス録音 | 許可要求、1秒以上の録音、上限で停止、録り直し・削除。録音中は投稿不可 | 実装済み | S08 | `ui/Audio.kt`、`ui/ComposePost.kt`、`data/Posting.kt` |
| F16 投稿レシート | タイトルと価格、謝辞を表示し、投稿した記憶へ移動。縞模様はタイトルから描画 | 実装済み | S09、S10 | `ui/ComposePost.kt`、`ui/Store.kt` |
| F17 マイページ・案内 | 投稿数、閲覧可能なカート件数、自分の投稿、アプリ紹介、利用ルール | 実装済み | S07、D07、D08 | `ui/Account.kt`、`ui/Shelf.kt`、`data/MartRepository.kt` |
| F18 投稿編集 | 所有者を確認し文章と分類等を更新、詳細を再取得 | 実装済み | S10、S11 | `ui/ComposePost.kt`、`data/Posting.kt`、`ui/Details.kt` |
| F19 投稿削除 | 確認後に自分の添付ファイル、投稿行の順で削除 | 実装済み | S10、D04 | `ui/Account.kt`、`data/MartRepository.kt`、`data/Posting.kt` |
| F20 利用終了 | サインアウト、端末のセッション・利用データとキャッシュのクリア | 実装済み | S07、D09、S01 | `ui/Account.kt`、`ui/MartModel.kt`、`data/MartRepository.kt` |
| F21 アカウント削除 | 終了時のチェックで自分の添付と認証ユーザーを削除。関連行はDBの外部キーに従う | 実装済み | D09、S01 | `ui/Account.kt`、`data/MartRepository.kt`、`supabase/schema.sql` |
| F22 放置終了 | 有効時、設定時間の経過後に30秒の継続確認。時間切れかつ処理中でなければ投稿を残して終了 | 実装済み | S04〜S11、D05 | `MainActivity.kt`、`ui/Idle.kt`、`ui/MartModel.kt` |
| F23 エラー案内 | 通信・認証・上限などに応じた表示。一覧・詳細等で再試行、セッション失効検出時に入店へ戻す経路あり | 実装済み | S01、S04〜S11 | `data/Rules.kt`、`data/Message.kt`、`ui/Components.kt`、`ui/MartModel.kt` |
| F24 部品プレビュー | IDE 専用の固定カード、表紙、バー、ボタン、チップ。実アプリではサンプル投稿を供給しない | モック | S04、S10 相当の部品 | `ui/Previews.kt` |
| F25 投稿済みメディアの差し替え | 編集フォームに添付操作はなく、更新対象にも含まれない | 未実装 | S11 | `ui/ComposePost.kt`、`data/Models.kt`、`data/Posting.kt` |
| F26 添付付き下書きの復元 | 写真 URI・録音を下書きに保存する経路なし | 未実装 | S08、D01 | `ui/ComposePost.kt`、`data/Models.kt`、`data/MartRepository.kt` |

## 6. データ設計

### サーバーとアプリのモデル

実行時の一覧・詳細は Supabase 上のデータを取得する。カードは必要な列だけを取得し、詳細で本文や追加写真を読み込む。DB の全列とアプリの取得項目は異なる。根拠は `supabase/schema.sql`、`data/Models.kt`、`data/Catalog.kt`、`data/MartRepository.kt`。

| 保存先 | 主なモデルと項目 | 関係・制約 |
|---|---|---|
| Auth、DB profiles | Registration の id・nickname、Profile の nickname、DB の created_at | 認証ユーザーの UUID がプロフィールの主キー。記憶には投稿者名を結合 |
| DB memories | Memory／NewMemory の id、author_id、title、body、category、memory_year、place、tags、cover_path、cover_thumb_path、audio_path、audio_duration_ms。取得時は profiles、memory_images、created_at、pickup_count、is_hidden 等も使用 | 投稿者に紐付く。DB は report_count、moderation_status、updated_at も管理。Changes は文章・分類・年・場所・タグのみ |
| DB memory_images | Photo／NewPhoto の path、position、関連先 memory_id | 追加写真は位置0〜3。詳細では表紙の後に位置順で並べる |
| DB pickups | memory_id、user_id、created_at。Pickup は結合した memories を保持 | 記憶と利用者の組が主キー。重複挿入は加算しない。挿入・削除で人数を更新 |
| DB reports | id、memory_id、reporter_id、reason、detail、created_at | 1人1投稿につき1回。不適切・個人情報・スパム・その他。補足200文字以内 |
| DB app_settings | Setting の key と JSONB の value、DB の description。アプリ用に Limits に変換 | 初期値は1人5投稿、録音60秒、追加4枚、通報3件。通報判定はDB側。アプリは取得失敗時に既定値を採用しプロセス内で保持 |
| Storage の公開バケット memories | 投稿者ID／記憶IDごとに cover.webp、thumb.webp、img_1.webp〜img_4.webp、audio.m4a | DB は相対パスを保持。1ファイル2 MiB以下。画像長辺は最大1080px、サムネイル360px。音声は AAC モノラル、44.1kHz、32kbps |

**入力規則**　タイトルは前後の空白を除いて1〜40文字、カテゴリは必須。日常・家族・旅・味・音・仕事・学び・恋・その他から選ぶ。本文は1000文字、場所は40文字まで。年は任意で1900〜2100。タグ欄は200文字までで、空白・カンマ・読点・全角カンマ・全角空白・半角の # で分割し、重複を除いて最大5個。録音は設定値にかかわらず最大60秒、追加写真は最大4枚（`data/Models.kt`、`data/Rules.kt`、`data/Catalog.kt`、`data/Posting.kt`、`data/Images.kt`、`ui/Audio.kt`）。

### 端末内と開発用データ

| 保存先 | 内容と寿命 | 根拠 |
|---|---|---|
| Preferences DataStore の visitor | 同意、利用者ID、通報で除外した記憶ID集合、検索履歴、Draft の JSON（title、body、category、year、location、tags）。終了時と前回IDとの不一致時にクリア | `data/MartRepository.kt`、`data/Models.kt` |
| キャッシュ | Coil の画像ディスクキャッシュ covers は最大100 MiB。voice 内に録音一時ファイル。Voice はファイルと長さ（ms）を保持。終了処理で画像キャッシュと録音ファイルを消去 | `MartApplication.kt`、`ui/Audio.kt`、`data/Posting.kt`、`data/MartRepository.kt` |
| メモリ | Query は対象・カテゴリ・検索語・人気順、Page は行と次の開始位置、Listing は更新中・追加中・エラーも保持。PostMedia は選択した URI と Voice を保持 | `data/Catalog.kt`、`ui/ScreenModel.kt`、`ui/ComposePost.kt` |
| プレビュー・テスト限定 | 固定の見本、取得処理の FakeRepository、ロールバックする SQL テストデータ。通常の棚には流し込まれない | `ui/Previews.kt`、`app/src/test/java/jp/ac/memorymart2/PickupTest.kt`、`supabase/smoke_test.sql` |

**終了方法による違い**　通常終了・放置終了ではサーバー上の投稿や取得行を削除しない。再入店は新しい匿名利用者となり、以前のカートや投稿管理には戻れない。D09 で削除を選ぶと、添付削除後に認証ユーザーを削除し、プロフィール・自分の投稿・関連写真行・関連する取得行などが連鎖削除される。他人の投稿への自分の通報は報告者IDが空になる（`data/MartRepository.kt`、`ui/MartModel.kt`、`supabase/schema.sql`）。

## 7. 外部サービス・権限

| サービス・権限 | 用途・扱い | 根拠 |
|---|---|---|
| Supabase Auth | 匿名サインイン、再入店時のユーザー確認、終了時のサインアウト | `MartApplication.kt`、`data/MartRepository.kt` |
| Supabase Data API | PostgREST で一覧・検索・更新。RPC は pick_up_memory、report_memory、delete_my_account。行レベルセキュリティで所有者や公開状態に応じて制御 | `data/Catalog.kt`、`data/MartRepository.kt`、`data/Posting.kt`、`supabase/schema.sql` |
| Supabase Storage | 写真・音声の公開配信、本人の添付の登録・削除。URL を知る人は閲覧可能 | `data/Posting.kt`、`data/Catalog.kt`、`supabase/schema.sql` |
| android.permission.INTERNET | 認証・DB・添付ファイルの通信 | `app/src/main/AndroidManifest.xml`、`MartApplication.kt` |
| android.permission.RECORD_AUDIO | 録音開始時に許可を求める。拒否時は設定を開く導線を表示。マイク搭載は必須条件にしていない | `app/src/main/AndroidManifest.xml`、`ui/Audio.kt` |
| 写真選択 | OS の PickVisualMedia／PickMultipleVisualMedia で画像を選択。アプリの Manifest に写真ライブラリ全体の読取権限の宣言なし | `ui/ComposePost.kt`、`app/src/main/AndroidManifest.xml` |

`ACCESS_NETWORK_STATE` と `WAKE_LOCK` は Manifest マージ時に削除する指定。上表はソースの宣言に基づき、生成 APK の権限一覧は未確認。

## 8. ビルド・実行手順

以下は [README](../README.md)、[運用手順書](OPERATION.md)、`app/build.gradle.kts`、`settings.gradle.kts` に基づく手順。今回の調査では実行していない。

1. Android Studio、JDK 21、Android SDK Platform 37.1 を用意し、プロジェクトルートを開く。初回は Google Maven、Maven Central、Gradle Plugin Portal への接続が必要。
2. 新規のテスト用 Supabase プロジェクトで匿名サインインを有効にし、SQL Editor で `supabase/schema.sql` を適用する。既存環境には重ねて適用せず、差分を確認する。Data API の public スキーマと公開バケット memories を確認する。
3. ルートの `local.properties` は存在を確認済み。SDK の場所、Supabase 接続先とクライアント公開用キー、任意の貸出機向け放置時間に使用する。接続先と公開用キーは Gradle 設定時に必須。管理用キーは使用しない。設定内容・有効性は未確認。
4. ルートの PowerShell で必要なタスクを実行する。

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

5. 動作確認は API 26 以上のネットワーク接続可能な端末を選び、Android Studio で app を実行する。「入店する」から同意・名前登録を経てホームを確認する。別利用者の投稿でカートを確認する。
6. 展示用 APK は `app/build/outputs/apk/release/app-release.apk`。release も debug keystore で署名し、縮小は無効。更新配布には同じ署名鍵が必要。貸出用と来場者配布用の放置設定はビルド時に分ける。

DB の検査は `supabase/smoke_test.sql`。実際に匿名ユーザーやファイルを作成する端末結合テストは `app/src/androidTest/java/jp/ac/memorymart2/SupabaseFlowTest.kt`。README は専用の空のテスト環境を指定している。

## 9. 既知の制限・未実装・TODO

| 論点 | 現状と資料作成時の注意 | 根拠 |
|---|---|---|
| 表紙の案内と実装の差 | 案内は「カテゴリ名の入った表紙」。DefaultCover はカテゴリとIDから色・幾何学模様を選び、文字を描かない。投稿前はIDが空で、投稿後と模様が異なる可能性がある | `app/src/main/res/values/strings.xml` の cover_hint、`ui/Shelf.kt`、`ui/ComposePost.kt` |
| 公開範囲 | 通報で一覧から消えても公開ファイルは残る。承認済みの投稿は追加通報で自動非表示にならない。通報者の端末では利用終了まで除外が続く。管理者による審査は Supabase 側で行う | `supabase/schema.sql`、`data/MartRepository.kt`、`docs/OPERATION.md` |
| メディアと編集 | F25・F26 は未実装。写真や声の差し替えには削除・再投稿が必要。編集途中の変更も自動保存対象外 | `ui/ComposePost.kt`、`data/Posting.kt`、`README.md` |
| 通信断・強制終了 | DB と Storage は別リクエスト。投稿失敗時は後始末を試みるが、ファイルだけが残る、削除時に行だけが残るなどの不整合があり得る | `data/Posting.kt`、`data/MartRepository.kt`、`docs/OPERATION.md` |
| 匿名利用 | 終了後に同じアカウントへ戻る導線や CAPTCHA 入力画面はない。入店集中時は認証の制限に注意 | `ui/Welcome.kt`、`data/Rules.kt`、`README.md` |
| 放置確認の範囲 | D05 は入店後だけ有効。操作時刻は Activity の onUserInteraction でも更新する。確認のボタン以外の操作でも時刻が更新され得る | `MainActivity.kt`、`ui/Idle.kt`、`ui/Store.kt` |
| 過去の調査との差 | pickup-F1 は変更前の記録。現行コードは取得成功後に状態を変え、Compose 側で演出を実行し、cartVersion で再取得する。以前の不具合の実機での解消は未検証 | `docs/pickup-F1.md`、`ui/Pickup.kt`、`data/MartRepository.kt`、`ui/Shelf.kt` |
| バックアップの TODO | バックアップに含める項目・除外項目を指定する TODO コメントがある。Manifest は allowBackup を無効化し、この XML を直接参照していない | `app/src/main/res/xml/data_extraction_rules.xml`、`app/src/main/AndroidManifest.xml` |

## 10. スクリーンショット撮影リスト

以下は資料への掲載順の提案。画像は未取得。専用テスト環境で、別利用者 A が検索用のタグ、表紙、追加写真、音声を含む公開投稿を用意し、撮影担当 B は初回入店から始める。個人情報を含まない素材を使う。確認ダイアログは原則、確定前に撮ってキャンセルする。

| 順 | 画面ID | 撮る状態 | 操作手順 |
|---|---|---|---|
| 01 | S01 | ブランドと「記憶を、手に取る。」 | 初回起動し、入店前で撮る |
| 02 | S02 | 公開範囲を含む利用ルール | 「入店する」を押し、必要なら下へスクロール |
| 03 | S03 | ニックネーム入力済み | 「同意して進む」→テスト名を入力。「はじめる」が有効な状態で撮る |
| 04 | S04 | 新着の2列表示と下部バー、人気順 | 「はじめる」→読込完了を待つ。「人気」も選択し、次に「すべて」「新着」に戻す |
| 05 | S05 | 検索結果、履歴、全削除後の復元 | ホームの検索バー→A のタグを入力して検索→入力欄の×→「すべて削除」→「元に戻す」。履歴をタップして結果へ |
| 06 | S10 | 他人の投稿、写真と音声、取得前のボタン | A のカードを開き、表紙と固定ボタンを撮る。横送りし、下にスクロールして音声を再生 |
| 07 | D03 | 通報理由選択済み | 詳細上部の「通報」→理由を選択。撮影後「閉じる」で未送信のまま戻る |
| 08 | D02 | カート追加レシート | 「手に取る（¥0）」を押し、演出直後の約2.3秒内に撮る |
| 09 | S06・S10 | カートのカード、取得済み表示、返却後の空状態 | 詳細を戻り「カート」→カード→「棚に戻す」→戻る。後の件数表示用に再度取得する |
| 10 | S08 | 表紙・追加写真、入力済みフォーム、録音と試聴 | 「置く」→写真を選択・追加→タイトル・カテゴリ等を入力→マイクを許可し数秒録音→停止。上下に分けて撮る |
| 11 | D01 | 添付破棄の警告 | 添付を残して×を押す。撮影後「続ける」でフォームへ |
| 12 | S09 | 出品完了のレシート | 「投稿」を押し、保存完了後に「記憶を見る」を押す前に撮る |
| 13 | S10 | 自分の記憶と編集・削除ボタン | 「記憶を見る」で開き、順06との操作の違いを撮る |
| 14 | S11 | 既存値と添付維持の案内 | 「編集」→本文を修正→撮影後「保存する」で詳細に戻る |
| 15 | D04 | 投稿削除の警告 | 自分の詳細で「削除」→撮影後「キャンセル」 |
| 16 | S07 | 名前、2種類の件数、自分の投稿 | 詳細から戻り「マイページ」。上部と投稿一覧を撮る |
| 17 | D06 | 変更用の名前欄 | 「ニックネーム変更」を開き、入力後に撮ってキャンセル |
| 18 | D07 | 世界観とバージョン | 「このアプリについて」を開いて撮り、閉じる |
| 19 | D08 | 入店後のルール再確認 | 「利用ルール」を開いて撮り、閉じる |
| 20 | D05 | 残り秒数と継続ボタン | 放置終了が有効な貸出用ビルドで入店し、設定時間まで操作を止める。表示後30秒以内に撮り「利用を続ける」 |
| 21 | D09 | 通常終了と全削除の警告 | マイページの「利用を終える」→未選択とチェック時を撮り、キャンセル。通常終了を示す場合は再度開き、チェックなしで終了して S01 を確認 |

補足資料には、S05 で該当しない語を入力した状態、S08 で録音許可を拒否した状態と投稿上限到達時、S07 で自分の非表示投稿に「確認中」が付く状態を使える。後者は専用の別投稿を用意し、初期設定なら投稿者以外の3人が通報した後、投稿者のマイページを更新する（`docs/OPERATION.md`、`ui/Shelf.kt`、`ui/Audio.kt`、`ui/ComposePost.kt`）。
