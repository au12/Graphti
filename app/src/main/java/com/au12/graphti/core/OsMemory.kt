package com.au12.graphti.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * The few places in the calculator OS's RAM that Graphti reads or writes. These are the OS's documented
 * system addresses (the SDK equates), which stay the same across TI-83 Plus / TI-84 Plus OS versions.
 * Everything here must be called on the emulator thread, and only with a real ROM (not the demo).
 *
 * Settings → Calculator status shows what Graphti reads, so this can be checked on a real calculator.
 */
object OsMemory {
    const val CX_CUR_APP = 0x859A       // current context: the key code of the screen showing
    const val FLAGS = 0x89F0            // IY points here while the OS runs
    const val GRAPH_FLAGS = FLAGS + 3   // bit 0: graphDraw, the graph must be redrawn
    const val XMIN = 0x8F50             // window variables, 9-byte TI floats in a row
    const val XMAX = 0x8F59
    const val XSCL = 0x8F62
    const val YMIN = 0x8F6B
    const val YMAX = 0x8F74
    const val YSCL = 0x8F7D

    /** Context values are key codes. Only the ones Graphti acts on are named. */
    const val CX_CMD = 0x40             // kQuit: the home screen
    const val CX_GRAPH = 0x44           // kGraph
    const val CX_MODE = 0x45            // kMode

    fun contextName(cx: Int): String = when (cx) {
        CX_CMD -> "Home screen"
        CX_GRAPH -> "Graph"
        CX_MODE -> "Mode"
        0x46 -> "Program editor"
        0x48 -> "Window"
        0x49 -> "Y="
        0x4A -> "Table"
        else -> "Other (0x%02X)".format(cx)
    }

    fun context(): Int = NativeCore.peek(CX_CUR_APP)

    fun readFloat(addr: Int): Double? { val b = NativeCore.peekBlock(addr, 9) ?: return null; return TiFloat.decode(b) }

    fun writeFloat(addr: Int, value: Double) { TiFloat.encode(value).forEachIndexed { i, b -> NativeCore.poke(addr + i, b.toInt() and 0xFF) } }

    fun readWindow(): GraphWindow? {
        val xmin = readFloat(XMIN) ?: return null; val xmax = readFloat(XMAX) ?: return null
        val ymin = readFloat(YMIN) ?: return null; val ymax = readFloat(YMAX) ?: return null
        val w = GraphWindow(xmin, xmax, ymin, ymax)
        return w.takeIf { it.isSane() }
    }

    /** Write a new window and mark the graph as needing a redraw. Press GRAPH afterwards to draw it. */
    fun writeWindow(w: GraphWindow) {
        writeFloat(XMIN, w.xmin); writeFloat(XMAX, w.xmax); writeFloat(YMIN, w.ymin); writeFloat(YMAX, w.ymax)
        NativeCore.poke(GRAPH_FLAGS, NativeCore.peek(GRAPH_FLAGS) or 0x01)
    }
}

/** A graph window. Pixel columns 0..94 run from xmin to xmax; rows 0..62 from ymax down to ymin. */
data class GraphWindow(val xmin: Double, val xmax: Double, val ymin: Double, val ymax: Double) {
    fun isSane() = xmin.isFinite() && xmax.isFinite() && ymin.isFinite() && ymax.isFinite() && xmax > xmin && ymax > ymin &&
        xmax - xmin < 1e90 && ymax - ymin < 1e90

    /**
     * The window after a gesture on the graph, given in screen pixels (0..95 by 0..63): the picture moved
     * by ([dx], [dy]) and was scaled by [scale] around ([cx], [cy]). Returns null if the result is unusable.
     */
    fun afterGesture(dx: Double, dy: Double, scale: Double, cx: Double, cy: Double): GraphWindow? {
        if (!(scale > 0.0) || !scale.isFinite()) return null
        val px = (xmax - xmin) / COLS     // real units per pixel
        val py = (ymax - ymin) / ROWS
        // A point under the finger at screen (sx, sy) before the gesture ends up at
        // (cx + (sx - cx) * scale + dx, cy + (sy - cy) * scale + dy). Invert that for the screen edges.
        fun srcX(sx: Double) = cx + (sx - dx - cx) / scale
        fun srcY(sy: Double) = cy + (sy - dy - cy) / scale
        val nxmin = xmin + srcX(0.0) * px
        val nxmax = xmin + srcX(COLS) * px
        val nymax = ymax - srcY(0.0) * py
        val nymin = ymax - srcY(ROWS) * py
        return GraphWindow(nxmin, nxmax, nymin, nymax).takeIf { it.isSane() && (nxmax - nxmin) > 1e-9 && (nymax - nymin) > 1e-9 }
    }

    companion object { const val COLS = 94.0; const val ROWS = 62.0 }
}

/** The calculator's 9-byte floating-point format: type/sign, exponent + 0x80, 14 BCD digits. */
object TiFloat {
    fun decode(b: ByteArray): Double? {
        if (b.size < 9) return null
        val type = b[0].toInt() and 0xFF
        if (type and 0x1F != 0) return null                   // not a real number
        val exp = (b[1].toInt() and 0xFF) - 0x80
        val digits = StringBuilder()
        for (i in 2 until 9) {
            val v = b[i].toInt() and 0xFF
            val hi = v shr 4; val lo = v and 0x0F
            if (hi > 9 || lo > 9) return null
            digits.append(hi).append(lo)
        }
        val mant = BigDecimal(digits.toString()).movePointLeft(13)
        if (mant.signum() == 0) return 0.0
        val value = mant.scaleByPowerOfTen(exp).toDouble()
        return if (type and 0x80 != 0) -value else value
    }

    fun encode(value: Double): ByteArray {
        require(value.isFinite())
        val out = ByteArray(9)
        if (value == 0.0) { out[1] = 0x80.toByte(); return out }
        var bd = BigDecimal(Math.abs(value)).round(MathContext(14, RoundingMode.HALF_EVEN))
        val exp = bd.precision() - bd.scale() - 1
        require(exp in -99..99) { "out of range: $value" }
        val digits = bd.unscaledValue().toString().padEnd(14, '0').take(14)
        out[0] = if (value < 0) 0x80.toByte() else 0
        out[1] = (0x80 + exp).toByte()
        for (i in 0 until 7) out[2 + i] = (((digits[2 * i] - '0') shl 4) or (digits[2 * i + 1] - '0')).toByte()
        return out
    }
}
