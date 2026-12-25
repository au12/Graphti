package com.au12.graphti

import com.au12.graphti.core.CalcKey
import com.au12.graphti.core.GraphArea
import com.au12.graphti.core.GraphCalc
import com.au12.graphti.core.GraphRedraw
import com.au12.graphti.core.GraphView
import com.au12.graphti.core.GraphWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * A calculator with the operating system's habits, as measured on a TI-84 Plus with OS 2.55MP:
 * it takes the window when a plot starts and calls the picture up to date when it ends, whatever the window
 * says by then; ON stops a plot and leaves it unfinished; a waiting 2nd turns GRAPH into TABLE.
 */
class StandInCalc(var plotMicros: Long = 2_300_000L) : GraphCalc {
    enum class On { GRAPH, MENU, TABLE, ERROR }
    var on = On.GRAPH
    /** The window variables. */
    var vars = GraphWindow(-10.0, 10.0, -10.0, 10.0)
    /** The window the picture on the screen was plotted for. */
    var drawn = vars
    var unfinished = false
    var trace = false
    var refuses: (GraphWindow) -> Boolean = { false }
    var deafFor = 0                                   // ignore this many presses
    var plotting: Long? = null; private set           // microseconds left
    val down = LinkedHashMap<CalcKey, Long>()
    val pressed = ArrayList<CalcKey>()
    private val seen = HashSet<CalcKey>()
    private var waiting: CalcKey? = null
    private var thinking = 0L
    private var plotFor = vars

    fun plot() { plotFor = vars; plotting = plotMicros; unfinished = true }

    fun run(micros: Long) {
        for (k in down.keys) down[k] = down[k]!! + micros
        val left = plotting
        if (left != null) {
            if (CalcKey.ON !in seen && (down[CalcKey.ON] ?: 0L) >= 10_000L) { seen += CalcKey.ON; if (deafFor > 0) deafFor-- else { plotting = null; drawn = plotFor; thinking = 40_000L; return } }
            if (left > micros) plotting = left - micros
            else { plotting = null; unfinished = false; drawn = plotFor; waiting?.let { act(it) }; waiting = null }
        } else if (thinking > 0) thinking -= micros
        for ((k, t) in down.entries.toList()) if (k != CalcKey.ON && k !in seen && t >= 10_000L) { seen += k; if (deafFor > 0) deafFor-- else if (plotting != null) waiting = k else act(k) }
    }

    private fun act(k: CalcKey) {
        thinking = 3_000L
        if (on == On.ERROR) return
        when (k) {
            CalcKey.GRAPH, CalcKey.TRACE -> { on = On.GRAPH; trace = k == CalcKey.TRACE; if (refuses(vars)) on = On.ERROR else if (unfinished) plot() }
            CalcKey.MODE -> on = On.MENU
            else -> {}
        }
    }

    override fun showing() = if (on == On.GRAPH) GraphView(vars, GraphArea.FULL) else null
    override fun unfinished() = unfinished
    override fun idle() = plotting == null && thinking <= 0
    override fun tracing() = trace
    override fun setWindow(w: GraphWindow) { check(plotting == null) { "the window was changed in the middle of a plot" }; vars = w; unfinished = true }
    override fun key(key: CalcKey, down: Boolean) { if (down) { check(key !in this.down); this.down[key] = 0L; seen -= key; pressed += key } else check(this.down.remove(key) != null) { "$key let go but never pressed" } }
}

class GraphRedrawTest {
    private val std = GraphWindow(-10.0, 10.0, -10.0, 10.0)
    private fun right(dots: Int) = GraphWindow(-10 + dots * 20 / 94.0, 10 + dots * 20 / 94.0, -10.0, 10.0)

    /** The redraw and a calculator, run together with a wall clock that goes [speed] times slower than the emulated one. */
    private class Rig(val calc: StandInCalc = StandInCalc(), val speed: Long = 20) {
        class Shown(val drawn: GraphWindow, val window: GraphWindow, val plotting: Boolean, val answered: Long, val withoutCursor: Boolean)
        val shows = ArrayList<Shown>(); val notes = ArrayList<String>()
        var nanos = 1L; var free = true
        lateinit var redraw: GraphRedraw
        init { redraw = GraphRedraw(calc, { shows += Shown(calc.drawn, calc.vars, calc.plotting != null, redraw.answered, it) }, { nanos }, { notes += it }) }
        fun turn(n: Int = 1) = repeat(n) { calc.run(STEP); nanos += STEP * 1000 / speed; redraw.turn(STEP, free) }
        fun untilAnswered(ticket: Long, limit: Int = 20_000) { var n = 0; while (redraw.answered < ticket) { turn(); check(++n < limit) { "never answered: $notes" } } }
        companion object { const val STEP = 4_000L }
    }

