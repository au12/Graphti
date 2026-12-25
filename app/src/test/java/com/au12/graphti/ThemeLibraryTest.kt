package com.au12.graphti

import com.au12.graphti.theme.EditTarget
import com.au12.graphti.theme.ThemeEdits
import com.au12.graphti.theme.ThemeJson
import com.au12.graphti.theme.ThemeLibrary
import com.au12.graphti.theme.ThemeLibrary.ImportResult
import com.au12.graphti.theme.ThemeValidator
import com.au12.graphti.theme.UndoStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ThemeLibraryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val assets = File(System.getProperty("graphti.themes") ?: "src/main/assets/themes")
    private val builtIns = listOf("classic-five", "menu-row", "big-pad").map { ThemeJson.decode(File(assets, "$it.json").readText()) }
    private fun lib() = ThemeLibrary(builtIns, File(tmp.root, "themes"))
    private val classic get() = builtIns[0]

    @Test fun startsWithTheBuiltInsInOrder() {
        assertEquals(listOf("classic-five", "menu-row", "big-pad"), lib().all.value.map { it.id })
    }

    @Test fun importingABuiltInMakesACopy() {
        val l = lib()
        val r = l.import(ThemeJson.encode(classic)) as ImportResult.Added
        assertEquals("classic-five-2", r.theme.id)
        assertEquals("Classic five (copy)", r.theme.name)
        assertFalse(r.replaced)
        assertEquals(4, l.all.value.size)
        // survives a restart
        assertEquals(4, lib().all.value.size)
    }

    @Test fun reimportingYourOwnThemeReplacesIt() {
        val l = lib()
        val mine = classic.copy(id = "mine", name = "Mine")
        assertTrue(l.import(ThemeJson.encode(mine)) is ImportResult.Added)
        val again = l.import(ThemeJson.encode(mine.copy(name = "Mine v2"))) as ImportResult.Added
        assertTrue(again.replaced)
        assertEquals(listOf("Mine v2"), l.all.value.filter { it.id == "mine" }.map { it.name })
    }

    @Test fun refusesFilesThatArentThemes() {
        val l = lib()
        assertTrue(l.import("hello") is ImportResult.Refused)
        assertTrue(l.import("{\"id\":\"x\"}") is ImportResult.Refused)
        assertTrue(l.import(" ".repeat(ThemeLibrary.MAX_BYTES + 1)) is ImportResult.Refused)
        assertEquals(3, l.all.value.size)
    }

    @Test fun refusalListsTheProblems() {
        val broken = classic.copy(id = "broken", keys = classic.keys.drop(1))
        val r = lib().import(ThemeJson.encode(broken)) as ImportResult.Refused
        assertTrue(r.problems.toString(), r.problems.any { it.contains("missing") })
    }

    @Test fun idsAreSafeFileNames() {
        assertEquals("my-theme", ThemeLibrary.slug("My Theme!!"))
        assertEquals("theme", ThemeLibrary.slug("../../"))
        val r = lib().import(ThemeJson.encode(classic.copy(id = "../evil", name = "Evil"))) as ImportResult.Added
        assertEquals("evil", r.theme.id)
        assertTrue(File(tmp.root, "themes/evil.json").exists())
    }

    @Test fun copyDeleteAndExport() {
        val l = lib()
        val copy = l.copyOf(classic)
        assertEquals("classic-five-copy", copy.id)
        assertEquals(emptyList<String>(), l.save(copy))
        assertEquals("classic-five-copy-2", l.copyOf(classic).id)
        assertEquals(copy, ThemeJson.decode(l.exportText(copy.id)))
        assertTrue(l.delete(copy.id))
        assertFalse(l.delete("classic-five"))
        assertEquals(3, l.all.value.size)
    }

    @Test fun savingAnInvalidThemeWritesNothing() {
        val l = lib()
        val bad = l.copyOf(classic).let { it.copy(keys = it.keys.drop(2)) }
        assertTrue(l.save(bad).isNotEmpty())
        assertEquals(3, l.all.value.size)
    }

    @Test fun movesSnapAndStayOnTheFaceplate() {
        val t = classic
        val k = EditTarget.Key(0)
        val start = ThemeEdits.boxOf(t, k)
        val moved = ThemeEdits.move(t, k, start, 7.3f, 0f, 4f)
        assertEquals(0f, ThemeEdits.snap(moved.keys[0].x, 4f) - moved.keys[0].x, 0.001f)
        val far = ThemeEdits.move(t, k, start, 10_000f, 10_000f, 0f)
        assertEquals(t.width - start.w, far.keys[0].x, 0.001f)
        assertEquals(t.height - start.h, far.keys[0].y, 0.001f)
        assertEquals(emptyList<String>(), ThemeValidator.problems(far))
    }

    @Test fun resizeKeepsTheMinimumSize() {
        val t = classic
        val k = EditTarget.Key(5)
        val start = ThemeEdits.boxOf(t, k)
        val tiny = ThemeEdits.resize(t, k, start, -500f, -500f, 0f)
        assertEquals(ThemeValidator.MIN_KEY, tiny.keys[5].w, 0.001f)
        assertEquals(ThemeValidator.MIN_KEY, tiny.keys[5].h, 0.001f)
        assertEquals(emptyList<String>(), ThemeValidator.problems(tiny))
        val screen = ThemeEdits.resize(t, EditTarget.Screen, ThemeEdits.boxOf(t, EditTarget.Screen), -1000f, -1000f, 0f)
        assertEquals(96f, screen.lcd.w, 0.001f)
    }

    /** Files arrive in pieces of any size, and one far too big is cut off and then refused. */
    @Test fun aFileIsReadToTheEndButNoFurtherThanItNeedsToBe() {
        class Slow(bytes: ByteArray, val most: Int) : java.io.ByteArrayInputStream(bytes) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(len, most))
            val left get() = count - pos
        }
        val text = ThemeJson.encode(classic.copy(id = "mine", name = "Mine \u2713"))
        for (most in listOf(1, 700, 100_000)) assertEquals(text, ThemeLibrary.read(Slow(text.toByteArray(), most)))
        assertTrue(lib().import(ThemeLibrary.read(Slow(text.toByteArray(), 700))) is ImportResult.Added)
        val huge = Slow(ByteArray(3_000_000) { 'x'.code.toByte() }, 5000); val cut = ThemeLibrary.read(huge)
        assertEquals(ThemeLibrary.MAX_BYTES + 1, cut.length); assertTrue("stopped reading", huge.left > 2_000_000)
        assertTrue((lib().import(cut) as ImportResult.Refused).problems.single().contains("too large"))
    }

    @Test fun overlapsAreFound() {
        val t = classic
        assertTrue(ThemeEdits.overlapping(t).isEmpty())
        val b = t.keys[1]
        val o = ThemeEdits.place(t, EditTarget.Key(0), ThemeEdits.boxOf(t, EditTarget.Key(0)).copy(x = b.x, y = b.y))
        assertEquals(setOf(0, 1), ThemeEdits.overlapping(o))
    }

    @Test fun hitFindsKeysThenTheScreen() {
        val t = classic
        val k = t.keys[10]
        assertEquals(EditTarget.Key(10), ThemeEdits.hit(t, k.x + k.w / 2, k.y + k.h / 2))
        assertEquals(EditTarget.Screen, ThemeEdits.hit(t, t.lcd.x + t.lcd.w / 2, t.lcd.y + t.lcd.h / 2))
    }

    @Test fun undoCoalescesTypingInOneField() {
        val u = UndoStack()
        val a = classic; val b = a.copy(name = "b"); val c = a.copy(name = "c")
        u.push(a, "name"); u.push(b, "name")
        assertEquals(a, u.undo())
        assertNull(u.undo())
        u.push(a); u.push(b); u.push(c)
        assertEquals(c, u.undo()); assertEquals(b, u.undo()); assertEquals(a, u.undo())
        assertFalse(u.canUndo)
    }

    @Test fun legendAboveGivesTheKeyACap() {
        val t = classic
        val i = t.keys.indexOfFirst { it.legend == "inside" }.takeIf { it >= 0 } ?: t.keys.indexOfFirst { it.legend == "none" }
        val above = ThemeEdits.setLegend(t, i, "above")
        assertTrue(above.keys[i].capHeight > 0f)
        assertEquals(emptyList<String>(), ThemeValidator.problems(above))
        assertEquals(0f, ThemeEdits.setLegend(above, i, "inside").keys[i].capHeight, 0f)
    }
}
