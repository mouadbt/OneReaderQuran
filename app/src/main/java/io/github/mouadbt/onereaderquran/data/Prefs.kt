package io.github.mouadbt.onereaderquran.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { LIGHT, DARK, SYSTEM }

data class Settings(
    /** "" follows the system language; otherwise "en", "ar" or "fr". */
    val language: String = "",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val deviceColors: Boolean = false,
    val textSize: Int = 24,
    val keepScreenOn: Boolean = true,
    val hideBarOnScroll: Boolean = true,
    /** Reader screen brightness 0.05..1, or -1 to follow the system. */
    val brightness: Float = -1f,
)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<Settings> = _settings

    private val _lastRead = MutableStateFlow(loadLastRead())
    val lastRead: StateFlow<Pos?> = _lastRead

    fun update(change: (Settings) -> Settings) {
        val s = change(_settings.value)
        _settings.value = s
        sp.edit()
            .putString(K_LANG, s.language)
            .putString(K_THEME, s.theme.name)
            .putBoolean(K_DEVICE_COLORS, s.deviceColors)
            .putInt(K_TEXT_SIZE, s.textSize)
            .putBoolean(K_KEEP_ON, s.keepScreenOn)
            .putBoolean(K_HIDE_BAR, s.hideBarOnScroll)
            .putFloat(K_BRIGHTNESS, s.brightness)
            .apply()
    }

    fun setLastRead(p: Pos) {
        if (_lastRead.value == p) return
        _lastRead.value = p
        sp.edit().putInt(K_LAST_SURA, p.sura).putInt(K_LAST_AYA, p.aya).apply()
    }

    private fun loadSettings(): Settings {
        val d = Settings()
        return Settings(
            language = sp.getString(K_LANG, d.language) ?: d.language,
            theme = runCatching { ThemeMode.valueOf(sp.getString(K_THEME, d.theme.name)!!) }.getOrDefault(d.theme),
            deviceColors = sp.getBoolean(K_DEVICE_COLORS, d.deviceColors),
            textSize = sp.getInt(K_TEXT_SIZE, d.textSize),
            keepScreenOn = sp.getBoolean(K_KEEP_ON, d.keepScreenOn),
            hideBarOnScroll = sp.getBoolean(K_HIDE_BAR, d.hideBarOnScroll),
            brightness = sp.getFloat(K_BRIGHTNESS, d.brightness),
        )
    }

    private fun loadLastRead(): Pos? {
        val s = sp.getInt(K_LAST_SURA, 0)
        val a = sp.getInt(K_LAST_AYA, 0)
        return if (s in 1..114 && a >= 1) Pos(s, a) else null
    }

    companion object {
        private const val FILE = "settings"
        private const val K_LANG = "language"
        private const val K_THEME = "theme"
        private const val K_DEVICE_COLORS = "device_colors"
        private const val K_TEXT_SIZE = "text_size"
        private const val K_KEEP_ON = "keep_screen_on"
        private const val K_HIDE_BAR = "hide_bar_on_scroll"
        private const val K_BRIGHTNESS = "brightness"
        private const val K_LAST_SURA = "last_sura"
        private const val K_LAST_AYA = "last_aya"

        /** Read before the activity exists, to apply the chosen language. */
        fun storedLanguage(context: Context): String =
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(K_LANG, "") ?: ""
    }
}
