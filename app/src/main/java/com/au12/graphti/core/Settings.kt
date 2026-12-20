package com.au12.graphti.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class LcdStyle(val label: String) { CRISP("Crisp"), REFLECTIVE("Reflective"), BACKLIT("Backlit") }

/** User settings, kept in the app's preferences and observable from Compose. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var themeId by mutableStateOf(prefs.getString("theme", DEFAULT_THEME) ?: DEFAULT_THEME); private set
    var lcdStyle by mutableStateOf(runCatching { LcdStyle.valueOf(prefs.getString("lcd", "") ?: "") }.getOrDefault(LcdStyle.REFLECTIVE)); private set
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true)); private set
    var debugLog by mutableStateOf(prefs.getBoolean("debugLog", false)); private set
    var usingDemo by mutableStateOf(prefs.getBoolean("usingDemo", false)); private set
    var smartSpeed by mutableStateOf(prefs.getBoolean("smartSpeed", true)); private set
    var graphGestures by mutableStateOf(prefs.getBoolean("graphGestures", true)); private set
    var tipsSeen by mutableStateOf(prefs.getBoolean("tipsSeen", false)); private set
    /** Bumped when saved calculator states from older versions can't be trusted. */
    val stateFormat get() = prefs.getInt("stateFormat", 1)
    fun setStateFormatTo(v: Int) { prefs.edit().putInt("stateFormat", v).apply() }
    var oneHanded by mutableStateOf(runCatching { com.au12.graphti.theme.OneHanded.valueOf(prefs.getString("oneHanded", "") ?: "") }.getOrDefault(com.au12.graphti.theme.OneHanded.OFF)); private set

    fun setTheme(id: String) { themeId = id; prefs.edit().putString("theme", id).apply() }
    fun setLcd(style: LcdStyle) { lcdStyle = style; prefs.edit().putString("lcd", style.name).apply() }
    fun setHapticsOn(on: Boolean) { haptics = on; prefs.edit().putBoolean("haptics", on).apply() }
    fun setDebugLogOn(on: Boolean) { debugLog = on; prefs.edit().putBoolean("debugLog", on).apply() }
    fun setSmartSpeedOn(on: Boolean) { smartSpeed = on; prefs.edit().putBoolean("smartSpeed", on).apply() }
    fun setGraphGesturesOn(on: Boolean) { graphGestures = on; prefs.edit().putBoolean("graphGestures", on).apply() }
    fun setOneHandedMode(mode: com.au12.graphti.theme.OneHanded) { oneHanded = mode; prefs.edit().putString("oneHanded", mode.name).apply() }
    fun setTipsSeenTo(seen: Boolean) { tipsSeen = seen; prefs.edit().putBoolean("tipsSeen", seen).apply() }
    fun setDemo(on: Boolean) { usingDemo = on; prefs.edit().putBoolean("usingDemo", on).apply() }

    companion object { const val DEFAULT_THEME = "classic-five" }
}
