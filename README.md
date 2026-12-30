<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="">
</p>

<h1 align="center">PocketHop (ポケットホップ)</h1>

<p align="center">
  Send files and text over Wi-Fi, between old and new Android phones.<br>
  同じ Wi-Fi で、ファイルと文字を送る。古い端末でも、新しい端末でも。
</p>

<p align="center">
  <strong>Free · No ads · Local network only · Android 2.3–17 · 0.4 MB · GPL-3.0-or-later</strong>
</p>

<p align="center">
  <a href="https://github.com/drawerdev/pockethop/releases/latest"><strong>Download APK</strong></a>
  &nbsp;·&nbsp;
  <a href="https://drawerdev.github.io/#pockethop"><strong>Website</strong></a>
  &nbsp;·&nbsp;
  <a href="#日本語"><strong>日本語</strong></a>
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="23%" alt="First screen">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="23%" alt="Choosing which phone to send to">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="23%" alt="Receiving, with a QR code for browsers">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="23%" alt="Asking before anything is saved">
</p>

<p align="center">
  <sub>Screenshots: Sony Xperia acro HD (SO-03D), Android 4.0.4. From the left: the first screen, choosing which phone to send to, receiving, and the question before anything is saved. The photos are made up.</sub>
</p>

---

## English

PocketHop sends files and text between devices on the same Wi-Fi, on Android 2.3–17.
The other device can use PocketHop too, or just a web browser.
It is written in plain Java with the standard Android View toolkit, so it runs on very old phones as well as new ones.

- Send photos, videos, any other files, and text.
- Nearby phones with PocketHop show up by themselves. If one does not, scan its QR code or type its address.
- No app on the other side? Open the address or scan the QR code, and send or fetch in the browser.
- Nothing is saved until you accept it. You see who is sending and what.
- No ads, no tracking, no account. It does not use any server on the internet.
- English and Japanese.

### Download

Get it from <https://drawerdev.github.io/> or this repository's Releases.
Each release lists the APK's SHA-256 and the signing certificate's SHA-256 fingerprint.
Copies from anywhere else may be fake.

On Android 2.x–4.x, download the APK on a PC or another phone, then copy it to the device.

### How to use

**Between two phones with PocketHop**

1. On the receiving phone, open "Receive".
2. On the sending phone, tap "Send", pick what to send, then tap the other phone in the list.
3. On the receiving phone, tap "Accept". Files are saved to `Downloads/PocketHop`.

**With a PC, an iPhone or any device with a browser**

1. In PocketHop, open "Receive".
2. On the other device, scan the QR code or type the address shown (such as `http://192.168.1.50:8080`), and enter the PIN if asked.
3. Send files or text to the phone from that page.

To hand over files the other way, tap "Send", pick them, and choose "Show a QR code for them to fetch". They can fetch the files only while that screen is open. Switching to another app is fine.

LocalSend: turn on "Exchange with LocalSend" in Settings, and turn encryption off in the other LocalSend.

### Without Wi-Fi

1. On one Android phone, turn on tethering (the Wi-Fi hotspot).
2. Connect the other device to it.
3. Open "Receive", then scan its QR code or pick it from the list.

The internet is not needed. The transfer itself uses no mobile data, but other apps on the connected device may use it.
On some phones, mobile plans and Android versions, tethering cannot be turned on, or the other device does not stay connected, without a SIM or mobile data. Then turn on tethering on the other phone instead, or turn on mobile data.

### If it does not connect

1. Connect both devices to the same Wi-Fi, and open "Receive" on the other one.
2. Not in the list? Scan the QR code, or type the address and port.
3. Turn off any VPN, or exclude PocketHop from it.
4. Some routers, and most guest or public Wi-Fi, block devices from reaching each other. Then neither the QR code nor the address works. Use another Wi-Fi, or tethering (see "Without Wi-Fi").

### Designed for

Runs on Android 2.3, 3.x, 4.0, 4.1, 4.2, 4.3, 4.4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16 and 17 (Gingerbread, Honeycomb, Ice Cream Sandwich, Jelly Bean, KitKat, Lollipop and later). One APK.

| | |
|---|---|
| minSdk | 9 (Android 2.3) |
| targetSdk | 36 (Android 16) |

Devices without the app join with their web browser. One side must be an Android phone with PocketHop.

| Other device | Made to work with |
|---|---|
| iPhone, iPad | iOS 12 and later (Safari) |
| Windows Phone | 8.1 and Windows 10 Mobile |
| BlackBerry 10 | 10.2.1 and later |
| PC | current Chrome, Edge or Firefox |

