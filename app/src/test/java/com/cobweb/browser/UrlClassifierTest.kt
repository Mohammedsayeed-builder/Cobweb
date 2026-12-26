package com.cobweb.browser

import com.cobweb.browser.search.InputTarget
import com.cobweb.browser.search.SearchEngines
import com.cobweb.browser.search.UrlClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlClassifierTest {
    @Test fun upgradesBareHostToHttps() {
        assertEquals("https://example.com", UrlClassifier.normalizeUrl("example.com"))
        assertEquals("https://example.com/path?q=1", UrlClassifier.normalizeUrl("https://example.com/path?q=1"))
        assertEquals("http://example.com", UrlClassifier.normalizeUrl("http://example.com", httpsFirst = false))
        assertEquals("https://example.com", UrlClassifier.normalizeUrl("http://example.com", httpsFirst = true))
    }

    @Test fun detectsSearchQueries() {
        val target = UrlClassifier.classify("quiet android browser", SearchEngines.DUCKDUCKGO)
        assertTrue(target is InputTarget.Search)
        assertEquals("https://duckduckgo.com/?q=quiet+android+browser", (target as InputTarget.Search).engineTemplate.replace("%s", "quiet+android+browser"))
        assertEquals("https://duckduckgo.com/?q=hello+world", UrlClassifier.searchUrl("hello world", SearchEngines.template(SearchEngines.DUCKDUCKGO)))
    }

    @Test fun supportsBingTemplateSuggestAndClassification() {
        assertEquals("https://www.bing.com/search?q=%s", SearchEngines.template(SearchEngines.BING))
        assertEquals("https://api.bing.com/osjson.aspx?query=%s", SearchEngines.suggestEndpoint(SearchEngines.BING))
        assertEquals("Bing", SearchEngines.label(SearchEngines.BING))
        assertEquals("Bi", SearchEngines.badge(SearchEngines.BING))
        assertTrue(SearchEngines.entries.any { it.second == SearchEngines.BING })
        val target = UrlClassifier.classify("cobweb browser", SearchEngines.BING)
        assertTrue(target is InputTarget.Search)
        assertEquals("cobweb browser", (target as InputTarget.Search).query)
        assertEquals(SearchEngines.template(SearchEngines.BING), target.engineTemplate)
        assertEquals("https://www.bing.com/search?q=cobweb+browser", UrlClassifier.searchUrl("cobweb browser", SearchEngines.template(SearchEngines.BING)))
    }

    @Test fun normalizesHostsAndDomains() {
        assertEquals("example.com", UrlClassifier.normalizeHost("WWW.Example.COM."))
        assertEquals("example.com", UrlClassifier.displayDomain("https://www.example.com/page"))
        assertEquals("", UrlClassifier.displayDomain("cobweb://newtab"))
    }

    @Test fun rejectsUnsafeSchemes() {
        assertEquals("javascript", UrlClassifier.unsafeScheme("javascript:alert(1)"))
        assertEquals("data", UrlClassifier.unsafeScheme("data:text/html,hi"))
        assertNull(UrlClassifier.normalizeUrl("javascript:alert(1)"))
        assertFalse(UrlClassifier.looksLikeUrl("my search terms"))
        assertTrue(UrlClassifier.looksLikeUrl("localhost:8080"))
        assertTrue(UrlClassifier.looksLikeUrl("127.0.0.1:3000"))
    }

    @Test fun externalSchemesAreAllowlisted() {
        assertTrue(UrlClassifier.isSafeExternalScheme("tel"))
        assertTrue(UrlClassifier.isSafeExternalScheme("mailto"))
        assertFalse(UrlClassifier.isSafeExternalScheme("javascript"))
    }
}
