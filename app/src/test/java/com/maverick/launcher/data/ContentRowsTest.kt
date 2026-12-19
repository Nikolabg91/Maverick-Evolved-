package com.maverick.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** `content query` output (other apps' Watch Next / channels, read via ADB). */
class ContentRowsTest {
    @Test
    fun parsesRowsWithCommasAndNulls() {
        val out = """
            Row: 0 _id=5, title=Hello, world, description=NULL, poster_art_uri=https://x/y.jpg?a=1&b=2
            Row: 1 _id=6, title=Second, description=Plain
            No result found.
        """.trimIndent()
        val rows = LocalAdb.parseContentRows(out)
        assertEquals(2, rows.size)
        assertEquals("5", rows[0]["_id"])
        assertEquals("Hello, world", rows[0]["title"])
        assertEquals(null, rows[0]["description"])
        assertEquals("https://x/y.jpg?a=1&b=2", rows[0]["poster_art_uri"])
        assertEquals("Plain", rows[1]["description"])
    }

    @Test
    fun noRows() {
        assertEquals(emptyList<Map<String, String?>>(), LocalAdb.parseContentRows("No result found."))
    }

    @org.junit.Test
    fun catalogTextWithoutHtmlMarks() {
        org.junit.Assert.assertEquals("Ana' Doe & Co", plainText("Ana&apos; Doe &amp; Co"))
    }
}
