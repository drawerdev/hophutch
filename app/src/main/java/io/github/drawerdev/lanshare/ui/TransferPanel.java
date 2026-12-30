// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.compat.ApiCompat;
import io.github.drawerdev.lanshare.core.ReceivedText;
import io.github.drawerdev.lanshare.core.TextExchange;
import io.github.drawerdev.lanshare.core.Utf8;
import io.github.drawerdev.lanshare.transfer.ReceivedGroup;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import io.github.drawerdev.lanshare.transfer.TransferSession;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shows one transfer: waiting for the answer, in progress, or how it ended. */
final class TransferPanel {

    interface Host {
        boolean isDark();

        void cancel(TransferSession session);

        void finishSend();

        void sendMore(TransferSession session);

        void retry(TransferSession session);

        void otherPeer(TransferSession session);

        /** Sends again, this once, without encryption. */
        void sendWithoutEncryption(TransferSession session);

        boolean isShortScreen();

        void receiveMore();

        void endReceiving();

        void open(TransferItem item);

        void copyText(String text);

        void openLink(String url);

        /** The incoming transfers that are listed together. */
        ReceivedGroup receivedGroup();
    }

    private static final int MODE_RUNNING = 0;
    private static final int MODE_SENT = 1;
    private static final int MODE_FAILED = 2;
    private static final int MODE_RECEIVED = 3;
    private static final int TEXT_PREVIEW_MAX_CHARS = 2000;

    private final Activity activity;
    private final Host host;
    private final CountdownView countdown;
    private final IconView mark;
    private final TextView title;
    private final TextView line;
    private final TextView link;
    private final Button plain;
    private final ProgressBar bar;
    private final View numbers;
    private final TextView percent;
    private final TextView bytes;
    private final TextView left;
    private final TextView detail;
    private final LinearLayout items;
    private final LinearLayout groups;
    private final List<TextView> groupHeadings = new ArrayList<TextView>();
    private final TextView note;
    private final Button primary;
    private final Button secondary;
    private TransferSession session;
    private int mode = MODE_RUNNING;
    private String itemsKey = "";
    private String groupsKey = "";
    private String secondaryKey = "";

