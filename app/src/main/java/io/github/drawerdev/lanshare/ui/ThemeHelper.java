// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import io.github.drawerdev.lanshare.R;
import java.util.List;

/**
 * Clean runtime theme helper providing comprehensive Light and Dark mode styling
 * compatible from API 9 to API 36 without external dependencies.
 */
public final class ThemeHelper {

    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;

    // Palette token ARGB constants
    public static final int COLOR_BG_CANVAS_LIGHT = 0xFFF6F6F7;
    public static final int COLOR_BG_CANVAS_DARK = 0xFF15171C;

    public static final int COLOR_BG_SURFACE_LIGHT = 0xFFFFFFFF;
    public static final int COLOR_BG_SURFACE_DARK = 0xFF1F2228;

    public static final int COLOR_BG_SUBTLE_LIGHT = 0xFFF1F1F3;
    public static final int COLOR_BG_SUBTLE_DARK = 0xFF2A2D35;

    public static final int COLOR_BORDER_SUBTLE_LIGHT = 0xFFD3D4D8;
    public static final int COLOR_BORDER_SUBTLE_DARK = 0xFF3D414B;

    public static final int COLOR_BORDER_PRESSED_LIGHT = 0xFFA3A6AF;
    public static final int COLOR_BORDER_PRESSED_DARK = 0xFF50545F;

    public static final int COLOR_TEXT_PRIMARY_LIGHT = 0xFF15171C;
    public static final int COLOR_TEXT_PRIMARY_DARK = 0xFFF4F4F5;

    public static final int COLOR_TEXT_SECONDARY_LIGHT = 0xFF5A5E68;
    public static final int COLOR_TEXT_SECONDARY_DARK = 0xFFA9ADB7;

    public static final int COLOR_TEXT_MUTED_LIGHT = 0xFF666A75;
    public static final int COLOR_TEXT_MUTED_DARK = 0xFF9A9EA9;

    // Accent fills are the same in both themes and carry dark text
    public static final int COLOR_ACCENT = 0xFFFB923C;
    public static final int COLOR_ACCENT_PRESSED = 0xFFF97316;
    public static final int COLOR_ON_ACCENT = 0xFF15171C;

    // Text colors
    public static final int COLOR_ACCENT_TEXT_LIGHT = 0xFFC2410C;
    public static final int COLOR_ACCENT_TEXT_DARK = 0xFFFB923C;

    public static final int COLOR_INFO_TEXT_LIGHT = 0xFF0369A1;
    public static final int COLOR_INFO_TEXT_DARK = 0xFF38BDF8;

    public static final int COLOR_INFO_SOFT_LIGHT = 0xFFE0F2FE;
    public static final int COLOR_INFO_SOFT_DARK = 0xFF12303F;

    public static final int COLOR_SUCCESS_LIGHT = 0xFF047857;
    public static final int COLOR_SUCCESS_DARK = 0xFF34D399;

    public static final int COLOR_DANGER_LIGHT = 0xFFB91C1C;
    public static final int COLOR_DANGER_DARK = 0xFFF87171;

    public static final int COLOR_WHITE = 0xFFFFFFFF;

    /** The box of chosen items. */
    public static final int COLOR_ITEMS_BOX_LIGHT = 0xFFE7E8EC;
    public static final int COLOR_ITEMS_BOX_DARK = 0xFF2A2D35;

    // The rabbit on the first screen; the eyes and the dark gaps use the text and canvas colors
    public static final int COLOR_RABBIT_BODY_LIGHT = 0xFFFFFFFF;
    public static final int COLOR_RABBIT_BODY_DARK = 0xFFF4F4F5;
    public static final int COLOR_RABBIT_EDGE_LIGHT = 0xFFC4C6CC;
    public static final int COLOR_RABBIT_TIP = 0xFF38BDF8;

    private ThemeHelper() {
    }

    /**
     * Determines whether dark theme should be applied based on user preference and system mode.
     *
     * @param context    application context
     * @param preference one of THEME_SYSTEM, THEME_LIGHT, THEME_DARK
     * @return true if dark theme should be active
     */
    public static boolean isDark(Context context, int preference) {
        if (preference == THEME_DARK) {
            return true;
        }
        if (preference == THEME_LIGHT) {
            return false;
        }
        // THEME_SYSTEM
        if (Build.VERSION.SDK_INT >= 29 && context != null) {
            int nightMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return nightMode == Configuration.UI_MODE_NIGHT_YES;
        }
        return false;
    }

