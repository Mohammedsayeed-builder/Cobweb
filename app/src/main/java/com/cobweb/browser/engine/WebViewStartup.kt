package com.cobweb.browser.engine

import android.content.Context
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewStartUpConfig
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Kicks off Chromium/WebView startup on a background thread during Application.onCreate
 * so the first tab does not pay the full cost on the UI thread.
 */
object WebViewStartup {
    private val executor: Executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "cobweb-webview-startup").apply { isDaemon = true }
    }

    /** Wrapped executor: startup failures are swallowed so browsing stays unaffected. */
    private val guardedExecutor = Executor { runnable ->
        executor.execute { runCatching { runnable.run() } }
    }

    @Suppress("UnsafeOptInUsageError")
    fun warmUp(context: Context) {
        val app = context.applicationContext
        runCatching {
            guardedExecutor.execute {
                runCatching {
                    if (!WebViewFeature.isStartupFeatureSupported(
                            app,
                            WebViewFeature.STARTUP_FEATURE_SET_DATA_DIRECTORY_SUFFIX
                        )
                    ) {
                        return@runCatching
                    }
                    val config = WebViewStartUpConfig.Builder(guardedExecutor)
                        // Run startup work off the UI thread only; never block Application.onCreate.
                        .setShouldRunUiThreadStartUpTasks(false)
                        .build()
                    WebViewCompat.startUpWebView(app, config) { _ -> }
                }
            }
        }
    }
}
