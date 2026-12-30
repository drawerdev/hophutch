// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;

/**
 * Pure Canvas viewfinder overlay for the QR scanner screen (API 9+ compatible).
 */
public class ViewFinderView extends View {

    private static final int COLOR_MASK = 0x8815171C;
    private static final int COLOR_FRAME = 0x55FB923C;
    private static final int COLOR_CORNER = 0xFFFB923C;
    private static final int COLOR_LASER = 0xCC38BDF8;

    private final Paint maskPaint = new Paint();
    private final Paint laserPaint = new Paint();
    private final Paint framePaint = new Paint();
    private final Paint cornerPaint = new Paint();

    private final Rect frameRect = new Rect();
    private int laserY = 0;
    private boolean laserMovingDown = true;

    public ViewFinderView(Context context) {
        super(context);
        init();
    }

    public ViewFinderView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        maskPaint.setColor(COLOR_MASK);

        framePaint.setStyle(Paint.Style.STROKE);
        framePaint.setStrokeWidth(2f);
        framePaint.setColor(COLOR_FRAME);

        cornerPaint.setStyle(Paint.Style.STROKE);
        cornerPaint.setStrokeWidth(6f);
        cornerPaint.setStrokeCap(Paint.Cap.ROUND);
        cornerPaint.setColor(COLOR_CORNER);

        laserPaint.setStyle(Paint.Style.STROKE);
        laserPaint.setStrokeWidth(4f);
        laserPaint.setColor(COLOR_LASER);
    }

    public Rect getFramingRect() {
        return frameRect;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        int width = right - left;
        int height = bottom - top;
        int minDim = Math.min(width, height);
        if (minDim <= 0) {
            frameRect.setEmpty();
            return;
        }

        int boxSize = (int) (minDim * 0.65f);
        if (boxSize < 180) {
            boxSize = Math.min(180, Math.max(1, minDim - 16));
        }

        int centerX = width / 2;
        int centerY = height / 2;

        frameRect.set(
                centerX - boxSize / 2,
                centerY - boxSize / 2,
                centerX + boxSize / 2,
                centerY + boxSize / 2
        );

        if (laserY < frameRect.top || laserY > frameRect.bottom) {
            laserY = frameRect.top;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (frameRect.isEmpty()) {
            return;
        }

        int width = getWidth();
        int height = getHeight();

        // 1. Mask outside framing box
        canvas.drawRect(0, 0, width, frameRect.top, maskPaint);
        canvas.drawRect(0, frameRect.top, frameRect.left, frameRect.bottom + 1, maskPaint);
        canvas.drawRect(frameRect.right + 1, frameRect.top, width, frameRect.bottom + 1, maskPaint);
        canvas.drawRect(0, frameRect.bottom + 1, width, height, maskPaint);

        // 2. Inner guide frame
        canvas.drawRect(frameRect, framePaint);

        // 3. Corner brackets
        int cornerLen = (frameRect.right - frameRect.left) / 8;
        if (cornerLen < 16) {
            cornerLen = 16;
        }
        canvas.drawLine(frameRect.left, frameRect.top, frameRect.left + cornerLen, frameRect.top, cornerPaint);
        canvas.drawLine(frameRect.left, frameRect.top, frameRect.left, frameRect.top + cornerLen, cornerPaint);

        canvas.drawLine(frameRect.right, frameRect.top, frameRect.right - cornerLen, frameRect.top, cornerPaint);
        canvas.drawLine(frameRect.right, frameRect.top, frameRect.right, frameRect.top + cornerLen, cornerPaint);

        canvas.drawLine(frameRect.left, frameRect.bottom, frameRect.left + cornerLen, frameRect.bottom, cornerPaint);
        canvas.drawLine(frameRect.left, frameRect.bottom, frameRect.left, frameRect.bottom - cornerLen, cornerPaint);

        canvas.drawLine(frameRect.right, frameRect.bottom, frameRect.right - cornerLen, frameRect.bottom, cornerPaint);
        canvas.drawLine(frameRect.right, frameRect.bottom, frameRect.right, frameRect.bottom - cornerLen, cornerPaint);

        // 4. Scan laser line
        if (frameRect.right - frameRect.left > 16) {
            canvas.drawLine(frameRect.left + 8, laserY, frameRect.right - 8, laserY, laserPaint);
        }

        int step = 6;
        if (laserMovingDown) {
            laserY += step;
            if (laserY >= frameRect.bottom - 4) {
                laserMovingDown = false;
            }
        } else {
            laserY -= step;
            if (laserY <= frameRect.top + 4) {
                laserMovingDown = true;
            }
        }

        postInvalidateDelayed(30);
    }
}
