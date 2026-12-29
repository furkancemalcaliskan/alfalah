package com.alfalah.android

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.alfalah.android.palette.ThemeGreenColors
import com.alfalah.android.palette.ThemeMonoColors
import com.alfalah.android.palette.ThemePurpleColors
import com.alfalah.android.palette.ThemeRedColors
import com.alfalah.android.palette.ThemeVioletColors
import com.alfalah.android.palette.ThemeYellowColors

internal val Burgundy = Color(0xFF5A1823)
internal val Gold = Color(0xFFF0BF71)
internal val OnBurgundy = Color(0xFFFFF2DF)

private val Light = lightColorScheme(
    primary = Color(0xFF805015),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF8DBA7),
    onPrimaryContainer = Color(0xFF361E05),
    secondary = Color(0xFF793042),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2DEDB),
    onSecondaryContainer = Color(0xFF491B25),
    tertiary = Color(0xFF73502D),
    onTertiary = Color.White,
    background = Color(0xFFFCF7EF),
    onBackground = Color(0xFF301B19),
    surface = Color(0xFFFFFDF8),
    onSurface = Color(0xFF301B19),
    surfaceVariant = Color(0xFFF0E2D5),
    onSurfaceVariant = Color(0xFF634A45),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF0E5),
    surfaceContainer = Color(0xFFF5E8D8),
    surfaceContainerHigh = Color(0xFFEFE0CF),
    surfaceContainerHighest = Color(0xFFEADAC8),
    inverseSurface = Color(0xFF501522),
    inverseOnSurface = OnBurgundy,
    inversePrimary = Gold,
    outline = Color(0xFF8A6E65),
    outlineVariant = Color(0xFFDDC8BC),
)

private val Dark = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF3D250D),
    primaryContainer = Color(0xFF5E3815),
    onPrimaryContainer = Color(0xFFFFE1AA),
    secondary = Color(0xFFFFB3C1),
    onSecondary = Color(0xFF511525),
    secondaryContainer = Color(0xFF661F34),
    onSecondaryContainer = Color(0xFFFFE1E7),
    background = Color(0xFF230A12),
    onBackground = Color(0xFFFFECEB),
    surface = Color(0xFF2B0E17),
    onSurface = Color(0xFFFFECEB),
    surfaceVariant = Color(0xFF4D2934),
    onSurfaceVariant = Color(0xFFE9C2CB),
    surfaceContainerLowest = Color(0xFF1B070D),
    surfaceContainerLow = Color(0xFF31111B),
    surfaceContainer = Color(0xFF3C1521),
    surfaceContainerHigh = Color(0xFF4B1D2B),
    surfaceContainerHighest = Color(0xFF582635),
    outline = Color(0xFFBA909A),
    outlineVariant = Color(0xFF603841),
)

private val colorsByAccent = linkedMapOf(
    "themeEmerald" to ThemeGreenColors(),
    "themeRed" to ThemeRedColors(),
    "themePurple" to ThemePurpleColors(),
    "themeViolet" to ThemeVioletColors(),
    "themeYellow" to ThemeYellowColors(),
    "themeMono" to ThemeMonoColors(),
)
internal val appPaletteKeys = listOf("themeDefault") + colorsByAccent.keys

internal fun appPalette(accent: String, dark: Boolean): ColorScheme {
    val palette = colorsByAccent[accent]
    return if (dark) palette?.darkColors() ?: Dark else palette?.lightColors() ?: Light
}

internal fun useDarkAppearance(theme: String, systemDark: Boolean): Boolean =
    theme == "dark" || (theme == "system" && systemDark)

private val googleSans = FontFamily(
    Font(R.font.google_sans_regular, FontWeight.Normal),
    Font(R.font.google_sans_medium, FontWeight.Medium),
    Font(R.font.google_sans_bold, FontWeight.Bold),
)
private val FalahTypography = appTypography(googleSans)

internal fun falahColorScheme(
    context: Context,
    preferences: FalahPreferences,
    systemDark: Boolean = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES,
): ColorScheme {
    val dark = useDarkAppearance(preferences.theme, systemDark)
    return if (preferences.dynamicColors && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        appPalette(preferences.accent, dark)
    }
}

@Composable
internal fun FalahTheme(preferences: FalahPreferences, content: @Composable () -> Unit) {
    val scheme = falahColorScheme(LocalContext.current, preferences, isSystemInDarkTheme())
    MaterialTheme(colorScheme = scheme, typography = FalahTypography, content = content)
}

internal fun usesHybridLightBars(preferences: FalahPreferences, dark: Boolean): Boolean =
    !dark && preferences.accent == "themeDefault" && (!preferences.dynamicColors || Build.VERSION.SDK_INT < 31)

@Composable
internal fun FalahBarTheme(preferences: FalahPreferences, content: @Composable () -> Unit) {
    val dark = useDarkAppearance(preferences.theme, isSystemInDarkTheme())
    if (!usesHybridLightBars(preferences, dark)) {
        content()
        return
    }

    val base = MaterialTheme.colorScheme
    val bars = base.copy(
        primary = base.inversePrimary,
        onPrimary = base.onPrimaryContainer,
        onSurface = base.inverseOnSurface,
        onSurfaceVariant = base.inverseOnSurface.copy(alpha = 0.8f),
        surfaceContainer = base.inverseSurface,
        outlineVariant = base.inverseOnSurface.copy(alpha = 0.2f),
    )
    MaterialTheme(colorScheme = bars) {
        CompositionLocalProvider(LocalContentColor provides bars.onSurface, content = content)
    }
}

private fun appTypography(appFontFamily: FontFamily): Typography {
    val defaults = Typography()

    return Typography(
        headlineLarge = defaults.headlineLarge.copy(fontFamily = appFontFamily),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = appFontFamily),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = appFontFamily),
        bodyLarge = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        bodySmall = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        titleLarge = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.sp
        ),
        titleSmall = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        labelLarge = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp
        ),
        labelMedium = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        labelSmall = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp
        ),
        displayLarge = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = 0.sp
        ),
        displayMedium = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp
        ),
        displaySmall = TextStyle(
            fontFamily = appFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp
        ),
    )
}
