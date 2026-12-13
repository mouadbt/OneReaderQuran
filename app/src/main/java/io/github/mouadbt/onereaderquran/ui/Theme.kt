package io.github.mouadbt.onereaderquran.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.mouadbt.onereaderquran.R
import io.github.mouadbt.onereaderquran.data.Settings
import io.github.mouadbt.onereaderquran.data.ThemeMode

/** Default look: black, white and greys only (from the design). */
private val MonoLight = lightColorScheme(
    primary = Color(0xFF0A0A0A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFD8D8D6),
    inversePrimary = Color(0xFFECEBE9),
    secondary = Color(0xFF3A3A3A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCDBD8),
    onSecondaryContainer = Color(0xFF111111),
    tertiary = Color(0xFF3A3A3A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCDBD8),
    onTertiaryContainer = Color(0xFF111111),
    background = Color(0xFFECEBE9),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFECEBE9),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFDCDBD8),
    onSurfaceVariant = Color(0xFF555555),
    surfaceTint = Color(0xFF0A0A0A),
    inverseSurface = Color(0xFF111111),
    inverseOnSurface = Color(0xFFECEBE9),
    outline = Color(0xFF6E6E6C),
    outlineVariant = Color(0xFFBDBDBB),
    scrim = Color(0xFF0A0A0A),
    surfaceBright = Color(0xFFF6F6F5),
    surfaceDim = Color(0xFFD2D1CE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F6F5),
    surfaceContainer = Color(0xFFE4E3E0),
    surfaceContainerHigh = Color(0xFFDCDBD8),
    surfaceContainerHighest = Color(0xFFD2D1CE),
)

private val MonoDark = darkColorScheme(
    primary = Color(0xFFECEBE9),
    onPrimary = Color(0xFF0A0A0A),
    primaryContainer = Color(0xFFCFCECB),
    onPrimaryContainer = Color(0xFF1C1C1C),
    inversePrimary = Color(0xFF0A0A0A),
    secondary = Color(0xFFCFCECB),
    onSecondary = Color(0xFF111111),
    secondaryContainer = Color(0xFF2A2A2A),
    onSecondaryContainer = Color(0xFFE6E5E2),
    tertiary = Color(0xFFCFCECB),
    onTertiary = Color(0xFF111111),
    tertiaryContainer = Color(0xFF2A2A2A),
    onTertiaryContainer = Color(0xFFE6E5E2),
    background = Color(0xFF121212),
    onBackground = Color(0xFFE6E5E2),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E5E2),
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFF9A9996),
    surfaceTint = Color(0xFFECEBE9),
    inverseSurface = Color(0xFFE6E5E2),
    inverseOnSurface = Color(0xFF121212),
    outline = Color(0xFF8A8A88),
    outlineVariant = Color(0xFF3A3A3A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2E2E2E),
    surfaceDim = Color(0xFF121212),
    surfaceContainerLowest = Color(0xFF0C0C0C),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF1F1F1F),
    surfaceContainerHigh = Color(0xFF262626),
    surfaceContainerHighest = Color(0xFF303030),
)

/**
 * King Fahd Glorious Qur'an Printing Complex Hafs font (v18), made for the King Fahd text encoding.
 * Used only for the Quran text. Downloaded by CI and checked against quran.com's copy.
 */
val QuranFont = FontFamily(Font(R.font.kfgqpc_hafs))

/** Amiri Quran (SIL Open Font License): surah names and other Arabic labels. */
val ArabicFont = FontFamily(Font(R.font.amiri_quran))

private val base = Typography()

/** M3 type scale with the emphasized (600) weights used in the design. */
val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1.5).sp),
    displayMedium = base.displayMedium.copy(fontWeight = FontWeight.SemiBold),
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge,
    bodyMedium = base.bodyMedium,
    bodySmall = base.bodySmall,
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(fontWeight = FontWeight.SemiBold),
)

val OverlineStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)

fun isDark(settings: Settings, systemDark: Boolean): Boolean = when (settings.theme) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> systemDark
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isDark(settings, isSystemInDarkTheme())
    val context = LocalContext.current
    val scheme: ColorScheme = when {
        settings.deviceColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> MonoDark
        else -> MonoLight
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        typography = AppTypography,
        content = content,
    )
}
