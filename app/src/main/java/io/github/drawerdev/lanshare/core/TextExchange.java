// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/**
 * Decisions for receiving text over HTTP and for what GET /api/text returns.
 * Pure Java, no Android dependency.
 */
public final class TextExchange {

    private TextExchange() {
    }

    public interface Asker {
        ConsentQueue.Result ask(String alias, String text);
    }

    public interface Clipboard {
        String read();
    }

    public static final class Reply {
        public final int status;
        public final String json;

        Reply(int status, String json) {
            this.status = status;
            this.json = json;
        }
    }

    private static final String DEFAULT_ALIAS = "Remote Device";

    /**
     * Asks the user. The text is kept by the question itself; the device clipboard is never written.
     * Refusals use 403 and 429, never 408: browsers resend a request that got 408 by themselves.
     */
    public static Reply receive(String body, Asker asker) {
        String text = body != null ? body : "";
        String alias = DEFAULT_ALIAS;
        try {
            JsonMini.JsonObject obj = JsonMini.parseObject(text);
            Object t = obj.get("text");
            if (t instanceof String) {
                text = (String) t;
            }
            Object a = obj.get("alias");
            if (a instanceof String && ((String) a).length() > 0) {
                alias = (String) a;
            }
        } catch (Throwable ignored) {
            // Not a JSON object: the whole body is the text.
        }

        if (text.length() == 0) {
            return new Reply(400, "{\"success\":false,\"error\":\"Empty text\"}");
        }

        ConsentQueue.Result result = asker != null ? asker.ask(alias, text) : ConsentQueue.Result.DECLINED;
        if (result == ConsentQueue.Result.APPROVED) {
            return new Reply(200, "{\"success\":true}");
        }
        int status = result == ConsentQueue.Result.BUSY ? 429 : 403;
        return new Reply(status, "{\"success\":false,\"result\":\"" + result.code() + "\"}");
    }

    /** With the PIN on the device clipboard is returned as before; with it off only the text shared in the app. */
    public static String textForClients(boolean pinRequired, Clipboard clipboard, String sharedText) {
        String text = pinRequired ? clipboard.read() : sharedText;
        return text != null ? text : "";
    }

    /** One line for a title: control characters become spaces, bidi controls are dropped. */
    public static String oneLine(String s, int maxChars) {
        return clean(s, maxChars, false);
    }

    /** Several lines for a preview: line breaks stay, other control and bidi controls as in oneLine. */
    public static String preview(String text, int maxChars) {
        return clean(text, maxChars, true);
    }

    private static String clean(String s, int maxChars, boolean keepNewlines) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(s.length(), maxChars + 8));
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (isBidiControl(c)) {
                continue;
            }
            if (c == '\r') {
                if (keepNewlines) {
                    if (i + 1 < n && s.charAt(i + 1) == '\n') {
                        continue;
                    }
                    sb.append('\n');
                } else {
                    sb.append(' ');
                }
            } else if (c == '\n' || c == '\u2028' || c == '\u2029') {
                sb.append(keepNewlines ? '\n' : ' ');
            } else if (Character.isISOControl(c)) {
                sb.append(' ');
            } else {
                sb.append(c);
            }
        }
        String out = sb.toString().trim();
        if (maxChars >= 0 && out.length() > maxChars) {
            int end = maxChars;
            if (end > 0 && Character.isHighSurrogate(out.charAt(end - 1))
                    && Character.isLowSurrogate(out.charAt(end))) {
                end--;
            }
            out = out.substring(0, end) + "\u2026";
        }
        return out;
    }

    static boolean isBidiControl(char c) {
        return (c >= '\u202a' && c <= '\u202e') || (c >= '\u2066' && c <= '\u2069')
                || c == '\u200e' || c == '\u200f';
    }
}
