package com.cobweb.browser.shield

import android.content.Context
import java.io.File
import java.util.Collections

/**
 * Lock-free, O(labels) host-suffix ad & tracker blocker.
 * Blocked domains can be hot-swapped after a user-triggered filter refresh.
 */
class ShieldEngine(blockedDomains: Set<String> = emptySet()) {
    @Volatile
    private var domains: Set<String> = Collections.unmodifiableSet(blockedDomains)

    val size: Int get() = domains.size

    fun updateDomains(newDomains: Set<String>) {
        domains = Collections.unmodifiableSet(newDomains)
    }

    fun snapshot(): Set<String> = domains

    companion object {
        const val CACHE_RELATIVE_PATH = "shield/blocklist.txt"

        suspend fun load(context: Context): ShieldEngine {
            val cached = cachedFile(context)
            val fromCache = runCatching {
                if (cached.isFile && cached.length() in 1..(8 * 1024 * 1024)) parseBlocklist(cached.readText())
                else emptySet()
            }.getOrDefault(emptySet())
            val lines = if (fromCache.isNotEmpty()) fromCache else runCatching {
                context.assets.open("shield/blocklist_domains.txt").bufferedReader().use { it.readText() }.let(::parseBlocklist)
            }.getOrDefault(emptySet())
            return ShieldEngine(lines)
        }

        fun cachedFile(context: Context): File = File(context.filesDir, CACHE_RELATIVE_PATH)

        /** Parses a newline-delimited blocklist, ignoring comments and invalid entries. */
        fun parseBlocklist(text: String): Set<String> {
            val domainRegex = Regex("^(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")
            return text.lineSequence()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("!") }
                .map { it.removePrefix("||").trimEnd('^', '/') }
                .filter { domainRegex.matches(it) && !it.all { ch -> ch.isDigit() || ch == '.' } }
                .toSet()
        }

        /** Walk dot-separated suffixes; single-label hosts match exactly only. */
        fun matches(host: String, blocked: Set<String>): Boolean {
            val clean = host.lowercase().trim().trimEnd('.').removePrefix("www.")
            if (clean.isEmpty()) return false
            if (blocked.contains(clean)) return true
            var dot = clean.indexOf('.')
            while (dot != -1) {
                val suffix = clean.substring(dot + 1)
                if (suffix.contains('.') && blocked.contains(suffix)) return true
                dot = clean.indexOf('.', dot + 1)
            }
            return false
        }
    }

    fun isBlocked(host: String): Boolean = matches(host, domains)

    /**
     * Decides whether a subresource request should be stopped.
     * Never blocks the main document, and respects per-site Shield toggles.
     */
    fun shouldBlock(requestHost: String?, isMainFrame: Boolean, siteShieldEnabled: Boolean): Boolean {
        if (isMainFrame || !siteShieldEnabled || requestHost.isNullOrBlank()) return false
        return isBlocked(requestHost)
    }
}
