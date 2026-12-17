package com.example.core.engine

import androidx.annotation.DrawableRes
import com.example.R

data class CanvasPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val width: Int,
    val height: Int
)

data class StudioTemplate(
    val id: String,
    val name: String,
    val category: String,
    val aspectLabel: String,
    @DrawableRes val previewRes: Int,
    val accentHex: Long,
    val buildDocument: () -> PixoraDocument
)

object TemplateCatalog {
    val categories = listOf("All", "Social", "Editorial", "Poster", "Collage", "Invitation", "Mood Board")

    val canvasPresets = listOf(
        CanvasPreset("ig_post", "Instagram Post", "1:1 • 1080×1080", 1080, 1080),
        CanvasPreset("ig_portrait", "Instagram Portrait", "4:5 • 1080×1350", 1080, 1350),
        CanvasPreset("ig_story", "Story / Reel", "9:16 • 1080×1920", 1080, 1920),
        CanvasPreset("poster", "Editorial Poster", "2:3 • 1200×1800", 1200, 1800),
        CanvasPreset("portrait_34", "Portrait Photo", "3:4 • 1200×1600", 1200, 1600),
        CanvasPreset("landscape_43", "Landscape Photo", "4:3 • 1600×1200", 1600, 1200),
        CanvasPreset("yt_thumb", "YouTube Cover", "16:9 • 1920×1080", 1920, 1080),
        CanvasPreset("banner", "Wide Banner", "3:1 • 1500×500", 1500, 500)
    )

