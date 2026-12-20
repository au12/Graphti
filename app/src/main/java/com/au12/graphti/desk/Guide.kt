package com.au12.graphti.desk

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class GuideEntry(val category: String, val name: String, val syntax: String, val where: String, val does: String, val example: String = "")

/** The guidebook on the desk: a short entry for each common command, searchable. */
class Guide(val entries: List<GuideEntry>) {
    /** Entries matching [query] by name first, then by syntax, description and menu. Empty query: all. */
    fun search(query: String): List<GuideEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        val byName = entries.filter { it.name.lowercase().contains(q) }
        val rest = entries.filter { it !in byName && (it.syntax.lowercase().contains(q) || it.does.lowercase().contains(q) || it.where.lowercase().contains(q) || it.category.lowercase().contains(q)) }
        return byName.sortedBy { if (it.name.lowercase().startsWith(q)) 0 else 1 } + rest
    }

    companion object {
        fun parse(json: String) = Guide(Json { ignoreUnknownKeys = true }.decodeFromString(ListSerializer(GuideEntry.serializer()), json))
        fun load(context: Context) = parse(context.assets.open("guide.json").bufferedReader().use { it.readText() })
    }
}
