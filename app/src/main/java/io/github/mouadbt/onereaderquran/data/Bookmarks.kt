package io.github.mouadbt.onereaderquran.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BookmarkEntry(val sura: Int, val aya: Int, val note: String, val time: Long) {
    val pos: Pos get() = Pos(sura, aya)
}

data class BookmarkList(val id: Long, val name: String, val entries: List<BookmarkEntry>)

/** Bookmark lists, stored as a small JSON file in the app's private folder. */
class BookmarkStore(context: Context, defaultListName: String) {
    private val file = File(context.filesDir, "bookmarks.json")
    private val _lists = MutableStateFlow(load(defaultListName))
    val lists: StateFlow<List<BookmarkList>> = _lists

    fun listsContaining(p: Pos): Set<Long> =
        _lists.value.filter { l -> l.entries.any { it.pos == p } }.map { it.id }.toSet()

    fun noteFor(p: Pos): String =
        _lists.value.asSequence().flatMap { it.entries.asSequence() }.firstOrNull { it.pos == p }?.note ?: ""

    fun createList(name: String): Long {
        val id = (_lists.value.maxOfOrNull { it.id } ?: 0L) + 1L
        commit(_lists.value + BookmarkList(id, name.trim(), emptyList()))
        return id
    }

    fun deleteList(id: Long) = commit(_lists.value.filterNot { it.id == id })

    /** Puts the ayah in exactly the given lists (adds or updates there, removes it from the others). */
    fun saveTo(ids: Set<Long>, p: Pos, note: String) {
        val now = System.currentTimeMillis()
        commit(_lists.value.map { l ->
            val rest = l.entries.filterNot { it.pos == p }
            if (l.id in ids) l.copy(entries = listOf(BookmarkEntry(p.sura, p.aya, note.trim(), now)) + rest)
            else l.copy(entries = rest)
        })
    }

    fun removeEverywhere(p: Pos) = saveTo(emptySet(), p, "")

    fun removeEntry(listId: Long, p: Pos) = commit(_lists.value.map { l ->
        if (l.id == listId) l.copy(entries = l.entries.filterNot { it.pos == p }) else l
    })

    private fun commit(lists: List<BookmarkList>) {
        _lists.value = lists
        val arr = JSONArray()
        for (l in lists) {
            val entries = JSONArray()
            for (e in l.entries) {
                entries.put(JSONObject().put("s", e.sura).put("a", e.aya).put("n", e.note).put("t", e.time))
            }
            arr.put(JSONObject().put("id", l.id).put("name", l.name).put("entries", entries))
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(JSONObject().put("version", 1).put("lists", arr).toString())
        tmp.renameTo(file)
    }

    private fun load(defaultListName: String): List<BookmarkList> {
        if (!file.exists()) return listOf(BookmarkList(1L, defaultListName, emptyList()))
        return runCatching {
            val arr = JSONObject(file.readText()).getJSONArray("lists")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val es = o.getJSONArray("entries")
                BookmarkList(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    entries = (0 until es.length()).map { k ->
                        val e = es.getJSONObject(k)
                        BookmarkEntry(e.getInt("s"), e.getInt("a"), e.optString("n", ""), e.optLong("t", 0L))
                    },
                )
            }
        }.getOrElse { listOf(BookmarkList(1L, defaultListName, emptyList())) }
    }
}
