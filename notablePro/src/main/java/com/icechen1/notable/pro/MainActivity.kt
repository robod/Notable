package com.icechen1.notable.pro

import android.content.Intent
import android.view.View

import com.icechen1.notable.library.PreferencesActivity

class MainActivity : com.icechen1.notable.library.MainActivity() {
    override fun menuBtn(v: View) {
        // launch prefs
        val gopref = Intent(this, PreferencesActivity::class.java)
        gopref.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(gopref)
    }
}
