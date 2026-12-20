package com.au12.graphti

import com.au12.graphti.core.CalcFiles
import com.au12.graphti.core.CalcVar
import com.au12.graphti.core.TiFloat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcFilesTest {
    @Test fun listFileLayout() {
        val f = CalcFiles.realList(2, listOf(1.0, -2.5))
        assertEquals("**TI83F*", String(f, 0, 8, Charsets.US_ASCII))
        val dataLen = (f[53].toInt() and 0xFF) or ((f[54].toInt() and 0xFF) shl 8)
        assertEquals(17 + 2 + 18, dataLen)
        assertEquals(55 + dataLen + 2, f.size)
        assertEquals(0x0D, f[55].toInt())
        assertEquals(0x01, f[59].toInt())                    // real list
        assertEquals(0x5D, f[60].toInt()); assertEquals(1, f[61].toInt())   // L2
        assertEquals(2, f[72].toInt())                       // two numbers
        assertEquals(1.0, TiFloat.decode(f.copyOfRange(74, 83))!!, 0.0)
        assertEquals(-2.5, TiFloat.decode(f.copyOfRange(83, 92))!!, 0.0)
        val sum = f.copyOfRange(55, 55 + dataLen).sumOf { it.toInt() and 0xFF } and 0xFFFF
        assertEquals(sum, (f[f.size - 2].toInt() and 0xFF) or ((f[f.size - 1].toInt() and 0xFF) shl 8))
    }

    @Test fun csvColumns() {
        val c = CalcFiles.parseCsv("x,y\n1,2\n3,4\n5,oops\n\n7,8\n")
        assertEquals(listOf("x", "y"), c.headings)
        assertEquals(listOf(listOf(1.0, 3.0, 5.0, 7.0), listOf(2.0, 4.0, 8.0)), c.columns)
        assertEquals(1, c.skippedCells)
        assertEquals(listOf(listOf(1.5, 2.0)), CalcFiles.parseCsv("1.5\n2").columns)
        assertEquals(listOf(listOf(1.0, 3.0), listOf(2.0, 4.0)), CalcFiles.parseCsv("1;2\n3;4").columns)
    }

    @Test fun onlyVariablesAreSendable() {
        assertTrue(CalcFiles.isSendable("GAME.8xp")); assertTrue(CalcFiles.isSendable("L1.8XL"))
        assertFalse(CalcFiles.isSendable("os.8xu")); assertFalse(CalcFiles.isSendable("calc.rom")); assertFalse(CalcFiles.isSendable("x.sav"))
    }

    @Test fun varInfoParses() {
        assertEquals(CalcVar(3, "PRGM", 5, 120, true), CalcVar.parse(3, "PRGM\t5\t120\t1"))
        assertEquals("8xp", CalcVar.parse(0, "A\t5\t1\t0")!!.extension)
    }
}
