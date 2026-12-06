package dev.neroices.zibzip.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.ThemeMode

private val ZibZipLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF3A5BA9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDAE2FF),
    onPrimaryContainer = Color(0xFF001847),
    secondary = Color(0xFF565E71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDEE2F2),
    onSecondaryContainer = Color(0xFF141B2C),
    tertiary = Color(0xFF7B4A79),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD6FC),
    onTertiaryContainer = Color(0xFF351336),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF9FAFC),
    onBackground = Color(0xFF191B20),
    surface = Color(0xFFF9FAFC),
    onSurface = Color(0xFF191B20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF444750),
    outline = Color(0xFF757780),
    outlineVariant = Color(0xFFC5C7D1),
    inverseSurface = Color(0xFF2E3036),
    inverseOnSurface = Color(0xFFF1F2F7),
    inversePrimary = Color(0xFFB2C5FF),
    surfaceBright = Color(0xFFF9FAFC),
    surfaceDim = Color(0xFFD9DBE2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F4F9),
    surfaceContainer = Color(0xFFEEF0F5),
    surfaceContainerHigh = Color(0xFFE8EAF0),
    surfaceContainerHighest = Color(0xFFE2E4EB),
)

private val ZibZipDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFB2C5FF),
    onPrimary = Color(0xFF001847),
    primaryContainer = Color(0xFF1E3F8A),
    onPrimaryContainer = Color(0xFFDAE2FF),
    secondary = Color(0xFFC0C6DC),
    onSecondary = Color(0xFF293041),
    secondaryContainer = Color(0xFF3F4659),
    onSecondaryContainer = Color(0xFFDEE2F2),
    tertiary = Color(0xFFFAACF9),
    onTertiary = Color(0xFF471E47),
    tertiaryContainer = Color(0xFF613361),
    onTertiaryContainer = Color(0xFFFFD6FC),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF121316),
    onBackground = Color(0xFFE3E5EC),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE3E5EC),
    surfaceVariant = Color(0xFF444750),
    onSurfaceVariant = Color(0xFFC4C6D0),
    outline = Color(0xFF8E909A),
    outlineVariant = Color(0xFF444750),
    inverseSurface = Color(0xFFE3E5EC),
    inverseOnSurface = Color(0xFF2E3036),
    inversePrimary = Color(0xFF3A5BA9),
    surfaceBright = Color(0xFF373940),
    surfaceDim = Color(0xFF121316),
    surfaceContainerLowest = Color(0xFF0D0E11),
    surfaceContainerLow = Color(0xFF191A1F),
    surfaceContainer = Color(0xFF1D1E23),
    surfaceContainerHigh = Color(0xFF27292F),
    surfaceContainerHighest = Color(0xFF32343B),
)

/** Compact type scale: rows stay dense while sizes keep Material 3's hierarchy. */
private val ZibZipTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.1.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp, fontFeatureSettings = "tnum"),
)

private val ZibZipShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ZibZipTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> ZibZipDark
        else -> ZibZipLight
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = ZibZipTypography,
        shapes = ZibZipShapes
    ) {
        CompositionLocalProvider(
            LocalContentColor provides scheme.onSurface,
            content = content
        )
    }
}