    /**
     * Converts DP units to physical device pixels.
     */
    public static int dpToPx(Context context, int dp) {
        if (context == null) {
            return dp;
        }
        float density = context.getResources().getDisplayMetrics().density;
        return (int) (dp * density + 0.5f);
    }

    /**
     * Safely applies background drawable to view using API 1+ setBackgroundDrawable while
     * preserving view's original padding.
     */
    @SuppressWarnings("deprecation")
    public static void setViewBackground(View view, Drawable drawable) {
        if (view == null) {
            return;
        }
        int pL = view.getPaddingLeft();
        int pT = view.getPaddingTop();
        int pR = view.getPaddingRight();
        int pB = view.getPaddingBottom();
        view.setBackgroundDrawable(drawable);
        view.setPadding(pL, pT, pR, pB);
    }

    private static GradientDrawable roundRect(Context context, int fill, int border, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        gd.setCornerRadius(dpToPx(context, radiusDp));
        if (border != 0) {
            gd.setStroke(dpToPx(context, 1), border);
        }
        return gd;
    }

    /** A background that changes while pressed or focused. */
    private static Drawable pressable(Drawable pressed, Drawable normal) {
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{android.R.attr.state_focused}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static Drawable createCardDrawable(Context context, boolean dark) {
        return roundRect(context, dark ? COLOR_BG_SURFACE_DARK : COLOR_BG_SURFACE_LIGHT,
                dark ? COLOR_BORDER_SUBTLE_DARK : COLOR_BORDER_SUBTLE_LIGHT, 14);
    }

    private static Drawable createOutlineDrawable(Context context, boolean dark, int radiusDp) {
        return pressable(roundRect(context, dark ? COLOR_BG_SUBTLE_DARK : COLOR_BG_SUBTLE_LIGHT,
                dark ? COLOR_BORDER_PRESSED_DARK : COLOR_BORDER_PRESSED_LIGHT, radiusDp),
                roundRect(context, dark ? COLOR_BG_SURFACE_DARK : COLOR_BG_SURFACE_LIGHT,
                        dark ? COLOR_BORDER_SUBTLE_DARK : COLOR_BORDER_SUBTLE_LIGHT, radiusDp));
    }

    public static Drawable createButtonSecondaryDrawable(Context context, boolean dark) {
        return createOutlineDrawable(context, dark, 12);
    }

    /** A row inside a card: see-through until pressed. */
    private static Drawable createRowDrawable(Context context, boolean dark) {
        return pressable(roundRect(context, dark ? COLOR_BG_SUBTLE_DARK : COLOR_BG_SUBTLE_LIGHT, 0, 13),
                new ColorDrawable(0));
    }

    /** The window that asks whether to accept. */
    private static Drawable createSheetDrawable(Context context, boolean dark) {
        return roundRect(context, dark ? COLOR_BG_SURFACE_DARK : COLOR_BG_SURFACE_LIGHT,
                dark ? COLOR_BORDER_PRESSED_DARK : 0, 16);
    }

    /**
     * Recursively walks the given view hierarchy and applies Light or Dark styling
     * according to view tags, IDs, and widget types.
     *
     * @param view root view to style
     * @param dark true for dark mode, false for light mode
     */
    public static void applyTheme(View view, boolean dark) {
        if (view == null) {
            return;
        }
        Object tagObj = view.getTag();
        String tag = (tagObj instanceof String) ? (String) tagObj : null;

        if (tag != null) {
            applyTagTheme(view, tag, dark);
        } else {
            applyDefaultTheme(view, dark);
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyTheme(group.getChildAt(i), dark);
            }
        }
    }

