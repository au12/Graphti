package com.au12.graphti

import com.au12.graphti.theme.LayoutMode
import com.au12.graphti.theme.Layouts
import com.au12.graphti.theme.ThemeEdits
import com.au12.graphti.theme.ThemeJson
import com.au12.graphti.theme.ThemeValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LayoutsTest {
    private val dir = File(System.getProperty("graphti.themes") ?: "src/main/assets/themes")
    private val themes = listOf("classic-five", "menu-row", "big-pad").map { ThemeJson.decode(File(dir, "$it.json").readText()) }

    @Test fun landscapeLayoutsAreValidAndDoNotOverlap() {
        for (t in themes) {
            val l = Layouts.landscape(t)
            assertEquals(t.id, Layouts.LANDSCAPE_W, l.width, 0f)
            assertEquals("${t.id}: ${ThemeValidator.problems(l)}", emptyList<String>(), ThemeValidator.problems(l))
            assertTrue("${t.id} overlaps: ${ThemeEdits.overlapping(l).map { l.keys[it].key }}", ThemeEdits.overlapping(l).isEmpty())
        }
    }

    @Test fun keysClearTheScreen() {
        for (t in themes) {
            val l = Layouts.landscape(t)
            val s = l.lcd
            for (k in l.keys) assertTrue("${t.id}: ${k.key} is on the screen", k.x + k.w <= s.x + 0.5f || k.x >= s.x + s.w - 0.5f)
        }
    }

    @Test fun numbersGoRightAndTheTopRowGoesLeft() {
        val l = Layouts.landscape(themes[0])
        val mid = l.width / 2f
        assertTrue(l.keys.first { it.key == "7" }.x > mid)
        assertTrue(l.keys.first { it.key == "enter" }.x > mid)
        assertTrue(l.keys.first { it.key == "y=" || it.key == "yequ" }.x < mid)
    }

    @Test fun keysStayBigEnoughToPress() {
        // On a phone on its side the layout is drawn at about 1 dp per unit.
        // Arrow keys are tall and narrow on purpose (the plate around them is the target), so they get a lower width.
        for (t in themes) for (k in Layouts.landscape(t).keys) {
            val minW = if (k.style == "arrow") 28f else 36f
            assertTrue("${t.id}: ${k.key} ${k.w}x${k.h}", k.w >= minW && k.h >= 28f && k.w * k.h >= 1500f)
        }
    }

    @Test fun layoutModeFollowsTheWindow() {
        val t = themes[0]
        assertEquals(LayoutMode.PORTRAIT, LayoutMode.of(412f, 892f, t))
        assertEquals(LayoutMode.LANDSCAPE, LayoutMode.of(892f, 412f, t))
        assertEquals(LayoutMode.DOCKED, LayoutMode.of(1280f, 800f, t))
        assertEquals(LayoutMode.PORTRAIT, LayoutMode.of(800f, 1280f, t))
    }
}
