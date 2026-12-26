package com.cobweb.browser.engine

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import android.webkit.CookieManager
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

data class TabRuntime(
    val tabId: String,
    val webView: CobwebWebView,
    val client: BrowserWebViewClient,
    val chrome: BrowserChromeClient,
    val isPrivate: Boolean
)

/**
 * LRU pool of live WebViews. Only the active tab plus up to 2 warm tabs stay
 * resident; idle tabs are slept (thumbnail + scroll saved, WebView destroyed).
 * Private tabs never write thumbnails to disk.
 */
class WebViewPool(
    private val context: Context,
    private val shieldEngine: ShieldEngine,
    private val events: BrowserEvents,
    private val privateSessionManager: PrivateSessionManager
) {
    private val offlineDir: File = File(context.filesDir, "offline").apply { mkdirs() }

    private val assetLoader = WebViewAssetLoader.Builder()
        .setDomain("appassets.androidplatform.net")
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .addPathHandler("/offline/", WebViewAssetLoader.InternalStoragePathHandler(context, offlineDir))
        .build()

    private val bridgeScript: String = runCatching {
        context.assets.open("js/page_bridge.js").bufferedReader().use { it.readText() }
    }.getOrDefault("")

    private val live = object : LinkedHashMap<String, TabRuntime>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TabRuntime>?): Boolean = false
    }

    private val maxWarm: Int = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        if (am.isLowRamDevice) 1 else 2
    }.getOrDefault(2)

    var pullToRefreshEnabled: Boolean = true

    val liveCount: Int get() = live.size

    fun get(tabId: String): TabRuntime? = live[tabId]

    fun liveTabIds(): Set<String> = live.keys.toSet()

    fun acquire(
        tab: TabEntity,
        site: SiteSettingsEntity,
        curtainCss: (String) -> String,
        isShieldEnabled: (String) -> Boolean,
        allowHttp: (String) -> Boolean,
        darkenPages: Boolean,
        blockThirdPartyCookies: Boolean
    ): TabRuntime {
        live[tab.id]?.let { existing ->
            configureSettings(existing.webView, tab, site, darkenPages, blockThirdPartyCookies)
            existing.client.applyCurtain(existing.webView)
            return existing
        }

        val webView = CobwebWebView(context.applicationContext).apply {
            onPullRefresh = { if (pullToRefreshEnabled) events.onPullRefresh(tab.id) }
            installPullToRefresh()
        }
        // Profile must be set before any page load.
        val isolatedProfile = tab.isPrivate && privateSessionManager.applyPrivateProfile(webView)
        configureSettings(webView, tab, site, darkenPages, blockThirdPartyCookies)
        if (tab.isPrivate && !isolatedProfile) privateSessionManager.configure(webView)

        val client = BrowserWebViewClient(
            tabId = tab.id,
            shieldEngine = shieldEngine,
            events = events,
            isShieldEnabled = isShieldEnabled,
            curtainCss = curtainCss,
            bridgeScript = bridgeScript,
            allowHttp = allowHttp,
            initialScrollY = tab.scrollY,
            assetLoader = assetLoader
        )
        val chrome = BrowserChromeClient(context, tab.id, events)
        webView.webViewClient = client
        webView.webChromeClient = chrome
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            events.onDownload(url, userAgent, contentDisposition, mimeType)
        }

        runCatching {
            WebViewCompat.addWebMessageListener(webView, "cobwebCurtain", setOf("*")) { _, message, _, _, _ ->
                handleWebMessage(tab.id, message.data)
            }
        }

        val runtime = TabRuntime(tab.id, webView, client, chrome, tab.isPrivate)
        live[tab.id] = runtime
        client.applyCurtain(webView)
        return runtime
    }

    private fun handleWebMessage(tabId: String, raw: String?) {
        runCatching {
            val obj = JSONObject(raw ?: return@runCatching)
            when (obj.optString("type")) {
                "cobweb-curtain-candidate" -> {
                    val selector = CurtainManager.sanitizeSelector(obj.optString("selector")) ?: return@runCatching
                    events.onCurtainCandidate(tabId, selector, obj.optString("label"))
                }
                "cobweb-peek" -> {
                    val url = obj.optString("url")
                    if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                        events.onPeekLink(tabId, url, obj.optString("label"))
                    }
                }
                "cobweb-media" -> events.onMediaState(tabId, obj.optBoolean("playing"))
            }
        }
    }

    private fun configureSettings(
        webView: WebView,
        tab: TabEntity,
        site: SiteSettingsEntity,
        darkenPages: Boolean,
        blockThirdPartyCookies: Boolean
    ) {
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
            cacheMode = if (tab.isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = if (site.desktopMode) DESKTOP_USER_AGENT else WebSettings.getDefaultUserAgent(context)
        }
        runCatching {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !blockThirdPartyCookies && !tab.isPrivate)
        }
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        applyDarken(webView, darkenPages)
        if (tab.isPrivate) privateSessionManager.configure(webView)
    }

    fun applyDarken(webView: WebView, enabled: Boolean) {
        runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, enabled) }
    }

    fun applyThirdPartyCookies(webView: WebView, blockThirdPartyCookies: Boolean, isPrivate: Boolean) {
        runCatching {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !blockThirdPartyCookies && !isPrivate)
        }
    }

    /** Captures a compact JPEG snapshot for the tab switcher card (never for private tabs). */
    fun captureThumbnail(runtime: TabRuntime): String? = runCatching {
        if (runtime.isPrivate) return null
        val webView = runtime.webView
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
        val file = File(dir, "${runtime.tabId}.jpg")
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.JPEG, 70, it) }
        if (out != bitmap) out.recycle()
        bitmap.recycle()
        file.absolutePath
    }.getOrNull()

    /** Releases a WebView while keeping URL, title, scroll and snapshot in Room. */
    fun sleepTab(tabId: String): String? {
        val runtime = live.remove(tabId) ?: return null
        runCatching { events.onMediaState(tabId, false) }
        val thumb = captureThumbnail(runtime)
        destroyRuntime(runtime)
        return thumb
    }

    /** Releases a WebView without capturing any artifact (used for private tabs). */
    fun destroyTab(tabId: String) {
        val runtime = live.remove(tabId) ?: return
        runCatching { events.onMediaState(tabId, false) }
        destroyRuntime(runtime)
    }

    private fun destroyRuntime(runtime: TabRuntime) {
        runCatching {
            runtime.webView.stopLoading()
            runtime.webView.onPause()
            (runtime.webView.parent as? ViewGroup)?.removeView(runtime.webView)
            runtime.webView.removeAllViews()
            runtime.webView.destroy()
        }
    }

    fun destroyPrivateTabs() {
        live.entries.filter { it.value.isPrivate }.map { it.key }.forEach { destroyTab(it) }
    }

    /** Drops a WebView whose renderer crashed; the host re-attaches a fresh runtime. */
    fun dropCrashedTab(tabId: String) {
        val runtime = live.remove(tabId) ?: return
        runCatching { events.onMediaState(tabId, false) }
        runCatching {
            runtime.webView.stopLoading()
            (runtime.webView.parent as? ViewGroup)?.removeView(runtime.webView)
            runtime.webView.destroy()
        }
    }

    /** Routes OS permission results to ChromeClients waiting on camera/mic or location. */
    fun deliverWebPermissionResult(kind: String, results: Map<String, Boolean>) {
        live.values.forEach { runtime ->
            runCatching { runtime.chrome.onOsPermissionResult(kind, results) }
        }
    }

    /** Releases in-memory WebView caches when Android signals real memory pressure. */
    fun trimMemory(level: Int) {
        // TRIM_MEMORY_UI_HIDDEN is a lifecycle hint, not pressure; keep caches warm then.
        val pressured = level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            level == ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        if (pressured) {
            live.values.forEach { runtime ->
                runCatching { runtime.webView.clearCache(false) }
            }
        }
    }

    fun pauseMedia(tabId: String) {
        live[tabId]?.webView?.let { web ->
            runCatching { web.evaluateJavascript("window.__cobwebPauseMedia && window.__cobwebPauseMedia();", null) }
        }
    }

    /** Evicts least-recently-used tabs beyond the warm cap, respecting keepAwake. */
    fun evictExcept(activeId: String, keepAwakeIds: Set<String>) {
        if (live.size <= maxWarm + 1) return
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
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Cobweb/1.1"
    }
}
