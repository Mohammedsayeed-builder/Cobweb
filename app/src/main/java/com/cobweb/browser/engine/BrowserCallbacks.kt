package com.cobweb.browser.engine

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback

/** Native-facing events raised by WebView clients and injected scripts. */
interface BrowserEvents {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String?)
    fun onProgress(tabId: String, progress: Int)
    fun onTitle(tabId: String, title: String)
    fun onFavicon(tabId: String, bitmap: Bitmap)
    fun onShieldBlocked(tabId: String, host: String)
    fun onSslError(tabId: String, host: String)
    fun onExternalIntent(intent: Intent)
    fun onFileChooser(request: ValueCallback<Array<Uri>>?)
    fun onFullscreenView(view: View?)
    fun onFindResults(active: Int, total: Int)
    fun onCurtainCandidate(tabId: String, selector: String, label: String)
    fun onPeekLink(tabId: String, url: String, label: String)
    fun onMediaState(tabId: String, playing: Boolean)
    fun onHttpUpgraded(tabId: String, httpUrl: String)
    /** @return true when the host handled the failure (e.g. HTTP fallback prompt). */
    fun onMainFrameFailed(tabId: String, failedUrl: String): Boolean
    fun onPullRefresh(tabId: String)
    fun onScrollChanged(scrollY: Int, scrollingDown: Boolean)
    fun onDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?)
}
