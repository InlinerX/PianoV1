package de.pianoflow.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import de.pianoflow.data.Palette

private fun on(c: Color) = if (c.luminance() > 0.55f) Color(0xFF1A1A1A) else Color.White

/** Baut aus drei Grundfarben ein komplettes helles oder dunkles Farbschema (Container, Hintergrund, Flächen leicht eingefärbt). */
internal fun buildScheme(primary: Color, secondary: Color, tertiary: Color, dark: Boolean): ColorScheme {
    val ink = Color(0xFF1A1C20)
    return if (!dark) lightColorScheme(
        primary = primary, onPrimary = on(primary),
        primaryContainer = lerp(Color.White, primary, 0.20f), onPrimaryContainer = ink,
        secondary = secondary, onSecondary = on(secondary),
        secondaryContainer = lerp(Color.White, secondary, 0.20f), onSecondaryContainer = ink,
        tertiary = tertiary, onTertiary = on(tertiary),
        tertiaryContainer = lerp(Color.White, tertiary, 0.25f), onTertiaryContainer = ink,
        background = lerp(Color(0xFFFAFAFC), primary, 0.05f), onBackground = ink,
        surface = lerp(Color.White, primary, 0.02f), onSurface = ink,
        surfaceVariant = lerp(Color.White, primary, 0.12f), onSurfaceVariant = Color(0xFF3A3D45),
    ) else {
        val base = Color(0xFF14171D); val light = Color(0xFFF0F0F5); val dk = Color(0xFF10131A)
        darkColorScheme(
            primary = lerp(primary, Color.White, 0.45f), onPrimary = dk,
            primaryContainer = lerp(base, primary, 0.40f), onPrimaryContainer = light,
            secondary = lerp(secondary, Color.White, 0.40f), onSecondary = dk,
            secondaryContainer = lerp(base, secondary, 0.40f), onSecondaryContainer = light,
            tertiary = lerp(tertiary, Color.White, 0.30f), onTertiary = dk,
            tertiaryContainer = lerp(base, tertiary, 0.40f), onTertiaryContainer = light,
            background = lerp(Color(0xFF0F1115), primary, 0.07f), onBackground = Color(0xFFE6E8EE),
            surface = lerp(Color(0xFF16191F), primary, 0.08f), onSurface = Color(0xFFE6E8EE),
            surfaceVariant = lerp(Color(0xFF232830), primary, 0.14f), onSurfaceVariant = Color(0xFFC6CAD4),
        )
    }
}

@Composable
fun PianoFlowTheme(dark: Boolean, palette: Palette = Palette.BLUE, accent: Long = 0xFF2F5BEA, content: @Composable () -> Unit) {
    val primary = Color(if (palette == Palette.CUSTOM) accent else palette.seed)
    val (secondary, tertiary) = when (palette) {
        Palette.CHRISTMAS -> Color(0xFF2E7D32) to Color(0xFFD4AF37)   // Rot + Tannengrün + Gold
        Palette.BLUE -> Color(0xFF5B6B8C) to Color(0xFF00897B)
        else -> lerp(primary, Color(0xFF455A64), 0.55f) to lerp(primary, Color(0xFFFFB300), 0.45f)
    }
    MaterialTheme(colorScheme = buildScheme(primary, secondary, tertiary, dark), content = content)
}
