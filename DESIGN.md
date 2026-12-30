# HopHutch 詳細設計書 v2.0 — API 9〜36 対応・外部依存は ZXing core（QR 解読）だけ・FOSS LANファイル転送アプリ

> **文書ステータス**: 詳細設計書 v2.0（1.1.0 の実装に合わせた版）  
> **作者 / Maintainer**: `drawerdev`  
> **ライセンス**: `GPL-3.0-or-later`  
> **作成方針**: Android API 9（Android 2.3 Gingerbread）から API 36（Android 16）まで単一 APK（Single DEX）で動作し、AndroidX・Google Play Services・外部ランタイムライブラリ（JmDNS 等を含む）への依存を、QR コードの解読に使う ZXing core（`com.google.zxing:core:2.3.0`、Apache-2.0）の 1 件を除いてゼロとした LAN 内ファイル・テキスト転送アプリの構造設計書。

---

## 1. プロジェクト位置づけ・基本要件・差別化

### 1.1 基本仕様とターゲット要件

| 項目 | 設計仕様 |
| :--- | :--- |
| **アプリ名** | **HopHutch**（1.0.0 までは PocketHop） |
| **前の名前のまま残す物** | 1.0.0 と送り合うための印（`/api/info` の `"app":"PocketHop"`、mDNS の `_pockethop._tcp`、UDP の `"pockethop"`）と、設定を残すための名前（`pockethop_prefs`、通知のチャンネル ID、署名の設定 `POCKETHOP_*`）。名前を変えても変えない。前の既定の端末名 `PocketHop` は「名前なし」として扱う |
| **パッケージ名 / applicationId / namespace** | `io.github.drawerdev.lanshare` |
| **ライセンス方針** | **GPL-3.0-or-later**（ソースヘッダ: `SPDX-License-Identifier: GPL-3.0-or-later`） |
| **対応 OS 範囲** | `minSdkVersion 9`（Android 2.3）〜 `compileSdkVersion 36` / `targetSdkVersion 36`（Android 16） |
| **想定最小ハードウェア** | 画面 240×320（QVGA）、RAM 512MB、Dalvik アプリヒープ 24〜32MB、ARMv6/ARMv7/x86/MIPS |
| **言語・バイナリ構成** | **Pure Java（Java 8 構文上限）のみ**、単一 APK（Single DEX）、Kotlin・Jetpack Compose・ネイティブ `.so` 不使用 |
| **外部ランタイムライブラリ** | **ZXing core（解読だけ）の 1 件のみ**: `implementation 'com.google.zxing:core:2.3.0'`（Maven Central、Apache-2.0。QR コードの読み取りの解読に使う。2.3.0 は Java 6 / 古い API で動く版で、Kurakagi で古い端末まで動いた実績がある）。これ以外の AndroidX, Play Services, JmDNS, ZXing の `android` 側の部品, OkHttp, Retrofit, Netty 等は一切使用しない。QR の生成は自作 `QrEncoder`（§3.1） |
| **テスト依存関係** | PC 上でのユニットテスト実行用 `testImplementation 'junit:junit:4.13.2'` のみ（ビルド配布バイナリには含まれない） |
| **DEX / メモリ制約** | 64K メソッド上限以内（MultiDex 不使用）、Dalvik `LinearAlloc` 5MB 上限以内（`INSTALL_FAILED_DEXOPT` 回避） |
| **UI 方式** | Android 標準 View + XML レイアウト（`res/layout/*.xml` + `android.widget.*`）。240×320 画面対応 |
| **多言語化** | `res/values/strings.xml`（英語デフォルト）および `res/values-ja/strings.xml`（日本語）。UI 文字列ハードコード禁止 |
| **配布基準** | **F-Droid Main 収録水準の完全 FOSS**（広告・解析・追跡・プロプライエタリ依存・課金要素ゼロ、再現可能ビルド配慮） |

### 1.2 差別化と3大主軸

1. **【第一主軸】相手アプリ不要・設定変更不要の「Web ブラウザポータル＋QR コード（自作 HTTP/1.1 ServerSocket）」**
   - 送信側または受信側のどちらかが本アプリを起動するだけで、PC / Mac / Linux / iPhone / 最新 Android の標準ブラウザから QR スキャン（または URL 直打ち）で即座に双方向送受信できる。
2. **【第二主軸】同アプリ同士の LAN 自動発見・直接送受信**
   - API 16+ `NsdManager`（mDNS）および API 9–36 `InterfaceAddress.getBroadcast()` によるサブネット UDP 指向性ブロードキャストを併用し、マルチキャストを通さないルーターのために同じサブネットへの問い合わせ（`SubnetScanner`）も行って、同サブネット上の HopHutch を検出し直接送受信する。
3. **【第三主軸・任意オプション】LocalSend v2 平文 HTTP 互換モード**
   - ポート `53317` / UDP マルチキャスト `224.0.0.167` を用いた LocalSend Protocol v2（相手側で暗号化 OFF 設定時）との相互運用モードを **オプトイン（初期値 OFF）** で提供する。

---

## 2. セキュリティ設計：LAN 内 HTTP/1.1 の代替多層防御モデル

### 2.1 ブラウザ向けに TLS を使わない理由

