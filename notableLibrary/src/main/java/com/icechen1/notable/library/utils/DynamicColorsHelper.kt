package com.icechen1.notable.library.utils

import android.app.Activity
import android.os.Build

import com.icechen1.notable.library.R

/**
 * Applies Material You dynamic colors on Android 12 and newer. On older versions it does
 * nothing and the app keeps its own colors.
 */
object DynamicColorsHelper {

    @JvmStatic
    fun apply(activity: Activity, darkTheme: Boolean) {
        if (Build.VERSION.SDK_INT < 31) {
            return
        }
        activity.theme.applyStyle(
            if (darkTheme) R.style.DynamicColorsOverlayDark else R.style.DynamicColorsOverlayLight,
            true
        )
    }
}
