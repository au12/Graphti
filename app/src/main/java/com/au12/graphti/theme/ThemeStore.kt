package com.au12.graphti.theme

import android.content.Context

/** Loads the built-in themes that ship in the app's assets. */
class ThemeStore(context: Context) {
    val themes: List<Theme> = (context.assets.list("themes") ?: emptyArray())
        .filter { it.endsWith(".json") }
        .mapNotNull { name ->
            runCatching { ThemeJson.decode(context.assets.open("themes/$name").bufferedReader().use { it.readText() }) }
                .getOrNull()?.takeIf { ThemeValidator.problems(it).isEmpty() }
        }
        .sortedBy { ORDER.indexOf(it.id).let { i -> if (i < 0) ORDER.size else i } }

    fun byId(id: String): Theme = themes.firstOrNull { it.id == id } ?: themes.first()

    private companion object { val ORDER = listOf("classic-five", "menu-row", "big-pad") }
}
