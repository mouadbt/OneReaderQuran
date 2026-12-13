package io.github.mouadbt.onereaderquran

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mouadbt.onereaderquran.data.Pos
import io.github.mouadbt.onereaderquran.data.Prefs
import io.github.mouadbt.onereaderquran.ui.AppTheme
import io.github.mouadbt.onereaderquran.ui.HomeScreen
import io.github.mouadbt.onereaderquran.ui.ReaderScreen
import io.github.mouadbt.onereaderquran.ui.isDark
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(withLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable && savedInstanceState == null) {
            // adb shell am start ... --es open 2:255  (debug builds only)
            Regex("""(\d{1,3}):(\d{1,3})""").matchEntire(intent.getStringExtra("open").orEmpty())?.let {
                vm.openOnStart = Pos(it.groupValues[1].toInt(), it.groupValues[2].toInt())
            }
        }
        setContent { App(vm, onLanguageChanged = { recreate() }) }
    }

    companion object {
        /** Applies the language chosen in Settings ("" = follow the system). */
        fun withLanguage(base: Context): Context {
            val lang = Prefs.storedLanguage(base)
            if (lang.isEmpty()) return base
            val locale = Locale.forLanguageTag(lang)
            Locale.setDefault(locale)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            return base.createConfigurationContext(config)
        }
    }
}

@Composable
fun App(vm: AppViewModel, onLanguageChanged: () -> Unit) {
    val settings by vm.prefs.settings.collectAsStateWithLifecycle()
    val state by vm.quran.collectAsStateWithLifecycle()
    val dark = isDark(settings, isSystemInDarkTheme())
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
    AppTheme(settings) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            when (val s = state) {
                LoadState.Loading -> Unit
                is LoadState.Failed -> Text(
                    stringResource(R.string.integrity_error) + "\n\n" + s.message,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                is LoadState.Ready -> when (val screen = vm.screen) {
                    Screen.Home -> HomeScreen(vm, s.quran, onLanguageChanged)
                    is Screen.Reader -> {
                        BackHandler { vm.home() }
                        ReaderScreen(vm, s.quran, screen.target)
                    }
                }
            }
        }
    }
}
