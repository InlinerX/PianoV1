package de.pianoflow.ui.web

import android.annotation.SuppressLint
import android.net.Uri
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import de.pianoflow.data.Library
import de.pianoflow.data.SongImages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private fun fetchImage(url: String): ByteArray {
    if (url.startsWith("data:")) {
        val comma = url.indexOf(',')
        if (comma <= 0) throw IOException("Ungültiges Bild")
        val payload = url.substring(comma + 1)
        return if (url.substring(0, comma).contains("base64")) Base64.decode(payload, Base64.DEFAULT) else Uri.decode(payload).toByteArray()
    }
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 12_000; c.readTimeout = 25_000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36")
    try {
        if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
        return c.inputStream.use { it.readBytes() }
    } finally { c.disconnect() }
}

/**
 * Bildersuche im Web (Google) direkt in der App. Ein Bild lange drücken -> „Speichern“ -> es hängt danach am Lied.
 * Nur für den privaten Gebrauch auf diesem Gerät gedacht (Urheberrecht der Bildquelle beachten, nicht weitergeben).
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebSearchScreen(songId: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val title = Library.songs.value.firstOrNull { it.id == songId }?.title.orEmpty()
    val suffixes = listOf("Liedtext", "Noten", "Akkorde Text")
    var mode by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    fun searchUrl() = "https://www.google.com/search?tbm=isch&q=" + Uri.encode("$title ${suffixes[mode]}")

    BackHandler { if (web?.canGoBack() == true) web?.goBack() else onBack() }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Bild suchen: $title") }, navigationIcon = { TextButton(onClick = onBack) { Text("Fertig") } })
    }) { pad ->
        Column(Modifier.padding(pad)) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suffixes.forEachIndexed { i, s -> FilterChip(mode == i, { mode = i; web?.loadUrl(searchUrl()) }, label = { Text(s) }) }
            }
            Text("So speicherst du ein Bild: Ergebnis antippen, dann das große Bild lange gedrückt halten → „Speichern“.",
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        setOnLongClickListener {
                            val r = hitTestResult
                            if (r.type == WebView.HitTestResult.IMAGE_TYPE || r.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                                pending = r.extra; true
                            } else false
                        }
                        loadUrl(searchUrl())
                        web = this
                    }
                },
            )
        }
    }

    pending?.let { u ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Bild speichern?") },
            text = { Text("Das Bild wird bei „$title“ gespeichert und ist dort immer unter den Noten zu sehen (nur auf diesem Gerät).") },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    saving = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { SongImages.save(ctx, songId, fetchImage(u)) != null }.getOrDefault(false) }
                        saving = false; pending = null
                        Toast.makeText(ctx, if (ok) "Gespeichert ✓" else "Bild konnte nicht gespeichert werden", Toast.LENGTH_LONG).show()
                    }
                }) { Text(if (saving) "Speichert …" else "Speichern") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Abbrechen") } },
        )
    }
}
