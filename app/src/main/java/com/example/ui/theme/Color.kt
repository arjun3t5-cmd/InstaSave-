package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand Studio Accents
val CoralPrimary = Color(0xFFFF4F66)
val CoralPrimaryPressed = Color(0xFFE03E55)
val CoralContainerDark = Color(0xFF3A1822)
val CoralOnContainerDark = Color(0xFFFFD8DE)

val AmberSecondary = Color(0xFFFFA657)
val AmberContainerDark = Color(0xFF362413)
val AmberOnContainerDark = Color(0xFFFFDFC2)

val VioletTertiary = Color(0xFF9E8CFF)
val SuccessMint = Color(0xFF38D399)
val SuccessMintDarkBg = Color(0xFF102E24)
val ErrorCrimson = Color(0xFFFF6B7A)
val ErrorContainerDark = Color(0xFF38161B)

// Obsidian Dark Surfaces
val ObsidianBg = Color(0xFF0E0E14)
val ObsidianSurface = Color(0xFF13131A)
val ObsidianSurfaceLow = Color(0xFF171720)
val ObsidianSurfaceContainer = Color(0xFF1C1C27)
val ObsidianSurfaceHigh = Color(0xFF242432)
val ObsidianSurfaceHighest = Color(0xFF2E2E3F)
val ObsidianOnSurface = Color(0xFFF3F3F8)
val ObsidianOnSurfaceVariant = Color(0xFFA7A7BE)
val ObsidianOutline = Color(0xFF3B3B50)
val ObsidianOutlineVariant = Color(0xFF262635)

// Warm Pearl Light Surfaces
val PearlBg = Color(0xFFF8F6F4)
val PearlSurface = Color(0xFFFFFDFB)
val PearlSurfaceLow = Color(0xFFF2EFEA)
val PearlSurfaceContainer = Color(0xFFECE8E2)
val PearlSurfaceHigh = Color(0xFFE4DFD8)
val PearlSurfaceHighest = Color(0xFFDAD4CC)
val PearlOnSurface = Color(0xFF1A181C)
val PearlOnSurfaceVariant = Color(0xFF615C66)
val PearlOutline = Color(0xFFC9C2BA)
val PearlOutlineVariant = Color(0xFFE5DFD7)

val CoralPrimaryLight = Color(0xFFD93650)
val CoralContainerLight = Color(0xFFFFE5E9)
val CoralOnContainerLight = Color(0xFF4B0010)
val AmberSecondaryLight = Color(0xFFC96A12)
val AmberContainerLight = Color(0xFFFFEBD6)
val AmberOnContainerLight = Color(0xFF3B1B00)

val BrandGradient = Brush.horizontalGradient(
    colors = listOf(CoralPrimary, AmberSecondary)
)

val BrandVerticalGradient = Brush.verticalGradient(
    colors = listOf(CoralPrimary, Color(0xFFFF725C), AmberSecondary)
)
