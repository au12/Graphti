package com.au12.graphti.core

/** Thin JNI surface over the emulator core. Call everything from the emulator thread. */
object NativeCore {
    const val LCD_W = 96
    const val LCD_H = 64

    init { System.loadLibrary("graphti") }

    external fun open(path: String): Int
    external fun close()
    external fun isOpen(): Boolean
    external fun model(): String
    external fun osVersion(): String
    external fun turnOn()
    external fun runMicros(micros: Long)
    external fun isIdle(): Boolean
    external fun key(group: Int, bit: Int, down: Boolean)
    external fun lcdGray(out: ByteArray): Boolean
    external fun lcdMono(out: ByteArray): Boolean
    external fun lcdContrast(): Int
    external fun peek(addr: Int): Int
    external fun poke(addr: Int, value: Int)
    external fun peekBlock(addr: Int, len: Int): ByteArray?
    external fun saveState(path: String): Int
    external fun loadState(path: String): Int
    external fun sendFile(path: String): Int
    external fun writeDemoRom(path: String): Int
    external fun varsRead(): Int
    external fun varInfo(i: Int): String?
    external fun varExport(i: Int, path: String): Int
}
