<p align="center">
  <img src="art/readme/hero.jpg" width="100%" alt="HopHutch, an app for Android 2.3–17. An Android phone shows a QR code. A PC, a BlackBerry, a Windows Phone and an iPhone have its page open in a browser.">
</p>

<h1 align="center">HopHutch (ホップハッチ)</h1>

<p align="center">
  <strong>iPhone, PC, BlackBerry 10, Windows Phone: connect them all to one Android phone.</strong><br>
  Send photos, videos, ZIP, APK and other files, and text. Free, no ads, no account.
</p>

<p align="center">
  <a href="https://github.com/drawerdev/hophutch/releases/latest"><img src="art/readme/download.svg" height="64" alt="Download APK. Android 2.3–17, BlackBerry 10, 0.5 MB"></a>
</p>

<p align="center">
  <a href="https://drawerdev.github.io/hophutch/">Website</a>
  &nbsp;·&nbsp;
  <a href="https://drawerdev.github.io/news/">What's new</a>
  &nbsp;·&nbsp;
  <a href="#日本語"><strong>日本語</strong></a>
</p>

<br>

<img src="art/readme/one-phone.jpg" width="50%" align="right" alt="The Android phone shows a QR code, and an iPhone has opened its page in a browser">

### Only one phone needs the app

Tap "Receive" to show a QR code. An iPhone, a PC, a BlackBerry 10 phone or a Windows Phone opens the page in its browser, then sends or fetches files.

It works over the same Wi-Fi. No Wi-Fi around? Use the phone's own tethering: HopHutch needs no SIM, no mobile data and no internet. [Without Wi-Fi](#without-wi-fi)

<br clear="both">

<img src="art/readme/accept.jpg" width="50%" align="left" alt="The phone asks whether to accept three photos">

### Nothing is saved until you accept

You see who is sending and what, then tap "Accept". With no answer within 50 seconds, it is declined.

