package com.icechen1.notable.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import android.text.format.DateFormat
import android.text.util.Linkify
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentActivity
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.MenuHandler
import com.icechen1.notable.library.utils.NotificationBuilder
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import com.icechen1.notable.library.utils.UndoSnackbar

class DetailActivity : FragmentActivity() {

    private var saved_id = 0
    private var item: NotificationItem? = null
    private var mToolbar: Toolbar? = null

    private lateinit var notifText: TextView
    private lateinit var alarmText: TextView

    override fun onResume() {
        super.onResume()
        val toolbar = mToolbar ?: return
        val historyItem = toolbar.menu.findItem(R.id.menu_history) ?: return
        historyItem.isVisible = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("enable_history", true)
        updatePinMenu()
    }

    private fun updatePinMenu() {
        val toolbar = mToolbar ?: return
        val pinItem = toolbar.menu.findItem(R.id.menu_pin) ?: return
        val current = item
        if (current == null) {
            pinItem.isVisible = false
            return
        }
        pinItem.isVisible = true
        pinItem.setTitle(if (current.pinned) R.string.unpin_reminder else R.string.pin_reminder)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.menu_pin) {
            val current = this.item
            if (current != null) {
                current.pinned = !current.pinned
                val datasource = NotificationDataSource(this)
                try {
                    datasource.open()
                    datasource.setPinned(current.id.toLong(), current.pinned)
                } finally {
                    datasource.close()
                }
                NotificationBuilder.updateSummary(this)
                updatePinMenu()
            }
            return true
        }
        if (MenuHandler.handle(this, item)) {
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val darkTheme = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.TransDarkAppTheme)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        setContentView(R.layout.activity_confirm)
        notifText = findViewById(R.id.notifText)
        alarmText = findViewById(R.id.alarmText)
        notifText.setOnLongClickListener {
            val text = notifText.text
            if (text.isEmpty()) {
                return@setOnLongClickListener false
            }
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return@setOnLongClickListener false
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
            Toast.makeText(this@DetailActivity, R.string.copied, Toast.LENGTH_SHORT).show()
            true
        }

        saved_id = intent.extras?.getInt("id", -1) ?: -1

        if (saved_id != -1) {
            updateFields()
        }

        super.onCreate(savedInstanceState)
    }

    private fun updateFields() {
        // Toolbar setup
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        mToolbar = toolbar
        toolbar.setTitle(resources.getString(R.string.app_name))
        toolbar.setTitleTextColor(Color.WHITE)
        toolbar.setOnMenuItemClickListener { item -> onOptionsItemSelected(item) }
        toolbar.inflateMenu(R.menu.activity_main)

        val datasource = NotificationDataSource(this)
        item = try {
            datasource.open()
            datasource.getItem(saved_id.toLong())
        } finally {
            datasource.close()
        }
        val current = item ?: return
        val newLine = System.getProperty("line.separator")
        val text = current.title ?: ""
        val longText = current.longText?.takeIf { it.isNotEmpty() && it != "Notable" }
        notifText.text = if (longText != null) text + newLine + longText else text

        // Add links
        Linkify.addLinks(notifText, Linkify.ALL)

        alarmText.text = resources.getText(R.string.no_alarm)
        // check if there is an alarm
        val time = current.reminderTime
        if (time > 0) {
            val alarmtime = DateFormat.getLongDateFormat(this).format(time) + " " +
                DateFormat.getTimeFormat(this).format(time)
            alarmText.text = alarmtime
        }
    }

    fun closeBtn(v: View) {
        finish()
    }

    fun menuBtn(v: View) {
        openOptionsMenu()
    }

    fun editBtn(v: View) {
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

    private var donePending = false

    fun doneBtn(v: View) {
        if (donePending) {
            return
        }
        val current = item
        if (current == null) {
            finish()
            return
        }
        donePending = true
        NotificationService.dismissAsync(this, current.id)
        val root = findViewById<View>(android.R.id.content)
        UndoSnackbar.show(
            root,
            Runnable {
                donePending = false
                NotificationService.restoreItemAsync(this@DetailActivity, current)
            },
            Runnable {
                if (!isFinishing && (Build.VERSION.SDK_INT < 17 || !isDestroyed)) {
                    finish()
                }
            }
        )
    }
}
