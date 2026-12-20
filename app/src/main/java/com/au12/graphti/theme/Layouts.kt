package com.au12.graphti.theme

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Other shapes of a theme, worked out from its portrait layout so every theme (built-in,
 * imported or edited) gets them without extra work.
 */
object Layouts {
    const val LANDSCAPE_W = 844f
    const val LANDSCAPE_H = 390f
    private const val M = 10f            // outer margin
    private const val GAP = 14f          // between the screen and the key blocks
    private const val LCD_W = 316f

    private data class R(val x: Float, val y: Float, val w: Float, val h: Float) { val bottom get() = y + h; val right get() = x + w }

    /**
     * A phone-landscape layout: the screen in the middle, the key rows above a cut on the
     * left and the rest on the right, like holding a game controller. The cut is the gap
     * between rows that splits the keypad most evenly. Returns the theme unchanged when no
     * clean cut exists.
     */
    fun landscape(t: Theme): Theme {
        val rects = t.keys.map { R(it.x, it.y, it.w, it.h) } + t.plates.map { R(it.x, it.y, it.w, it.h) }
        if (rects.isEmpty()) return t
        val top = rects.minOf { it.y }; val bottom = rects.maxOf { it.bottom }
        val left = rects.minOf { it.x }; val right = rects.maxOf { it.right }
        val cut = rects.flatMap { listOf(it.y, it.bottom) }.distinct()
            .filter { c -> c > top + 1f && c < bottom - 1f && rects.none { it.y < c - 0.5f && it.bottom > c + 0.5f } }
            .minByOrNull { abs((it - top) - (bottom - it)) } ?: return t

        val lcdW = LCD_W
        val lcdH = (lcdW * t.lcd.h / t.lcd.w).coerceAtMost(LANDSCAPE_H - 2 * M)
        val lcdX = (LANDSCAPE_W - lcdW) / 2f
        val colW = lcdX - M - GAP
        val colX = listOf(M, lcdX + lcdW + GAP)
        val availH = LANDSCAPE_H - 2 * M
        val sx = colW / (right - left)
        val text = sqrt(sx).coerceAtMost(1f)

        // Each half gets its own vertical scale, centred, never stretched to more than 1.7x its width scale.
        fun transform(half: Int): (R) -> R {
            val h0 = if (half == 0) top else cut
            val h1 = if (half == 0) cut else bottom
            val sy = minOf(availH / (h1 - h0), sx * 1.7f)
            val oy = (LANDSCAPE_H - (h1 - h0) * sy) / 2f
            return { r -> R(colX[half] + (r.x - left) * sx, oy + (r.y - h0) * sy, r.w * sx, r.h * sy) }
        }
        val tf = listOf(transform(0), transform(1))
        fun halfOf(y: Float, h: Float) = if (y + h / 2f < cut) 0 else 1

        val keys = t.keys.map { k ->
            val n = tf[halfOf(k.y, k.h)](R(k.x, k.y, k.w, k.h))
            val band = (k.h - k.capHeight) * text
            val cap = if (k.capHeight > 0f) maxOf(n.h - band, n.h * 0.5f).coerceAtMost(n.h) else 0f
            k.copy(x = n.x, y = n.y, w = maxOf(n.w, ThemeValidator.MIN_KEY), h = maxOf(n.h, ThemeValidator.MIN_KEY), capHeight = cap,
                textSize = k.textSize?.let { it * text }, radius = k.radius?.let { it * text })
        }
        val plates = t.plates.map { p ->
            val n = tf[halfOf(p.y, p.h)](R(p.x, p.y, p.w, p.h))
            p.copy(x = n.x, y = n.y, w = n.w, h = n.h, radius = p.radius * text)
        }
        return t.copy(
            width = LANDSCAPE_W, height = LANDSCAPE_H,
            lcd = t.lcd.copy(x = lcdX, y = (LANDSCAPE_H - lcdH) / 2f, w = lcdW, h = lcdH),
            legend = t.legend.copy(size = t.legend.size * (text + sx) / 2f),
            styles = t.styles.mapValues { (_, s) -> s.copy(textSize = s.textSize * text, radius = s.radius * text) },
            plates = plates, keys = keys,
        )
    }
}

/** How the calculator is laid out on the current window. */
enum class LayoutMode {
    /** The faceplate fills the screen; the desk slides in from the top. */
    PORTRAIT,
    /** A phone on its side: the landscape layout, desk slides in from the top. */
    LANDSCAPE,
    /** A wide, tall window (tablet on its side): the portrait faceplate with the desk always open beside it. */
    DOCKED;

    companion object {
        /** [w] and [h] in dp. */
        fun of(w: Float, h: Float, theme: Theme): LayoutMode = when {
            w <= h -> PORTRAIT
            h >= 600f && w - h * theme.width / theme.height >= 360f -> DOCKED
            else -> LANDSCAPE
        }
    }
}

/** One-handed mode: the faceplate is narrowed toward one side and sits at the bottom. */
enum class OneHanded(val label: String) { OFF("Off"), LEFT("Left"), RIGHT("Right") }