Older versions may work in part, but are not supported. "Made to work with" is not "tested": what the author has tried is in the table further down.

### Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Android requires it for any network connection, including inside your Wi-Fi. PocketHop only talks to devices on the local network. |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Finding this phone's address on the Wi-Fi, and noticing a VPN. |
| `CHANGE_WIFI_MULTICAST_STATE` | Finding nearby devices. |
| `WAKE_LOCK` | Keeping a transfer going when the screen turns off. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Keeping a transfer going when you leave the app. |
| `POST_NOTIFICATIONS` | Showing progress, and asking whether to accept something while the app is in the background (Android 13 and later). |
| `CAMERA` | Scanning the other phone's QR code. Optional; you can pick from the list or type the address. |
| `WRITE_EXTERNAL_STORAGE` | Saving received files. Android 9 and older only. |
| `READ_EXTERNAL_STORAGE` | Reading the files you pick. Android 12L and older only. |

### Security: what PocketHop protects and what it cannot

| What | How | What it cannot protect against |
|---|---|---|
| Unwanted files and text | Nothing is written until you tap "Accept". With no answer within 50 seconds, it is declined. | Accepting something you should not. Check who it is from. |
| The browser page | A 4-digit PIN, on by default. Five wrong PINs in a row lock that address out for 60 seconds. | The PIN is a simple lock against someone on the same Wi-Fi opening the page. **It is not encryption.** Anyone who enters it can fetch the files you offered and read the text on this phone's clipboard. |
| The connection | It stays inside your local network, and stops by itself after 15 idle minutes (you can change this). | **Transfers are not encrypted.** Someone who can watch the network can see the files, the text and the PIN. Use a Wi-Fi you trust, not a public one. |

Why no encryption: Android 2.3 cannot make a connection that current browsers accept, and a self-made certificate would show a full-page warning on every device.

### Tested by the author

| Device | System | How | What was checked | Date |
|---|---|---|---|---|
| Sony Xperia arc (SO-01C) | Android 2.3.4 | real phone | Sending text to another phone. Photos were not tried (no SD card). | 2026-12 |
| Sony Xperia acro HD (SO-03D) | Android 4.0.4 | real phone | Sending to and receiving from another phone, receiving from a PC. In the stock browser: the PIN, saving a photo and sending one (the page was served by the same phone). The files from the PC and the browser matched. | 2026-12 |
| Kyocera KYT31 | Android 5.1 | real device | Sending to and receiving from another phone | 2026-12 |
| Vodafone VFD 200 | Android 5.1 | real phone | Sending to and receiving from another phone, receiving from a PC. The files matched. | 2026-12 |
| Sony Xperia XZ2 | Android 15 (custom ROM) | real phone | Sending to and receiving from other phones, receiving from a PC, sending to a PC's browser, accepting from the notification. The files matched. | 2026-12 |
| Google Pixel 6 | Android 17 | real phone | Sending to and receiving from another phone. The files matched. | 2026-12 |
| iPod touch (6th generation) | iOS 12.5.8 | real device | In the browser: saving a photo, a PDF and a ZIP from the Pixel 6, and sending a photo over its hotspot | 2026-12 |
| BlackBerry Classic, BlackBerry Q10 | BlackBerry 10.3.3 (modified) | real phones | In the browser: sending and receiving, also over the hotspot of the Pixel 6 | 2026-12 |
| SoftBank 503LV (Lenovo) | Windows 10 Mobile 1709 (modified) | real phone | In the browser: sending and receiving, also over the hotspot of the Pixel 6 | 2026-12 |
| Emulator | Android 2.3.7, 4.4.2 | emulator | The page in the stock browser | 2026-12 |

Not checked on a real phone yet: photos, files and the browser page on Android 2.3, Android 4.1–4.4 and 6–14, notifications turned off on Android 13 and later, iOS 13 and later, and Windows Phone 8.1. Android 3.x has not been checked at all.

The app itself also ran on BlackBerry 10, but that is not supported. The default port 8080 could not be used there, and it worked after changing the port in Settings.

Known limits of old browsers: the stock browser of Android 4.4–4.4.2 cannot pick files, so it can only receive files and exchange text. The one of Android 2.3 changes Japanese file names when saving.

### Reports from users

| Device | Android | Result | Report | Date |
|---|---|---|---|---|
| — | — | — | — | — |

Does it work on your phone? Tell us with the "Device report" issue form, or the form at <https://drawerdev.github.io/>.