1. **ブラウザ UX の阻害**: 自己署名証明書では「安全ではありません」の全画面の警告が出る。相手の端末に特別な知識や設定変更を求めないため、ブラウザとは平文の HTTP でやりとりする。
2. **古い端末と外部ライブラリ**: Android 2.3（API 9）の標準の TLS は TLS 1.0 までで、今のブラウザとつながらない。BouncyCastle などの外部の TLS ライブラリは、Dalvik の 64K DEX 上限と LinearAlloc 5MB 上限を圧迫するので足さない。アプリどうしの暗号化（§2.3）は、OS の TLS を使える版だけで行う。
3. **LocalSend との互換モード**も平文のまま。

### 2.2 代替多層防御モデル

1. **オンデマンド起動＆無通信自動停止**:
   - HTTP サーバー（`ServerSocket`）は常駐させず、待機・共有中のみバインド。アイドルタイマー（5分/15分/30分/無制限）で自動停止。転送中（ブラウザへのダウンロードを含む）は止めない。ほかの端末が相手を探す問い合わせ（`/api/info`・LocalSend の `register`）は使用中に数えない。
2. **ワンタイム PIN（4桁、初期設定 ON）**:
   - アプリの起動ごとに CSPRNG で 4桁 PIN を生成（画面のボタンで作り直せる。作り直すと、それまでのセッショントークンと送信の許可は無効になる）。画面および QR コード（設定で URL 付加可）に表示。
   - **ブルートフォース対策 (`PinGate`・`PinLockoutTracker`)**: 同一送信元 IP からの PIN 誤入力が連続 5回に達した場合、その IP を 60秒間ロックアウト（`429 Too Many Requests` と `retryAfter`）。`POST /api/auth` と、URL の `?pin=`（`/api/files`・`/api/download`・`/api/zip`・`/api/text`・`/api/info`）を合わせて数える。ロック中は正しい PIN も断る（`/api/info` は 200 のまま `authenticated: false`）。60秒たっても失敗の数は残り、次の 1 回の間違いで再びロックする。正しい PIN で 0 に戻り、失敗が 10分無ければ忘れる。
   - 「ロックを見る → 比べる → 数える」は 1 つの同期の中で行う（同時に大量に送られても 5回を超えて試されない）。PIN が付いていない要求は数えない。有効なセッショントークンがあれば PIN は見ず、ロック中でも通す。
   - ブラウザの画面は、401・429 を受けたら覚えた PIN を消し、定期の読み込みを止めて PIN の入力欄に戻る（古い PIN を送り続けて自分をロックしないため）。429 のときは待つ秒数を出す。
   - PIN は探索の合図（UDP・mDNS）に入れない。
3. **セッション限定トークン (`SecureTokenGenerator`)**:
   - Linux カーネルの `/dev/urandom` を優先読み取りし、不可時は `SecureRandom` へフォールバックして 128-bit（32文字 hex）のセッショントークンを生成。Cookie（`ap_sid`）または URL の `token` で検証。
4. **受信承認ゲート（Consent Gate）**:
   - Web や相手端末からのファイル送信要求、およびテキスト送信（`POST /api/text`）の到着時、アプリ画面上に送信元 IP・端末名と、ファイルなら一覧・合計サイズ、テキストなら文字数と先頭 200 文字の抜粋を表示し、ユーザーの「受け取る」タップまでデータ書き込みを行わない。テキストの全文は質問と一緒にメモリーだけに持ち、承認されたら受け取り済みの `TransferSession` として結果の画面に出す。クリップボードには書かず（［コピー］を押したときだけ）、ファイルにもログにも書かず、`GET /api/text` で返す物にも入れない。断られた・取り下げた質問の全文は捨て、受け取った文字は結果の画面を離れると捨てる。
   - 相手が切れたら質問は取り下げる。同じ相手から同じ中身（種類・名前・ファイルの名前/大きさ/種類、テキストは全文の SHA-256）が届き直したら、古い質問を取り下げて新しい方を末尾に置く。切れたかは待つ間 250ms ごとに調べる（`net/PeerConnection`）。EOF だけでは送る側だけ閉じた相手と区別できないので、応答の先頭 `HTTP/1.1 ` を 1 バイトずつ先に送り、書けなくなったら切れたとみなす（相手が受け取るバイト列は変わらない）。承認されたファイルは、許可を出す前にもう一度確かめる。送る側は、返事待ちの間に取り消したら接続を閉じる。
   - 質問は到着順に 1 つずつ出す（`ConsentQueue`）。待ち時間は到着からの合計 50 秒（順番待ちを含む。送る側の 60 秒より短くして、返事を返せるようにする）。同じ相手からは 2 件、全体では 5 件（表示中を含む）まで。超えたら待たせず「混雑」（`prepare` は `result: busy`、テキストは 429、LocalSend は 409）を返す。断り・時間切れはテキストでは 403（408 は使わない。ブラウザが自動で再送するため）。
   - 画面が裏にあるとき（`MainActivity` が前面にないとき）は通知（ID 1002、専用チャンネル）で知らせる。通知には送り主の名前と件数だけを出し、テキストの中身は出さない。聞ける側（リスナー）が無ければ待たずに断る。出た直後の 700ms はボタンを押せない（前の質問への 2 度押しで次を承認しないため）。
   - PIN がオフのとき、`GET /api/text` はこの端末のクリップボードを読まず、アプリで共有したテキストだけを返す（PIN オンのときは今までどおり端末のクリップボード）。
