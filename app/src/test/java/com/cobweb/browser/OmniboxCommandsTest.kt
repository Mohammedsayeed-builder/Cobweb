package com.cobweb.browser

import com.cobweb.browser.search.OmniboxAction
import com.cobweb.browser.search.OmniboxCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmniboxCommandsTest {
    @Test fun parsesEverySlashCommand() {
        listOf("private", "reader", "hide", "history", "bookmarks", "downloads", "settings", "clear").forEach { name ->
            assertEquals(OmniboxAction.Execute(name), OmniboxCommands.parse("/$name"))
            assertEquals(OmniboxAction.Execute(name), OmniboxCommands.parse("  /${name.uppercase()}  "))
        }
    }

    @Test fun reportsUnknownCommandsInsteadOfSearching() {
        assertEquals(OmniboxAction.Unknown("/nope"), OmniboxCommands.parse("/nope"))
        assertNull(OmniboxCommands.parse("plain search"))
        assertNull(OmniboxCommands.parse("https://example.com"))
    }

    @Test fun expandsSiteSearchShortcuts() {
        assertEquals(
            "https://www.youtube.com/results?search_query=quiet+android",
            (OmniboxCommands.parse("yt quiet android") as OmniboxAction.Navigate).url
        )
        assertEquals(
            "https://en.wikipedia.org/w/index.php?search=Compose",
            (OmniboxCommands.parse("w Compose") as OmniboxAction.Navigate).url
        )
        // Keyword without a query falls through to normal input.
        assertNull(OmniboxCommands.parse("yt   "))
        // Unknown keyword is not hijacked.
        assertNull(OmniboxCommands.parse("foo bar"))
    }

    @Test fun suggestsCommandsForSlashPrefix() {
        val all = OmniboxCommands.suggestions("/")
        assertEquals(OmniboxCommands.commands.size, all.size)
        assertTrue(all.all { it.kind == "command" })
        val filtered = OmniboxCommands.suggestions("/do")
        assertEquals(listOf("/downloads"), filtered.map { it.value })
        assertTrue(OmniboxCommands.suggestions("no slash").isEmpty())
        assertEquals("yt · w · g · ddg · gh", OmniboxCommands.shortcutHint())
    }
}