### Build

Requirements: JDK 21 and the Android SDK (set `sdk.dir` in `local.properties`
or the `ANDROID_HOME` environment variable).

```sh
./gradlew assembleDebug
./gradlew test
./gradlew lint
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
The debug build installs as `io.github.drawerdev.lanshare.debug`, next to the release build.
How it works inside is described in [DESIGN.md](DESIGN.md) (Japanese).

### Report a problem

Use "Copy error report" at the bottom of Settings, then open an issue at
<https://github.com/drawerdev/pockethop/issues>.

Found a security problem? Please do not open a public issue. See [SECURITY.md](.github/SECURITY.md).

### License

GPL-3.0-or-later. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

AI is used in development.

### Other apps by drawerdev

- [Mataoto](https://github.com/drawerdev/mataoto) — A music player worth looking at. Turns an old phone into a dedicated player. (Android 5.0–17. For Android 2.1–4.4 or slow phones up to Android 14: [Mataoto Lite](https://github.com/drawerdev/mataotolite))
- [Kurakagi](https://github.com/drawerdev/kurakagi) — An offline two-factor authenticator (TOTP) for old and new Android phones. (Android 2.1–17)
- [HauntChat](https://github.com/drawerdev/hauntchat) — AI chat for old and new Android phones. Start free, or bring your own key. (Android 2.3–17, BlackBerry 10)
- [TrailPocket](https://github.com/drawerdev/trailpocket) — Offline map, search and walking or cycling routes for old and new Android phones. (Android 4.4–17)

See <https://drawerdev.github.io/> for the full list.

### Support

If you like the app, you can support drawerdev on [OFUSE](https://ofuse.me/drawerdev) (optional, changes nothing in the app).

---

## 日本語

PocketHop（ポケットホップ）は、同じ Wi-Fi の端末どうしで、ファイルや文字を送るアプリです。Android 2.3〜17 で動きます。
相手は PocketHop でも、ふつうのブラウザでもかまいません。
Java と Android の標準の部品（View）だけで書いているので、とても古い端末でも、新しい端末でも動きます。

- 写真・動画・そのほかのファイルと、文字を送れます。
- 近くの PocketHop は自動で一覧に出ます。出ないときは、相手の QR を読むか、アドレスを入力します。
- 相手にアプリが無くても、アドレスか QR を開けば、ブラウザで送ったり受け取ったりできます。
- 「受け取る」を押すまで、何も保存しません。だれから何が届くかを見て決められます。
- 広告・追跡・アカウント登録なし。インターネットのサーバーは使いません。
- 英語と日本語。

### 入手

<https://drawerdev.github.io/> か、このリポジトリの Releases から入れてください。
各リリースに、APK の SHA-256 と、署名の証明書の指紋（SHA-256）を載せています。
ほかの場所から入れたものは、偽物の可能性があります。

Android 2.x〜4.x では、PC や別のスマホで APK を保存してから、端末へ送ってください。

### 使い方

**PocketHop を入れた 2 台で**

1. 受け取る側で「受け取る」を開きます。
2. 送る側で「送る」を押し、送る物を選び、一覧から相手を押します。
3. 受け取る側で「受け取る」を押します。ファイルは `Downloads/PocketHop` に入ります。

**PC・iPhone など、ブラウザのある端末と**

1. PocketHop で「受け取る」を開きます。
2. 相手の端末で QR を読むか、画面のアドレス（`http://192.168.1.50:8080` のような物）を開きます。聞かれたら PIN を入れます。
3. そのページから、ファイルや文字をスマホへ送ります。

反対にファイルを渡すときは、「送る」で選んでから「QR を見せて取りに来てもらう」を押します。渡せるのは、その画面を開いている間だけです。ほかのアプリに切り替えても続きます。

LocalSend とは、設定の「LocalSend とやりとりする」をオンにし、相手の LocalSend で暗号化を切ると使えます。

### Wi-Fi が無い所で

1. 片方の Android でテザリングをオンにします。
2. もう片方をそれにつなぎます。
3. 「受け取る」を開き、QR を読むか一覧から選びます。

インターネットは要りません。転送そのものはモバイル通信を使いませんが、つないだ端末のほかのアプリは使うことがあります。
端末・契約・Android の版によっては、SIM やモバイル通信が無いと、テザリングをオンにできなかったり、つながらなかったりします。そのときは、もう片方の端末でテザリングをオンにするか、モバイル通信を入れてください。

### つながらないとき

