package com.au12.graphti

import com.au12.graphti.desk.ScreenShot
import com.au12.graphti.desk.StateShelf
import com.au12.graphti.desk.TapeEntry
import com.au12.graphti.desk.TapeStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DeskStoresTest {
    private val dir = Files.createTempDirectory("graphti-desk").toFile()

    private fun shot(vararg lit: Pair<Int, Int>): ScreenShot {
        val px = ByteArray(ScreenShot.W * ScreenShot.H)
        for ((x, y) in lit) px[y * ScreenShot.W + x] = 1
        return ScreenShot.fromPixels(px)
    }

    @Test fun screenShotPacksPixels() {
        val s = shot(0 to 0, 95 to 63, 9 to 10)
        assertTrue(s.pixel(0, 0)); assertTrue(s.pixel(95, 63)); assertTrue(s.pixel(9, 10)); assertFalse(s.pixel(1, 0))
        assertEquals(ScreenShot.SIZE, s.packed.size)
    }

    @Test fun printBandIsTheBottomOfTheText() {
        assertNull(shot().printBand())
        assertEquals(40..47, shot(3 to 40, 4 to 47).printBand())
        assertEquals(31..53, shot(1 to 31, 5 to 53).printBand())
        assertEquals("rows more than 24 above the last line are left out", 53..53, shot(1 to 2, 5 to 53).printBand())
    }

    @Test fun tapeKeepsPrintsAcrossRestarts() {
        val f = File(dir, "tape.bin")
        val t = TapeStore(f, capacity = 3)
        assertTrue(t.add(TapeEntry(1, shot(1 to 1))))
        assertFalse("same picture twice is not printed twice", t.add(TapeEntry(2, shot(1 to 1))))
        assertFalse("a blank screen is not printed", t.add(TapeEntry(3, shot())))
        t.add(TapeEntry(4, shot(2 to 2))); t.add(TapeEntry(5, shot(3 to 3))); t.add(TapeEntry(6, shot(4 to 4)))
        val again = TapeStore(f, capacity = 3)
        assertEquals(listOf(4L, 5L, 6L), again.all().map { it.time })
        assertEquals(shot(4 to 4), again.all().last().shot)
        again.remove(5); assertEquals(listOf(4L, 6L), TapeStore(f).all().map { it.time })
        again.clear(); assertTrue(TapeStore(f).all().isEmpty())
    }

    @Test fun shelfSavesNamesAndTrims() {
        val shelf = StateShelf(File(dir, "rewind"), capacity = 2)
        for (t in 1L..3L) {
            val (id, file) = shelf.newStateFile(t)
            file.writeText("state $t")
            shelf.commit(id, "n$t", t, 1, shot(t.toInt() to 0))
        }
        val list = shelf.list()
        assertEquals(listOf(3L, 2L), list.map { it.time })
        assertEquals("n3", list.first().name)
        assertEquals(shot(3 to 0), list.first().shot)
        shelf.rename(list.first().id, "renamed")
        assertEquals("renamed", shelf.list().first().name)
        shelf.delete(list.first().id)
        assertEquals(listOf(2L), shelf.list().map { it.time })
    }
}
