package com.au12.graphti.core

import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** What [GraphRedraw] needs of the calculator. The tests have a stand-in with the OS's habits. */
interface GraphCalc {
    /** The graph on the screen, or null when something else (a menu, another screen, nothing) is showing. */
    fun showing(): GraphView?
    /** The OS still has the graph to finish: it is plotting, or was stopped part way. */
    fun unfinished(): Boolean
    /** The processor is halted, waiting for a key. */
    fun idle(): Boolean
    fun tracing(): Boolean
    /** Set the window and mark the graph as needing a redraw. */
    fun setWindow(w: GraphWindow)
    fun key(key: CalcKey, down: Boolean)
}

/**
 * Gets the calculator to redraw the graph for the window the fingers chose.
 *
 * The OS plots slowly and takes the window only when a plot starts. Written half way through one, a new window is
 * lost: the OS finishes the old picture and calls it up to date, and from then on the picture and the window
 * disagree. So there is one redraw at a time, a plot is finished or stopped with ON (as a person would) before
 * the window is touched again, and the picture already on show is kept until a finished one can replace it.
 *
 * [ask] may be called from any thread. Everything else runs on the emulator thread. [show] is called when what is on
 * the calculator's screen should be put on show; its argument is true to leave out the cursor and coordinates.
 */
