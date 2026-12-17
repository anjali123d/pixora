package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light "Warm Alabaster Atelier" palette
val AlabasterBg = Color(0xFFF6F4EE)
val IvorySurface = Color(0xFFFFFFFF)
val StoneSurfaceLow = Color(0xFFF0EDE5)
val StoneSurfaceContainer = Color(0xFFE9E4D9)
val StoneSurfaceHigh = Color(0xFFE0DACB)
val ObsidianInk = Color(0xFF141518)
val SlateInk = Color(0xFF4F5562)
val MutedStone = Color(0xFF7B808C)
val HairlineLight = Color(0xFFD6D0C3)

// Dark "Charcoal Darkroom" palette
val CharcoalBg = Color(0xFF0E1014)
val GraphiteSurface = Color(0xFF15181E)
val SlateSurfaceLow = Color(0xFF1A1D25)
val SlateSurfaceContainer = Color(0xFF212530)
val SlateSurfaceHigh = Color(0xFF2B303E)
val WarmPaperInk = Color(0xFFF3F1EB)
val SilverInk = Color(0xFFB4B9C6)
val DimSlate = Color(0xFF7D8494)
val HairlineDark = Color(0xFF2F3544)

// Editor canvas workspace backdrops (selectable by user)
enum class EditorBackdrop(val key: String, val label: String, val color: Color) {
    CHARCOAL("charcoal", "Charcoal", Color(0xFF111318)),
    OBSIDIAN("obsidian", "Obsidian", Color(0xFF07080A)),
    NEUTRAL("neutral", "Neutral 18%", Color(0xFF2A2C31)),
    SLATE("slate", "Cool Slate", Color(0xFF1E242E)),
    WARM_DARK("warm_dark", "Warm Espresso", Color(0xFF1A1714))
}

// Selectable studio accent palettes
enum class StudioAccent(
    val key: String,
    val label: String,
    val primaryLight: Color,
    val primaryContainerLight: Color,
    val onPrimaryContainerLight: Color,
    val primaryDark: Color,
    val primaryContainerDark: Color,
    val onPrimaryContainerDark: Color,
    val secondary: Color
) {
    COBALT(
        key = "cobalt",
        label = "Cobalt",
        primaryLight = Color(0xFF1F57E8),
        primaryContainerLight = Color(0xFFDCE6FF),
        onPrimaryContainerLight = Color(0xFF0A246A),
        primaryDark = Color(0xFF6B9BFF),
        primaryContainerDark = Color(0xFF18367A),
        onPrimaryContainerDark = Color(0xFFDCE6FF),
        secondary = Color(0xFFD98A16)
    ),
    VERMILION(
        key = "vermilion",
        label = "Vermilion",
        primaryLight = Color(0xFFD1402B),
        primaryContainerLight = Color(0xFFFFDFDA),
        onPrimaryContainerLight = Color(0xFF5A140A),
        primaryDark = Color(0xFFFF8370),
        primaryContainerDark = Color(0xFF6E2014),
        onPrimaryContainerDark = Color(0xFFFFDFDA),
        secondary = Color(0xFF1E7E72)
    ),
    EMERALD(
        key = "emerald",
        label = "Emerald",
        primaryLight = Color(0xFF0C7C59),
        primaryContainerLight = Color(0xFFD1F4E7),
        onPrimaryContainerLight = Color(0xFF043827),
        primaryDark = Color(0xFF4AD3A4),
        primaryContainerDark = Color(0xFF0B4E38),
        onPrimaryContainerDark = Color(0xFFD1F4E7),
        secondary = Color(0xFFD98A16)
    ),
    AMBER(
        key = "amber",
        label = "Amber",
        primaryLight = Color(0xFFB46308),
        primaryContainerLight = Color(0xFFFFE7C7),
        onPrimaryContainerLight = Color(0xFF4A2500),
        primaryDark = Color(0xFFFBB04C),
        primaryContainerDark = Color(0xFF643804),
        onPrimaryContainerDark = Color(0xFFFFE7C7),
        secondary = Color(0xFF2864E6)
    ),
    IRIS(
        key = "iris",
        label = "Iris",
        primaryLight = Color(0xFF4F46E5),
        primaryContainerLight = Color(0xFFE3E2FF),
        onPrimaryContainerLight = Color(0xFF1D1673),
        primaryDark = Color(0xFF9E99FF),
        primaryContainerDark = Color(0xFF2F288E),
        onPrimaryContainerDark = Color(0xFFE3E2FF),
        secondary = Color(0xFF0E9F6E)
    ),
    ROSE(
        key = "rose",
        label = "Crimson",
        primaryLight = Color(0xFFC2185B),
        primaryContainerLight = Color(0xFFFFD8E6),
        onPrimaryContainerLight = Color(0xFF560525),
        primaryDark = Color(0xFFFF7BAC),
        primaryContainerDark = Color(0xFF6B0D33),
        onPrimaryContainerDark = Color(0xFFFFD8E6),
        secondary = Color(0xFF2F6BFF)
    );

    companion object {
        fun fromKey(key: String): StudioAccent = entries.firstOrNull { it.key == key } ?: COBALT
    }
}

val StudioSuccess = Color(0xFF16A34A)
val StudioWarning = Color(0xFFD97706)
val StudioErrorLight = Color(0xFFBA1A1A)
val StudioErrorDark = Color(0xFFFFB4AB)
