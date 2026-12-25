package com.cobweb.browser.shield

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * User-initiated HTTPS refresh of the Shield blocklist. The validated result is
 * cached in internal storage and loaded in preference to the bundled assets on
 * next start. No background/unsolicited network requests are made.
 */
object ShieldBlocklistUpdater {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private const val MIN_DOMAINS = 10

    suspend fun fetchAndCache(context: Context, url: String): Result<Set<String>> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://", ignoreCase = true)) { "Filter list URL must use HTTPS" }
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "text/plain")
                useCaches = false
            }
            try {
                require(conn.responseCode in 200..299) { "Server returned HTTP ${conn.responseCode}" }
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val sb = StringBuilder()
                    val buf = CharArray(8192)
                    var total = 0
                    while (true) {
                        val n = reader.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_BYTES) { "Filter list is too large" }
                        sb.append(buf, 0, n)
                    }
                    sb.toString()
                }
                val domains = ShieldEngine.parseBlocklist(text)
                require(domains.size >= MIN_DOMAINS) { "Filter list contained too few valid domains" }
                val file = ShieldEngine.cachedFile(context)
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(domains.sorted().joinToString("\n"))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
                domains
            } finally {
                conn.disconnect()
            }
        }
    }
}