5. **Host / Origin ヘッダ検証 (DNS Rebinding / CSRF 遮断)**:
   - `Host` ヘッダがバインド中のローカル IP または `localhost` / `127.0.0.1` と一致しない場合は `403 Forbidden`。
6. **ファイル名サニタイズ (`FilenameSanitizer`)**:
   - `../`, `..\`, NULL バイト, 制御文字, OS 予約文字を除去し、単一ファイル名へ正規化。重複時は `name (1).ext` に自動採番。

### 2.3 アプリどうしの暗号化（1.1.0 から）

1. **方式**: TLS 1.2 と 1.3 だけ。OS の標準の TLS を使う。証明書は自己署名で、アプリの起動ごとに作り、保存しない（`core/SelfSignedCert`）。
2. **対象の版**: Android 4.1（API 16）以上（`core/TlsSupport`）。**4.1.1 は除く**（Heartbleed）。4.1〜4.3 は OS の乱数が弱いので、TLS を使う前に直す（`core/LegacyRandomFix`）。直せなければ暗号化しない。
3. **口**: 平文の口はそのまま残し、空いているポートに暗号化の口を開いて、`/api/info` の `tlsPort` で知らせる。暗号化の口で受ける道は `GET /api/info`・`POST /api/p2p/prepare`・`POST /api/upload-raw` だけ。送る側は承認の分と合わせて 2 本の接続を使い、ファイルは何個でも 1 本の接続で続けて送る。
4. **許可は口ごと**: 承認のあとに出す許可は、出した口でだけ使える（`core/UploadGrants`）。
5. **QR の指紋**: QR には `/?pin=<PIN>-<証明書の指紋 22 文字>` を入れる（PIN を入れない設定では `-` の前が空）。画面に文字で出すアドレスには入れない。指紋があるときは、証明書が合うまで何も送らない。1.0.0 はこの QR を読めて、平文で送る。
6. **送り方**（`core/LinkPolicy`）: 自分が対応しなければ平文。指紋があれば、暗号化して確認する（相手が対応しないと答えたら送らない）。指紋が無ければ、相手に `tlsPort` があれば暗号化、無ければ平文。
7. **平文に自動で落とさない**: 相手に聞けなかった、つながらない、握手できないときは失敗にする。指紋が無い相手で暗号化してつなげないときだけ「暗号化なしで送る」を出し、押したその 1 回だけ平文で送る。指紋が無いときも、1 回の送りの中で証明書が変わったら断る。
8. **画面**: 「暗号化・相手を QR で確認済み」は握手と照合が済んでから出す。
9. **防げないこと**: 一覧やアドレスで相手を選んだときは、相手を確かめない。間に割り込む者は、自分の証明書を出して中身を読むことも、「対応しない」と答えを書き換えて平文にさせること（画面には「暗号化なし」と出る）もできる。相手を確かめたいときは QR を読む。

---

## 3. 最小外部依存アーキテクチャ & レイヤー責務

### 3.1 外部ライブラリを最小にする実現方針

本プロジェクトは `app/build.gradle` における外部ランタイムライブラリを **ZXing core（QR の解読）の 1 件だけ** とする。それ以外の、従来 OSS で多用されていたライブラリは以下の通り自作 Pure Java 実装へ置き換える。

1. **ZXing (`com.google.zxing:core`) は解読だけに使う（生成は自作）**:
   - **例外（2026-11-21 の決定）**: 受け取る側が出した QR を、送る側の HopHutch で読んで直接送れるようにするため、QR の**解読**には ZXing core 2.3.0（Maven Central、Apache-2.0）を使う。ライブラリ無しで解読まで作ると 2,000 行以上になり、読める率が下がるおそれが大きい。2.3.0 は Kurakagi で古い端末まで動いた実績がある。使うのは `core` だけで、ZXing の `android` 側の部品（Barcode Scanner の画面など）は使わない。
   - `core/QrEncoder.java`: QR の**生成**は今までどおり自作。ISO/IEC 18004 規格に準拠した QR コード生成エンジン。
   - Byte mode, ECC Level M, Versions 1..10, GF(256)（多項式 0x11D）リード・ソロモン誤り訂正、全8パターンのマスク処理とペナルティ評価、フォーマット/バージョン BCH 符号化を内蔵。
   - UI 側 `QrBitmapHelper.java` で `boolean[][]` マトリクスを受け取り、標準 `android.graphics.Bitmap` / `Canvas` で整数スケーリング描画。
2. **JmDNS (`javax.jmdns:jmdns`) の完全排除**:
   - API 16+: Android 標準 `android.net.nsd.NsdManager` を `compat/Api16Discovery.java` でカプセル化。
   - API 9–15: 自作の最小限の mDNS（`net/LiteMdnsDiscovery.java`）と、`InterfaceAddress.getBroadcast()` によるサブネット指向性 UDP ブロードキャストビーコン（`net/UdpBroadcastBeacon.java`）を併用する（`compat/LegacyDiscoveryApi9.java`）。
3. **NanoHTTPD / OkHttp / Netty の完全排除**:
   - `java.net.ServerSocket` と `java.net.Socket` による軽量 HTTP/1.1 サーバー・クライアント（`core/HttpRequestParser.java`, `core/MultipartStreamParser.java`, `net/HttpPortalServer.java`, `net/DirectHttpClient.java`）を自作。
4. **JSON ライブラリの完全排除**:
   - `core/JsonMini.java`: 外部パーサなしで本アプリの API で必要なキー・バリュー、配列、文字列エスケープを処理する軽量 JSON パーサ/シリアライザを自作。

### 3.2 パッケージ構造と責務分離

主なファイル。全部は載せていない。

```text
io.github.drawerdev.lanshare
├── LanShareApp.java                   // Application サブクラス（状態保持・onLowMemory クリーンアップ）
│
├── core/                               // ★ Pure Java コア層（android.* インポート完全禁止・PC 単体テスト可）
│   ├── Utf8.java                       // UTF-8 エンコード/デコード・safe close ヘルパ
│   ├── TetherAddress.java              // テザリングのアドレスの見分け方・除くインターフェース名
│   ├── QrEncoder.java                  // 自作 ISO/IEC 18004 QR コードエンコーダ
│   ├── FilenameSanitizer.java          // パストラバーサル除去・ファイル名正規化・衝突回避
│   ├── MimeTypes.java                  // 受け取った MIME タイプを型/細かい型だけにする
│   ├── SecureTokenGenerator.java       // /dev/urandom 優先 CSPRNG PIN/Token 生成
│   ├── PinLockoutTracker.java          // IP 別 PIN 連続失敗追跡・60秒ロックアウト
│   ├── PinGate.java                    // PIN・セッショントークンの判定（ロックの確認・照合・数えるを 1 つの同期で）
│   ├── BeaconMessage.java              // UDP 発見ビーコンの中身（PIN・トークンは入れない）
│   ├── ConsentQueue.java               // 受信承認の待ち行列（到着順・合計 50 秒・件数上限）
│   ├── TextExchange.java               // テキスト受信の判断（承認後だけ 200）・GET /api/text の返し方・表示用の整形
│   ├── ReceivedText.java               // 結果の画面に出す文字かの判断・開ける URL か
│   ├── HttpRequestParser.java          // HTTP/1.1 リクエスト・ヘッダ・Cookie・Host/Origin 検証
│   ├── MultipartStreamParser.java      // 8KB〜32KB 固定バッファ multipart/form-data ストリームパーサ
│   ├── JsonMini.java                   // 軽量 JSON エンコーダ/デコーダ
│   ├── LinkPolicy.java                 // アプリどうしの送り方（暗号化・確認・送らない・平文）の判断
│   ├── TlsSupport.java                 // 暗号化を使う Android の版（§2.3。ほかに証明書・指紋・TLS の設定の部品）
│   ├── ContentDisposition.java         // ダウンロードのファイル名ヘッダー（ASCII の代わりの名前＋RFC 5987）
│   └── PortalHtmlBuilder.java          // 単一自己完結 HTML/CSS/JS ポータル（古いブラウザ対応は §5.3）
│
├── net/                                // ★ Android ネットワーク・プロトコル層
│   ├── HttpPortalServer.java           // ServerSocket + スレッドプール HTTP/1.1 サーバー
│   ├── DirectHttpClient.java           // 生 Socket HTTP/1.1 送信クライアント
│   ├── PeerLink.java                   // 相手への接続（平文か TLS。§2.3）
│   ├── PeerConnection.java             // 返事を待たせている相手がまだ居るかを調べる
│   ├── RangeFileSender.java            // Range (206) 対応ファイル送信（32bit off_t ガード）
│   ├── ActivityOutput.java             // ブラウザへ送っている間を「使用中」と知らせる
│   ├── UdpBroadcastBeacon.java         // サブネット指向性 UDP 発見ビーコン
│   ├── LiteMdnsDiscovery.java          // 最小限の mDNS（API 9–15）
│   ├── SubnetScanner.java              // 同じサブネットへの問い合わせ（マルチキャストが通らないとき）
│   └── LocalSendV2Compat.java          // 任意: LocalSend v2 平文 HTTP (53317) アダプタ
│
├── transfer/                           // ★ 転送セッション・バックグラウンド管理
│   ├── TransferSession.java            // 転送状態・キュー・進捗・キャンセル
│   ├── TransferItem.java               // ファイルメタデータ（Uri, File, サイズ, MIME）
│   ├── SendRoute.java                  // 相手の tlsPort を聞いて接続の形を決める
│   ├── ReceivedGroup.java              // まとめて出す受け取りの選び方と合計
│   ├── ConsentRequest.java             // 承認の質問の中身（ファイルまたはテキストの抜粋・不変）
│   ├── ConsentNotifier.java            // 画面が裏のときの承認通知（ID 1002）
│   ├── TransferEngine.java             // 転送進行・承認待ち・速度計算・StatFs 容量検査
│   └── TransferForegroundService.java // Service, WakeLock, WifiLock, API 35 onTimeout
│
├── compat/                             // ★ Dalvik VerifyError 回避用 API 世代別クラス
│   ├── ApiCompat.java                  // SDK_INT 判定ファサード
│   ├── Api11Clipboard.java             // API 11+ android.content.ClipboardManager
│   ├── Api12WifiLock.java              // API 12+ WIFI_MODE_FULL_HIGH_PERF
│   ├── Api16Discovery.java             // API 16+ android.net.nsd.NsdManager
│   ├── Api19Storage.java               // API 19+ SAF ACTION_OPEN_DOCUMENT
│   ├── Api23Network.java               // API 23+ ConnectivityManager.getLinkProperties
│   ├── Api23Permission.java            // API 23+ 実行時パーミッション
│   ├── Api26Notification.java          // API 26+ NotificationChannel
│   ├── ConsentNoticePort.java          // 承認通知の抽象（LegacyConsentNoticeApi9 / Api16ConsentNotice / Api26ConsentNotice）
│   ├── Api16Notification.java          // 転送の通知（API 16–25。6.0 で setLatestEventInfo が無くなったため）
│   ├── Api29MediaStore.java            // API 29+ MediaStore.Downloads (IS_PENDING)
│   ├── Api33Permission.java            // API 33+ POST_NOTIFICATIONS
│   ├── Api34Foreground.java            // API 34+ FOREGROUND_SERVICE_DATA_SYNC
│   ├── Api35ServiceTimeout.java        // API 35+ onTimeout クリーンアップ
│   ├── Api11Dialog.java                // API 11+ の窓を端末の見た目で出す
│   ├── OpenFile.java                   // 受け取ったファイルをほかのアプリで開く（API 24+ は content: の Uri だけ）
│   └── TetherSettings.java             // テザリングの設定の画面を開く（オンにはしない）
│
└── ui/                                 // ★ 標準 View + XML UI 層（240x320 QVGA 対応）
    ├── MainActivity.java               // 画面の移動・送る物・相手・受け取り・受け取るかの確認
    ├── TransferPanel.java              // 1 つの転送の表示（返事待ち・途中・結果）
    ├── SettingsPanel.java              // 設定（変えたらすぐ効く）
    ├── Rows.java                       // カードの中の行（item_row.xml）
    ├── RabbitView.java                 // 最初の画面の下から出るウサギ（アイコンの上半分を Path で描く）
    ├── UiLogic.java                    // 画面の判断のうち android に頼らない部分（PC で単体テスト）
    ├── IconView.java                   // 24×24 の線画を Path で描く View（画像ファイルなし）
    ├── CountdownView.java              // 返事を待つ残り秒の輪
    ├── ThemeHelper.java                // タグで明暗の配色を当てる
    ├── QrBitmapHelper.java             // QrEncoder マトリクスを Bitmap へシャープ描画
    ├── ScanActivity.java               // QR の読み取り
    └── LegacyFilePickerActivity.java   // API 9–18 用 Pure View ファイルブラウザ
