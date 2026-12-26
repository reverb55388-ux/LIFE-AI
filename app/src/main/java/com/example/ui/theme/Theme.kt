package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LifeAiDarkColorScheme = darkColorScheme(
    primary = LifeBluePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0E3A85),
    onPrimaryContainer = Color(0xFFD6E7FF),
    secondary = LifeCyanAccent,
    onSecondary = Color(0xFF002333),
    secondaryContainer = Color(0xFF00455E),
    onSecondaryContainer = Color(0xFFBDF2FF),
    tertiary = LifeEmerald,
    onTertiary = Color(0xFF002A11),
    tertiaryContainer = Color(0xFF004D21),
    onTertiaryContainer = Color(0xFFBAFFD0),
    background = NavyVoid,
    onBackground = DarkTextPrimary,
    surface = NavySurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = NavyCard,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = NavyVoid,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyCardElevated,
    surfaceContainerHighest = Color(0xFF21427A),
    outline = NavyOutline,
    outlineVariant = Color(0xFF1C3561),
    error = LifeCoral,
    onError = Color.White
)

private val LifeAiLightColorScheme = lightColorScheme(
    primary = LifeBlueDeep,
    onPrimary = Color.White,
    primaryContainer = SoftBlueContainer,
    onPrimaryContainer = Color(0xFF002668),
    secondary = Color(0xFF0099D6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4F3FF),
    onSecondaryContainer = Color(0xFF003247),
    tertiary = LifeEmeraldDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD0FBE0),
    onTertiaryContainer = Color(0xFF003D1A),
    background = IceBackground,
    onBackground = LightTextPrimary,
    surface = PureWhite,
    onSurface = LightTextPrimary,
    surfaceVariant = SoftBlueTint,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Color(0xFFF7FAFF),
    surfaceContainer = SoftBlueTint,
    surfaceContainerHigh = SoftBlueContainer,
    surfaceContainerHighest = Color(0xFFC4DAFC),
    outline = LightOutline,
    outlineVariant = Color(0xFFDDE9FA),
    error = Color(0xFFD92D42),
    onError = Color.White
)

val LifeAiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LifeAiTheme(
    themeMode: String = "DARK",
    languageCode: String = "bn",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) LifeAiDarkColorScheme else LifeAiLightColorScheme
    val layoutDirection = if (languageCode == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildLifeAiTypography(languageCode),
            shapes = LifeAiShapes,
            content = content
        )
    }
}
