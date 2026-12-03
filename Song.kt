package de.pianoflow.domain

enum class Hand { RIGHT, LEFT }
enum class Difficulty(val label: String) { EASY("Leicht"), MEDIUM("Mittel"), HARD("Schwer") }

/** Zeiten in Vierteln (Beats). midi: 60 = C4. */
data class NoteEvent(val midi: Int, val startBeat: Double, val durBeats: Double, val hand: Hand)

/** Silbe am Beat `startBeat` (rechte Hand). Endet der Text mit "-", geht das Wort weiter. */
data class Lyric(val startBeat: Double, val text: String)

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val composer: String,
    val genre: String,
    val bpm: Int,
    val timeSig: String,
    val key: String,
    val notes: List<NoteEvent>,
    val addedOrder: Int,
    val note: String = "",
    val lyrics: List<Lyric> = emptyList(),
    /** Wiederholungsabschnitt: Takte repeatFrom..repeatTo (0-basiert, einschließlich) werden einmal wiederholt. */
    val repeatFrom: Int? = null,
    val repeatTo: Int? = null,
    /** Akkordsymbole (deutsche Schreibweise: C, Am, G7, H, B = B♭ …) über den Noten. */
    val chords: List<ChordMark> = emptyList(),
) {
    val difficulty: Difficulty by lazy { DifficultyCalculator.rate(this) }
}
