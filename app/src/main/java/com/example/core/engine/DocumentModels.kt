package com.example.core.engine

import java.util.UUID

fun newId(prefix: String = "id"): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

enum class BlendModeType(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    SOFT_LIGHT("Soft Light"),
    HARD_LIGHT("Hard Light"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    COLOR_DODGE("Color Dodge"),
    COLOR_BURN("Color Burn"),
    DIFFERENCE("Difference"),
    EXCLUSION("Exclusion"),
    HUE("Hue"),
    SATURATION("Saturation"),
    COLOR("Color"),
    LUMINOSITY("Luminosity");

    companion object {
        fun fromName(name: String): BlendModeType = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

enum class LayerType(val label: String) {
    IMAGE("Image"),
    TEXT("Text"),
    SHAPE("Shape"),
    DRAWING("Drawing"),
    STICKER("Sticker"),
    ADJUSTMENT("Adjustment"),
    EFFECT("Effect"),
    GROUP("Group");

    companion object {
        fun fromName(name: String): LayerType = entries.firstOrNull { it.name == name } ?: IMAGE
    }
}

enum class ShapeKind(val label: String) {
    RECTANGLE("Rectangle"),
    ROUNDED_RECT("Rounded"),
    CIRCLE("Circle"),
    TRIANGLE("Triangle"),
    PENTAGON("Pentagon"),
    HEXAGON("Hexagon"),
    STAR("Star"),
    HEART("Heart"),
    ARROW("Arrow"),
    LINE("Line"),
    FRAME("Frame"),
    BADGE("Badge");

    companion object {
        fun fromName(name: String): ShapeKind = entries.firstOrNull { it.name == name } ?: RECTANGLE
    }
}

enum class StickerKind(val label: String, val glyph: String, val category: String, val defaultColor: Long) {
    SPARK("Spark", "✦", "Minimal", 0xFFF59E0B),
    STAR_EIGHT("Starburst", "✳", "Minimal", 0xFF2F6BFF),
    ARROW_NE("Arrow", "↗", "Editorial", 0xFFFFFFFF),
    CHECK_BADGE("Verified", "✓", "Badges", 0xFF10B981),
    SUN("Sun", "☀", "Nature", 0xFFF59E0B),
    MOON("Crescent", "☾", "Nature", 0xFFE2E8F0),
    FLOWER("Blossom", "✿", "Nature", 0xFFF472B6),
    HEART_SOLID("Heart", "♥", "Expressive", 0xFFEF4444),
    CROWN("Crown", "♛", "Badges", 0xFFFBBF24),
    DIAMOND("Diamond", "◆", "Minimal", 0xFF38BDF8),
    BOLT("Bolt", "⚡", "Expressive", 0xFFFACC15),
    CIRCLE_DOT("Target", "◎", "Editorial", 0xFFFFFFFF),
    PLUS_GRID("Crosshair", "⊹", "Editorial", 0xFF94A3B8),
    MUSIC("Note", "♪", "Expressive", 0xFFA78BFA),
    LEAF("Clover", "☘", "Nature", 0xFF34D399),
    QUOTE("Quote", "❝", "Editorial", 0xFFFFFFFF);

    companion object {
        fun fromName(name: String): StickerKind = entries.firstOrNull { it.name == name } ?: SPARK
    }
}

enum class TextAlignMode(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right");

    companion object {
        fun fromName(name: String): TextAlignMode = entries.firstOrNull { it.name == name } ?: CENTER
    }
}

enum class TextStylePreset(val label: String) {
    PLAIN("Clean"),
    GRADIENT("Gradient"),
    OUTLINE("Outline"),
    NEON("Neon"),
    EXTRUDED_3D("3D"),
    METALLIC("Metallic"),
    GLITCH("Glitch"),
    MASKED_PILL("Badge");

    companion object {
        fun fromName(name: String): TextStylePreset = entries.firstOrNull { it.name == name } ?: PLAIN
    }
}

enum class BrushTool(val label: String, val isEraser: Boolean = false) {
    BRUSH("Brush"),
    PENCIL("Pencil"),
    PEN("Pen"),
    ERASER("Eraser", true),
    SMUDGE("Smudge"),
    BLUR("Blur"),
    DODGE("Dodge"),
    BURN("Burn"),
    CLONE("Clone"),
    HEAL("Heal"),
    EYEDROPPER("Picker");
}

enum class BrushStyle(val label: String) {
    BASIC("Basic"),
    SOFT("Soft"),
    HARD("Hard"),
    WATERCOLOR("Watercolor"),
    OIL("Oil Paint"),
    NEON("Neon"),
    GLOW("Glow"),
    TEXTURE("Texture"),
    SKETCH("Sketch"),
    CALLIGRAPHY("Calligraphy");

    companion object {
        fun fromName(name: String): BrushStyle = entries.firstOrNull { it.name == name } ?: BASIC
    }
}

enum class SelectionTool(val label: String) {
    RECTANGLE("Rect"),
    ELLIPSE("Ellipse"),
    LASSO("Lasso"),
    BRUSH("Brush"),
    MAGIC_WAND("Wand"),
    SUBJECT_AI("AI Subject")
}

enum class EffectType(val label: String, val category: String) {
    GAUSSIAN_BLUR("Gaussian Blur", "Blur"),
    MOTION_BLUR("Motion Blur", "Blur"),
    RADIAL_BLUR("Radial Blur", "Blur"),
    LENS_BLUR("Lens Blur", "Blur"),
    SHARPEN("Sharpen", "Detail"),
    GLOW("Glow", "Light"),
    BLOOM("Bloom", "Light"),
    LIGHT_LEAK("Light Leak", "Light"),
    LENS_FLARE("Lens Flare", "Light"),
    BOKEH("Bokeh", "Light"),
    VIGNETTE("Vignette", "Film"),
    FILM_GRAIN("Film Grain", "Film"),
    NOISE("Noise", "Film"),
    GLITCH("Glitch", "Stylize"),
    RGB_SPLIT("RGB Split", "Stylize"),
    CHROMATIC("Chromatic", "Stylize"),
    HALFTONE("Halftone", "Stylize"),
    PIXELATE("Pixelate", "Stylize"),
    DISTORTION("Swirl", "Distort");

    companion object {
        fun fromName(name: String): EffectType = entries.firstOrNull { it.name == name } ?: GAUSSIAN_BLUR
    }
}

data class StrokePoint(val x: Float, val y: Float)

data class DrawStroke(
    val id: String = newId("st"),
    val points: List<StrokePoint>,
    val color: Long = 0xFFFFFFFF,
    val size: Float = 18f,
    val opacity: Float = 1f,
    val hardness: Float = 0.8f,
    val style: BrushStyle = BrushStyle.BASIC,
    val isEraser: Boolean = false
)

data class WarpPoint(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val radius: Float = 0.14f,
    val strength: Float = 0.5f,
    val mode: String = "push" // push, bloat, pinch
)

/**
 * All 17 core photo adjustments plus pro color grading (HSL, Curves, Color Balance, Split Toning, Gradient Map).
 * Values are normalized in [-1f, 1f] unless noted.
 */
data class AdjustmentValues(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val exposure: Float = 0f,
    val saturation: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val sharpness: Float = 0f,
    val clarity: Float = 0f,
    val vibrance: Float = 0f,
    val gamma: Float = 0f,
    val hue: Float = 0f,          // -180..180 stored normalized -1..1
    val vignette: Float = 0f,     // 0..1
    val grain: Float = 0f,        // 0..1
    // Pro Color: Tone curve control points (normalized Y for X = 0, 0.25, 0.5, 0.75, 1.0)
    val curveRgb: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    val curveRed: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    val curveGreen: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    val curveBlue: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    // HSL shift (R/G/B/Warm/Cool summarized via global + selective)
    val hslRedHue: Float = 0f,
    val hslRedSat: Float = 0f,
    val hslRedLum: Float = 0f,
    val hslGreenHue: Float = 0f,
    val hslGreenSat: Float = 0f,
    val hslGreenLum: Float = 0f,
    val hslBlueHue: Float = 0f,
    val hslBlueSat: Float = 0f,
    val hslBlueLum: Float = 0f,
    // Split toning & Color balance
    val shadowTintColor: Long = 0xFF1E3A8A,
    val shadowTintAmount: Float = 0f,
    val highlightTintColor: Long = 0xFFF59E0B,
    val highlightTintAmount: Float = 0f,
    val gradientMapEnabled: Boolean = false,
    val gradientMapDark: Long = 0xFF101828,
    val gradientMapLight: Long = 0xFFFDE68A,
    val gradientMapAmount: Float = 0.6f,
    // Filter
    val filterId: String = "none",
    val filterIntensity: Float = 1f
) {
    fun isIdentity(): Boolean {
        val defCurve = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        return brightness == 0f && contrast == 0f && exposure == 0f && saturation == 0f &&
            temperature == 0f && tint == 0f && highlights == 0f && shadows == 0f &&
            whites == 0f && blacks == 0f && sharpness == 0f && clarity == 0f &&
            vibrance == 0f && gamma == 0f && hue == 0f && vignette == 0f && grain == 0f &&
            curveRgb == defCurve && curveRed == defCurve && curveGreen == defCurve && curveBlue == defCurve &&
            hslRedHue == 0f && hslRedSat == 0f && hslRedLum == 0f &&
            hslGreenHue == 0f && hslGreenSat == 0f && hslGreenLum == 0f &&
            hslBlueHue == 0f && hslBlueSat == 0f && hslBlueLum == 0f &&
            shadowTintAmount == 0f && highlightTintAmount == 0f &&
            !gradientMapEnabled && (filterId == "none" || filterIntensity <= 0.001f)
    }

    fun hasPixelPass(): Boolean {
        val defCurve = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        return highlights != 0f || shadows != 0f || whites != 0f || blacks != 0f ||
            vibrance != 0f || gamma != 0f || clarity != 0f || sharpness != 0f ||
            curveRgb != defCurve || curveRed != defCurve || curveGreen != defCurve || curveBlue != defCurve ||
            hslRedHue != 0f || hslRedSat != 0f || hslRedLum != 0f ||
            hslGreenHue != 0f || hslGreenSat != 0f || hslGreenLum != 0f ||
            hslBlueHue != 0f || hslBlueSat != 0f || hslBlueLum != 0f ||
            shadowTintAmount > 0.01f || highlightTintAmount > 0.01f || gradientMapEnabled
    }
}

data class EffectItem(
    val id: String = newId("fx"),
    val type: EffectType,
    val intensity: Float = 0.5f,
    val enabled: Boolean = true
)

data class LayerTransform(
    val x: Float = 0.5f,          // normalized center 0..1 relative to canvas width
    val y: Float = 0.5f,          // normalized center 0..1 relative to canvas height
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,     // degrees
    val skewX: Float = 0f,        // -0.6..0.6 perspective/tilt feel
    val skewY: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false
)

data class LayerKeyframe(
    val timeMs: Int,
    val x: Float,
    val y: Float,
    val scale: Float,
    val rotation: Float,
    val opacity: Float
)

data class PixoraLayer(
    val id: String = newId("lyr"),
    val name: String,
    val type: LayerType,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val opacity: Float = 1f,
    val blendMode: BlendModeType = BlendModeType.NORMAL,
    val clippingMask: Boolean = false,
    val alphaLock: Boolean = false,
    val maskEnabled: Boolean = false,
    val maskInverted: Boolean = false,
    val maskStrokes: List<DrawStroke> = emptyList(),
    val groupId: String? = null,
    val groupExpanded: Boolean = true,
    val shadowRadius: Float = 0f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 8f,
    val shadowColor: Long = 0xAA000000,
    val blurRadius: Float = 0f,
    val transform: LayerTransform = LayerTransform(),
    // Image layer payload (either internal file path or bundled drawable key like "sample:portrait")
    val imageSource: String? = null,
    val imageFitCover: Boolean = true,
    val widthRatio: Float = 0.8f,  // relative width of bounding box (for shapes/stickers/images)
    val heightRatio: Float = 0.8f,
    val reflectionEnabled: Boolean = false,
    val warpPoints: List<WarpPoint> = emptyList(),
    // Text layer payload
    val text: String = "PIXORA",
    val fontKey: String = "space_grotesk",
    val customFontPath: String? = null,
    val fontSizeSp: Float = 64f,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val letterSpacing: Float = 0.04f,
    val lineSpacing: Float = 1.15f,
    val textAlign: TextAlignMode = TextAlignMode.CENTER,
    val textColor: Long = 0xFFFFFFFF,
    val textGradientEnd: Long = 0xFFF59E0B,
    val textOutlineColor: Long = 0xFF000000,
    val textOutlineWidth: Float = 0f,
    val textStyle: TextStylePreset = TextStylePreset.PLAIN,
    val textCurveAngle: Float = 0f, // -360..360
    // Shape layer payload
    val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val fillColor: Long = 0xFF2F6BFF,
    val fillEnabled: Boolean = true,
    val strokeColor: Long = 0xFFFFFFFF,
    val strokeWidth: Float = 0f,
    val cornerRadius: Float = 24f,
    // Sticker payload
    val stickerKind: StickerKind = StickerKind.SPARK,
    // Drawing payload
    val strokes: List<DrawStroke> = emptyList(),
    // Per-layer / Adjustment layer / Effect layer adjustments & effects
    val adjustments: AdjustmentValues = AdjustmentValues(),
    val effects: List<EffectItem> = emptyList(),
    // Animation keyframes
    val keyframes: List<LayerKeyframe> = emptyList()
)

data class SelectionState(
    val active: Boolean = false,
    val kind: SelectionTool = SelectionTool.RECTANGLE,
    val left: Float = 0.2f,
    val top: Float = 0.2f,
    val right: Float = 0.8f,
    val bottom: Float = 0.8f,
    val lassoPoints: List<StrokePoint> = emptyList(),
    val feather: Float = 0f,
    val inverted: Boolean = false
)

data class PixoraDocument(
    val id: String = newId("proj"),
    val name: String = "Untitled Studio",
    val width: Int = 1080,
    val height: Int = 1080,
    val backgroundColor: Long? = 0xFF14161B, // null = transparent checkerboard
    val layers: List<PixoraLayer> = emptyList(),
    val globalAdjustments: AdjustmentValues = AdjustmentValues(),
    val globalEffects: List<EffectItem> = emptyList(),
    val animationDurationMs: Int = 3000,
    val animationFps: Int = 12,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
