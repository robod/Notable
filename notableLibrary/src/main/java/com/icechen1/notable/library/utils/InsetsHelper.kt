package com.icechen1.notable.library.utils

import android.os.Build
import android.view.View
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Keeps content clear of the system bars on Android 15 and newer, where the system
 * draws the app edge to edge.
 */
object InsetsHelper {

    /**
     * Adds padding equal to the system bar sizes to the given root view.
     */
    @JvmStatic
    fun applyPadding(root: View?) {
        if (root == null || Build.VERSION.SDK_INT < 35) {
            return
        }
        ViewCompat.setOnApplyWindowInsetsListener(root, object : OnApplyWindowInsetsListener {
            override fun onApplyWindowInsets(v: View, insets: WindowInsetsCompat): WindowInsetsCompat {
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
                return insets
            }
        })
        ViewCompat.requestApplyInsets(root)
    }
}
