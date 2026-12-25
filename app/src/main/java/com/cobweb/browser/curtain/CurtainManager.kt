package com.cobweb.browser.curtain

/** Strict CSS selector validation & per-site stylesheet construction for Curtain. */
object CurtainManager {
    private val SAFE_SELECTOR = Regex("^[a-zA-Z0-9_#.\\[\\]=\"^$|>*~:(),\\s\\-]+$")
    private val FORBIDDEN = listOf("</", "<", "{", "}", ";", "\\", "/*", "*/", "url(", "expression(")
    private const val STYLE_ID = "__cobweb_curtain_style"
    private const val MAX_CUSTOM_CSS = 20_000

    /** Returns a validated selector, or null if it is unsafe to inject. */
    fun sanitizeSelector(raw: String): String? {
        val selector = raw.trim()
        if (selector.isEmpty() || selector.length > 500) return null
        if (!SAFE_SELECTOR.matches(selector)) return null
        if (FORBIDDEN.any { selector.contains(it, ignoreCase = true) }) return null
        // '>' is allowed as a CSS combinator but not inside unquoted HTML-like tokens.
        if (selector.contains('<')) return null
        return selector
    }

    /**
     * Cleans user CSS for the per-site stylesheet. Network-loading constructs
     * (@import, url()) and script-like constructs are removed.
     */
    fun sanitizeCustomCss(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var css = raw.take(MAX_CUSTOM_CSS)
        css = css.replace(Regex("(?is)@import\\s+[^;]*;?"), "")
        css = css.replace(Regex("(?is)url\\s*\\([^)]*\\)"), "none")
        css = css.replace(Regex("(?is)expression\\s*\\("), "(")
        css = css.replace(Regex("(?is)javascript\\s*:"), "")
        css = css.replace(Regex("(?is)</?\\s*(style|script)[^>]*>"), "")
        return css.trim()
    }

    fun buildCss(selectors: List<String>, customCss: String? = null): String {
        val hidden = selectors.mapNotNull(::sanitizeSelector)
            .joinToString("\n") { "$it { display: none !important; }" }
        val custom = sanitizeCustomCss(customCss)
        return listOf(hidden, custom).filter { it.isNotBlank() }.joinToString("\n")
    }

    /** Escapes a string for safe embedding inside a JavaScript double-quoted literal. */
    fun escapeJs(text: String): String = buildString {
        for (ch in text) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '<' -> append("\\u003c")
                '>' -> append("\\u003e")
                '&' -> append("\\u0026")
                else -> append(ch)
            }
        }
    }

    /**
     * Script injected via WebViewCompat.addDocumentStartJavaScript so hidden
     * elements never paint a single frame.
     */
    fun documentStartScript(css: String): String {
        return """
            (function(){
              try {
                var s = document.getElementById("$STYLE_ID");
                if (!s) { s = document.createElement("style"); s.id = "$STYLE_ID"; (document.head || document.documentElement).appendChild(s); }
                s.textContent = ${'"' + escapeJs(css) + '"'};
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
