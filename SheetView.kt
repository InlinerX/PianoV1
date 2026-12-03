package de.pianoflow.ui.sheet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import de.pianoflow.domain.*
import kotlin.math.*

fun measureBeats(sig: String): Double {
    val p = sig.split("/")
    return (p.getOrNull(0)?.toDoubleOrNull() ?: 4.0) * 4.0 / (p.getOrNull(1)?.toDoubleOrNull() ?: 4.0)
}

private const val GAP = 12f      // Abstand Violin- zu Bassystem (in Linienabständen)
private const val SYS_H = 28f    // Höhe einer Zeile (in Linienabständen)
private const val TOP = 11f      // Abstand Zeilenanfang -> unterste Linie des Violinsystems (Platz für Akkorde darüber)

private fun DrawScope.drawRest(len: Double, whole: Boolean, x: Float, bottom: Float, sp: Float) {
    val k = Color.Black
    val w = max(2f, sp * 0.28f)
    when {
        whole || len >= 4.0 -> drawRect(k, Offset(x - sp * 0.8f, bottom - 3 * sp), Size(sp * 1.6f, sp * 0.5f))
        len >= 2.0 -> drawRect(k, Offset(x - sp * 0.8f, bottom - 2.5f * sp), Size(sp * 1.6f, sp * 0.5f))
        len >= 1.0 -> {
            val pts = listOf(-0.3f to 3.6f, 0.4f to 2.8f, -0.4f to 2.0f, 0.4f to 1.2f, -0.1f to 0.7f)
            for (i in 0 until pts.size - 1)
                drawLine(k, Offset(x + pts[i].first * sp, bottom - pts[i].second * sp), Offset(x + pts[i + 1].first * sp, bottom - pts[i + 1].second * sp), w)
        }
        else -> {
            val flags = if (len >= 0.5) 1 else 2
            drawLine(k, Offset(x + 0.6f * sp, bottom - 3.6f * sp), Offset(x - 0.3f * sp, bottom - 1.0f * sp), w)
            for (i in 0 until flags) drawCircle(k, sp * 0.3f, Offset(x - 0.1f * sp - i * 0.3f * sp, bottom - (3.0f - i * 1.0f) * sp))
        }
    }
}

/** Alle Maße/Positionen eines Notenblatts (gleich für Bildschirm und PDF). */
internal class SheetMetrics(val song: Song, widthPx: Float, val sp: Float) {
    val bpm = measureBeats(song.timeSig)
    private val total = song.notes.maxOfOrNull { it.startBeat + it.durBeats } ?: bpm
    val measures = ceil(total / bpm - 1e-9).toInt().coerceAtLeast(1)
    val fifths = Keys.fifths(song.key)
    val flats = fifths < 0
    val accOf = computeAccidentals(song.notes, flats, keyAlterations(fifths), bpm)
    val rests = computeRests(song.notes, bpm, measures)
    val engraved = engrave(song.notes, bpm)
    val beams = computeBeams(engraved, flats)
    val keyW = abs(fifths).coerceAtMost(7) * sp * 1.1f
    val tsX = sp * 4 + keyW + (if (fifths != 0) sp * 0.6f else 0f)
    val left = tsX + sp * 3.2f
    val sigParts = song.timeSig.split("/")
    private val minW = (bpm * sp * 3.0).toFloat().coerceAtLeast(sp * 8)
    val width = widthPx
    val perRow = max(1, ((widthPx - left - sp) / minW).toInt())
    val mw = (widthPx - left - sp) / perRow
    val rows = ceil(measures / perRow.toDouble()).toInt()
    val sysH = sp * SYS_H
    val gap = sp * GAP
    val height get() = rows * sysH
    fun noteX(beat: Double, m: Int): Float = left + (m % perRow) * mw + mw * 0.1f + ((beat - m * bpm) / bpm).toFloat() * mw * 0.8f
    private fun measureOfNote(n: NoteEvent) = floor(n.startBeat / bpm + 1e-9).toInt()
    fun noteY(n: NoteEvent, beat: Double = n.startBeat): Float {
        val r = (floor(beat / bpm + 1e-9).toInt()) / perRow
        val bottom = r * sysH + sp * TOP + (if (n.hand == Hand.LEFT) gap else 0f)
        val p = spell(n.midi, flats).diatonic - (if (n.hand == Hand.LEFT) 18 else 30)
        return bottom - p * sp / 2
    }
    /** Nächste Note zum Tipp-Punkt (x, y) oder null. */
    fun hit(x: Float, y: Float): NoteEvent? {
        var best: NoteEvent? = null; var bestD = sp * 1.8f
        for (n in song.notes) {
            val m = measureOfNote(n)
            if (m / perRow >= rows) continue
            val d = hypot(noteX(n.startBeat, m) - x, noteY(n) - y)
            if (d < bestD) { bestD = d; best = n }
        }
        return best
    }
    fun rowOf(beat: Double): Int = (floor(beat / bpm + 1e-9).toInt().coerceIn(0, measures - 1)) / perRow
}

