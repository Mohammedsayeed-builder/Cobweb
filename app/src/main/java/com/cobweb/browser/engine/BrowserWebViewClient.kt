package com.cobweb.browser.engine

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.cobweb.browser.curtain.CurtainManager
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.search.UrlSanitizer
import com.cobweb.browser.shield.ShieldEngine
import java.io.ByteArrayInputStream
import java.net.URLEncoder

class BrowserWebViewClient(
    private val tabId: String,
    private val shieldEngine: ShieldEngine,
    private val events: BrowserEvents,
    private val isShieldEnabled: (String) -> Boolean,
    private val curtainCss: (String) -> String,
    private val bridgeScript: String = "",
    private val allowHttp: (String) -> Boolean = { false },
    private val initialScrollY: Int = 0,
    private val assetLoader: WebViewAssetLoader? = null
) : WebViewClient() {

    private var pendingScrollY = initialScrollY
    private var injectedScript: ScriptHandler? = null
    private val emptyResponse = WebResourceResponse(
        "text/plain", "utf-8", ByteArrayInputStream(ByteArray(0))
    )

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val host = request.url.host
        if (host == "appassets.androidplatform.net") {
            return assetLoader?.shouldInterceptRequest(request.url) ?: super.shouldInterceptRequest(view, request)
        }
        if (host == null || request.isForMainFrame) return super.shouldInterceptRequest(view, request)
        if (shieldEngine.shouldBlock(host, false, isShieldEnabled(UrlClassifier.normalizeHost(host)))) {
            events.onShieldBlocked(tabId, host)
            return emptyResponse
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val raw = request.url.toString()
        val scheme = request.url.scheme?.lowercase() ?: return false
        if (scheme == "http" || scheme == "https") {
            val sanitized = UrlSanitizer.sanitize(raw)
            if (sanitized != raw) {
                view.loadUrl(sanitized)
                return true
            }
            if (scheme == "http" && !allowHttp(UrlClassifier.normalizeHost(request.url.host))) {
                val upgraded = UrlClassifier.upgradeToHttps(sanitized)
                events.onHttpUpgraded(tabId, sanitized)
                view.loadUrl(upgraded)
                return true
            }
            return false
        }
        val uri = request.url
        val intent = when (scheme) {
            "tel" -> Intent(Intent.ACTION_DIAL, uri)
            "mailto" -> Intent(Intent.ACTION_SENDTO, uri)
            "sms" -> Intent(Intent.ACTION_SENDTO, uri)
            "geo" -> Intent(Intent.ACTION_VIEW, uri)
            "market" -> Intent(Intent.ACTION_VIEW, uri)
            "intent" -> runCatching { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) }.getOrNull()
            else -> null
        } ?: return true
        return try {
            events.onExternalIntent(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            true
        }
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (!url.isNullOrEmpty()) events.onPageStarted(tabId, url)
        applyCurtain(view)
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        applyCurtain(view)
        if (pendingScrollY > 0) {
            val y = pendingScrollY
            pendingScrollY = 0
            view.post { view.scrollTo(0, y) }
        }
        if (!url.isNullOrEmpty()) {
            events.onPageFinished(tabId, url, view.title)
        }
    }

    /** Re-registers the Curtain CSS + bridge script for this tab, applying it immediately. */
    fun applyCurtain(view: WebView) {
        val host = runCatching { view.url?.let { Uri.parse(it).host } }.getOrNull().orEmpty()
        val script = CurtainManager.documentStartScript(curtainCss(UrlClassifier.normalizeHost(host))) +
            if (bridgeScript.isNotBlank()) "\n" + bridgeScript else ""
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            injectedScript?.let { handler -> runCatching { handler.remove() } }
            runCatching {
                injectedScript = WebViewCompat.addDocumentStartJavaScript(view, script, setOf("*"))
            }
        }
        runCatching { view.evaluateJavascript(script, null) }
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        // App owns cleanup: release this dead WebView and attach a fresh one without killing the browser.
        runCatching { events.onRenderProcessGone(tabId) }
        return true
    }

    override fun onReceivedSslError(view: WebView, handler: android.webkit.SslErrorHandler, error: android.net.http.SslError) {
        // Never call handler.proceed(): show a native blocking interstitial instead.
        handler.cancel()
        runCatching { events.onSslError(tabId, Uri.parse(error.url).host ?: "") }
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        super.onReceivedError(view, request, error)
        if (request.isForMainFrame && error.errorCode != -1) {
            val handled = events.onMainFrameFailed(tabId, request.url.toString())
            if (!handled) {
                val encoded = URLEncoder.encode(request.url.toString(), "UTF-8")
                view.loadUrl("https://appassets.androidplatform.net/assets/error.html?url=$encoded")
            }
        }
    }
}
