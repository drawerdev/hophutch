// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import io.github.drawerdev.lanshare.ui.ThemeHelper;
import org.junit.Assert;
import org.junit.Test;

public class PortalHtmlBuilderTest {

    @Test
    public void testBuildEnglishWithPin() {
        String html = PortalHtmlBuilder.build("en", true, "Pixel 8");
        Assert.assertNotNull(html);
        Assert.assertTrue(html.startsWith("<!DOCTYPE html>"));
        Assert.assertTrue(html.contains("Pixel 8"));
        Assert.assertTrue(html.contains("Shared Files"));
        Assert.assertTrue(html.contains("PIN Authentication"));
        Assert.assertTrue(html.contains("id=\"authCard\" style=\"display: block;\""));
        Assert.assertTrue(html.contains("label for=\"fileInput\""));
        Assert.assertTrue(html.contains("fallbackCopy"));
        Assert.assertTrue(html.contains("execCommand"));
        Assert.assertTrue(html.contains("setInterval"));
        Assert.assertTrue(html.contains("5000"));
        Assert.assertTrue(html.contains("loadFiles()"));
        Assert.assertTrue(html.contains("Send photos & files to this phone"));
        Assert.assertTrue(html.contains("/api/prepare"));
        Assert.assertTrue(html.contains("/api/upload?token="));
        Assert.assertTrue(html.contains("Waiting for the phone to accept..."));
        Assert.assertTrue(html.contains("The phone declined the transfer"));
        Assert.assertTrue(html.contains("Not enough storage on the phone"));
        Assert.assertFalse(html.contains("'/api/upload' + (currentPin"));

        // Verify size is well under 25KB (25600 bytes)
        byte[] bytes = Utf8.encode(html);
        Assert.assertTrue("HTML size must be < 25KB, actual: " + bytes.length, bytes.length < 25600);

        // Verify zero external CDN references
        Assert.assertFalse("Must not load external scripts/CDNs", html.contains("http://"));
        Assert.assertFalse("Must not load external scripts/CDNs", html.contains("https://"));
        Assert.assertFalse("Must not reference Google Fonts", html.contains("fonts.googleapis.com"));
    }

    @Test
    public void testBuildJapaneseWithoutPin() {
        String html = PortalHtmlBuilder.build("ja", false, "タブレット");
        Assert.assertNotNull(html);
        Assert.assertTrue(html.contains("タブレット"));
        Assert.assertTrue(html.contains("共有ファイル"));
        Assert.assertTrue(html.contains("ファイルを送信"));
        Assert.assertTrue(html.contains("写真・ファイルを選択"));
        Assert.assertTrue(html.contains("更新"));
        Assert.assertTrue(html.contains("このスマホへ写真やファイルを送信"));
        Assert.assertTrue(html.contains("/api/prepare"));
        Assert.assertTrue(html.contains("/api/upload?token="));
        Assert.assertTrue(html.contains("受け取る側の承認を待っています..."));
        Assert.assertTrue(html.contains("受け取る側が断りました"));
        Assert.assertTrue(html.contains("受け取る側の空き容量が足りません"));
        Assert.assertFalse(html.contains("'/api/upload' + (currentPin"));
        Assert.assertTrue(html.contains("id=\"authCard\" style=\"display: none;\""));

        byte[] bytes = PortalHtmlBuilder.buildBytes("ja", false, "タブレット");
        Assert.assertTrue("HTML size must be < 25KB, actual: " + bytes.length, bytes.length < 25600);
    }

    @Test
    public void testWaitingCountdownAndSharedHelpers() {
        String en = PortalHtmlBuilder.build("en", true, "Pixel 8");
        // The remaining seconds come from the Java constant, not a literal in the page.
        Assert.assertTrue(en.contains("var waitSec = " + (ConsentQueue.TOTAL_WAIT_MS / 1000L) + ";"));
        Assert.assertTrue(en.contains("function setBusy(b)"));
        Assert.assertTrue(en.contains("function askPhone(url, body, el, done)"));
        Assert.assertTrue(en.contains("function whyNot(st, res)"));
        Assert.assertTrue(en.contains("id=\"sendTextBtn\""));
        Assert.assertTrue(en.contains("id=\"textStatus\""));
        Assert.assertTrue(en.contains("new Date().getTime()"));
        Assert.assertTrue(en.contains("clearInterval(timer)"));
        Assert.assertTrue(en.contains("x.onabort"));
        Assert.assertTrue(en.contains("x.onerror"));
        Assert.assertTrue(en.contains("function watch(x, ok, ng)"));
        Assert.assertTrue(en.contains("left < -10"));
        Assert.assertTrue(en.contains("if (busy"));
        Assert.assertTrue(en.contains("askPhone('/api/prepare'"));
        Assert.assertTrue(en.contains("'/api/text'"));
        Assert.assertTrue(en.contains("JSON.stringify({alias: 'Web browser', text: ta.value})"));
        Assert.assertTrue(en.contains("res.result"));
        Assert.assertFalse("sendText must not use alert", en.contains("alert('Upload complete!')"));
        Assert.assertTrue(en.contains("data.sharedText || 'No text shared yet'"));
        Assert.assertFalse(en.contains("ES6"));
        Assert.assertFalse(en.contains("=>"));
        Assert.assertFalse(en.contains("let "));
    }

