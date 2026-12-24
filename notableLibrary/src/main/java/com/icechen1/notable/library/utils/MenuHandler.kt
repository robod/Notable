package com.icechen1.notable.library.utils

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.MenuItem

import com.icechen1.notable.library.HistoryActivity
import com.icechen1.notable.library.PreferencesActivity
import com.icechen1.notable.library.R

/**
 * Handles the menu items shared by the main screen and the detail screen.
 */
object MenuHandler {

    @JvmStatic
    fun handle(activity: Activity, item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.menu_settings) {
            val settings = Intent(activity, PreferencesActivity::class.java)
            settings.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            activity.startActivity(settings)
            return true
        } else if (itemId == R.id.more_apps) {
            activity.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/developer?id=Yu+Chen+Hou")
                )
            )
            return true
        } else if (itemId == R.id.donate) {
            activity.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=com.icechen1.notable.pro")
                )
            )
            return true
        } else if (itemId == R.id.menu_history) {
            activity.startActivity(Intent(activity, HistoryActivity::class.java))
            return true
        }
        return false
    }
}
