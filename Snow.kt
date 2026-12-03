package de.pianoflow.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private class Flake(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float, val sway: Float)

/** Sanfter Schneefall über der ganzen App. Fängt keine Berührungen ab. */
@Composable
fun SnowOverlay(modifier: Modifier = Modifier, count: Int = 70) {
    val flakes = remember {
        List(count) {
            Flake(Random.nextFloat(), Random.nextFloat(), 0.04f + Random.nextFloat() * 0.07f, 1.5f + Random.nextFloat() * 3.0f,
                Random.nextFloat() * 6.28f, 0.01f + Random.nextFloat() * 0.025f)
        }
    }
    var nanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) nanos += n - last; last = n }
    }
    Canvas(modifier) {
        val sec = nanos / 1_000_000_000f
        for (f in flakes) {
            val fy = (f.y + sec * f.speed) % 1f
            val fx = (f.x + sin(sec * 0.8f + f.phase) * f.sway + 1f) % 1f
            val c = Offset(fx * size.width, fy * size.height)
            val r = f.size.dp.toPx()
            drawCircle(Color(0xFF9EC5EE).copy(alpha = 0.45f), r + 1.2f, c)   // zarter Rand, damit Schnee auch auf hellem Grund sichtbar ist
            drawCircle(Color.White.copy(alpha = 0.95f), r, c)
        }
    }
}
