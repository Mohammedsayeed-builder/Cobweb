package com.cobweb.browser.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.core.content.ContextCompat

class BrowserChromeClient(
    private val context: Context,
    private val tabId: String,
    private val events: BrowserEvents
) : WebChromeClient() {
    private var customViewCallback: CustomViewCallback? = null

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        events.onProgress(tabId, newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        if (!title.isNullOrBlank()) events.onTitle(tabId, title)
    }

    override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
        if (icon != null) events.onFavicon(tabId, icon)
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view == null) {
            onHideCustomView()
            return
        }
        runCatching { customViewCallback?.onCustomViewHidden() }
        customViewCallback = callback
        events.onFullscreenView(view)
    }

    override fun onHideCustomView() {
        customViewCallback = null
        events.onFullscreenView(null)
    }

    /** Asks WebView to leave fullscreen and clears the native overlay. */
    fun exitFullscreen() {
        val callback = customViewCallback
        customViewCallback = null
        runCatching { callback?.onCustomViewHidden() }
        events.onFullscreenView(null)
    }

    override fun onShowFileChooser(
        webView: WebView?,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?
    ): Boolean {
        events.onFileChooser(filePathCallback)
        return true
    }

    override fun onPermissionRequest(request: PermissionRequest) {
        val granted = request.resources.filter { resource ->
            val osPermission = when (resource) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                else -> null
            }
            osPermission != null && ContextCompat.checkSelfPermission(context, osPermission) == PackageManager.PERMISSION_GRANTED
        }
        if (granted.isNotEmpty()) request.grant(granted.toTypedArray()) else request.deny()
    }

    override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        callback?.invoke(origin ?: "", allowed, false)
    }
}
