package de.pianoflow.io

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import de.pianoflow.domain.Song
import de.pianoflow.ui.sheet.SheetMetrics
import de.pianoflow.ui.sheet.drawSheet
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.max

/** PDF-Export (A4, mehrere Seiten) mit demselben Notenblatt wie auf dem Bildschirm, schwarz auf weiß, inkl. Liedtext. */
object PdfExport {
    fun write(song: Song, out: OutputStream) {
        val w = 595; val h = 842; val margin = 30f; val top = 70f
        val mx = SheetMetrics(song, w - 2 * margin, 7f)
        val perPage = max(1, ((h - top - margin) / mx.sysH).toInt())
        val pages = ceil(mx.rows / perPage.toDouble()).toInt().coerceAtLeast(1)
        val doc = PdfDocument()
        try {
            for (pg in 0 until pages) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pg + 1).create())
                val paint = Paint().apply { isAntiAlias = true; color = android.graphics.Color.BLACK }
                if (pg == 0) {
                    paint.textSize = 20f; paint.isFakeBoldText = true
                    page.canvas.drawText(song.title, margin, 38f, paint)
                    paint.textSize = 11f; paint.isFakeBoldText = false
                    page.canvas.drawText(listOf(song.composer, song.key, song.timeSig, "♩=${song.bpm}").filter { it.isNotBlank() }.joinToString(" · "), margin, 56f, paint)
                }
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(page.canvas), Size(w.toFloat(), h.toFloat())) {
                    clipRect(0f, top, w.toFloat(), top + perPage * mx.sysH) {
                        translate(margin, top - pg * perPage * mx.sysH) {
                            drawSheet(mx, emptySet(), Color.Black, null, chordColor = android.graphics.Color.BLACK)
                        }
                    }
                }
                doc.finishPage(page)
            }
            doc.writeTo(out)
        } finally { doc.close() }
    }
}
