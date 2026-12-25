package com.au12.graphti.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** The app's themes: the built-ins from assets plus the user's own in files/themes. */
class ThemeStore(context: Context) {
    val library = ThemeLibrary(
        builtIns = (context.assets.list("themes") ?: emptyArray())
            .filter { it.endsWith(".json") }
            .mapNotNull { name ->
                runCatching { ThemeJson.decode(context.assets.open("themes/$name").bufferedReader().use { it.readText() }) }
                    .getOrNull()?.takeIf { ThemeValidator.problems(it).isEmpty() }
            },
        dir = File(context.filesDir, "themes"),
    )
    val themes: List<Theme> get() = library.all.value
    fun byId(id: String): Theme = library.byId(id)
}

/**
 * Built-in themes plus user themes stored one JSON file each in [dir]. Nothing here
 * touches Android, so it is unit-tested directly.
 */
class ThemeLibrary(builtIns: List<Theme>, private val dir: File) {
    private val builtIn = builtIns.sortedBy { ORDER.indexOf(it.id).let { i -> if (i < 0) ORDER.size else i } }
    private val _all = MutableStateFlow(load())
    val all: StateFlow<List<Theme>> = _all

    fun isBuiltIn(id: String) = builtIn.any { it.id == id }
    fun byId(id: String): Theme = _all.value.firstOrNull { it.id == id } ?: _all.value.first()

    /** What happened to an imported file. */
    sealed interface ImportResult {
        data class Added(val theme: Theme, val replaced: Boolean) : ImportResult
        data class Refused(val problems: List<String>) : ImportResult
    }

    /** Reads a theme file. A theme with a built-in's id is added as a copy; one with a user theme's id replaces it. */
    fun import(text: String): ImportResult {
        if (text.length > MAX_BYTES) return ImportResult.Refused(listOf("The file is too large to be a theme (over ${MAX_BYTES / 1024} KB)."))
        val decoded = runCatching { ThemeJson.decode(text) }.getOrElse {
            return ImportResult.Refused(listOf("This isn't a Graphti theme file. ${it.message?.lineSequence()?.firstOrNull()?.take(160) ?: ""}".trim()))
        }
        val problems = ThemeValidator.problems(decoded)
        if (problems.isNotEmpty()) return ImportResult.Refused(problems)
        var t = decoded.copy(id = slug(decoded.id.ifBlank { decoded.name }), name = decoded.name.ifBlank { "Imported faceplate" }.take(60))
        if (isBuiltIn(t.id)) t = t.copy(id = uniqueId(t.id), name = "${t.name} (copy)")
        val replaced = _all.value.any { it.id == t.id }
        save(t)
        return ImportResult.Added(t, replaced)
    }

    /** A copy of [source] to edit, with a fresh id and name. */
    fun copyOf(source: Theme): Theme {
        val id = uniqueId(source.id.removeSuffix("-copy").let { "$it-copy" })
        var name = "${source.name} (copy)"
        var n = 2
        while (_all.value.any { it.name == name }) name = "${source.name} (copy ${n++})"
        return source.copy(id = id, name = name, author = "")
    }

    /** Saves a user theme. Returns the validator's problems; nothing is written unless the list is empty. */
    fun save(theme: Theme): List<String> {
        require(!isBuiltIn(theme.id)) { "Built-in themes can't be overwritten" }
        val problems = ThemeValidator.problems(theme)
        if (problems.isNotEmpty()) return problems
        dir.mkdirs()
        val f = File(dir, "${slug(theme.id)}.json")
        val tmp = File(dir, "${f.name}.tmp")
        tmp.writeText(ThemeJson.encode(theme))
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        _all.value = load()
        return emptyList()
    }

    fun delete(id: String): Boolean {
        if (isBuiltIn(id)) return false
        val ok = File(dir, "${slug(id)}.json").delete()
        _all.value = load()
        return ok
    }

    fun exportText(id: String): String = ThemeJson.encode(byId(id))

    fun uniqueId(base: String): String {
        val b = slug(base)
        if (_all.value.none { it.id == b }) return b
        var n = 2
        while (_all.value.any { it.id == "$b-$n" }) n++
        return "$b-$n"
    }

    private fun load(): List<Theme> {
        val users = (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .mapNotNull { f -> runCatching { ThemeJson.decode(f.readText()) }.getOrNull() }
            .filter { ThemeValidator.problems(it).isEmpty() && !isBuiltIn(it.id) }
            .sortedBy { it.name.lowercase() }
        return builtIn + users
    }

    companion object {
        const val MAX_BYTES = 256 * 1024

        /** The text of a faceplate file, cut just past [MAX_BYTES]. (InputStream.readNBytes would need Android 13.) */
        fun read(file: java.io.InputStream): String {
            val out = java.io.ByteArrayOutputStream(); val part = ByteArray(8192)
            while (out.size() <= MAX_BYTES) { val n = file.read(part, 0, minOf(part.size, MAX_BYTES + 1 - out.size())); if (n < 0) break; out.write(part, 0, n) }
            return out.toByteArray().toString(Charsets.UTF_8)
        }
        private val ORDER = listOf("classic-five", "menu-row", "big-pad")

        /** Ids name files, so keep them to lower-case letters, digits and dashes. */
        fun slug(s: String): String =
            s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40).trim('-').ifEmpty { "theme" }
    }
}
