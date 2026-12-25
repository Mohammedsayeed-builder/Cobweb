package com.cobweb.browser.data.model

/** Normalizes user-entered folder paths, capped at 3 levels deep. */
object FolderPath {
    const val MAX_DEPTH = 3

    fun normalize(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('/')
            .map { part -> part.trim().filter { it != '<' && it != '>' && it != '\\' }.take(24) }
            .filter { it.isNotBlank() }
            .take(MAX_DEPTH)
        return parts.joinToString("/").ifBlank { null }
    }

    fun depth(folder: String?): Int = folder?.split('/')?.count { it.isNotBlank() } ?: 0
}
