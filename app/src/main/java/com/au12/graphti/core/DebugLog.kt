package com.au12.graphti.core

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/** A small in-memory log the user can switch on and send back as one file. */
class DebugLog(private val capacity: Int = 800) {
    @Volatile var enabled = false
    private val lines = ArrayDeque<String>()
    private val stamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    /** Always recorded: start-up, ROM loads, errors. */
    fun note(message: String) = add(message)

    /** Recorded only while the debug log is switched on: key presses and other chatter. */
    fun detail(message: String) { if (enabled) add(message) }

    @Synchronized private fun add(message: String) {
        if (lines.size >= capacity) lines.removeFirst()
        lines.addLast("${stamp.format(Date())}  $message")
    }

    @Synchronized fun dump(): String = lines.joinToString("\n")
}
