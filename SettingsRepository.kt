package de.pianoflow.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class DisplayMode(val label: String) { SHEET("Nur Notenblatt"), KEYS("Nur Klaviertasten"), COMBINED("Kombination") }
enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Hell"), DARK("Dunkel") }

/** Farbpaletten (seed = Hauptfarbe als ARGB). CUSTOM nutzt die frei gewählte Akzentfarbe. */
enum class Palette(val label: String, val seed: Long) {
    BLUE("Klassisch Blau", 0xFF2F5BEA), CHRISTMAS("Weihnachten (Rot & Grün)", 0xFFC62828), FOREST("Wald", 0xFF2E7D32),
    SUNSET("Abendrot", 0xFFEF6C00), VIOLET("Violett", 0xFF6A1B9A), ROSE("Rosé", 0xFFD81B60), OCEAN("Ozean", 0xFF00838F),
    CUSTOM("Eigene Farbe", 0xFF2F5BEA),
}

data class AppSettings(
    val displayMode: DisplayMode = DisplayMode.SHEET,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val noteScale: Float = 1.0f,
    val noiseFloorDb: Float = -60f,
    val micSensitivity: Float = 0.5f,
    val palette: Palette = Palette.BLUE,
    val accent: Long = 0xFF2F5BEA,
    val snow: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DISPLAY = stringPreferencesKey("display_mode")
        val THEME = stringPreferencesKey("theme_mode")
        val SCALE = floatPreferencesKey("note_scale")
        val NOISE = floatPreferencesKey("noise_floor_db")
        val SENS = floatPreferencesKey("mic_sensitivity")
        val PALETTE = stringPreferencesKey("palette")
        val ACCENT = longPreferencesKey("accent")
        val SNOW = booleanPreferencesKey("snow")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            displayMode = p[Keys.DISPLAY]?.let { runCatching { DisplayMode.valueOf(it) }.getOrNull() } ?: DisplayMode.SHEET,
            themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            noteScale = p[Keys.SCALE] ?: 1.0f,
            noiseFloorDb = p[Keys.NOISE] ?: -60f,
            micSensitivity = p[Keys.SENS] ?: 0.5f,
            palette = p[Keys.PALETTE]?.let { runCatching { Palette.valueOf(it) }.getOrNull() } ?: Palette.BLUE,
            accent = p[Keys.ACCENT] ?: 0xFF2F5BEA,
            snow = p[Keys.SNOW] ?: false,
        )
    }

    suspend fun setDisplayMode(m: DisplayMode) = context.dataStore.edit { it[Keys.DISPLAY] = m.name }
    suspend fun setThemeMode(m: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = m.name }
    suspend fun setNoteScale(s: Float) = context.dataStore.edit { it[Keys.SCALE] = s.coerceIn(0.6f, 2.0f) }
    suspend fun setNoiseFloor(db: Float) = context.dataStore.edit { it[Keys.NOISE] = db.coerceIn(-100f, 0f) }
    suspend fun setPalette(p: Palette) = context.dataStore.edit { it[Keys.PALETTE] = p.name }
    suspend fun setAccent(c: Long) = context.dataStore.edit { it[Keys.ACCENT] = c }
    suspend fun setSnow(on: Boolean) = context.dataStore.edit { it[Keys.SNOW] = on }
    suspend fun setMicSensitivity(v: Float) = context.dataStore.edit { it[Keys.SENS] = v.coerceIn(0f, 1f) }
}
