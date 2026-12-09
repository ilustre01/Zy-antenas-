package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ZyDarkColorScheme = darkColorScheme(
    primary = TechCyan,
    onPrimary = GraphiteDeep,
    primaryContainer = Color(0xFF08353B),
    onPrimaryContainer = TechCyan,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF102A52),
    onSecondaryContainer = Color(0xFF9AC2FF),
    tertiary = SignalGreen,
    onTertiary = GraphiteDeep,
    background = GraphiteDeep,
    onBackground = TextPrimaryDark,
    surface = GraphiteSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = TextSecondaryDark,
    outline = GraphiteCardBorder,
    error = CoralCritical
)

private val ZyLightColorScheme = lightColorScheme(
    primary = TechLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F4EF),
    onPrimaryContainer = Color(0xFF003833),
    secondary = TechLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E6FF),
    onSecondaryContainer = Color(0xFF0D3264),
    tertiary = Color(0xFF008F47),
    onTertiary = Color.White,
    background = TechLightBg,
    onBackground = TextPrimaryLight,
    surface = TechLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = TechLightCard,
    onSurfaceVariant = TextSecondaryLight,
    outline = TechLightBorder,
    error = Color(0xFFC62828)
)

val ZyShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun ZyAntennaLabTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZyDarkColorScheme else ZyLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ZyShapes,
        content = content
    )
}
