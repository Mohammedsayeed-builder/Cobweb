package com.cobweb.browser

import com.cobweb.browser.curtain.CurtainManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurtainManagerTest {
    @Test fun acceptsSafeSelectors() {
        assertEquals("#cookie-banner", CurtainManager.sanitizeSelector(" #cookie-banner "))
        assertEquals("div.content > p:nth-of-type(2)", CurtainManager.sanitizeSelector("div.content > p:nth-of-type(2)"))
    }

    @Test fun rejectsInjectionAttempts() {
        assertNull(CurtainManager.sanitizeSelector("</style><script>alert(1)</script>"))
        assertNull(CurtainManager.sanitizeSelector("body { display: none }"))
        assertNull(CurtainManager.sanitizeSelector("div; color: red"))
        assertNull(CurtainManager.sanitizeSelector(""))
    }

    @Test fun escapesJavaScriptAndBuildsCss() {
        assertEquals("\\u003c/script\\u003e", CurtainManager.escapeJs("</script>"))
        val css = CurtainManager.buildCss(listOf("#ad", "bad</style>", ".banner"))
        assertTrue(css.contains("#ad { display: none !important; }"))
        assertFalse(css.contains("</style>"))
        val script = CurtainManager.documentStartScript(css)
        assertTrue(script.contains("__cobweb_curtain_style"))
        assertFalse(script.contains("</script>"))
    }
}