    TransferPanel(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
        countdown = (CountdownView) activity.findViewById(R.id.tr_countdown);
        mark = (IconView) activity.findViewById(R.id.tr_mark);
        title = (TextView) activity.findViewById(R.id.tr_title);
        line = (TextView) activity.findViewById(R.id.tr_line);
        link = (TextView) activity.findViewById(R.id.tr_link);
        plain = (Button) activity.findViewById(R.id.tr_plain);
        bar = (ProgressBar) activity.findViewById(R.id.tr_bar);
        numbers = activity.findViewById(R.id.tr_numbers);
        percent = (TextView) activity.findViewById(R.id.tr_percent);
        bytes = (TextView) activity.findViewById(R.id.tr_bytes);
        left = (TextView) activity.findViewById(R.id.tr_left);
        detail = (TextView) activity.findViewById(R.id.tr_detail);
        items = (LinearLayout) activity.findViewById(R.id.tr_items);
        groups = (LinearLayout) activity.findViewById(R.id.tr_groups);
        note = (TextView) activity.findViewById(R.id.tr_note);
        primary = (Button) activity.findViewById(R.id.tr_primary);
        secondary = (Button) activity.findViewById(R.id.tr_secondary);
        primary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPrimary();
            }
        });
        secondary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSecondary();
            }
        });
        plain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TransferPanel.this.host.sendWithoutEncryption(session);
            }
        });
    }

    private void onPrimary() {
        if (mode == MODE_SENT) {
            host.finishSend();
        } else if (mode == MODE_FAILED) {
            host.retry(session);
        } else if (mode == MODE_RECEIVED) {
            host.receiveMore();
        }
    }

    private void onSecondary() {
        if (mode == MODE_RUNNING) {
            host.cancel(session);
        } else if (mode == MODE_SENT) {
            host.sendMore(session);
        } else if (mode == MODE_FAILED) {
            host.otherPeer(session);
        } else {
            host.endReceiving();
        }
    }

    /** Drops the views of a result that was left, and with them any received text. */
    void clear() {
        items.removeAllViews();
        groups.removeAllViews();
        groupHeadings.clear();
        itemsKey = "";
        groupsKey = "";
    }

    void render(TransferSession s) {
        session = s;
        plain.setVisibility(View.GONE);
        ReceivedGroup group = s.isIncoming() ? host.receivedGroup() : null;
        showGroups(group == null ? Collections.<TransferSession>emptyList()
                : !s.isFinished() ? group.without(s)
                : group.size() >= 2 ? group.getSessions()
                : Collections.<TransferSession>emptyList());
        if (!s.isFinished()) {
            mode = MODE_RUNNING;
            if (!s.isIncoming() && s.getState() != TransferSession.STATE_TRANSFERRING) {
                renderWaiting(s);
            } else {
                renderProgress(s);
            }
        } else if (s.isIncoming()) {
            mode = MODE_RECEIVED;
            if (group.size() >= 2) {
                renderReceivedTogether(group);
            } else {
                renderReceived(s);
            }
        } else if (s.getState() == TransferSession.STATE_COMPLETED) {
            mode = MODE_SENT;
            renderSent(s);
        } else {
            mode = MODE_FAILED;
            renderFailed(s);
        }
    }

    private void renderWaiting(TransferSession s) {
        layout(true, false, false, Gravity.CENTER_HORIZONTAL);
        countdown.setSeconds(s.getWaitSecondsLeft(), s.getWaitTotalSeconds());
        setText(title, activity.getString(R.string.waiting_title));
        String text = activity.getString(R.string.waiting_line, s.getRemoteAlias());
        SpannableString bold = new SpannableString(text);
        int at = text.indexOf(s.getRemoteAlias());
        if (at >= 0) {
            bold.setSpan(new StyleSpan(Typeface.BOLD), at, at + s.getRemoteAlias().length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        line.setText(bold);
        showLink(s);
        showText(detail, summary(activity, s));
        showText(note, null);
        buttons(null, R.string.cancel_send, "btn_outline_danger");
    }

    private void renderProgress(TransferSession s) {
        boolean arriving = s.isIncoming() && s.getState() != TransferSession.STATE_TRANSFERRING;
        layout(false, false, !arriving, arriving ? Gravity.CENTER_HORIZONTAL : Gravity.LEFT);
        setText(title, activity.getString(arriving ? R.string.arriving_title
                : s.isIncoming() ? R.string.receiving_title : R.string.sending_title));
        setText(line, activity.getString(s.isIncoming() ? R.string.receiving_from : R.string.sending_to,
                s.getRemoteAlias()));
        // The receiving side is told in the question and in the result
        showLink(s.isIncoming() ? null : s);
        if (arriving) {
            showText(detail, summary(activity, s));
        } else {
            bar.setProgress(s.getOverallProgressPercent());
            setText(percent, s.getOverallProgressPercent() + "%");
            setText(bytes, ApiCompat.formatFileSize(s.getBytesTransferred()) + " / "
                    + ApiCompat.formatFileSize(s.getTotalBytes()));
            int[] time = UiLogic.timeLeft(s.getSecondsLeft());
            setText(left, time == null ? "" : activity.getString(time[0], time[1]));
            TransferItem current = s.getCurrentItem();
            String dot = activity.getString(R.string.dot_separator);
            StringBuilder sb = new StringBuilder(activity.getString(R.string.item_of,
                    s.getCurrentItemIndex() + 1, s.getItemCount()));
            if (current != null) {
                sb.append(dot).append(current.getName());
            }
            if (s.getCurrentSpeedBps() > 0) {
                sb.append(dot).append(ApiCompat.formatSpeed(s.getCurrentSpeedBps()));
            }
            showText(detail, sb.toString());
        }
        showText(note, activity.getString(R.string.keeps_going));
        buttons(null, s.isIncoming() ? R.string.cancel_receive : R.string.cancel_send, "btn_outline_danger");
    }

    private void renderSent(TransferSession s) {
        layout(false, true, false, Gravity.CENTER_HORIZONTAL);
        mark(true);
        setText(title, activity.getString(R.string.sent_title));
        setText(line, s.getRemoteAlias());
        showLink(s);
        showText(detail, summary(activity, s));
        showText(note, null);
        buttons(activity.getString(R.string.btn_finish), R.string.btn_send_more, "btn_outline_info");
    }

    private void renderFailed(TransferSession s) {
        layout(false, true, false, Gravity.CENTER_HORIZONTAL);
        mark(false);
        int[] text = UiLogic.failureText(s.getFailure());
        setText(title, activity.getString(text[0], s.getCompletedCount(), s.getItemCount()));
        setText(line, activity.getString(text[1]));
        showLink(null);
        showText(detail, null);
        showText(note, null);
        buttons(activity.getString(R.string.btn_retry), R.string.btn_other_peer, "btn_outline_info");
        if (UiLogic.offersPlain(s.getFailure())) {
            plain.setVisibility(View.VISIBLE);
            if (host.isShortScreen()) {
                // Room for the third button
                mark.setVisibility(View.GONE);
            }
        }
    }

    private void renderReceived(TransferSession s) {
        int done = s.getCompletedCount();
        renderResult(done, s.getItemCount(), Collections.singletonList(s));
        showLink(s);
        fillItems(s, done);
    }

    /** One result for several senders; the files are listed per sender in tr_groups. */
    private void renderReceivedTogether(ReceivedGroup group) {
        renderResult(group.getCompletedCount(), group.getItemCount(), group.getSessions());
        // Each sender's heading says how its transfer was connected
        showLink(null);
        items.setVisibility(View.GONE);
    }

    private void renderResult(int done, int total, List<TransferSession> sessions) {
        layout(false, true, false, Gravity.CENTER_HORIZONTAL);
        mark(done == total);
        setText(title, receivedTitle(activity, done, total, allText(sessions)));
        setText(line, done == 0 ? activity.getString(R.string.received_retry_advice)
                : nothingSaved(sessions) ? activity.getString(R.string.text_not_saved)
                : ApiCompat.getStoragePort().getStorageDirectoryDescription(activity));
        showText(detail, null);
        showText(note, null);
        buttons(activity.getString(R.string.btn_receive_more), R.string.btn_end_receiving, "btn_outline");
    }

    /** A heading and, once finished, a card of files for each transfer. */
    private void showGroups(List<TransferSession> list) {
        groups.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            TransferSession s = list.get(i);
            // An unfinished transfer has only a heading, so its count must not rebuild the cards
            sb.append(s.getSessionId()).append(s.isFinished() ? s.getCompletedCount() : -1).append(';');
        }
        String key = list.isEmpty() ? "" : sb.append(host.isDark()).toString();
        // Progress arrives often, so rows are rebuilt only when something in the list changed
        if (!key.equals(groupsKey)) {
            groupsKey = key;
            groups.removeAllViews();
            groupHeadings.clear();
            for (int i = 0; i < list.size(); i++) {
                addGroup(list.get(i));
            }
        }
        for (int i = 0; i < list.size(); i++) {
            setText(groupHeadings.get(i), groupHeading(list.get(i)));
        }
    }

    private void addGroup(TransferSession s) {
        Resources res = activity.getResources();
        TextView heading = new TextView(activity);
        heading.setTag("text_secondary");
        heading.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.text_size_caption));
        heading.setTypeface(null, Typeface.BOLD);
        heading.setPadding(0, res.getDimensionPixelSize(R.dimen.spacing_medium), 0,
                res.getDimensionPixelSize(R.dimen.spacing_tiny));
        ThemeHelper.applyTheme(heading, host.isDark());
        groups.addView(heading);
        groupHeadings.add(heading);
        if (!s.isFinished() || s.getCompletedCount() == 0) {
            return;
        }
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setTag("card");
        card.setBackgroundResource(R.drawable.card_bg);
        int edge = ThemeHelper.dpToPx(activity, 1);
        card.setPadding(edge, edge, edge, edge);
        ThemeHelper.applyTheme(card, host.isDark());
        addReceived(card, s, true);
        groups.addView(card);
    }

    private String groupHeading(TransferSession s) {
        if (!s.isFinished()) {
            return headline(activity, s);
        }
        int done = s.getCompletedCount();
        String heading = done == s.getItemCount()
                ? activity.getString(R.string.receiving_from, s.getRemoteAlias())
                : activity.getString(R.string.received_from_some, s.getRemoteAlias(), done, s.getItemCount());
        int how = UiLogic.linkText(s.getLink());
        return how == 0 ? heading
                : heading + activity.getString(R.string.dot_separator) + activity.getString(how);
    }

    /** How the session is connected, under the name; nothing for null or while unknown. */
    private void showLink(TransferSession s) {
        int how = s == null ? 0 : UiLogic.linkText(s.getLink());
        showText(link, how == 0 ? null : activity.getString(how));
    }

    private void fillItems(TransferSession s, int done) {
        items.setVisibility(done > 0 ? View.VISIBLE : View.GONE);
        String key = s.getSessionId() + done + host.isDark();
        if (key.equals(itemsKey)) {
            return;
        }
        itemsKey = key;
        items.removeAllViews();
        addReceived(items, s, false);
    }

    /** For each item that arrived: the text itself if it is text, and a pressable row if it is a file. */
    private void addReceived(LinearLayout card, TransferSession s, boolean grouped) {
        List<TransferItem> all = s.getItems();
        for (int i = 0; i < all.size(); i++) {
            final TransferItem item = all.get(i);
            if (item.getStatus() != TransferItem.STATUS_COMPLETED) {
                continue;
            }
            if (isText(item)) {
                String text = readText(item);
                if (text != null) {
                    // Text from a browser is not a file
                    boolean unsaved = item.getUriOrFile() instanceof byte[];
                    // In a group the line at the top may name the folder of the other files
                    addText(card, text, unsaved && grouped);
                    if (unsaved) {
                        continue;
                    }
                }
            }
            View row = Rows.add(card, host.isDark());
            Rows.bind(row, Rows.iconFor(item), item.getName(), ApiCompat.formatFileSize(item.getSize()));
            Rows.oneLine(row);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    host.open(item);
                }
            });
        }
    }

    /** The text with its Copy button, and an Open button when it is nothing but a web address. */
    private void addText(LinearLayout card, final String text, boolean noteUnsaved) {
        Rows.divide(card, host.isDark());
        View block = LayoutInflater.from(activity).inflate(R.layout.received_text, card, false);
        TextView body = (TextView) block.findViewById(R.id.received_body);
        if (Build.VERSION.SDK_INT < 14) {
            // Before 4.0 an ellipsis cuts every wrapped paragraph to two lines, whatever maxLines says
            body.setEllipsize(null);
        }
        body.setText(TextExchange.preview(text, TEXT_PREVIEW_MAX_CHARS));
        block.findViewById(R.id.received_note).setVisibility(noteUnsaved ? View.VISIBLE : View.GONE);
        block.findViewById(R.id.received_copy).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.copyText(text);
            }
        });
        final String url = ReceivedText.url(text);
        View open = block.findViewById(R.id.received_open);
        open.setVisibility(url != null ? View.VISIBLE : View.GONE);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openLink(url);
            }
        });
        ThemeHelper.applyTheme(block, host.isDark());
        card.addView(block);
    }

    /** Text from a browser is held as bytes; text from the app is a small saved file. */
    private static boolean isText(TransferItem item) {
        return item.getUriOrFile() instanceof byte[]
                || ReceivedText.isTextFile(item.getName(), item.getMimeType(), item.getSize());
    }

    /** The full text, or null when the saved file cannot be read. */
    private String readText(TransferItem item) {
        Object content = item.getUriOrFile();
        if (content instanceof byte[]) {
            byte[] bytes = (byte[]) content;
            return Utf8.decode(bytes, 0, bytes.length);
        }
        InputStream in = null;
        try {
            in = ApiCompat.getStoragePort().openInputStream(activity, item.getSavedRef());
            byte[] bytes = ReceivedText.read(in);
            return bytes != null && bytes.length > 0 ? Utf8.decode(bytes, 0, bytes.length) : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** Whether every item of the finished transfers arrived and is text. */
    private static boolean allText(List<TransferSession> sessions) {
        int n = 0;
        for (int i = 0; i < sessions.size(); i++) {
            if (!sessions.get(i).isFinished()) {
                continue;
            }
            List<TransferItem> all = sessions.get(i).getItems();
            for (int j = 0; j < all.size(); j++) {
                if (all.get(j).getStatus() != TransferItem.STATUS_COMPLETED || !isText(all.get(j))) {
                    return false;
                }
                n++;
            }
        }
        return n > 0;
    }

    /** Whether everything that arrived is text held in memory only. */
    private static boolean nothingSaved(List<TransferSession> sessions) {
        for (int i = 0; i < sessions.size(); i++) {
            if (!sessions.get(i).isFinished()) {
                continue;
            }
            List<TransferItem> all = sessions.get(i).getItems();
            for (int j = 0; j < all.size(); j++) {
                if (all.get(j).getStatus() == TransferItem.STATUS_COMPLETED
                        && !(all.get(j).getUriOrFile() instanceof byte[])) {
                    return false;
                }
            }
        }
        return true;
    }

    private void layout(boolean waiting, boolean result, boolean progress, int gravity) {
        countdown.setVisibility(waiting ? View.VISIBLE : View.GONE);
        mark.setVisibility(result ? View.VISIBLE : View.GONE);
        bar.setVisibility(progress ? View.VISIBLE : View.GONE);
        numbers.setVisibility(progress ? View.VISIBLE : View.GONE);
        if (mode != MODE_RECEIVED) {
            items.setVisibility(View.GONE);
        }
        title.setGravity(gravity);
        line.setGravity(gravity);
        link.setGravity(gravity);
        detail.setGravity(gravity);
    }

    private void mark(boolean good) {
        mark.setIcon(good ? IconView.CHECK : IconView.ALERT);
        mark.setBackgroundResource(good ? R.drawable.mark_ok : R.drawable.mark_ng);
        mark.setContentDescription(null);
    }

    private void buttons(String first, int second, String secondTag) {
        primary.setVisibility(first != null ? View.VISIBLE : View.GONE);
        if (first != null) {
            setText(primary, first);
        }
        setText(secondary, activity.getString(second));
        String key = secondTag + host.isDark();
        if (!key.equals(secondaryKey)) {
            secondaryKey = key;
            secondary.setTag(secondTag);
            ThemeHelper.applyTheme(secondary, host.isDark());
        }
    }

    private static void setText(TextView view, CharSequence text) {
        if (!text.toString().equals(view.getText().toString())) {
            view.setText(text);
        }
    }

    private static void showText(TextView view, CharSequence text) {
        view.setVisibility(text != null ? View.VISIBLE : View.GONE);
        setText(view, text != null ? text : "");
    }

    /** "2 items - 23.0 MB" */
    static String summary(Context context, TransferSession s) {
        Resources res = context.getResources();
        return res.getQuantityString(R.plurals.items_count, s.getItemCount(), s.getItemCount())
                + context.getString(R.string.dot_separator) + ApiCompat.formatFileSize(s.getTotalBytes());
    }

    static String receivedTitle(Context context, TransferSession s) {
        return receivedTitle(context, s.getCompletedCount(), s.getItemCount(),
                allText(Collections.singletonList(s)));
    }

    private static String receivedTitle(Context context, int done, int total, boolean text) {
        if (text) {
            return context.getString(R.string.text_received);
        }
        if (done == 0) {
            return context.getString(R.string.received_none);
        }
        if (done < total) {
            return context.getString(R.string.received_some, done, total);
        }
        return context.getResources().getQuantityString(R.plurals.received_all, done, done);
    }

    /** One line for the list on the first screen. */
    static String headline(Context context, TransferSession s) {
        String name = s.getRemoteAlias();
        boolean running = s.getState() == TransferSession.STATE_TRANSFERRING;
        int percent = s.getOverallProgressPercent();
        if (s.isIncoming()) {
            if (s.isFinished()) {
                return receivedTitle(context, s);
            }
            return running ? context.getString(R.string.session_receiving, name, percent)
                    : context.getString(R.string.session_arriving, name);
        }
        if (s.getState() == TransferSession.STATE_COMPLETED) {
            return context.getString(R.string.session_sent, name);
        }
        if (s.isFinished()) {
            return context.getString(R.string.session_send_failed, name);
        }
        return running ? context.getString(R.string.session_sending, name, percent)
                : context.getString(R.string.session_waiting, name);
    }
}
