package com.cobweb.browser

import com.cobweb.browser.data.model.FolderPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderPathTest {
    @Test fun normalizesSeparatorsAndWhitespace() {
        assertEquals("Work", FolderPath.normalize("  Work  "))
        assertEquals("Work/Reading/News", FolderPath.normalize("Work / Reading / News"))
        assertEquals("A/B", FolderPath.normalize("/A//B/"))
        assertNull(FolderPath.normalize("   "))
        assertNull(FolderPath.normalize(null))
        assertNull(FolderPath.normalize("///"))
    }

    @Test fun capsDepthAtThreeAndSanitizesSegments() {
        assertEquals("One/Two/Three", FolderPath.normalize("One/Two/Three/Four/Five"))
        assertEquals("abc", FolderPath.normalize("<abc>"))
        assertEquals("ab", FolderPath.normalize("a\\b"))
        assertEquals(3, FolderPath.depth(FolderPath.normalize("One/Two/Three/Four")))
        assertEquals(4, FolderPath.depth("One/Two/Three/Four"))
        assertEquals(0, FolderPath.depth(null))
        assertEquals("x".repeat(24), FolderPath.normalize("x".repeat(80)))
    }
}
