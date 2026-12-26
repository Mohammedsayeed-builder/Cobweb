package com.cobweb.browser

import android.content.Context
import com.cobweb.browser.backup.LocalBackupManager
import com.cobweb.browser.data.db.CobwebDatabase
import com.cobweb.browser.data.prefs.PreferencesRepository
import com.cobweb.browser.engine.BrowserEvents
import com.cobweb.browser.engine.PrivateSessionManager
import com.cobweb.browser.engine.WebViewPool
import com.cobweb.browser.shield.ShieldEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    suspend fun initialize(events: BrowserEvents) = withContext(Dispatchers.IO) {
        // Disk reads (private purge, Shield cache, bridge asset) stay off the UI thread.
        privateSessionManager.purgeOnStartup()
        val loadedShield = ShieldEngine.load(context.applicationContext)
        val createdPool = WebViewPool(
            context.applicationContext,
            loadedShield,
            events,
            privateSessionManager
        )
        shieldEngine = loadedShield
        webViewPool = createdPool
    }

    fun syncFolderLabel(): String = LocalBackupManager.SYNC_FILE_NAME

    fun appContext(): Context = context.applicationContext
}
