package com.au12.graphti.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.locks.LockSupport

/** What the emulated calculator is, once a ROM is loaded. */
data class Machine(val model: String, val osVersion: String, val demo: Boolean)

/** What Graphti reads from the OS's memory: the screen showing, and the graph's window and place when it is the graph. */
data class OsStatus(val context: Int, val menu: Boolean, val graph: GraphView?) {
    val name get() = if (menu) "Menu" else OsMemory.contextName(context)
}

/**
 * One picture of the calculator's screen. The dots and what they show travel together, so the faceplate never
 * lines a picture up with a window it wasn't drawn for.
 */
class LcdFrame(
    /** 96 x 64 dots, 0 clear to 255 dark. Never changed once the frame is out. */
    val dots: ByteArray,
    val on: Boolean = true,
    /** The graph these dots show, or null when they show something else. */
    val graph: GraphView? = null,
    /** Every [LcdSource.showGraph] up to this ticket has been dealt with. */
    val answered: Long = 0L,
) {
    companion object { val BLANK = LcdFrame(ByteArray(NativeCore.LCD_W * NativeCore.LCD_H), on = false) }
}

/** Something that can supply the calculator screen: the emulator, or a made-up one in tests. */
interface LcdSource {
    val frame: StateFlow<LcdFrame>
    /** Have the graph redrawn for [window]; see [GraphRedraw.ask]. */
    fun showGraph(window: GraphWindow, final: Boolean): Long = 0L
}

/**
 * Owns the emulator thread. Every call into the native core happens on that thread;
 * the UI talks to it through [post] and the convenience calls below.
 */
class Emulator(private val log: DebugLog) : LcdSource {
    val machine = MutableStateFlow<Machine?>(null)
    override val frame = MutableStateFlow(LcdFrame.BLANK)
    val lcdOn get() = frame.value.on