1. 2 台とも同じ Wi-Fi につなぎ、相手で「受け取る」を開きます。
2. 一覧に出ないときは、QR を読むか、アドレスとポートを入力します。
3. VPN を切るか、VPN の設定で PocketHop を外します。
4. ルーターによっては、また来客用や公共の Wi-Fi の多くは、端末どうしの通信を止めています。そのときは QR でもアドレスでもつながりません。別の Wi-Fi か、テザリングを使ってください（「Wi-Fi が無い所で」）。

### 設計の対象

Android 2.3・3.x・4.0・4.1・4.2・4.3・4.4・5・6・7・8・9・10・11・12・13・14・15・16・17 で動くように作っています（Gingerbread・Honeycomb・Ice Cream Sandwich・Jelly Bean・KitKat・Lollipop 以降）。APK は 1 本です。

| | |
|---|---|
| minSdk | 9（Android 2.3） |
| targetSdk | 36（Android 16） |

アプリの無い端末は、ブラウザで参加します。どちらか片方は、PocketHop を入れた Android が要ります。

| 相手の端末 | 動くように作っている版 |
|---|---|
| iPhone・iPad | iOS 12 以降（Safari） |
| Windows Phone | 8.1 と Windows 10 Mobile |
| BlackBerry 10 | 10.2.1 以降 |
| PC | 今の Chrome・Edge・Firefox |

これより古い版は、一部だけ動くことがありますが、対象にしていません。この表は「確かめた」という意味ではありません。作者が試した物は、下の「作者が確かめた範囲」にあります。

### 権限

| 権限 | 使う理由 |
|---|---|
| `INTERNET` | Wi-Fi の中の通信にも、Android ではこの権限が要ります。PocketHop が通信するのは、同じ LAN の端末とだけです。 |
| `ACCESS_NETWORK_STATE`・`ACCESS_WIFI_STATE` | この端末の Wi-Fi の中のアドレスを調べる。VPN に気づく。 |
| `CHANGE_WIFI_MULTICAST_STATE` | 近くの端末をさがす。 |
| `WAKE_LOCK` | 画面が消えても、送受信を続ける。 |
| `FOREGROUND_SERVICE`・`FOREGROUND_SERVICE_DATA_SYNC` | アプリを離れても、送受信を続ける。 |
| `POST_NOTIFICATIONS` | 進み具合を出す。アプリが裏にあるときに、受け取るかを聞く（Android 13 以降）。 |
| `CAMERA` | 相手の QR を読む。使わなくても、一覧から選ぶか、アドレスを入力できます。 |
| `WRITE_EXTERNAL_STORAGE` | 受け取ったファイルを保存する。Android 9 以前だけ。 |
| `READ_EXTERNAL_STORAGE` | 選んだファイルを読む。Android 12L 以前だけ。 |

### 安全について（守れることと、守れないこと）

| 何を | どう守るか | 守れないこと |
|---|---|---|
| 覚えのないファイルや文字 | 「受け取る」を押すまで何も書き込みません。50 秒返事が無ければ断ります。 | 自分で受け取ってしまった物。だれからかを見てください。 |
| ブラウザのページ | 4 桁の PIN（最初からオン）。続けて 5 回まちがえると、そのアドレスを 60 秒止めます。 | PIN は、同じ Wi-Fi の人がページを開くのを防ぐ簡単な鍵です。**暗号化ではありません。** PIN を入れた人は、渡そうとしているファイルを受け取り、この端末のクリップボードの文字を読めます。 |
| 通信 | LAN の外へは出ません。15 分使わなければ自動で止まります（変えられます）。 | **通信は暗号化されません。** 通信をのぞける人には、ファイル・文字・PIN が見えます。公共の Wi-Fi ではなく、信用できる Wi-Fi で使ってください。 |

暗号化しない理由: Android 2.3 は、今のブラウザが受け付ける暗号化の通信ができません。自作の証明書では、どの端末でも画面いっぱいの警告が出ます。

### 作者が確かめた範囲

