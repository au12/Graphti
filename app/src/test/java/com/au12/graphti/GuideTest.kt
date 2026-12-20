package com.au12.graphti

import com.au12.graphti.desk.Guide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GuideTest {
    private val guide = Guide.parse(File(System.getProperty("graphti.themes")!!).parentFile!!.resolve("guide.json").readText())

    @Test fun loads() { assertTrue(guide.entries.size > 100) }
    @Test fun everyEntryIsComplete() {
        for (e in guide.entries) assertTrue(e.name, e.name.isNotBlank() && e.syntax.isNotBlank() && e.where.isNotBlank() && e.does.isNotBlank())
    }
    @Test fun searchPutsNameMatchesFirst() {
        assertEquals("normalcdf(", guide.search("normalc").first().name)
        assertEquals("seq(", guide.search("seq").first().name)
        assertTrue(guide.search("standard deviation").any { it.name == "stdDev(" })
        assertEquals(guide.entries.size, guide.search("  ").size)
    }
}
