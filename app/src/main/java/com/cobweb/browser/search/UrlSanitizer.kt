package com.cobweb.browser.search

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Strips cross-site tracking parameters and unwraps common redirect links
 * before navigation. Pure Kotlin so it is fully unit-testable.
 */
object UrlSanitizer {
    private val TRACKING_KEYS = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "gclsrc",
        "mc_cid", "mc_eid", "igshid", "yclid", "twclid", "ttclid", "li_fat_id",
        "_hsenc", "_hsmi", "hsctatracking", "vero_id", "vero_conv", "oly_enc_id",
        "oly_anon_id", "s_cid", "spm", "scm", "mkt_tok", "trk_contact",
        "trk_msg", "trk_module", "trk_sid", "__hssc", "__hstc", "__hsfp"
    )

    fun isTrackingKey(key: String): Boolean {
        val k = key.lowercase()
        return k.startsWith("utm_") || k in TRACKING_KEYS
    }

    /** Returns a cleaned, non-tracking URL. Never throws; returns input on failure. */
    fun sanitize(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return raw
        return runCatching {
            var current = trimmed
            repeat(4) {
                val unwrapped = unwrapRedirect(current) ?: return@repeat
                if (unwrapped == current) return@repeat
                current = unwrapped
            }
            stripTracking(current)
        }.getOrDefault(raw)
    }

    /** Unwraps known `?url=`, `?q=`, `?u=`, `?uddg=` redirector links once. */
    fun unwrapRedirect(url: String): String? = runCatching {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = (uri.host ?: return null).lowercase().removePrefix("www.")
        val path = uri.path.orEmpty()
        val param = when {
            host.endsWith("google.com") && path == "/url" -> "q"
            (host == "l.facebook.com" || host == "lm.facebook.com") && path == "/l.php" -> "u"
            host.endsWith("duckduckgo.com") && path.startsWith("/l/") -> "uddg"
            host.endsWith("youtube.com") && path == "/redirect" -> "q"
            host == "out.reddit.com" -> "url"
            host.endsWith("linkedin.com") && path.startsWith("/redir/") -> "url"
            host.endsWith("bing.com") && path.startsWith("/ck/") -> "u"
            else -> null
        } ?: return null
        val target = queryParams(uri.rawQuery).firstOrNull { it.first.equals(param, true) }?.second
            ?.let { URLDecoder.decode(it, "UTF-8") }
            ?: return null
        if (target.startsWith("http://", true) || target.startsWith("https://", true)) target else null
    }.getOrNull()

    private fun stripTracking(url: String): String {
        val hashIdx = url.indexOf('#')
        val fragment = if (hashIdx >= 0) url.substring(hashIdx) else ""
        val withoutFragment = if (hashIdx >= 0) url.substring(0, hashIdx) else url
        val qIdx = withoutFragment.indexOf('?')
        if (qIdx < 0) return url
        val base = withoutFragment.substring(0, qIdx)
        val rawQuery = withoutFragment.substring(qIdx + 1)
        if (rawQuery.isEmpty()) return base + fragment
        val kept = rawQuery.split('&').filter { pair ->
            if (pair.isEmpty()) return@filter false
            val rawKey = pair.substringBefore('=')
            val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
            !isTrackingKey(key)
        }
        val query = if (kept.isEmpty()) "" else "?" + kept.joinToString("&")
        return base + query + fragment
    }

    private fun queryParams(rawQuery: String?): List<Pair<String, String>> {
        if (rawQuery.isNullOrEmpty()) return emptyList()
        return rawQuery.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            pair.substring(0, idx) to pair.substring(idx + 1)
        }
    }

    /** Adds/ensures a search query string in a template. */
    fun encodeQuery(query: String): String = URLEncoder.encode(query.trim(), "UTF-8")
}
