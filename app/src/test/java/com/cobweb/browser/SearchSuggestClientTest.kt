package com.cobweb.browser

import com.cobweb.browser.search.SearchSuggestClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSuggestClientTest {
    @Test fun plainWordsAreSendable() {
        assertTrue(SearchSuggestClient.isSendable("weather in london"))
        assertTrue(SearchSuggestClient.isSendable("kotlin compose"))
        assertFalse(SearchSuggestClient.isSendable("   "))
    }

    @Test fun urlsPathsEmailsAndSecretsAreNeverSent() {
        assertFalse(SearchSuggestClient.isSendable("example.com"))
        assertFalse(SearchSuggestClient.isSendable("https://example.com"))
        assertFalse(SearchSuggestClient.isSendable("localhost:3000"))
        assertFalse(SearchSuggestClient.isSendable("mailto:me@example.com"))
        assertFalse(SearchSuggestClient.isSendable("/home/user/notes.txt"))
        assertFalse(SearchSuggestClient.isSendable("./secrets.env"))
        assertFalse(SearchSuggestClient.isSendable("contact me@example.com"))
        assertFalse(SearchSuggestClient.isSendable("Ab12Cd34Ef56Gh78"))
        assertFalse(SearchSuggestClient.isSendable("4111-1111-1111-1111"))
        assertFalse(SearchSuggestClient.isSendable("a".repeat(85)))
        assertFalse(SearchSuggestClient.isSendable("line1\nline2"))
    }

    @Test fun parsesOpenSearchJson() {
        assertEquals(listOf("duck", "duckling"), SearchSuggestClient.parseSuggestions("[\"du\",[\"duck\",\"duckling\"]]"))
        assertEquals(listOf("alpha"), SearchSuggestClient.parseSuggestions("[[\"alpha\"]]"))
        assertEquals(emptyList<String>(), SearchSuggestClient.parseSuggestions("garbage"))
    }

    @Test fun parsesBingOsjsonFormat() {
        val json = "[\"quiet browser\",[\"quiet browser android\",\"quiet browser app\"]]"
        assertEquals(listOf("quiet browser android", "quiet browser app"), SearchSuggestClient.parseSuggestions(json))
    }
}
