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
    const val PLOT_FLAGS = FLAGS + 2    // bit 2: plotDisp, the graph (not text or a menu) is on the screen
    const val GRAPH_FLAGS = FLAGS + 3   // bit 0: graphDraw, the graph must be redrawn
    const val SHIFT_FLAGS = FLAGS + 18  // bits 3 to 7: 2nd or alpha is waiting for a key
    const val GRAPH_AREA = 0x8DA1       // XOffset, YOffset (from the bottom), lcdTallP, pixWideP: where the graph is plotted
    const val PLOT_SCREEN = 0x9340      // plotSScreen: the OS's own copy of the graph, 768 bytes, without cursor or text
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

    /**
     * Write a new window and mark the graph as needing a redraw. Press GRAPH afterwards to draw it. Never while the
     * OS is plotting: it would finish the old picture and call it up to date.
     */
    fun writeWindow(w: GraphWindow) {
        writeFloat(XMIN, w.xmin); writeFloat(XMAX, w.xmax); writeFloat(YMIN, w.ymin); writeFloat(YMAX, w.ymax)
        NativeCore.poke(GRAPH_FLAGS, NativeCore.peek(GRAPH_FLAGS) or GRAPH_DRAW)
    }

    /**
     * True while the graph itself is on the screen. The context alone isn't enough: it still says "graph" with a
     * menu (ZOOM, CALC, MATH, the catalog and so on) open over it.
     */
    fun graphOnScreen() = context() == CX_GRAPH && NativeCore.peek(PLOT_FLAGS) and PLOT_DISP != 0

    /** Where on the screen the OS plots, which depends on the Full, Horiz and G-T split screens. */
    fun graphArea(): GraphArea {
        val b = NativeCore.peekBlock(GRAPH_AREA, 4) ?: return GraphArea.FULL
        val left = b[0].toInt() and 0xFF; val bottom = b[1].toInt() and 0xFF
        val tall = b[2].toInt() and 0xFF; val wide = b[3].toInt() and 0xFF
        val top = NativeCore.LCD_H - bottom - tall
        val sensible = wide in 24..NativeCore.LCD_W && tall in 16..NativeCore.LCD_H && left + wide <= NativeCore.LCD_W && top >= 0
        return if (sensible) GraphArea(left, top, wide - 2, tall - 2) else GraphArea.FULL
    }

    /** The graph on the screen now: its window and where it is. Null when no graph is showing. */
    fun graphView(): GraphView? = if (graphOnScreen()) readWindow()?.let { GraphView(it, graphArea()) } else null

    /** The OS still has the graph to finish: it is plotting, or was stopped part way. */
    fun graphUnfinished() = NativeCore.peek(GRAPH_FLAGS) and GRAPH_DRAW != 0

    /** TRACE is on. Seen on OS 2.55MP; not a documented bit, so it only ever chooses which key redraws the graph. */
    fun tracing() = NativeCore.peek(PLOT_FLAGS) and 0x01 != 0

    /** Forget a waiting 2nd or alpha, which would turn the next key into another one (2nd + graph is TABLE). */
    fun clearShift() = NativeCore.poke(SHIFT_FLAGS, NativeCore.peek(SHIFT_FLAGS) and 0x07)

    /**
     * Replace the graph in [lcd] (0 clear to 255 dark) with the OS's own copy, which has no cursor and no
     * coordinates on it, so they aren't dragged along with the graph. Leaves [lcd] alone when the copy doesn't
     * match what is on the screen.
     */
    fun wipeCursor(lcd: ByteArray, area: GraphArea) {
        val copy = NativeCore.peekBlock(PLOT_SCREEN, NativeCore.LCD_W / 8 * NativeCore.LCD_H) ?: return
        fun clean(x: Int, y: Int) = (copy[y * (NativeCore.LCD_W / 8) + (x shr 3)].toInt() shr (7 - (x and 7))) and 1 != 0
        val dark = lcd.maxOf { it.toInt() and 0xFF }
        var extra = 0; var missing = 0
        for (y in area.top until area.top + area.height) for (x in area.left until area.left + area.width) {
            val lit = (lcd[y * NativeCore.LCD_W + x].toInt() and 0xFF) > dark / 2
            if (lit && !clean(x, y)) extra++ else if (!lit && clean(x, y)) missing++
        }
        if (dark == 0 || extra == 0 || missing > 40) return          // nothing to wipe, or not the same picture
        for (y in area.top until area.top + area.height) for (x in area.left until area.left + area.width)
            lcd[y * NativeCore.LCD_W + x] = if (clean(x, y)) dark.toByte() else 0
    }

    private const val GRAPH_DRAW = 0x01
    private const val PLOT_DISP = 0x04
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
