package com.cobweb.browser

import android.app.Application
import android.os.StrictMode
import com.cobweb.browser.engine.WebViewStartup

class CobwebApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            // StrictMode is debug-only: catches accidental disk/network work on the main thread.
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectLeakedSqlLiteObjects()
                    .penaltyLog()
                    .build()
            )
        }
        WebViewStartup.warmUp(this)
    }
}
