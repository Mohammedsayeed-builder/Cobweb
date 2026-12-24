package com.cobweb.browser.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Environment
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import com.cobweb.browser.curtain.CurtainManager
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.shield.ShieldEngine
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.LinkedHashMap

data class TabRuntime(val tabId: String, val webView: WebView, val client: BrowserWebViewClient)

/**
 * LRU pool of live WebViews. Only the active tab plus up to 2 warm tabs stay
 * resident; idle tabs are slept (thumbnail + scroll saved, WebView destroyed).
 */
class WebViewPool(
    private val context: Context,
    private val shieldEngine: ShieldEngine,
    private val events: BrowserEvents,
    private val privateSessionManager: PrivateSessionManager
) {
    private val assetLoader = WebViewAssetLoader.Builder()
        .setDomain("appassets.androidplatform.net")
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    private val live = object : LinkedHashMap<String, TabRuntime>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TabRuntime>?): Boolean = false
    }

    private val maxWarm: Int = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        if (am.isLowRamDevice) 1 else 2
    }.getOrDefault(2)

    val liveCount: Int get() = live.size

    fun get(tabId: String): TabRuntime? = live[tabId]

    fun acquire(
        tab: TabEntity,
        site: SiteSettingsEntity,
        curtainCss: String,
        allowHttp: () -> Boolean,
        darkenPages: Boolean
    ): TabRuntime {
        live[tab.id]?.let { existing ->
            configureSettings(existing.webView, tab, site, darkenPages)
            existing.client.applyCurtain(existing.webView)
            return existing
        }

        val webView = WebView(context.applicationContext)
        // Profile must be set before any page load.
        val isolatedProfile = tab.isPrivate && privateSessionManager.applyPrivateProfile(webView)
        configureSettings(webView, tab, site, darkenPages)
        if (tab.isPrivate && !isolatedProfile) privateSessionManager.configure(webView)

        val client = BrowserWebViewClient(
            tabId = tab.id,
            shieldEngine = shieldEngine,
            events = events,
            isShieldEnabled = { site.shieldEnabled },
            curtainCss = { curtainCss },
            allowHttp = allowHttp,
            initialScrollY = tab.scrollY,
            assetLoader = assetLoader
        )
        webView.webViewClient = client
        webView.webChromeClient = BrowserChromeClient(context, tab.id, events)
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            events.onDownload(url, userAgent, contentDisposition, mimeType)
        }

        runCatching {
            WebViewCompat.addWebMessageListener(
                webView,
                "cobwebCurtain",
                setOf("*")
            ) { _, message, _, _, _ ->
                runCatching {
                    val obj = JSONObject(message.data)
                    if (obj.optString("type") == "cobweb-curtain-candidate") {
                        val selector = CurtainManager.sanitizeSelector(obj.optString("selector")) ?: return@addWebMessageListener
                        events.onCurtainCandidate(tab.id, selector, obj.optString("label"))
                    }
                }
            }
        }

        val runtime = TabRuntime(tab.id, webView, client)
        live[tab.id] = runtime
        client.applyCurtain(webView)
        return runtime
    }

    private fun configureSettings(webView: WebView, tab: TabEntity, site: SiteSettingsEntity, darkenPages: Boolean) {
        webView.settings.apply {
            javaScriptEnabled = site.jsEnabled
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            domStorageEnabled = !tab.isPrivate
            databaseEnabled = !tab.isPrivate
            saveFormData = !tab.isPrivate
            useWideViewPort = site.desktopMode
            loadWithOverviewMode = site.desktopMode
            setSupportZoom(true)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = site.zoomPercent.coerceIn(50, 200)
            javaScriptEnabled = site.jsEnabled
            cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = if (site.desktopMode) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(context)
        }
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        if (darkenPages) {
            runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, true) }
        }
    }

    /** Captures a compact JPEG snapshot for the tab switcher card. */
    fun captureThumbnail(webView: WebView, tabId: String): String? = runCatching {
        val bitmap = Bitmap.createBitmap(
            webView.width.coerceAtLeast(1),
            webView.height.coerceAtLeast(1),
            Bitmap.Config.RGB_565
        )
        val canvas = Canvas(bitmap)
        webView.draw(canvas)
        val scale = (540f / bitmap.width.toFloat()).coerceAtMost(1f)
        val out = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
        val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val file = File(dir, "$tabId.jpg")
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.JPEG, 70, it) }
        if (out != bitmap) out.recycle()
        bitmap.recycle()
        file.absolutePath
    }.getOrNull()

    /** Releases a WebView while keeping URL, title, scroll and snapshot in Room. */
    fun sleepTab(tabId: String): String? {
        val runtime = live.remove(tabId) ?: return null
        val thumb = captureThumbnail(runtime.webView, tabId)
        runCatching {
            runtime.webView.stopLoading()
            runtime.webView.onPause()
            (runtime.webView.parent as? ViewGroup)?.removeView(runtime.webView)
            runtime.webView.removeAllViews()
            runtime.webView.destroy()
        }
        return thumb
    }

    /** Evicts least-recently-used tabs beyond the warm cap, respecting keepAwake. */
    fun evictExcept(activeId: String, keepAwakeIds: Set<String>) {
        if (live.size <= maxWarm + 1) return
        // Snapshot keys first (iteration order is LRU) to avoid structural-modification issues.
        val candidates = live.keys.filter { it != activeId && it !in keepAwakeIds }
        for (id in candidates) {
            if (live.size <= maxWarm + 1) break
            sleepTab(id)
        }
    }

    fun pauseAll() = live.values.forEach { runCatching { it.webView.onPause() } }
    fun resumeAll() = live.values.forEach { runCatching { it.webView.onResume() } }

    fun destroyAll() {
        live.keys.toList().forEach { sleepTab(it) }
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Cobweb/1.0"
    }
}