    private static void applyTagTheme(View view, String tag, boolean dark) {
        Context context = view.getContext();
        int primary = dark ? COLOR_TEXT_PRIMARY_DARK : COLOR_TEXT_PRIMARY_LIGHT;
        int secondary = dark ? COLOR_TEXT_SECONDARY_DARK : COLOR_TEXT_SECONDARY_LIGHT;
        int info = dark ? COLOR_INFO_TEXT_DARK : COLOR_INFO_TEXT_LIGHT;
        int danger = dark ? COLOR_DANGER_DARK : COLOR_DANGER_LIGHT;
        if (view instanceof IconView) {
            int line = primary;
            if ("icon_secondary".equals(tag)) {
                line = secondary;
            } else if ("icon_info".equals(tag)) {
                line = info;
            } else if ("icon_on_accent".equals(tag)) {
                line = COLOR_ON_ACCENT;
            } else if ("icon_white".equals(tag)) {
                line = COLOR_WHITE;
            }
            ((IconView) view).setColors(line, dark ? COLOR_INFO_SOFT_DARK : COLOR_INFO_SOFT_LIGHT);
        } else if ("countdown".equals(tag)) {
            if (view instanceof CountdownView) {
                ((CountdownView) view).setTextColor(primary);
            }
        } else if ("rabbit".equals(tag)) {
            if (view instanceof RabbitView) {
                ((RabbitView) view).setDark(dark);
            }
        } else if ("items_box".equals(tag)) {
            setViewBackground(view, roundRect(context, dark ? COLOR_ITEMS_BOX_DARK : COLOR_ITEMS_BOX_LIGHT,
                    0, 12));
        } else if ("root_canvas".equals(tag)) {
            view.setBackgroundColor(dark ? COLOR_BG_CANVAS_DARK : COLOR_BG_CANVAS_LIGHT);
        } else if ("card".equals(tag)) {
            setViewBackground(view, createCardDrawable(context, dark));
        } else if ("btn_card".equals(tag)) {
            setViewBackground(view, createOutlineDrawable(context, dark, 14));
        } else if ("row".equals(tag)) {
            setViewBackground(view, createRowDrawable(context, dark));
        } else if ("sheet".equals(tag)) {
            setViewBackground(view, createSheetDrawable(context, dark));
        } else if ("divider".equals(tag)) {
            view.setBackgroundColor(dark ? COLOR_BORDER_SUBTLE_DARK : COLOR_BORDER_SUBTLE_LIGHT);
        } else if ("btn_primary".equals(tag)) {
            // The orange fill comes from the layout and is the same in both themes
            if (view instanceof TextView) {
                ((TextView) view).setTextColor(COLOR_ON_ACCENT);
            }
        } else if (tag.startsWith("btn_outline")) {
            setViewBackground(view, createOutlineDrawable(context, dark, 12));
            if (view instanceof TextView) {
                ((TextView) view).setTextColor("btn_outline_danger".equals(tag) ? danger
                        : "btn_outline_info".equals(tag) ? info : primary);
            }
        } else if (view instanceof TextView && tag.startsWith("text_")) {
            int color = primary;
            if ("text_secondary".equals(tag)) {
                color = secondary;
            } else if ("text_info".equals(tag)) {
                color = info;
            } else if ("text_danger".equals(tag)) {
                color = danger;
            } else if ("text_on_accent".equals(tag)) {
                color = COLOR_ON_ACCENT;
            }
            ((TextView) view).setTextColor(color);
        } else if ("checkbox".equals(tag)) {
            if (view instanceof CheckBox) {
                ((CheckBox) view).setTextColor(primary);
            }
        } else if ("spinner".equals(tag)) {
            setViewBackground(view, createSpinnerDrawable(context, dark));
            int hPad = dpToPx(context, 8);
            int vPad = dpToPx(context, 4);
            view.setPadding(hPad, vPad, hPad, vPad);
        }
    }

    private static Drawable createSpinnerDrawable(Context context, boolean dark) {
        return createOutlineDrawable(context, dark, 12);
    }

