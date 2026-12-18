package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.ThemeMode

@Immutable
data class ShavSemanticColors(
    val heroPurpleStart: Color = StudioPurpleSecondary,
    val heroPurpleEnd: Color = Color(0xFF5D22D9),
    val heroCoralStart: Color = StudioCoralTertiary,
    val heroCoralEnd: Color = Color(0xFFE0315A),
    val trackTextAccent: Color = StudioEmeraldTrack,
    val trackImageAccent: Color = StudioAmberClip,
    val trackAudioAccent: Color = StudioTealToggle,
    val timelineSelectionGlow: Color = Color(0xFFFACC15),
    val playheadCrimson: Color = StudioCrimsonAction,
    val toggleActiveCyan: Color = StudioTealToggle,
    val fxAccentEmerald: Color = Color(0xFF10B981),
    val curveLineGreen: Color = Color(0xFF22C55E),
    val snapGuideRed: Color = Color(0xFFEF4444),
    val eqPurple: Color = Color(0xFF9F7AEA)
)

val LocalShavColors = staticCompositionLocalOf { ShavSemanticColors() }

private val ShavDarkColorScheme: ColorScheme = darkColorScheme(
    primary = StudioCyanPrimary,
    onPrimary = StudioOnPrimaryDark,
    primaryContainer = Color(0xFF004C6E),
    onPrimaryContainer = Color(0xFFC8EFFF),
    secondary = StudioPurpleSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF331B61),
    onSecondaryContainer = Color(0xFFE9DDFF),
    tertiary = StudioCoralTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF5E1629),
    onTertiaryContainer = Color(0xFFFFD9E0),
    background = StudioBgDark,
    onBackground = StudioTextPrimaryDark,
    surface = StudioSurfaceDark,
    onSurface = StudioTextPrimaryDark,
    surfaceVariant = StudioSurfaceContainerHighDark,
    onSurfaceVariant = StudioTextSecondaryDark,
    surfaceContainerLowest = StudioBgDark,
    surfaceContainerLow = StudioSurfaceContainerLowDark,
    surfaceContainer = StudioSurfaceContainerDark,
    surfaceContainerHigh = StudioSurfaceContainerHighDark,
    surfaceContainerHighest = StudioSurfaceContainerHighestDark,
    outline = StudioOutlineDark,
    outlineVariant = StudioOutlineVariantDark,
    error = StudioCrimsonAction,
    onError = Color.White
)

private val ShavLightColorScheme: ColorScheme = lightColorScheme(
    primary = StudioCyanPrimaryLight,
    onPrimary = StudioOnPrimaryLight,
    primaryContainer = Color(0xFFD0E8FF),
    onPrimaryContainer = Color(0xFF001E38),
    secondary = StudioPurpleSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE0FF),
    onSecondaryContainer = Color(0xFF27005D),
    tertiary = StudioCoralTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCE2),
    onTertiaryContainer = Color(0xFF400014),
    background = StudioBgLight,
    onBackground = StudioTextPrimaryLight,
    surface = StudioSurfaceLight,
    onSurface = StudioTextPrimaryLight,
    surfaceVariant = StudioSurfaceContainerHighLight,
    onSurfaceVariant = StudioTextSecondaryLight,
    surfaceContainerLowest = StudioSurfaceLight,
    surfaceContainerLow = StudioSurfaceContainerLowLight,
    surfaceContainer = StudioSurfaceContainerLight,
    surfaceContainerHigh = StudioSurfaceContainerHighLight,
    surfaceContainerHighest = StudioSurfaceContainerHighestLight,
    outline = StudioOutlineLight,
    outlineVariant = StudioOutlineVariantLight,
    error = StudioCrimsonAction,
    onError = Color.White
)

@Composable
fun ShavEditorTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> ShavDarkColorScheme
        else -> ShavLightColorScheme
    }

    CompositionLocalProvider(LocalShavColors provides ShavSemanticColors()) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ShavTypography,
            content = content
        )
    }
}
