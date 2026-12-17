package com.example.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SpaceGroteskFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val PlusJakartaFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val JetBrainsMonoFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val PlayfairDisplayFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val BebasNeueFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))
val PacificoFamily = FontFamily(Font(R.font.pacifico, FontWeight.Normal))
val OswaldFamily = FontFamily(Font(R.font.oswald, FontWeight.Normal))
val LoraFamily = FontFamily(Font(R.font.lora, FontWeight.Normal))

enum class StudioFont(
    val key: String,
    val label: String,
    val family: FontFamily,
    @FontRes val resId: Int
) {
    SPACE_GROTESK("space_grotesk", "Space Grotesk", SpaceGroteskFamily, R.font.space_grotesk),
    PLUS_JAKARTA("plus_jakarta", "Jakarta Sans", PlusJakartaFamily, R.font.plus_jakarta_sans),
    PLAYFAIR("playfair", "Playfair Display", PlayfairDisplayFamily, R.font.playfair_display),
    BEBAS("bebas", "Bebas Neue", BebasNeueFamily, R.font.bebas_neue),
    OSWALD("oswald", "Oswald", OswaldFamily, R.font.oswald),
    LORA("lora", "Lora Serif", LoraFamily, R.font.lora),
    PACIFICO("pacifico", "Pacifico Script", PacificoFamily, R.font.pacifico),
    JETBRAINS_MONO("jetbrains_mono", "JetBrains Mono", JetBrainsMonoFamily, R.font.jetbrains_mono);

    companion object {
        fun fromKey(key: String): StudioFont = entries.firstOrNull { it.key == key } ?: SPACE_GROTESK
    }
}

enum class UiFontPreference(
    val key: String,
    val label: String,
    val display: FontFamily,
    val body: FontFamily
) {
    STUDIO("studio", "Studio (Grotesk)", SpaceGroteskFamily, PlusJakartaFamily),
    EDITORIAL("editorial", "Editorial (Serif)", PlayfairDisplayFamily, LoraFamily),
    TECHNICAL("technical", "Technical (Mono)", SpaceGroteskFamily, JetBrainsMonoFamily),
    CLEAN("clean", "Clean (Jakarta)", PlusJakartaFamily, PlusJakartaFamily);

    companion object {
        fun fromKey(key: String): UiFontPreference = entries.firstOrNull { it.key == key } ?: STUDIO
    }
}

fun buildPixoraTypography(pref: UiFontPreference = UiFontPreference.STUDIO): Typography {
    val d = pref.display
    val b = pref.body
    return Typography(
        displayLarge = TextStyle(fontFamily = d, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.8).sp),
        displayMedium = TextStyle(fontFamily = d, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
        headlineLarge = TextStyle(fontFamily = d, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontFamily = d, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
        headlineSmall = TextStyle(fontFamily = d, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
        titleLarge = TextStyle(fontFamily = d, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
        titleMedium = TextStyle(fontFamily = b, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
        titleSmall = TextStyle(fontFamily = b, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
        bodyLarge = TextStyle(fontFamily = b, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = b, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
        bodySmall = TextStyle(fontFamily = b, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = b, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp),
        labelMedium = TextStyle(fontFamily = b, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, lineHeight = 15.sp, letterSpacing = 0.3.sp),
        labelSmall = TextStyle(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.6.sp)
    )
}
