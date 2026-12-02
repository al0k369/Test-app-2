package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// PRD 4.1 Color System: OLED Dark & Neon Purple Palette
val PitchBlack = Color(0xFF0B0B0E)
val DeepObsidian = Color(0xFF121216)
val CharcoalTrack = Color(0xFF1F1F24)

// Card & Tile Gradient Colors
val DeepMidnightPlum = Color(0xFF180D26)
val RoyalDarkPurple = Color(0xFF2D124D)

// Accents & Glowing Highlights
val DeepViolet = Color(0xFF6D28D9)
val ElectricViolet = Color(0xFFA855F7)
val NeonLilac = Color(0xFFC084FC)
val ElectricVioletBorder = Color(0x4DA855F7) // rgba(168, 85, 247, 0.3)
val NeonGlowSoft = Color(0x33C084FC)

// Text Hierarchy
val PureWhite = Color(0xFFFFFFFF)
val MutedLavenderGrey = Color(0xFFA1A1AA)
val SubtleSlateGrey = Color(0xFF71717A)

// Status Colors
val NeonEmerald = Color(0xFF34D399)
val NeonAmber = Color(0xFFFBBF24)
val NeonCoral = Color(0xFFF87171)

// Pre-built PRD Gradient Brushes
object RunTrackGradients {
    val MetricTileGradient = Brush.linearGradient(
        colors = listOf(DeepMidnightPlum, RoyalDarkPurple)
    )

    val ActiveToggleGradient = Brush.horizontalGradient(
        colors = listOf(DeepViolet, ElectricViolet)
    )

    val HeroBannerGradient = Brush.verticalGradient(
        colors = listOf(RoyalDarkPurple, DeepMidnightPlum, PitchBlack)
    )

    val GlowingAccentGradient = Brush.horizontalGradient(
        colors = listOf(ElectricViolet, NeonLilac)
    )
}