    private val scratch = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)

    private val commands = ConcurrentLinkedQueue<() -> Unit>()
    @Volatile private var paused = true
    @Volatile private var quit = false
    private var thread: Thread? = null

    /** Read from the OS about four times a second. Null with the demo ROM or no ROM. */
    val osStatus = MutableStateFlow<OsStatus?>(null)
    /** Run faster than real time while the calculator is busy, real time while it waits for keys. */
    @Volatile var smartSpeed = true
    /** Emulated time since start, in microseconds. */
    @Volatile var emulatedMicros = 0L; private set

    /** True while typed text is being keyed in. */
    val typing = MutableStateFlow(false)
    /** Counts key presses, so the app can tell whether anything happened since a snapshot. */
    @Volatile var keyPresses = 0L; private set
    /** Called on the emulator thread with the screen (1 = dark) after each enter, once the calculator is done. */
    @Volatile var onPrint: ((ByteArray) -> Unit)? = null

    // Emulator-thread state.
    private var clockMicros = 0L
    private val downAt = HashMap<CalcKey, Long>()
    private val releaseAt = HashMap<CalcKey, Long>()
    private val script = ArrayDeque<CalcKey>()
    private var scriptKey: CalcKey? = null
    private var scriptLast: CalcKey? = null
    private var scriptNext = 0L        // when the next scripted step may happen
    private var scriptUpAt = 0L
    private var scriptWaitSince = 0L
    private var printAfter = -1L       // clock time after which to print, or -1
    private var printDeadline = 0L
    private val heldBack = ArrayDeque<() -> Unit>()     // keys pressed while the graph is being redrawn

    /** The calculator as the graph redrawing sees it. */
    private val graphCalc = object : GraphCalc {
        override fun showing() = graphShowing()
        override fun unfinished() = OsMemory.graphUnfinished()
        override fun idle() = NativeCore.isIdle()
        override fun tracing() = OsMemory.tracing()
        override fun setWindow(w: GraphWindow) { OsMemory.writeWindow(w); OsMemory.clearShift(); keyPresses++ }
        override fun key(key: CalcKey, down: Boolean) = NativeCore.key(key.group, key.bit, down)
    }
    private val redraw = GraphRedraw(graphCalc, show = { publishLcd(force = true, withoutCursor = it) }, note = { log.note(it) }, detail = { log.detail(it) })

    fun start() {
        if (thread != null) return
        thread = Thread({ loop() }, "graphti-emulator").also { it.start() }
    }

    fun shutdown() { quit = true; thread?.join(1000); thread = null }

    /** Run [block] on the emulator thread. */
    fun post(block: () -> Unit) { commands.add(block) }

    fun resume() { paused = false }
    fun pause() { paused = true }

    fun press(key: CalcKey) = post { whenFree { down(key) } }

    /** Do it now, or straight after the graph redraw that is under way: a second away at the very most. */
    private fun whenFree(act: () -> Unit) { if (redraw.holding || heldBack.isNotEmpty()) heldBack.addLast(act) else act() }

    private fun down(key: CalcKey) {
        releaseAt.remove(key)
        if (downAt.put(key, clockMicros) == null) NativeCore.key(key.group, key.bit, true)
        keyPresses++
        log.detail("key down ${key.id}")
    }

    /** Press [keys] one after another, each held briefly, waiting for the calculator between keys. */
    fun type(keys: List<CalcKey>) = post { if (keys.isNotEmpty()) whenFree { keyIn(keys) } }

    private fun keyIn(keys: List<CalcKey>) {
        script.addAll(keys.take(MAX_SCRIPT))
        if (scriptKey == null && scriptNext < clockMicros) scriptNext = clockMicros
        typing.value = true
        log.note("typing ${keys.size} keys")
    }

    /** Stop typing and let go of every key. */
    fun cancelTyping() = post { script.clear(); scriptKey?.let { up(it) }; scriptKey = null; typing.value = false }

    /** Send a calculator file. [done] gets 0, a link error code, or -2 for files Graphti never sends. */
    fun sendFile(path: String, done: (Int) -> Unit) = post {
        val rc = if (NativeCore.isOpen()) NativeCore.sendFile(path) else -1
        log.note("send ${java.io.File(path).name}: $rc")
        publishLcd(force = true)
        done(rc)
    }

    /** The variables on the calculator, or null if its variable table can't be read. */
    fun listVars(done: (List<CalcVar>?) -> Unit) = post {
        val n = if (NativeCore.isOpen()) NativeCore.varsRead() else -1
        done(if (n < 0) null else (0 until n).mapNotNull { i -> NativeCore.varInfo(i)?.let { CalcVar.parse(i, it) } })
    }

    /** Write a variable from the last [listVars] to a file. */
    fun exportVar(v: CalcVar, path: String, done: (Boolean) -> Unit) = post {
        // Re-read the table so the index is current, and check it is still the same variable.
        val n = NativeCore.varsRead()
        val ok = n > v.index && NativeCore.varInfo(v.index)?.let { CalcVar.parse(v.index, it) }?.name == v.name &&
            NativeCore.varExport(v.index, path) == 0
        done(ok)
    }

    /** Copy the screen as plain pixels (1 = dark), on the emulator thread. */
    fun captureMono(done: (ByteArray?) -> Unit) = post {
        if (!NativeCore.isOpen()) { done(null); return@post }
        val px = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)
        NativeCore.lcdMono(px); done(px)
    }

    fun release(key: CalcKey) = post { whenFree { letGo(key) } }

    private fun letGo(key: CalcKey) {
        val since = downAt[key] ?: return
        // The calculator scans its keypad on a timer, so a very short tap can be missed.
        val earliest = since + MIN_HOLD_MICROS
        if (clockMicros >= earliest) up(key) else releaseAt[key] = earliest
    }

    private fun up(key: CalcKey) {
        downAt.remove(key); releaseAt.remove(key)
        NativeCore.key(key.group, key.bit, false)
        log.detail("key up ${key.id}")
        if (key == CalcKey.ENTER && onPrint != null) { printAfter = clockMicros + PRINT_MIN_MICROS; printDeadline = clockMicros + PRINT_MAX_MICROS }
    }

    /** Advance typed keys and the enter printout. Called on the emulator thread after each slice. */
    private fun tick() {
        val k = scriptKey
        if (k != null) {
            if (clockMicros >= scriptUpAt) {
                up(k); scriptKey = null
                scriptWaitSince = clockMicros
                scriptNext = clockMicros + GAP_MICROS
            }
        } else if (script.isNotEmpty() && clockMicros >= scriptNext + (if (script.first() == scriptLast) SAME_KEY_MICROS else 0L)) {
            // Wait for the calculator to be idle (it halts while waiting for a key), but not forever:
            // something busy like a running program still gets its keys.
            if (NativeCore.isIdle() || clockMicros - scriptWaitSince > IDLE_WAIT_MICROS) {
                val next = script.removeFirst()
                down(next); scriptKey = next; scriptLast = next; scriptUpAt = clockMicros + MIN_HOLD_MICROS
            }
        } else if (script.isEmpty() && typing.value) {
            typing.value = false
        }
        if (printAfter >= 0 && clockMicros >= printAfter && scriptKey == null && (NativeCore.isIdle() || clockMicros >= printDeadline)) {
            printAfter = -1
            val px = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H)
            if (NativeCore.lcdMono(px)) try { onPrint?.invoke(px) } catch (t: Throwable) { log.note("print failed: $t") }
        }
    }

    /**
     * Load a ROM or a saved state. [powerOn] presses ON afterwards (a fresh ROM starts off).
     * [done] gets 0 on success, on the emulator thread.
     */
    fun open(path: String, demo: Boolean, powerOn: Boolean, done: (Int) -> Unit = {}) = post {
        downAt.clear(); releaseAt.clear(); script.clear(); scriptKey = null; printAfter = -1; typing.value = false
        heldBack.clear(); redraw.forget()
        val rc = NativeCore.open(path)
        if (rc == 0) {
            // A state saved while a key was down would otherwise have it down for good.
            for (key in CalcKey.entries) NativeCore.key(key.group, key.bit, false)
            if (powerOn) NativeCore.turnOn()
            val m = Machine(NativeCore.model(), NativeCore.osVersion(), demo)
            machine.value = m
            osStatus.value = null
            log.note("opened $path -> ${m.model} OS ${m.osVersion.ifEmpty { "?" }} demo=$demo")
        } else {
            machine.value = null
            osStatus.value = null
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

    fun close() = post { heldBack.clear(); redraw.forget(); NativeCore.close(); machine.value = null; osStatus.value = null; publishLcd(force = true) }

    /**
     * Move the graph to [window]. Acts only while the OS says the graph is on the screen, so a late touch can never
     * write into another screen's memory; the demo is never touched.
     */
    override fun showGraph(window: GraphWindow, final: Boolean): Long = redraw.ask(window, final)

    /** Copy the screen into [out], for tests. */
    fun copyLcd(out: ByteArray) { frame.value.dots.copyInto(out) }

    private fun graphShowing(): GraphView? = if (machine.value?.demo == false && NativeCore.isOpen()) OsMemory.graphView() else null

    private fun loop() {
        var last = System.nanoTime()
        var sinceFrame = 0L; var framedAt = last
        var sinceStatus = 0L
        while (!quit) {
            while (true) { val c = commands.poll() ?: break; try { c() } catch (t: Throwable) { log.note("command failed: $t") } }
            val now = System.nanoTime()
            if (paused || !NativeCore.isOpen()) {
                last = now
                LockSupport.parkNanos(20_000_000L)
                continue
            }
            var micros = ((now - last) / 1000L).coerceIn(0L, MAX_STEP_MICROS)
            last = now
            // A graph under someone's fingers is redrawn as fast as the phone can manage.
            val hurry = redraw.hurry && downAt.isEmpty()
            if (hurry) micros = HURRY_STEP_MICROS
            // While the calculator is working (not halted waiting for a key), give it extra time.
            else if (smartSpeed && busy && script.isEmpty() && scriptKey == null && downAt.isEmpty()) micros *= TURBO
            if (micros > 0) {
                NativeCore.runMicros(micros)
                busy = !NativeCore.isIdle()
                clockMicros += micros
                emulatedMicros = clockMicros
                sinceStatus += micros
                if (releaseAt.isNotEmpty()) for (k in releaseAt.filterValues { it <= clockMicros }.keys.toList()) up(k)
                tick()
                try { redraw.turn(micros, free = downAt.isEmpty() && script.isEmpty() && scriptKey == null) }
                catch (t: Throwable) { log.note("graph redraw failed: $t"); redraw.forget() }
                while (heldBack.isNotEmpty() && !redraw.holding) heldBack.removeFirst()()
                sinceFrame += micros
                // No more often than a phone can show, however fast the calculator is running.
                if (sinceFrame >= FRAME_MICROS && now - framedAt >= FRAME_NANOS) { sinceFrame = 0; framedAt = now; publishLcd(force = false) }
                if (sinceStatus >= STATUS_MICROS && !hurry) { sinceStatus = 0; readStatus() }
            }
            if (!hurry) LockSupport.parkNanos(4_000_000L)
        }
        NativeCore.close()
    }

    private var busy = false

    private fun readStatus() {
        val m = machine.value
        if (m == null || m.demo) { if (osStatus.value != null) osStatus.value = null; return }
        val cx = OsMemory.context()
        val st = OsStatus(cx, menu = cx == OsMemory.CX_GRAPH && !OsMemory.graphOnScreen(), graph = OsMemory.graphView())
        if (st != osStatus.value) { osStatus.value = st; log.detail("os: ${st.name} ${st.graph ?: ""}") }
    }

    private fun publishLcd(force: Boolean, withoutCursor: Boolean = false) {
        // While the graph is being redrawn for someone's fingers, the last finished picture stays.
        if (redraw.holding) return
        val on = if (NativeCore.isOpen()) NativeCore.lcdGray(scratch) else { scratch.fill(0); false }
        val graph = if (on) graphShowing() else null
        if (withoutCursor && graph != null) OsMemory.wipeCursor(scratch, graph.area)
        val was = frame.value
        if (!force && on == was.on && graph == was.graph && redraw.answered == was.answered && scratch.contentEquals(was.dots)) return
        frame.value = LcdFrame(scratch.copyOf(), on, graph, redraw.answered)
    }

    companion object {
        const val MIN_HOLD_MICROS = 60_000L
        const val MAX_STEP_MICROS = 50_000L
        const val FRAME_MICROS = 16_000L
        const val FRAME_NANOS = 7_000_000L
        const val GAP_MICROS = 30_000L
        /** The OS takes the same key again only after it has been up for about 50 ms: with less, 100 arrives as 10. */
        const val SAME_KEY_MICROS = 40_000L
        const val TURBO = 4L
        const val HURRY_STEP_MICROS = 4_000L
        const val STATUS_MICROS = 250_000L
        const val IDLE_WAIT_MICROS = 400_000L
        const val PRINT_MIN_MICROS = 80_000L
        const val PRINT_MAX_MICROS = 3_000_000L
        const val MAX_SCRIPT = 2000
    }
}
