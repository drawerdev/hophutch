// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.util.ArrayList;
import java.util.List;

/** Decisions of the screens that need no Android classes, so that they can be tested on a PC. */
public final class UiLogic {

    public static final int SHARE_NONE = 0;
    public static final int SHARE_FILES = 1;
    public static final int SHARE_TEXT = 2;

    /** "What to send" opened afresh: a choice replaces the items, and back leaves for the first screen. */
    public static final int OPEN_NEW = 0;
    /** Opened to choose again: a choice replaces the items, and back returns to the devices. */
    public static final int OPEN_REPLACE = 1;
    /** Opened to add: a choice is added, and back returns to the devices. */
    public static final int OPEN_ADD = 2;

    private UiLogic() {
    }

    /**
     * Whether a chosen Uri is on the device itself, so that trying to open it costs no traffic.
     * Other providers, such as cloud ones, might download to open and freeze the screen.
     */
    public static boolean isLocalUri(String scheme, String authority) {
        return "file".equals(scheme)
                || "media".equals(authority)
                || "com.android.providers.media.documents".equals(authority)
                || "com.android.externalstorage.documents".equals(authority)
                || "com.android.providers.downloads.documents".equals(authority);
    }

    public static boolean replacesItems(int openMode) {
        return openMode != OPEN_ADD;
    }

    /** The line under the already chosen items on the "what to send" screen. */
    public static int chosenHint(int openMode) {
        return replacesItems(openMode) ? R.string.what_replaces : R.string.what_adds;
    }

    public static boolean whatReturnsToWho(int openMode) {
        return openMode != OPEN_NEW;
    }

    /** How many of the chosen items the device screen lists. */
    public static int visibleItems(int count, boolean shortScreen, boolean showAll) {
        int limit = shortScreen ? 1 : 3;
        return showAll || count <= limit ? count : limit;
    }

    /** Space above the content of a screen, in dp, for content about {@code content} dp high. */
    public static int topSpace(int screenHeightDp, int content) {
        // 77: the system bars and the title bar
        return Math.max(4, (screenHeightDp - 77 - content) / 2);
    }

    /** Width of the rabbit in pixels, or 0 when it is not drawn. */
    public static int rabbitWidth(int viewWidth, int freeHeight, float density, boolean landscape) {
        float width = Math.min(viewWidth * 0.75f, 360 * density);
        width = Math.min(width, (freeHeight - 16 * density) * 48f / 41.5f);
        return landscape || width < 84 * density ? 0 : (int) width;
    }

    /** The words for how a transfer is connected, or 0 while nothing may be said. */
    public static int linkText(int link) {
        switch (link) {
            case TransferSession.LINK_PINNED:
                return R.string.link_pinned;
            case TransferSession.LINK_ENCRYPTED:
                return R.string.link_encrypted;
            case TransferSession.LINK_PLAIN:
                return R.string.link_plain;
            default:
                return 0;
        }
    }

    /** Whether a failed send may be repeated without encryption. */
    public static boolean offersPlain(int failure) {
        return failure == TransferSession.FAIL_NO_ENCRYPTION;
    }

    /** Title and advice for a failed send, as {title, advice} string ids. */
    public static int[] failureText(int failure) {
        switch (failure) {
            case TransferSession.FAIL_DECLINED:
                return new int[]{R.string.fail_declined, R.string.fail_declined_advice};
            case TransferSession.FAIL_NO_ANSWER:
                return new int[]{R.string.fail_no_answer, R.string.fail_no_answer_advice};
            case TransferSession.FAIL_BUSY:
                return new int[]{R.string.fail_busy, R.string.fail_busy_advice};
            case TransferSession.FAIL_NO_SPACE:
                return new int[]{R.string.fail_no_space, R.string.fail_no_space_advice};
            case TransferSession.FAIL_UNREACHABLE:
                return new int[]{R.string.fail_unreachable, R.string.fail_unreachable_advice};
            case TransferSession.FAIL_LOST:
                return new int[]{R.string.fail_lost, R.string.fail_lost_advice};
            case TransferSession.FAIL_PARTIAL:
                return new int[]{R.string.fail_partial, R.string.fail_partial_advice};
            case TransferSession.FAIL_PEER_UNVERIFIED:
                return new int[]{R.string.fail_peer_unverified, R.string.fail_peer_unverified_advice};
            case TransferSession.FAIL_NO_ENCRYPTION:
                return new int[]{R.string.fail_no_encryption, R.string.fail_no_encryption_advice};
            default:
                return new int[]{R.string.fail_other, R.string.fail_other_advice};
        }
    }

    /** Text for the time left, as {string id, number}; null when unknown. */
    public static int[] timeLeft(long seconds) {
        if (seconds < 0) {
            return null;
        }
        if (seconds < 60) {
            return new int[]{R.string.seconds_left, (int) seconds};
        }
        return new int[]{R.string.minutes_left, (int) Math.min(Integer.MAX_VALUE, (seconds + 59) / 60)};
    }

    /** Ids already shown keep their places, new ones go to the end, gone ones are dropped. */
    public static List<String> keepOrder(List<String> shown, List<String> now) {
        List<String> order = new ArrayList<String>();
        for (int i = 0; i < shown.size(); i++) {
            if (now.contains(shown.get(i))) {
                order.add(shown.get(i));
            }
        }
        for (int i = 0; i < now.size(); i++) {
            if (!order.contains(now.get(i))) {
                order.add(now.get(i));
            }
        }
        return order;
    }

    /** How many entries at the start are the same in both lists. */
    public static int commonPrefix(List<String> a, List<String> b) {
        int n = 0;
        while (n < a.size() && n < b.size() && a.get(n).equals(b.get(n))) {
            n++;
        }
        return n;
    }

    /** True when another entry has the same name. */
    public static boolean isDuplicateName(List<String> names, int index) {
        String name = names.get(index);
        for (int i = 0; i < names.size(); i++) {
            if (i != index && names.get(i) != null && names.get(i).equals(name)) {
                return true;
            }
        }
        return false;
    }

    /** Where shared content goes; files win over a caption that came with them. */
    public static int shareTarget(boolean hasText, int fileCount) {
        if (fileCount > 0) {
            return SHARE_FILES;
        }
        return hasText ? SHARE_TEXT : SHARE_NONE;
    }

    /** "ip:port" as {ip, port}, or null when the form is wrong. */
    public static String[] parseAddress(String address) {
        if (address == null) {
            return null;
        }
        String s = address.trim();
        int colon = s.lastIndexOf(':');
        if (colon <= 0) {
            return null;
        }
        String ip = s.substring(0, colon).trim();
        String port = s.substring(colon + 1).trim();
        if (ip.length() == 0 || ip.indexOf(' ') >= 0 || ip.indexOf('/') >= 0) {
            return null;
        }
        int number = parsePort(port, 1);
        return number < 0 ? null : new String[]{ip, String.valueOf(number)};
    }

    /** The port number, or -1 when it is not a number from min to 65535. */
    public static int parsePort(String text, int min) {
        try {
            int port = Integer.parseInt(text.trim());
            return port >= min && port <= 65535 ? port : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Minutes of the idle-stop choice; 0 means never. */
    public static int idleMinutes(int choice) {
        switch (choice) {
            case 0:
                return 5;
            case 2:
                return 30;
            case 3:
                return 0;
            default:
                return 15;
        }
    }
}
