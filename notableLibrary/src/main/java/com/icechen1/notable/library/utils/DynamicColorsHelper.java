package com.icechen1.notable.library.utils;

import android.app.Activity;
import android.os.Build;

import com.icechen1.notable.library.R;

/**
 * Applies Material You dynamic colors on Android 12 and newer. On older versions it does
 * nothing and the app keeps its own colors.
 */
public final class DynamicColorsHelper {

    private DynamicColorsHelper() {
    }

    public static void apply(Activity activity, boolean darkTheme) {
        if (Build.VERSION.SDK_INT < 31) {
            return;
        }
        activity.getTheme().applyStyle(
                darkTheme ? R.style.DynamicColorsOverlayDark : R.style.DynamicColorsOverlayLight,
                true);
    }
}
