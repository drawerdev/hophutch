// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.transfer;

import io.github.drawerdev.lanshare.core.ReceivedText;
import io.github.drawerdev.lanshare.core.TextExchange;
import io.github.drawerdev.lanshare.core.Utf8;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.List;

/**
 * What the user is asked to approve: incoming files or incoming text. Immutable, except for what its
 * session records.
 * A text request also holds the finished incoming session with the full text in memory,
 * which is listed only when approved. Only the short preview is shown in the question.
 */
public final class ConsentRequest {

    private static final int ALIAS_MAX_CHARS = 40;
    private static final int PREVIEW_MAX_CHARS = 200;

    private final boolean text;
    private final TransferSession session;
    private final String remoteAddress;
    private final String remoteAlias;
    private final String textPreview;
    private final int textLength;
    private final String contentKey;

    private ConsentRequest(boolean text, TransferSession session, String address, String alias, String preview,
                           int length, String contentKey) {
        this.text = text;
        this.contentKey = contentKey;
        this.session = session;
        this.remoteAddress = address != null ? address : "";
        this.remoteAlias = TextExchange.oneLine(alias, ALIAS_MAX_CHARS);
        this.textPreview = preview;
        this.textLength = length;
    }

    public static ConsentRequest forFiles(TransferSession session) {
        StringBuilder key = new StringBuilder("F");
        appendField(key, session.getRemoteAlias());
        List<TransferItem> items = session.getItems();
        for (int i = 0; i < items.size(); i++) {
            TransferItem item = items.get(i);
            appendField(key, item.getName());
            appendField(key, String.valueOf(item.getSize()));
            appendField(key, item.getMimeType());
        }
        return new ConsentRequest(false, session, session.getRemoteAddress(), session.getRemoteAlias(), "", 0,
                key.toString());
    }

    public static ConsentRequest forText(String address, String alias, String text) {
        String t = text != null ? text : "";
        StringBuilder key = new StringBuilder("T");
        appendField(key, alias);
        appendField(key, sha256Hex(t));
        return new ConsentRequest(true, textSession(address, TextExchange.oneLine(alias, ALIAS_MAX_CHARS), t),
                address, alias, TextExchange.preview(t, PREVIEW_MAX_CHARS), t.length(), key.toString());
    }

    /** A completed incoming transfer of one item that lives only in memory. */
    private static TransferSession textSession(String address, String alias, String text) {
        byte[] bytes = Utf8.encode(text);
        TransferItem item = new TransferItem(ReceivedText.FILE_NAME, bytes.length, ReceivedText.MIME_TYPE, bytes);
        item.setStatus(TransferItem.STATUS_COMPLETED);
        TransferSession session = new TransferSession(address, alias, true, Collections.singletonList(item));
        session.setItemProgress(0, bytes.length);
        session.setState(TransferSession.STATE_COMPLETED);
        return session;
    }

    /** Length-prefixed, so that no content can shift the boundary between fields. */
    private static void appendField(StringBuilder key, String value) {
        if (value == null) {
            key.append('-');
        } else {
            key.append(value.length()).append(':').append(value);
        }
    }

    private static String sha256Hex(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Utf8.encode(text));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (int i = 0; i < digest.length; i++) {
                hex.append(Character.forDigit((digest[i] >> 4) & 0xf, 16));
                hex.append(Character.forDigit(digest[i] & 0xf, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 missing", e);
        }
    }

    /** Equal for the same content from the same alias; never holds the full text. */
    public String getContentKey() {
        return contentKey;
    }

    public boolean isText() {
        return text;
    }

    /** The incoming session: the files to receive, or the already completed text. */
    public TransferSession getSession() {
        return session;
    }

    /** Whether the request arrived over an encrypted connection; kept by the session. */
    public boolean isEncrypted() {
        return session.isEncrypted();
    }

    public void setEncrypted(boolean encrypted) {
        session.setEncrypted(encrypted);
    }

    public String getRemoteAddress() {
        return remoteAddress;
    }

    public String getRemoteAlias() {
        return remoteAlias;
    }

    public String getTextPreview() {
        return textPreview;
    }

    public int getTextLength() {
        return textLength;
    }
}
