package com.mangotini.plaintimer

import com.mangotini.plaintimer.domain.ChangelogParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChangelogTest {

    private fun repoChangelog(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "CHANGELOG.md")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        error("CHANGELOG.md was not found from ${File("").absolutePath}")
    }

    @Test
    fun repoChangelog_startsWithTheCurrentVersion() {
        val entries = ChangelogParser.parse(repoChangelog().readText())
        assertEquals(1, entries.size)
        assertEquals("1.0.0", entries.first().version)
        assertTrue(entries.first().markedCurrent)
        assertTrue(entries.first().body.contains("foreground service"))
        assertTrue(entries.first().body.contains("History"))
        assertTrue(entries.first().body.contains("What's new"))
    }

    @Test
    fun parser_keepsOrderAndMarksOnlyCurrent() {
        val markdown = """
            # Changelog

            ## 1.1.0 — current

            - New thing.

            ### Fixes
            - Fixed a thing.

            ## 1.0.0

            - First release.
        """.trimIndent()
        val entries = ChangelogParser.parse(markdown)
        assertEquals(listOf("1.1.0", "1.0.0"), entries.map { it.version })
        assertTrue(entries[0].markedCurrent)
        assertFalse(entries[1].markedCurrent)
        assertTrue(entries[0].body.contains("### Fixes"))
        assertTrue(entries[1].body.contains("First release."))
    }
}
