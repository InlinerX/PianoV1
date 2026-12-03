package de.pianoflow.domain

/** Tonarten als Text ("G-Dur", "a-Moll", "Es-Dur") <-> Anzahl Vorzeichen (+ = ♯, − = ♭). */
object Keys {
    private val MAJOR = mapOf("c" to 0, "g" to 1, "d" to 2, "a" to 3, "e" to 4, "h" to 5, "fis" to 6,
        "f" to -1, "b" to -2, "es" to -3, "as" to -4, "des" to -5, "ges" to -6)
    private val MINOR = mapOf("a" to 0, "e" to 1, "h" to 2, "fis" to 3, "cis" to 4, "gis" to 5, "dis" to 6,
        "d" to -1, "g" to -2, "c" to -3, "f" to -4, "b" to -5, "es" to -6)
    private val MAJOR_NAMES = mapOf(0 to "C", 1 to "G", 2 to "D", 3 to "A", 4 to "E", 5 to "H", 6 to "Fis",
        -1 to "F", -2 to "B", -3 to "Es", -4 to "As", -5 to "Des", -6 to "Ges")
    private val MINOR_NAMES = mapOf(0 to "a", 1 to "e", 2 to "h", 3 to "fis", 4 to "cis", 5 to "gis", 6 to "dis",
        -1 to "d", -2 to "g", -3 to "c", -4 to "f", -5 to "b", -6 to "es")

    fun isMinor(key: String) = key.contains("moll", ignoreCase = true)

    fun fifths(key: String): Int {
        val name = key.substringBefore("-").trim().lowercase()
        return (if (isMinor(key)) MINOR[name] else MAJOR[name]) ?: 0
    }

    fun name(fifths: Int, minor: Boolean): String {
        val f = fifths.coerceIn(-6, 6)
        return if (minor) "${MINOR_NAMES[f]}-Moll" else "${MAJOR_NAMES[f]}-Dur"
    }
}
