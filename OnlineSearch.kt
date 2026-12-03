package de.pianoflow.data.online

import android.net.Uri
import android.text.Html
import de.pianoflow.data.Library
import de.pianoflow.domain.Song
import de.pianoflow.domain.withAutoChords
import de.pianoflow.io.MidiIO
import de.pianoflow.io.MusicXmlIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class OnlineResult(
    val title: String, val subtitle: String, val license: String, val source: String,
    val format: String, val url: String, val attribution: String,
)

/**
 * Online-Suche nach frei nutzbaren Noten. Nur zwei Quellen, beide ohne API-Schlüssel und mit klaren Lizenzen:
 *  - Wikimedia Commons (MediaWiki-API): MIDI-Dateien unter freien Lizenzen / gemeinfrei, Lizenz kommt aus den Metadaten.
 *  - OpenScore Lieder (GitHub): MusicXML-Noten von Kunstliedern mit Text, CC0 (gemeinfrei).
 * Es werden nur auf Knopfdruck Daten geladen; nichts über den Nutzer wird gesendet.
 */
object OnlineSearch {
    const val SRC_LIEDER = "OpenScore Lieder (CC0, mit Liedtext)"
    const val SRC_COMMONS = "Wikimedia Commons (MIDI, freie Lizenzen)"
    private const val UA = "PianoFlow/0.1 (privates Lern-App-Projekt)"
    private var lieder: List<String>? = null

    private fun get(url: String, maxBytes: Int = 12_000_000): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 12_000; c.readTimeout = 25_000
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "*/*")
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.use { ins ->
                val out = ByteArrayOutputStream(); val buf = ByteArray(16384); var total = 0
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("Datei zu groß")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        } finally { c.disconnect() }
    }

    private fun stripHtml(s: String): String = if (s.isBlank()) "" else Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().trim()

    // ---------- Wikimedia Commons ----------
    suspend fun commons(query: String): List<OnlineResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        fun call(search: String): List<OnlineResult> {
            val url = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=40" +
                "&gsrsearch=" + Uri.encode(search) + "&prop=imageinfo&iiprop=url%7Cmime%7Cextmetadata" +
                "&iiextmetadatafilter=LicenseShortName%7CArtist%7CUsageTerms"
            val json = JSONObject(String(get(url), Charsets.UTF_8))
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val out = ArrayList<OnlineResult>()
            for (key in pages.keys()) {
                val p = pages.getJSONObject(key)
                val info = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime"); val fileUrl = info.optString("url")
                val file = p.optString("title").removePrefix("File:")
                if (fileUrl.isEmpty() || !(mime.contains("midi") || file.endsWith(".mid", true) || file.endsWith(".midi", true))) continue
                val meta = info.optJSONObject("extmetadata")
                val license = meta?.optJSONObject("LicenseShortName")?.optString("value").orEmpty().ifBlank { "Lizenz siehe Commons" }
                val artist = stripHtml(meta?.optJSONObject("Artist")?.optString("value").orEmpty())
                out += OnlineResult(
                    title = file.substringBeforeLast('.').replace('_', ' '),
                    subtitle = artist.ifBlank { "Wikimedia Commons" }, license = license, source = SRC_COMMONS, format = "mid", url = fileUrl,
                    attribution = "Quelle: Wikimedia Commons · $file · Lizenz: $license" + (if (artist.isNotBlank()) " · $artist" else ""),
                )
            }
            return out
        }
        val first = runCatching { call("$q filemime:audio/midi") }.getOrDefault(emptyList())
        if (first.isNotEmpty()) first else call("$q midi")
    }

    // ---------- OpenScore Lieder ----------
    private fun loadLieder(): List<String> {
        lieder?.let { return it }
        val url = "https://api.github.com/repos/OpenScore/Lieder/git/trees/HEAD?recursive=1"
        val tree = JSONObject(String(get(url, 20_000_000), Charsets.UTF_8)).getJSONArray("tree")
        val exts = setOf("mxl", "musicxml", "xml", "mid", "midi")
        val out = ArrayList<String>()
        for (i in 0 until tree.length()) {
            val o = tree.getJSONObject(i)
            if (o.optString("type") != "blob") continue
            val p = o.getString("path")
            if (p.substringAfterLast('.', "").lowercase() in exts) out += p
        }
        lieder = out
        return out
    }

    private fun rank(p: String) = when (p.substringAfterLast('.').lowercase()) { "mxl" -> 0; "musicxml", "xml" -> 1; else -> 2 }

    suspend fun lieder(query: String): List<OnlineResult> = withContext(Dispatchers.IO) {
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        if (tokens.isEmpty()) return@withContext emptyList()
        val byDir = LinkedHashMap<String, String>()
        for (p in loadLieder()) {
            val hay = p.lowercase().replace('_', ' ').replace(',', ' ')
            if (!tokens.all { hay.contains(it) }) continue
            val dir = p.substringBeforeLast('/', "")
            val cur = byDir[dir]
            if (cur == null || rank(p) < rank(cur)) byDir[dir] = p
        }
        byDir.values.take(60).map { p ->
            val parts = p.split('/').filter { it != "scores" }
            val dirs = parts.dropLast(1).map { it.replace('_', ' ') }
            OnlineResult(
                title = dirs.lastOrNull() ?: parts.last(),
                subtitle = dirs.dropLast(1).joinToString(" · ").ifBlank { "OpenScore Lieder" },
                license = "CC0 (gemeinfrei)", source = SRC_LIEDER, format = p.substringAfterLast('.').lowercase(),
                url = "https://raw.githubusercontent.com/OpenScore/Lieder/HEAD/" + p.split('/').joinToString("/") { Uri.encode(it) },
                attribution = "Quelle: OpenScore Lieder Corpus (github.com/OpenScore/Lieder) · Lizenz: CC0 · ${dirs.joinToString(" · ")}",
            )
        }
    }

    // ---------- Herunterladen + Speichern ----------
    /** Lädt die Datei, wandelt sie in ein Lied um (inkl. Liedtext, falls enthalten; Akkorde werden vorgeschlagen) und speichert es in der Bibliothek. */
    suspend fun download(r: OnlineResult): Song? = withContext(Dispatchers.IO) {
        val bytes = get(r.url)
        val id = Library.newId(); val added = (System.currentTimeMillis() / 1000).toInt()
        val head = String(bytes, 0, minOf(bytes.size, 3000), Charsets.ISO_8859_1)
        val song = when {
            MidiIO.isMidi(bytes) -> MidiIO.read(bytes, id, added)
            head.startsWith("PK") -> MusicXmlIO.readMxl(bytes, id, added)
            head.contains("score-partwise") -> MusicXmlIO.read(ByteArrayInputStream(bytes), id, added)
            else -> null
        } ?: return@withContext null
        val saved = song.copy(
            title = r.title, composer = song.composer.ifBlank { r.subtitle }, genre = "Online", note = r.attribution,
        ).withAutoChords()
        Library.save(saved)
        saved
    }
}
