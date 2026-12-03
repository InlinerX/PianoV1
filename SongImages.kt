package de.pianoflow.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import java.io.File

/** Eigene Bilder (Liedtext-/Noten-Fotos, Screenshots) pro Lied. Liegen nur im privaten App-Speicher dieses Geräts. */
object SongImages {
    private fun dir(ctx: Context) = File(ctx.filesDir, "songimages").also { it.mkdirs() }

    fun list(ctx: Context, songId: String): List<File> =
        dir(ctx).listFiles { f -> f.name.startsWith("${songId}__") }?.sortedBy { it.name } ?: emptyList()

    /** Speichert die Bytes, falls es wirklich ein Bild ist. Gibt die Datei zurück oder null. */
    fun save(ctx: Context, songId: String, bytes: ByteArray): File? {
        if (bytes.isEmpty() || bytes.size > 25_000_000) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        val mime = o.outMimeType.orEmpty()
        val ext = when { mime.contains("png") -> "png"; mime.contains("webp") -> "webp"; else -> "jpg" }
        val f = File(dir(ctx), "${songId}__${System.currentTimeMillis()}.$ext")
        f.writeBytes(bytes)
        return f
    }

    /** Lädt das Bild verkleinert (höchstens ca. `maxWidth` Pixel breit), damit der Speicher reicht. */
    fun decode(f: File, maxWidth: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (o.outWidth / sample > maxWidth * 2) sample *= 2
        return BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}

/** Ein über „Teilen“ aus einer anderen App (Chrome, Google, Galerie …) empfangenes Bild, das noch einem Lied zugeordnet werden muss. */
object SharedImage {
    val uri = mutableStateOf<Uri?>(null)
}
