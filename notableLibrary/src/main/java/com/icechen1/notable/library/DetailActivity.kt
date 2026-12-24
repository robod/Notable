package com.icechen1.notable.library

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.MenuHandler
import com.icechen1.notable.library.utils.NotificationBuilder
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem

class DetailActivity : FragmentActivity() {

    private var savedId = -1
    private var item: NotificationItem? = null
    private var darkTheme = false
    private var historyVisible by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        darkTheme = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.TransDarkAppTheme)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        super.onCreate(savedInstanceState)

        savedId = intent.extras?.getInt("id", -1) ?: -1
        if (savedId != -1) {
            item = loadItem(savedId)
        }
        refreshHistoryVisibility()

        setContent {
            DetailScreen(
                item = item,
                darkTheme = darkTheme,
                historyVisible = historyVisible,
                onTogglePin = { togglePin() },
                onHistory = { MenuHandler.handle(this, R.id.menu_history) },
                onSettings = { MenuHandler.handle(this, R.id.menu_settings) },
                onClose = { finish() },
                onEdit = { editItem() },
                onDismiss = { dismissItem() },
                onUndo = { undoDismiss() },
                onTimeout = { finishIfAlive() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHistoryVisibility()
    }

    private fun refreshHistoryVisibility() {
        historyVisible = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("enable_history", true)
    }

    private fun loadItem(id: Int): NotificationItem? {
        val datasource = NotificationDataSource(this)
        return try {
            datasource.open()
            datasource.getItem(id.toLong())
        } finally {
            datasource.close()
        }
    }

    private fun togglePin(): Boolean? {
        val current = item ?: return null
        val pinned = !current.pinned
        current.pinned = pinned
        val datasource = NotificationDataSource(this)
        try {
            datasource.open()
            datasource.setPinned(current.id.toLong(), pinned)
        } finally {
            datasource.close()
        }
        NotificationBuilder.updateSummary(this)
        return pinned
    }

    private fun editItem() {
        val current = item
        if (current == null) {
            finish()
            return
        }
        val j = Intent(this, MainActivity::class.java)
        val jBundle = Bundle()
        jBundle.putInt("id", current.id)
        j.putExtras(jBundle)
        startActivity(j)
        finish()
    }

    private fun dismissItem() {
        val current = item ?: return
        NotificationService.dismissAsync(this, current.id)
    }

    private fun undoDismiss() {
        val current = item ?: return
        NotificationService.restoreItemAsync(this, current)
    }

    private fun finishIfAlive() {
        if (!isFinishing && (Build.VERSION.SDK_INT < 17 || !isDestroyed)) {
            finish()
        }
    }
}
