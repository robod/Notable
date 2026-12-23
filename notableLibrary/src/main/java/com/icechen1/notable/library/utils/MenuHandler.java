package com.icechen1.notable.library.utils;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.MenuItem;

import com.icechen1.notable.library.HistoryActivity;
import com.icechen1.notable.library.PreferencesActivity;
import com.icechen1.notable.library.R;

/**
 * Handles the menu items shared by the main screen and the detail screen.
 */
public final class MenuHandler {

    private MenuHandler() {
    }

    public static boolean handle(Activity activity, MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.menu_settings) {
            Intent settings = new Intent(activity, PreferencesActivity.class);
            settings.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            activity.startActivity(settings);
            return true;
        } else if (itemId == R.id.more_apps) {
            activity.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/developer?id=Yu+Chen+Hou")));
            return true;
        } else if (itemId == R.id.donate) {
            activity.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=com.icechen1.notable.pro")));
            return true;
        } else if (itemId == R.id.menu_history) {
            activity.startActivity(new Intent(activity, HistoryActivity.class));
            return true;
        } else if (itemId == R.id.menu_share) {
            Intent sendIntent = new Intent();
            sendIntent.setAction(Intent.ACTION_SEND);
            sendIntent.putExtra(Intent.EXTRA_TEXT, activity.getString(R.string.share_message));
            sendIntent.setType("text/plain");
            activity.startActivity(sendIntent);
            return true;
        }
        return false;
    }
}
