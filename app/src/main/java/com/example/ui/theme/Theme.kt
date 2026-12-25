package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ErgenekonColorScheme = darkColorScheme(
    primary = TurquoiseGlow,
    onPrimary = AbyssNight,
    primaryContainer = TurquoiseContainer,
    onPrimaryContainer = TurquoiseSoft,
    secondary = AntiqueGold,
    onSecondary = AbyssNight,
    secondaryContainer = DeepBronze,
    onSecondaryContainer = AntiqueGold,
    tertiary = HammeredBronze,
    onTertiary = ParchmentWhite,
    background = AbyssNight,
    onBackground = ParchmentWhite,
    surface = MidnightStone,
    onSurface = ParchmentWhite,
    surfaceVariant = SlateBlue,
    onSurfaceVariant = MutedSteel,
    outline = BorderStone,
    outlineVariant = BronzeBorder,
    error = CrimsonHealth,
    onError = ParchmentWhite,
    errorContainer = CrimsonDark,
    onErrorContainer = ParchmentWhite,
)

private val ErgenekonShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(10.dp),
)

@Composable
fun ErgenekonTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ErgenekonColorScheme,
        typography = ErgenekonTypography,
        shapes = ErgenekonShapes,
        content = content,
    )
}