```

---

## 4. Dalvik `VerifyError` 回避原則と API 世代別分岐マトリクス

### 4.1 `VerifyError` 回避原則

1. Android 2.3（Dalvik VM）は、クラス検証時に存在しない型を参照していると `VerifyError` / `NoClassDefFoundError` でアプリ全体をクラッシュさせる。
2. API > 9 のクラスはすべて `compat/ApiNN...` という名前の専用クラスに隔離する。
3. コアクラスや `MainActivity` からは `Build.VERSION.SDK_INT >= NN` の条件分岐を通った後でのみ、リフレクションまたは専用隔離クラスを呼び出す。
4. Java 8 構文上限を遵守し、古い Android に存在しない API（`java.time`, `java.util.stream`, API 19 `java.nio.charset.StandardCharsets`, `AutoCloseable` による try-with-resources）を一切使わない。

### 4.2 API 世代別分岐マトリクス（API 9〜36）

| API レベル | OS バージョン | 主要対応・隔離クラス |
| :--- | :--- | :--- |
| **API 9–10** | Android 2.3 | `NetworkInterface` 列挙、UDP 指向性ブロードキャスト、外部ストレージ直接 I/O (`Downloads/HopHutch`)、自前ファイルピッカー、`Handler` 経過時間補間 |
| **API 11–15** | Android 3.0–4.0.4 | `Api11Clipboard` による新クリップボード連携、`Api12WifiLock` による `WIFI_MODE_FULL_HIGH_PERF` |
| **API 16–18** | Android 4.1–4.3 | `Api16Discovery` による `NsdManager`（mDNS）併用 |
| **API 19–22** | Android 4.4–5.1 | `Api19Storage` による SAF `ACTION_OPEN_DOCUMENT`（複数選択対応） |
| **API 23–25** | Android 6.0–7.1 | `Api23Permission` によるストレージ権限要求、`Api23Network` による `getActiveNetwork()` + `getLinkProperties()` |
| **API 26–28** | Android 8.0–9.0 | `Api26Notification` による `NotificationChannel` 作成、5秒以内 `startForeground()`、`android:usesCleartextTraffic="true"` 必須 |
| **API 29–32** | Android 10–12L | `Api29MediaStore` による Scoped Storage (`MediaStore.Downloads` + `IS_PENDING`) 保存、システムのダークモードに合わせる（`ThemeHelper`） |
| **API 33** | Android 13 | `Api33Permission` による `POST_NOTIFICATIONS` 権限要求 |
| **API 34** | Android 14 | `Api34Foreground` による `FOREGROUND_SERVICE_DATA_SYNC` 型指定フォアグラウンドサービス |
| **API 35–36** | Android 15–16 | `Api35ServiceTimeout` / `Service.onTimeout(int startId, int fgsType)` による 24時間累計6時間制限の安全終了処理 |

---

## 5. UI/UX 設計：Android 標準 View + XML レイアウト & 240×320 対応

### 5.1 画面設計方針

- **標準 View のみ使用**: AndroidX や Material Components を使わず、`android.widget.*`（`ScrollView`, `LinearLayout`, `FrameLayout`, `TextView`, `Button`, `EditText`, `ListView`, `ImageView`, `ProgressBar`, `CheckBox` 等）と `res/layout/*.xml` で構築。
- **240×320（QVGA）画面完全対応**:
  - 全画面のメインフォームを `ScrollView` でラップし、画面の縦横比や仮想キーボード表示によるコンテンツ見切れを根絶。
  - QR コード表示 `ImageView` は固定サイズを避け、画面幅・高さに合わせた動的整数スケーリング（`QrBitmapHelper`）を採用。
  - 押す所（行・ボタン・スイッチの行・入力欄・スピナー）は高さ 48dp 以上。文字は補足でも 13sp 以上、本文 15sp、題 19sp。
  - 角丸はカード 14dp、ボタン 12dp。240×320 でも横にはみ出さない（長い名前は 1 行で省略、説明は折り返す）。
- **部品**: 絵は `IconView`（`VectorDrawable` は使わない。PNG が自動で作られるため）。オン・オフは `CheckBox` に `drawable/toggle.xml` を付ける。一覧は 1 枚のカードに行を並べて 1dp の線で区切り、行全体を 1 つのボタンにする。何を送るかは 2×2 のタイル、近くの端末は 1 台ずつのカードと「送る」ボタンにする。絵だけのボタンと状態の印には `contentDescription` を付ける。
- **1 画面に 1 つのこと**: 最初の画面は「送る」「受け取る」の 2 つだけにし、次の画面で物、その次で相手を聞く。
- **配置**: 中身は最大 460dp（横向きは 760dp）で左右中央（小さい画面は左右 16dp）。上の余白は画面の高さから決め（`UiLogic.topSpace`）、どの画面もほぼ同じ高さから始める。押す物は内容のすぐ下に置き、画面の下へ押しやらない。背の低くない画面では、何を送るか・文字・相手の題を中身の先頭の見出しにし、上のバーの題は空にする（転送の画面も空）。
- **UI 文字列管理**:
  - すべてのユーザー表示文字列を `res/values/strings.xml`（英語）と `res/values-ja/strings.xml`（日本語）で管理。コードや XML 内での文字列ハードコードは 0件とする。
- **「情報」の画面**:
  - 別の画面は作らず、設定の一番下に置く（版、公式の入手先と QR、通信の注意、エラー報告のコピー、ほかのアプリ、ライセンス）。URL はリンクにしない。QR は設定を最初に開いたときに作る。

**配色**（アイコンに合わせる）

| 役割 | 明るい | 暗い |
|---|---|---|
| 地 / 面 / 一段下の面 | #F6F6F7 / #FFFFFF / #F1F1F3 | #15171C / #1F2228 / #2A2D35 |
| 本文 / 補足 / 淡い文字 | #15171C / #5A5E68 / #666A75 | #F4F4F5 / #A9ADB7 / #9A9EA9 |
| オレンジの塗り / その上の文字 | #FB923C / #15171C | 同じ |
| オレンジ系の文字 / 水色系の文字 | #C2410C / #0369A1 | #FB923C / #38BDF8 |
| 成功 / 危険の文字 | #047857 / #B91C1C | #34D399 / #F87171 |

- オレンジの塗りの上の文字は黒（#15171C）にする。緑は「成功」と「動いている印」だけに使う。
- オレンジの塗りは主な操作だけ。相手の一覧では端末ごとの「送る」。
- 値は `colors.xml`・`ThemeHelper`・`PortalHtmlBuilder` の 3 か所で同じにし、テストが見張る。
- QR コードは黒（#15171C）と白（#FFFFFF）。

### 5.2 画面ビュー構成（`MainActivity` 内切替）

`activity_main.xml` は上のバー・内容・重ねる確認だけを持ち、画面は `panel_*.xml` を `<include>` する。どの画面も `ScrollView`（`fillViewport`）。上のバーは左に戻る（最初の画面では出さない）、題、右に 1 つ（最初の画面は設定、受け取る画面は「止める」）。

1. **最初の画面 (`panel_home`)**: 「送る」「受け取る」の大きなボタン（絵と文字は中央）、そのすぐ下に「この端末の名前: … 変える」の 1 行（設定へ）。残りの余白には下からウサギが顔を出す（`RabbitView`。横向きと、余白が足りないときは描かない。押せない）。進行中や未確認の転送は、ボタンの上に行で出す。選んだ物が残っていて送信中でなければ、その下（ボタンの上）に「選んだ物が残っています」と最初の物の名前・ほか N 個を出す（押すと相手の画面へ。［消す］で空にする。確認は出さない）。アプリを開いただけではサーバーを動かさない。
2. **何を送るか (`panel_what`)**: 2×2 のタイル（写真・動画（API 18 以下は写真）、ファイル（API 19+ は SAF、18 以下は `LegacyFilePickerActivity`）、受け取ったファイル、文字・URL。受け取った物が無ければ文字・URL が下の段いっぱい）。選ぶとすぐ相手の画面へ進む。開き方は 3 つ: 最初から（選ぶと入れ替え、戻ると最初の画面）、「選び直す」（入れ替え、戻ると相手の画面）、「追加する」（追加、戻ると相手の画面）。入れ替えは、送れる物が 1 個以上選ばれてから行う。物が残っていれば箱に、個数と量・最初の物の名前・ほか N 個、「このまま進む」、「上から選ぶと、入れ替わります」（追加のときは「追加されます」）を出す。
3. **文字 (`panel_text`)**: 入力欄と、その下に「貼り付け」「次へ」。`shared_text.txt` として送る。
4. **相手 (`panel_who`)**: 送る物の箱（個数と量、3 個まで（背の低い画面は 1 個）の一覧と ×、「ほか N 個を見る」、「選び直す」「追加する」）、近くの端末（端末ごとのカードの「送る」で送る。カードは押せない。既にある物は動かさず、新しい物は下に足す。IP は同じ名前が 2 つあるときだけ）、一覧にいないとき（相手の QR を読む・QR を見せて取りに来てもらう・アドレスを入力）。6 秒で 1 台も無ければ確かめることを出す。端末の検索はこの画面にいる間だけ。
5. **受け取る (`panel_receive`)**: 渡すのは「取りに来てもらう」（相手の画面の「QR を見せて取りに来てもらう」）から始めたときだけ。ほかの画面へ移ると止まる（始まったダウンロードは続く）。「取りに来てもらう」では QR の上（横長は右の列の一番上）に「渡す物」の箱（個数と量・最初の物の名前・ほか N 個と［やめる］、この画面を開いている間だけ渡せるという注意）を出し、「受け取る」では出さない。動いている印と自動停止の時間、QR・URL・PIN、IP が 2 つ以上なら選ぶ欄（種類付き）、VPN の注意。選んだアドレスがテザリングなら、QR の上につなぐ手順を出す。止まっていれば理由と「受け取りを始める」。使えるアドレスが無ければ「Wi-Fi につながっていません」とテザリングの案内・［テザリングの設定を開く］（サーバーが止まっているときだけ「受け取りを始める」も）。アプリはテザリングをオンにしない。この画面が前にある間は 2 秒ごとにアドレスの一覧（種類も）を調べ、変わったら描き直し、サーバーが動いていれば発見の登録をやり直す（サーバーは止めない）。
6. **転送 (`panel_transfer`)**: 1 つの転送を表示する。返事待ち（残り秒の輪）、途中（割合・量・残り時間・速さ・中止）、ボタンは横に並べて受け取った物の一覧より上、送り終わり、送れなかった理由と次にすること、受け取った物（押すと開く）。受け取った文字（ブラウザから届いた文字と、アプリから届いた 256 KiB 以下の `shared_text.txt`）は本文を最大 12 行出し、［コピー］（全文）と、全体が 1 つの http・https の URL のときだけ［開く］を付ける。アプリから届いた物はその下にファイルの行も出し、ブラウザから届いた物は行を出さない（保存していない。メモリーだけに持ち、結果の画面を離れると捨てる）。表示中の転送が別の物に変わるのは、押したときと、受け取ると答えたときだけ（送っている途中の画面は変えない）。受け取りが 2 件以上あれば、結果の画面は合計の題の下に相手ごとの見出しと受け取った物を古い順に並べる（途中の画面では、ほかの受け取りを一番下に並べる。分け方は `ReceivedGroup`）。結果を捨てるのは画面を離れるときで、一覧に並んだ終わった受け取りをまとめて捨てる（表示中が途中なら捨てない）。
7. **受け取るかの確認 (`overlay_consent`)**: 画面の中央の小窓（幅は最大 420dp）。相手、IP と残り秒、ファイル 5 件まで（テキストは抜粋と文字数、保存しないこと）、合計と保存先、「断る」「受け取る」。中身だけがスクロールし、ボタンは常に見える。
8. **設定 (`panel_settings`)**: 端末の名前、ポート番号、ブラウザに PIN を聞く、QR に PIN を入れる、自動で止める時間、画面の色、LocalSend とやりとりする（初期値 OFF）。一番下に「情報」（§5.1）。保存ボタンは無く、変えたらすぐ効く（名前とポートは画面を離れるときに保存）。
9. **レガシーファイル選択 (`LegacyFilePickerActivity`)**: API 9–18 用の `ListView`。複数選択、上のフォルダへ移動。

背の低い画面（高さ 560dp 未満）では最初の説明を隠し、QR と PIN を横に並べる。横長では、最初の画面の 2 つのボタン、相手の画面、受け取る画面を左右に分ける（作り直さず並べ替える）。

**アドレスの選び方**: 最初に選ぶのはインターネット接続を持つ Wi-Fi、次に有線。テザリングはインターフェースの名前だけでは決めない（ふつうの Wi-Fi が `wlan1` の端末がある）。API 23+ は、サイトローカルで `NET_CAPABILITY_INTERNET` を持つ `Network` のどれにも無い物をテザリングとし、携帯の回線のアドレスは候補から外す。API 9〜22 は、`WifiManager` の接続先と違うサイトローカルの物で、名前が `wlan`・`wl`・`softap`・`swlan`・`ap`・`rndis`・`usb`・`bt-pan` で始まる物。`eth`・`en`・知らない名前は LAN。`tun`・`ppp`・`rmnet`・`dummy`・`p2p`・`ccmni`・`pdp`・`wwan`・`v4-`・`clat` は候補にしない。

### 5.3 ブラウザの画面（`PortalHtmlBuilder`）と古いブラウザ

- **見た目**: CSS 変数の前に必ず固定の値（明るい配色）を書く。余白は flexbox の `gap` を使わず `margin` で取る。flex の無いブラウザでは縦に並ぶ。CSS 変数の無いブラウザでは、効かない配色の切り替えボタンを隠し、ダウンロードの矢印は「保存」の文字にする（矢印の字形が無い端末があるため）。
- **JavaScript**: ES5 の範囲で書く。`.catch(` は使わない（Android 2.3 では構文エラーになり、スクリプト全体が止まる）。`localStorage`・`sessionStorage` は例外を投げてもよいように包む。`XMLHttpRequest` は `onreadystatechange` で終わりを見る。
- **読み直し**: Android 2.3 の標準ブラウザは、小分けに届いたページの継ぎ目で 1 文字を落とすことがある（エミュレーターで約 8 回に 1 回）。2.x だけ、読み込みのあとにスクリプトの長さを比べ、欠けていたら読み直す（続けて 5 回まで）。
- **送れないブラウザ**: ファイルの欄が無効、`FormData` か `files` が無いブラウザには、欄の代わりに「この端末からは送れません」と出す。機能の有無では分からない Windows Phone 7〜8.0 と、Android 4.4〜4.4.2 の WebView（欄を押しても反応しない不具合）は User-Agent で見分ける。受け取りとテキストは使える。
- **送信中**: 承認待ちから終わり（失敗・中断を含む）まで「終わるまでこの画面を開いたままに」と出す。
- **ファイル名**: `Content-Disposition` は ASCII の代わりの `filename` と `filename*`（RFC 5987）を出す。ASCII だけの名前では `filename*` を付けない。古い Android の標準ブラウザは `filename` の後ろに何か続くと名前を読めず、URL の最後の部分を使うので、画面のリンクは `/api/download/<名前>?id=…` にする（サーバーは `id` だけを見る）。
- **コピー**: `execCommand('copy')` が `true` のときだけ成功と出す。失敗したら文字を選んだ欄と手でコピーする案内を出す。古い Android の標準ブラウザはコピーせずに `true` を返すので信じない。

---

## 6. OOM 回避ストリーミング＆ファイル I/O 設計

### 6.1 固定バッファ ストリーミング

- **メモリ消費量 O(1)**: 2GB 以上の大容量ファイル送受信時でも、Java ヒープを圧迫しないよう **8KB〜32KB 固定バッファ** でソケットからストレージへ直接パイプ。
- **ヒープ事前割り当て禁止**: `ByteArrayOutputStream` への全体蓄積や `byte[]` 一括読み込みは厳禁。
- **スライド窓境界検出 (`MultipartStreamParser`)**:
  - `multipart/form-data` の境界（boundary）検索において、バッファ末尾の境界跨ぎを考慮したリングバッファ方式により、メモリ割り当てゼロで安全にファイルを切り出す。
- **ZIP ストリーミング配信**:
  - 複数ファイルの一括ダウンロード時は、メモリ蓄積を行わず `ZipOutputStream`（`DEFLATED` の無圧縮、`Deflater.NO_COMPRESSION`）でソケットへ直接書き出し。

### 6.2 ストレージ I/O 境界対応

- **API 9–28**: `Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)/HopHutch` へ保存（前の `PocketHop` のフォルダは動かさず、新しい方にファイルが無い間は「受け取ったファイル」に使う）。`StatFs` による空き容量チェックおよび FAT32 4GiB 制限警告。
- **API 29+**: `MediaStore.Downloads` へ `IS_PENDING = 1` で挿入し、ストリーミング書き込み完了後に `IS_PENDING = 0` へ更新。中断時はゴミファイルを確実に削除。

---

## 7. ビルド構成・環境・署名仕様

### 7.1 ビルドツールチェーン

- **Gradle**: 8.13（ラッパー同梱: `gradlew`, `gradlew.bat`, `gradle/wrapper/`）
- **Android Gradle Plugin (AGP)**: `8.13.2`
- **JDK**: Java 21（`JavaVersion.VERSION_1_8` コンパイル互換）
- **Android SDK**: `compileSdk 36`, `minSdk 9`, `targetSdk 36`
- **デシュガリング**: `coreLibraryDesugaringEnabled false`（外部 desugar_jdk_libs 不使用）

### 7.2 署名構成（v1 JAR 署名必須）

- Android 7.0 未満（API 9–23）へのインストールには **APK 署名スキーム v1（JAR 署名）が必須**。
- `signingConfigs` において `enableV1Signing = true`, `enableV2Signing = true`, `enableV3Signing = true` を設定。
- リリース署名鍵はリポジトリ外（`~/.gradle/gradle.properties` または環境変数 `POCKETHOP_*`）から取得し、秘密情報のリポジトリ混入を防止。
