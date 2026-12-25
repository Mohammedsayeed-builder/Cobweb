package com.cobweb.browser.engine

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Private session isolation on Android System WebView.
 *
 * When WebView supports `MULTI_PROFILE`, private tabs are attached to a
 * dedicated ephemeral profile with separate cookies and storage. On older
 * WebView versions we fall back to non-persistent WebSettings, no cache/form
 * data, and wipe cookies + storage on private session exit. Private tabs are
 * memory-only (never written to Room), and the private profile is purged on
 * startup, last private tab close, and app finish.
 */
class PrivateSessionManager(private val context: Context) {
    val supportsMultiProfile: Boolean
        get() = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)

    private val profileName = "cobweb_private"

    fun configure(webView: WebView) {
        webView.settings.apply {
            saveFormData = false
            savePassword = false
            cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            domStorageEnabled = false
            databaseEnabled = false
            allowFileAccess = false
            allowContentAccess = false
        }
        if (!supportsMultiProfile) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        }
    }

    /** Attaches the WebView to a dedicated ephemeral profile when supported. */
    fun applyPrivateProfile(webView: WebView): Boolean {
        if (!supportsMultiProfile) return false
        return runCatching {
            ProfileStore.getInstance().getOrCreateProfile(profileName)
            WebViewCompat.setProfile(webView, profileName)
            true
        }.getOrDefault(false)
    }

    suspend fun clearPrivateData() = withContext(Dispatchers.IO) {
        var clearedProfile = false
        if (supportsMultiProfile) {
            clearedProfile = runCatching {
                ProfileStore.getInstance().deleteProfile(profileName)
                true
            }.getOrDefault(false)
        }
        if (!supportsMultiProfile || !clearedProfile) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                WebViewDatabase.getInstance(context).clearFormData()
                WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
            }
        }
    }

    /** Crash-recovery / cold-start purge so no private artifacts survive process death. */
    suspend fun purgeOnStartup() {
        if (!supportsMultiProfile) {
            clearPrivateData()
        } else {
            withContext(Dispatchers.IO) {
                runCatching { ProfileStore.getInstance().deleteProfile(profileName) }
            }
        }
    }
}
