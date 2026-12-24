package com.icechen1.notable.library.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

import com.icechen1.notable.library.NotificationService

class DeviceBootListener : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                NotificationService.restoreNotifications(appContext)
            } catch (t: Throwable) {
                Log.e("NOTABLE", "Error restoring notifications after boot", t)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
