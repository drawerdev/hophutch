// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/**
 * Builds the self-contained single-page vanilla HTML/CSS/JS web portal.
 * Zero external runtime dependencies, fonts, or CDNs (<25KB payload).
 * Features PIN auth, shared file list, individual download, ZIP download,
 * drag-and-drop progress upload, two-way clipboard/text sharing, and dark mode.
 * Compatible with Android API 9+. The page itself is written for old browsers:
 * ES5 only, every CSS variable has a fixed fallback before it, and no flex gap.
 */
public final class PortalHtmlBuilder {

    /** The dark colours: for the system setting and for the switch on the page. */
    private static final String DARK_VARS =
            "--bg: #15171c; --card: #1f2228; --text: #f4f4f5; --text-muted: #a9adb7;\n"
            + "--border: #3d414b; --primary: #fb923c; --primary-hover: #f97316;\n"
            + "--accent: #34d399; --danger: #f87171; --drop-bg: #2a2d35;\n"
            + "--on-primary: #15171c; --link: #38bdf8; --accent-text: #fb923c;\n";

    private PortalHtmlBuilder() {
    }

    /**
     * Builds the portal HTML string for the requested language.
     *
     * @param lang         language code ("ja" or "en")
     * @param pinRequired  whether PIN authentication is required
     * @param deviceAlias  device display name
     * @return HTML document string (<25KB)
     */
    public static String build(String lang, boolean pinRequired, String deviceAlias) {
        boolean ja = "ja".equalsIgnoreCase(lang);
        String safeAlias = (deviceAlias != null && deviceAlias.length() > 0)
                ? deviceAlias.replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                : PeerNames.DEFAULT_NAME;

        // Localized strings
        String tTitle = "HopHutch";
        String tSubtitle = ja ? "ローカルLANファイル転送" : "Local LAN File Transfer";
        String tGuide = ja
                ? "このスマホへ写真やファイルを送信したり、スマホから共有されたファイルを保存できます。"
                : "Send photos & files to this phone, or download files shared from the phone.";
        String tAuthTitle = ja ? "PIN認証" : "PIN Authentication";
        String tAuthDesc = ja ? "この端末に接続するにはPINコードを入力してください。" : "Enter the PIN displayed on the device to access transfers.";
        String tPinPlaceholder = ja ? "PINコード (4桁)" : "Enter PIN";
        String tUnlock = ja ? "接続する" : "Unlock";
        String tFiles = ja ? "共有ファイル" : "Shared Files";
        String tRefresh = ja ? "更新" : "Refresh";
        String tNoFiles = ja ? "現在共有されているファイルはありません" : "No files are currently shared";
        String tSave = ja ? "保存" : "Save";
        String tDownloadAll = ja ? "一括ダウンロード (ZIP)" : "Download All (ZIP)";
        String tUpload = ja ? "ファイルを送信" : "Send Files";
        String tDropPrompt = ja ? "ここに写真をドラッグ＆ドロップ" : "Drag & drop photos or files here";
        String tBrowseBtn = ja ? "写真・ファイルを選択" : "Choose Photos / Files";
        String tUploading = ja ? "送信中..." : "Uploading...";
        String tUploadSuccess = ja ? "送信が完了しました！" : "Upload complete!";
        String tUploadFail = ja ? "送信に失敗しました" : "Upload failed";
        String tTextShare = ja ? "クリップボード / テキスト共有" : "Clipboard & Text Sharing";
        String tDeviceText = ja ? "端末からのテキスト:" : "Text from device:";
        String tNoText = ja ? "共有テキストはありません" : "No text shared yet";
        String tSendText = ja ? "端末へテキストを送信" : "Send Text to Device";
        String tTextPlaceholder = ja ? "送信するテキストを入力..." : "Type text to send to device...";
        String tSendBtn = ja ? "テキスト送信" : "Send Text";
        String tCopy = ja ? "コピー" : "Copy";
        String tCopied = ja ? "コピー完了!" : "Copied!";
        String tBrowserAlias = ja ? "ブラウザ" : "Web browser";
        String tWaitAccept = ja ? "受け取る側の承認を待っています..." : "Waiting for the phone to accept...";
        String tDeclined = ja ? "受け取る側が断りました" : "The phone declined the transfer";
        String tNoStorage = ja ? "受け取る側の空き容量が足りません" : "Not enough storage on the phone";
        String tRemainPre = ja ? "（残り" : "(";
        String tRemainPost = ja ? "秒）" : "s left)";
        String tTimeout = ja ? "時間内に返事がありませんでした" : "No answer in time";
        String tBusy = ja
                ? "ほかの受け取りの確認を待っています。少し後でもう一度送ってください"
                : "The phone is busy with other requests. Please try again shortly";
        String tPinError = ja ? "PINが正しくありません" : "Invalid PIN code";
        String tPinNeed = ja
                ? "PINが必要です。アプリに表示されているPINを入力してください"
                : "PIN required. Enter the PIN shown in the app";
        String tLockPre = ja ? "PINの間違いが続きました。あと " : "Too many wrong PINs. Try again in ";
        String tLockPost = ja ? " 秒待ってください" : " s";
        String tSkipped = ja ? "承認されていないため送らなかったファイル: " : "Not sent (not approved): ";
        String tNoSend = ja
                ? "この端末からは送れません。受け取りとテキストの送信は使えます。"
                : "This device cannot send files. You can still receive files and send text.";
        String tKeepOpen = ja
                ? "終わるまでこの画面を開いたままにしてください。"
                : "Keep this page open until the transfer finishes.";
        String tCopyHelp = ja
                ? "自動でコピーできませんでした。下の選ばれた文字を長押し（PC は Ctrl+C）でコピーしてください。"
                : "Could not copy automatically. Long-press the selected text below (or press Ctrl+C) to copy it.";

        StringBuilder sb = new StringBuilder(16384);
        sb.append("<!DOCTYPE html>\n<html lang=\"").append(ja ? "ja" : "en").append("\">\n<head>\n");
        sb.append("<meta charset=\"UTF-8\">\n");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
        sb.append("<title>").append(tTitle).append(" - ").append(safeAlias).append("</title>\n");
        sb.append("<style>\n");
        sb.append(":root {\n");
        sb.append("  --bg: #f6f6f7; --card: #ffffff; --text: #15171c; --text-muted: #5a5e68;\n");
        sb.append("  --border: #d3d4d8; --primary: #fb923c; --primary-hover: #f97316;\n");
        sb.append("  --accent: #047857; --danger: #b91c1c; --drop-bg: #f1f1f3;\n");
        sb.append("  --on-primary: #15171c; --link: #0369a1; --accent-text: #c2410c;\n");
        sb.append("}\n");
        sb.append("@media (prefers-color-scheme: dark) {\n");
        sb.append("  :root {\n");
        sb.append(DARK_VARS);
        sb.append("  }\n");
        sb.append("}\n");
        sb.append("body.dark {\n");
        sb.append(DARK_VARS);
        sb.append("}\n");
        sb.append("* { -webkit-box-sizing: border-box; -moz-box-sizing: border-box; box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, \"Segoe UI\", Roboto, sans-serif; }\n");
        sb.append("body { background: #f6f6f7; background: var(--bg); color: #15171c; color: var(--text); padding: 16px; min-height: 100vh; }\n");
        sb.append(".container { width: 100%; max-width: 640px; margin: 0 auto; }\n");
        sb.append(".container > * + *, #mainContent > * + * { margin-top: 16px; }\n");
        sb.append(".muted { color: #5a5e68; color: var(--text-muted); }\n");
        // Old flexbox cuts the label without this; newer ones already behave so
        sb.append(".btn { min-width: -webkit-min-content; }\n");
        sb.append(".row { display: flex; }\n");
        sb.append(".row .btn { margin: 8px 0 0 8px; }\n");
        sb.append("@supports (display: flex) { .row .btn { margin-top: 0; } }\n");
        sb.append("#zipBtn { margin-left: 6px; }\n");
        sb.append("#fileInput { position: absolute; width: 1px; height: 1px; opacity: 0; overflow: hidden; }\n");
        sb.append(".header { display: flex; justify-content: space-between; align-items: center; padding: 12px 0; border-bottom: 1px solid #d3d4d8; border-bottom: 1px solid var(--border); }\n");
        sb.append(".logo { font-size: 1.25rem; font-weight: 700; color: #15171c; color: var(--text); }\n");
        sb.append(".alias { font-size: 0.875rem; color: #5a5e68; color: var(--text-muted); }\n");
        sb.append(".guide-card { background: #f1f1f3; background: var(--drop-bg); border: 1px solid #d3d4d8; border: 1px solid var(--border); border-radius: 10px; padding: 10px 14px; font-size: 0.85rem; color: #5a5e68; color: var(--text-muted); line-height: 1.4; }\n");
        sb.append(".card { background: #ffffff; background: var(--card); border: 1px solid #d3d4d8; border: 1px solid var(--border); border-radius: 12px; padding: 16px; box-shadow: 0 1px 3px rgba(0,0,0,0.05); }\n");
        sb.append(".card-title { font-size: 1.05rem; font-weight: 600; margin-bottom: 12px; display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; }\n");
        sb.append(".btn { background: #fb923c; background: var(--primary); color: #15171c; color: var(--on-primary); border: none; border-radius: 8px; padding: 8px 16px; font-weight: 500; font-size: 0.9rem; cursor: pointer; white-space: nowrap; transition: background 0.15s; text-decoration: none; display: inline-block; text-align: center; }\n");
        sb.append(".btn:hover { background: #f97316; background: var(--primary-hover); }\n");
        sb.append(".btn:disabled { opacity: 0.5; cursor: not-allowed; }\n");
        sb.append(".btn-sm { padding: 4px 10px; font-size: 0.8rem; }\n");
        sb.append(".btn-outline { background: transparent; color: #15171c; color: var(--text); border: 1px solid #d3d4d8; border: 1px solid var(--border); }\n");
        sb.append(".btn-outline:hover { background: #d3d4d8; background: var(--border); }\n");
        sb.append(".btn-link { color: #0369a1; color: var(--link); }\n");
        sb.append("input[type=\"text\"], textarea { width: 100%; padding: 10px 12px; border: 1px solid #d3d4d8; border: 1px solid var(--border); border-radius: 8px; background: #f6f6f7; background: var(--bg); color: #15171c; color: var(--text); font-size: 0.95rem; outline: none; }\n");
        sb.append("input[type=\"text\"]:focus, textarea:focus { border-color: #c2410c; border-color: var(--accent-text); }\n");
        sb.append(".dropzone { border: 2px dashed #d3d4d8; border: 2px dashed var(--border); border-radius: 10px; padding: 24px 16px; text-align: center; background: #f1f1f3; background: var(--drop-bg); cursor: pointer; transition: border-color 0.2s; }\n");
        sb.append(".dropzone.hover { border-color: #c2410c; border-color: var(--accent-text); }\n");
        sb.append(".file-item { display: flex; justify-content: space-between; align-items: center; padding: 10px 0; border-bottom: 1px solid #d3d4d8; border-bottom: 1px solid var(--border); }\n");
        sb.append(".file-item:last-child { border-bottom: none; }\n");
        sb.append(".file-name { font-weight: 500; font-size: 0.9rem; word-break: break-all; }\n");
        sb.append(".file-meta { font-size: 0.75rem; color: #5a5e68; color: var(--text-muted); }\n");
        sb.append(".progress-bar { width: 100%; height: 8px; background: #d3d4d8; background: var(--border); border-radius: 4px; overflow: hidden; margin-top: 10px; display: none; }\n");
        sb.append(".progress-fill { height: 100%; width: 0%; background: #fb923c; background: var(--primary); transition: width 0.1s linear; }\n");
        sb.append(".status-msg { font-size: 0.85rem; margin-top: 8px; min-height: 1.2rem; }\n");
        sb.append(".status-error { color: #b91c1c; color: var(--danger); }\n");
        sb.append(".status-success { color: #047857; color: var(--accent); }\n");
        sb.append(".text-display { background: #f6f6f7; background: var(--bg); border: 1px solid #d3d4d8; border: 1px solid var(--border); border-radius: 8px; padding: 10px; font-size: 0.9rem; white-space: pre-wrap; word-break: break-all; max-height: 150px; overflow-y: auto; }\n");
        sb.append("</style>\n</head>\n<body>\n");

        sb.append("<div class=\"container\">\n");
        sb.append("  <header class=\"header\">\n");
        sb.append("    <div>\n");
        sb.append("      <div class=\"logo\">").append(tTitle).append("</div>\n");
        sb.append("      <div class=\"alias\">").append(safeAlias).append(" &bull; ").append(tSubtitle).append("</div>\n");
        sb.append("    </div>\n");
        sb.append("    <button class=\"btn btn-outline btn-sm\" id=\"themeToggle\" onclick=\"toggleTheme()\">&#9681;</button>\n");
        sb.append("  </header>\n");

        sb.append("  <div class=\"guide-card\">").append(tGuide).append("</div>\n");

        // PIN Auth Card (hidden if pin not required or unlocked)
        sb.append("  <div class=\"card\" id=\"authCard\" style=\"display: ").append(pinRequired ? "block" : "none").append(";\">\n");
        sb.append("    <div class=\"card-title\">").append(tAuthTitle).append("</div>\n");
        sb.append("    <p class=\"muted\" style=\"font-size:0.875rem;margin-bottom:12px;\">").append(tAuthDesc).append("</p>\n");
        sb.append("    <div class=\"row\">\n");
        sb.append("      <input type=\"text\" id=\"pinInput\" placeholder=\"").append(tPinPlaceholder).append("\" maxlength=\"10\" onkeydown=\"if ((event.keyCode || event.which) === 13) { authenticate(); return false; }\" style=\"letter-spacing:4px;font-weight:700;text-align:center;\">\n");
        sb.append("      <button class=\"btn\" id=\"authBtn\" onclick=\"authenticate()\">").append(tUnlock).append("</button>\n");
        sb.append("    </div>\n");
        sb.append("    <div class=\"status-msg status-error\" id=\"authError\"></div>\n");
        sb.append("  </div>\n");

        // Main Portal Content (hidden if pin required until unlocked)
        sb.append("  <div id=\"mainContent\" style=\"display: ").append(pinRequired ? "none" : "block").append(";\">\n");

        // Upload Card
        sb.append("    <div class=\"card\">\n");
        sb.append("      <div class=\"card-title\">").append(tUpload).append("</div>\n");
        // Kept in the layout (not display:none) so old browsers still open the picker from the label
        sb.append("      <input type=\"file\" id=\"fileInput\" multiple tabindex=\"-1\" onchange=\"handleFiles(this.files)\">\n");
        sb.append("      <div class=\"dropzone\" id=\"dropzone\">\n");
        sb.append("        <div style=\"font-size:2rem;margin-bottom:8px;\">&#128194;</div>\n");
        sb.append("        <div style=\"font-size:0.95rem;font-weight:500;margin-bottom:8px;\">").append(tDropPrompt).append("</div>\n");
        sb.append("        <label for=\"fileInput\" class=\"btn btn-sm\" style=\"cursor:pointer;\">").append(tBrowseBtn).append("</label>\n");
        sb.append("      </div>\n");
        sb.append("      <div class=\"status-msg\" id=\"noSend\" style=\"display:none;\">").append(tNoSend).append("</div>\n");
        sb.append("      <div class=\"progress-bar\" id=\"progressBar\"><div class=\"progress-fill\" id=\"progressFill\"></div></div>\n");
        sb.append("      <div class=\"status-msg\" id=\"keepOpen\" style=\"display:none;\">").append(tKeepOpen).append("</div>\n");
        sb.append("      <div class=\"status-msg\" id=\"uploadStatus\"></div>\n");
        sb.append("    </div>\n");

        // Shared Files Card
        sb.append("    <div class=\"card\">\n");
        sb.append("      <div class=\"card-title\">\n");
        sb.append("        <span>").append(tFiles).append(" (<span id=\"fileCount\">0</span>)</span>\n");
        sb.append("        <div style=\"display:flex;\">\n");
        sb.append("          <button class=\"btn btn-outline btn-sm\" onclick=\"loadFiles()\">").append(tRefresh).append("</button>\n");
        sb.append("          <button class=\"btn btn-outline btn-sm\" id=\"zipBtn\" onclick=\"downloadZip()\" style=\"display:none;\">").append(tDownloadAll).append("</button>\n");
        sb.append("        </div>\n");
        sb.append("      </div>\n");
        sb.append("      <div id=\"fileList\"><div class=\"muted\" style=\"font-size:0.875rem;\">").append(tNoFiles).append("</div></div>\n");
        sb.append("    </div>\n");

        // Clipboard / Text Sharing Card
        sb.append("    <div class=\"card\">\n");
        sb.append("      <div class=\"card-title\">").append(tTextShare).append("</div>\n");
        sb.append("      <div style=\"margin-bottom:12px;\">\n");
        sb.append("        <div class=\"muted\" style=\"font-size:0.8rem;margin-bottom:4px;\">").append(tDeviceText).append("</div>\n");
        sb.append("        <div class=\"text-display\" id=\"deviceText\">").append(tNoText).append("</div>\n");
        sb.append("        <button class=\"btn btn-outline btn-sm\" id=\"copyBtn\" style=\"margin-top:6px;display:none;\" onclick=\"copyText()\">").append(tCopy).append("</button>\n");
        sb.append("        <div id=\"copyHelp\" style=\"display:none;\"><div class=\"status-msg\">").append(tCopyHelp).append("</div><textarea id=\"copyBox\" rows=\"3\" readonly></textarea></div>\n");
        sb.append("      </div>\n");
        sb.append("      <div>\n");
        sb.append("        <div class=\"muted\" style=\"font-size:0.8rem;margin-bottom:4px;\">").append(tSendText).append("</div>\n");
        sb.append("        <textarea id=\"textToSend\" rows=\"3\" placeholder=\"").append(tTextPlaceholder).append("\"></textarea>\n");
        sb.append("        <button class=\"btn btn-outline btn-sm\" id=\"sendTextBtn\" style=\"margin-top:6px;\" onclick=\"sendText()\">").append(tSendBtn).append("</button>\n");
        sb.append("        <div class=\"status-msg\" id=\"textStatus\"></div>\n");
        sb.append("      </div>\n");
        sb.append("    </div>\n");

        sb.append("  </div>\n"); // #mainContent
        sb.append("</div>\n"); // .container

        // Vanilla JavaScript (ES5)
        sb.append("<script>\n");
        // Storage can throw (private mode, disabled cookies); never let it break the page
        sb.append("function mem(s, k, v) { try { var a = window[s]; if (v === undefined) return a.getItem(k); a.setItem(k, v); } catch (e) {} return null; }\n");
        // In a QR code URL a certificate fingerprint follows the PIN after '-'; the page needs only the PIN
        sb.append("var currentPin = (getQueryParam('pin') || '').split('-')[0] || mem('sessionStorage', 'ap_pin') || '';\n");
        sb.append("var pinRequired = ").append(pinRequired).append(";\n");
        sb.append("var authed = !pinRequired;\n");
        sb.append("var authing = false;\n");
        sb.append("var lockTimer = null;\n");
        sb.append("var busy = false;\n");
        sb.append("var sending = 0;\n");
        sb.append("var sharedText = '';\n");
        sb.append("var waitSec = ").append(ConsentQueue.TOTAL_WAIT_MS / 1000L).append(";\n");
        sb.append("function getQueryParam(k) { var m = location.search.match(new RegExp('[?&]' + k + '=([^&]+)')); if (!m) return ''; try { return decodeURIComponent(m[1]); } catch (e) { return ''; } }\n");
        sb.append("function toggleTheme() { var d = document.body.className !== 'dark'; document.body.className = d ? 'dark' : ''; mem('localStorage', 'ap_theme', d ? 'dark' : 'light'); }\n");
        sb.append("if (mem('localStorage', 'ap_theme') === 'dark') { document.body.className = 'dark'; }\n");
        // No CSS variables means an old browser: the theme switch cannot work and the arrow may have no glyph
        sb.append("var old = !(window.CSS && CSS.supports && CSS.supports('--a', '0'));\n");
        sb.append("if (old) document.getElementById('themeToggle').style.display = 'none';\n");
        // One file transfer at a time; text can still be sent meanwhile
        sb.append("function lockFiles() {\n");
        sb.append("  var off = busy || sending > 0;\n");
        sb.append("  document.getElementById('fileInput').disabled = off;\n");
        sb.append("  document.getElementById('dropzone').style.opacity = off ? '0.5' : '1';\n");
        sb.append("}\n");
        // Without clearing the input, choosing the same file again would not fire onchange
        sb.append("function keep(n) {\n");
        sb.append("  sending += n;\n");
        sb.append("  document.getElementById('keepOpen').style.display = sending > 0 ? 'block' : 'none';\n");
        sb.append("  if (sending <= 0) { try { document.getElementById('fileInput').value = ''; } catch (e) {} }\n");
        sb.append("  lockFiles();\n");
        sb.append("}\n");
        // Some old browsers never fire onload, so settle on readyState 4 (status 0 means failure)
        sb.append("function watch(x, ok, ng) {\n");
        sb.append("  var d = false;\n");
        sb.append("  function end() { if (d) return; d = true; var s = 0; try { s = x.status; } catch (e) {} if (s) ok(); else ng(); }\n");
        sb.append("  x.onreadystatechange = function() { if (x.readyState === 4) end(); };\n");
        sb.append("  x.onerror = x.onabort = function() { if (d) return; d = true; ng(); };\n");
        sb.append("}\n");

        // Back to the PIN screen. A 401 drops the PIN from the URL; a 429 keeps it.
        sb.append("function showAuth(st, res, msg) {\n");
        sb.append("  authed = false;\n");
        sb.append("  pinRequired = true;\n");
        sb.append("  currentPin = '';\n");
        sb.append("  try { sessionStorage.removeItem('ap_pin'); } catch (e) {}\n");
        sb.append("  if (st === 401) {\n");
        sb.append("    try { if (getQueryParam('pin') && window.history && history.replaceState) history.replaceState(null, '', location.pathname); } catch (e) {}\n");
        sb.append("  }\n");
        sb.append("  document.getElementById('mainContent').style.display = 'none';\n");
        sb.append("  document.getElementById('authCard').style.display = 'block';\n");
        sb.append("  document.getElementById('pinInput').value = '';\n");
        sb.append("  var el = document.getElementById('authError');\n");
        sb.append("  stopLock();\n");
        sb.append("  if (res && res.retryAfter > 0) {\n");
        sb.append("    var until = new Date().getTime() + res.retryAfter * 1000;\n");
        sb.append("    var tickLock = function() {\n");
        sb.append("      var n = Math.ceil((until - new Date().getTime()) / 1000);\n");
        sb.append("      if (n <= 0) { el.innerText = ''; stopLock(); return; }\n");
        sb.append("      el.innerText = '").append(tLockPre).append("' + n + '").append(tLockPost).append("';\n");
        sb.append("    };\n");
        sb.append("    tickLock();\n");
        sb.append("    lockTimer = setInterval(tickLock, 1000);\n");
        sb.append("  } else {\n");
        sb.append("    el.innerText = msg;\n");
        sb.append("  }\n");
        sb.append("}\n");
        sb.append("function stopLock() { if (lockTimer) { clearInterval(lockTimer); lockTimer = null; } }\n");
        sb.append("function parseRes(x) { try { return JSON.parse(x.responseText); } catch (e) { return null; } }\n");

        sb.append("function authenticate() {\n");
        sb.append("  if (authing) return;\n");
        sb.append("  var pin = document.getElementById('pinInput').value.trim();\n");
        sb.append("  if (!pin) return;\n");
        sb.append("  authing = true;\n");
        sb.append("  var xhr = new XMLHttpRequest();\n");
        sb.append("  var fail = function() { authing = false; document.getElementById('authError').innerText = 'Connection error'; };\n");
        sb.append("  try {\n");
        sb.append("    xhr.open('POST', '/api/auth', true);\n");
        sb.append("    watch(xhr, function() {\n");
        sb.append("      authing = false;\n");
        sb.append("      if (xhr.status === 200) {\n");
        sb.append("        stopLock();\n");
        sb.append("        document.getElementById('authError').innerText = '';\n");
        sb.append("        currentPin = pin;\n");
        sb.append("        authed = true;\n");
        sb.append("        mem('sessionStorage', 'ap_pin', pin);\n");
        sb.append("        document.getElementById('authCard').style.display = 'none';\n");
        sb.append("        document.getElementById('mainContent').style.display = 'block';\n");
        sb.append("        loadFiles();\n");
        sb.append("      } else if (xhr.status === 401 || xhr.status === 429) {\n");
        sb.append("        showAuth(xhr.status, parseRes(xhr), '").append(tPinError).append("');\n");
        sb.append("      } else {\n");
        sb.append("        document.getElementById('authError').innerText = 'Connection error';\n");
        sb.append("      }\n");
        sb.append("    }, fail);\n");
        sb.append("    xhr.setRequestHeader('Content-Type', 'application/json');\n");
        sb.append("    xhr.send(JSON.stringify({pin: pin}));\n");
        sb.append("  } catch (e) { fail(); }\n");
        sb.append("}\n");

        sb.append("function formatSize(b) {\n");
        sb.append("  if (b < 1024) return b + ' B';\n");
        sb.append("  if (b < 1048576) return (b / 1024).toFixed(1) + ' KB';\n");
        sb.append("  if (b < 1073741824) return (b / 1048576).toFixed(1) + ' MB';\n");
        sb.append("  return (b / 1073741824).toFixed(2) + ' GB';\n");
        sb.append("}\n");

        sb.append("function loadFiles() {\n");
        sb.append("  if (!authed) return;\n");
        sb.append("  var used = currentPin;\n");
        sb.append("  var xhr = new XMLHttpRequest();\n");
        sb.append("  try {\n");
        sb.append("    xhr.open('GET', '/api/files' + (currentPin ? '?pin=' + encodeURIComponent(currentPin) : ''), true);\n");
        sb.append("    watch(xhr, function() {\n");
        sb.append("      if (!authed || used !== currentPin) return;\n");
        sb.append("      if (xhr.status === 401 || xhr.status === 429) {\n");
        sb.append("        showAuth(xhr.status, parseRes(xhr), '").append(tPinNeed).append("');\n");
        sb.append("        return;\n");
        sb.append("      }\n");
        sb.append("      var data = xhr.status === 200 ? parseRes(xhr) : null;\n");
        sb.append("      if (!data) return;\n");
        sb.append("      renderFiles(data.files || []);\n");
        sb.append("      sharedText = data.sharedText || '';\n");
        sb.append("      document.getElementById('deviceText').innerText = data.sharedText || '").append(tNoText).append("';\n");
        sb.append("      document.getElementById('copyBtn').style.display = sharedText ? 'inline-block' : 'none';\n");
        sb.append("    }, function() {});\n");
        sb.append("    xhr.send();\n");
        sb.append("  } catch (e) {}\n");
        sb.append("}\n");

        // The name goes in the path: old Android browsers take the file name from the last URL segment
        sb.append("function enc(s) { try { return encodeURIComponent(s); } catch (e) { return 'file'; } }\n");
        sb.append("function renderFiles(files) {\n");
        sb.append("  var el = document.getElementById('fileList');\n");
        sb.append("  var countEl = document.getElementById('fileCount');\n");
        sb.append("  var zipBtn = document.getElementById('zipBtn');\n");
        sb.append("  countEl.innerText = files.length;\n");
        sb.append("  if (!files || files.length === 0) {\n");
        sb.append("    el.innerHTML = '<div class=\"muted\" style=\"font-size:0.875rem;\">").append(tNoFiles).append("</div>';\n");
        sb.append("    zipBtn.style.display = 'none';\n");
        sb.append("    return;\n");
        sb.append("  }\n");
        sb.append("  zipBtn.style.display = 'inline-block';\n");
        sb.append("  var html = '';\n");
        sb.append("  for (var i = 0; i < files.length; i++) {\n");
        sb.append("    var f = files[i];\n");
        sb.append("    var dlUrl = '/api/download/' + enc(f.name) + '?id=' + encodeURIComponent(f.id) + (currentPin ? '&pin=' + encodeURIComponent(currentPin) : '');\n");
        sb.append("    html += '<div class=\"file-item\">';\n");
        sb.append("    html += '<div><div class=\"file-name\">' + escapeHtml(f.name) + '</div><div class=\"file-meta\">' + formatSize(f.size) + '</div></div>';\n");
        sb.append("    html += '<a href=\"' + dlUrl + '\" class=\"btn btn-sm btn-outline btn-link\" download>' + (old ? '").append(tSave).append("' : '&#11015;') + '</a>';\n");
        sb.append("    html += '</div>';\n");
        sb.append("  }\n");
        sb.append("  el.innerHTML = html;\n");
        sb.append("}\n");

        sb.append("function escapeHtml(s) { return String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;'); }\n");

        sb.append("function downloadZip() {\n");
        sb.append("  location.href = '/api/zip' + (currentPin ? '?pin=' + encodeURIComponent(currentPin) : '');\n");
        sb.append("}\n");

        sb.append("function setBusy(b) {\n");
        sb.append("  busy = b;\n");
        sb.append("  document.getElementById('textToSend').disabled = b;\n");
        sb.append("  document.getElementById('sendTextBtn').disabled = b;\n");
        sb.append("  lockFiles();\n");
        sb.append("}\n");
        sb.append("function askPhone(url, body, el, done) {\n");
        sb.append("  setBusy(true);\n");
        sb.append("  var start = new Date().getTime();\n");
        sb.append("  var finished = false;\n");
        sb.append("  var timer = null;\n");
        sb.append("  var xhr = new XMLHttpRequest();\n");
        sb.append("  function finish(st, res) {\n");
        sb.append("    if (finished) return;\n");
        sb.append("    finished = true;\n");
        sb.append("    clearInterval(timer);\n");
        sb.append("    setBusy(false);\n");
        sb.append("    done(st, res);\n");
        sb.append("  }\n");
        sb.append("  function tick() {\n");
        sb.append("    var el2 = Math.floor((new Date().getTime() - start) / 1000);\n");
        sb.append("    var left = waitSec - el2;\n");
        sb.append("    el.className = 'status-msg';\n");
        sb.append("    el.innerText = '").append(tWaitAccept).append(" ").append(tRemainPre).append("' + (left > 0 ? left : 0) + '").append(tRemainPost).append("';\n");
        sb.append("    if (left < -10) { try { xhr.abort(); } catch (e) {} finish(0, null); }\n");
        sb.append("  }\n");
        sb.append("  tick();\n");
        sb.append("  timer = setInterval(tick, 1000);\n");
        sb.append("  try {\n");
        sb.append("    xhr.open('POST', url, true);\n");
        sb.append("    watch(xhr, function() {\n");
        sb.append("      var res = null;\n");
        sb.append("      try { res = JSON.parse(xhr.responseText); } catch (e) { res = null; }\n");
        sb.append("      finish(xhr.status, res);\n");
        sb.append("    }, function() { finish(0, null); });\n");
        sb.append("    xhr.setRequestHeader('Content-Type', 'application/json');\n");
        sb.append("    xhr.send(body);\n");
        sb.append("  } catch (e) { finish(0, null); }\n");
        sb.append("}\n");
        sb.append("function whyNot(st, res) {\n");
        sb.append("  var r = res ? res.result : '';\n");
        sb.append("  if (r === 'timeout') return '").append(tTimeout).append("';\n");
        sb.append("  if (r === 'busy') return '").append(tBusy).append("';\n");
        sb.append("  if (r === 'declined') return '").append(tDeclined).append("';\n");
        sb.append("  if (st === 507) return '").append(tNoStorage).append("';\n");
        sb.append("  return '").append(tUploadFail).append("' + (st ? ' (' + st + ')' : '');\n");
        sb.append("}\n");
        sb.append("function handleFiles(files) {\n");
        sb.append("  if (busy || sending > 0 || !files || files.length === 0) return;\n");
        sb.append("  keep(1);\n");
        sb.append("  var statusEl = document.getElementById('uploadStatus');\n");
        sb.append("  var pBar = document.getElementById('progressBar');\n");
        sb.append("  var pFill = document.getElementById('progressFill');\n");
        sb.append("  pBar.style.display = 'block';\n");
        sb.append("  pFill.style.width = '0%';\n");
        sb.append("  var meta = [];\n");
        sb.append("  for (var j = 0; j < files.length; j++) {\n");
        sb.append("    meta.push({name: files[j].name, size: files[j].size, mimeType: files[j].type || 'application/octet-stream'});\n");
        sb.append("  }\n");
        sb.append("  askPhone('/api/prepare', JSON.stringify({alias: '").append(tBrowserAlias).append("', files: meta}), statusEl, function(st, res) {\n");
        sb.append("    if (st === 200 && res && res.accepted === true && res.token) {\n");
        sb.append("      doUpload(files, res.token, statusEl, pFill);\n");
        sb.append("      return;\n");
        sb.append("    }\n");
        sb.append("    keep(-1);\n");
        sb.append("    pBar.style.display = 'none';\n");
        sb.append("    statusEl.className = 'status-msg status-error';\n");
        sb.append("    statusEl.innerText = whyNot(st, res);\n");
        sb.append("  });\n");
        sb.append("}\n");
        // keep(-1) runs exactly once per transfer, whichever way it ends
        sb.append("function doUpload(files, token, statusEl, pFill) {\n");
        sb.append("  statusEl.innerText = '").append(tUploading).append("';\n");
        sb.append("  var over = false;\n");
        sb.append("  function bad(code) {\n");
        sb.append("    if (over) return;\n");
        sb.append("    over = true;\n");
        sb.append("    keep(-1);\n");
        sb.append("    statusEl.className = 'status-msg status-error';\n");
        sb.append("    statusEl.innerText = '").append(tUploadFail).append("' + (code ? ' (' + code + ')' : '');\n");
        sb.append("  }\n");
        sb.append("  try {\n");
        sb.append("    var fd = new FormData();\n");
        sb.append("    for (var i = 0; i < files.length; i++) {\n");
        sb.append("      fd.append('file', files[i], files[i].name);\n");
        sb.append("    }\n");
        sb.append("    var xhr = new XMLHttpRequest();\n");
        sb.append("    xhr.open('POST', '/api/upload?token=' + encodeURIComponent(token), true);\n");
        sb.append("    watch(xhr, function() {\n");
        sb.append("      if (xhr.status !== 200) { bad(xhr.status); return; }\n");
        sb.append("      if (over) return;\n");
        sb.append("      over = true;\n");
        sb.append("      keep(-1);\n");
        sb.append("      pFill.style.width = '100%';\n");
        sb.append("      statusEl.className = 'status-msg status-success';\n");
        sb.append("      statusEl.innerText = '").append(tUploadSuccess).append("';\n");
        sb.append("      var up = null;\n");
        sb.append("      try { up = JSON.parse(xhr.responseText); } catch (e) { up = null; }\n");
        sb.append("      if (up && up.skipped && up.skipped.length > 0) {\n");
        sb.append("        statusEl.className = 'status-msg status-error';\n");
        sb.append("        statusEl.innerText = '").append(tSkipped).append("' + up.skipped.join(', ');\n");
        sb.append("      }\n");
        sb.append("      loadFiles();\n");
        sb.append("    }, function() { bad(0); });\n");
        sb.append("    if (xhr.upload) xhr.upload.onprogress = function(e) {\n");
        sb.append("      if (e.lengthComputable) {\n");
        sb.append("        var pct = Math.round((e.loaded / e.total) * 100);\n");
        sb.append("        pFill.style.width = pct + '%';\n");
        sb.append("        statusEl.innerText = '").append(tUploading).append(" ' + pct + '%';\n");
        sb.append("      }\n");
        sb.append("    };\n");
        sb.append("    xhr.send(fd);\n");
        sb.append("  } catch (e) { bad(0); }\n");
        sb.append("}\n");

        sb.append("function copyText() {\n");
        sb.append("  var t = sharedText;\n");
        sb.append("  if (!t) return;\n");
        sb.append("  try {\n");
        sb.append("    if (navigator.clipboard && navigator.clipboard.writeText) {\n");
        sb.append("      navigator.clipboard.writeText(t).then(function() {\n");
        sb.append("        document.getElementById('copyHelp').style.display = 'none';\n");
        sb.append("        alert('").append(tCopied).append("');\n");
        sb.append("      }, function() { fallbackCopy(t); });\n");
        sb.append("      return;\n");
        sb.append("    }\n");
        sb.append("  } catch (e) {}\n");
        sb.append("  fallbackCopy(t);\n");
        sb.append("}\n");

        // The selection lives in copyBox because the 5s refresh rewrites deviceText
        sb.append("function fallbackCopy(text) {\n");
        sb.append("  var help = document.getElementById('copyHelp');\n");
        sb.append("  var box = document.getElementById('copyBox');\n");
        sb.append("  help.style.display = 'block';\n");
        sb.append("  box.value = text;\n");
        sb.append("  try { box.focus(); } catch (e) {}\n");
        sb.append("  try { box.select(); } catch (e) {}\n");
        sb.append("  try { box.setSelectionRange(0, text.length); } catch (e) {}\n");
        sb.append("  var ok = false;\n");
        sb.append("  try { ok = document.execCommand('copy') === true; } catch (e) { ok = false; }\n");
        // The old Android stock browser answers true without copying anything (seen on 2.3.7)
        sb.append("  if (/Android [1-4]\\.(?!.*(Chrome|Trident|Gecko\\/))/.test(navigator.userAgent)) ok = false;\n");
        sb.append("  if (ok) {\n");
        sb.append("    help.style.display = 'none';\n");
        sb.append("    alert('").append(tCopied).append("');\n");
        sb.append("  }\n");
        sb.append("}\n");

        sb.append("function sendText() {\n");
        sb.append("  if (busy) return;\n");
        sb.append("  var ta = document.getElementById('textToSend');\n");
        sb.append("  var st = document.getElementById('textStatus');\n");
        sb.append("  if (!ta.value) return;\n");
        sb.append("  var url = '/api/text' + (currentPin ? '?pin=' + encodeURIComponent(currentPin) : '');\n");
        sb.append("  var used = currentPin;\n");
        sb.append("  askPhone(url, JSON.stringify({alias: '").append(tBrowserAlias).append("', text: ta.value}), st, function(code, res) {\n");
        // 429 is also the "busy" answer, so only a retryAfter means a PIN lockout
        sb.append("    if ((code === 401 || (code === 429 && res && res.retryAfter > 0)) && authed && used === currentPin) {\n");
        sb.append("      st.innerText = '';\n");
        sb.append("      showAuth(code, res, '").append(tPinNeed).append("');\n");
        sb.append("      return;\n");
        sb.append("    }\n");
        sb.append("    if (code === 200 && res && res.success === true) {\n");
        sb.append("      ta.value = '';\n");
        sb.append("      st.className = 'status-msg status-success';\n");
        sb.append("      st.innerText = '").append(tUploadSuccess).append("';\n");
        sb.append("    } else {\n");
        sb.append("      st.className = 'status-msg status-error';\n");
        sb.append("      st.innerText = whyNot(code, res);\n");
        sb.append("    }\n");
        sb.append("  });\n");
        sb.append("}\n");

        // True when this browser can pick files and post them
        sb.append("function canSend() {\n");
        // These report a working file input but ignore it (Android 4.4 to 4.4.2: a WebView bug, fixed in 4.4.3)
        sb.append("  if (/Windows Phone (OS 7|8\\.0)|XBLWP7|ZuneWP7|Trident\\/6.*WPDesktop|Android 4\\.4(\\.[0-2])?;.*Version\\/4\\.0 Chrome\\/30\\./.test(navigator.userAgent)) return false;\n");
        sb.append("  var i = document.createElement('input');\n");
        sb.append("  try { i.type = 'file'; } catch (e) { return false; }\n");
        sb.append("  return !!window.FormData && i.type === 'file' && !i.disabled && 'files' in i;\n");
        sb.append("}\n");

        // Drag & drop handlers and click delegation
        sb.append("var dz = document.getElementById('dropzone');\n");
        sb.append("if (dz.addEventListener) {\n");
        sb.append("  ['dragenter','dragover'].forEach(function(n) { dz.addEventListener(n, function(e) { e.preventDefault(); dz.className = 'dropzone hover'; }); });\n");
        sb.append("  ['dragleave','drop'].forEach(function(n) { dz.addEventListener(n, function(e) { e.preventDefault(); dz.className = 'dropzone'; }); });\n");
        sb.append("  dz.addEventListener('drop', function(e) { if (e.dataTransfer && e.dataTransfer.files) handleFiles(e.dataTransfer.files); });\n");
        sb.append("  dz.addEventListener('click', function(e) { if (!busy && sending === 0 && e.target.tagName !== 'LABEL' && e.target.tagName !== 'INPUT') document.getElementById('fileInput').click(); });\n");
        sb.append("}\n");
        sb.append("if (!canSend()) {\n");
        sb.append("  dz.style.display = 'none';\n");
        sb.append("  document.getElementById('fileInput').style.display = 'none';\n");
        sb.append("  document.getElementById('noSend').style.display = 'block';\n");
        sb.append("}\n");

        // Auto unlock if PIN is in query parameter or already authenticated
        sb.append("if (currentPin) {\n");
        sb.append("  document.getElementById('pinInput').value = currentPin;\n");
        sb.append("  if (pinRequired) authenticate(); else loadFiles();\n");
        sb.append("} else if (!pinRequired) {\n");
        sb.append("  loadFiles();\n");
        sb.append("}\n");

        // Automatic polling every 5s when unlocked
        sb.append("setInterval(function() {\n");
        sb.append("  if (authed) {\n");
        sb.append("    loadFiles();\n");
        sb.append("  }\n");
        sb.append("}, 5000);\n");

        sb.append("</script>\n");

        // String literals never span lines, so dropping leading spaces is safe
        String page = sb.toString().replaceAll("(?m)^ +", "");
        return page + reloadWhenDamaged(page) + "</body>\n</html>";
    }

