package com.icechen1.notable.library.utils;

import android.os.Build;
import android.support.v4.view.OnApplyWindowInsetsListener;
import android.support.v4.view.ViewCompat;
import android.support.v4.view.WindowInsetsCompat;
import android.view.View;

/**
 * Keeps content clear of the system bars on Android 15 and newer, where the system
 * draws the app edge to edge.
 */
public class InsetsHelper {

    private InsetsHelper() {
    }

    /**
     * Adds padding equal to the system bar sizes to the given root view.
     */
    public static void applyPadding(final View root) {
        if (root == null || Build.VERSION.SDK_INT < 35) {
            return;
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, new OnApplyWindowInsetsListener() {
            @Override
            public WindowInsetsCompat onApplyWindowInsets(View v, WindowInsetsCompat insets) {
                v.setPadding(
                        insets.getSystemWindowInsetLeft(),
                        insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(),
                        insets.getSystemWindowInsetBottom());
                return insets;
            }
        });
        ViewCompat.requestApplyInsets(root);
    }
}
