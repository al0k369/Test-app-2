package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RunTrackOledColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = PureWhite,
    primaryContainer = RoyalDarkPurple,
    onPrimaryContainer = NeonLilac,
    secondary = NeonLilac,
    onSecondary = PitchBlack,
    secondaryContainer = DeepMidnightPlum,
    onSecondaryContainer = PureWhite,
    tertiary = DeepViolet,
    onTertiary = PureWhite,
    background = PitchBlack,
    onBackground = PureWhite,
    surface = DeepObsidian,
    onSurface = PureWhite,
    surfaceVariant = DeepMidnightPlum,
    onSurfaceVariant = MutedLavenderGrey,
    outline = ElectricVioletBorder,
    error = NeonCoral,
    onError = PitchBlack
)

@Composable
fun RunTrackTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RunTrackOledColorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    RunTrackTheme(content = content)
}
