package com.cobweb.browser

import com.cobweb.browser.search.UrlSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSanitizerTest {
    @Test fun stripsTrackingParametersButKeepsFunctionalQuery() {
        assertEquals(
            "https://example.com/search?q=quiet&page=2#top",
            UrlSanitizer.sanitize("https://example.com/search?utm_source=x&q=quiet&gclid=abc&page=2&fbclid=z#top")
        )
        assertEquals("https://example.com/", UrlSanitizer.sanitize("https://example.com/?utm_medium=email&igshid=1"))
        assertEquals("https://example.com/page", UrlSanitizer.sanitize("https://example.com/page"))
    }

    @Test fun leavesNonHttpSchemesUntouched() {
        assertEquals("cobweb://newtab", UrlSanitizer.sanitize("cobweb://newtab"))
        assertEquals("javascript:alert(1)", UrlSanitizer.sanitize("javascript:alert(1)"))
        assertEquals("", UrlSanitizer.sanitize(""))
    }

    @Test fun unwrapsCommonRedirectors() {
        assertEquals(
            "https://example.com/article?utm_source=news",
            UrlSanitizer.unwrapRedirect("https://www.google.com/url?sa=t&q=https%3A%2F%2Fexample.com%2Farticle%3Futm_source%3Dnews")
        )
        assertEquals(
            "https://example.org/path",
            UrlSanitizer.unwrapRedirect("https://l.facebook.com/l.php?u=https%3A%2F%2Fexample.org%2Fpath&h=abc")
        )
        assertEquals(
            "https://example.net/",
            UrlSanitizer.unwrapRedirect("https://duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.net%2F")
        )
        assertEquals(
            "https://example.com/article",
            UrlSanitizer.sanitize("https://www.google.com/url?q=https%3A%2F%2Fexample.com%2Farticle")
        )
    }

    @Test fun ignoresUnsafeRedirectTargetsAndLoopsSafely() {
        assertEquals(null, UrlSanitizer.unwrapRedirect("https://www.google.com/url?q=javascript%3Aalert(1)"))
        assertEquals(null, UrlSanitizer.unwrapRedirect("https://example.com/?q=https%3A%2F%2Fother.com"))
        assertEquals("https://example.com/?q=1", UrlSanitizer.sanitize("https://example.com/?q=1"))
    }

    @Test fun trackingKeyDetectionIsCaseInsensitive() {
        assertTrue(UrlSanitizer.isTrackingKey("UTM_Campaign"))
        assertTrue(UrlSanitizer.isTrackingKey("gclid"))
        assertFalse(UrlSanitizer.isTrackingKey("q"))
        assertFalse(UrlSanitizer.isTrackingKey("utm"))
    }
}
