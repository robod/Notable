package com.icechen1.notable.library

import android.content.Context

/**
 * Reads a color from the current activity theme, used to keep Compose screens in line with
 * the app themes, the dark theme and the Android 12+ dynamic colors.
 */
internal fun themeColor(context: Context, attr: Int, fallback: Int): Int {
    val typed = context.obtainStyledAttributes(intArrayOf(attr))
    return try {
        typed.getColor(0, fallback)
    } finally {
        typed.recycle()
    }
}

/**
 * Reads a drawable resource from the current activity theme.
 */
internal fun themeDrawable(context: Context, attr: Int, fallback: Int): Int {
    val typed = context.obtainStyledAttributes(intArrayOf(attr))
    return try {
        typed.getResourceId(0, fallback)
    } finally {
        typed.recycle()
    }
}
