package com.au12.graphti

import com.au12.graphti.theme.KeySpeech
import com.au12.graphti.theme.ThemeJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KeySpeechTest {
    private val dir = File(System.getProperty("graphti.themes") ?: "src/main/assets/themes")
    private val themes = listOf("classic-five", "menu-row", "big-pad").map { ThemeJson.decode(File(dir, "$it.json").readText()) }
    // Symbols a screen reader would skip or misread: they must be turned into words.
    private val odd = Regex("[⁻¹²ˣ√π÷×−→θ␣^]")

    @Test fun everyKeyHasAReadableName() {
        for (t in themes) for (k in t.keys) {
            val d = KeySpeech.describe(k)
            assertTrue("${t.id}/${k.key}: '$d'", d.isNotBlank() && !odd.containsMatchIn(d.replace("theta", "")))
        }
    }

    @Test fun namesReadNaturally() {
        val k = themes[0].keys
        assertEquals("sine. second: inverse sine. alpha: E", KeySpeech.describe(k.first { it.key == "sin" }))
        assertEquals("negative. second: answer. alpha: question mark", KeySpeech.describe(k.first { it.key == "neg" }))
        assertEquals("up arrow", KeySpeech.describe(k.first { it.key == "up" }))
        assertEquals("mode. second: quit", KeySpeech.describe(k.first { it.key == "mode" }))
    }
}