    /**
     * The Android 2.3 browser now and then loses one character of a page where two network reads meet
     * (about one load in eight), which breaks the script. Compares the script length there and reloads,
     * at most 5 times in a row. Waits for the load to finish, because a reload during it is not reliable
     * there. Other browsers skip this.
     */
    private static String reloadWhenDamaged(String page) {
        int start = page.indexOf("<script>") + "<script>".length();
        int length = page.indexOf("</script>", start) - start;
        return "<script>\n"
                + "if (/Android 2\\./.test(navigator.userAgent)) window.onload = function() { try {\n"
                + "var st = window.sessionStorage, n = +st.getItem('ap_reload') || 0;\n"
                + "if (document.getElementsByTagName('script')[0].innerHTML.length !== " + length + " && n < 5) {\n"
                + "st.setItem('ap_reload', n + 1);\n"
                + "location.reload();\n"
                + "} else st.removeItem('ap_reload');\n"
                + "} catch (e) {} };\n"
                + "</script>\n";
    }

    /**
     * Builds and returns the portal HTML as a UTF-8 encoded byte array.
     *
     * @param lang        language code ("ja" or "en")
     * @param pinRequired whether PIN authentication is required
     * @param deviceAlias device display name
     * @return UTF-8 encoded byte array
     */
    public static byte[] buildBytes(String lang, boolean pinRequired, String deviceAlias) {
        return Utf8.encode(build(lang, pinRequired, deviceAlias));
    }
}
