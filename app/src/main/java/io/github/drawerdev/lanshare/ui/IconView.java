// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import io.github.drawerdev.lanshare.R;

/**
 * A line drawing on a 24x24 grid, painted with Path so that no image files are needed.
 * The optional rounded square behind it is drawn here as well.
 */
public class IconView extends View {

    public static final int UP = 0;
    public static final int DOWN = 1;
    public static final int BACK = 2;
    public static final int IMAGE = 3;
    public static final int FILE = 4;
    public static final int TEXT = 5;
    public static final int PHONE = 6;
    public static final int COMPUTER = 7;
    public static final int QR = 8;
    public static final int KEYBOARD = 9;
    public static final int SETTINGS = 10;
    public static final int CHEVRON = 11;
    public static final int CHECK = 12;
    public static final int ALERT = 13;
    public static final int FOLDER = 14;
    public static final int CLOSE = 15;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ground = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    /** The path at its size on the screen: before Android 9, scaling the canvas would blur it. */
    private final Path drawn = newTransformTarget();
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private boolean square;
    private int icon;

    public IconView(Context context) {
        this(context, null);
    }

    public IconView(Context context, AttributeSet attrs) {
        super(context, attrs);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setColor(ThemeHelper.COLOR_TEXT_PRIMARY_LIGHT);
        ground.setColor(ThemeHelper.COLOR_INFO_SOFT_LIGHT);
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.IconView);
            icon = a.getInt(R.styleable.IconView_icon, FILE);
            square = a.getBoolean(R.styleable.IconView_iconSquare, false);
            a.recycle();
        }
        build();
    }

    /**
     * An empty path to pass to {@link Path#transform(Matrix, Path)}, which replaces what is in it.
     * On Android 4.0 transform() does not note that the target now has lines, and the hardware
     * canvas skips a path without that note. lineTo() sets it.
     */
    static Path newTransformTarget() {
        Path target = new Path();
        target.lineTo(0, 0);
        return target;
    }

    public void setIcon(int icon) {
        if (this.icon != icon) {
            this.icon = icon;
            build();
            invalidate();
        }
    }

    void setColors(int lineColor, int groundColor) {
        line.setColor(lineColor);
        ground.setColor(groundColor);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (square) {
            float radius = ThemeHelper.dpToPx(getContext(), 10);
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, radius, radius, ground);
        }
        float size = Math.min(w - getPaddingLeft() - getPaddingRight(), h - getPaddingTop() - getPaddingBottom());
        if (size <= 0) {
            return;
        }
        matrix.setScale(size / 24f, size / 24f);
        matrix.postTranslate((w - size) / 2f, (h - size) / 2f);
        path.transform(matrix, drawn);
        line.setStrokeWidth(size / 12f);
        canvas.drawPath(drawn, line);
    }

    private void poly(float... xy) {
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i + 1]);
        }
    }

    private void box(float x, float y, float w, float h, float r) {
        path.addRoundRect(new RectF(x, y, x + w, y + h), r, r, Path.Direction.CW);
    }

    private void build() {
        path.reset();
        switch (icon) {
            case UP:
                poly(12, 20, 12, 5);
                poly(5.5f, 11.5f, 12, 5, 18.5f, 11.5f);
                break;
            case DOWN:
                poly(4, 13, 4, 19, 20, 19, 20, 13);
                poly(12, 4, 12, 15);
                poly(7, 10.5f, 12, 15.5f, 17, 10.5f);
                break;
            case BACK:
                poly(15, 5, 8, 12, 15, 19);
                break;
            case IMAGE:
                box(3.5f, 5, 17, 14, 2);
                poly(4, 17, 9, 12, 13, 16, 16, 13, 20, 17);
                break;
            case TEXT:
                poly(5, 6, 19, 6);
                poly(12, 6, 12, 19);
                break;
            case PHONE:
                box(7, 3, 10, 18, 2);
                poly(11, 18, 13, 18);
                break;
            case COMPUTER:
                box(3, 5, 18, 11, 1.5f);
                poly(9, 20, 15, 20);
                poly(12, 16, 12, 20);
                break;
            case QR:
                box(4, 4, 6, 6, 0);
                box(14, 4, 6, 6, 0);
                box(4, 14, 6, 6, 0);
                poly(14, 14, 16, 14, 16, 16);
                poly(20, 14, 20, 20, 14, 20);
                break;
            case KEYBOARD:
                box(4, 7, 16, 10, 0);
                poly(8, 14, 16, 14);
                poly(7.5f, 10.5f, 7.6f, 10.5f);
                poly(12, 10.5f, 12.1f, 10.5f);
                poly(16.5f, 10.5f, 16.6f, 10.5f);
                break;
            case SETTINGS:
                poly(4, 7, 12, 7);
                poly(18, 7, 20, 7);
                poly(4, 17, 6, 17);
                poly(12, 17, 20, 17);
                path.addCircle(15, 7, 2.6f, Path.Direction.CW);
                path.addCircle(9, 17, 2.6f, Path.Direction.CW);
                break;
            case CHEVRON:
                poly(9, 5, 16, 12, 9, 19);
                break;
            case CHECK:
                poly(5, 12.5f, 9.5f, 17, 19, 7.5f);
                break;
            case ALERT:
                poly(12, 5, 12, 14);
                poly(12, 18.5f, 12, 18.6f);
                break;
            case FOLDER:
                poly(3, 6, 9, 6, 11, 8, 21, 8, 21, 19, 3, 19, 3, 6);
                break;
            case CLOSE:
                poly(6, 6, 18, 18);
                poly(18, 6, 6, 18);
                break;
            default:
                poly(6, 3, 14, 3, 18, 7, 18, 21, 6, 21, 6, 3);
                poly(14, 3, 14, 7, 18, 7);
                break;
        }
    }
}
