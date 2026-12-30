// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** A grey ring with an orange arc for the time left, and the seconds in the middle. No animation. */
public class CountdownView extends View {

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final float stroke;
    private int left = -1;
    private int total = -1;

    public CountdownView(Context context, AttributeSet attrs) {
        super(context, attrs);
        stroke = ThemeHelper.dpToPx(context, 8);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(stroke);
        number.setTextAlign(Paint.Align.CENTER);
        number.setFakeBoldText(true);
        number.setTextSize(26f * context.getResources().getDisplayMetrics().scaledDensity);
        number.setColor(ThemeHelper.COLOR_TEXT_PRIMARY_LIGHT);
    }

    /** Redraws only when a value changed, so about once a second. */
    void setSeconds(int left, int total) {
        if (this.left != left || this.total != total) {
            this.left = left;
            this.total = total;
            setContentDescription(left >= 0 ? String.valueOf(left) : null);
            invalidate();
        }
    }

    void setTextColor(int color) {
        number.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float half = stroke / 2f + 1;
        bounds.set(half, half, getWidth() - half, getHeight() - half);
        ring.setColor(0x668B909C);
        canvas.drawOval(bounds, ring);
        if (left >= 0 && total > 0) {
            ring.setColor(ThemeHelper.COLOR_ACCENT);
            canvas.drawArc(bounds, -90f, 360f * Math.min(left, total) / total, false, ring);
            float middle = getHeight() / 2f - (number.ascent() + number.descent()) / 2f;
            canvas.drawText(String.valueOf(left), getWidth() / 2f, middle, number);
        }
    }
}