| 機種 | OS | 確かめ方 | 何を確かめたか | 日付 |
|---|---|---|---|---|
| Sony Xperia arc（SO-01C） | Android 2.3.4 | 実機 | ほかのスマホへ文字を送る。写真は試していません（SD カードが無いため） | 2026-12 |
| Sony Xperia acro HD（SO-03D） | Android 4.0.4 | 実機 | ほかの端末との送り・受け取り、PC からの受け取り。標準のブラウザで、PIN・写真の保存・写真の送り（ページを出したのも同じ端末）。PC とブラウザの分は中身も一致 | 2026-12 |
| 京セラ KYT31 | Android 5.1 | 実機 | ほかの端末との送り・受け取り | 2026-12 |
| Vodafone VFD 200 | Android 5.1 | 実機 | ほかのスマホとの送り・受け取り、PC からの受け取り。中身も一致 | 2026-12 |
| Sony Xperia XZ2 | Android 15（カスタム ROM） | 実機 | ほかのスマホとの送り・受け取り、PC からの受け取り、PC のブラウザへの送り、通知からの受け取り。中身も一致 | 2026-12 |
| Google Pixel 6 | Android 17 | 実機 | ほかのスマホとの送り・受け取り。中身も一致 | 2026-12 |
| iPod touch（第 6 世代） | iOS 12.5.8 | 実機 | ブラウザで、Pixel 6 から写真・PDF・ZIP を保存。Pixel 6 のテザリングで写真を送る | 2026-12 |
| BlackBerry Classic・BlackBerry Q10 | BlackBerry 10.3.3（改造あり） | 実機 | ブラウザでの送り・受け取り。Pixel 6 のテザリングでも | 2026-12 |
| SoftBank 503LV（Lenovo） | Windows 10 Mobile 1709（改造あり） | 実機 | ブラウザでの送り・受け取り。Pixel 6 のテザリングでも | 2026-12 |
| エミュレーター | Android 2.3.7・4.4.2 | エミュレーター | 標準のブラウザでのページ | 2026-12 |

実機ではまだ確かめていないもの: Android 2.3 での写真・ファイル・ブラウザのページ、Android 4.1〜4.4・6〜14、Android 13 以上で通知を許可しないとき、iOS 13 以降、Windows Phone 8.1。Android 3.x はまったく確かめていません。

BlackBerry 10 では、アプリそのものも動きましたが、対象にはしていません。最初のポート 8080 は使えず、設定で番号を変えると動きました。

古いブラウザで分かっている制限: Android 4.4〜4.4.2 の標準のブラウザはファイルを選べないので、ファイルの受け取りと文字のやりとりだけができます。Android 2.3 の標準のブラウザは、保存するときに日本語のファイル名を変えます。

### 利用者の報告

| 機種 | Android | 結果 | 報告 | 日付 |
|---|---|---|---|---|
| — | — | — | — | — |

お使いの端末で動きましたか？ Issue の「動作の報告」か、<https://drawerdev.github.io/> のフォームで知らせてください。

### ビルド

必要なもの: JDK 21 と Android SDK（`local.properties` の `sdk.dir` か、環境変数 `ANDROID_HOME` で場所を指定）。

```sh
./gradlew assembleDebug
./gradlew test
./gradlew lint
```

APK は `app/build/outputs/apk/debug/app-debug.apk` にできます。
デバッグ版は `io.github.drawerdev.lanshare.debug` として、配布版とは別に入ります。
中の作りは [DESIGN.md](DESIGN.md) に書いています。

### 問題の報告

設定の一番下の「エラー報告をコピー」を押してから、
<https://github.com/drawerdev/pockethop/issues> に書いてください。

セキュリティの問題は、公開の issue に書かず、[SECURITY.md](.github/SECURITY.md) の方法で知らせてください。

### ライセンス

GPL-3.0-or-later。[LICENSE](LICENSE) と [NOTICE](NOTICE) を見てください。

開発に AI を使っています。

### drawerdev のほかのアプリ

- [Mataoto](https://github.com/drawerdev/mataoto) — 眺めて楽しい音楽プレイヤー。古いスマホを音楽専用機に。（Android 5.0〜17。4.4 以前か、動作が重い 14 までの端末は [Mataoto Lite](https://github.com/drawerdev/mataotolite)）
- [Kurakagi](https://github.com/drawerdev/kurakagi) — 通信しない 2 段階認証（TOTP）。古い端末でも、新しい端末でも。（Android 2.1〜17）
- [HauntChat](https://github.com/drawerdev/hauntchat) — 古い端末でも、新しい端末でも使える AI チャット。無料で始められます。自分のキーも使えます。（Android 2.3〜17、BlackBerry 10）
- [TrailPocket](https://github.com/drawerdev/trailpocket) — 通信しない地図。検索と、徒歩・自転車の道案内も。（Android 4.4〜17）

一覧は <https://drawerdev.github.io/> にあります。

### 応援

気に入ったら、[OFUSE](https://ofuse.me/drawerdev) で drawerdev を応援できます（任意。アプリの機能は変わりません）。
