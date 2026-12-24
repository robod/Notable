package com.icechen1.notable.library

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.preference.CheckBoxPreference
import android.preference.ListPreference
import android.preference.Preference
import android.preference.PreferenceManager
import android.view.MenuItem
import android.widget.Toast
import com.icechen1.notable.library.utils.BackupHelper
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.InsetsHelper
import java.io.ByteArrayOutputStream

class PreferencesActivity : com.lb.material_preferences_library.PreferenceActivity() {

    companion object {
        private const val REQUEST_EXPORT = 2001
        private const val REQUEST_IMPORT = 2002
    }

    override fun getPreferencesXmlId(): Int {
        return R.xml.xml_preferences
    }

    // Called when the activity is first created.
    override fun onCreate(savedInstanceState: Bundle?) {
        val darkTheme = PreferenceManager.getDefaultSharedPreferences(this)
            .getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.AppThemeDark)
        }
        DynamicColorsHelper.apply(this, darkTheme)

        super.onCreate(savedInstanceState)

        try {
            actionBar?.setHomeButtonEnabled(true)
            actionBar?.setDisplayHomeAsUpEnabled(true)
        } catch (e: Exception) {
            // Not on Android ICS+
        }

        val prioPref = findPreference("priority") as? ListPreference

        if (Build.VERSION.SDK_INT < 16) {
            // Disable options that aren't for the API level
            val expandPref = findPreference("expand_buttons") as? CheckBoxPreference
            if (expandPref != null) {
                expandPref.isEnabled = false
                expandPref.isChecked = false
            }
            if (prioPref != null) {
                prioPref.isEnabled = false
            }
        }

        val languagePref = findPreference("app_language") as? ListPreference
        if (languagePref != null) {
            if (Build.VERSION.SDK_INT >= 33) {
                languagePref.onPreferenceChangeListener =
                    Preference.OnPreferenceChangeListener { _, newValue ->
                        applyAppLanguage(newValue?.toString() ?: "")
                        true
                    }
            } else {
                languagePref.isEnabled = false
                languagePref.setSummary(R.string.app_language_unsupported)
            }
        }

        val exportPref = findPreference("export_backup")
        if (exportPref != null) {
            exportPref.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                intent.addCategory(Intent.CATEGORY_OPENABLE)
                intent.type = "application/json"
                intent.putExtra(Intent.EXTRA_TITLE, "notable-backup.json")
                startActivityForResult(intent, REQUEST_EXPORT)
                true
            }
        }
        val importPref = findPreference("import_backup")
        if (importPref != null) {
            importPref.onPreferenceClickListener = Preference.OnPreferenceClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                intent.addCategory(Intent.CATEGORY_OPENABLE)
                intent.type = "*/*"
                startActivityForResult(intent, REQUEST_IMPORT)
                true
            }
        }

        InsetsHelper.applyPadding(findViewById(android.R.id.content))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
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

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                // app icon in action bar clicked; go home
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onPause() {
        super.onPause()
        // Rebuild notifications for the new settings without removing them first.
        NotificationService.restoreAsync(this)
    }
}
