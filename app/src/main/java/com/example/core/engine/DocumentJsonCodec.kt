package com.example.core.engine

import org.json.JSONArray
import org.json.JSONObject

/**
 * Deterministic, reflection-free JSON codec for PixoraDocument and Preset exports.
 */
object DocumentJsonCodec {

    fun encodeDocument(doc: PixoraDocument): String = JSONObject().apply {
        put("id", doc.id)
        put("name", doc.name)
        put("width", doc.width)
        put("height", doc.height)
        if (doc.backgroundColor != null) put("backgroundColor", doc.backgroundColor) else put("backgroundColor", JSONObject.NULL)
        put("layers", JSONArray().apply { doc.layers.forEach { put(encodeLayer(it)) } })
        put("globalAdjustments", encodeAdjustments(doc.globalAdjustments))
        put("globalEffects", JSONArray().apply { doc.globalEffects.forEach { put(encodeEffect(it)) } })
        put("animationDurationMs", doc.animationDurationMs)
        put("animationFps", doc.animationFps)
        put("createdAt", doc.createdAt)
        put("updatedAt", doc.updatedAt)
    }.toString()

    fun decodeDocument(raw: String): PixoraDocument {
        val o = JSONObject(raw)
        val bg = if (o.isNull("backgroundColor")) null else o.optLong("backgroundColor", 0xFF14161B)
        return PixoraDocument(
            id = o.optString("id", newId("proj")),
            name = o.optString("name", "Untitled"),
            width = o.optInt("width", 1080).coerceIn(128, 4096),
            height = o.optInt("height", 1080).coerceIn(128, 4096),
            backgroundColor = bg,
            layers = o.optJSONArray("layers")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    runCatching { decodeLayer(arr.getJSONObject(i)) }.getOrNull()
                }
            } ?: emptyList(),
            globalAdjustments = o.optJSONObject("globalAdjustments")?.let(::decodeAdjustments) ?: AdjustmentValues(),
            globalEffects = o.optJSONArray("globalEffects")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    runCatching { decodeEffect(arr.getJSONObject(i)) }.getOrNull()
                }
            } ?: emptyList(),
            animationDurationMs = o.optInt("animationDurationMs", 3000),
            animationFps = o.optInt("animationFps", 12),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    fun encodePresetPayload(adjustments: AdjustmentValues, effects: List<EffectItem>): String =
        JSONObject().apply {
            put("adjustments", encodeAdjustments(adjustments))
            put("effects", JSONArray().apply { effects.forEach { put(encodeEffect(it)) } })
        }.toString()

    fun decodePresetPayload(raw: String): Pair<AdjustmentValues, List<EffectItem>> {
        val o = JSONObject(raw)
        val adj = o.optJSONObject("adjustments")?.let(::decodeAdjustments) ?: AdjustmentValues()
        val fx = o.optJSONArray("effects")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> runCatching { decodeEffect(arr.getJSONObject(i)) }.getOrNull() }
        } ?: emptyList()
        return adj to fx
    }

    private fun encodeLayer(l: PixoraLayer): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("name", l.name)
        put("type", l.type.name)
        put("visible", l.visible)
        put("locked", l.locked)
        put("opacity", l.opacity.toDouble())
        put("blendMode", l.blendMode.name)
        put("clippingMask", l.clippingMask)
        put("alphaLock", l.alphaLock)
        put("maskEnabled", l.maskEnabled)
        put("maskInverted", l.maskInverted)
        if (l.maskStrokes.isNotEmpty()) put("maskStrokes", JSONArray().apply { l.maskStrokes.forEach { put(encodeStroke(it)) } })
        l.groupId?.let { put("groupId", it) }
        put("groupExpanded", l.groupExpanded)
        put("shadowRadius", l.shadowRadius.toDouble())
        put("shadowOffsetX", l.shadowOffsetX.toDouble())
        put("shadowOffsetY", l.shadowOffsetY.toDouble())
        put("shadowColor", l.shadowColor)
        put("blurRadius", l.blurRadius.toDouble())
        put("transform", JSONObject().apply {
            put("x", l.transform.x.toDouble())
            put("y", l.transform.y.toDouble())
            put("scaleX", l.transform.scaleX.toDouble())
            put("scaleY", l.transform.scaleY.toDouble())
            put("rotation", l.transform.rotation.toDouble())
            put("skewX", l.transform.skewX.toDouble())
            put("skewY", l.transform.skewY.toDouble())
            put("flipH", l.transform.flipH)
            put("flipV", l.transform.flipV)
        })
        l.imageSource?.let { put("imageSource", it) }
        put("imageFitCover", l.imageFitCover)
        put("widthRatio", l.widthRatio.toDouble())
        put("heightRatio", l.heightRatio.toDouble())
        put("reflectionEnabled", l.reflectionEnabled)
        if (l.warpPoints.isNotEmpty()) put("warpPoints", JSONArray().apply {
            l.warpPoints.forEach { w ->
                put(JSONObject().apply {
                    put("sx", w.startX.toDouble()); put("sy", w.startY.toDouble())
                    put("ex", w.endX.toDouble()); put("ey", w.endY.toDouble())
                    put("r", w.radius.toDouble()); put("s", w.strength.toDouble()); put("m", w.mode)
                })
            }
        })
        put("text", l.text)
        put("fontKey", l.fontKey)
        l.customFontPath?.let { put("customFontPath", it) }
        put("fontSizeSp", l.fontSizeSp.toDouble())
        put("isBold", l.isBold)
        put("isItalic", l.isItalic)
        put("letterSpacing", l.letterSpacing.toDouble())
        put("lineSpacing", l.lineSpacing.toDouble())
        put("textAlign", l.textAlign.name)
        put("textColor", l.textColor)
        put("textGradientEnd", l.textGradientEnd)
        put("textOutlineColor", l.textOutlineColor)
        put("textOutlineWidth", l.textOutlineWidth.toDouble())
        put("textStyle", l.textStyle.name)
        put("textCurveAngle", l.textCurveAngle.toDouble())
        put("shapeKind", l.shapeKind.name)
        put("fillColor", l.fillColor)
        put("fillEnabled", l.fillEnabled)
        put("strokeColor", l.strokeColor)
        put("strokeWidth", l.strokeWidth.toDouble())
        put("cornerRadius", l.cornerRadius.toDouble())
        put("stickerKind", l.stickerKind.name)
        if (l.strokes.isNotEmpty()) put("strokes", JSONArray().apply { l.strokes.forEach { put(encodeStroke(it)) } })
        if (!l.adjustments.isIdentity()) put("adjustments", encodeAdjustments(l.adjustments))
        if (l.effects.isNotEmpty()) put("effects", JSONArray().apply { l.effects.forEach { put(encodeEffect(it)) } })
        if (l.keyframes.isNotEmpty()) put("keyframes", JSONArray().apply {
            l.keyframes.forEach { k ->
                put(JSONObject().apply {
                    put("t", k.timeMs); put("x", k.x.toDouble()); put("y", k.y.toDouble())
                    put("s", k.scale.toDouble()); put("r", k.rotation.toDouble()); put("o", k.opacity.toDouble())
                })
            }
        })
    }

    private fun decodeLayer(o: JSONObject): PixoraLayer {
        val tr = o.optJSONObject("transform")
        return PixoraLayer(
            id = o.optString("id", newId("lyr")),
            name = o.optString("name", "Layer"),
            type = LayerType.fromName(o.optString("type", "IMAGE")),
            visible = o.optBoolean("visible", true),
            locked = o.optBoolean("locked", false),
            opacity = o.optDouble("opacity", 1.0).toFloat(),
            blendMode = BlendModeType.fromName(o.optString("blendMode", "NORMAL")),
            clippingMask = o.optBoolean("clippingMask", false),
            alphaLock = o.optBoolean("alphaLock", false),
            maskEnabled = o.optBoolean("maskEnabled", false),
            maskInverted = o.optBoolean("maskInverted", false),
            maskStrokes = o.optJSONArray("maskStrokes")?.let { arr ->
                (0 until arr.length()).map { decodeStroke(arr.getJSONObject(it)) }
            } ?: emptyList(),
            groupId = if (o.has("groupId") && !o.isNull("groupId")) o.getString("groupId") else null,
            groupExpanded = o.optBoolean("groupExpanded", true),
            shadowRadius = o.optDouble("shadowRadius", 0.0).toFloat(),
            shadowOffsetX = o.optDouble("shadowOffsetX", 0.0).toFloat(),
            shadowOffsetY = o.optDouble("shadowOffsetY", 8.0).toFloat(),
            shadowColor = o.optLong("shadowColor", 0xAA000000),
            blurRadius = o.optDouble("blurRadius", 0.0).toFloat(),
            transform = if (tr != null) LayerTransform(
                x = tr.optDouble("x", 0.5).toFloat(),
                y = tr.optDouble("y", 0.5).toFloat(),
                scaleX = tr.optDouble("scaleX", 1.0).toFloat(),
                scaleY = tr.optDouble("scaleY", 1.0).toFloat(),
                rotation = tr.optDouble("rotation", 0.0).toFloat(),
                skewX = tr.optDouble("skewX", 0.0).toFloat(),
                skewY = tr.optDouble("skewY", 0.0).toFloat(),
                flipH = tr.optBoolean("flipH", false),
                flipV = tr.optBoolean("flipV", false)
            ) else LayerTransform(),
            imageSource = if (o.has("imageSource") && !o.isNull("imageSource")) o.getString("imageSource") else null,
            imageFitCover = o.optBoolean("imageFitCover", true),
            widthRatio = o.optDouble("widthRatio", 0.8).toFloat(),
            heightRatio = o.optDouble("heightRatio", 0.8).toFloat(),
            reflectionEnabled = o.optBoolean("reflectionEnabled", false),
            warpPoints = o.optJSONArray("warpPoints")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val w = arr.getJSONObject(i)
                    WarpPoint(
                        w.optDouble("sx").toFloat(), w.optDouble("sy").toFloat(),
                        w.optDouble("ex").toFloat(), w.optDouble("ey").toFloat(),
                        w.optDouble("r", 0.14).toFloat(), w.optDouble("s", 0.5).toFloat(),
                        w.optString("m", "push")
                    )
                }
            } ?: emptyList(),
            text = o.optString("text", "PIXORA"),
            fontKey = o.optString("fontKey", "space_grotesk"),
            customFontPath = if (o.has("customFontPath") && !o.isNull("customFontPath")) o.getString("customFontPath") else null,
            fontSizeSp = o.optDouble("fontSizeSp", 64.0).toFloat(),
            isBold = o.optBoolean("isBold", true),
            isItalic = o.optBoolean("isItalic", false),
            letterSpacing = o.optDouble("letterSpacing", 0.04).toFloat(),
            lineSpacing = o.optDouble("lineSpacing", 1.15).toFloat(),
            textAlign = TextAlignMode.fromName(o.optString("textAlign", "CENTER")),
            textColor = o.optLong("textColor", 0xFFFFFFFF),
            textGradientEnd = o.optLong("textGradientEnd", 0xFFF59E0B),
            textOutlineColor = o.optLong("textOutlineColor", 0xFF000000),
            textOutlineWidth = o.optDouble("textOutlineWidth", 0.0).toFloat(),
            textStyle = TextStylePreset.fromName(o.optString("textStyle", "PLAIN")),
            textCurveAngle = o.optDouble("textCurveAngle", 0.0).toFloat(),
            shapeKind = ShapeKind.fromName(o.optString("shapeKind", "ROUNDED_RECT")),
            fillColor = o.optLong("fillColor", 0xFF2F6BFF),
            fillEnabled = o.optBoolean("fillEnabled", true),
            strokeColor = o.optLong("strokeColor", 0xFFFFFFFF),
            strokeWidth = o.optDouble("strokeWidth", 0.0).toFloat(),
            cornerRadius = o.optDouble("cornerRadius", 24.0).toFloat(),
            stickerKind = StickerKind.fromName(o.optString("stickerKind", "SPARK")),
            strokes = o.optJSONArray("strokes")?.let { arr ->
                (0 until arr.length()).map { decodeStroke(arr.getJSONObject(it)) }
            } ?: emptyList(),
            adjustments = o.optJSONObject("adjustments")?.let(::decodeAdjustments) ?: AdjustmentValues(),
            effects = o.optJSONArray("effects")?.let { arr ->
                (0 until arr.length()).map { decodeEffect(arr.getJSONObject(it)) }
            } ?: emptyList(),
            keyframes = o.optJSONArray("keyframes")?.let { arr ->
                (0 until arr.length()).map { i ->
                    val k = arr.getJSONObject(i)
                    LayerKeyframe(
                        k.optInt("t"), k.optDouble("x", 0.5).toFloat(), k.optDouble("y", 0.5).toFloat(),
                        k.optDouble("s", 1.0).toFloat(), k.optDouble("r", 0.0).toFloat(), k.optDouble("o", 1.0).toFloat()
                    )
                }
            } ?: emptyList()
        )
    }

    private fun encodeStroke(s: DrawStroke): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("pts", JSONArray().apply {
            s.points.forEach { put(JSONArray().put(it.x.toDouble()).put(it.y.toDouble())) }
        })
        put("c", s.color)
        put("sz", s.size.toDouble())
        put("o", s.opacity.toDouble())
        put("h", s.hardness.toDouble())
        put("st", s.style.name)
        put("e", s.isEraser)
    }

    private fun decodeStroke(o: JSONObject): DrawStroke {
        val pts = o.optJSONArray("pts")?.let { arr ->
            (0 until arr.length()).map { i ->
                val p = arr.getJSONArray(i)
                StrokePoint(p.getDouble(0).toFloat(), p.getDouble(1).toFloat())
            }
        } ?: emptyList()
        return DrawStroke(
            id = o.optString("id", newId("st")),
            points = pts,
            color = o.optLong("c", 0xFFFFFFFF),
            size = o.optDouble("sz", 18.0).toFloat(),
            opacity = o.optDouble("o", 1.0).toFloat(),
            hardness = o.optDouble("h", 0.8).toFloat(),
            style = BrushStyle.fromName(o.optString("st", "BASIC")),
            isEraser = o.optBoolean("e", false)
        )
    }

    private fun encodeCurve(c: List<Float>): JSONArray = JSONArray().apply { c.forEach { put(it.toDouble()) } }
    private fun decodeCurve(a: JSONArray?): List<Float> =
        if (a != null && a.length() == 5) (0 until 5).map { a.getDouble(it).toFloat() }
        else listOf(0f, 0.25f, 0.5f, 0.75f, 1f)

    fun encodeAdjustments(a: AdjustmentValues): JSONObject = JSONObject().apply {
        put("brightness", a.brightness.toDouble()); put("contrast", a.contrast.toDouble())
        put("exposure", a.exposure.toDouble()); put("saturation", a.saturation.toDouble())
        put("temperature", a.temperature.toDouble()); put("tint", a.tint.toDouble())
        put("highlights", a.highlights.toDouble()); put("shadows", a.shadows.toDouble())
        put("whites", a.whites.toDouble()); put("blacks", a.blacks.toDouble())
        put("sharpness", a.sharpness.toDouble()); put("clarity", a.clarity.toDouble())
        put("vibrance", a.vibrance.toDouble()); put("gamma", a.gamma.toDouble())
        put("hue", a.hue.toDouble()); put("vignette", a.vignette.toDouble()); put("grain", a.grain.toDouble())
        put("curveRgb", encodeCurve(a.curveRgb)); put("curveRed", encodeCurve(a.curveRed))
        put("curveGreen", encodeCurve(a.curveGreen)); put("curveBlue", encodeCurve(a.curveBlue))
        put("hslRedHue", a.hslRedHue.toDouble()); put("hslRedSat", a.hslRedSat.toDouble()); put("hslRedLum", a.hslRedLum.toDouble())
        put("hslGreenHue", a.hslGreenHue.toDouble()); put("hslGreenSat", a.hslGreenSat.toDouble()); put("hslGreenLum", a.hslGreenLum.toDouble())
        put("hslBlueHue", a.hslBlueHue.toDouble()); put("hslBlueSat", a.hslBlueSat.toDouble()); put("hslBlueLum", a.hslBlueLum.toDouble())
        put("shadowTintColor", a.shadowTintColor); put("shadowTintAmount", a.shadowTintAmount.toDouble())
        put("highlightTintColor", a.highlightTintColor); put("highlightTintAmount", a.highlightTintAmount.toDouble())
        put("gradientMapEnabled", a.gradientMapEnabled); put("gradientMapDark", a.gradientMapDark)
        put("gradientMapLight", a.gradientMapLight); put("gradientMapAmount", a.gradientMapAmount.toDouble())
        put("filterId", a.filterId); put("filterIntensity", a.filterIntensity.toDouble())
    }

    fun decodeAdjustments(o: JSONObject): AdjustmentValues = AdjustmentValues(
        brightness = o.optDouble("brightness", 0.0).toFloat(),
        contrast = o.optDouble("contrast", 0.0).toFloat(),
        exposure = o.optDouble("exposure", 0.0).toFloat(),
        saturation = o.optDouble("saturation", 0.0).toFloat(),
        temperature = o.optDouble("temperature", 0.0).toFloat(),
        tint = o.optDouble("tint", 0.0).toFloat(),
        highlights = o.optDouble("highlights", 0.0).toFloat(),
        shadows = o.optDouble("shadows", 0.0).toFloat(),
        whites = o.optDouble("whites", 0.0).toFloat(),
        blacks = o.optDouble("blacks", 0.0).toFloat(),
        sharpness = o.optDouble("sharpness", 0.0).toFloat(),
        clarity = o.optDouble("clarity", 0.0).toFloat(),
        vibrance = o.optDouble("vibrance", 0.0).toFloat(),
        gamma = o.optDouble("gamma", 0.0).toFloat(),
        hue = o.optDouble("hue", 0.0).toFloat(),
        vignette = o.optDouble("vignette", 0.0).toFloat(),
        grain = o.optDouble("grain", 0.0).toFloat(),
        curveRgb = decodeCurve(o.optJSONArray("curveRgb")),
        curveRed = decodeCurve(o.optJSONArray("curveRed")),
        curveGreen = decodeCurve(o.optJSONArray("curveGreen")),
        curveBlue = decodeCurve(o.optJSONArray("curveBlue")),
        hslRedHue = o.optDouble("hslRedHue", 0.0).toFloat(),
        hslRedSat = o.optDouble("hslRedSat", 0.0).toFloat(),
        hslRedLum = o.optDouble("hslRedLum", 0.0).toFloat(),
        hslGreenHue = o.optDouble("hslGreenHue", 0.0).toFloat(),
        hslGreenSat = o.optDouble("hslGreenSat", 0.0).toFloat(),
        hslGreenLum = o.optDouble("hslGreenLum", 0.0).toFloat(),
        hslBlueHue = o.optDouble("hslBlueHue", 0.0).toFloat(),
        hslBlueSat = o.optDouble("hslBlueSat", 0.0).toFloat(),
        hslBlueLum = o.optDouble("hslBlueLum", 0.0).toFloat(),
        shadowTintColor = o.optLong("shadowTintColor", 0xFF1E3A8A),
        shadowTintAmount = o.optDouble("shadowTintAmount", 0.0).toFloat(),
        highlightTintColor = o.optLong("highlightTintColor", 0xFFF59E0B),
        highlightTintAmount = o.optDouble("highlightTintAmount", 0.0).toFloat(),
        gradientMapEnabled = o.optBoolean("gradientMapEnabled", false),
        gradientMapDark = o.optLong("gradientMapDark", 0xFF101828),
        gradientMapLight = o.optLong("gradientMapLight", 0xFFFDE68A),
        gradientMapAmount = o.optDouble("gradientMapAmount", 0.6).toFloat(),
        filterId = o.optString("filterId", "none"),
        filterIntensity = o.optDouble("filterIntensity", 1.0).toFloat()
    )

    private fun encodeEffect(e: EffectItem): JSONObject = JSONObject().apply {
        put("id", e.id); put("type", e.type.name); put("intensity", e.intensity.toDouble()); put("enabled", e.enabled)
    }

    private fun decodeEffect(o: JSONObject): EffectItem = EffectItem(
        id = o.optString("id", newId("fx")),
        type = EffectType.fromName(o.optString("type", "GAUSSIAN_BLUR")),
        intensity = o.optDouble("intensity", 0.5).toFloat(),
        enabled = o.optBoolean("enabled", true)
    )
}