    private static void applyDefaultTheme(View view, boolean dark) {
        if (view.getId() == R.id.layout_root) {
            view.setBackgroundColor(dark ? COLOR_BG_CANVAS_DARK : COLOR_BG_CANVAS_LIGHT);
        } else if (view instanceof EditText) {
            setViewBackground(view, createCardDrawable(view.getContext(), dark));
            EditText et = (EditText) view;
            et.setTextColor(dark ? COLOR_TEXT_PRIMARY_DARK : COLOR_TEXT_PRIMARY_LIGHT);
            et.setHintTextColor(dark ? COLOR_TEXT_SECONDARY_DARK : COLOR_TEXT_SECONDARY_LIGHT);
        } else if (view instanceof CheckBox) {
            ((CheckBox) view).setTextColor(dark ? COLOR_TEXT_PRIMARY_DARK : COLOR_TEXT_PRIMARY_LIGHT);
        } else if (view instanceof ListView) {
            ListView lv = (ListView) view;
            lv.setDivider(new ColorDrawable(dark ? COLOR_BORDER_SUBTLE_DARK : COLOR_BORDER_SUBTLE_LIGHT));
            lv.setDividerHeight(dpToPx(view.getContext(), 1));
        }
    }

    /** Small "v" at the right end of a spinner, or a tick for the chosen entry. */
    private static final class MarkDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int size;
        private final boolean tick;

        MarkDrawable(Context context, int color, boolean tick) {
            this.tick = tick;
            size = dpToPx(context, 20);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(size / 11f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            setBounds(0, 0, size, size);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float x = b.exactCenterX();
            float y = b.exactCenterY() + size / 8f;
            float arm = size / 4f;
            if (tick) {
                canvas.drawLine(x - arm * 1.4f, y - arm * 0.4f, x - arm * 0.4f, y + arm * 0.6f, paint);
                canvas.drawLine(x - arm * 0.4f, y + arm * 0.6f, x + arm * 1.5f, y - arm * 1.3f, paint);
                return;
            }
            canvas.drawLine(x - arm, y - arm, x, y, paint);
            canvas.drawLine(x, y, x + arm, y - arm, paint);
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * Custom ArrayAdapter for Spinners that enforces readable primary text and surface background
     * in both collapsed display and popup dropdown list across API 9 to 36.
     */
    public static class ThemedSpinnerAdapter extends ArrayAdapter<String> {
        private final int textPrimary;
        private final int bgSurface;
        private final int paddingH;
        private final int paddingV;

        public ThemedSpinnerAdapter(Context context, List<String> items, boolean dark) {
            super(context, android.R.layout.simple_spinner_item, items);
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            this.textPrimary = dark ? COLOR_TEXT_PRIMARY_DARK : COLOR_TEXT_PRIMARY_LIGHT;
            this.bgSurface = dark ? COLOR_BG_SURFACE_DARK : COLOR_BG_SURFACE_LIGHT;
            this.paddingH = dpToPx(context, 12);
            this.paddingV = dpToPx(context, 10);
        }

        public ThemedSpinnerAdapter(Context context, String[] items, boolean dark) {
            super(context, android.R.layout.simple_spinner_item, items);
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            this.textPrimary = dark ? COLOR_TEXT_PRIMARY_DARK : COLOR_TEXT_PRIMARY_LIGHT;
            this.bgSurface = dark ? COLOR_BG_SURFACE_DARK : COLOR_BG_SURFACE_LIGHT;
            this.paddingH = dpToPx(context, 12);
            this.paddingV = dpToPx(context, 10);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = super.getView(position, convertView, parent);
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                tv.setTextColor(textPrimary);
                tv.setCompoundDrawables(null, null, new MarkDrawable(getContext(), textPrimary, false), null);
                tv.setPadding(dpToPx(getContext(), 4), dpToPx(getContext(), 2), dpToPx(getContext(), 4), dpToPx(getContext(), 2));
            }
            return v;
        }

        @Override
        public View getDropDownView(int position, View convertView, ViewGroup parent) {
            View v = super.getDropDownView(position, convertView, parent);
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                tv.setTextColor(textPrimary);
                tv.setBackgroundColor(bgSurface);
                tv.setPadding(paddingH, paddingV, paddingH, paddingV);
                if (tv instanceof CheckedTextView && convertView == null) {
                    StateListDrawable mark = new StateListDrawable();
                    mark.addState(new int[]{android.R.attr.state_checked},
                            new MarkDrawable(getContext(), textPrimary, true));
                    mark.addState(new int[]{}, new ColorDrawable(0));
                    ((CheckedTextView) tv).setCheckMarkDrawable(mark);
                    tv.setPadding(paddingH, paddingV, paddingH, paddingV);
                }
            } else if (v != null) {
                v.setBackgroundColor(bgSurface);
            }
            return v;
        }
    }
}
