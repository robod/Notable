package com.icechen1.notable.library

import androidx.multidex.MultiDexApplication

class NotableApplication : MultiDexApplication() {

    override fun onCreate() {
        //   ACRA.init(this);
        super.onCreate()
    }
}