    @Test
    public void testNewMessagesInBothLanguages() {
        String en = PortalHtmlBuilder.build("en", false, "Pixel 8");
        Assert.assertTrue(en.contains("No answer in time"));
        Assert.assertTrue(en.contains("The phone is busy with other requests. Please try again shortly"));
        Assert.assertTrue(en.contains("s left)"));

        String ja = PortalHtmlBuilder.build("ja", false, "Pixel 8");
        Assert.assertTrue(ja.contains("時間内に返事がありませんでした"));
        Assert.assertTrue(ja.contains("ほかの受け取りの確認を待っています。少し後でもう一度送ってください"));
        Assert.assertTrue(ja.contains("（残り"));
        Assert.assertTrue(ja.contains("共有テキストはありません"));
    }

    @Test
    public void testHtmlStaysUnderTheSizeLimitInBothLanguages() {
        String[] langs = {"en", "ja"};
        boolean[] pins = {true, false};
        for (int i = 0; i < langs.length; i++) {
            for (int j = 0; j < pins.length; j++) {
                int len = PortalHtmlBuilder.buildBytes(langs[i], pins[j], "Pixel 8").length;
                Assert.assertTrue(langs[i] + " pin=" + pins[j] + " size: " + len, len < 25600);
            }
        }
    }

    private static String cssHex(int color) {
        return "#" + Integer.toHexString(color).substring(2);
    }

    @Test
    public void testPageUsesTheAppPalette() {
        String html = PortalHtmlBuilder.build("en", true, "Pixel 8");
        String[] old = {"#2563eb", "#1d4ed8", "#3b82f6", "#0f172a", "#64748b", "#94a3b8", "#f8fafc",
                "#f1f5f9", "#e2e8f0", "#090d16", "#131b2e", "#222f49", "#1a253c"};
        for (int i = 0; i < old.length; i++) {
            Assert.assertFalse(old[i], html.toLowerCase(java.util.Locale.US).contains(old[i]));
        }
        int[] used = {ThemeHelper.COLOR_ACCENT, ThemeHelper.COLOR_BG_CANVAS_LIGHT, ThemeHelper.COLOR_BG_CANVAS_DARK,
                ThemeHelper.COLOR_TEXT_PRIMARY_LIGHT, ThemeHelper.COLOR_TEXT_PRIMARY_DARK};
        for (int i = 0; i < used.length; i++) {
            Assert.assertTrue(cssHex(used[i]), html.contains(cssHex(used[i])));
        }
    }

    private static String styleOf(String html) {
        int a = html.indexOf("<style>");
        int b = html.indexOf("</style>");
        Assert.assertTrue(a >= 0 && b > a);
        return html.substring(a + 7, b);
    }

    @Test
    public void testEveryCssVariableHasAFixedFallbackBeforeIt() {
        String[] langs = {"en", "ja"};
        for (int l = 0; l < langs.length; l++) {
            String html = PortalHtmlBuilder.build(langs[l], true, "Pixel 8");
            String css = styleOf(html);
            java.util.regex.Matcher rule = java.util.regex.Pattern.compile("\\{([^{}]*)\\}").matcher(css);
            int checked = 0;
            while (rule.find()) {
                String[] decls = rule.group(1).split(";");
                String prevProp = null;
                String prevValue = null;
                for (int i = 0; i < decls.length; i++) {
                    String d = decls[i].trim();
                    if (d.length() == 0) {
                        continue;
                    }
                    int colon = d.indexOf(':');
                    String prop = d.substring(0, colon).trim();
                    String value = d.substring(colon + 1).trim();
                    if (!prop.startsWith("--") && value.contains("var(--")) {
                        Assert.assertEquals("no fallback before: " + d, prop, prevProp);
                        Assert.assertFalse("fallback uses var: " + d, prevValue.contains("var("));
                        checked++;
                    }
                    prevProp = prop;
                    prevValue = value;
                }
            }
            Assert.assertTrue("expected many var() declarations", checked > 20);
            String outside = html.substring(0, html.indexOf("<style>")) + html.substring(html.indexOf("</style>"));
            Assert.assertFalse("var(-- outside <style>", outside.contains("var(--"));
        }
    }

