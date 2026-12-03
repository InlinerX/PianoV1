package de.pianoflow.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

data class SongStats(val lastPlayed: Long, val seconds: Long, val sessions: Int, val completions: Int, val bestMistakes: Int?, val hot: Map<Int, Int>)

/** Übungsfortschritt pro Lied (JSON-Datei, offline). hot = Takt -> Anzahl Fehler. */
object Stats {
    private var file: File? = null
    private val _all = MutableStateFlow<Map<String, SongStats>>(emptyMap())
    val all: StateFlow<Map<String, SongStats>> = _all

    @Synchronized
    fun init(c: Context) {
        if (file != null) return
        val f = File(c.filesDir, "stats.json").also { file = it }
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText()); val m = HashMap<String, SongStats>()
            for (k in o.keys()) {
                val s = o.getJSONObject(k); val h = s.optJSONObject("hot"); val hot = HashMap<Int, Int>()
                h?.keys()?.forEach { hot[it.toInt()] = h.getInt(it) }
                m[k] = SongStats(s.getLong("last"), s.getLong("sec"), s.getInt("n"), s.getInt("done"), if (s.has("best")) s.getInt("best") else null, hot)
            }
            _all.value = m
        }
    }

    @Synchronized
    fun record(songId: String, seconds: Long, finished: Boolean, mistakes: Int, hotNew: Map<Int, Int>) {
        val old = _all.value[songId]
        val hot = HashMap(old?.hot ?: emptyMap()); hotNew.forEach { (k, v) -> hot[k] = (hot[k] ?: 0) + v }
        val best = if (finished) minOf(old?.bestMistakes ?: mistakes, mistakes) else old?.bestMistakes
        _all.value = _all.value + (songId to SongStats(System.currentTimeMillis(), (old?.seconds ?: 0) + seconds,
            (old?.sessions ?: 0) + 1, (old?.completions ?: 0) + if (finished) 1 else 0, best, hot))
        persist()
    }

    private fun persist() {
        val f = file ?: return
        val o = JSONObject()
        _all.value.forEach { (id, s) ->
            o.put(id, JSONObject().put("last", s.lastPlayed).put("sec", s.seconds).put("n", s.sessions).put("done", s.completions)
                .apply { s.bestMistakes?.let { put("best", it) } }
                .put("hot", JSONObject().apply { s.hot.forEach { (k, v) -> put(k.toString(), v) } }))
        }
        val tmp = File(f.parentFile, "stats.json.tmp"); tmp.writeText(o.toString()); tmp.renameTo(f)
    }
}
