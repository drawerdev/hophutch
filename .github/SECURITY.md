# Security policy

## Reporting a security problem

Please do not open a public issue for a security problem.

Report it privately: <https://github.com/drawerdev/hophutch/security/advisories/new>
(a free GitHub account is needed).

No GitHub account? Use the form at <https://drawerdev.github.io/r/>.
The form does not collect email addresses, so I may not be able to reply.

Please include the app version, the Android version, the phone model and the steps to reproduce.
Never send real secrets, API keys, passwords or QR codes.

This is a one-person project, so replies usually come on weekends.

## Supported versions

Only the latest release gets fixes.

## Known limits

Transfers between two phones with HopHutch 1.1 or later on Android 4.1 or later (except 4.1.1) are encrypted. Only scanning the QR code also checks which phone is on the other side. Transfers with browsers, LocalSend, Android 2.3–4.0 or PocketHop 1.0 are plain HTTP: they are not encrypted, and the PIN does not protect against someone who can watch the network. Use HopHutch only on a Wi-Fi you trust. See "Security" in the [README](https://github.com/drawerdev/hophutch#security-what-hophutch-protects-and-what-it-cannot).

---

# セキュリティについて

## 問題の報告

セキュリティの問題は、公開の issue に書かないでください。

非公開で報告できます: <https://github.com/drawerdev/hophutch/security/advisories/new>
（無料の GitHub アカウントが要ります）

GitHub のアカウントが無い方は、<https://drawerdev.github.io/r/> のフォームを使ってください。
メールアドレスを集めないフォームなので、返事ができないことがあります。

アプリの版、Android の版、機種、再現の手順を書いてください。
本物のシークレット・API キー・パスワード・QR コードは送らないでください。

一人で作っているので、返事は週末が多いです。

## 直す版

直すのは、最新の版だけです。

## 分かっている制限

Android 4.1 以上（4.1.1 を除く）の HopHutch 1.1 以降どうしは、通信を暗号化します。相手がその端末であることまで確かめるのは、QR を読んだときだけです。ブラウザ・LocalSend・Android 2.3〜4.0・PocketHop 1.0 との通信は、暗号化されない HTTP です。PIN では、通信をのぞける人から守れません。信用できる Wi-Fi でだけ使ってください。[README](https://github.com/drawerdev/hophutch#安全について守れることと守れないこと) の「安全について」を見てください。
