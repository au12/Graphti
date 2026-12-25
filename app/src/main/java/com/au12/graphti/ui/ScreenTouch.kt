package com.au12.graphti.ui

import com.au12.graphti.core.GraphFingers
import com.au12.graphti.core.GraphView
import com.au12.graphti.core.GraphWindow
import com.au12.graphti.core.LcdFrame
import kotlin.math.abs
import kotlin.math.hypot

/** Where the fingers have put the graph. It applies until the calculator has answered [ticket]. */
class GraphHold(val window: GraphWindow, val ticket: Long)

/** One finger on the calculator's screen, in screen dots. */
class Touch(val id: Long, val x: Double, val y: Double, val kind: Kind) {
    /** [LOST] is a touch Android took away, for a swipe home or back, say. It is not the end of a gesture but the undoing of one. */
    enum class Kind { DOWN, MOVE, UP, LOST }
}

/**
 * What touches on the calculator's screen mean. Two quick taps open the desk. On a graph, dragging pans and
 * pinching zooms: the picture follows the fingers from the first movement, and the calculator is asked to draw
 * the real thing as they go and again when they lift.
 *
 * Positions arrive in screen dots, already read through the screen as it was laid out (LcdGeometry), so nothing
 * here depends on the phone.
 */
class ScreenTouch(
    private val frame: () -> LcdFrame,
    private val ask: (window: GraphWindow, final: Boolean) -> Long,
    private val show: (GraphHold?) -> Unit,
    private val doubleTap: () -> Unit,
    private val say: (String) -> Unit = {},
) {
    /** Pan and zoom are switched on. */
    var graphs = true
    /** How far a finger may wander, in dots, and still be tapping. */
    var slop = 2.5
    /** How long after one tap the next may land and make it a double-tap, and how far away. */
    var doubleTapMillis = 300L
    var doubleTapReach = 15.0

    private val down = HashSet<Long>()                 // every finger on the screen
    private val fingers = GraphFingers()               // the ones holding the graph
    private var hold: GraphHold? = null
    private var before: GraphHold? = null              // what was on show when the first finger landed
    private var spoilt = false                         // this touch is over as far as the graph goes; wait for every finger to lift

    private var landedAt = 0L; private var landedX = 0.0; private var landedY = 0.0
    private var wandered = false                       // moved too far, or with too many fingers, to be a tap
    private var second = false                         // landed soon enough after a tap to make it a double-tap
    private var asked = false; private var lastAsked: GraphWindow? = null
    private var tapAt: Long? = null; private var tapX = 0.0; private var tapY = 0.0

    operator fun contains(id: Long) = id in down

    /** A finger landing a little outside the screen still counts as the second one of a pinch. */
    fun mayJoin(time: Long) = fingers.count == 1 && time - landedAt < JOIN_MILLIS

    /** Everything that happened at one moment, all fingers together. */
    fun event(touches: List<Touch>, time: Long) {
        for (t in touches) if (t.kind == Touch.Kind.MOVE || t.kind == Touch.Kind.UP) {
            fingers.place(t.id, t.x, t.y)
            if (hypot(t.x - landedX, t.y - landedY) > slop) wandered = true
        }
        follow(time)
        if (touches.any { it.kind == Touch.Kind.LOST }) { lost(); return }
        for (t in touches) if (t.kind == Touch.Kind.UP) lift(t, time)
        for (t in touches) if (t.kind == Touch.Kind.DOWN) land(t, time)
    }

    /** Android took the touches away, or the faceplate changed shape under them: put the graph back as it was. */
    fun lost() {
        if (fingers.count > 0) {
            if (asked) put(fingers.start, final = true) else set(before)
            fingers.letGo()
        }
        down.clear(); spoilt = false; tapAt = null; second = false
    }

    private fun land(t: Touch, time: Long) {
        if (down.isEmpty()) {
            val last = tapAt
            second = last != null && time - last in MIN_GAP_MILLIS..doubleTapMillis && hypot(t.x - tapX, t.y - tapY) <= doubleTapReach
            landedAt = time; landedX = t.x; landedY = t.y; wandered = false; spoilt = false
        } else wandered = true
        down += t.id
        val f = frame()
        val graph = f.graph ?: return
        if (!graphs || spoilt) return
        if (fingers.count == 0) {
            if (!graph.area.contains(t.x, t.y, EDGE)) return        // the other half of a split screen
            // While the calculator is still catching up with the last touch, the graph is where that touch left it.
            before = hold?.takeIf { f.answered < it.ticket }
            asked = false; lastAsked = null
            fingers.land(t.id, t.x, t.y, before?.let { GraphView(it.window, graph.area) } ?: graph)
        } else fingers.land(t.id, t.x, t.y, graph)
    }

    private fun follow(time: Long) {
        if (fingers.count == 0) return
        val graph = frame().graph
        if (graph == null || graph.area != fingers.area) {           // a menu or another screen opened under the fingers
            fingers.letGo(); spoilt = true; set(null)
            return
        }
        val was = fingers.window
        val now = fingers.follow()
        if (now != was) set(GraphHold(now, HELD))
        // A tap that trembles a little isn't worth a redraw; anything further or longer is.
        if (wandered || time - landedAt > TAP_MILLIS) {
            val next = fingers.settled()
            if (next != lastAsked && (asked || next != fingers.start)) { ask(next, false); asked = true; lastAsked = next }
        }
    }

    private fun lift(t: Touch, time: Long) {
        down -= t.id
        val tap = !wandered && time - landedAt <= TAP_MILLIS
        if (t.id in fingers) {
            if (fingers.count > 1) fingers.lift(t.id)
            else {
                if (tap) set(before) else finish(time)
                fingers.letGo()
            }
        }
        if (down.isNotEmpty()) return
        spoilt = false
        if (tap && second) { tapAt = null; doubleTap() }
        else { tapAt = if (tap) time else null; tapX = t.x; tapY = t.y }
        second = false
    }

    private fun finish(time: Long) {
        val end = fingers.settled()
        if (!asked && end == fingers.start) { set(before); return }
        put(end, final = true)
        val zoom = fingers.start.stepX(fingers.area) / end.stepX(fingers.area)
        say("graph dragged from %.1f,%.1f to %.1f,%.1f in %d ms, zoom %.2f: %s -> %s".format(java.util.Locale.US,
            landedX, landedY, fingers.midX, fingers.midY, time - landedAt, zoom, fingers.start, end))
    }

    private fun put(window: GraphWindow, final: Boolean) = set(GraphHold(window, ask(window, final)))
    private fun set(h: GraphHold?) { hold = h; show(h) }

    companion object {
        private const val HELD = Long.MAX_VALUE        // no answer ends it: the fingers do
        const val TAP_MILLIS = 300L
        const val JOIN_MILLIS = 400L
        const val MIN_GAP_MILLIS = 30L                 // closer than this is one shaky touch, not two taps
        const val EDGE = 2.0                           // dots: the rim of the glass counts as the graph
    }
}