/** Zeichnet das komplette Notenblatt (Bildschirm und PDF). Koordinaten: x/y ab links oben, Zeile r beginnt bei r * sysH. */
internal fun DrawScope.drawSheet(mx: SheetMetrics, highlighted: Set<NoteEvent>, highlightColor: Color, currentBeat: Double?, hot: Set<Int> = emptySet(),
                           chordColor: Int = android.graphics.Color.rgb(154, 52, 18), missed: Set<NoteEvent> = emptySet()) {
    val sp = mx.sp; val song = mx.song; val bpm = mx.bpm; val rows = mx.rows; val perRow = mx.perRow
    val mw = mx.mw; val left = mx.left; val gap = mx.gap; val sysH = mx.sysH; val fifths = mx.fifths; val flats = mx.flats
    val paint = android.graphics.Paint().apply { isAntiAlias = true; color = android.graphics.Color.BLACK }
    for (hm in hot) {  // schwierige Takte (0-basiert): leicht rot hinterlegt
        if (hm < 0 || hm >= mx.measures) continue
        drawRect(Color(0x33FF5252), Offset(left + (hm % perRow) * mw, (hm / perRow) * sysH + sp * 6), Size(mw, sp * 22))
    }
    fun drawRepeat(mm: Int, start: Boolean) {   // Wiederholungszeichen ‖: bzw. :‖
        val r = mm / perRow
        if (r >= rows) return
        val tB = r * sysH + sp * TOP
        val x = left + (mm % perRow + (if (start) 0 else 1)) * mw
        val dir = if (start) 1f else -1f
        for (bottom in listOf(tB, tB + gap)) {
            drawLine(Color.Black, Offset(x, bottom - 4 * sp), Offset(x, bottom), 4f)
            drawLine(Color.Black, Offset(x + dir * sp * 0.45f, bottom - 4 * sp), Offset(x + dir * sp * 0.45f, bottom), 1.5f)
            drawCircle(Color.Black, sp * 0.2f, Offset(x + dir * sp * 1.0f, bottom - 1.5f * sp))
            drawCircle(Color.Black, sp * 0.2f, Offset(x + dir * sp * 1.0f, bottom - 2.5f * sp))
        }
    }
    song.repeatFrom?.let { drawRepeat(it, true) }
    song.repeatTo?.let { drawRepeat(it, false) }
    for (r in 0 until rows) {
        val tBottom = r * sysH + sp * TOP
        val bBottom = tBottom + gap
        val inRow = min(perRow, mx.measures - r * perRow)
        val x0 = left; val x1 = left + inRow * mw
        for (bottom in listOf(tBottom, bBottom)) {
            for (l in 0..4) drawLine(Color.Black, Offset(sp * 0.3f, bottom - l * sp), Offset(x1, bottom - l * sp), 1.2f)
        }
        for (m in 0..inRow) {
            val x = x0 + m * mw
            drawLine(Color.Black, Offset(x, tBottom - 4 * sp), Offset(x, bBottom), if (m == inRow && r * perRow + inRow == mx.measures) 4f else 1.5f)
        }
        paint.color = android.graphics.Color.BLACK
        paint.textSize = sp * 4.2f; paint.isFakeBoldText = true
        drawContext.canvas.nativeCanvas.drawText("G", sp * 0.8f, tBottom - sp * 0.8f, paint)
        drawContext.canvas.nativeCanvas.drawText("F", sp * 0.8f, bBottom - sp * 1.2f, paint)
        paint.isFakeBoldText = false
        if (r == 0 && mx.sigParts.size == 2) {
            paint.textSize = sp * 2.7f; paint.isFakeBoldText = true
            for (bottom in listOf(tBottom, bBottom)) {
                drawContext.canvas.nativeCanvas.drawText(mx.sigParts[0], mx.tsX, bottom - sp * 2.1f, paint)
                drawContext.canvas.nativeCanvas.drawText(mx.sigParts[1], mx.tsX, bottom - sp * 0.1f, paint)
            }
            paint.isFakeBoldText = false
        }
        if (fifths != 0) {
            paint.textSize = sp * 2.6f
            val sym = if (fifths > 0) "♯" else "♭"
            for ((bottom, isBass) in listOf(tBottom to false, bBottom to true)) {
                keySigPositions(fifths, isBass).forEachIndexed { i, pos ->
                    drawContext.canvas.nativeCanvas.drawText(sym, sp * 4f + i * sp * 1.1f, bottom - pos * sp / 2 + sp * 0.8f, paint)
                }
            }
        }
    }
    if (currentBeat != null) {
        val cm = floor(currentBeat / bpm + 1e-9).toInt().coerceIn(0, mx.measures - 1)
        val cx = mx.noteX(currentBeat, cm)
        drawRect(highlightColor.copy(alpha = 0.18f), Offset(cx - sp * 1.2f, (cm / perRow) * sysH + sp * 6), Size(sp * 2.4f, sp * 22))
    }
    for (rm in mx.rests) {
        val r = rm.measure / perRow
        if (r >= rows) continue
        val bottom = r * sysH + sp * TOP + (if (rm.hand == Hand.LEFT) gap else 0f)
        val x = if (rm.whole) left + (rm.measure % perRow) * mw + mw / 2 else mx.noteX(rm.start, rm.measure)
        drawRest(rm.len, rm.whole, x, bottom, sp)
    }
    val beamed = HashSet<Engraved>()
    for (g in mx.beams) beamed.addAll(g.items)
    val hw = sp * 0.65f; val hh = sp * 0.5f
    for (e in mx.engraved) {
        val n = e.note
        val m = floor(e.start / bpm + 1e-9).toInt()
        val r = m / perRow
        if (r >= rows) continue
        val x = mx.noteX(e.start, m)
        val bottom = r * sysH + sp * TOP + (if (n.hand == Hand.LEFT) gap else 0f)
        val ref = if (n.hand == Hand.LEFT) 18 else 30 // G2 / E4 = unterste Linie
        val p = spell(n.midi, flats).diatonic - ref
        val y = bottom - p * sp / 2
        val col = if (n in highlighted) highlightColor else if (n in missed) Color(0xFFD32F2F) else Color.Black
        if (p < 0) for (k in -2 downTo p step 2) drawLine(Color.Black, Offset(x - sp, bottom - k * sp / 2), Offset(x + sp, bottom - k * sp / 2), 1.2f)
        if (p > 8) for (k in 10..p step 2) drawLine(Color.Black, Offset(x - sp, bottom - k * sp / 2), Offset(x + sp, bottom - k * sp / 2), 1.2f)
        if (!e.tieIn) mx.accOf[n]?.let { a ->
            paint.textSize = sp * 2.4f
            paint.color = col.toArgb()
            drawContext.canvas.nativeCanvas.drawText(when (a) { 1 -> "♯"; -1 -> "♭"; else -> "♮" }, x - sp * 1.9f, y + sp * 0.7f, paint)
        }
        val tl = Offset(x - hw, y - hh); val sz = Size(hw * 2, hh * 2)
        if (e.dur >= 2.0 - 1e-6) drawOval(col, tl, sz, style = Stroke(2.2f)) else drawOval(col, tl, sz)
        val up = p < 4
        if (e.dur < 4.0 - 1e-6 && e !in beamed) {
            val sx = if (up) x + hw else x - hw
            val ey = if (up) y - sp * 3.5f else y + sp * 3.5f
            drawLine(col, Offset(sx, y), Offset(sx, ey), 1.8f)
            val flags = if (e.dur < 0.5 - 1e-6) 2 else if (e.dur < 1.0 - 1e-6) 1 else 0
            for (f in 0 until flags) {
                val fy = if (up) ey + f * sp * 0.8f else ey - f * sp * 0.8f
                drawLine(col, Offset(sx, fy), Offset(sx + sp * 1.0f, if (up) fy + sp * 1.2f else fy - sp * 1.2f), 2f)
            }
        }
        if (listOf(0.375, 0.75, 1.5, 3.0, 6.0).any { abs(it - e.dur) < 1e-6 }) drawCircle(col, sp * 0.18f, Offset(x + hw + sp * 0.6f, y))
        if (e.tieOut) {   // Haltebogen zur nächsten Note gleicher Tonhöhe (auf der Seite gegenüber dem Hals)
            val next = e.start + e.dur
            val nm = floor(next / bpm + 1e-9).toInt()
            val x1 = x + hw + sp * 0.2f
            val x2 = if (nm / perRow == r) mx.noteX(next, nm) - hw - sp * 0.2f else x + hw + sp * 2.5f
            if (x2 > x1) {
                if (up) drawArc(color = col, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(x1, y + sp * 0.2f), size = Size(x2 - x1, sp * 1.2f), style = Stroke(1.6f))
                else drawArc(color = col, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = Offset(x1, y - sp * 1.4f), size = Size(x2 - x1, sp * 1.2f), style = Stroke(1.6f))
            }
        }
    }
    // Balken (Achtel/16tel gruppiert)
    for (g in mx.beams) {
        val pts = g.items.mapNotNull { e ->
            val n = e.note
            val m = floor(e.start / bpm + 1e-9).toInt()
            val r = m / perRow
            if (r >= rows) null else {
                val bottom = r * sysH + sp * TOP + (if (n.hand == Hand.LEFT) gap else 0f)
                val y = bottom - (spell(n.midi, flats).diatonic - (if (n.hand == Hand.LEFT) 18 else 30)) * sp / 2
                Triple(e, mx.noteX(e.start, m), y)
            }
        }
        if (pts.size < 2) continue
        val up = g.up
        val beamY = if (up) pts.minOf { it.third } - sp * 3.5f else pts.maxOf { it.third } + sp * 3.5f
        fun sx(x: Float) = if (up) x + hw else x - hw
        val th = sp * 0.45f
        for ((e, x, y) in pts) drawLine(if (e.note in highlighted) highlightColor else Color.Black, Offset(sx(x), y), Offset(sx(x), beamY), 1.8f)
        drawRect(Color.Black, Offset(sx(pts.first().second), if (up) beamY else beamY - th), Size(sx(pts.last().second) - sx(pts.first().second), th))
        for (i in 0 until pts.size - 1) {
            if (pts[i].first.dur < 0.5 - 1e-6 && pts[i + 1].first.dur < 0.5 - 1e-6) {
                val yy = if (up) beamY + sp * 0.7f else beamY - sp * 0.7f - th
                drawRect(Color.Black, Offset(sx(pts[i].second), yy), Size(sx(pts[i + 1].second) - sx(pts[i].second), th))
            }
        }
    }
    // Akkorde über dem Violinsystem (linksbündig am Anschlag), Liedtext darunter
    paint.color = chordColor
    paint.textSize = sp * 2.1f; paint.isFakeBoldText = true
    for (c in song.chords) {
        val m = floor(c.startBeat / bpm + 1e-9).toInt()
        val r = m / perRow
        if (r >= rows) continue
        drawContext.canvas.nativeCanvas.drawText(c.symbol, mx.noteX(c.startBeat, m) - sp * 0.65f, r * sysH + sp * TOP - sp * 6.4f, paint)
    }
    paint.isFakeBoldText = false
    paint.color = android.graphics.Color.BLACK
    paint.textSize = sp * 1.9f
    for (l in song.lyrics) {
        val m = floor(l.startBeat / bpm + 1e-9).toInt()
        val r = m / perRow
        if (r >= rows) continue
        val x = mx.noteX(l.startBeat, m)
        drawContext.canvas.nativeCanvas.drawText(l.text, x - paint.measureText(l.text) / 2, r * sysH + sp * TOP + sp * 4.6f, paint)
    }
}

