package com.au12.graphti.theme

import com.au12.graphti.core.CalcKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A faceplate. Everything drawn around the screen comes from one of these, so the
 * look and layout of the calculator is data. The file format is documented in
 * docs/themes.md; all positions are in the theme's own units (width x height) and
 * are scaled to fit the device.
 */
@Serializable
data class Theme(
    val format: Int = 1,
    val id: String,
    val name: String,
    val author: String = "",
    val width: Float,
    val height: Float,
    val body: Body,
    val lcd: Lcd,
    val legend: Legend,
    val styles: Map<String, KeyStyle>,
    val plates: List<Plate> = emptyList(),
    val keys: List<ThemeKey>,
)

@Serializable
data class Body(val top: String, val bottom: String, val stipple: Boolean = false)

@Serializable
data class Lcd(
    val x: Float, val y: Float, val w: Float, val h: Float,
    val bezel: String, val bezelRadius: Float = 12f,
    val glass: String, val pixel: String, val inset: Float = 8f,
)

@Serializable
data class Legend(
    val second: String, val alpha: String, val size: Float = 12f,
    val secondOnLight: String = second, val alphaOnLight: String = alpha,
)

@Serializable
data class KeyStyle(
    val top: String, val bottom: String, val text: String, val edge: String,
    val radius: Float = 8f, val textSize: Float = 17f, val light: Boolean = false,
)

/** A decorative shape drawn under the keys, such as the plate behind the arrows. */
@Serializable
data class Plate(val x: Float, val y: Float, val w: Float, val h: Float, val radius: Float = 12f, val style: String)

@Serializable
data class ThemeKey(
    /** Which calculator key this is: one of the ids in [CalcKey]. */
    val key: String,
    val x: Float, val y: Float, val w: Float, val h: Float,
    val style: String,
    val label: String = "",
    val second: String = "",
    val alpha: String = "",
    /** Where the 2nd and alpha legends go: "above" the cap, "inside" it, or "none". */
    val legend: String = "none",
    /** Height of the cap when legends sit above it. 0 means the cap fills the whole key. */
    val capHeight: Float = 0f,
    val radius: Float? = null,
    val textSize: Float? = null,
)

object ThemeJson {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }
    fun decode(text: String): Theme = json.decodeFromString(Theme.serializer(), text)
    fun encode(theme: Theme): String = json.encodeToString(Theme.serializer(), theme)
}

/** Checks that a theme can drive the calculator. An empty list means it is usable. */
object ThemeValidator {
    const val MIN_KEY = 20f
    private val color = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")

    fun problems(t: Theme): List<String> {
        val out = ArrayList<String>()
        if (t.format != 1) out += "Unsupported theme format ${t.format}."
        if (t.width < 100f || t.height < 100f || t.width > 4000f || t.height > 4000f) out += "Theme size ${t.width} x ${t.height} is out of range."
        if (t.keys.size > 200) out += "Too many keys (${t.keys.size})."
        val seen = HashSet<String>()
        for (k in t.keys) {
            if (CalcKey.fromId(k.key) == null) { out += "Unknown key \"${k.key}\"."; continue }
            if (!seen.add(k.key)) out += "Key \"${k.key}\" appears more than once."
            if (k.w < MIN_KEY || k.h < MIN_KEY) out += "Key \"${k.key}\" is smaller than $MIN_KEY units."
            if (k.x < 0f || k.y < 0f || k.x + k.w > t.width + 0.5f || k.y + k.h > t.height + 0.5f) out += "Key \"${k.key}\" is outside the faceplate."
            if (k.style !in t.styles) out += "Key \"${k.key}\" uses the missing style \"${k.style}\"."
            if (k.legend !in setOf("above", "inside", "none")) out += "Key \"${k.key}\" has an unknown legend placement \"${k.legend}\"."
            if (k.capHeight < 0f || k.capHeight > k.h) out += "Key \"${k.key}\" has a cap taller than the key."
        }
        for (missing in CalcKey.entries.map { it.id }.filter { it !in seen }) out += "Key \"$missing\" is missing."
        for (p in t.plates) if (p.style !in t.styles) out += "A plate uses the missing style \"${p.style}\"."
        val l = t.lcd
        if (l.w < 96f || l.h < 64f || l.x < 0f || l.y < 0f || l.x + l.w > t.width + 0.5f || l.y + l.h > t.height + 0.5f) out += "The screen is outside the faceplate or too small."
        val colors = buildList {
            add(t.body.top); add(t.body.bottom); add(l.bezel); add(l.glass); add(l.pixel)
            add(t.legend.second); add(t.legend.alpha); add(t.legend.secondOnLight); add(t.legend.alphaOnLight)
            for (s in t.styles.values) { add(s.top); add(s.bottom); add(s.text); add(s.edge) }
        }
        for (c in colors.distinct()) if (!color.matches(c)) out += "\"$c\" is not a colour (use #RRGGBB or #AARRGGBB)."
        return out
    }
}
