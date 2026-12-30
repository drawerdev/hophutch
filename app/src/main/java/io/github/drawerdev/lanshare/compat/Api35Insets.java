// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import android.annotation.TargetApi;
import android.graphics.Insets;
import android.view.View;
import android.view.WindowInsets;

/**
 * WindowInsets handling for Android 15+ (API 35+) where edge-to-edge display is enforced.
 */
@TargetApi(35)
public final class Api35Insets {

    /** Takes over the bottom inset from the root. */
    public interface BottomListener {
        void onBottomInset(int px);
    }

    private Api35Insets() {
    }

    /**
     * Applies system bar and display cutout insets as padding on {@code root}, preserving
     * its original padding without accumulating across repeated inset dispatches.
     *
     * @param root root view of the activity layout
     */
    public static void apply(View root) {
        apply(root, null);
    }

    /** As {@link #apply(View)}, but the bottom padding is left to {@code listener} when it is given. */
    public static void apply(View root, final BottomListener listener) {
        if (root == null) {
            return;
        }
        final int origLeft = root.getPaddingLeft();
        final int origTop = root.getPaddingTop();
        final int origRight = root.getPaddingRight();
        final int origBottom = root.getPaddingBottom();

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(
                        origLeft + bars.left,
                        origTop + bars.top,
                        origRight + bars.right,
                        listener == null ? origBottom + bars.bottom : v.getPaddingBottom());
                if (listener != null) {
                    listener.onBottomInset(origBottom + bars.bottom);
                }
                return WindowInsets.CONSUMED;
            }
        });
        root.requestApplyInsets();
    }
}