    @Test fun drawsWhatIsAskedFor() {
        val rig = Rig(); rig.turn(10)
        val t = rig.redraw.ask(right(7), final = true)
        assertTrue("runs flat out", rig.redraw.hurry)
        rig.untilAnswered(t)
        assertEquals(right(7), rig.calc.drawn); assertFalse(rig.calc.unfinished)
        assertEquals(listOf(CalcKey.GRAPH), rig.calc.pressed); assertTrue(rig.calc.down.isEmpty())
        assertEquals("the old picture, then the new one", listOf(std, right(7)), rig.shows.map { it.drawn })
        assertTrue("never a half-drawn one", rig.shows.none { it.plotting })
        rig.turn(5); assertFalse("and rests", rig.redraw.hurry || rig.redraw.holding)
    }

    /** What broke 0.7.1: another drag while the last one is still being drawn. */
    @Test fun asksDuringARedrawAreNotLost() {
        val rig = Rig(); rig.turn(10)
        rig.redraw.ask(right(5), final = true); rig.turn(100)
        assertTrue("half way", rig.calc.plotting != null)
        val t = rig.redraw.ask(right(12), final = true)
        rig.untilAnswered(t)
        assertEquals("the picture is for the last ask", right(12), rig.calc.drawn); assertEquals(rig.calc.vars, rig.calc.drawn)
        assertTrue("the first plot was stopped, not waited for", CalcKey.ON in rig.calc.pressed)
        assertTrue(rig.shows.none { it.plotting })
    }

    @Test fun whileFingersMovePlotsAreFinishedAndTheNewestWins() {
        val rig = Rig(); rig.turn(10); var last = 0L
        for (i in 1..400) { last = rig.redraw.ask(right(i / 8), final = false); rig.turn(8) }
        assertTrue("some were shown on the way", rig.shows.map { it.drawn }.distinct().size > 4)
        assertFalse("without stopping any", CalcKey.ON in rig.calc.pressed)
        last = rig.redraw.ask(right(51), final = true); rig.untilAnswered(last)
        assertEquals(right(51), rig.calc.drawn)
        assertTrue(rig.shows.none { it.plotting })
        assertTrue("each picture goes with its own window", rig.shows.all { it.drawn == it.window })
    }

    @Test fun theUsersOwnPlotIsStoppedFirst() {
        val rig = Rig(StandInCalc(plotMicros = 60_000_000L)); rig.calc.vars = right(3); rig.calc.plot(); rig.turn(50)
        val t = rig.redraw.ask(right(9), final = true); rig.calc.plotMicros = 2_000_000L
        rig.untilAnswered(t)
        assertEquals(right(9), rig.calc.drawn); assertEquals(CalcKey.ON, rig.calc.pressed.first())
    }

    @Test fun aSlowPlotIsShownAsItGoes() {
        val rig = Rig(StandInCalc(plotMicros = 200_000_000L)); rig.turn(10)
        val t = rig.redraw.ask(right(4), final = true)
        rig.untilAnswered(t)
        assertTrue("shown half drawn", rig.shows.last().plotting); assertFalse("and the screen is live", rig.redraw.holding)
        assertEquals("after a second or so", 1.2, rig.nanos / 1e9, 0.2)
        // A new drag meanwhile takes over.
        rig.calc.plotMicros = 1_000_000L
        val u = rig.redraw.ask(right(8), final = true); rig.untilAnswered(u)
        assertEquals(right(8), rig.calc.drawn); assertFalse(rig.calc.unfinished)
    }

    @Test fun waitsForKeysToBeLetGo() {
        val rig = Rig(); rig.free = false; rig.turn(10)
        val t = rig.redraw.ask(right(4), final = true); rig.turn(200)
        assertTrue("nothing pressed over a held key", rig.calc.pressed.isEmpty()); assertFalse("and no fast forward, or it would repeat", rig.redraw.hurry)
        rig.free = true; rig.untilAnswered(t); assertEquals(right(4), rig.calc.drawn)
    }

    @Test fun neverActsOnAnotherScreen() {
        for (on in listOf(StandInCalc.On.MENU, StandInCalc.On.TABLE)) {
            val rig = Rig(); rig.calc.on = on; rig.turn(10)
            val t = rig.redraw.ask(right(4), final = true); rig.turn(5)
            assertTrue("answered", rig.redraw.answered >= t); assertTrue("no keys", rig.calc.pressed.isEmpty()); assertEquals("no window", std, rig.calc.vars)
        }
    }

