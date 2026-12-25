package com.cobweb.browser.search

import com.cobweb.browser.data.model.OmniboxSuggestion

sealed interface OmniboxAction {
    data class Execute(val command: String) : OmniboxAction
    data class Navigate(val url: String) : OmniboxAction
    data class Unknown(val token: String) : OmniboxAction
}

/**
 * `/commands` and keyword site searches for the omnibox.
 * Example: `/private`, `/reader`, `yt quiet places`, `w android`.
 */
object OmniboxCommands {
    data class Command(val name: String, val hint: String) {
        val token: String get() = "/$name"
    }

    val commands = listOf(
        Command("private", "Open a new private tab"),
        Command("reader", "Reading mode"),
        Command("hide", "Hide an element (Curtain)"),
        Command("history", "Open history"),
        Command("bookmarks", "Open bookmarks"),
        Command("downloads", "Open downloads"),
        Command("settings", "Open settings"),
        Command("clear", "Clear history and private session")
    )

    private val shortcuts = mapOf(
        "yt" to "https://www.youtube.com/results?search_query=%s",
        "w" to "https://en.wikipedia.org/w/index.php?search=%s",
        "g" to "https://www.google.com/search?q=%s",
        "ddg" to "https://duckduckgo.com/?q=%s",
        "gh" to "https://github.com/search?q=%s"
    )

    private val shortcutNames = "yt · w · g · ddg · gh"

    fun parse(input: String): OmniboxAction? {
        val text = input.trim()
        if (text.startsWith("/")) {
            val token = text.substringBefore(' ').lowercase()
            val name = token.removePrefix("/")
            return if (commands.any { it.name == name }) OmniboxAction.Execute(name)
            else OmniboxAction.Unknown(token)
        }
        val space = text.indexOf(' ')
        if (space <= 0) return null
        val keyword = text.substring(0, space).lowercase()
        val query = text.substring(space + 1).trim()
        val template = shortcuts[keyword] ?: return null
        if (query.isEmpty()) return null
        return OmniboxAction.Navigate(UrlClassifier.searchUrl(query, template))
    }

    /** Command rows matching a `/`-prefixed query (all commands when just "/"). */
    fun suggestions(query: String): List<OmniboxSuggestion> {
        val text = query.trim().lowercase()
        if (!text.startsWith("/")) return emptyList()
        val name = text.removePrefix("/")
        return commands.filter { it.name.startsWith(name) }.map {
            OmniboxSuggestion(value = it.token, label = it.hint, kind = "command")
        }
    }

    fun shortcutHint(): String = shortcutNames
}
