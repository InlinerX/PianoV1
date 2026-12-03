package de.pianoflow.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import de.pianoflow.data.*
import de.pianoflow.ui.home.*
import de.pianoflow.ui.library.LibraryScreen
import de.pianoflow.ui.library.GenresScreen
import de.pianoflow.ui.recordings.RecordingsScreen
import de.pianoflow.ui.online.OnlineScreen
import de.pianoflow.ui.web.WebSearchScreen
import de.pianoflow.ui.settings.SettingsScreen
import de.pianoflow.ui.song.SongScreen
import de.pianoflow.ui.editor.EditorScreen
import de.pianoflow.ui.importer.ImportScreen
import de.pianoflow.ui.mic.MicTestScreen
import de.pianoflow.ui.learn.LearnScreen
import de.pianoflow.ui.stats.StatsScreen

private val libraryTiles = mapOf(
    "Alle Lieder" to "ALL", "Leichte Lieder" to "EASY", "Mittlere Lieder" to "MEDIUM",
    "Weitermachen" to "RECENT", "Schwere Lieder" to "HARD", "Neue Lieder" to "NEW", "Meine Favoriten" to "FAV",
)

@Composable
fun AppNav(repo: SettingsRepository, settings: AppSettings) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                palette = settings.palette,
                onOpenSettings = { nav.navigate("settings") },
                onOpenPlanned = { title, phase ->
                    val f = libraryTiles[title]
                    if (title == "Lied erstellen") nav.navigate("editor/new")
                    else if (title == "Fortschritt") nav.navigate("stats")
                    else if (title == "Eigene Noten importieren") nav.navigate("import")
                    else if (title == "Online-Suche") nav.navigate("online")
                    else if (title == "Genres entdecken") nav.navigate("genres")
                    else if (title == "Meine Aufnahmen") nav.navigate("recordings")
                    else if (f != null) nav.navigate("library/$f/${Uri.encode(title)}")
                    else nav.navigate("planned/${Uri.encode(title)}/$phase")
                },
            )
        }
        composable("settings") { SettingsScreen(repo, settings, onBack = { nav.popBackStack() }, onOpenMic = { nav.navigate("mictest") }) }
        composable("library/{filter}/{title}") { e ->
            LibraryScreen(
                title = e.arguments?.getString("title").orEmpty(),
                filter = e.arguments?.getString("filter").orEmpty(),
                onBack = { nav.popBackStack() },
                onOpenSong = { nav.navigate("song/${it.id}") },
                onEditSong = { nav.navigate("editor/${it.id}") },
                onOpenOnline = { q -> nav.navigate("online?q=${Uri.encode(q)}") },
            )
        }
        composable("song/{id}") { e ->
            val song = Library.find(e.arguments?.getString("id").orEmpty())
            if (song != null) SongScreen(song, settings, onBack = { nav.popBackStack() }, onLearn = { nav.navigate("learn/${song.id}") },
                onSearchImage = { nav.navigate("websearch/${song.id}") })
        }
        composable("websearch/{id}") { e -> WebSearchScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }) }
        composable("editor/{id}") { e ->
            EditorScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
        }
        composable("import") { ImportScreen(onBack = { nav.popBackStack() }, onOpenSong = { nav.navigate("song/$it") }) }
        composable("mictest") { MicTestScreen(repo, settings, onBack = { nav.popBackStack() }) }
        composable("learn/{id}") { e ->
            val song = Library.find(e.arguments?.getString("id").orEmpty())
            if (song != null && song.notes.isNotEmpty()) LearnScreen(song, settings, onBack = { nav.popBackStack() })
        }
        composable("online?q={q}", arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })) { e ->
            OnlineScreen(initialQuery = e.arguments?.getString("q").orEmpty(), onBack = { nav.popBackStack() }, onOpenSong = { nav.navigate("song/$it") })
        }
        composable("stats") { StatsScreen(onBack = { nav.popBackStack() }) }
        composable("recordings") { RecordingsScreen(onBack = { nav.popBackStack() }) }
        composable("genres") {
            GenresScreen(onBack = { nav.popBackStack() }, onOpenGenre = { g -> nav.navigate("library/${Uri.encode("GENRE:$g")}/${Uri.encode(g)}") })
        }
        composable("planned/{title}/{phase}") { e ->
            PlannedScreen(
                title = e.arguments?.getString("title").orEmpty(),
                phase = e.arguments?.getString("phase").orEmpty(),
                onBack = { nav.popBackStack() },
            )
        }
    }
}
