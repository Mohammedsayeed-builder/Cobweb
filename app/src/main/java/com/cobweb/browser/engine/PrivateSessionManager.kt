package com.cobweb.browser.engine

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Best-effort private session isolation on Android System WebView.
 *
 * Android's classic WebView cookie store is process-wide, so when
 * `MULTI_PROFILE` is unavailable we use non-persistent WebSettings, disable
 * cache/form data, and wipe cookies + storage on private session exit.
 * `FLAG_SECURE` and the exclusion of history / suggestions are handled by the
 * Activity and ViewModel.
 */
class PrivateSessionManager(private val context: Context) {
    val supportsMultiProfile: Boolean
        get() = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)

    fun configure(webView: WebView) {
        webView.settings.apply {
            saveFormData = false
            savePassword = false
            cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            setAppCacheEnabled(false)
            domStorageEnabled = false
            databaseEnabled = false
            allowFileAccess = false
            allowContentAccess = false
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
    }

    suspend fun clearPrivateData() = withContext(Dispatchers.IO) {
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            WebViewDatabase.getInstance(context).clearFormData()
            WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
        }
    }

    fun applyPrivateProfileIfSupported(webView: WebView): Boolean {
        if (!supportsMultiProfile) return false
        // On WebView implementations with MULTI_PROFILE, prefer an ephemeral
        // ProfileStore profile via reflection so compilation stays compatible
        // with older androidx.webkit versions available on the device.
        return runCatching {
            val storeClass = Class.forName("androidx.webkit.ProfileStore")
            val getInstance = storeClass.getMethod("getInstance", Context::class.java)
            val store = getInstance.invoke(null, context) ?: return@runCatching false
            val createProfile = storeClass.getMethod("createProfile", String::class.java)
            val profile = createProfile.invoke(store, "cobweb_private") ?: return@runCatching false
            val ctor = WebView::class.java.getConstructor(
                Context::class.java,
                android.util.AttributeSet::class.java,
                Int::class.javaPrimitiveType,
                android.webkit.WebView.AssetLoader::class.java,
                profile.javaClass
            )
            val ephemeral = ctor.newInstance(context, null, 0, null, profile) as WebView
            webView.tag = ephemeral
            true
        }.getOrDefault(false)
    }
}
