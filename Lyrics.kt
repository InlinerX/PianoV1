package de.pianoflow.domain

/** Verteilt Silben (durch Leerzeichen getrennt) der Reihe nach auf die Anschläge der rechten Hand. */
fun assignLyrics(notes: List<NoteEvent>, text: String): List<Lyric> {
    val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    val beats = notes.filter { it.hand == Hand.RIGHT }.map { it.startBeat }.distinct().sorted()
    return tokens.zip(beats) { t, b -> Lyric(b, t) }
}

fun lyricsToText(l: List<Lyric>): String = l.joinToString(" ") { it.text }
