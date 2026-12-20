package com.au12.graphti

import com.au12.graphti.core.CalcKey
import com.au12.graphti.theme.ThemeJson
import com.au12.graphti.theme.ThemeValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeTest {
    private val dir = File(System.getProperty("graphti.themes") ?: "src/main/assets/themes")
    private fun themes() = dir.listFiles { f -> f.name.endsWith(".json") }!!.sortedBy { it.name }.map { ThemeJson.decode(it.readText()) }

    @Test fun builtInThemesExist() {
        assertEquals(listOf("big-pad", "classic-five", "menu-row"), themes().map { it.id })
    }

    @Test fun builtInThemesAreValid() {
        for (t in themes()) assertEquals("${t.id}: ${ThemeValidator.problems(t)}", emptyList<String>(), ThemeValidator.problems(t))
    }

    @Test fun keysDoNotOverlap() {
        for (t in themes()) {
            val ks = t.keys
            for (i in ks.indices) for (j in i + 1 until ks.size) {
                val a = ks[i]; val b = ks[j]
                val apart = a.x + a.w <= b.x + 0.01f || b.x + b.w <= a.x + 0.01f || a.y + a.h <= b.y + 0.01f || b.y + b.h <= a.y + 0.01f
                assertTrue("${t.id}: ${a.key} overlaps ${b.key}", apart)
            }
        }
    }

    @Test fun everyKeyHasItsOwnMatrixPosition() {
        assertEquals(50, CalcKey.entries.size)
        assertEquals(50, CalcKey.entries.map { it.group to it.bit }.toSet().size)
        assertEquals(50, CalcKey.entries.map { it.id }.toSet().size)
    }

    @Test fun validatorCatchesBrokenThemes() {
        val t = themes().first()
        assertTrue(ThemeValidator.problems(t.copy(keys = t.keys.drop(1))).any { "missing" in it })
        assertTrue(ThemeValidator.problems(t.copy(keys = t.keys + t.keys.first())).any { "more than once" in it })
        assertTrue(ThemeValidator.problems(t.copy(keys = t.keys.map { if (it.key == "enter") it.copy(x = 5000f) else it })).any { "outside" in it })
        assertTrue(ThemeValidator.problems(t.copy(keys = t.keys.map { if (it.key == "enter") it.copy(style = "nope") else it })).any { "missing style" in it })
        assertTrue(ThemeValidator.problems(t.copy(body = t.body.copy(top = "red"))).any { "not a colour" in it })
    }

    @Test fun themesSurviveARoundTrip() {
        for (t in themes()) assertEquals(t, ThemeJson.decode(ThemeJson.encode(t)))
    }
}
