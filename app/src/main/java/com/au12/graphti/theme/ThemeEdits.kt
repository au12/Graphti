package com.au12.graphti.theme

import kotlin.math.roundToInt

/** What the editor has selected: one key (by index into Theme.keys), or the screen. */
sealed interface EditTarget {
    data class Key(val index: Int) : EditTarget
    data object Screen : EditTarget
}

/** A rectangle in theme units. */
data class EditBox(val x: Float, val y: Float, val w: Float, val h: Float)

/**
 * Pure edits on a theme, used by the editor. Every function returns a new theme and
 * keeps the result inside the faceplate and at least [ThemeValidator.MIN_KEY] units big.
 */
object ThemeEdits {
    fun boxOf(t: Theme, target: EditTarget): EditBox = when (target) {
        is EditTarget.Key -> t.keys[target.index].let { EditBox(it.x, it.y, it.w, it.h) }
        EditTarget.Screen -> EditBox(t.lcd.x, t.lcd.y, t.lcd.w, t.lcd.h)
    }

    private fun minSize(target: EditTarget) = when (target) {
        is EditTarget.Key -> ThemeValidator.MIN_KEY to ThemeValidator.MIN_KEY
        EditTarget.Screen -> 96f to 64f
    }

    fun snap(v: Float, grid: Float): Float = if (grid <= 0f) v else (v / grid).roundToInt() * grid

    /** Moves the target so its top-left is at [start] + ([dx], [dy]), snapped and kept on the faceplate. */
    fun move(t: Theme, target: EditTarget, start: EditBox, dx: Float, dy: Float, grid: Float): Theme {
        val x = snap(start.x + dx, grid).coerceIn(0f, t.width - start.w)
        val y = snap(start.y + dy, grid).coerceIn(0f, t.height - start.h)
        return place(t, target, start.copy(x = x, y = y))
    }

    /** Resizes from the bottom-right corner. */
    fun resize(t: Theme, target: EditTarget, start: EditBox, dw: Float, dh: Float, grid: Float): Theme {
        val (mw, mh) = minSize(target)
        val right = snap(start.x + start.w + dw, grid).coerceIn(start.x + mw, t.width)
        val bottom = snap(start.y + start.h + dh, grid).coerceIn(start.y + mh, t.height)
        return place(t, target, start.copy(w = right - start.x, h = bottom - start.y))
    }

    fun place(t: Theme, target: EditTarget, b: EditBox): Theme = when (target) {
        is EditTarget.Key -> {
            val k = t.keys[target.index]
            // keep a legend band above the cap in proportion when the key changes height
            val cap = if (k.capHeight > 0f && k.h > 0f) (k.capHeight * b.h / k.h).coerceIn(ThemeValidator.MIN_KEY / 2f, b.h) else k.capHeight
            updateKey(t, target.index) { it.copy(x = b.x, y = b.y, w = b.w, h = b.h, capHeight = cap) }
        }
        EditTarget.Screen -> t.copy(lcd = t.lcd.copy(x = b.x, y = b.y, w = b.w, h = b.h))
    }

    fun updateKey(t: Theme, index: Int, f: (ThemeKey) -> ThemeKey): Theme =
        t.copy(keys = t.keys.mapIndexed { i, k -> if (i == index) f(k) else k })

    /** Sets the legend placement, giving a key that gets "above" a cap with room for the legend. */
    fun setLegend(t: Theme, index: Int, legend: String): Theme = updateKey(t, index) { k ->
        val cap = when {
            legend == "above" && k.capHeight <= 0f -> (k.h - t.legend.size - 4f).coerceAtLeast(ThemeValidator.MIN_KEY / 2f)
            legend != "above" -> 0f
            else -> k.capHeight
        }
        k.copy(legend = legend, capHeight = cap)
    }

    fun setStyleColor(t: Theme, style: String, part: String, color: String): Theme {
        val s = t.styles[style] ?: return t
        val n = when (part) {
            "top" -> s.copy(top = color); "bottom" -> s.copy(bottom = color)
            "text" -> s.copy(text = color); "edge" -> s.copy(edge = color)
            else -> return t
        }
        return t.copy(styles = t.styles + (style to n))
    }

    /** Keys that overlap another key, by index. Allowed, but the editor marks them. */
    fun overlapping(t: Theme): Set<Int> {
        val out = HashSet<Int>()
        val ks = t.keys
        for (i in ks.indices) for (j in i + 1 until ks.size) {
            val a = ks[i]; val b = ks[j]
            val apart = a.x + a.w <= b.x + 0.01f || b.x + b.w <= a.x + 0.01f || a.y + a.h <= b.y + 0.01f || b.y + b.h <= a.y + 0.01f
            if (!apart) { out += i; out += j }
        }
        return out
    }

    /** The topmost key under (x, y) in theme units, else the screen, else null. */
    fun hit(t: Theme, x: Float, y: Float, slop: Float = 0f): EditTarget? {
        for (i in t.keys.indices.reversed()) {
            val k = t.keys[i]
            if (x >= k.x - slop && x <= k.x + k.w + slop && y >= k.y - slop && y <= k.y + k.h + slop) return EditTarget.Key(i)
        }
        val l = t.lcd
        return if (x >= l.x && x <= l.x + l.w && y >= l.y && y <= l.y + l.h) EditTarget.Screen else null
    }
}

/** Undo for the editor: snapshots of whole themes, coalescing repeated edits of one field. */
class UndoStack(private val limit: Int = 100) {
    private val past = ArrayDeque<Theme>()
    private var lastTag: String? = null
    val canUndo get() = past.isNotEmpty()

    /** Call with the theme as it was before a change. Edits with the same non-null [tag] in a row keep one snapshot. */
    fun push(before: Theme, tag: String? = null) {
        if (tag != null && tag == lastTag) return
        past.addLast(before)
        while (past.size > limit) past.removeFirst()
        lastTag = tag
    }

    fun undo(): Theme? { lastTag = null; return past.removeLastOrNull() }
    fun breakCoalescing() { lastTag = null }
}
