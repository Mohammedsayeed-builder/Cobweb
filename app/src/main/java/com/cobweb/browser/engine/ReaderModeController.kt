package com.cobweb.browser.engine

import android.webkit.WebView
import org.json.JSONObject
import java.io.IOException

data class Article(
    val title: String,
    val byline: String = "",
    val siteName: String = "",
    val excerpt: String = "",
    val content: String
)

/** Extracts a clean article using bundled Mozilla Readability.js (Apache 2.0). */
object ReaderModeController {
    private const val EXTRACT_JS = """
        (function(){
          try {
            if (typeof Readability === 'undefined') return null;
            var clone = document.cloneNode(true);
            var article = new Readability(clone).parse();
            if (!article || !article.content) return null;
            return JSON.stringify({
              title: article.title || document.title || '',
              byline: article.byline || '',
              siteName: article.siteName || '',
              excerpt: article.excerpt || '',
              content: article.content || ''
            });
          } catch (e) { return null; }
        })();
    """

    fun loadScript(webView: WebView, onReady: () -> Unit = {}) {
        runCatching {
            webView.context.assets.open("js/readability.js").use { stream ->
                val script = stream.bufferedReader().use { it.readText() }
                webView.evaluateJavascript(script) { onReady() }
            }
        }
    }

    fun extract(webView: WebView, onResult: (Article?) -> Unit) {
        webView.evaluateJavascript(EXTRACT_JS) { raw ->
            val article = parseArticle(raw)
            onResult(article)
        }
    }

    fun parseArticle(raw: String?): Article? {
        if (raw.isNullOrBlank() || raw == "null") return null
        val unquoted = runCatching {
            val json = JSONObject(raw)
            if (json.has("content")) return@runCatching raw
            // evaluateJavascript may hand back a JSON-encoded string.
            org.json.JSONTokener(raw).nextValue() as? String ?: raw
        }.getOrDefault(raw)
        return runCatching {
            val obj = JSONObject(unquoted)
            val content = obj.optString("content", "")
            if (content.isBlank()) return@runCatching null
            Article(
                title = obj.optString("title"),
                byline = obj.optString("byline"),
                siteName = obj.optString("siteName"),
                excerpt = obj.optString("excerpt"),
                content = content
            )
        }.getOrNull()
    }
}

class ReadabilityAssetException(message: String) : IOException(message)