    val all: List<StudioTemplate> = listOf(
        StudioTemplate(
            id = "tpl_arch_issue",
            name = "SOLSTICE Issue 04",
            category = "Editorial",
            aspectLabel = "4:5",
            previewRes = R.drawable.img_hero_studio_1797481201641,
            accentHex = 0xFFC86D44
        ) {
            PixoraDocument(
                name = "SOLSTICE Issue 04",
                width = 1080,
                height = 1350,
                backgroundColor = 0xFF141210,
                layers = listOf(
                    PixoraLayer(name = "Archway Photo", type = LayerType.IMAGE, imageSource = SampleAssets.HERO, widthRatio = 1f, heightRatio = 1f),
                    PixoraLayer(name = "Top Rule", type = LayerType.SHAPE, shapeKind = ShapeKind.LINE, fillColor = 0xFFF7F2EA, strokeColor = 0xFFF7F2EA, strokeWidth = 3f, widthRatio = 0.86f, heightRatio = 0.01f, transform = LayerTransform(y = 0.07f)),
                    PixoraLayer(name = "Masthead", type = LayerType.TEXT, text = "SOLSTICE", fontKey = "playfair", fontSizeSp = 128f, letterSpacing = 0.14f, textColor = 0xFFF7F2EA, shadowRadius = 18f, transform = LayerTransform(y = 0.16f)),
                    PixoraLayer(name = "Issue Tag", type = LayerType.TEXT, text = "ISSUE 04  •  LIGHT & FORM", fontKey = "jetbrains_mono", fontSizeSp = 24f, isBold = false, letterSpacing = 0.18f, textColor = 0xFFF7F2EA, transform = LayerTransform(y = 0.89f))
                ),
                globalAdjustments = AdjustmentValues(filterId = "film_portra", filterIntensity = 0.65f, contrast = 0.08f)
            )
        },
        StudioTemplate(
            id = "tpl_portrait_story",
            name = "Autumn Portrait Story",
            category = "Social",
            aspectLabel = "9:16",
            previewRes = R.drawable.img_sample_portrait_1797481201965,
            accentHex = 0xFF4B6B7E
        ) {
            PixoraDocument(
                name = "Autumn Portrait Story",
                width = 1080,
                height = 1920,
                backgroundColor = 0xFF1E2A33,
                layers = listOf(
                    PixoraLayer(name = "Portrait Photo", type = LayerType.IMAGE, imageSource = SampleAssets.PORTRAIT, widthRatio = 1f, heightRatio = 1f),
                    PixoraLayer(name = "Inner Frame", type = LayerType.SHAPE, shapeKind = ShapeKind.FRAME, fillEnabled = false, strokeColor = 0xCCFFFFFF, strokeWidth = 4f, widthRatio = 0.86f, heightRatio = 0.88f),
                    PixoraLayer(name = "Headline", type = LayerType.TEXT, text = "QUIET\nLUXURY", fontKey = "bebas", fontSizeSp = 152f, lineSpacing = 0.92f, letterSpacing = 0.06f, textColor = 0xFFFFFFFF, textAlign = TextAlignMode.LEFT, transform = LayerTransform(x = 0.34f, y = 0.77f)),
                    PixoraLayer(name = "Spark Accent", type = LayerType.STICKER, stickerKind = StickerKind.SPARK, fillColor = 0xFFF59E0B, widthRatio = 0.09f, heightRatio = 0.09f, transform = LayerTransform(x = 0.82f, y = 0.14f))
                ),
                globalAdjustments = AdjustmentValues(filterId = "portrait_studio", filterIntensity = 0.55f, vignette = 0.22f)
            )
        },
        StudioTemplate(
            id = "tpl_botanical_post",
            name = "Minimal Scent Drop",
            category = "Social",
            aspectLabel = "1:1",
            previewRes = R.drawable.img_sample_botanical_1797481201429,
            accentHex = 0xFF9E7B56
        ) {
            PixoraDocument(
                name = "Minimal Scent Drop",
                width = 1080,
                height = 1080,
                backgroundColor = 0xFFEDE6DA,
                layers = listOf(
                    PixoraLayer(name = "Still Life", type = LayerType.IMAGE, imageSource = SampleAssets.BOTANICAL, widthRatio = 0.84f, heightRatio = 0.84f, shadowRadius = 30f, shadowOffsetY = 16f),
                    PixoraLayer(name = "Brand Title", type = LayerType.TEXT, text = "NO. 09 AMBER", fontKey = "playfair", fontSizeSp = 66f, letterSpacing = 0.08f, textColor = 0xFF1F1C18, transform = LayerTransform(y = 0.13f)),
                    PixoraLayer(name = "Subtitle", type = LayerType.TEXT, text = "BOTANICAL EAU DE PARFUM", fontKey = "jetbrains_mono", fontSizeSp = 22f, isBold = false, letterSpacing = 0.2f, textColor = 0xFF5A5248, transform = LayerTransform(y = 0.90f))
                ),
                globalAdjustments = AdjustmentValues(filterId = "aes_oat", filterIntensity = 0.35f)
            )
        },
        StudioTemplate(
            id = "tpl_night_poster",
            name = "Midnight Drift Poster",
            category = "Poster",
            aspectLabel = "2:3",
            previewRes = R.drawable.img_sample_street_1797481203364,
            accentHex = 0xFF2563EB
        ) {
            PixoraDocument(
                name = "Midnight Drift Poster",
                width = 1080,
                height = 1620,
                backgroundColor = 0xFF090C12,
                layers = listOf(
                    PixoraLayer(name = "Alley Photo", type = LayerType.IMAGE, imageSource = SampleAssets.STREET, widthRatio = 1f, heightRatio = 1f),
                    PixoraLayer(name = "Title", type = LayerType.TEXT, text = "MIDNIGHT", fontKey = "oswald", fontSizeSp = 158f, letterSpacing = 0.1f, textColor = 0xFF60A5FA, textStyle = TextStylePreset.NEON, transform = LayerTransform(y = 0.22f)),
                    PixoraLayer(name = "Sub", type = LayerType.TEXT, text = "AFTER RAIN • EXHIBITION", fontKey = "jetbrains_mono", fontSizeSp = 26f, letterSpacing = 0.18f, textColor = 0xFFFDE68A, transform = LayerTransform(y = 0.86f))
                ),
                globalAdjustments = AdjustmentValues(filterId = "film_cinestill", filterIntensity = 0.55f),
                globalEffects = listOf(EffectItem(type = EffectType.VIGNETTE, intensity = 0.38f))
            )
        },
        StudioTemplate(
            id = "tpl_collage_split",
            name = "Diptych Contrast",
            category = "Collage",
            aspectLabel = "4:3",
            previewRes = R.drawable.img_hero_studio_1797481201641,
            accentHex = 0xFF2F6BFF
        ) {
            PixoraDocument(
                name = "Diptych Contrast",
                width = 1440,
                height = 1080,
                backgroundColor = 0xFFF5F2EC,
                layers = listOf(
                    PixoraLayer(name = "Left Photo", type = LayerType.IMAGE, imageSource = SampleAssets.HERO, widthRatio = 0.45f, heightRatio = 0.84f, transform = LayerTransform(x = 0.265f, y = 0.5f)),
                    PixoraLayer(name = "Right Photo", type = LayerType.IMAGE, imageSource = SampleAssets.STREET, widthRatio = 0.45f, heightRatio = 0.84f, transform = LayerTransform(x = 0.735f, y = 0.5f)),
                    PixoraLayer(name = "Caption", type = LayerType.TEXT, text = "DAWN  /  DUSK", fontKey = "jetbrains_mono", fontSizeSp = 26f, letterSpacing = 0.22f, textColor = 0xFF18181B, transform = LayerTransform(y = 0.955f))
                )
            )
        },
        StudioTemplate(
            id = "tpl_collage_quad",
            name = "Atelier 4-Grid Board",
            category = "Mood Board",
            aspectLabel = "1:1",
            previewRes = R.drawable.img_sample_botanical_1797481201429,
            accentHex = 0xFFD97706
        ) {
            PixoraDocument(
                name = "Atelier 4-Grid Board",
                width = 1080,
                height = 1080,
                backgroundColor = 0xFF141519,
                layers = listOf(
                    PixoraLayer(name = "Top Left", type = LayerType.IMAGE, imageSource = SampleAssets.HERO, widthRatio = 0.44f, heightRatio = 0.40f, transform = LayerTransform(x = 0.26f, y = 0.24f)),
                    PixoraLayer(name = "Top Right", type = LayerType.IMAGE, imageSource = SampleAssets.PORTRAIT, widthRatio = 0.44f, heightRatio = 0.40f, transform = LayerTransform(x = 0.74f, y = 0.24f)),
                    PixoraLayer(name = "Bottom Left", type = LayerType.IMAGE, imageSource = SampleAssets.BOTANICAL, widthRatio = 0.44f, heightRatio = 0.40f, transform = LayerTransform(x = 0.26f, y = 0.68f)),
                    PixoraLayer(name = "Bottom Right", type = LayerType.IMAGE, imageSource = SampleAssets.STREET, widthRatio = 0.44f, heightRatio = 0.40f, transform = LayerTransform(x = 0.74f, y = 0.68f)),
                    PixoraLayer(name = "Label", type = LayerType.TEXT, text = "PALETTE STUDY 2026", fontKey = "space_grotesk", fontSizeSp = 30f, letterSpacing = 0.16f, textColor = 0xFFF3F1EC, transform = LayerTransform(y = 0.94f))
                )
            )
        },
        StudioTemplate(
            id = "tpl_scrapbook",
            name = "Polaroid Scrapbook",
            category = "Collage",
            aspectLabel = "4:5",
            previewRes = R.drawable.img_sample_portrait_1797481201965,
            accentHex = 0xFF10B981
        ) {
            PixoraDocument(
                name = "Polaroid Scrapbook",
                width = 1080,
                height = 1350,
                backgroundColor = 0xFFE9E2D4,
                layers = listOf(
                    PixoraLayer(name = "Card 1", type = LayerType.SHAPE, shapeKind = ShapeKind.RECTANGLE, fillColor = 0xFFFFFFFF, widthRatio = 0.56f, heightRatio = 0.44f, shadowRadius = 24f, transform = LayerTransform(x = 0.38f, y = 0.34f, rotation = -7f)),
                    PixoraLayer(name = "Photo 1", type = LayerType.IMAGE, imageSource = SampleAssets.HERO, widthRatio = 0.50f, heightRatio = 0.34f, transform = LayerTransform(x = 0.375f, y = 0.32f, rotation = -7f)),
                    PixoraLayer(name = "Card 2", type = LayerType.SHAPE, shapeKind = ShapeKind.RECTANGLE, fillColor = 0xFFFFFFFF, widthRatio = 0.54f, heightRatio = 0.44f, shadowRadius = 24f, transform = LayerTransform(x = 0.63f, y = 0.63f, rotation = 6f)),
                    PixoraLayer(name = "Photo 2", type = LayerType.IMAGE, imageSource = SampleAssets.BOTANICAL, widthRatio = 0.48f, heightRatio = 0.34f, transform = LayerTransform(x = 0.635f, y = 0.61f, rotation = 6f)),
                    PixoraLayer(name = "Note", type = LayerType.TEXT, text = "weekend notes", fontKey = "pacifico", fontSizeSp = 64f, isBold = false, textColor = 0xFF2B2620, transform = LayerTransform(x = 0.32f, y = 0.85f, rotation = -4f))
                )
            )
        },
        StudioTemplate(
            id = "tpl_invitation",
            name = "Gallery Opening Invite",
            category = "Invitation",
            aspectLabel = "4:5",
            previewRes = R.drawable.img_sample_botanical_1797481201429,
            accentHex = 0xFF78350F
        ) {
            PixoraDocument(
                name = "Gallery Opening Invite",
                width = 1080,
                height = 1350,
                backgroundColor = 0xFFF8F4EC,
                layers = listOf(
                    PixoraLayer(name = "Inset Photo", type = LayerType.IMAGE, imageSource = SampleAssets.BOTANICAL, widthRatio = 0.68f, heightRatio = 0.42f, transform = LayerTransform(y = 0.44f)),
                    PixoraLayer(name = "Border", type = LayerType.SHAPE, shapeKind = ShapeKind.FRAME, fillEnabled = false, strokeColor = 0xFF2B2620, strokeWidth = 3f, widthRatio = 0.90f, heightRatio = 0.92f),
                    PixoraLayer(name = "Eyebrow", type = LayerType.TEXT, text = "YOU ARE INVITED", fontKey = "jetbrains_mono", fontSizeSp = 22f, letterSpacing = 0.26f, textColor = 0xFF6B5E50, transform = LayerTransform(y = 0.13f)),
                    PixoraLayer(name = "Title", type = LayerType.TEXT, text = "Forms in Stone", fontKey = "playfair", fontSizeSp = 76f, isItalic = true, textColor = 0xFF1D1A16, transform = LayerTransform(y = 0.19f)),
                    PixoraLayer(name = "Details", type = LayerType.TEXT, text = "FRIDAY, OCTOBER 18 • 7 PM\nATELIER NORTH, STUDIO 4B", fontKey = "lora", fontSizeSp = 28f, isBold = false, lineSpacing = 1.4f, textColor = 0xFF2B2620, transform = LayerTransform(y = 0.78f))
                )
            )
        }
    )

