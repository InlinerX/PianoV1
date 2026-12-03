package de.pianoflow.ui.keyboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput

private val BLACK = setOf(1, 3, 6, 8, 10)

/** Zeichnet Tasten; Antippen löst onKey(midi) aus. `highlighted` wird nur im Lernmodus gefüllt. */
@Composable
fun PianoKeyboard(modifier: Modifier = Modifier, first: Int = 48, last: Int = 83,
                  highlighted: Set<Int> = emptySet(), highlightColor: Color = Color(0xFF2F5BEA),
                  onKey: (Int) -> Unit) {
    val whites = (first..last).filter { it % 12 !in BLACK }
    fun layout(w: Float, h: Float): List<Triple<Int, Rect, Boolean>> {
        val kw = w / whites.size
        val out = ArrayList<Triple<Int, Rect, Boolean>>()
        whites.forEachIndexed { i, m -> out += Triple(m, Rect(i * kw, 0f, (i + 1) * kw, h), false) }
        (first..last).filter { it % 12 in BLACK }.forEach { m ->
            val i = whites.indexOfLast { it < m }
            val cx = (i + 1) * kw
            out += Triple(m, Rect(cx - kw * 0.3f, 0f, cx + kw * 0.3f, h * 0.62f), true)
        }
        return out
    }
    Canvas(modifier.pointerInput(first, last) {
        detectTapGestures(onPress = { pos ->
            val keys = layout(size.width.toFloat(), size.height.toFloat())
            val hit = keys.filter { it.third }.firstOrNull { it.second.contains(pos) }
                ?: keys.firstOrNull { !it.third && it.second.contains(pos) }
            hit?.let { onKey(it.first) }
        })
    }) {
        val keys = layout(size.width, size.height)
        keys.filter { !it.third }.forEach { (m, r, _) ->
            drawRect(if (m in highlighted) highlightColor else Color.White, r.topLeft, r.size)
            drawRect(Color(0xFF888888), r.topLeft, r.size, style = Stroke(1.5f))
        }
        keys.filter { it.third }.forEach { (m, r, _) ->
            drawRect(if (m in highlighted) highlightColor else Color(0xFF1A1A1A), r.topLeft, r.size)
        }
    }
}
