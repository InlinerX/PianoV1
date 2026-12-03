package de.pianoflow.data

import de.pianoflow.domain.*

/** Gemeinfreie Melodien (vereinfachte Fassungen) als Start-Bibliothek. Mehr kommt per Import / Phase 4. */
object SeedSongs {
    private fun melody(pairs: List<Pair<Int, Double>>, hand: Hand, start: Double = 0.0): List<NoteEvent> {
        var t = start
        return pairs.map { (m, d) -> NoteEvent(m, t, d, hand).also { t += d } }
    }
    private fun bass(root: List<Int>, beatsEach: Double) =
        root.mapIndexed { i, m -> NoteEvent(m, i * beatsEach, beatsEach, Hand.LEFT) }

    private val LYRICS = mapOf(
        "ode" to "Freu- de schö- ner Göt- ter- fun- ken, Toch- ter aus E- ly- si- um, wir be- tre- ten feu- er- trun- ken, Himm- li- sche, dein Hei- lig- tum",
        "entchen" to "Al- le mei- ne Ent- chen schwim- men auf dem See, schwim- men auf dem See, Köpf- chen in das Was- ser, Schwänz- chen in die Höh",
        "hanschen" to "Häns- chen klein, ging al- lein in die wei- te Welt hin- ein",
        "twinkle" to "Twin- kle twin- kle lit- tle star, how I won- der what you are, up a- bove the world so high, like a dia- mond in the sky, twin- kle twin- kle lit- tle star, how I won- der what you are",
        "jakob" to "Bru- der Ja- kob, Bru- der Ja- kob, schläfst du noch, schläfst du noch, hörst du nicht die Glo- cken, hörst du nicht die Glo- cken, ding dang dong, ding dang dong",
        "mary" to "Ma- ry had a lit- tle lamb, lit- tle lamb, lit- tle lamb, Ma- ry had a lit- tle lamb, its fleece was white as snow",
        "clair" to "Au clair de la lu- ne, mon a- mi Pier- rot",
        "jingle" to "Jin- gle bells, jin- gle bells, jin- gle all the way",
    )

