package com.icechen1.notable.library;

import android.app.LocaleManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.LocaleList;
import android.preference.CheckBoxPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceManager;
import android.view.MenuItem;
import android.widget.Toast;

import com.icechen1.notable.library.utils.BackupHelper;
import com.icechen1.notable.library.utils.DynamicColorsHelper;
import com.icechen1.notable.library.utils.InsetsHelper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

 public class PreferencesActivity extends com.lb.material_preferences_library.PreferenceActivity {

    private static final int REQUEST_EXPORT = 2001;
    private static final int REQUEST_IMPORT = 2002;

     @Override
     protected int getPreferencesXmlId() {
         return R.xml.xml_preferences;
     }

     //Called when the activity is first created.
    @Override
    public void onCreate(Bundle savedInstanceState) {
        boolean darkTheme = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("dark_theme", false);
        if (darkTheme){
            setTheme(R.style.AppThemeDark);
        }
        DynamicColorsHelper.apply(this, darkTheme);

        super.onCreate(savedInstanceState);

        try {
            getActionBar().setHomeButtonEnabled(true);
            getActionBar().setDisplayHomeAsUpEnabled(true);
        }catch(Exception e){
            //Not on Android ICS+
        }

    	final ListPreference prioPref = (ListPreference) findPreference("priority");
    	
    	if (Build.VERSION.SDK_INT < 16) {
        	//Disable options that aren't for the API level
        	CheckBoxPreference expandPref = (CheckBoxPreference) findPreference("expand_buttons");
        	if (expandPref != null) {
        		expandPref.setEnabled(false);
        		expandPref.setChecked(false);
        	}
        	if (prioPref != null) {
        		prioPref.setEnabled(false);
        	}
        }

        final ListPreference languagePref = (ListPreference) findPreference("app_language");
        if (languagePref != null) {
            if (Build.VERSION.SDK_INT >= 33) {
                languagePref.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                    @Override
                    public boolean onPreferenceChange(Preference preference, Object newValue) {
                        applyAppLanguage(newValue == null ? "" : newValue.toString());
                        return true;
                    }
                });
            } else {
                languagePref.setEnabled(false);
                languagePref.setSummary(R.string.app_language_unsupported);
            }
        }

        Preference exportPref = findPreference("export_backup");
        if (exportPref != null) {
            exportPref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("application/json");
                    intent.putExtra(Intent.EXTRA_TITLE, "notable-backup.json");
                    startActivityForResult(intent, REQUEST_EXPORT);
                    return true;
                }
            });
        }
        Preference importPref = findPreference("import_backup");
        if (importPref != null) {
            importPref.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    startActivityForResult(intent, REQUEST_IMPORT);
                    return true;
                }
            });
        }

        InsetsHelper.applyPadding(findViewById(android.R.id.content));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode != REQUEST_EXPORT && requestCode != REQUEST_IMPORT) {
            return;
        }
        final Uri uri = data.getData();
        final boolean exporting = requestCode == REQUEST_EXPORT;
        final Context appContext = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String message;
                try {
                    if (exporting) {
                        String json = BackupHelper.exportJson(appContext);
                        OutputStream out = appContext.getContentResolver().openOutputStream(uri, "wt");
                        if (out == null) {
                            throw new Exception("No output stream");
                        }
                        try {
                            out.write(json.getBytes("UTF-8"));
                        } finally {
                            out.close();
                        }
                        message = appContext.getString(R.string.export_done);
                    } else {
                        InputStream in = appContext.getContentResolver().openInputStream(uri);
                        if (in == null) {
                            throw new Exception("No input stream");
                        }
                        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                        byte[] chunk = new byte[4096];
                        int read;
                        try {
                            while ((read = in.read(chunk)) != -1) {
                                buffer.write(chunk, 0, read);
                            }
                        } finally {
                            in.close();
                        }
                        int count = BackupHelper.importJson(appContext,
                                new String(buffer.toByteArray(), "UTF-8"));
                        NotificationService.restoreAsync(appContext);
                        message = appContext.getString(R.string.import_done, count);
                    }
                } catch (Exception e) {
                    message = appContext.getString(exporting
                            ? R.string.export_error : R.string.import_error);
                }
                final String toastMessage = message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(PreferencesActivity.this, toastMessage, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private void applyAppLanguage(String languageTag) {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        LocaleManager localeManager = getSystemService(LocaleManager.class);
        if (localeManager == null) {
            return;
        }
        LocaleList locales = languageTag.length() == 0
                ? LocaleList.getEmptyLocaleList()
                : LocaleList.forLanguageTags(languageTag);
        localeManager.setApplicationLocales(locales);
    }
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {

            case android.R.id.home:
                // app icon in action bar clicked; go home
            	finish();
                return true;

            default:
                return super.onOptionsItemSelected(item);
        }
    }
    
    @Override
    public void onPause(){
    	super.onPause();
        // Rebuild notifications for the new settings without removing them first.
        NotificationService.restoreAsync(this);
    }

    
}