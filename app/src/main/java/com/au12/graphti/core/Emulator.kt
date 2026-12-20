package com.au12.graphti.core

import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.locks.LockSupport

/** What the emulated calculator is, once a ROM is loaded. */
data class Machine(val model: String, val osVersion: String, val demo: Boolean)

/** Something that can supply the calculator screen: the emulator, or a fixed picture in tests. */
interface LcdSource {
    /** Bumped whenever the screen contents change. */
    val frame: kotlinx.coroutines.flow.StateFlow<Long>
    /** Copy the current screen (0 clear to 255 dark) into [out]. */
    fun copyLcd(out: ByteArray)
}

/**
 * Owns the emulator thread. Every call into the native core happens on that thread;
 * the UI talks to it through [post] and the convenience calls below.
 */
class Emulator(private val log: DebugLog) : LcdSource {
    val machine = MutableStateFlow<Machine?>(null)
    override val frame = MutableStateFlow(0L)
    @Volatile var lcdOn = false; private set

    private val lcdLock = Any()
    private val lcd = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)
    private val scratch = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)

    private val commands = ConcurrentLinkedQueue<() -> Unit>()
    @Volatile private var paused = true
    @Volatile private var quit = false
    private var thread: Thread? = null

    // Emulator-thread state.
    private var clockMicros = 0L
    private val downAt = HashMap<CalcKey, Long>()
    private val releaseAt = HashMap<CalcKey, Long>()

    fun start() {
        if (thread != null) return
        thread = Thread({ loop() }, "graphti-emulator").also { it.start() }
    }

    fun shutdown() { quit = true; thread?.join(1000); thread = null }

    /** Run [block] on the emulator thread. */
    fun post(block: () -> Unit) { commands.add(block) }

    fun resume() { paused = false }
    fun pause() { paused = true }

    fun press(key: CalcKey) = post {
        releaseAt.remove(key)
        if (downAt.put(key, clockMicros) == null) NativeCore.key(key.group, key.bit, true)
        log.detail("key down ${key.id}")
    }

    fun release(key: CalcKey) = post {
        val since = downAt[key] ?: return@post
        // The calculator scans its keypad on a timer, so a very short tap can be missed.
        val earliest = since + MIN_HOLD_MICROS
        if (clockMicros >= earliest) up(key) else releaseAt[key] = earliest
    }

    private fun up(key: CalcKey) {
        downAt.remove(key); releaseAt.remove(key)
        NativeCore.key(key.group, key.bit, false)
        log.detail("key up ${key.id}")
    }

    /**
     * Load a ROM or a saved state. [powerOn] presses ON afterwards (a fresh ROM starts off).
     * [done] gets 0 on success, on the emulator thread.
     */
    fun open(path: String, demo: Boolean, powerOn: Boolean, done: (Int) -> Unit = {}) = post {
        downAt.clear(); releaseAt.clear()
        val rc = NativeCore.open(path)
        if (rc == 0) {
            if (powerOn) NativeCore.turnOn()
            val m = Machine(NativeCore.model(), NativeCore.osVersion(), demo)
            machine.value = m
            log.note("opened $path -> ${m.model} OS ${m.osVersion.ifEmpty { "?" }} demo=$demo")
        } else {
            machine.value = null
            log.note("open failed ($rc): $path")
        }
        publishLcd(force = true)
        done(rc)
    }

    fun saveState(path: String, done: (Int) -> Unit = {}) = post {
        val rc = if (NativeCore.isOpen()) NativeCore.saveState(path) else 1
        if (rc != 0) log.note("save state failed ($rc)")
        done(rc)
    }

    fun close() = post { NativeCore.close(); machine.value = null; publishLcd(force = true) }

    override fun copyLcd(out: ByteArray) { synchronized(lcdLock) { System.arraycopy(lcd, 0, out, 0, lcd.size) } }

    private fun loop() {
        var last = System.nanoTime()
        var sinceFrame = 0L
        while (!quit) {
            while (true) { val c = commands.poll() ?: break; try { c() } catch (t: Throwable) { log.note("command failed: $t") } }
            val now = System.nanoTime()
            if (paused || !NativeCore.isOpen()) {
                last = now
                LockSupport.parkNanos(20_000_000L)
                continue
            }
            val micros = ((now - last) / 1000L).coerceIn(0L, MAX_STEP_MICROS)
            last = now
            if (micros > 0) {
                NativeCore.runMicros(micros)
                clockMicros += micros
                if (releaseAt.isNotEmpty()) for (k in releaseAt.filterValues { it <= clockMicros }.keys.toList()) up(k)
                sinceFrame += micros
                if (sinceFrame >= FRAME_MICROS) { sinceFrame = 0; publishLcd(force = false) }
            }
            LockSupport.parkNanos(4_000_000L)
        }
        NativeCore.close()
    }

    private fun publishLcd(force: Boolean) {
        val on = if (NativeCore.isOpen()) NativeCore.lcdGray(scratch) else { scratch.fill(0); false }
        var changed = force || on != lcdOn
        if (!changed) changed = !scratch.contentEquals(lcd)
        if (!changed) return
        synchronized(lcdLock) { System.arraycopy(scratch, 0, lcd, 0, lcd.size) }
        lcdOn = on
        frame.value = frame.value + 1
    }

    companion object {
        const val MIN_HOLD_MICROS = 60_000L
        const val MAX_STEP_MICROS = 50_000L
        const val FRAME_MICROS = 16_000L
    }
}