    @Test
    public void testNoModernOnlyConstructs() {
        String[] langs = {"en", "ja"};
        for (int l = 0; l < langs.length; l++) {
            String html = PortalHtmlBuilder.build(langs[l], true, "Pixel 8");
            Assert.assertFalse(html.contains("gap:"));
            Assert.assertFalse(html.contains("classList"));
            Assert.assertFalse(html.contains(".catch("));
            Assert.assertFalse(html.contains("accept="));
            Assert.assertFalse(html.contains("'flex'"));
            Assert.assertFalse(html.contains("=>"));
            Assert.assertFalse(html.contains("let "));
            Assert.assertFalse(html.contains("const "));
            // The only direct storage call left is the removeItem in showAuth
            Assert.assertEquals(1, countOf(html, "sessionStorage."));
            Assert.assertEquals(0, countOf(html, "localStorage."));
            Assert.assertTrue(html.contains("sessionStorage.removeItem('ap_pin')"));
            Assert.assertTrue(html.contains("execCommand('copy') === true"));
            Assert.assertTrue(html.contains("/api/download/' + enc(f.name) + '?id='"));
        }
    }

    private static int countOf(String s, String needle) {
        int n = 0;
        int at = 0;
        while ((at = s.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }

    @Test
    public void testNewNoticesInBothLanguages() {
        String en = PortalHtmlBuilder.build("en", false, "Pixel 8");
        Assert.assertTrue(en.contains("This device cannot send files. You can still receive files and send text."));
        Assert.assertTrue(en.contains("Keep this page open until the transfer finishes."));
        Assert.assertTrue(en.contains("Could not copy automatically. Long-press the selected text below (or press Ctrl+C) to copy it."));
        Assert.assertTrue(en.contains("id=\"noSend\""));
        Assert.assertTrue(en.contains("id=\"keepOpen\""));
        Assert.assertTrue(en.contains("id=\"copyBox\""));

        String ja = PortalHtmlBuilder.build("ja", false, "Pixel 8");
        Assert.assertTrue(ja.contains("この端末からは送れません。受け取りとテキストの送信は使えます。"));
        Assert.assertTrue(ja.contains("終わるまでこの画面を開いたままにしてください。"));
        Assert.assertTrue(ja.contains("自動でコピーできませんでした。下の選ばれた文字を長押し（PC は Ctrl+C）でコピーしてください。"));
    }

    @Test
    public void testPinLockoutHandlingInTheBrowser() {
        String en = PortalHtmlBuilder.build("en", true, "Pixel 8");
        Assert.assertTrue(en.contains("var authed = !pinRequired;"));
        Assert.assertTrue(en.contains("var authing = false;"));
        Assert.assertTrue(en.contains("var lockTimer = null;"));
        Assert.assertTrue(en.contains("function showAuth(st, res, msg)"));
        Assert.assertTrue(en.contains("history.replaceState"));
        Assert.assertTrue(en.contains("sessionStorage.removeItem('ap_pin')"));
        Assert.assertTrue(en.contains("if (authing) return;"));
        Assert.assertTrue(en.contains("authing = false"));
        Assert.assertTrue(en.contains("xhr.status === 401 || xhr.status === 429"));
        Assert.assertTrue(en.contains("if (!authed) return;"));
        Assert.assertTrue(en.contains("var used = currentPin;"));
        Assert.assertTrue(en.contains("!authed || used !== currentPin"));
        // 429 also means "busy" for text, so only retryAfter marks a PIN lockout
        Assert.assertTrue(en.contains("code === 429 && res && res.retryAfter > 0"));
        Assert.assertTrue(en.contains("res.retryAfter"));
        Assert.assertTrue(en.contains("if (authed) {"));
        Assert.assertFalse(en.contains("if (!pinRequired || currentPin)"));
        Assert.assertFalse(en.contains("=>"));
        Assert.assertFalse(en.contains("let "));
        Assert.assertFalse(en.contains("const "));
        Assert.assertTrue(en.contains("Too many wrong PINs. Try again in "));
        Assert.assertTrue(en.contains("PIN required. Enter the PIN shown in the app"));

        String ja = PortalHtmlBuilder.build("ja", true, "Pixel 8");
        Assert.assertTrue(ja.contains("PINの間違いが続きました。あと "));
        Assert.assertTrue(ja.contains(" 秒待ってください"));
        Assert.assertTrue(ja.contains("PINが必要です。アプリに表示されているPINを入力してください"));
        Assert.assertFalse(ja.contains("=>"));
        Assert.assertFalse(ja.contains("let "));
        Assert.assertFalse(ja.contains("const "));
    }

    @Test
    public void testBrowsersWithADeadFileInputAreRecognized() {
        String html = PortalHtmlBuilder.build("en", true, "Pixel 8");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("if \\(/(Windows Phone.*)/\\.test\\(navigator\\.userAgent\\)\\) return false;").matcher(html);
        Assert.assertTrue(m.find());
        java.util.regex.Pattern dead = java.util.regex.Pattern.compile(m.group(1));
        String[] cannot = {
                "Mozilla/5.0 (compatible; MSIE 9.0; Windows Phone OS 7.5; Trident/5.0; IEMobile/9.0; NOKIA; Lumia 800)",
                "Mozilla/5.0 (compatible; MSIE 10.0; Windows Phone 8.0; Trident/6.0; IEMobile/10.0; ARM; Touch; NOKIA; Lumia 920)",
                "Mozilla/5.0 (Linux; Android 4.4.2; Android SDK built for x86 Build/KK) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/30.0.0.0 Mobile Safari/537.36",
                "Mozilla/5.0 (Linux; Android 4.4; Nexus 5 Build/KRT16M) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/30.0.0.0 Mobile Safari/537.36"};
        for (int i = 0; i < cannot.length; i++) {
            Assert.assertTrue(cannot[i], dead.matcher(cannot[i]).find());
        }
        String[] can = {
                "Mozilla/5.0 (Mobile; Windows Phone 8.1; Android 4.0; ARM; Trident/7.0; Touch; rv:11.0; IEMobile/11.0; NOKIA; Lumia 520) like iPhone OS 7_0_3 Mac OS X AppleWebKit/537 (KHTML, like Gecko) Mobile Safari/537",
                "Mozilla/5.0 (Windows NT 6.1; WOW64; Trident/7.0; rv:11.0) like Gecko",
                "Mozilla/5.0 (Linux; Android 4.4.2; Nexus 5 Build/KOT49H) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/81.0.4044.138 Mobile Safari/537.36",
                "Mozilla/5.0 (Linux; Android 4.4.4; Nexus 5 Build/KTU84P) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/33.0.0.0 Mobile Safari/537.36",
                "Mozilla/5.0 (BB10; Touch) AppleWebKit/537.35+ (KHTML, like Gecko) Version/10.3.3.2205 Mobile Safari/537.35+",
                "Mozilla/5.0 (iPhone; CPU iPhone OS 12_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/12.1.2 Mobile/15E148 Safari/604.1"};
        for (int i = 0; i < can.length; i++) {
            Assert.assertFalse(can[i], dead.matcher(can[i]).find());
        }
    }

    @Test
    public void testTheSameFileCanBeChosenAgain() {
        String html = PortalHtmlBuilder.build("en", false, "Pixel 8");
        String keep = functionOf(html, "keep(n)");
        Assert.assertTrue(keep.contains("if (sending <= 0) { try { document.getElementById('fileInput').value = ''; }"));
        // Every way a transfer ends goes through keep(-1)
        Assert.assertEquals(3, countOf(html, "keep(-1);"));
    }

    @Test
    public void testNoSecondFileTransferWhileOneRuns() {
        String html = PortalHtmlBuilder.build("en", false, "Pixel 8");
        Assert.assertTrue(functionOf(html, "lockFiles()").contains("var off = busy || sending > 0;"));
        Assert.assertTrue(functionOf(html, "keep(n)").contains("lockFiles();"));
        Assert.assertTrue(functionOf(html, "handleFiles(files)").contains("if (busy || sending > 0 ||"));
        Assert.assertTrue(html.contains("if (!busy && sending === 0 && e.target.tagName"));
        // The end of a text question must not enable the file input of a running transfer
        String setBusy = functionOf(html, "setBusy(b)");
        Assert.assertTrue(setBusy.contains("lockFiles();"));
        Assert.assertFalse(setBusy.contains("fileInput"));
        // Text can still be sent during a transfer
        Assert.assertFalse(functionOf(html, "sendText()").contains("sending"));
    }

    @Test
    public void testCopyNeedsSharedText() {
        String html = PortalHtmlBuilder.build("en", false, "Pixel 8");
        Assert.assertTrue(html.contains("id=\"copyBtn\" style=\"margin-top:6px;display:none;\""));
        Assert.assertTrue(html.contains("sharedText = data.sharedText || '';"));
        Assert.assertTrue(html.contains("document.getElementById('copyBtn').style.display = sharedText ? 'inline-block' : 'none';"));
        String copy = functionOf(html, "copyText()");
        Assert.assertTrue(copy.contains("var t = sharedText;\nif (!t) return;"));
        Assert.assertFalse(copy.contains("deviceText"));
    }

    @Test
    public void testBothDarkBlocksHaveTheSameColours() {
        String css = styleOf(PortalHtmlBuilder.build("en", false, "Pixel 8"));
        int system = css.indexOf(":root {\n", css.indexOf("prefers-color-scheme: dark")) + 8;
        String vars = css.substring(system, css.indexOf("}", system));
        Assert.assertTrue(vars.contains("--bg: #15171c;"));
        Assert.assertTrue(css.contains("body.dark {\n" + vars + "}"));
    }

    /** The source of one function of the page, up to the next one. */
    private static String functionOf(String html, String signature) {
        int a = html.indexOf("function " + signature);
        Assert.assertTrue(signature, a >= 0);
        int b = html.indexOf("\nfunction ", a + 1);
        return html.substring(a, b < 0 ? html.length() : b);
    }

    @Test
    public void testDamagedScriptCheckKnowsTheRealScriptLength() {
        String[] langs = {"en", "ja"};
        for (int l = 0; l < langs.length; l++) {
            String html = PortalHtmlBuilder.build(langs[l], true, "Pixel 8");
            int start = html.indexOf("<script>") + 8;
            int end = html.indexOf("</script>");
            String check = html.substring(html.indexOf("<script>", end));
            Assert.assertTrue(check.contains("innerHTML.length !== " + (end - start) + " && n < 5"));
            Assert.assertTrue(check.contains("if (/Android 2\\./.test(navigator.userAgent)) window.onload = function() { try {"));
            Assert.assertTrue(html.endsWith("</script>\n</body>\n</html>"));
        }
    }

    @Test
    public void testCopyAnswerOfTheOldAndroidBrowserIsNotTrusted() {
        String html = PortalHtmlBuilder.build("en", true, "Pixel 8");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("if \\(/(Android \\[1-4\\].*)/\\.test\\(navigator\\.userAgent\\)\\) ok = false;").matcher(html);
        Assert.assertTrue(m.find());
        java.util.regex.Pattern liar = java.util.regex.Pattern.compile(m.group(1));
        Assert.assertTrue(liar.matcher("Mozilla/5.0 (Linux; U; Android 2.3.7; en-us; Android SDK built for x86 Build/GINGERBREAD) AppleWebKit/533.1 (KHTML, like Gecko) Version/4.0 Mobile Safari/533.1").find());
        Assert.assertTrue(liar.matcher("Mozilla/5.0 (Linux; U; Android 4.0.4; ja-jp; SO-03D Build/6.1.F.0.106) AppleWebKit/534.30 (KHTML, like Gecko) Version/4.0 Mobile Safari/534.30").find());
        Assert.assertFalse(liar.matcher("Mozilla/5.0 (Linux; Android 4.4.2; Nexus 5 Build/KOT49H) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/81.0.4044.138 Mobile Safari/537.36").find());
        Assert.assertFalse(liar.matcher("Mozilla/5.0 (Mobile; Windows Phone 8.1; Android 4.0; ARM; Trident/7.0; Touch; rv:11.0; IEMobile/11.0; NOKIA; Lumia 520) like iPhone OS 7_0_3 Mac OS X AppleWebKit/537 (KHTML, like Gecko) Mobile Safari/537").find());
        Assert.assertFalse(liar.matcher("Mozilla/5.0 (Android 4.4; Mobile; rv:41.0) Gecko/41.0 Firefox/41.0").find());
        Assert.assertFalse(liar.matcher("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36").find());
    }

    @Test
    public void onlyThePartBeforeTheDashOfTheUrlPinIsUsed() {
        for (boolean pinRequired : new boolean[] {true, false}) {
            String html = PortalHtmlBuilder.build("en", pinRequired, "Pixel 8");
            Assert.assertTrue(html.contains("var currentPin = (getQueryParam('pin') || '').split('-')[0]"
                    + " || mem('sessionStorage', 'ap_pin') || '';"));
        }
    }
}
