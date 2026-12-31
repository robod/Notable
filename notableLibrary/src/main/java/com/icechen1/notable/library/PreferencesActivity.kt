package com.icechen1.notable.library

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.icechen1.notable.library.utils.BackupHelper
import com.icechen1.notable.library.utils.DynamicColorsHelper
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.IOException

class PreferencesActivity : FragmentActivity() {

    companion object {
        private const val MAX_BACKUP_BYTES = 5 * 1024 * 1024
    }

    private var pendingImport by mutableStateOf<BackupHelper.ImportPlan?>(null)
    private var notificationPrefsSnapshot: String? = null

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        handleBackupResult(uri, true)
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        handleBackupResult(uri, false)
    }

    private val ringtoneLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            return@registerForActivityResult
        }
        val data = result.data ?: return@registerForActivityResult
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        val value = uri?.toString() ?: ""
        defaultSharedPreferences(this)
            .edit()
            .putString("notification_sound", value)
            .apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = defaultSharedPreferences(this)
        val darkTheme = prefs.getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.AppThemeDark)
        }
        DynamicColorsHelper.apply(this, darkTheme)
        super.onCreate(savedInstanceState)

        ensureDefaults(prefs)
        notificationPrefsSnapshot = notificationPrefsSnapshot()
        val proFeatures = resources.getBoolean(R.bool.pro_features)

        setContent {
            PreferencesScreen(
                proFeatures = proFeatures,
                darkTheme = darkTheme,
                onLanguage = { applyAppLanguage(it) },
                onExport = { requestBackup(true) },
                onImport = { requestBackup(false) },
                onRingtone = { pickRingtone() },
                onBack = { finish() },
                pendingImport = pendingImport,
                onConfirmImport = { mode -> confirmImport(mode) },
                onDismissImport = { pendingImport = null }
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
            exportLauncher.launch("notable-backup.json")
        } else {
            importLauncher.launch(arrayOf("*/*"))
        }
    }

    private fun pickRingtone() {
        val prefs = defaultSharedPreferences(this)
        val current = prefs.getString("notification_sound", null)
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
        intent.putExtra(
            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
            if (current.isNullOrEmpty()) null else Uri.parse(current)
        )
        ringtoneLauncher.launch(intent)
    }

    private fun handleBackupResult(uri: Uri?, exporting: Boolean) {
        if (uri == null) {
            return
        }
        val appContext: Context = applicationContext
        if (exporting) {
            Thread {
                val message = try {
                    val json = BackupHelper.exportJson(appContext)
                    writeBackup(appContext, uri, json)
                    appContext.getString(R.string.export_done)
                } catch (e: Exception) {
                    appContext.getString(R.string.export_error)
                }
                showToast(message)
            }.start()
        } else {
            Thread {
                try {
                    val json = readBackupText(appContext, uri)
                    val plan = BackupHelper.analyzeImport(appContext, json)
                    runOnUiThread {
                        pendingImport = plan
                    }
                } catch (e: Exception) {
                    showToast(appContext.getString(R.string.import_error))
                }
            }.start()
        }
    }

    private fun confirmImport(mode: BackupHelper.ImportMode) {
        val plan = pendingImport ?: return
        pendingImport = null
        val appContext: Context = applicationContext
        Thread {
            val message = try {
                val result = BackupHelper.importItems(appContext, plan.items, mode)
                NotificationService.restoreAsync(appContext)
                if (result.replaced > 0) {
                    appContext.getString(
                        R.string.import_done_replaced,
                        result.imported,
                        result.replaced
                    )
                } else {
                    appContext.getString(R.string.import_done, result.imported)
                }
            } catch (e: Exception) {
                appContext.getString(R.string.import_error)
            }
            showToast(message)
        }.start()
    }

    /**
     * Writes the full JSON text at once and flushes it to disk, so a failed
     * export does not leave a half-written file.
     */
    private fun writeBackup(context: Context, uri: Uri, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) {
            throw IOException("Empty backup")
        }
        val descriptor = try {
            context.contentResolver.openFileDescriptor(uri, "rwt")
        } catch (e: Exception) {
            null
        }
        if (descriptor != null) {
            try {
                FileOutputStream(descriptor.fileDescriptor).use { out ->
                    out.write(bytes)
                    out.flush()
                    out.fd.sync()
                }
            } finally {
                descriptor.close()
            }
        } else {
            val out = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("No output stream")
            out.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
        }
    }

    private fun readBackupText(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("No input stream")
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        try {
            while (true) {
                val read = input.read(chunk)
                if (read == -1) {
                    break
                }
                total += read
                if (total > MAX_BACKUP_BYTES) {
                    throw IOException("Backup file too large")
                }
                buffer.write(chunk, 0, read)
            }
        } finally {
            input.close()
        }
        return String(buffer.toByteArray(), Charsets.UTF_8)
    }

    private fun showToast(message: String) {
        runOnUiThread {
            if (isFinishing || (Build.VERSION.SDK_INT >= 17 && isDestroyed)) {
                return@runOnUiThread
            }
            Toast.makeText(this@PreferencesActivity, message, Toast.LENGTH_LONG).show()
        }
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

    /**
     * Values that change how existing notifications look or behave.
     */
    private fun notificationPrefsSnapshot(): String {
        val prefs = defaultSharedPreferences(this)
        return listOf(
            "onClickAction",
            "show_on_lock_screen",
            "expand_buttons",
            "swipe",
            "priority",
            "notification_sound",
            "shortcut"
        ).joinToString("|") { prefs.getString(it, null) ?: "" }
    }

    override fun onPause() {
        super.onPause()
        // Rebuild notifications only when a notification setting changed.
        val snapshot = notificationPrefsSnapshot()
        if (snapshot != notificationPrefsSnapshot) {
            notificationPrefsSnapshot = snapshot
            NotificationService.restoreAsync(this)
        }
    }
}