/**
 * Klassisches Notenblatt: schwarz auf weiß, Violin- und Bassystem, Taktstriche, Taktart, Tonart-Vorzeichen,
 * Versetzungszeichen (♯ ♭ ♮, taktweise), Pausen (Lücken je Hand) und Liedtext unter dem Violinsystem.
 * `highlighted` ist für den Lernmodus (blau); im Normalmodus leer.
 * Bekannte Lücken: echte Notenschlüssel-Glyphen, Bindebögen zwischen verschiedenen Tönen.
 */
@Composable
fun SheetView(song: Song, scale: Float, modifier: Modifier = Modifier,
              highlighted: Set<NoteEvent> = emptySet(), highlightColor: Color = Color(0xFF2F5BEA), missed: Set<NoteEvent> = emptySet(),
              currentBeat: Double? = null, hotMeasures: Set<Int> = emptySet(),
              onNoteTap: ((NoteEvent?) -> Unit)? = null, onCursorY: (Float) -> Unit = {}) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val d = LocalDensity.current
        val sp = with(d) { (8.dp * scale).toPx() }
        val widthPx = with(d) { maxWidth.toPx() }
        val mx = remember(song, widthPx, sp) { SheetMetrics(song, widthPx, sp) }
        val cursorY = currentBeat?.let { mx.rowOf(it) * mx.sysH } ?: -1f
        LaunchedEffect(cursorY) { if (cursorY >= 0f) onCursorY(cursorY) }
        val tap = onNoteTap
        val tapMod = if (tap != null) Modifier.pointerInput(mx) { detectTapGestures { pos -> tap(mx.hit(pos.x, pos.y)) } } else Modifier
        Canvas(Modifier.fillMaxWidth().height(with(d) { mx.height.toDp() }).background(Color.White).then(tapMod)) {
            drawSheet(mx, highlighted, highlightColor, currentBeat, hotMeasures, missed = missed)
        }
    }
}

private fun Color.toArgb(): Int = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())
