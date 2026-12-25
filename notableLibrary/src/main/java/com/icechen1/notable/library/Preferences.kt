package com.icechen1.notable.library

import android.content.Context
import android.content.SharedPreferences

/**
 * Returns the app default preferences. It uses the same file name that the old
 * android.preference.PreferenceManager used, so existing preferences are kept.
 */
fun defaultSharedPreferences(context: Context): SharedPreferences {
    return context.getSharedPreferences(
        context.packageName + "_preferences",
        Context.MODE_PRIVATE
    )
}
