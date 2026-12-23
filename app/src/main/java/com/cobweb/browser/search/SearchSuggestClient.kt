package com.cobweb.browser.search

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Opt-in search engine suggestions (off by default, never used in private tabs).
 * Sensitive-input filter adapted from driceroland/Search `EngineSuggest.swift` (MIT).
 */
object SearchSuggestClient {
    const val MAX_LENGTH = 80
    const val MAX_RESULTS = 6

    /** Returns false for anything that resembles an address, path, email or secret key. */
    fun isSendable(typed: String): Boolean {
        val text = typed.trim()
        if (text.isEmpty() || text.length > MAX_LENGTH) return false
        if (text.any { it == '\n' || it == '\r' }) return false
        if (UrlClassifier.looksLikeUrl(text)) return false

        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val first = tokens.firstOrNull() ?: return false
        val colon = first.indexOf(':')
        if (colon > 0 && first.substring(0, colon).all { it.isLetterOrDigit() || it in "+.-" } && colon < first.length - 1) {
            return false
        }
        if (first.startsWith("/") || first.startsWith("~") || first.startsWith("./") || first.startsWith("../") || text.contains("\\")) {
            return false
        }
        for (token in tokens) {
            if (tokens.size == 1 && (token.contains('.') || token.contains('/'))) return false
            if (token.contains('@') && token.contains('.')) return false
            if (secretLike(token)) return false
        }
        return true
    }

    fun secretLike(token: String): Boolean {
        val letters = token.any { it.isLetter() }
        val digits = token.any { it.isDigit() }
        if (token.length >= 12 && letters && digits) return true
        if (token.length >= 9 && digits && token.all { it.isDigit() || it == '-' }) return true
        if (token.length >= 24 && token.all { it.isASCIILetterOrDigit() || it in "+/=_-" }) return true
        return false
    }

    private fun Char.isASCIILetterOrDigit(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    /** Minimal parser for OpenSearch JSON: ["query", ["a", "b"]] or [["a", "b"]]. */
    fun parseSuggestions(json: String): List<String> {
        val arrays = Regex("\\[(?:[^\\[\\]]*)\\]").findAll(json).map { it.value }.toList()
        val last = arrays.lastOrNull() ?: return emptyList()
        val items = Regex("\"((?:\\\\.|[^\"\\\\])*)\"").findAll(last)
            .map { it.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\") }
            .toList()
        return items.take(MAX_RESULTS)
    }

    suspend fun suggest(query: String, endpointTemplate: String): List<String> = withContext(Dispatchers.IO) {
        if (!isSendable(query)) return@withContext emptyList()
        val endpoint = endpointTemplate.replace("%s", URLEncoder.encode(query, "UTF-8"), ignoreCase = true)
        runCatching {
            val conn = URL(endpoint).openConnection() as HttpURLConnection
            conn.connectTimeout = 1200
            conn.readTimeout = 800
            conn.setRequestProperty("Accept", "application/json")
            conn.useCaches = false
            conn.inputStream.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            }.let(::parseSuggestions)
        }.getOrDefault(emptyList())
    }
}
