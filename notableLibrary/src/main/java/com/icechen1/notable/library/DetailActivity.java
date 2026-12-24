package com.icechen1.notable.library;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.os.Build;
import androidx.fragment.app.FragmentActivity;
import androidx.appcompat.widget.Toolbar;
import android.text.format.DateFormat;
import android.text.util.Linkify;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.icechen1.notable.library.utils.DynamicColorsHelper;
import com.icechen1.notable.library.utils.MenuHandler;
import com.icechen1.notable.library.utils.NotificationBuilder;
import com.icechen1.notable.library.utils.NotificationDataSource;
import com.icechen1.notable.library.utils.NotificationItem;
import com.icechen1.notable.library.utils.UndoSnackbar;

import org.androidannotations.annotations.EActivity;
import org.androidannotations.annotations.ViewById;

@EActivity
public class DetailActivity extends FragmentActivity {

	private int saved_id;
	private NotificationItem item;
	private Toolbar mToolbar;

	@ViewById
	TextView notifText;

	@ViewById
	TextView alarmText;

	@Override
	public void onResume(){
		super.onResume();
		if (mToolbar == null) {
			return;
		}
		MenuItem historyItem = mToolbar.getMenu().findItem(R.id.menu_history);
		if (historyItem == null) {
			return;
		}
		if(!PreferenceManager.getDefaultSharedPreferences(this).getBoolean("enable_history", true)){
			historyItem.setVisible(false);
		} else {
            historyItem.setVisible(true);
        }
		updatePinMenu();
	}

	private void updatePinMenu() {
		if (mToolbar == null) {
			return;
		}
		MenuItem pinItem = mToolbar.getMenu().findItem(R.id.menu_pin);
		if (pinItem == null) {
			return;
		}
		if (item == null) {
			pinItem.setVisible(false);
			return;
		}
		pinItem.setVisible(true);
		pinItem.setTitle(item.getPinned() ? R.string.unpin_reminder : R.string.pin_reminder);
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		if (item.getItemId() == R.id.menu_pin) {
			if (this.item != null) {
				boolean pinned = !this.item.getPinned();
				this.item.setPinned(pinned);
				NotificationDataSource datasource = new NotificationDataSource(this);
				try {
					datasource.open();
					datasource.setPinned(this.item.getID(), pinned);
				} finally {
					datasource.close();
				}
				NotificationBuilder.updateSummary(this);
				updatePinMenu();
			}
			return true;
		}
		if (MenuHandler.handle(this, item)) {
			return true;
		}
		return super.onOptionsItemSelected(item);
	}
	
	@Override
	public void onCreate(Bundle savedInstanceState){
		boolean darkTheme = PreferenceManager.getDefaultSharedPreferences(this).getBoolean("dark_theme", false);
		if (darkTheme){
			setTheme(R.style.TransDarkAppTheme);
		}
		DynamicColorsHelper.apply(this, darkTheme);
		setContentView(R.layout.activity_confirm);
		findViewById(R.id.notifText).setOnLongClickListener(new View.OnLongClickListener() {
			@Override
			public boolean onLongClick(View v) {
				CharSequence text = ((TextView) v).getText();
				if (text == null || text.length() == 0) {
					return false;
				}
				ClipboardManager clipboard =
						(ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
				if (clipboard == null) {
					return false;
				}
				clipboard.setPrimaryClip(
						ClipData.newPlainText(getString(R.string.app_name), text));
				Toast.makeText(DetailActivity.this, R.string.copied, Toast.LENGTH_SHORT).show();
				return true;
			}
		});
		//Check if we are editing...
		Bundle saved = getIntent().getExtras();		
		
		//EDIT NOTIF
		try{
		saved_id = saved.getInt("id",-1);
		}catch(Exception e){
			saved_id = -1;
		}
		
    	if(saved_id != -1){
    		updateFields();
    	}

		super.onCreate(savedInstanceState);
	}

    private void updateFields() {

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

		NotificationDataSource datasource = new NotificationDataSource(this);
		try {
			datasource.open();
			item = datasource.getItem(saved_id);
		} finally {
			datasource.close();
		}
		if (item == null) {
			return;
		}
		//Log.i(TAG, item.getLongText());
    	String newLine = System.getProperty("line.separator");
       	String text = item.getTitle() == null ? "" : item.getTitle();
       	String text_long = null;
       	if (item.getLongText() != null && !item.getLongText().equals("Notable") && !item.getLongText().equals("")){
       		text_long = item.getLongText();
       	}
       	String final_text;
       	if (text_long != null)  {final_text = text + newLine + text_long;}
       	else {final_text = text;}
       	
       	notifText.setText(final_text);

        // Add links
		Linkify.addLinks(notifText, Linkify.ALL);

		alarmText.setText(getResources().getText(R.string.no_alarm));
        //check if there is an alarm
        long time = item.getReminderTime();
        if (time > 0) {
            String alarmtime = DateFormat.getLongDateFormat(this).format(time) + " " +
                    DateFormat.getTimeFormat(this).format(time);
            alarmText.setText(alarmtime);
        }
	}
    
    public void closeBtn(View v){
    	finish();
    }
    public void menuBtn(View v){
    	opts:
    	openOptionsMenu();
    }
    
    public void editBtn(View v){
        if (item == null) {
            finish();
            return;
        }
		Intent j = new Intent(this, com.icechen1.notable.library.MainActivity_.class);
		
        Bundle jBundle = new Bundle();
        jBundle.putInt("id", item.getID());
        j.putExtras(jBundle);
        startActivity(j);
    	finish();
    }
    
    	private boolean donePending;

    public void doneBtn(View v){
        if (donePending) {
            return;
        }
        if (item == null) {
            finish();
            return;
        }
        donePending = true;
        final NotificationItem doneItem = item;
        NotificationService.dismissAsync(this, doneItem.getID());
        View root = findViewById(android.R.id.content);
        UndoSnackbar.show(root,
                new Runnable() {
                    @Override
                    public void run() {
                        donePending = false;
                        NotificationService.restoreItemAsync(DetailActivity.this, doneItem);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()
                                && (Build.VERSION.SDK_INT < 17 || !isDestroyed())) {
                            finish();
                        }
                    }
                });
    }
}
