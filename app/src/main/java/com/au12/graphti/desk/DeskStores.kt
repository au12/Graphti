package com.au12.graphti.desk

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** One line printed on the paper tape: the screen after an enter. */
data class TapeEntry(val time: Long, val shot: ScreenShot)

/**
 * The paper tape. Every enter prints the screen; the newest [capacity] prints are kept in one file.
 * Clearing the calculator's memory does not touch it.
 */
class TapeStore(private val file: File, private val capacity: Int = 300) {
    private val entries = ArrayList<TapeEntry>()

    init { load() }

    @Synchronized fun all(): List<TapeEntry> = entries.toList()

    /** Adds a print unless it is the same picture as the last one. Returns true if it was added. */
    @Synchronized fun add(entry: TapeEntry): Boolean {
        if (entries.lastOrNull()?.shot == entry.shot) return false
        if (entry.shot.printBand() == null) return false
        entries += entry
        while (entries.size > capacity) entries.removeAt(0)
        save(); return true
    }

    @Synchronized fun remove(time: Long) { entries.removeAll { it.time == time }; save() }
    @Synchronized fun clear() { entries.clear(); save() }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            DataInputStream(file.inputStream().buffered()).use { inp ->
                if (inp.readInt() != MAGIC) return
                val n = inp.readInt()
                repeat(n) {
                    val t = inp.readLong(); val b = ByteArray(ScreenShot.SIZE); inp.readFully(b)
                    entries += TapeEntry(t, ScreenShot(b))
                }
            }
        }.onFailure { entries.clear() }
    }

    private fun save() {
        val tmp = File(file.path + ".tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { out ->
            out.writeInt(MAGIC); out.writeInt(entries.size)
            for (e in entries) { out.writeLong(e.time); out.write(e.shot.packed) }
        }
        tmp.renameTo(file)
    }

    private companion object { const val MAGIC = 0x47545031 }   // "GTP1"
}

/** A saved calculator on the desk: a sticky note with a name, or a rewind point. */
data class SavedCalc(val id: String, val name: String, val time: Long, val color: Int, val shot: ScreenShot?, val state: File)

@Serializable
private data class SavedMeta(val name: String, val time: Long, val color: Int = 0, val shot: String = "")

/**
 * A folder of saved states, each a `.sav` file with a small `.json` beside it (name, time, picture).
 * Used for the sticky notes and, with [capacity] set, for rewind points.
 */
class StateShelf(private val dir: File, private val capacity: Int = Int.MAX_VALUE) {
    private val json = Json { ignoreUnknownKeys = true }

    init { dir.mkdirs() }

    fun list(): List<SavedCalc> = (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
        .mapNotNull { meta ->
            val id = meta.name.removeSuffix(".json")
            val state = File(dir, "$id.sav")
            if (!state.exists()) return@mapNotNull null
            runCatching {
                val m = json.decodeFromString(SavedMeta.serializer(), meta.readText())
                val shot = m.shot.takeIf { it.isNotEmpty() }?.let { ScreenShot(java.util.Base64.getDecoder().decode(it)) }
                SavedCalc(id, m.name, m.time, m.color, shot, state)
            }.getOrNull()
        }
        .sortedByDescending { it.time }

    /** Where to write the state for a new entry. Call [commit] once it is written. */
    fun newStateFile(time: Long): Pair<String, File> { val id = "s$time"; return id to File(dir, "$id.sav") }

    fun commit(id: String, name: String, time: Long, color: Int, shot: ScreenShot?) {
        val meta = SavedMeta(name, time, color, shot?.let { java.util.Base64.getEncoder().encodeToString(it.packed) } ?: "")
        File(dir, "$id.json").writeText(json.encodeToString(SavedMeta.serializer(), meta))
        val all = list()
        if (all.size > capacity) for (old in all.drop(capacity)) delete(old.id)
    }

    fun rename(id: String, name: String) {
        val item = list().firstOrNull { it.id == id } ?: return
        commit(id, name, item.time, item.color, item.shot)
    }

    fun delete(id: String) { File(dir, "$id.sav").delete(); File(dir, "$id.json").delete() }
}
