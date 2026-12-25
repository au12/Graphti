package com.au12.graphti

import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.DebugLog
import com.au12.graphti.core.Emulator
import com.au12.graphti.core.NativeCore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Drives the real core through the same Kotlin classes the app uses, with the built-in demo ROM. */
class EmulatorTest {
    private val dir = File(System.getProperty("java.io.tmpdir"), "graphti-emulator-test").apply { mkdirs() }
    private val rom = File(dir, "demo.rom")
    private val state = File(dir, "auto.sav")
    private val log = DebugLog()
    private lateinit var emulator: Emulator

    @Before fun setUp() {
        state.delete()
        emulator = Emulator(log)
        emulator.start()
        run { NativeCore.writeDemoRom(rom.path) }
    }

    @After fun tearDown() { emulator.shutdown() }

    private fun <T> run(block: () -> T): T {
        val latch = CountDownLatch(1); var result: Result<T>? = null
        emulator.post { result = runCatching(block); latch.countDown() }
        assertTrue("emulator thread did not answer", latch.await(10, TimeUnit.SECONDS))
        return result!!.getOrThrow()
    }

    private fun open(path: String, powerOn: Boolean): Int {
        val latch = CountDownLatch(1); var rc = -1
        emulator.open(path, demo = true, powerOn = powerOn) { rc = it; latch.countDown() }
        assertTrue(latch.await(10, TimeUnit.SECONDS))
        return rc
    }

    private fun waitFor(what: String, seconds: Long = 10, condition: () -> Boolean) {
        val end = System.nanoTime() + seconds * 1_000_000_000L
        while (System.nanoTime() < end) { if (condition()) return; Thread.sleep(10) }
        throw AssertionError("timed out waiting for $what\n${log.dump()}")
    }

    private fun screen() = ByteArray(NativeCore.LCD_W * NativeCore.LCD_H).also { emulator.copyLcd(it) }
    private fun lit(px: ByteArray) = px.count { (it.toInt() and 0xFF) > 96 }
    /** Middle of the demo program's box for a key. */
    private fun boxLit(px: ByteArray, key: CalcKey) = (px[(11 + key.group * 7 + 3) * NativeCore.LCD_W + 16 + (7 - key.bit) * 8 + 3].toInt() and 0xFF) > 96

    /** Any darkening at all in the key's box: the screen blends recent frames, so a short press shows faintly. */
    private fun trace(px: ByteArray, key: CalcKey) = (px[(11 + key.group * 7 + 3) * NativeCore.LCD_W + 16 + (7 - key.bit) * 8 + 3].toInt() and 0xFF) > (px[0].toInt() and 0xFF) + 8

    @Test fun badFileIsRejected() {
        assertTrue(open(File(dir, "missing.rom").path, powerOn = true) != 0)
        assertNull(emulator.machine.value)
    }

    @Test fun bootsAndShowsTheScreen() {
        assertEquals(0, open(rom.path, powerOn = true))
        val m = emulator.machine.value
        assertNotNull(m); assertEquals("TI-84 Plus", m!!.model); assertTrue(m.demo)
        emulator.resume()
        waitFor("the demo screen") { emulator.lcdOn && lit(screen()) > 500 }
    }

    @Test fun everyKeyReachesTheCalculator() {
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        for (key in CalcKey.entries) {
            if (key == CalcKey.ON) continue                    // ON is not part of the scanned matrix
            assertTrue("${key.id} lit before press", !boxLit(screen(), key))
            emulator.press(key)
            waitFor("${key.id} down") { boxLit(screen(), key) }
            emulator.release(key)
            waitFor("${key.id} up") { !boxLit(screen(), key) }
        }
    }

    @Test fun aQuickTapIsStillSeen() {
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        var seen = false
        val watcher = Thread { val end = System.nanoTime() + 3_000_000_000L; while (System.nanoTime() < end && !seen) { if (trace(screen(), CalcKey.N5)) seen = true; Thread.sleep(2) } }
        watcher.start()
        emulator.press(CalcKey.N5); emulator.release(CalcKey.N5)   // released at once
        watcher.join()
        assertTrue("a press and immediate release never showed", seen)
        waitFor("5 up") { !boxLit(screen(), CalcKey.N5) }
    }

    @Test fun twoKeysAtOnce() {
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        emulator.press(CalcKey.SECOND); emulator.press(CalcKey.ENTER)
        waitFor("both keys down") { val s = screen(); boxLit(s, CalcKey.SECOND) && boxLit(s, CalcKey.ENTER) }
        emulator.release(CalcKey.SECOND); emulator.release(CalcKey.ENTER)
        waitFor("both keys up") { val s = screen(); !boxLit(s, CalcKey.SECOND) && !boxLit(s, CalcKey.ENTER) }
    }

    @Test fun pausedMeansStopped() {
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        emulator.pause()
        Thread.sleep(100)
        emulator.press(CalcKey.N7)
        Thread.sleep(300)
        assertTrue("screen changed while paused", !boxLit(screen(), CalcKey.N7))
        emulator.resume()
        waitFor("7 down after resume") { boxLit(screen(), CalcKey.N7) }
        emulator.release(CalcKey.N7)
    }

