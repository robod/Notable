package com.icechen1.notable.library

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem

class HistoryActivity : AppCompatActivity() {

    private var mDb: NotificationDataSource? = null
    private var darkTheme = false
    private var refreshKey by mutableStateOf(0)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshKey++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        darkTheme = defaultSharedPreferences(this)
            .getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.AppThemeDark)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        super.onCreate(savedInstanceState)

        mDb = NotificationDataSource(this)
        mDb!!.open()

        setContent {
            HistoryScreen(
                darkTheme = darkTheme,
                refreshKey = refreshKey,
                loadItems = { filter, groupByColor ->
                    mDb?.queryItems(filter, groupByColor) ?: emptyList()
                },
                countDismissed = { mDb?.countDismissed() ?: 0 },
                onItemClick = { openDetail(it) },
                onRestore = { restoreItem(it) },
                onDelete = { deleteItem(it) },
                onUndoDelete = { restoreRemoved(it) },
                onClearHistory = { clearHistory() },
                onUndoClear = { removed -> removed.forEach { restoreRemoved(it) } },
                onBack = { finish() }
            )
        }
    }

    private fun openDetail(item: NotificationItem) {
        val intent = Intent(this, DetailActivity::class.java)
        val bundle = Bundle()
        bundle.putInt("id", item.id)
        intent.putExtras(bundle)
        startActivity(intent)
    }

    private fun restoreItem(item: NotificationItem) {
        val db = mDb ?: return
        val dbItem = db.getItem(item.id.toLong()) ?: return
        dbItem.dismissed = false
        NotificationService.restoreItemAsync(this, dbItem)
    }

    private fun restoreRemoved(item: NotificationItem) {
        val db = mDb ?: return
        db.restoreItem(item)
        refreshKey++
    }

    private fun deleteItem(item: NotificationItem) {
        val db = mDb ?: return
        db.deleteItem(item.id)
        refreshKey++
    }

    private fun clearHistory(): List<NotificationItem> {
        val db = mDb ?: return emptyList()
        val removed = ArrayList<NotificationItem>()
        for (item in db.getAllItems()) {
            if (item.dismissed) {
                removed.add(item)
            }
        }
        db.deleteDismissed()
        refreshKey++
        return removed
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onResume() {
        super.onResume()
        val filter = IntentFilter()
        filter.addAction("com.icechen1.notable.DATABASE_CHANGED")
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        // Refresh changes made while this activity was stopped, such as a dismiss from Detail.
        refreshKey++
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(receiver)
    }

    override fun onDestroy() {
        super.onDestroy()
        mDb?.close()
    }
}
