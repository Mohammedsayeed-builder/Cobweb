package com.cobweb.browser.search

import java.net.URI
import java.net.URLEncoder

sealed interface InputTarget {
    data class Web(val url: String) : InputTarget
    data class Search(val query: String, val engineTemplate: String) : InputTarget
}

object SearchEngines {
    const val DUCKDUCKGO = "duckduckgo"
    const val GOOGLE = "google"
    const val BRAVE = "brave"
    const val BING = "bing"
    const val KAGI = "kagi"
    const val CUSTOM = "custom"

    val entries = listOf(
        "DuckDuckGo" to DUCKDUCKGO,
        "Google" to GOOGLE,
        "Brave Search" to BRAVE,
        "Bing" to BING,
        "Kagi" to KAGI,
        "Custom" to CUSTOM
    )

    fun label(key: String): String = entries.firstOrNull { it.second == key }?.first ?: "DuckDuckGo"

    /** Compact glyph for the omnibox engine badge. */
    fun badge(key: String): String = when (key) {
        GOOGLE -> "G"
        BRAVE -> "Br"
        BING -> "Bi"
        KAGI -> "K"
        CUSTOM -> "/"
        else -> "D"
    }

    fun template(key: String, custom: String = ""): String = when (key) {
        GOOGLE -> "https://www.google.com/search?q=%s"
        BRAVE -> "https://search.brave.com/search?q=%s"
        BING -> "https://www.bing.com/search?q=%s"
        KAGI -> "https://kagi.com/search?q=%s"
        CUSTOM -> if (custom.contains("%s") && custom.startsWith("https://")) custom
        else "https://duckduckgo.com/?q=%s"
        else -> "https://duckduckgo.com/?q=%s"
    }

    fun suggestEndpoint(key: String, custom: String = ""): String? = when (key) {
        DUCKDUCKGO -> "https://duckduckgo.com/ac/?q=%s&type=list"
        GOOGLE -> "https://suggestqueries.google.com/complete/search?client=firefox&q=%s"
        BRAVE -> "https://search.brave.com/api/suggest?q=%s"
        BING -> "https://api.bing.com/osjson.aspx?query=%s"
        CUSTOM -> custom.takeIf { it.startsWith("https://") && it.contains("%s") }
        else -> null
    }
}

/**
 * Decides whether the omnibox input is a web address or a search query,
 * and upgrades bare hostnames to HTTPS first.
 */
object UrlClassifier {
    private val HOST_REGEX = Regex(
        "^(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+" +
            "[a-zA-Z]{2,63}(?::\\d{1,5})?(?:[/?#].*)?$"
    )
    private val IPV4_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}(?::\\d{1,5})?(?:[/?#].*)?$")
    private val UNSAFE_SCHEMES = setOf("javascript", "data", "file", "content", "vbscript", "blob", "about")

    fun normalizeHost(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val host = raw.trim().lowercase().trimEnd('.')
        return host.removePrefix("www.")
    }

    fun displayDomain(url: String): String {
        if (!isHttpUrl(url)) return ""
        return runCatching {
            URI(url).host?.let { normalizeHost(it) } ?: ""
        }.getOrDefault("")
    }

    fun isHttpUrl(text: String): Boolean =
        text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)

    fun isSafeExternalScheme(scheme: String): Boolean =
        scheme.lowercase() in setOf("tel", "mailto", "sms", "geo", "market", "intent")

    fun unsafeScheme(text: String): String? {
        val colon = text.indexOf(':')
        if (colon <= 0) return null
        val candidate = text.substring(0, colon).lowercase()
        return candidate.takeIf { it in UNSAFE_SCHEMES }
    }

    fun upgradeToHttps(url: String): String =
        if (url.startsWith("http://", ignoreCase = true)) "https://" + url.substring(7) else url

    /** Normalizes a typed address by adding https:// when no scheme is present. */
    fun normalizeUrl(input: String, httpsFirst: Boolean = true): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || unsafeScheme(trimmed) != null) return null
        val withScheme = if (isHttpUrl(trimmed)) trimmed else "https://$trimmed"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        if (host.isBlank() || host.any { it.isWhitespace() }) return null
        val isLocal = host.equals("localhost", ignoreCase = true) || IPV4_REGEX.matches(host)
        val validHost = isLocal || HOST_REGEX.matches(host + (uri.port.takeIf { it != -1 }?.let { ":$it" } ?: ""))
        if (!validHost) return null
        return if (httpsFirst) upgradeToHttps(withScheme) else withScheme
    }

    fun looksLikeUrl(input: String): Boolean = normalizeUrl(input) != null

    fun searchUrl(query: String, template: String): String =
        template.replace("%s", URLEncoder.encode(query.trim(), "UTF-8"), ignoreCase = true)

    fun classify(input: String, engineKey: String, customTemplate: String = "", httpsFirst: Boolean = true): InputTarget {
        val trimmed = input.trim()
        val template = SearchEngines.template(engineKey, customTemplate)
        val url = normalizeUrl(trimmed, httpsFirst)
        return if (url != null) InputTarget.Web(url) else InputTarget.Search(trimmed, template)
    }
}
