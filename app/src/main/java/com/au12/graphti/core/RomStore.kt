package com.au12.graphti.core

import android.content.Context
import android.net.Uri
import java.io.File

/** Where the ROM and the automatic saved state live, inside the app's private storage. */
class RomStore(private val context: Context) {
    private val dir = File(context.filesDir, "calc").apply { mkdirs() }
    val rom = File(dir, "calculator.rom")
    val demoRom = File(dir, "demo.rom")
    val autoState = File(dir, "auto.sav")
    val importTemp = File(dir, "import.tmp")

    /** Copy a picked file into private storage. Returns null on success, or what went wrong. */
    fun copyIn(uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return "The file could not be opened."
            var total = 0L
            input.use { src ->
                importTemp.outputStream().use { dst ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = src.read(buf); if (n < 0) break
                        total += n
                        if (total > MAX_ROM_BYTES) return "That file is too large to be a calculator ROM."
                        dst.write(buf, 0, n)
                    }
                }
            }
            if (total < MIN_ROM_BYTES) "That file is too small to be a calculator ROM." else null
        } catch (e: Exception) {
            "The file could not be read: ${e.message}"
        }
    }

    companion object {
        const val MIN_ROM_BYTES = 32L * 1024
        const val MAX_ROM_BYTES = 5L * 1024 * 1024
    }
}
