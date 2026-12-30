// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import io.github.drawerdev.lanshare.R;
import io.github.drawerdev.lanshare.transfer.TransferItem;
import java.util.List;

/** Fills the list rows (item_row.xml) that sit inside one card with thin lines between them. */
final class Rows {

    private Rows() {
    }

    /** A new themed row at the end of the card, with a line above it when it is not the first. */
    static View add(ViewGroup card, boolean dark) {
        Context context = card.getContext();
        divide(card, dark);
        View row = LayoutInflater.from(context).inflate(R.layout.item_row, card, false);
        ThemeHelper.applyTheme(row, dark);
        card.addView(row);
        return row;
    }

    /** A line at the end of the card, unless the card is still empty. */
    static void divide(ViewGroup card, boolean dark) {
        if (card.getChildCount() > 0) {
            Context context = card.getContext();
            View line = new View(context);
            line.setTag("divider");
            card.addView(line, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ThemeHelper.dpToPx(context, 1)));
            ThemeHelper.applyTheme(line, dark);
        }
    }

    /** A null or empty sub line is hidden. */
    static void bind(View row, int icon, CharSequence title, CharSequence sub) {
        ((IconView) row.findViewById(R.id.row_icon)).setIcon(icon);
        setText((TextView) row.findViewById(R.id.row_title), title);
        TextView tvSub = (TextView) row.findViewById(R.id.row_sub);
        setText(tvSub, sub != null ? sub : "");
        tvSub.setVisibility(sub != null && sub.length() > 0 ? View.VISIBLE : View.GONE);
    }

    /** Long names stay on one line. */
    static void oneLine(View row) {
        TextView title = (TextView) row.findViewById(R.id.row_title);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.MIDDLE);
    }

    /** A row that only shows something: not pressable, no chevron. */
    static void passive(View row) {
        row.setClickable(false);
        row.setFocusable(false);
        row.findViewById(R.id.row_chevron).setVisibility(View.GONE);
    }

    /** item_chosen.xml: the first of the chosen items and how many more there are. The list is not empty. */
    static void chosen(View view, CharSequence caption, List<TransferItem> items) {
        TransferItem first = items.get(0);
        ((IconView) view.findViewById(R.id.chosen_icon)).setIcon(iconFor(first));
        setText((TextView) view.findViewById(R.id.chosen_caption), caption);
        setText((TextView) view.findViewById(R.id.chosen_name), first.getName());
        TextView more = (TextView) view.findViewById(R.id.chosen_more);
        int rest = items.size() - 1;
        more.setVisibility(rest > 0 ? View.VISIBLE : View.GONE);
        if (rest > 0) {
            setText(more, view.getResources().getQuantityString(R.plurals.items_more, rest, rest));
        }
    }

    static int iconFor(TransferItem item) {
        String mime = item.getMimeType();
        return mime.startsWith("image/") || mime.startsWith("video/") ? IconView.IMAGE : IconView.FILE;
    }

    private static void setText(TextView view, CharSequence text) {
        if (!TextUtils.equals(view.getText(), text)) {
            view.setText(text);
        }
    }
}
