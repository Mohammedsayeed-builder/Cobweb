package com.cobweb.browser.shield

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lock-free, O(labels) host-suffix ad & tracker blocker.
 * Loads its compact domain list off the main thread at startup and never blocks
 * main-frame navigation.
 */
class ShieldEngine(private val blockedDomains: Set<String> = emptySet()) {
    private val domains = Collections.unmodifiableSet(blockedDomains)
    private val blockedTotal = AtomicInteger(0)

    val size: Int get() = domains.size
    val totalBlocked: Int get() = blockedTotal.get()

    companion object {
        suspend fun load(context: Context): ShieldEngine = withContext(Dispatchers.Default) {
            val lines = runCatching {
                context.assets.open("shield/blocklist_domains.txt").bufferedReader().useLines { seq ->
                    seq.map { it.trim().lowercase() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .toSet()
                }
            }.getOrDefault(emptySet())
            ShieldEngine(lines)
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
        val blocked = isBlocked(requestHost)
        if (blocked) blockedTotal.incrementAndGet()
        return blocked
    }

    fun resetCounter() = blockedTotal.set(0)
}
