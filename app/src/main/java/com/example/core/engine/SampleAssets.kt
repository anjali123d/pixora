package com.example.core.engine

import androidx.annotation.DrawableRes
import com.example.R

data class BundledSample(
    val key: String,
    val title: String,
    @DrawableRes val resId: Int,
    val aspect: String
)

object SampleAssets {
    const val HERO = "sample:hero"
    const val PORTRAIT = "sample:portrait"
    const val BOTANICAL = "sample:botanical"
    const val STREET = "sample:street"

    val all: List<BundledSample> = listOf(
        BundledSample(HERO, "Archway Golden Hour", R.drawable.img_hero_studio_1797481201641, "16:9"),
        BundledSample(PORTRAIT, "Studio Editorial", R.drawable.img_sample_portrait_1797481201965, "3:4"),
        BundledSample(BOTANICAL, "Travertine Still Life", R.drawable.img_sample_botanical_1797481201429, "1:1"),
        BundledSample(STREET, "Rainy Neon Alley", R.drawable.img_sample_street_1797481203364, "4:3")
    )

    @DrawableRes
    fun drawableForKey(key: String?): Int? = when (key) {
        HERO -> R.drawable.img_hero_studio_1797481201641
        PORTRAIT -> R.drawable.img_sample_portrait_1797481201965
        BOTANICAL -> R.drawable.img_sample_botanical_1797481201429
        STREET -> R.drawable.img_sample_street_1797481203364
        else -> null
    }
}