    fun buildCollage(sources: List<String>, layout: String): PixoraDocument {
        val imgs = sources.ifEmpty { listOf(SampleAssets.HERO, SampleAssets.PORTRAIT, SampleAssets.BOTANICAL, SampleAssets.STREET) }
        val layers = mutableListOf<PixoraLayer>()
        when (layout) {
            "2_split" -> {
                layers += PixoraLayer(name = "Photo 1", type = LayerType.IMAGE, imageSource = imgs[0], widthRatio = 0.47f, heightRatio = 0.90f, transform = LayerTransform(x = 0.255f, y = 0.5f))
                layers += PixoraLayer(name = "Photo 2", type = LayerType.IMAGE, imageSource = imgs.getOrElse(1) { imgs[0] }, widthRatio = 0.47f, heightRatio = 0.90f, transform = LayerTransform(x = 0.745f, y = 0.5f))
            }
            "3_editorial" -> {
                layers += PixoraLayer(name = "Hero Slot", type = LayerType.IMAGE, imageSource = imgs[0], widthRatio = 0.54f, heightRatio = 0.90f, transform = LayerTransform(x = 0.30f, y = 0.5f))
                layers += PixoraLayer(name = "Top Right", type = LayerType.IMAGE, imageSource = imgs.getOrElse(1) { imgs[0] }, widthRatio = 0.37f, heightRatio = 0.435f, transform = LayerTransform(x = 0.78f, y = 0.268f))
                layers += PixoraLayer(name = "Bottom Right", type = LayerType.IMAGE, imageSource = imgs.getOrElse(2) { imgs[0] }, widthRatio = 0.37f, heightRatio = 0.435f, transform = LayerTransform(x = 0.78f, y = 0.732f))
            }
            "4_grid" -> {
                val positions = listOf(0.26f to 0.26f, 0.74f to 0.26f, 0.26f to 0.74f, 0.74f to 0.74f)
                positions.forEachIndexed { idx, (px, py) ->
                    layers += PixoraLayer(
                        name = "Slot ${idx + 1}",
                        type = LayerType.IMAGE,
                        imageSource = imgs[idx % imgs.size],
                        widthRatio = 0.45f,
                        heightRatio = 0.45f,
                        transform = LayerTransform(x = px, y = py)
                    )
                }
            }
            else -> { // freestyle
                val tilts = listOf(-8f, 6f, -4f, 9f)
                imgs.take(4).forEachIndexed { idx, src ->
                    layers += PixoraLayer(
                        name = "Frame ${idx + 1}",
                        type = LayerType.SHAPE,
                        shapeKind = ShapeKind.RECTANGLE,
                        fillColor = 0xFFFFFFFF,
                        widthRatio = 0.46f,
                        heightRatio = 0.46f,
                        shadowRadius = 20f,
                        transform = LayerTransform(x = 0.3f + (idx % 2) * 0.4f, y = 0.32f + (idx / 2) * 0.36f, rotation = tilts[idx % tilts.size])
                    )
                    layers += PixoraLayer(
                        name = "Photo ${idx + 1}",
                        type = LayerType.IMAGE,
                        imageSource = src,
                        widthRatio = 0.41f,
                        heightRatio = 0.41f,
                        transform = LayerTransform(x = 0.3f + (idx % 2) * 0.4f, y = 0.32f + (idx / 2) * 0.36f, rotation = tilts[idx % tilts.size])
                    )
                }
            }
        }
        return PixoraDocument(
            name = "Collage Studio",
            width = 1080,
            height = 1080,
            backgroundColor = 0xFFF4F1EA,
            layers = layers
        )
    }
}
