package com.au12.graphti

import com.au12.graphti.core.GraphWindow
import com.au12.graphti.core.TiFloat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OsMemoryTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun encodesKnownValues() {
        // 10 is 1.0 x 10^1; -10 is the same with the sign bit; .5 is 5 x 10^-1
        assertArrayEquals(bytes(0x00, 0x81, 0x10, 0, 0, 0, 0, 0, 0), TiFloat.encode(10.0))
        assertArrayEquals(bytes(0x80, 0x81, 0x10, 0, 0, 0, 0, 0, 0), TiFloat.encode(-10.0))
        assertArrayEquals(bytes(0x00, 0x7F, 0x50, 0, 0, 0, 0, 0, 0), TiFloat.encode(0.5))
        assertArrayEquals(bytes(0x00, 0x80, 0x31, 0x41, 0x59, 0x26, 0x53, 0x58, 0x98), TiFloat.encode(Math.PI))
        assertArrayEquals(bytes(0x00, 0x80, 0, 0, 0, 0, 0, 0, 0), TiFloat.encode(0.0))
    }

    @Test fun roundTrips() {
        for (v in listOf(1.0, -1.0, 0.1, 123.456, -9.87654321e-20, 6.02214076e23, 99.99999999999, 1e-99, -4.7))
            assertEquals(v, TiFloat.decode(TiFloat.encode(v))!!, Math.abs(v) * 1e-13)
    }

    @Test fun rejectsNonReals() {
        assertNull(TiFloat.decode(bytes(0x0C, 0x80, 0x10, 0, 0, 0, 0, 0, 0)))   // complex
        assertNull(TiFloat.decode(bytes(0x00, 0x80, 0xAB, 0, 0, 0, 0, 0, 0)))   // not BCD
    }

    private fun close(a: GraphWindow, b: GraphWindow) {
        assertEquals(a.xmin, b.xmin, 1e-9); assertEquals(a.xmax, b.xmax, 1e-9)
        assertEquals(a.ymin, b.ymin, 1e-9); assertEquals(a.ymax, b.ymax, 1e-9)
    }

    @Test fun gestures() {
        val std = GraphWindow(-10.0, 10.0, -10.0, 10.0)
        close(std, std.afterGesture(0.0, 0.0, 1.0, 47.0, 31.0)!!)
        // dragging the picture right by a quarter of the width shows what was to the left
        close(GraphWindow(-15.0, 5.0, -10.0, 10.0), std.afterGesture(23.5, 0.0, 1.0, 0.0, 0.0)!!)
        // dragging it down shows what was above
        close(GraphWindow(-10.0, 10.0, -5.0, 15.0), std.afterGesture(0.0, 15.5, 1.0, 0.0, 0.0)!!)
        // spreading two fingers to twice the size around the middle halves the window
        close(GraphWindow(-5.0, 5.0, -5.0, 5.0), std.afterGesture(0.0, 0.0, 2.0, 47.0, 31.0)!!)
        // pinching to half around the top-left corner doubles it from that corner
        close(GraphWindow(-10.0, 30.0, -30.0, 10.0), std.afterGesture(0.0, 0.0, 0.5, 0.0, 0.0)!!)
        assertNull(std.afterGesture(0.0, 0.0, 0.0, 0.0, 0.0))
    }
}
