package com.icechen1.notable.library

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AlertDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.RemoteInput
import androidx.fragment.app.FragmentActivity
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.MenuHandler
import com.icechen1.notable.library.utils.NotificationBuilder
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem

open class MainActivity : FragmentActivity() {

    companion object {
        private const val TAG = "NOTABLE"
        private const val VOICE_RECOGNITION_REQUEST_CODE = 1234
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1235
    }

    private var savedId = -1
    private var shareInfo: String? = null
    private var darkTheme = false
    private var icon = NotificationItem.CHECKMARK_GRAY
    private var initialText = ""
    private var voiceAvailable = false
    private var allowLongClickSave = false
    private var historyVisible by mutableStateOf(true)
    private var voiceResult by mutableStateOf<String?>(null)

    override fun onResume() {
        super.onResume()
        // Only refresh the quick add shortcut. Do not rebuild all notifications on every resume.
        NotificationService.refreshQuickAddAsync(this)
        refreshHistoryVisibility()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(this)
        darkTheme = prefs.getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.TransDarkAppTheme)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        super.onCreate(savedInstanceState)

        // Check if we are editing...
        savedId = intent.extras?.getInt("id", -1) ?: -1

        // RECEIVER INTENT
        handleIntent()

        // Initial text: a shared text first, then the database item when editing.
        val info = shareInfo
        if (info != null) {
            Log.i(TAG, "Received an share intent...")
            initialText = info
        }
        if (savedId != -1) {
            Log.i(TAG, "Loading from database: $savedId")
            updateFields()
        }

        voiceAvailable = checkVoiceRecognition()
        allowLongClickSave = savedId == -1 && prefs.getBoolean("save_on_long_click", false)
        refreshHistoryVisibility()

        // Request focus and show soft keyboard automatically
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)

        setContent {
            MainScreen(
                initialText = initialText,
                initialIcon = icon,
                darkTheme = darkTheme,
                historyVisible = historyVisible,
                voiceAvailable = voiceAvailable,
                allowLongClickSave = allowLongClickSave,
                voiceResult = voiceResult,
                onVoiceResultHandled = { voiceResult = null },
                onHistory = { MenuHandler.handle(this, R.id.menu_history) },
                onSettings = { MenuHandler.handle(this, R.id.menu_settings) },
                onVoice = { startVoiceRecognition() },
                onSave = { text, selectedIcon ->
                    saveNotification(text, selectedIcon)
                    finish()
                },
                onSaveAndStay = { text, selectedIcon ->
                    saveNotification(text, selectedIcon)
                }
            )
        }

        // Android 13+ needs runtime permission to show notifications
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST_CODE
            )
        }
    }

    private fun handleIntent() {
        val action = intent.action
        val type = intent.type
        val remoteInput = RemoteInput.getResultsFromIntent(intent)

        if (Intent.ACTION_SEND == action && type != null) {
            if ("text/plain" == type) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (sharedText != null) {
                    shareInfo = sharedText
                }
            }
        } else if ("com.google.android.gm.action.AUTO_SEND" == action && type != null) {
            // automatically save the note then close
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (sharedText != null) {
                autoSaveNote(sharedText)
            }
        } else if (remoteInput != null) {
            val remoteText = remoteInput.getString(NotificationBuilder.KEY_NEW_NOTIFICATION)
            if (remoteText != null) {
                autoSaveNote(remoteText)
            }
        }
    }

    private fun autoSaveNote(sharedText: String) {
        shareInfo = sharedText
        saveNotification(sharedText, NotificationItem.CHECKMARK_GRAY)
        finish()
    }

    private fun updateFields() {
        val datasource = NotificationDataSource(this)
        val item: NotificationItem? = try {
            datasource.open()
            datasource.getItem(savedId.toLong())
        } finally {
            datasource.close()
        }
        if (item == null) {
            return
        }
        val newLine = System.getProperty("line.separator") ?: "\n"

        var finalText = item.title ?: ""
        val longText = item.longText
        if (!longText.isNullOrEmpty()) {
            finalText += newLine + longText
        }
        initialText = finalText

        icon = item.icon ?: NotificationItem.CHECKMARK_GRAY
    }

    private fun saveNotification(inputText: String, selectedIcon: String) {
        icon = selectedIcon
        val lineBreakPos = inputText.indexOf('\n')
        // break the title away from the description
        val firstLine = if (lineBreakPos != -1) inputText.substring(0, lineBreakPos) else inputText

        Log.d(TAG, firstLine)

        val shared = shareInfo
        val longText = shared ?: if (lineBreakPos != -1) inputText.substring(lineBreakPos + 1) else ""

        val mBundle = Bundle()
        mBundle.putString("action", "add")
        mBundle.putString("title", firstLine)
        mBundle.putString("icon", selectedIcon)
        mBundle.putString("longtext", longText)
        // Delete old notif if editing
        if (savedId != -1) {
            mBundle.putInt("old_noif_id", savedId)
        }

        NotificationService.addAsync(this, mBundle)
    }

    private fun refreshHistoryVisibility() {
        historyVisible = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("enable_history", true)
    }

    private fun checkVoiceRecognition(): Boolean {
        // Check if voice recognition is present
        val pm = packageManager
        val activities: List<ResolveInfo> = pm.queryIntentActivities(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0
        )
        return activities.isNotEmpty()
    }

    private fun startVoiceRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say something.")
        startActivityForResult(intent, VOICE_RECOGNITION_REQUEST_CODE)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VOICE_RECOGNITION_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            val matches: ArrayList<String>? =
                data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (matches == null || matches.isEmpty()) {
                return
            }
            voiceResult = matches[0]
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != NOTIFICATION_PERMISSION_REQUEST_CODE) {
            return
        }
        val granted = grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            showNotificationsDisabledDialog()
        }
    }

    private fun showNotificationsDisabledDialog() {
        if (isFinishing || (Build.VERSION.SDK_INT >= 17 && isDestroyed)) {
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.notification_permission_title)
            .setMessage(R.string.notification_permission_message)
            .setPositiveButton(R.string.notification_permission_settings) { _, _ ->
                openNotificationSettings()
            }
            .setNegativeButton(R.string.notification_permission_later, null)
            .show()
    }

    private fun openNotificationSettings() {
        var intent: Intent? = null
        if (Build.VERSION.SDK_INT >= 26) {
            intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        try {
            if (intent == null) {
                throw IllegalStateException("No notification settings screen")
            }
            startActivity(intent)
        } catch (e: Exception) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (ignored: Exception) {
                Log.w(TAG, "Could not open notification settings", ignored)
            }
        }
    }
}