    val all: List<Song> = listOf(
        Song("ode", "Ode an die Freude", "Ludwig van Beethoven", "Ludwig van Beethoven", "Klassik", 100, "4/4", "C-Dur",
            melody(listOf(64 to 1.0, 64 to 1.0, 65 to 1.0, 67 to 1.0, 67 to 1.0, 65 to 1.0, 64 to 1.0, 62 to 1.0,
                60 to 1.0, 60 to 1.0, 62 to 1.0, 64 to 1.0, 64 to 1.5, 62 to 0.5, 62 to 2.0,
                64 to 1.0, 64 to 1.0, 65 to 1.0, 67 to 1.0, 67 to 1.0, 65 to 1.0, 64 to 1.0, 62 to 1.0,
                60 to 1.0, 60 to 1.0, 62 to 1.0, 64 to 1.0, 62 to 1.5, 60 to 0.5, 60 to 2.0), Hand.RIGHT) +
                bass(listOf(48, 55, 48, 55, 48, 55, 48, 55), 4.0), 1, "Hauptthema (8 Takte), vereinfacht"),
        Song("entchen", "Alle meine Entchen", "Volkslied", "Traditionell", "Kinderlieder", 90, "4/4", "C-Dur",
            melody(listOf(60 to 1.0, 62 to 1.0, 64 to 1.0, 65 to 1.0, 67 to 2.0, 67 to 2.0,
                69 to 1.0, 69 to 1.0, 69 to 1.0, 69 to 1.0, 67 to 4.0,
                69 to 1.0, 69 to 1.0, 69 to 1.0, 69 to 1.0, 67 to 4.0,
                65 to 1.0, 65 to 1.0, 65 to 1.0, 65 to 1.0, 64 to 2.0, 64 to 2.0,
                62 to 1.0, 62 to 1.0, 62 to 1.0, 62 to 1.0, 60 to 4.0), Hand.RIGHT), 2),
        Song("jingle", "Jingle Bells (Refrain)", "James Lord Pierpont", "James Lord Pierpont", "Weihnachtslieder", 120, "4/4", "C-Dur",
            melody(listOf(64 to 1.0, 64 to 1.0, 64 to 2.0, 64 to 1.0, 64 to 1.0, 64 to 2.0,
                64 to 1.0, 67 to 1.0, 60 to 1.5, 62 to 0.5, 64 to 4.0), Hand.RIGHT), 3),
        Song("hanschen", "Hänschen klein", "Volkslied", "Traditionell", "Kinderlieder", 90, "4/4", "C-Dur",
            melody(listOf(67 to 1.0, 64 to 1.0, 64 to 2.0, 65 to 1.0, 62 to 1.0, 62 to 2.0,
                60 to 1.0, 62 to 1.0, 64 to 1.0, 65 to 1.0, 67 to 1.0, 67 to 1.0, 67 to 2.0), Hand.RIGHT), 5),
        Song("twinkle", "Twinkle, Twinkle, Little Star", "Volkslied", "Traditionell", "Kinderlieder", 100, "4/4", "C-Dur",
            melody(listOf(60 to 1.0, 60 to 1.0, 67 to 1.0, 67 to 1.0, 69 to 1.0, 69 to 1.0, 67 to 2.0,
                65 to 1.0, 65 to 1.0, 64 to 1.0, 64 to 1.0, 62 to 1.0, 62 to 1.0, 60 to 2.0,
                67 to 1.0, 67 to 1.0, 65 to 1.0, 65 to 1.0, 64 to 1.0, 64 to 1.0, 62 to 2.0,
                67 to 1.0, 67 to 1.0, 65 to 1.0, 65 to 1.0, 64 to 1.0, 64 to 1.0, 62 to 2.0,
                60 to 1.0, 60 to 1.0, 67 to 1.0, 67 to 1.0, 69 to 1.0, 69 to 1.0, 67 to 2.0,
                65 to 1.0, 65 to 1.0, 64 to 1.0, 64 to 1.0, 62 to 1.0, 62 to 1.0, 60 to 2.0), Hand.RIGHT), 6),
        Song("jakob", "Bruder Jakob", "Volkslied", "Traditionell", "Kinderlieder", 100, "4/4", "C-Dur",
            melody(listOf(60 to 1.0, 62 to 1.0, 64 to 1.0, 60 to 1.0, 60 to 1.0, 62 to 1.0, 64 to 1.0, 60 to 1.0,
                64 to 1.0, 65 to 1.0, 67 to 2.0, 64 to 1.0, 65 to 1.0, 67 to 2.0,
                67 to 0.5, 69 to 0.5, 67 to 0.5, 65 to 0.5, 64 to 1.0, 60 to 1.0, 67 to 0.5, 69 to 0.5, 67 to 0.5, 65 to 0.5, 64 to 1.0, 60 to 1.0,
                60 to 1.0, 55 to 1.0, 60 to 2.0, 60 to 1.0, 55 to 1.0, 60 to 2.0), Hand.RIGHT), 7),
        Song("mary", "Mary Had a Little Lamb", "Volkslied", "Traditionell", "Kinderlieder", 100, "4/4", "C-Dur",
            melody(listOf(64 to 1.0, 62 to 1.0, 60 to 1.0, 62 to 1.0, 64 to 1.0, 64 to 1.0, 64 to 2.0,
                62 to 1.0, 62 to 1.0, 62 to 2.0, 64 to 1.0, 67 to 1.0, 67 to 2.0,
                64 to 1.0, 62 to 1.0, 60 to 1.0, 62 to 1.0, 64 to 1.0, 64 to 1.0, 64 to 1.0, 64 to 1.0,
                62 to 1.0, 62 to 1.0, 64 to 1.0, 62 to 1.0, 60 to 4.0), Hand.RIGHT), 8),
        Song("clair", "Au clair de la lune", "Volkslied", "Traditionell", "Kinderlieder", 90, "4/4", "C-Dur",
            melody(listOf(60 to 1.0, 60 to 1.0, 60 to 1.0, 62 to 1.0, 64 to 2.0, 62 to 2.0,
                60 to 1.0, 64 to 1.0, 62 to 1.0, 62 to 1.0, 60 to 4.0), Hand.RIGHT), 9),
        Song("elise", "Für Elise (Anfang)", "Ludwig van Beethoven", "Ludwig van Beethoven", "Klassik", 72, "3/8", "a-Moll",
            melody(listOf(76 to 0.5, 75 to 0.5, 76 to 0.5, 75 to 0.5, 76 to 0.5, 71 to 0.5, 74 to 0.5, 72 to 0.5, 69 to 1.5), Hand.RIGHT) +
                melody(listOf(45 to 0.5, 52 to 0.5, 57 to 0.5), Hand.LEFT, 4.5), 4, "Nur Themenanfang, vereinfacht"),
    ).map { sg ->
        val withLyrics = LYRICS[sg.id]?.let { sg.copy(lyrics = assignLyrics(sg.notes, it)) } ?: sg
        withLyrics.withAutoChords()
    }
}
