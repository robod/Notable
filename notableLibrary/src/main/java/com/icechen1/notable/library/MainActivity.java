
package com.icechen1.notable.library;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import androidx.fragment.app.FragmentActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.RemoteInput;
import androidx.appcompat.widget.Toolbar;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.View.OnLongClickListener;
import android.view.WindowManager.LayoutParams;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;

import com.icechen1.notable.library.utils.DynamicColorsHelper;
import com.icechen1.notable.library.utils.MenuHandler;
import com.icechen1.notable.library.utils.NotificationBuilder;
import com.icechen1.notable.library.utils.NotificationDataSource;
import com.icechen1.notable.library.utils.NotificationItem;

import org.androidannotations.annotations.Click;
import org.androidannotations.annotations.EActivity;
import org.androidannotations.annotations.ViewById;

import java.util.ArrayList;
import java.util.List;

@EActivity
public class MainActivity
    extends FragmentActivity
    implements OnClickListener
{
	static String TAG = "NOTABLE";
	private static final int VOICE_RECOGNITION_REQUEST_CODE = 1234;
	private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 1235;

	private String icon;
	private int savedId;
	private String shareInfo;
    private Toolbar mToolbar;

	@ViewById
	ImageButton checkmarkGray;

	@ViewById
	ImageButton checkmarkGreen;

	@ViewById
	ImageButton checkmarkOrange;

	@ViewById
	ImageButton checkmarkRed;

	@Override
	public void onResume(){
		super.onResume();
        // Only refresh the quick add shortcut. Do not rebuild all notifications on every resume.
        NotificationService.refreshQuickAddAsync(this);

		MenuItem historyItem = mToolbar == null ? null : mToolbar.getMenu().findItem(R.id.menu_history);
		if(historyItem != null) {
			if(!PreferenceManager.getDefaultSharedPreferences(this).getBoolean("enable_history", true)){
                historyItem.setVisible(false);
			} else {
                historyItem.setVisible(true);
			}
		}
	}
	
	@Override
	public void onCreate(Bundle savedInstanceState){
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		boolean darkTheme = prefs.getBoolean("dark_theme", false);
		if (darkTheme){
			setTheme(R.style.TransDarkAppTheme);
		}
		DynamicColorsHelper.apply(this, darkTheme);

		setContentView(R.layout.activity_main);
		//Check if we are editing...
		Bundle saved = getIntent().getExtras();		
		
		//EDIT NOTIF
		try {
			savedId = saved.getInt("id",-1);
		} catch(Exception e){
			savedId = -1;
		}

		//RECEIVER INTENT
	    Intent intent = getIntent();
	    String action = intent.getAction();
	    String type = intent.getType();

		Bundle remoteInput = RemoteInput.getResultsFromIntent(intent);

		if (Intent.ACTION_SEND.equals(action) && type != null) {
	        if ("text/plain".equals(type)) {
	        	String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
	            if (sharedText != null) {
	            	shareInfo = sharedText;
	            }
	        }
	    } else if(("com.google.android.gm.action.AUTO_SEND").equals(action) && type != null) {
	    		//automatically save the note then close
	        	String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
	            if (sharedText != null) {
					autoSaveNote(sharedText);
	            }
		} else if (remoteInput != null){
			String remoteText = remoteInput.getString(NotificationBuilder.KEY_NEW_NOTIFICATION);
			if (remoteText != null) {
				autoSaveNote(remoteText);
			}
		}

		// Handle other intents, such as being started from the home screen
	    afterViews();
    	final ImageView voiceBtn = (ImageView) findViewById(R.id.voiceBtn);
	    if(!checkVoiceRecognition()){
	    	voiceBtn.setVisibility(View.GONE);
	    }
		
        if (savedId == -1 && prefs.getBoolean("save_on_long_click", false))
            ((ImageView)findViewById(R.id.addBtn)).setOnLongClickListener(new OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    addAndStayBtn(v);
                    return true;
                }
            });

		super.onCreate(savedInstanceState);

		// Android 13+ needs runtime permission to show notifications
		if (Build.VERSION.SDK_INT >= 33
				&& checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
			requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
					NOTIFICATION_PERMISSION_REQUEST_CODE);
		}
	}

	private void autoSaveNote(String sharedText) {
		shareInfo = sharedText;
		shareFields(shareInfo);
		icon = NotificationItem.CHECKMARK_GRAY;
		addBtn(null);
	}
    private void shareFields(String share_info){
    	final EditText editText = (EditText) findViewById(R.id.entryText);
    	editText.setText(share_info);
    }
	
    private void updateFields() {
		//
		NotificationDataSource datasource = new NotificationDataSource(this);
		NotificationItem item;
		try {
			datasource.open();
			item = datasource.getItem(savedId);
		} finally {
			datasource.close();
		}
		if (item == null) {
			return;
		}
		//Log.i(TAG, item.getLongText());
    	final EditText editText = (EditText) findViewById(R.id.entryText);
    	String newLine = System.getProperty("line.separator");
       	
       			String final_text = item.getTitle() == null ? "" : item.getTitle();
		if (item.getLongText() != null && !item.getLongText().equals("")) {
			final_text += newLine + item.getLongText();
		}

    	editText.setText(final_text);
		
  		resetBkg();
  		icon = item.getIcon();
  		if (icon == null) {
  			icon = NotificationItem.CHECKMARK_GRAY;
  		}
  		
		if(NotificationItem.CHECKMARK_GRAY.equals(icon)) {
	  		checkmarkGray.setSelected(true);
		}
		if(NotificationItem.CHECKMARK_ORANGE.equals(icon)) {
			checkmarkOrange.setSelected(true);
		}
		if(NotificationItem.CHECKMARK_RED.equals(icon)) {
			checkmarkRed.setSelected(true);
		}
		if(NotificationItem.CHECKMARK_GREEN.equals(icon)) {
			checkmarkGreen.setSelected(true);
		}
	}

    private void saveNotification() {
    	// Prepare intent which is triggered if the
    	// notification is selected
        
    	EditText editText = (EditText) findViewById(R.id.entryText);

    	String inputText = editText.getText().toString();
    	int lineBreakPos = inputText.indexOf('\n');
    	String firstLine;
    	if(lineBreakPos != -1){
    		//break the title away from the description
    		firstLine = inputText.substring(0, lineBreakPos);
    	}else{
    		//one liner notif
    		firstLine = inputText;
    	}
    	
    	Log.d(TAG, firstLine);
    	
    	String longText;
    	if (shareInfo != null)
    		longText = shareInfo;
    	else if (lineBreakPos != -1)
    		longText = inputText.substring(lineBreakPos + 1);
    	else
    		longText = "";

        Bundle mBundle = new Bundle();
       // Bundle extras = Intent.getExtras();
        mBundle.putString("action", "add");
        mBundle.putString("title", firstLine);
        mBundle.putString("icon", icon == null ? NotificationItem.CHECKMARK_GRAY : icon);
        mBundle.putString("longtext", longText);
        //Delete old notif if editing
		if(savedId != -1){
	        mBundle.putInt("old_noif_id", savedId);
		}
		
        NotificationService.addAsync(this, mBundle);
    }

    public void addBtn(View v) {
        saveNotification();
    	finish();
    }

    public void addAndStayBtn(View v) {
        saveNotification();
        ((EditText)findViewById(R.id.entryText)).setText("");
    }
    
    public void menuBtn(View v){
    	if(getApplicationContext().getPackageName().contains("pro")){
			// launch prefs
            Intent gopref = new Intent(this, PreferencesActivity.class);
			gopref.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
			startActivity(gopref);
    	}else{
    		openOptionsMenu();
    	}
    	
    }

    void afterViews() {
    	final EditText editText = (EditText) findViewById(R.id.entryText);
    	final ImageButton addBtn = (ImageButton) findViewById(R.id.addBtn);
    	final ImageView voiceBtn = (ImageView) findViewById(R.id.voiceBtn);

		/*
		 * Toolbar setup
		 */
		mToolbar = (Toolbar) findViewById(R.id.toolbar);
        mToolbar.setTitle(getResources().getString(R.string.app_name));
        mToolbar.setTitleTextColor(Color.WHITE);
		// Set an OnMenuItemClickListener to handle menu item clicks
        mToolbar.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                // Handle the menu item
                return onOptionsItemSelected(item);
            }
        });

		// Inflate a menu to be displayed in the toolbar
        mToolbar.inflateMenu(R.menu.activity_main);
        MenuItem pinItem = mToolbar.getMenu().findItem(R.id.menu_pin);
        if (pinItem != null) {
            pinItem.setVisible(false);
        }

    	//icon = "checkmarkGray";
		addBtn.setEnabled(false);
		addBtn.setClickable(false);
  		checkmarkGray.setSelected(true);
  		icon = NotificationItem.CHECKMARK_GRAY;
        // Request focus and show soft keyboard automatically
        editText.requestFocus();
        getWindow().setSoftInputMode(LayoutParams.SOFT_INPUT_STATE_VISIBLE);

		int theme = R.style.TransAppTheme;
		if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean("dark_theme", false)){
			theme = R.style.TransDarkAppTheme;
		}

        TypedArray a = getTheme().obtainStyledAttributes(theme, new int[] {R.attr.ic_send});
        final int sendResourceId = a.getResourceId(0, 0);
        
        TypedArray b = getTheme().obtainStyledAttributes(theme, new int[] {R.attr.ic_send_disabled});
        final int disabledResourceId = b.getResourceId(0, 0);
        editText.addTextChangedListener(new TextWatcher(){
            public void afterTextChanged(Editable s) {
            	if(editText.length() > 0){
            		addBtn.setImageDrawable(getResources().getDrawable(sendResourceId));
            		addBtn.setEnabled(true);
            		addBtn.setClickable(true);
            		voiceBtn.setVisibility(View.GONE);
            	}else{
            		addBtn.setImageDrawable(getResources().getDrawable(disabledResourceId));           		
            		addBtn.setEnabled(false);
            		addBtn.setClickable(false);
            		voiceBtn.setVisibility(View.VISIBLE);
            	}
            }
            public void beforeTextChanged(CharSequence s, int start, int count, int after){}
            public void onTextChanged(CharSequence s, int start, int before, int count){}
        }); 

		
		if(shareInfo != null){
			Log.i(TAG, "Received an share intent...");
			shareFields(shareInfo);
		}

        if(savedId != -1){
            Log.i(TAG, "Loading from database: " + savedId);
            updateFields();
        }
    }
    
	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		if (MenuHandler.handle(this, item)) {
			return true;
		}
		return super.onOptionsItemSelected(item);
	}
	 public boolean checkVoiceRecognition() {
		  // Check if voice recognition is present
		  PackageManager pm = getPackageManager();
		  List<ResolveInfo> activities = pm.queryIntentActivities(new Intent(
		    RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0);
		  if (activities.size() == 0) {
			  return false;
		  }
		  return true;
	}

    public void startVoiceRecognition(View view) {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT,
            "Say something.");
        startActivityForResult(intent, VOICE_RECOGNITION_REQUEST_CODE);
        
      }
      @Override
      protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == VOICE_RECOGNITION_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
          ArrayList<String> matches = data
              .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
          if (matches == null || matches.isEmpty()) {
            return;
          }
          EditText editText = (EditText) findViewById(R.id.entryText);
          String firstMatch  = matches.get(0);
          editText.setText(firstMatch);
      }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != NOTIFICATION_PERMISSION_REQUEST_CODE) {
            return;
        }
        boolean granted = grantResults != null && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            showNotificationsDisabledDialog();
        }
    }

    private void showNotificationsDisabledDialog() {
        if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.notification_permission_title)
                .setMessage(R.string.notification_permission_message)
                .setPositiveButton(R.string.notification_permission_settings, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        openNotificationSettings();
                    }
                })
                .setNegativeButton(R.string.notification_permission_later, null)
                .show();
    }

    private void openNotificationSettings() {
        Intent intent = null;
        if (Build.VERSION.SDK_INT >= 26) {
            intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        }
        try {
            if (intent == null) {
                throw new IllegalStateException("No notification settings screen");
            }
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
                Log.w(TAG, "Could not open notification settings", ignored);
            }
        }
    }

  	@Click
    void checkmark_gray(){
        resetBkg();
	  	checkmarkGray.setSelected(true);
        icon = NotificationItem.CHECKMARK_GRAY;
    }

    @Click
    void checkmark_green(){
        resetBkg();
		checkmarkGreen.setSelected(true);
        icon= NotificationItem.CHECKMARK_GREEN;
    }
    @Click
    void checkmark_orange(){
        resetBkg();
		checkmarkOrange.setSelected(true);
        icon= NotificationItem.CHECKMARK_ORANGE;
    }
    @Click
    void checkmark_red(){
        resetBkg();
		checkmarkRed.setSelected(true);
        icon= NotificationItem.CHECKMARK_RED;
    }

    public void resetBkg(){
		checkmarkGray.setSelected(false);
		checkmarkGreen.setSelected(false);
		checkmarkOrange.setSelected(false);
		checkmarkRed.setSelected(false);

    }

	@Override
	public void onClick(View v) {

	}

}
