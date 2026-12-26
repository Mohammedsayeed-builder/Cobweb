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
    private var pendingMediaRequest: PermissionRequest? = null
    private var pendingMediaResources: List<String> = emptyList()
    private var pendingGeo: Pair<String, GeolocationPermissions.Callback>? = null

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
        val resources = WebPermissionPolicy.mediaResources(request.resources.toList())
        if (resources.isEmpty()) {
            // Unsupported resources (e.g. MIDI sysex) are always denied.
            request.deny()
            return
        }
        val missing = WebPermissionPolicy.osPermissionsFor(resources)
            .filter { !hasPermission(it) }
        if (missing.isEmpty()) {
            runCatching { request.grant(resources.toTypedArray()) }.onFailure { request.deny() }
            return
        }
        // Only one OS permission prompt at a time; replace any stale pending request.
        pendingMediaRequest?.let { runCatching { it.deny() } }
        pendingMediaRequest = request
        pendingMediaResources = resources
        events.onWebPermissionRequest(WebPermissionPolicy.KIND_MEDIA, missing.toTypedArray())
    }

    override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
        if (callback == null) return
        val originText = origin ?: ""
        if (hasPermission(WebPermissionPolicy.PERM_FINE_LOCATION) ||
            hasPermission(WebPermissionPolicy.PERM_COARSE_LOCATION)
        ) {
            callback.invoke(originText, true, false)
            return
        }
        pendingGeo?.let { runCatching { it.second.invoke(it.first, false, false) } }
        pendingGeo = originText to callback
        events.onWebPermissionRequest(
            WebPermissionPolicy.KIND_LOCATION,
            WebPermissionPolicy.locationPermissions().toTypedArray()
        )
    }

    /** Delivered from the Activity once the user answers the OS runtime permission dialog. */
    fun onOsPermissionResult(kind: String, results: Map<String, Boolean>) {
        when (kind) {
            WebPermissionPolicy.KIND_MEDIA -> {
                val request = pendingMediaRequest ?: return
                val resources = pendingMediaResources
                pendingMediaRequest = null
                pendingMediaResources = emptyList()
                val granted = WebPermissionPolicy.grantedResources(resources, results) { hasPermission(it) }
                if (granted.isNotEmpty()) {
                    runCatching { request.grant(granted.toTypedArray()) }.onFailure { request.deny() }
                } else {
                    request.deny()
                }
            }
            WebPermissionPolicy.KIND_LOCATION -> {
                val pending = pendingGeo ?: return
                pendingGeo = null
                val allowed = WebPermissionPolicy.locationAllowed(results) { hasPermission(it) }
                pending.second.invoke(pending.first, allowed, false)
            }
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
