// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.View;

/**
 * The upper half of the app icon, peeking in from the bottom of the first screen. The coordinates
 * are those of drawable-v26/ic_launcher_foreground.xml, without the pocket.
 */
public class RabbitView extends View {

    private final Path body = new Path();
    private final Path tip = new Path();
    private final Path eyes = new Path();
    // The same shapes at their size on the screen
    private final Path drawnBody = IconView.newTransformTarget();
    private final Path drawnTip = IconView.newTransformTarget();
    private final Path drawnEyes = IconView.newTransformTarget();
    private final RectF below = new RectF();
    private int drawnWidth;
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blue = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eye = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean outlined;
    private int inset;

    public RabbitView(Context context, AttributeSet attrs) {
        super(context, attrs);
        // Left ear
        body.moveTo(39.60f, 60.82f);
        body.lineTo(35.38f, 30.81f);
        body.arcTo(new RectF(35.32f, 23.635f, 47.92f, 36.235f), 172, 180, false);
        body.lineTo(52.07f, 59.06f);
        body.close();
        // Head
        body.moveTo(36, 63.5f);
        body.lineTo(36, 59.5f);
        body.arcTo(new RectF(36, 43.5f, 72, 75.5f), 180, 180, false);
        body.lineTo(72, 63.5f);
        body.close();
        // Right ear, below the crease
        body.moveTo(63.00f, 23.70f);
        body.lineTo(74.32f, 31.05f);
        body.lineTo(68.33f, 59.22f);
        body.lineTo(56.01f, 56.60f);
        body.close();
        // Folded tip, clockwise: the other way round, Android 2.3 leaves a line between fill and stroke
        tip.moveTo(63.29f, 24.11f);
        tip.lineTo(73.62f, 30.94f);
        tip.arcTo(new RectF(59.395f, 24.095f, 70.995f, 35.695f), 54, 180, false);
        tip.close();
        eyes.addCircle(46.6f, 56, 2.9f, Path.Direction.CW);
        eyes.addCircle(61.4f, 56, 2.9f, Path.Direction.CW);

        stroked(edge);
        stroked(gap);
        stroked(blue);
        edge.setColor(ThemeHelper.COLOR_RABBIT_EDGE_LIGHT);
        blue.setColor(ThemeHelper.COLOR_RABBIT_TIP);
        setDark(false);
    }

    private static void stroked(Paint paint) {
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    void setDark(boolean dark) {
        outlined = !dark;
        fill.setColor(dark ? ThemeHelper.COLOR_RABBIT_BODY_DARK : ThemeHelper.COLOR_RABBIT_BODY_LIGHT);
        gap.setColor(dark ? ThemeHelper.COLOR_BG_CANVAS_DARK : ThemeHelper.COLOR_BG_CANVAS_LIGHT);
        eye.setColor(ThemeHelper.COLOR_TEXT_PRIMARY_LIGHT);
        invalidate();
    }

    /** Height of the system bar that covers the bottom of this view. */
    void setInset(int px) {
        if (inset != px) {
            inset = px;
            // Keeps the line above out from under the bar when there is no room left
            setMinimumHeight(px);
            place();
            requestLayout();
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        place();
    }

    /**
     * Brings the shapes to their size on the screen. Scaling the canvas instead would blur them:
     * before Android 9 a path is painted at its own size first and then enlarged.
     */
    private void place() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        drawnWidth = UiLogic.rabbitWidth(getWidth(), getHeight() - inset, m.density,
                m.widthPixels > m.heightPixels);
        if (drawnWidth == 0) {
            return;
        }
        float scale = drawnWidth / 48f;
        float x = (getWidth() - drawnWidth) / 2f - 30 * scale;
        float y = getHeight() - inset - 63.5f * scale;
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate(x, y);
        body.transform(matrix, drawnBody);
        tip.transform(matrix, drawnTip);
        eyes.transform(matrix, drawnEyes);
        // Behind the system bar the head goes on down to the edge of the screen
        below.set(x + 36 * scale, y + 63 * scale, x + 72 * scale, getHeight());
        edge.setStrokeWidth(Math.min(1.6f * scale, 5 * m.density)); // the inner half is covered
        gap.setStrokeWidth(3.4f * scale);
        blue.setStrokeWidth(scale);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (drawnWidth == 0) {
            return;
        }
        if (outlined) {
            canvas.drawPath(drawnBody, edge);
            canvas.drawRect(below, edge);
        }
        canvas.drawPath(drawnBody, fill);
        canvas.drawRect(below, fill);
        canvas.drawPath(drawnTip, gap);
        canvas.drawPath(drawnTip, blue);
        canvas.drawPath(drawnEyes, eye);
    }
}