    @Test fun missedKeysAreTriedAgain() {
        val graph = Rig(); graph.turn(10); graph.calc.deafFor = 1
        graph.untilAnswered(graph.redraw.ask(right(4), final = true)); assertEquals(right(4), graph.calc.drawn)
        val deaf = Rig(); deaf.turn(10); deaf.calc.deafFor = 99
        deaf.untilAnswered(deaf.redraw.ask(right(4), final = true)); assertTrue("gives up in the end", deaf.notes.isNotEmpty()); assertTrue(deaf.calc.down.isEmpty())
        val stop = Rig(); stop.calc.plot(); stop.turn(20); stop.calc.deafFor = 1
        stop.untilAnswered(stop.redraw.ask(right(6), final = true)); assertEquals(right(6), stop.calc.drawn)
    }

    @Test fun aWindowTheOsRefusesIsTakenBack() {
        val rig = Rig(); rig.turn(10); rig.calc.refuses = { it.xmin > 5 }
        rig.untilAnswered(rig.redraw.ask(GraphWindow(6.0, 7.0, 0.0, 1.0), final = true))
        assertEquals("the old window is back", std, rig.calc.vars); assertFalse(rig.redraw.holding)
    }

    @Test fun traceIsPutBackAtTheEnd() {
        val rig = Rig(); rig.calc.trace = true; rig.turn(10)
        for (i in 1..120) { rig.redraw.ask(right(i / 4), final = false); rig.turn(8) }
        assertTrue("plain redraws on the way", CalcKey.TRACE !in rig.calc.pressed)
        rig.turn(1000)                                                             // resting: the picture has caught up
        rig.untilAnswered(rig.redraw.ask(right(30), final = true))
        assertTrue("tracing again", rig.calc.trace); assertEquals(right(30), rig.calc.drawn)
        // The next touch starts from scratch.
        rig.calc.trace = false; rig.untilAnswered(rig.redraw.ask(right(33), final = true)); assertFalse(rig.calc.trace)
    }

    @Test fun backWhereItStartedNeedsNoRedraw() {
        val rig = Rig(); rig.turn(10)
        val t = rig.redraw.ask(std, final = true); rig.turn(3)
        assertTrue(rig.redraw.answered >= t); assertTrue(rig.calc.pressed.isEmpty())
    }

    @Test fun aSwappedCalculatorEndsIt() {
        val rig = Rig(); rig.turn(10); val t = rig.redraw.ask(right(4), final = true); rig.turn(30)
        rig.redraw.forget(); rig.calc.pressed.clear(); rig.turn(50)
        assertTrue(rig.redraw.answered >= t); assertFalse(rig.redraw.holding || rig.redraw.hurry); assertTrue(rig.calc.pressed.isEmpty())
    }

    /** Whatever happens in whatever order: nothing is written mid-plot, no key is left down, everything is answered, and the picture ends up right. */
    @Test fun anythingInAnyOrder() {
        for (seed in 1..400) {
            val r = Random(seed); val rig = Rig(StandInCalc(plotMicros = r.nextLong(50_000L, 6_000_000L)), speed = r.nextLong(1, 60)); rig.turn(r.nextInt(20))
            var last = 0L; var want = std
            repeat(r.nextInt(3, 40)) {
                when (r.nextInt(12)) {
                    0 -> rig.free = false
                    1, 2 -> rig.free = true
                    3 -> if (rig.calc.plotting == null) rig.calc.on = StandInCalc.On.MENU
                    4, 5 -> if (rig.calc.on == StandInCalc.On.MENU) rig.calc.on = StandInCalc.On.GRAPH
                    6 -> rig.calc.deafFor = r.nextInt(2)
                    7 -> if (rig.calc.plotting == null && rig.calc.on == StandInCalc.On.GRAPH && !rig.redraw.holding) rig.calc.plot()
                    else -> { want = right(r.nextInt(-40, 40)); last = rig.redraw.ask(want, final = r.nextBoolean()) }
                }
                rig.turn(r.nextInt(1, 300))
            }
            rig.free = true; rig.calc.on = StandInCalc.On.GRAPH; rig.calc.deafFor = 0
            want = right(r.nextInt(-40, 40)); last = rig.redraw.ask(want, final = true)
            rig.untilAnswered(last); var n = 0; while (rig.redraw.holding || rig.calc.plotting != null) { rig.turn(); check(++n < 20_000) }
            rig.turn(60)
            assertEquals("seed $seed ${rig.notes}", want, rig.calc.drawn); assertEquals("seed $seed", want, rig.calc.vars)
            assertTrue("seed $seed: keys down ${rig.calc.down.keys}", rig.calc.down.isEmpty())
        }
    }
}
