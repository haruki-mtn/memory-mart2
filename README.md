# MemoryMart

記憶を手に取れる、展示向けの Android アプリです。匿名で入店し、写真・文章・声で思い出を出品できます。価格はすべて ¥0 です。同じ記憶を何人でもカートに入れられます。

## Supabase の準備

1. テスト用のプロジェクトで [匿名サインイン](https://supabase.com/docs/guides/auth/auth-anonymous) を有効にします。現在のアプリに CAPTCHA の入力画面はありません。
2. 新規環境は SQL Editor で [schema.sql](supabase/schema.sql) 全体を実行します。これがアプリの基準です。追加の SQL は不要です。以前の仮スキーマを適用済みの場合は、そのまま重ねて実行しないでください。既存テーブルの列や制約は自動変換されません。専用の新規プロジェクトを使うか、バックアップ後に差分を確認して移行してください。
3. テスト用プロジェクトで [smoke_test.sql](supabase/smoke_test.sql) を一括実行します。作成した4名のデータは最後にロールバックされます。これは DB 内の権限、検索、取得・返却、通報、削除を検査します。HTTP、認証エンドポイント、Storage は別途、下記の端末テストで確認します。
4. Data API で public スキーマが公開対象に含まれること、Storage の memories バケットが公開設定であることを確認します。画像・音声は URL を知る人が閲覧できます。行を非表示にしても公開ファイルは残ります。

## ローカル設定とビルド

Android Studio、JDK 21、Android SDK Platform 37.1 を使用します。既存の AndroidX の AAR が API 37 以上のコンパイル環境を要求するため compileSdk を 37.1 にしました。targetSdk は 36、minSdk は 26 です。依存のバージョンは `gradle/libs.versions.toml` にあります。[Supabase BOM](https://central.sonatype.com/artifact/io.github.jan-tennert.supabase/bom) 3.9.0 と、[同リリースのバージョン定義](https://github.com/supabase/supabase-kt/blob/3.9.0/gradle/libs.versions.toml) に合わせた Kotlin 2.4.21、Ktor 3.6.0 を使用します。

ルートの `local.properties` に既存の sdk.dir を残し、次を追記します。山括弧を含めて実際の値に置き換えてください。

```properties
supabase.url=<プロジェクトのHTTPS URL>
supabase.key=<publishableキー または anon JWT>
kiosk.idle.minutes=0
```

末尾の `/rest/v1/` はビルド時に取り除きます。URL とキーは必須です。APK 内の値は利用者から読み取れます。管理用キーは使えません。local.properties は Git 管理対象外です。放置時間は分単位で、0 で無効です。貸出用は 1 以上に設定し直してビルドします。

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease
```

Gradle が初回の依存取得に利用する Google Maven、Maven Central、Gradle Plugin Portal への接続が必要です。展示用 release は縮小無効で、ビルド端末の debug keystore を使います。APK の場所と配布手順は [運用手順書](docs/OPERATION.md) を参照してください。

### Supabase の端末テスト

**展示本番の環境には実行しないでください。** 専用の空のプロジェクトで初期値を使い、テスト端末を1台だけ接続します。通常のテストではスキップします。次のコマンドは実際に匿名ユーザーを4名作り、WebP の表紙・サムネイル・追加写真をアップロードします。検索、カート、通報、削除までテストし、終了時にテストユーザーの削除を試みます。強制終了や通信失敗時は Auth と Storage に残っていないか確認してください。

```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.martIntegration=true" "-Pandroid.testInstrumentationRunnerArguments.class=jp.ac.memorymart2.SupabaseFlowTest"
```

## データ契約

- profiles の主キーは id で、投稿には author_id から profiles(nickname) を埋め込みます。カテゴリは日常・家族・旅・味・音・仕事・学び・恋・その他の日本語で保存します。
- memories は memory_year（1900〜2100）、place、tags（最大5個の text 配列）、cover_path、cover_thumb_path、audio_path、audio_duration_ms を使います。追加写真は memory_images の position が 0〜3、ファイル名が img_1.webp〜img_4.webp です。パスはバケットからの相対パスで、1ファイルの上限は 2 MiB です。
- pickups は user_id と memory_id の組で一意です。RPC は pick_up_memory、report_memory、delete_my_account の3種類です。検索では [PostgREST の配列演算子](https://docs.postgrest.org/en/stable/references/api/tables_views.html) を使い、タイトル・本文・最大5個のタグをまとめて部分一致で照合します。
- app_settings は key ごとに1行あり、value は JSONB です。初期値は投稿5件、録音60秒、追加写真4枚です。録音は最大60秒、追加写真は最大4枚に制限します。通報のしきい値はサーバーの report_threshold が決めます。変更後はアプリのプロセスを再起動してください。
- 投稿済みの写真と音声は編集時に保持します。入れ替えは削除後の再投稿になります。下書きの自動保存は新規投稿のテキスト項目に限ります。
- DB と Storage の更新は別々のリクエストです。投稿失敗時は作成した行とファイルの削除を試みます。通信断やアプリの強制終了時は運用手順書の確認が必要です。

## 構成と差し替え

`app/src/main/java/jp/ac/memorymart2` が起点です。

- MartApplication、AppContainer が Supabase と Coil を構成し、MainActivity が起動と操作時刻を管理します。
- data に入出力モデル、リポジトリ、検索、画像処理、投稿、検証規則をまとめています。
- ui に型安全な画面遷移、ViewModel、一覧、詳細、録音と再生、投稿、アカウント、放置処理があります。
- 画面の配色は ui/theme/Theme.kt、起動画面とアイコンの色は app/src/main/res/values/colors.xml、文言は app/src/main/res/values/strings.xml にあります。
- ランチャーは全対応端末（API 26以上）でアダプティブアイコンを使います。文字と背景は drawable/ic_launcher_foreground.xml と drawable/ic_launcher_background.xml で設定します。


## 出品・カート・検索の操作

- 「置く」で全画面の「記憶を置く」が開きます。本文をスクロールしても閉じません。「×」または端末の戻る操作で閉じると、文章は下書きに残ります。写真や音声がある場合だけ確認が出ます。投稿後はレシートから詳細に進めます。
- 「手に取る（¥0）」を押すと、記憶がカートに入ります。カートから記憶を開いて「棚に戻す」と取り消せます。
- 下部の「さがす」では入力欄をタップするとキーボードが開きます。ホームの検索バーから移動した場合はすぐに入力できます。
- 入力欄が空のとき、端末内の「最近の検索」を新しい順に最大10件表示します。同じ語を検索すると先頭に移動します。「×」で1件削除でき、「すべて削除」の直後は「元に戻す」が使えます。「利用を終える」と履歴も消えます。

## UI の変更方法

色、文字、角丸、ボタンや下部メニューの高さは `app/src/main/java/jp/ac/memorymart2/ui/theme/Theme.kt` で変更します。白は `Paper`、入力欄の下地は `Mist`、本文は `Ink`、補助文字は `Muted`、区切り線は `Line` です。主ボタンは `Primary`、選択チップの文字には淡い背景でのコントラストを保つ `ChipText` を使います。起動時とアイコンの色は `app/src/main/res/values/colors.xml` にも反映してください。

Android Studio で `ui/Previews.kt` を開くと、下部メニュー、記憶カード、表紙、ボタン、チップを確認できます。下部メニューは `ui/Store.kt` の `GLASS_ENABLED` を false にすると API 31 未満と同じ白 94% の背景になります。ぼかしは実機でスクロールして確認してください。
