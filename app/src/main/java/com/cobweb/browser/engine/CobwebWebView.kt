package com.cobweb.browser.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.webkit.WebView

/**
 * WebView subclass with conservative pull-to-refresh: only triggers when a
 * touch drag starts at the very top of the root document, so inner scrollers
 * and Canvas/touch-capturing apps are left alone. The listener never consumes
 * events; WebView scrolls normally.
 */
class CobwebWebView(context: Context) : WebView(context) {
    var onPullRefresh: (() -> Unit)? = null
    private var startY = 0f
    private var eligible = false
    private var triggered = false

    private val thresholdPx: Float
        get() = 72f * resources.displayMetrics.density

    @SuppressLint("ClickableViewAccessibility")
    fun installPullToRefresh() {
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.y
                    eligible = scrollY <= 0
                    triggered = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (scrollY > 0) eligible = false
                    if (eligible && !triggered) {
                        val dy = event.y - startY
                        if (dy > thresholdPx) {
                            triggered = true
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            onPullRefresh?.invoke()
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    eligible = false
                    startY = 0f
                }
            }
            false
        }
    }
}