Transfers with a browser are not encrypted, so use a Wi-Fi you trust. [What is encrypted](#security-what-hophutch-protects-and-what-it-cannot)

<br clear="both">

<img src="art/readme/old-phones.jpg" width="50%" align="right" alt="The first screen of HopHutch, with Send and Receive">

### Old phones and new ones

One 0.5 MB APK for Android 2.3 to 17. Checked on [11 real phones and tablets](#tested-by-the-author), from Android 2.3.4 to 17.

It needs no Google Play, no account and no server on the internet.

<br clear="both">

<p align="center"><sub>The app screens are from a Sony Xperia acro HD (Android 4.0.4). The browser pages are the real page of HopHutch 1.1.0, captured at each screen size. The devices and address bars are drawn. The photos are made up.</sub></p>

---

## English

HopHutch turns one Android phone into a meeting point for all your devices.
An iPhone, a PC, a BlackBerry and a Windows Phone can each open its page in a web browser, then send all kinds of files to it or fetch them from it. They need no app.
Old or new does not matter: the phone in the middle can run anything from Android 2.3 to 17, or BlackBerry 10.

### How to use

**With a PC, an iPhone or any device with a browser**

1. In HopHutch, open "Receive".
2. On the other device, scan the QR code or type the address shown (such as `http://192.168.1.50:8080`), and enter the PIN if asked.
3. Send photos, videos, other files or text to the phone from that page.

To hand over files the other way, tap "Send", pick them, and choose "Show a QR code for them to fetch". They can fetch the files only while that screen is open. Switching to another app is fine.

**Between two phones with HopHutch**

1. On the receiving phone, open "Receive".
2. On the sending phone, tap "Send", pick what to send, then tap the other phone in the list.
3. On the receiving phone, tap "Accept". Files are saved to `Downloads/HopHutch`.

### Download

Get it from <https://drawerdev.github.io/> or this repository's Releases.
Each release lists the APK's SHA-256 and the signing certificate's SHA-256 fingerprint.
Copies from anywhere else may be fake.

On Android 2.x–4.x, download the APK on a PC or another phone, then copy it to the device.

### Which devices can join

| Device | What it needs | Send to the phone | Fetch from the phone |
|---|---|---|---|
| Android 2.3–17, BlackBerry 10 | HopHutch | Yes | Yes |
| iPhone, iPad | a browser | Yes | Yes |
| PC | a browser | Yes | Yes |
| Windows Phone 8.1, Windows 10 Mobile | a browser | Yes | Yes |
| BlackBerry 10 | a browser (or HopHutch) | Yes | Yes |

- **Several devices at once.** Two phones can send at the same time, and you are asked about each one. Show one QR code, and several devices can fetch the same files.
- **No Wi-Fi around? The phone can be the Wi-Fi too.** Turn on its tethering and connect the others. The author connected an iPod touch, a BlackBerry 10 phone and a Windows 10 Mobile phone to one Pixel 6 this way.
- **From one device to another**, for example iPhone to PC: receive the file on the phone, then hand it over to the PC.

### More it can do

- **All kinds of files:** photos, videos, music, PDF, ZIP and other archives, APK, text files and more. You can send plain text too, such as a link.
- Between phones with HopHutch, the other phone shows up by itself. If it does not, scan its QR code or type its address.
- Nothing is saved until you accept it. You see who is sending and what.
- **Encrypted between two phones with the app:** when both have HopHutch 1.1 or later and Android 4.1 or later (except 4.1.1). What is and is not encrypted: [Security](#security-what-hophutch-protects-and-what-it-cannot).
- **Works without Google.** It does not need Google Play, Google Play services or a Google account.
- **Phones and tablets**, upright or sideways.
- No ads, no tracking, no account. It does not use any server on the internet.
- English and Japanese.

### Without Wi-Fi

1. On one Android phone, turn on tethering (the Wi-Fi hotspot).
2. Connect the other device to it.
3. Open "Receive", then scan its QR code or pick it from the list.

HopHutch needs no SIM, no mobile data and no internet for this. The author has tried it with the SIM taken out. If mobile data is on, other apps on the connected device may use it.
On some phones, mobile plans and Android versions, tethering cannot be turned on, or the other device does not stay connected, without a SIM or mobile data. Then turn on tethering on the other phone instead, or turn on mobile data.

### If it does not connect

1. Connect both devices to the same Wi-Fi, and open "Receive" on the other one.
2. Not in the list? Scan the QR code, or type the address and port.
3. Turn off any VPN, or exclude HopHutch from it.
4. "Could not start"? Another app may be using port 8080. Change "Port number" in Settings, for example to 8081. The author's BlackBerry 10 phone needed this to receive with the app.
5. Some routers, and most guest or public Wi-Fi, block devices from reaching each other. Then neither the QR code nor the address works. Use another Wi-Fi, or tethering (see "Without Wi-Fi").

### Questions and answers

**Does it work on a phone without Google Play services?**
Yes. HopHutch is an APK file you install yourself, and nothing in it uses Google Play services. It suits custom ROMs without Google apps, and old phones where Google Play no longer works. The author uses it on a Sony Xperia XZ2 with a custom Android 15 ROM and no Google apps: sending, receiving and accepting from the notification all work.

**Do the iPhone and the PC need an app?**
No. They open HopHutch's page in a web browser. Only one device, an Android phone or tablet or a BlackBerry 10 phone, needs HopHutch.

**Does it work on a tablet?**
Yes. The author uses it on a Kyocera Qua tab 01, an Android 5.1 tablet.

**Can I use it without a Wi-Fi router or the internet?**
Yes, with tethering. See [Without Wi-Fi](#without-wi-fi).

**Are transfers encrypted?**
It depends on the other device. Between two phones with HopHutch 1.1 or later on Android 4.1 or later (except 4.1.1), yes. Scanning the other phone's QR code also checks that you are sending to that phone. With a browser (iPhone, PC and so on) or Android 2.3–4.0, no.

**Was this app called PocketHop?**
Yes, up to version 1.0.0. Other apps named PocketHop are not made by drawerdev. Install HopHutch over PocketHop 1.0.0 and your settings stay. New files go to `Downloads/HopHutch`; files you received before stay in `Downloads/PocketHop`. The two versions can still send to each other, without encryption.

### What's next

These are planned but not in this version. There are no dates yet, and plans may change.

- **From browser to browser.** For example, from an iPhone to a PC. The Android phone in the middle only passes files along, so you do not have to operate it each time.
- **Easier to keep ready to receive.** Fewer steps on the phone before others can send to it.
- **A PC version.** The author is also thinking of releasing HopHutch for PC, starting with Windows.

### Security: what HopHutch protects and what it cannot

Between two phones with HopHutch 1.1 or later on Android 4.1 or later (except 4.1.1), transfers are encrypted. With a browser, or Android 2.3–4.0, they are **not**.

<details>
<summary>Show the details</summary>

| What | How | What it cannot protect against |
|---|---|---|
| Unwanted files and text | Nothing is written until you tap "Accept". With no answer within 50 seconds, it is declined. | Accepting something you should not. Check who it is from. |
| The browser page | A 4-digit PIN, on by default. Five wrong PINs in a row lock that address out for 60 seconds. | The PIN is a simple lock against someone on the same Wi-Fi opening the page. **It is not encryption.** Anyone who enters it can fetch the files you offered and read the text on this phone's clipboard. |
| App to app | Encrypted (TLS 1.2 or later) when both phones have HopHutch 1.1 or later and Android 4.1 or later (except 4.1.1). If you scan the other phone's QR code, HopHutch also checks that it is sending to that phone. If it cannot connect with encryption, it stops and tells you. | If you pick a phone from the list or type its address, HopHutch cannot tell if someone is posing as it. For anything important, scan the QR code. If either phone has Android 2.3–4.0 or PocketHop 1.0, the transfer is **not encrypted**, and the screen says so. |
| Browsers | It stays inside your local network, and stops by itself after 15 idle minutes (you can change this). | **Not encrypted.** Someone who can watch the network can see the files, the text and the PIN. Use a Wi-Fi you trust, not a public one. |

Why browser transfers are not encrypted: browsers show a full-page warning for a certificate that a device on your network made itself. Android 2.3–4.0 has no encrypted connection that meets today's standards.

</details>

### Permissions

HopHutch asks only for what it needs to find devices and to send and save files.

<details>
<summary>Show each permission and why</summary>

| Permission | Why |
|---|---|
| `INTERNET` | Android requires it for any network connection, including inside your Wi-Fi. HopHutch only talks to devices on the local network, or to an address you type yourself. |
| `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Finding this phone's address on the Wi-Fi, and noticing a VPN. |
| `CHANGE_WIFI_MULTICAST_STATE` | Finding nearby devices. |
| `WAKE_LOCK` | Keeping a transfer going when the screen turns off. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Keeping a transfer going when you leave the app. |
| `POST_NOTIFICATIONS` | Showing progress, and asking whether to accept something while the app is in the background (Android 13 and later). |
| `CAMERA` | Scanning the other phone's QR code. Optional; you can pick from the list or type the address. |
| `WRITE_EXTERNAL_STORAGE` | Saving received files. Android 9 and older only. |
| `READ_EXTERNAL_STORAGE` | Reading the files you pick. Android 12L and older only. |

</details>

### Designed for

Runs on Android 2.3, 3.x, 4.0, 4.1, 4.2, 4.3, 4.4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16 and 17 (Gingerbread, Honeycomb, Ice Cream Sandwich, Jelly Bean, KitKat, Lollipop and later). One APK.

<details>
<summary>Show the versions of other devices</summary>

| | |
|---|---|
| minSdk | 9 (Android 2.3) |
| targetSdk | 36 (Android 16) |

The same APK also runs on BlackBerry 10 (10.2.1 and later). It does not need root.

Devices without the app join with their web browser. One side must have HopHutch.

| Other device | Made to work with | Older ones that may work too |
|---|---|---|
| iPhone, iPad | iOS 12 and later (Safari) | iOS 6–11: mainly photos and videos |
| Windows Phone | 8.1 and Windows 10 Mobile | 8.0: receiving files, and text |
| BlackBerry 10 | 10.2.1 and later | 10.2 and older |
| PC | current Chrome, Edge or Firefox | |

Have one of the older ones in a drawer? Please try it and [tell us how it went](#reports-from-users).

</details>

### Tested by the author

**Reports wanted:** Android 3.x, 4.1–4.4, 6, 9 and 11–13, and Windows Phone 8.1. HopHutch is made to work on them, but the author has not tried them on real phones yet.

<details>
<summary>Show the table</summary>

| Device | System | How | What was checked | Date |
|---|---|---|---|---|
| Sony Xperia arc (SO-01C) | Android 2.3.4 | real phone | Sending to and receiving from another phone, sending and receiving with a browser, opening received files, scanning a QR code, tethering | 2027-01 |
| Sony Xperia acro HD (SO-03D) | Android 4.0.4 | real phone | Sending to and receiving from other phones, receiving from a PC, scanning a QR code, the browser page | 2026-12 |
| Kyocera Qua tab 01 (KYT31), **tablet** | Android 5.1 | real tablet | Sending to and receiving from another phone, also encrypted | 2026-12 |
| Vodafone VFD 200 | Android 5.1 | real phone | Sending to and receiving from another phone, receiving from a PC | 2026-12 |
| Sony Xperia Z5 Compact (SO-02H) | Android 7.0 | real phone | Finding another phone, sending, receiving, also encrypted | 2026-12 |
| Sony Xperia X Compact (SO-02J) | Android 8.0 | real phone | Sending to and receiving from another phone | 2026-12 |
| Sony Xperia XZ2 Premium (SOV38) | Android 10 | real phone | Finding another phone, sending, receiving | 2026-11 |
| Sony Xperia X Performance (F8132) | Android 14 (custom ROM) | real phone | Sending to and receiving from another device | 2026-12 |
| Sony Xperia XZ3 | Android 15 (custom ROM) | real phone | Sending to and receiving from another phone by QR code | 2026-11 |
| Sony Xperia XZ2 | Android 15 (custom ROM, **no Google apps**) | real phone | Sending to and receiving from other phones and a PC, accepting from the notification | 2026-12 |
| Google Pixel 6 | Android 17 | real phone | Sending to and receiving from another phone, also encrypted, tethering | 2026-12 |
| iPhone SE (2nd generation) | iOS 27.2.1 | real phone | In the browser: sending and receiving | 2026-12 |
| iPod touch (6th generation) | iOS 12.5.8 | real device | In the browser: saving photos, PDF and ZIP files, sending photos | 2026-12 |
| BlackBerry Classic, BlackBerry Q10 | BlackBerry 10.3.3 | real phones, rooted | In the browser: sending and receiving | 2026-12 |
| SoftBank 503LV (Lenovo) | Windows 10 Mobile 1709 | real phone | In the browser: sending and receiving | 2026-12 |

Files tried so far: photos, videos, music, PDF, archives, APK and txt.

The app itself was also used on BlackBerry 10.3.3, to send to and receive from Windows 10 Mobile.

</details>

### Reports from users

| Device | Android | Result | Report | Date |
|---|---|---|---|---|
| — | — | — | — | — |

Does it work on your phone? Tell us with the "Device report" issue form, or the form at <https://drawerdev.github.io/>.

### Build

<details>
<summary>Show how to build</summary>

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

</details>

### Report a problem

Use "Copy error report" at the bottom of Settings, then open an issue at
<https://github.com/drawerdev/hophutch/issues>.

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

<p>
  <a href="https://github.com/drawerdev/hophutch/releases/latest"><img src="art/readme/download-ja.svg" height="64" alt="APK を入手。Android 2.3〜17・BlackBerry 10・0.5 MB"></a>
</p>

**iPhone も PC も、BlackBerry 10 も Windows Phone も、Android 1 台につながる。** 無料・広告なし・アカウント不要。

[サイト](https://drawerdev.github.io/ja/hophutch/) · [更新情報](https://drawerdev.github.io/ja/news/)

HopHutch（ホップハッチ）は、Android 1 台を、いろいろな端末の「親機」にするアプリです。
iPhone・PC・BlackBerry・Windows Phone は、親機のページをブラウザで開くだけ。さまざまなファイルを、親機へ送ったり、親機から受け取ったりできます。アプリは要りません。
古くても新しくてもかまいません。親機には、Android 2.3〜17 のどれでも、BlackBerry 10 でも使えます。

<img src="art/readme/one-phone.jpg" width="50%" align="right" alt="Android のスマホが QR コードを出し、iPhone がそのページをブラウザで開いています">

### アプリを入れるのは 1 台だけ

「受け取る」を押すと QR が出ます。iPhone・PC・BlackBerry 10・Windows Phone は、そのページをブラウザで開いて、ファイルを送ったり、受け取ったりします。

同じ Wi-Fi で使います。Wi-Fi が無ければ、スマホのテザリングで。HopHutch には、SIM もモバイル通信もインターネットも要りません。[Wi-Fi が無い所で](#wi-fi-が無い所で)

<br clear="both">

<img src="art/readme/accept.jpg" width="50%" align="left" alt="3 枚の写真を受け取るかを、スマホが聞いています">

### 押すまで、何も保存しない

だれから何が届くかを見て、「受け取る」を押します。50 秒返事が無ければ断ります。

ブラウザとの通信は暗号化されません。信用できる Wi-Fi で使ってください。[暗号化される相手](#安全について守れることと守れないこと)

<br clear="both">

<img src="art/readme/old-phones.jpg" width="50%" align="right" alt="「送る」と「受け取る」がある、HopHutch の最初の画面">

### 古いスマホにも、新しいスマホにも

0.5 MB の APK 1 本で、Android 2.3〜17 に。Android 2.3.4 から 17 までの[実機 11 台](#作者が確かめた範囲)で確かめました。

Google Play も、アカウントも、インターネットのサーバーも要りません。

<br clear="both">

<p align="center"><sub>アプリの画面は Sony Xperia acro HD（Android 4.0.4）、ブラウザの画面は HopHutch 1.1.0 の本物のページを、各画面の大きさで写したものです。端末とアドレス欄は絵です。写真は作り物です。</sub></p>

### 使い方

**PC・iPhone など、ブラウザのある端末と**

1. HopHutch で「受け取る」を開きます。
2. 相手の端末で QR を読むか、画面のアドレス（`http://192.168.1.50:8080` のような物）を開きます。聞かれたら PIN を入れます。
3. そのページから、写真・動画などのファイルや、文字をスマホへ送ります。

反対にファイルを渡すときは、「送る」で選んでから「QR を見せて取りに来てもらう」を押します。渡せるのは、その画面を開いている間だけです。ほかのアプリに切り替えても続きます。

**HopHutch を入れた 2 台で**

1. 受け取る側で「受け取る」を開きます。
2. 送る側で「送る」を押し、送る物を選び、一覧から相手を押します。
3. 受け取る側で「受け取る」を押します。ファイルは `Downloads/HopHutch` に入ります。

### 入手

<https://drawerdev.github.io/> か、このリポジトリの Releases から入れてください。
各リリースに、APK の SHA-256 と、署名の証明書の指紋（SHA-256）を載せています。
ほかの場所から入れたものは、偽物の可能性があります。

Android 2.x〜4.x では、PC や別のスマホで APK を保存してから、端末へ送ってください。

### できる組み合わせ

| 端末 | 要る物 | 親機へ送る | 親機から受け取る |
|---|---|---|---|
| Android 2.3〜17・BlackBerry 10 | HopHutch | できる | できる |
| iPhone・iPad | ブラウザ | できる | できる |
| PC | ブラウザ | できる | できる |
| Windows Phone 8.1・Windows 10 Mobile | ブラウザ | できる | できる |
| BlackBerry 10 | ブラウザ（HopHutch でも） | できる | できる |

- **何台か同時に使えます。** 2 台から同時に送られても、1 件ずつ受け取るかを聞きます。QR を 1 つ見せれば、同じファイルを何台かに渡せます。
- **Wi-Fi が無くても、親機が Wi-Fi の代わりになります。** 親機のテザリングをオンにして、ほかの端末をつなぎます。作者は Pixel 6 を親機にして、iPod touch・BlackBerry 10・Windows 10 Mobile の 3 台をつなぎました。
- **iPhone から PC へ、のような橋渡しも。** 親機でいったん受け取ってから、PC へ渡します。

### ほかにできること

- **さまざまなファイルを送れます。** 写真・動画・音楽・PDF・ZIP などの圧縮ファイル・APK・テキストファイルなど。リンクのような文字だけでも送れます。
- HopHutch を入れたスマホどうしなら、相手が自動で一覧に出ます。出ないときは、相手の QR を読むか、アドレスを入力します。
- 「受け取る」を押すまで、何も保存しません。だれから何が届くかを見て決められます。
- **アプリどうしの通信を暗号化します。** 両方が HopHutch 1.1 以降で、Android 4.1 以上（4.1.1 を除く）のときです。暗号化される相手とされない相手は「[安全について](#安全について守れることと守れないこと)」にあります。
- **Google が無くても動きます。** Google Play も、Google Play 開発者サービスも、Google アカウントも要りません。
- **スマホでもタブレットでも**、縦向きでも横向きでも使えます。
- 広告・追跡・アカウント登録なし。インターネットのサーバーは使いません。
- 英語と日本語。

### Wi-Fi が無い所で

1. 片方の Android でテザリングをオンにします。
2. もう片方をそれにつなぎます。
3. 「受け取る」を開き、QR を読むか一覧から選びます。

HopHutch には、SIM もモバイル通信もインターネットも要りません。作者は SIM を抜いた状態でも試しました。モバイル通信がオンのときは、つないだ端末のほかのアプリが使うことがあります。
端末・契約・Android の版によっては、SIM やモバイル通信が無いと、テザリングをオンにできなかったり、つながらなかったりします。そのときは、もう片方の端末でテザリングをオンにするか、モバイル通信を入れてください。

### つながらないとき

1. 2 台とも同じ Wi-Fi につなぎ、相手で「受け取る」を開きます。
2. 一覧に出ないときは、QR を読むか、アドレスとポートを入力します。
3. VPN を切るか、VPN の設定で HopHutch を外します。
4. 「始められませんでした」と出るときは、ほかのアプリがポート 8080 を使っていることがあります。設定の「ポート番号」を、8081 などに変えてください。作者の BlackBerry 10 では、アプリで受け取るときにこれが要りました。
5. ルーターによっては、また来客用や公共の Wi-Fi の多くは、端末どうしの通信を止めています。そのときは QR でもアドレスでもつながりません。別の Wi-Fi か、テザリングを使ってください（「Wi-Fi が無い所で」）。

### よくある質問

**Google Play 開発者サービスが無い端末でも使えますか？**
使えます。HopHutch は APK のファイルを自分で入れるアプリで、Google Play 開発者サービスを使う所はありません。Google のアプリを入れていないカスタム ROM や、Google Play が使えなくなった古い端末にも向いています。作者は、Google のアプリを入れていない Xperia XZ2（カスタム ROM の Android 15）で、送り・受け取りと、通知からの受け取りを確かめました。

**iPhone や PC にも、アプリが要りますか？**
要りません。HopHutch のページをブラウザで開くだけです。HopHutch を入れるのは、Android のスマホかタブレット、または BlackBerry 10 の 1 台だけです。

**タブレットでも使えますか？**
使えます。作者は、京セラの Android 5.1 のタブレット Qua tab 01 でも使っています。

**Wi-Fi のルーターやインターネットが無くても使えますか？**
テザリングで使えます。[Wi-Fi が無い所で](#wi-fi-が無い所で)を見てください。

**通信は暗号化されますか？**
相手によります。両方が Android 4.1 以上（4.1.1 を除く）で HopHutch 1.1 以降なら、暗号化します。相手の QR を読めば、送り先がその端末であることも確かめます。ブラウザ（iPhone・PC など）、Android 2.3〜4.0 が相手のときは暗号化されません。

**前は PocketHop という名前でしたか？**
はい。1.0.0 までの名前です。ほかにある PocketHop という名前のアプリは、drawerdev の物ではありません。PocketHop 1.0.0 に上書きで入れれば、設定は残ります。受け取った物は `Downloads/HopHutch` に入ります。前に受け取った物は `Downloads/PocketHop` に残ります。PocketHop 1.0.0 とも、暗号化なしで送り合えます。

### これからの予定

次の機能を予定しています。この版にはまだ入っていません。時期は未定で、内容が変わることもあります。

- **ブラウザどうしで送り合う**: たとえば iPhone から PC へ。間の Android は中継役だけをして、そのたびに操作しなくてすむようにします。
- **受け取りの待ち受けを楽に**: ほかの端末から送れるようにするまでの、スマホでの手間を減らします。
- **PC 版**: HopHutch の PC 版を出すことも考えています。まず Windows からです。

### 安全について（守れることと、守れないこと）

HopHutch 1.1 以降で Android 4.1 以上（4.1.1 を除く）の 2 台なら暗号化します。ブラウザか、Android 2.3〜4.0 が相手のときは**暗号化されません**。

<details>
<summary>詳しく見る</summary>

| 何を | どう守るか | 守れないこと |
|---|---|---|
| 覚えのないファイルや文字 | 「受け取る」を押すまで何も書き込みません。50 秒返事が無ければ断ります。 | 自分で受け取ってしまった物。だれからかを見てください。 |
| ブラウザのページ | 4 桁の PIN（最初からオン）。続けて 5 回まちがえると、そのアドレスを 60 秒止めます。 | PIN は、同じ Wi-Fi の人がページを開くのを防ぐ簡単な鍵です。**暗号化ではありません。** PIN を入れた人は、渡そうとしているファイルを受け取り、この端末のクリップボードの文字を読めます。 |
| アプリどうしの通信 | 両方が HopHutch 1.1 以降で Android 4.1 以上（4.1.1 を除く）なら、暗号化します（TLS 1.2 以上）。相手の QR を読んで送ると、その端末に送っていることも確かめます。暗号化でつながらないときは、止まって知らせます。 | 一覧やアドレスで選んだときは、だれかが相手になりすましていても分かりません。大事な物は QR を読んで送ってください。どちらかが Android 2.3〜4.0 か PocketHop 1.0 のときは**暗号化されず**、画面に「暗号化なし」と出ます。 |
| ブラウザとの通信 | LAN の外へは出ません。15 分使わなければ自動で止まります（変えられます）。 | **暗号化されません。** 通信をのぞける人には、ファイル・文字・PIN が見えます。公共の Wi-Fi ではなく、信用できる Wi-Fi で使ってください。 |

ブラウザとの通信を暗号化しない理由: ブラウザは、LAN の中の端末が自分で作った証明書に、画面いっぱいの警告を出します。Android 2.3〜4.0 には、今の基準に合う暗号化の通信がありません。

</details>

### 権限

端末をさがす・送る・保存する、に要る物だけです。

<details>
<summary>権限と理由の表を見る</summary>

| 権限 | 使う理由 |
|---|---|
| `INTERNET` | Wi-Fi の中の通信にも、Android ではこの権限が要ります。HopHutch が通信するのは、同じ LAN の端末か、自分で入力したアドレスの端末とだけです。 |
| `ACCESS_NETWORK_STATE`・`ACCESS_WIFI_STATE` | この端末の Wi-Fi の中のアドレスを調べる。VPN に気づく。 |
| `CHANGE_WIFI_MULTICAST_STATE` | 近くの端末をさがす。 |
| `WAKE_LOCK` | 画面が消えても、送受信を続ける。 |
| `FOREGROUND_SERVICE`・`FOREGROUND_SERVICE_DATA_SYNC` | アプリを離れても、送受信を続ける。 |
| `POST_NOTIFICATIONS` | 進み具合を出す。アプリが裏にあるときに、受け取るかを聞く（Android 13 以降）。 |
| `CAMERA` | 相手の QR を読む。使わなくても、一覧から選ぶか、アドレスを入力できます。 |
| `WRITE_EXTERNAL_STORAGE` | 受け取ったファイルを保存する。Android 9 以前だけ。 |
| `READ_EXTERNAL_STORAGE` | 選んだファイルを読む。Android 12L 以前だけ。 |

</details>

### 設計の対象

Android 2.3・3.x・4.0・4.1・4.2・4.3・4.4・5・6・7・8・9・10・11・12・13・14・15・16・17 で動くように作っています（Gingerbread・Honeycomb・Ice Cream Sandwich・Jelly Bean・KitKat・Lollipop 以降）。APK は 1 本です。

<details>
<summary>ほかの端末の版を見る</summary>

| | |
|---|---|
| minSdk | 9（Android 2.3） |
| targetSdk | 36（Android 16） |

同じ APK が、BlackBerry 10（10.2.1 以降）でも動きます。root 化は要りません。

アプリの無い端末は、ブラウザで参加します。どちらか片方に、HopHutch が要ります。

| 相手の端末 | 動くように作っている版 | もっと古くても、動くかもしれない版 |
|---|---|---|
| iPhone・iPad | iOS 12 以降（Safari） | iOS 6〜11: 写真と動画が中心 |
| Windows Phone | 8.1 と Windows 10 Mobile | 8.0: ファイルの受け取りと、文字 |
| BlackBerry 10 | 10.2.1 以降 | 10.2 以前 |
| PC | 今の Chrome・Edge・Firefox | |

引き出しに古い端末が眠っていたら、ぜひ試して、[結果を知らせてください](#利用者の報告)。

</details>

### 作者が確かめた範囲

**報告を待っています:** Android 3.x・4.1〜4.4・6・9・11〜13、Windows Phone 8.1。動くように作っていますが、作者の実機ではまだ試せていません。

<details>
<summary>表を見る</summary>

| 機種 | OS | 確かめ方 | 何を確かめたか | 日付 |
|---|---|---|---|---|
| Sony Xperia arc（SO-01C） | Android 2.3.4 | 実機 | ほかのスマホとの送り・受け取り、ブラウザとの送り・受け取り、受け取ったファイルを開く、QR の読み取り、テザリング | 2027-01 |
| Sony Xperia acro HD（SO-03D） | Android 4.0.4 | 実機 | ほかの端末との送り・受け取り、PC からの受け取り、QR の読み取り、ブラウザのページ | 2026-12 |
| 京セラ Qua tab 01（KYT31）、**タブレット** | Android 5.1 | 実機（タブレット） | ほかの端末との送り・受け取り（暗号化も） | 2026-12 |
| Vodafone VFD 200 | Android 5.1 | 実機 | ほかのスマホとの送り・受け取り、PC からの受け取り | 2026-12 |
| Sony Xperia Z5 Compact（SO-02H） | Android 7.0 | 実機 | 相手を見つける、送り・受け取り（暗号化も） | 2026-12 |
| Sony Xperia X Compact（SO-02J） | Android 8.0 | 実機 | ほかの端末との送り・受け取り | 2026-12 |
| Sony Xperia XZ2 Premium（SOV38） | Android 10 | 実機 | 相手を見つける、送り・受け取り | 2026-11 |
| Sony Xperia X Performance（F8132） | Android 14（カスタム ROM） | 実機 | ほかの端末との送り・受け取り | 2026-12 |
| Sony Xperia XZ3 | Android 15（カスタム ROM） | 実機 | QR を使った、ほかのスマホとの送り・受け取り | 2026-11 |
| Sony Xperia XZ2 | Android 15（カスタム ROM、**Google なし**） | 実機 | ほかのスマホ・PC との送り・受け取り、通知からの受け取り | 2026-12 |
| Google Pixel 6 | Android 17 | 実機 | ほかのスマホとの送り・受け取り（暗号化も）、テザリング | 2026-12 |
| iPhone SE（第 2 世代） | iOS 27.2.1 | 実機 | ブラウザでの送り・受け取り | 2026-12 |
| iPod touch（第 6 世代） | iOS 12.5.8 | 実機 | ブラウザで、写真・PDF・ZIP の保存、写真の送り | 2026-12 |
| BlackBerry Classic・BlackBerry Q10 | BlackBerry 10.3.3 | 実機（root 化） | ブラウザでの送り・受け取り | 2026-12 |
| SoftBank 503LV（Lenovo） | Windows 10 Mobile 1709 | 実機 | ブラウザでの送り・受け取り | 2026-12 |

試したファイル: 写真・動画・音楽・PDF・圧縮ファイル・APK・txt。

アプリそのものも、BlackBerry 10.3.3 に入れて、Windows 10 Mobile との送り・受け取りを確かめました。

</details>

### 利用者の報告

| 機種 | Android | 結果 | 報告 | 日付 |
|---|---|---|---|---|
| — | — | — | — | — |

お使いの端末で動きましたか？ Issue の「動作の報告」か、<https://drawerdev.github.io/> のフォームで知らせてください。

### ビルド

<details>
<summary>手順を見る</summary>

必要なもの: JDK 21 と Android SDK（`local.properties` の `sdk.dir` か、環境変数 `ANDROID_HOME` で場所を指定）。

```sh
./gradlew assembleDebug
./gradlew test
./gradlew lint
```

APK は `app/build/outputs/apk/debug/app-debug.apk` にできます。
デバッグ版は `io.github.drawerdev.lanshare.debug` として、配布版とは別に入ります。
中の作りは [DESIGN.md](DESIGN.md) に書いています。

</details>

### 問題の報告

設定の一番下の「エラー報告をコピー」を押してから、
<https://github.com/drawerdev/hophutch/issues> に書いてください。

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
