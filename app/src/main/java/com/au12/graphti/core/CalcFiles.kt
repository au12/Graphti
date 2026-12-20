package com.au12.graphti.core

import java.io.ByteArrayOutputStream

/** A variable on the calculator, as read from its variable table. */
data class CalcVar(val index: Int, val name: String, val type: Int, val size: Int, val archived: Boolean) {
    /** File extension the calculator software family uses for this kind of variable. */
    val extension: String get() = EXTENSIONS[type] ?: "8xv"
    val kind: String get() = KINDS[type] ?: "Variable"

    companion object {
        private val EXTENSIONS = mapOf(0 to "8xn", 1 to "8xl", 2 to "8xm", 3 to "8xy", 4 to "8xs", 5 to "8xp", 6 to "8xp",
            7 to "8xi", 0x0B to "8xd", 0x0C to "8xc", 0x0D to "8xl", 0x0F to "8xt", 0x10 to "8xz", 0x11 to "8xw", 0x15 to "8xv", 0x17 to "8xg")
        private val KINDS = mapOf(0 to "Number", 1 to "List", 2 to "Matrix", 3 to "Equation", 4 to "String", 5 to "Program",
            6 to "Program", 7 to "Picture", 0x0B to "Graph database", 0x0C to "Complex number", 0x0D to "Complex list",
            0x0F to "Window", 0x10 to "Zoom", 0x11 to "Table setup", 0x15 to "App variable", 0x17 to "Group")

        /** Parses one line of NativeCore.varInfo. */
        fun parse(index: Int, info: String): CalcVar? {
            val f = info.split('\t'); if (f.size != 4) return null
            return CalcVar(index, f[0], f[1].toIntOrNull() ?: return null, f[2].toIntOrNull() ?: return null, f[3] == "1")
        }
    }
}

/** Builds calculator files Graphti makes itself: a real list from numbers. */
object CalcFiles {
    /** The file extensions Graphti will send. Never ROMs, saved states or OS upgrades. */
    val SENDABLE = setOf("8xp", "8xl", "8xm", "8xn", "8xs", "8xy", "8xi", "8xc", "8xd", "8xt", "8xz", "8xw", "8xv", "8xg", "8xk", "8xgrp")

    fun isSendable(fileName: String): Boolean = fileName.substringAfterLast('.', "").lowercase() in SENDABLE

    /** A TI-83 Plus family list file (.8xl) holding [values] as L1 to L6 ([list] 1..6). */
    fun realList(list: Int, values: List<Double>): ByteArray {
        require(list in 1..6) { "list must be 1 to 6" }
        require(values.size in 1..999) { "a list holds 1 to 999 numbers" }
        val data = ByteArrayOutputStream()
        data.write(values.size and 0xFF); data.write(values.size shr 8)
        for (v in values) data.write(TiFloat.encode(v))
        val body = data.toByteArray()

        val entry = ByteArrayOutputStream()
        fun le16(out: ByteArrayOutputStream, v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
        le16(entry, 0x0D)                       // entry header length
        le16(entry, body.size)
        entry.write(0x01)                       // real list
        entry.write(byteArrayOf(0x5D, (list - 1).toByte(), 0, 0, 0, 0, 0, 0))   // name: the list token, L1..L6
        entry.write(0x00)                       // version
        entry.write(0x00)                       // not archived
        le16(entry, body.size)
        entry.write(body)
        val e = entry.toByteArray()

        val out = ByteArrayOutputStream()
        out.write("**TI83F*".toByteArray(Charsets.US_ASCII)); out.write(byteArrayOf(0x1A, 0x0A, 0x00))
        out.write("Made by Graphti".padEnd(42, '\u0000').toByteArray(Charsets.US_ASCII))
        le16(out, e.size)
        out.write(e)
        le16(out, e.sumOf { it.toInt() and 0xFF } and 0xFFFF)
        return out.toByteArray()
    }

    /** Columns of numbers from CSV text. A first row that isn't numbers is taken as headings. */
    data class Csv(val headings: List<String>, val columns: List<List<Double>>, val skippedCells: Int)

    fun parseCsv(text: String): Csv {
        val rows = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
            val sep = if (';' in line && ',' !in line) ';' else if ('\t' in line) '\t' else ','
            line.split(sep).map { it.trim().trim('"') }
        }.toList()
        if (rows.isEmpty()) return Csv(emptyList(), emptyList(), 0)
        val headed = rows.first().any { it.isNotEmpty() && it.toDoubleOrNull() == null }
        val headings = if (headed) rows.first() else emptyList()
        val body = if (headed) rows.drop(1) else rows
        val width = body.maxOfOrNull { it.size } ?: 0
        var skipped = 0
        val cols = (0 until width).map { c ->
            body.mapNotNull { r ->
                val cell = r.getOrNull(c)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                cell.toDoubleOrNull()?.takeIf { it.isFinite() && (it == 0.0 || Math.abs(it) in 1e-99..9.99999999999999e99) }
                    ?: run { skipped++; null }
            }
        }.filter { it.isNotEmpty() }
        return Csv(headings, cols, skipped)
    }
}
