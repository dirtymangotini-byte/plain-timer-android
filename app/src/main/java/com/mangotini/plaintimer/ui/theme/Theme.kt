package com.mangotini.plaintimer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF3E5C50),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE8E0),
    onPrimaryContainer = Color(0xFF242821),
    secondary = Color(0xFF96613D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4E4D5),
    onSecondaryContainer = Color(0xFF242821),
    tertiary = Color(0xFF6A6840),
    background = Color(0xFFF7F4EC),
    onBackground = Color(0xFF242821),
    surface = Color(0xFFFFFDF8),
    onSurface = Color(0xFF242821),
    surfaceVariant = Color(0xFFEDE8DD),
    onSurfaceVariant = Color(0xFF676B62),
    outline = Color(0xFFA9A294),
    outlineVariant = Color(0xFFDDD8CC),
    error = Color(0xFF9B3F34),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C9B8),
    onPrimary = Color(0xFF123126),
    primaryContainer = Color(0xFF2A493D),
    onPrimaryContainer = Color(0xFFD6EBDD),
    secondary = Color(0xFFE2B791),
    onSecondary = Color(0xFF3E2413),
    secondaryContainer = Color(0xFF4B3524),
    onSecondaryContainer = Color(0xFFFFDCC0),
    tertiary = Color(0xFFCFCA98),
    background = Color(0xFF121714),
    onBackground = Color(0xFFE4EAE3),
    surface = Color(0xFF171D19),
    onSurface = Color(0xFFE4EAE3),
    surfaceVariant = Color(0xFF28312B),
    onSurfaceVariant = Color(0xFFBCC7BE),
    outline = Color(0xFF869188),
    outlineVariant = Color(0xFF3A443D),
    error = Color(0xFFF2B8B0),
    onError = Color(0xFF601410)
)

private val AppTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.5).sp
        ),
        headlineMedium = base.headlineMedium.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp
        ),
        headlineSmall = base.headlineSmall.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold
        ),
        titleLarge = base.titleLarge.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold
        ),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(26.dp)
)

val TimerNumberStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Light,
    fontSize = 76.sp,
    lineHeight = 86.sp,
    letterSpacing = (-1.5).sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun PlainTimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