class GraphRedraw(
    private val calc: GraphCalc,
    private val show: (withoutCursor: Boolean) -> Unit,
    private val wall: () -> Long = System::nanoTime,
    private val note: (String) -> Unit = {},
    private val detail: (String) -> Unit = {},
) {
    private class Ask(val ticket: Long, val window: GraphWindow, val final: Boolean, val at: Long)
    private enum class Step { REST, STOPPING, PRESSING, PLOTTING, SETTLING }

    private val tickets = AtomicLong(0)
    private val newest = AtomicReference<Ask?>(null)

    /** Every ask up to this ticket has been drawn, overtaken by a later one, or turned down. */
    @Volatile var answered = 0L; private set

    private var step = Step.REST
    private var clock = 0L                   // emulated microseconds
    private var since = 0L                   // when this step began
    private var idleFor = 0L                 // how long the calculator has been waiting for a key
    private var blocked = false              // an ask is waiting for the user to let go of a key
    private var job: Ask? = null             // what is being drawn
    private var before: GraphWindow? = null  // the window it replaces
    private var began = 0L; private var beganAt = 0L      // when it was started, in emulated time and in real time
    private var pressed: CalcKey? = null
    private var redrawKey = CalcKey.GRAPH
    private var stops = 0
    private var again = false                // the redraw key has been tried twice
    private var overdue = false              // a slow plot: show it as it goes
    private var busySince: Long? = null      // wall time since which the calculator has been too busy to start
    private var tracing: Boolean? = null     // whether TRACE was on when the fingers took over; null between touches

    /** The picture on show stays until this redraw is finished. */
    val holding get() = step != Step.REST && !overdue

    /** There is a redraw to get done: run the calculator as fast as the phone can. */
    val hurry: Boolean get() {
        val ask = newest.get() ?: return false
        return (step != Step.REST || (ask.ticket > answered && !blocked)) && wall() - ask.at < HURRY_NANOS
    }

    /**
     * Ask for the graph at [window]. While fingers are down ([final] false) an ask may be passed over for a newer one;
     * the last one, when they lift, is always drawn. Returns a ticket: once [answered] has reached it, what the
     * calculator shows is the answer.
     */
    fun ask(window: GraphWindow, final: Boolean): Long {
        val ticket = tickets.incrementAndGet()
        newest.set(Ask(ticket, window, final, wall()))
        return ticket
    }

    /** Drop everything asked for: the calculator was swapped for another one or closed, or a redraw went wrong. */
    fun forget() { runCatching { release() }; pressed = null; rest(); answered = tickets.get() }

    /** One turn, after the calculator has run for [ran] microseconds. [free] is false while keys are held or being typed. */
    fun turn(ran: Long, free: Boolean) {
        clock += ran
        idleFor = if (calc.idle()) idleFor + ran else 0L
        val ask = newest.get() ?: return
        when (step) {
            Step.REST -> if (ask.ticket > answered) start(ask, free)

            Step.STOPPING -> when {
                pressed != null -> if (clock - since >= PRESS) { release(); since = clock }
                idleFor >= IDLE -> { step = Step.REST; start(ask, free) }
                clock - since > STOP_WAIT -> if (stops < 3) stop() else { step = Step.PLOTTING; since = clock }   // let it finish by itself
            }

            Step.PRESSING -> if (clock - since >= PRESS) { release(); step = Step.PLOTTING; since = clock }

            Step.PLOTTING -> plotting(ask)

            // The screen blends the last few frames, so let the finished picture come fully up first.
            Step.SETTLING -> if (clock - since >= SETTLE) {
                job?.let {
                    if (it.final) detail("graph redrawn in %d ms, %d ms of the calculator's time".format((wall() - beganAt) / 1_000_000, (clock - began) / 1_000))
                    answer(it)
                }
                step = Step.REST; overdue = false; job = null
                show(false)
            }
        }
    }

    private fun plotting(ask: Ask) {
        val drawing = job
        if (idleFor < IDLE) {
            val elsewhere = ask.final && drawing != null && ask.window != drawing.window
            if (elsewhere && stops < 3 && calc.unfinished()) stop()            // the fingers lifted somewhere else
            else if (!overdue && ask.final && wall() - ask.at > PATIENCE_NANOS) {
                // A slow graph. Show it being plotted, the way the calculator would.
                overdue = true
                if (drawing != null) answer(drawing)
                show(false)
            }
            return
        }
        when {
            drawing == null -> { step = Step.REST; overdue = false }           // the user's own plot, which couldn't be stopped
            calc.showing() == null -> {                                        // an error screen, say
                if (!overdue) before?.let { calc.setWindow(it) }               // don't leave it with a window it refused
                giveUp("the calculator left the graph")
            }
            !calc.unfinished() -> { step = Step.SETTLING; since = clock }
            overdue -> giveUp("the plot was stopped")
            clock - since > NOTICE -> if (!again) { again = true; press() } else giveUp("the calculator didn't redraw")
        }
    }

    private fun start(ask: Ask, free: Boolean) {
        val now = calc.showing()
        blocked = now != null && !free
        if (now == null) { giveUp("the graph isn't showing"); return }
        if (blocked) return                                          // a key is held or being typed: wait for it
        if (idleFor < IDLE) {
            // Busy. A plot of the user's own can be stopped; anything else (a key, a CALC result) is left to finish.
            val waiting = busySince ?: wall().also { busySince = it }
            if (calc.unfinished()) { stops = 0; stop() }
            else if (wall() - waiting > PATIENCE_NANOS) giveUp("the calculator is busy")
            return
        }
        busySince = null
        if (tracing == null) tracing = calc.tracing()
        val there = !calc.unfinished() && now.window.matches(ask.window, now.area)
        val retrace = ask.final && tracing == true
        if (there && !(retrace && !calc.tracing())) { answer(ask); show(false); return }

        job = ask; before = now.window; again = false; overdue = false; stops = 0; began = clock; beganAt = wall()
        if (!calc.unfinished()) show(true)                           // the picture that stays up meanwhile
        redrawKey = if (retrace) CalcKey.TRACE else CalcKey.GRAPH
        if (!there) calc.setWindow(ask.window)
        press()
    }

    private fun press() { hold(redrawKey); step = Step.PRESSING; since = clock }
    private fun stop() { stops++; hold(CalcKey.ON); step = Step.STOPPING; since = clock }
    private fun hold(key: CalcKey) { pressed = key; calc.key(key, true) }
    private fun release() { pressed?.let { calc.key(it, false) }; pressed = null }

    private fun answer(ask: Ask) {
        // A later ask for the same window is answered by the same picture, unless TRACE has still to be put back.
        val last = newest.get() ?: ask
        val done = if (last.window == ask.window && !(last.final && !ask.final && tracing == true)) last else ask
        answered = maxOf(answered, done.ticket)
        if (done.final) tracing = null
    }

    /** Leave the calculator as it is and answer everything asked so far. */
    private fun giveUp(why: String) {
        note("graph not redrawn: $why")
        release(); rest()
        newest.get()?.let { answered = maxOf(answered, it.ticket) }
        show(false)
    }

    private fun rest() { step = Step.REST; job = null; before = null; overdue = false; blocked = false; busySince = null; tracing = null; stops = 0 }

    companion object {
        // Emulated microseconds.
        const val PRESS = 60_000L            // how long a key is held
        const val IDLE = 12_000L             // halted this long means waiting for a key; mid-plot it never halts for more than 2 ms
        const val NOTICE = 150_000L          // to react to a key
        const val STOP_WAIT = 250_000L
        const val SETTLE = 130_000L
        // Real time.
        const val PATIENCE_NANOS = 1_200_000_000L
        const val HURRY_NANOS = 6_000_000_000L
    }
}
