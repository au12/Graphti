package com.au12.graphti.desk

import com.au12.graphti.core.NativeCore

/** A 96 x 64 one-bit picture of the calculator screen, packed 8 pixels to a byte (768 bytes). */
class ScreenShot(val packed: ByteArray) {
    init { require(packed.size == SIZE) }

    fun pixel(x: Int, y: Int): Boolean = (packed[(y * W + x) shr 3].toInt() shr (7 - (x and 7)) and 1) == 1

    /** Rows that have at least one dark pixel. */
    fun rowLit(y: Int): Boolean { for (b in 0 until W / 8) if (packed[y * W / 8 + b].toInt() != 0) return true; return false }

    /**
     * The part of the screen worth printing on the tape: from the last dark row up to [maxRows] rows
     * above it, with blank rows at the top trimmed. Returns first and last row, or null if blank.
     */
    fun printBand(maxRows: Int = 24): IntRange? {
        val last = (H - 1 downTo 0).firstOrNull { rowLit(it) } ?: return null
        var first = (last - maxRows + 1).coerceAtLeast(0)
        while (first < last && !rowLit(first)) first++
        return first..last
    }

    override fun equals(other: Any?) = other is ScreenShot && other.packed.contentEquals(packed)
    override fun hashCode() = packed.contentHashCode()

    companion object {
        const val W = NativeCore.LCD_W
        const val H = NativeCore.LCD_H
        const val SIZE = W * H / 8

        /** From one byte per pixel, nonzero = dark. */
        fun fromPixels(px: ByteArray): ScreenShot {
            val out = ByteArray(SIZE)
            for (i in 0 until W * H) if (px[i].toInt() != 0) out[i shr 3] = (out[i shr 3].toInt() or (0x80 ushr (i and 7))).toByte()
            return ScreenShot(out)
        }
    }
}