    @Test fun typedKeysArePressedInOrder() {
        log.enabled = true
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        val keys = com.au12.graphti.core.KeyScript.parse("sin(A)+2").keys
        assertEquals(listOf(CalcKey.SIN, CalcKey.ALPHA, CalcKey.MATH, CalcKey.RPAREN, CalcKey.ADD, CalcKey.N2), keys)
        emulator.type(keys)
        waitFor("typing to start") { emulator.typing.value }
        waitFor("typing to finish", 20) { !emulator.typing.value }
        val downs = log.dump().lines().mapNotNull { Regex("key down (\\S+)").find(it)?.groupValues?.get(1) }
        assertEquals(keys.map { it.id }, downs)
        val ups = log.dump().lines().count { "key up " in it }
        assertEquals("every typed key is let go", keys.size, ups)
    }

    @Test fun enterPrintsTheScreen() {
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        val prints = java.util.concurrent.CopyOnWriteArrayList<ByteArray>()
        emulator.onPrint = { prints += it }
        emulator.press(CalcKey.ENTER); emulator.release(CalcKey.ENTER)
        // The demo program never waits for a key, so the print comes at the time limit.
        waitFor("a printout", 10) { prints.isNotEmpty() }
        assertEquals(NativeCore.LCD_W * NativeCore.LCD_H, prints.first().size)
        assertTrue("the printout has the screen on it", prints.first().count { it.toInt() != 0 } > 500)
        emulator.press(CalcKey.N1); emulator.release(CalcKey.N1)
        Thread.sleep(500)
        assertEquals("only enter prints", 1, prints.size)
    }

    @Test fun smartSpeedRunsAheadWhileBusy() {
        assertEquals(0, open(rom.path, powerOn = true))
        // The demo program never halts, so to the emulator it is always busy.
        fun measure(on: Boolean): Double {
            emulator.smartSpeed = on
            emulator.resume()
            Thread.sleep(200)
            val e0 = emulator.emulatedMicros; val t0 = System.nanoTime()
            Thread.sleep(1000)
            val ratio = (emulator.emulatedMicros - e0) / ((System.nanoTime() - t0) / 1000.0)
            emulator.pause(); Thread.sleep(100)
            return ratio
        }
        val real = measure(false)
        val fast = measure(true)
        assertTrue("real speed should be about 1x, was $real", real in 0.8..1.2)
        assertTrue("smart speed should run well ahead, was $fast", fast > 2.5)
    }

    @Test fun windowRoundTripsThroughMemory() {
        assertEquals(0, open(rom.path, powerOn = true))
        val w = com.au12.graphti.core.GraphWindow(-6.5, 12.25, -3.0, 4.0)
        val back = run {
            com.au12.graphti.core.OsMemory.writeWindow(w)
            com.au12.graphti.core.OsMemory.readWindow()
        }
        assertEquals(w, back)
        assertEquals("graphDraw is set", 1, run { NativeCore.peek(com.au12.graphti.core.OsMemory.GRAPH_FLAGS) and 1 })
    }

    @Test fun graphGestureNeverTouchesTheDemo() {
        assertEquals(0, open(rom.path, powerOn = true))
        val before = run { NativeCore.peekBlock(com.au12.graphti.core.OsMemory.XMIN, 36)!!.toList() }
        emulator.resume()
        val ticket = emulator.showGraph(com.au12.graphti.core.GraphWindow(-5.0, 5.0, -5.0, 5.0), final = true)
        waitFor("the ask to be turned down") { emulator.frame.value.answered >= ticket }
        assertEquals(before, run { NativeCore.peekBlock(com.au12.graphti.core.OsMemory.XMIN, 36)!!.toList() })
        assertNull("no OS status with the demo", emulator.osStatus.value)
    }

    @Test fun sendingChecksTheFileFirst() {
        assertEquals(0, open(rom.path, powerOn = true))
        val list = File(dir, "L1.8xl").apply { writeBytes(com.au12.graphti.core.CalcFiles.realList(1, listOf(1.0, 2.0, 3.0))) }
        val junk = File(dir, "junk.8xp").apply { writeText("not a calculator file") }
        fun send(f: File): Int { val l = CountDownLatch(1); var rc = 99; emulator.sendFile(f.path) { rc = it; l.countDown() }; assertTrue(l.await(30, TimeUnit.SECONDS)); return rc }
        assertEquals("a ROM is never sent", -2, send(rom))
        assertEquals("junk is not a calculator file", 8, send(junk))
        // The demo program doesn't answer the link, so a good file times out instead of hanging.
        val rc = send(list)
        assertTrue("a valid list gets past the check and fails only at the link (got $rc)", rc in setOf(1, 2, 9))
        val vars = CountDownLatch(1); var got: List<com.au12.graphti.core.CalcVar>? = listOf()
        emulator.listVars { got = it; vars.countDown() }
        assertTrue(vars.await(10, TimeUnit.SECONDS))
        assertNull("the demo has no variable table", got)
    }

    @Test fun savedStateComesBack() {
        assertEquals(0, open(rom.path, powerOn = true))
        emulator.resume()
        waitFor("the demo screen") { lit(screen()) > 500 }
        run { NativeCore.poke(0xD123, 0xA7) }
        val latch = CountDownLatch(1); var rc = -1
        emulator.saveState(state.path) { rc = it; latch.countDown() }
        assertTrue(latch.await(10, TimeUnit.SECONDS)); assertEquals(0, rc)
        assertTrue(state.length() > 100_000)
        run { NativeCore.poke(0xD123, 0x00) }
        assertEquals(0, open(state.path, powerOn = false))
        assertEquals(0xA7, run { NativeCore.peek(0xD123) })
        waitFor("the screen after restore") { lit(screen()) > 500 }
    }
}
