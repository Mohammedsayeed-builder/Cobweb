package com.cobweb.browser

import android.content.Context
import com.cobweb.browser.backup.LocalBackupManager
import com.cobweb.browser.data.db.CobwebDatabase
import com.cobweb.browser.data.prefs.PreferencesRepository
import com.cobweb.browser.engine.BrowserEvents
import com.cobweb.browser.engine.PrivateSessionManager
import com.cobweb.browser.engine.WebViewPool
import com.cobweb.browser.shield.ShieldEngine

/** Manual dependency container: small, transparent, no DI framework bloat. */
class AppContainer(private val context: Context) {
    val database: CobwebDatabase by lazy { CobwebDatabase.create(context) }
    val preferences: PreferencesRepository by lazy { PreferencesRepository(context) }
    val privateSessionManager: PrivateSessionManager by lazy { PrivateSessionManager(context) }

    @Volatile
    var shieldEngine: ShieldEngine = ShieldEngine(emptySet())
        private set

    @Volatile
    var webViewPool: WebViewPool? = null
        private set

    suspend fun initialize(events: BrowserEvents) {
        privateSessionManager.purgeOnStartup()
        shieldEngine = ShieldEngine.load(context.applicationContext)
        webViewPool = WebViewPool(
            context.applicationContext,
            shieldEngine,
            events,
            privateSessionManager
        )
    }

    fun syncFolderLabel(): String = LocalBackupManager.SYNC_FILE_NAME

    fun appContext(): Context = context.applicationContext
}
