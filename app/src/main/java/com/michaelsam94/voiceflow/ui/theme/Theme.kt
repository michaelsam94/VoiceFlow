package com.michaelsam94.voiceflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class InkVoiceSemanticColors(
    val sageAccent: Color,
    val sageContainer: Color,
    val onSageContainer: Color,
    val indigoAccent: Color,
    val indigoContainer: Color,
    val onIndigoContainer: Color,
    val ochreAccent: Color,
    val ochreContainer: Color,
    val hairlineBorder: Color
)

private val LightSemanticColors = InkVoiceSemanticColors(
    sageAccent = BotanicalSage,
    sageContainer = SageContainer,
    onSageContainer = SageOnContainer,
    indigoAccent = SlateIndigo,
    indigoContainer = IndigoContainer,
    onIndigoContainer = IndigoOnContainer,
    ochreAccent = OchreAmber,
    ochreContainer = OchreContainer,
    hairlineBorder = HairlineInkLight
)

private val DarkSemanticColors = InkVoiceSemanticColors(
    sageAccent = SageDark,
    sageContainer = SageContainerDark,
    onSageContainer = SageOnContainerDark,
    indigoAccent = SlateIndigoDark,
    indigoContainer = IndigoContainerDark,
    onIndigoContainer = IndigoOnContainerDark,
    ochreAccent = OchreAmberDark,
    ochreContainer = OchreContainerDark,
    hairlineBorder = HairlineInkDark
)

val LocalInkVoiceColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = TerracottaInk,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = TerracottaOnContainer,
    secondary = BotanicalSage,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = SageOnContainer,
    tertiary = SlateIndigo,
    onTertiary = Color.White,
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = IndigoOnContainer,
    background = ArchivalPaper,
    onBackground = EspressoInk,
    surface = ArchivalPaper,
    onSurface = EspressoInk,
    surfaceVariant = SoftVellum,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainerLow = SoftVellum,
    surfaceContainer = SoftVellum,
    surfaceContainerHigh = WarmParchment,
    outline = HairlineInkLight,
    outlineVariant = HairlineInkLight,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = EspressoInk
)

private val DarkColorScheme = darkColorScheme(
    primary = WarmTerracottaDark,
    onPrimary = EspressoNight,
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = TerracottaOnContainerDark,
    secondary = SageDark,
    onSecondary = EspressoNight,
    secondaryContainer = SageContainerDark,
    onSecondaryContainer = SageOnContainerDark,
    tertiary = SlateIndigoDark,
    onTertiary = EspressoNight,
    tertiaryContainer = IndigoContainerDark,
    onTertiaryContainer = IndigoOnContainerDark,
    background = EspressoNight,
    onBackground = WarmBoneInk,
    surface = EspressoNight,
    onSurface = WarmBoneInk,
    surfaceVariant = DarkVellum,
    onSurfaceVariant = WarmTaupeMuted,
    surfaceContainerLow = DarkVellum,
    surfaceContainer = DarkVellum,
    surfaceContainerHigh = DarkParchment,
    outline = HairlineInkDark,
    outlineVariant = HairlineInkDark,
    error = CrimsonErrorDark,
    onError = EspressoNight,
    errorContainer = CrimsonContainerDark,
    onErrorContainer = WarmBoneInk
)

private val NotebookShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun InkVoiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalInkVoiceColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = NotebookShapes,
            content = content
        )
    }
}
