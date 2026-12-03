package de.pianoflow.data

import android.content.Context
import de.pianoflow.domain.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

val Song.isCustom: Boolean get() = id.startsWith("u_")

/** Persistente Liedbibliothek: eingebaute Lieder + eigene Lieder + Favoriten (JSON-Datei in filesDir, komplett offline). */
object Library {
    private var file: File? = null
    private val _songs = MutableStateFlow(SeedSongs.all)
    private val _favs = MutableStateFlow<Set<String>>(emptySet())
    val songs: StateFlow<List<Song>> = _songs
    val favorites: StateFlow<Set<String>> = _favs

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "library.json").also { file = it }
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            _favs.value = o.optJSONArray("favorites")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
            val custom = o.optJSONArray("songs")?.let { a -> (0 until a.length()).map { fromJson(a.getJSONObject(it)) } } ?: emptyList()
            _songs.value = SeedSongs.all + custom
        }
    }

    fun find(id: String): Song? = _songs.value.firstOrNull { it.id == id }
    fun newId() = "u_" + System.currentTimeMillis()

    fun save(song: Song) {
        val list = _songs.value
        _songs.value = if (list.any { it.id == song.id }) list.map { if (it.id == song.id) song else it } else list + song
        persist()
    }
    fun delete(id: String) {
        _songs.value = _songs.value.filterNot { it.id == id && it.isCustom }
        _favs.value = _favs.value - id
        persist()
    }
    fun duplicate(id: String) {
        val s = find(id) ?: return
        save(s.copy(id = newId(), title = s.title + " (Kopie)", addedOrder = (System.currentTimeMillis() / 1000).toInt()))
    }
    fun toggleFavorite(id: String) {
        _favs.value = if (id in _favs.value) _favs.value - id else _favs.value + id
        persist()
    }

    @Synchronized
    private fun persist() {
        val f = file ?: return
        val o = JSONObject()
        o.put("favorites", JSONArray(_favs.value.toList()))
        o.put("songs", JSONArray(_songs.value.filter { it.isCustom }.map { toJson(it) }))
        val tmp = File(f.parentFile, "library.json.tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(f)
    }

    private fun toJson(s: Song) = JSONObject().apply {
        put("id", s.id); put("title", s.title); put("artist", s.artist); put("composer", s.composer)
        put("genre", s.genre); put("bpm", s.bpm); put("timeSig", s.timeSig); put("key", s.key)
        put("added", s.addedOrder); put("note", s.note)
        put("lyrics", JSONArray(s.lyrics.map { JSONArray(listOf(it.startBeat, it.text)) }))
        put("chords", JSONArray(s.chords.map { JSONArray(listOf(it.startBeat, it.symbol)) }))
        s.repeatFrom?.let { put("repeatFrom", it) }
        s.repeatTo?.let { put("repeatTo", it) }
        put("notes", JSONArray(s.notes.map { JSONArray(listOf(it.midi, it.startBeat, it.durBeats, if (it.hand == Hand.RIGHT) 0 else 1)) }))
    }

    private fun fromJson(o: JSONObject): Song {
        val a = o.getJSONArray("notes")
        val notes = (0 until a.length()).map {
            val n = a.getJSONArray(it)
            NoteEvent(n.getInt(0), n.getDouble(1), n.getDouble(2), if (n.getInt(3) == 0) Hand.RIGHT else Hand.LEFT)
        }
        val la = o.optJSONArray("lyrics")
        val lyrics = if (la == null) emptyList() else (0 until la.length()).map { Lyric(la.getJSONArray(it).getDouble(0), la.getJSONArray(it).getString(1)) }
        val ca = o.optJSONArray("chords")
        val chords = if (ca == null) emptyList() else (0 until ca.length()).map { ChordMark(ca.getJSONArray(it).getDouble(0), ca.getJSONArray(it).getString(1)) }
        return Song(o.getString("id"), o.getString("title"), o.optString("artist"), o.optString("composer"),
            o.optString("genre", "Eigene"), o.optInt("bpm", 100), o.optString("timeSig", "4/4"),
            o.optString("key", "C-Dur"), notes, o.optInt("added"), o.optString("note"), lyrics,
            if (o.has("repeatFrom")) o.getInt("repeatFrom") else null, if (o.has("repeatTo")) o.getInt("repeatTo") else null, chords)
    }
}
