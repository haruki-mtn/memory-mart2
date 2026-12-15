# F1 手に取る経路の調査（変更前 fc25d10 と作業ツリー）

1. 引数の不一致なし。MartRepository.kt:54–56 は p_memory_id に文字列の row.id（Pickup.kt:56）を渡す。DB の uuid 出力は小文字。明示的な小文字変換はない。schema.sql:179–180 と一致。
2. 自分の投稿への CTA なし。Details.kt:30–35,92–93 で author_id とセッション ID を照合して OwnerActions に分岐。schema.sql:201–203 でも拒否。
3. 対応漏れなし。Rules.kt:12–21 で CANNOT_PICK_OWN を own_pick に変換。strings.xml:98 の文言は指定と異なる。
4. 型の不一致なし。schema.sql:209–210 の int を MartRepository.kt:56 が decodeAs<Int>() で読む。稼働 DB の応答は未確認。
5. 問い合わせの不整合なし。Catalog.kt:20–22,32–38,51 は本人の pickups から memories!inner と profiles!author_id を取得。非表示とローカル除外を除き created_at, memory_id の降順。Models.kt:25–37 と schema.sql:45–85 が対応。ScreenModel.kt:48–55、Shelf.kt:287–304 で例外は再試行付きエラーになる。
6. 更新通知が欠落。Shelf.kt:187–189,229 はタブ表示時と version 変更時に再取得するが Pickup.kt:41–68 は成功時に通知しない。
7. 初期判定漏れなし。Details.kt:28–37 と MartRepository.kt:50–52 で他人の投稿は本人の pickups を照会。

Pickup.kt:53–67 は先に選択を反映し、MartModel.kt:71–79 の viewModelScope 内で通信と animateTo を並行実行する。このスコープには Compose の MonotonicFrameClock がない。アニメーション例外は network.await() より前に発生し得るため子の通信がキャンセルされ、Result.onFailure の復元も飛ばして外側の汎用エラーになる。棚に戻す側も成功前に未選択にする。通信と演出を分離し、成功後だけ反映する。DB 定義に修正根拠なし。
