package com.icechen1.notable.library

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.preference.PreferenceManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import com.icechen1.notable.library.utils.BackupHelper
import com.icechen1.notable.library.utils.DynamicColorsHelper
import java.io.ByteArrayOutputStream

class PreferencesActivity : FragmentActivity() {

    companion object {
        private const val REQUEST_EXPORT = 2001
        private const val REQUEST_IMPORT = 2002
        private const val REQUEST_RINGTONE = 2003
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val darkTheme = prefs.getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.AppThemeDark)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        super.onCreate(savedInstanceState)

        ensureDefaults(prefs)
        val proFeatures = resources.getBoolean(R.bool.pro_features)

        setContent {
            PreferencesScreen(
                proFeatures = proFeatures,
                darkTheme = darkTheme,
                onLanguage = { applyAppLanguage(it) },
                onExport = { requestBackup(true) },
                onImport = { requestBackup(false) },
                onRingtone = { pickRingtone() },
                onBack = { finish() }
            )
        }
    }

    /**
     * Persists the default values of the old preference screen when a key is not set yet.
     */
    private fun ensureDefaults(prefs: SharedPreferences) {
        val editor = prefs.edit()
        if (!prefs.contains("onClickAction")) editor.putString("onClickAction", "2")
        if (!prefs.contains("shortcut")) editor.putBoolean("shortcut", true)
        if (!prefs.contains("show_on_lock_screen")) editor.putBoolean("show_on_lock_screen", false)
        if (!prefs.contains("enable_history")) editor.putBoolean("enable_history", true)
        if (!prefs.contains("expand_buttons")) editor.putBoolean("expand_buttons", true)
        if (!prefs.contains("swipe")) editor.putBoolean("swipe", false)
        if (!prefs.contains("save_on_long_click")) editor.putBoolean("save_on_long_click", false)
        if (!prefs.contains("priority")) editor.putString("priority", "normal")
        if (!prefs.contains("app_language")) editor.putString("app_language", "")
        editor.apply()
    }

    private fun requestBackup(exporting: Boolean) {
        if (exporting) {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            intent.addCategory(Intent.CATEGORY_OPENABLE)
            intent.type = "application/json"
            intent.putExtra(Intent.EXTRA_TITLE, "notable-backup.json")
            startActivityForResult(intent, REQUEST_EXPORT)
        } else {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            intent.addCategory(Intent.CATEGORY_OPENABLE)
            intent.type = "*/*"
            startActivityForResult(intent, REQUEST_IMPORT)
        }
    }

    private fun pickRingtone() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val current = prefs.getString("notification_sound", null)
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
        intent.putExtra(
            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
            if (current.isNullOrEmpty()) null else Uri.parse(current)
        )
        startActivityForResult(intent, REQUEST_RINGTONE)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_RINGTONE) {
            if (resultCode == RESULT_OK && data != null) {
                val uri: Uri? = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                val value = uri?.toString() ?: ""
                PreferenceManager.getDefaultSharedPreferences(this)
                    .edit()
                    .putString("notification_sound", value)
                    .apply()
            }
            return
        }
        if (resultCode != RESULT_OK || data == null || data.data == null) {
            return
        }
        if (requestCode != REQUEST_EXPORT && requestCode != REQUEST_IMPORT) {
            return
        }
        val uri: Uri = data.data!!
        val exporting = requestCode == REQUEST_EXPORT
        val appContext: Context = applicationContext
        Thread {
            var message: String
            try {
                if (exporting) {
                    val json = BackupHelper.exportJson(appContext)
                    val out = appContext.contentResolver.openOutputStream(uri, "wt")
                        ?: throw Exception("No output stream")
                    try {
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } finally {
                        out.close()
                    }
                    message = appContext.getString(R.string.export_done)
                } else {
                    val input = appContext.contentResolver.openInputStream(uri)
                        ?: throw Exception("No input stream")
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(4096)
                    try {
                        var read = input.read(chunk)
                        while (read != -1) {
                            buffer.write(chunk, 0, read)
                            read = input.read(chunk)
                        }
                    } finally {
                        input.close()
                    }
                    val count = BackupHelper.importJson(
                        appContext,
                        String(buffer.toByteArray(), Charsets.UTF_8)
                    )
                    NotificationService.restoreAsync(appContext)
                    message = appContext.getString(R.string.import_done, count)
                }
            } catch (e: Exception) {
                message = appContext.getString(
                    if (exporting) R.string.export_error else R.string.import_error
                )
            }
            runOnUiThread {
                Toast.makeText(this@PreferencesActivity, message, Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun applyAppLanguage(languageTag: String) {
        if (Build.VERSION.SDK_INT < 33) {
            return
        }
        val localeManager = getSystemService(LocaleManager::class.java) ?: return
        val locales = if (languageTag.isEmpty()) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(languageTag)
        }
        localeManager.applicationLocales = locales
    }

    override fun onPause() {
        super.onPause()
        // Rebuild notifications for the new settings without removing them first.
        NotificationService.restoreAsync(this)
    }
}
