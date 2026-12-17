package com.example.core.engine

import android.graphics.ColorMatrix

data class FilterPreset(
    val id: String,
    val name: String,
    val category: String,
    val matrix: FloatArray,
    val swatchA: Long,
    val swatchB: Long
) {
    override fun equals(other: Any?): Boolean = other is FilterPreset && id == other.id
    override fun hashCode(): Int = id.hashCode()
}

object FilterCatalog {
    val categories = listOf(
        "All", "Vintage", "Retro", "Cinematic", "Film", "Portrait",
        "Landscape", "B&W", "Warm", "Cool", "Dreamy", "Aesthetic", "Moody", "Minimal"
    )

    private fun cm(
        sat: Float = 1f,
        contrast: Float = 1f,
        bright: Float = 0f,
        rScale: Float = 1f, gScale: Float = 1f, bScale: Float = 1f,
        rShift: Float = 0f, gShift: Float = 0f, bShift: Float = 0f,
        sepia: Float = 0f
    ): FloatArray {
        val m = ColorMatrix()
        val s = ColorMatrix().apply { setSaturation(sat) }
        m.postConcat(s)
        if (sepia > 0f) {
            val inv = 1f - sepia
            val sep = ColorMatrix(
                floatArrayOf(
                    inv + sepia * 0.393f, sepia * 0.769f, sepia * 0.189f, 0f, 0f,
                    sepia * 0.349f, inv + sepia * 0.686f, sepia * 0.168f, 0f, 0f,
                    sepia * 0.272f, sepia * 0.534f, inv + sepia * 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            m.postConcat(sep)
        }
        val t = (1f - contrast) * 128f + bright
        val ct = ColorMatrix(
            floatArrayOf(
                contrast * rScale, 0f, 0f, 0f, t + rShift,
                0f, contrast * gScale, 0f, 0f, t + gShift,
                0f, 0f, contrast * bScale, 0f, t + bShift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        m.postConcat(ct)
        return m.array.copyOf()
    }

    val all: List<FilterPreset> = listOf(
        FilterPreset("none", "Original", "All", cm(), 0xFF64748B, 0xFF94A3B8),
        // Vintage
        FilterPreset("vintage_sepia", "1974 Sepia", "Vintage", cm(sat = 0.65f, contrast = 0.94f, bright = 8f, sepia = 0.6f, rShift = 10f), 0xFF8C6239, 0xFFD4A373),
        FilterPreset("vintage_heirloom", "Heirloom", "Vintage", cm(sat = 0.72f, contrast = 0.88f, bright = 12f, rScale = 1.08f, gScale = 1.02f, bScale = 0.88f, sepia = 0.28f), 0xFFA47551, 0xFFE6CCB2),
        // Retro
        FilterPreset("retro_chrome", "Kodachrome", "Retro", cm(sat = 1.25f, contrast = 1.18f, rScale = 1.08f, gScale = 1.01f, bScale = 0.90f, bShift = 6f), 0xFFC2410C, 0xFFFACC15),
        FilterPreset("retro_vhs", "Polaroid 80", "Retro", cm(sat = 0.9f, contrast = 0.92f, bright = 14f, rScale = 1.04f, bScale = 1.08f, gShift = 6f), 0xFF7C3AED, 0xFFF472B6),
        // Cinematic
        FilterPreset("cine_teal_orange", "Teal & Amber", "Cinematic", cm(sat = 1.14f, contrast = 1.22f, rScale = 1.12f, gScale = 0.98f, bScale = 1.06f, rShift = 6f, bShift = -6f), 0xFF0F766E, 0xFFEA580C),
        FilterPreset("cine_blockbuster", "Anamorphic", "Cinematic", cm(sat = 0.92f, contrast = 1.28f, bright = -6f, rScale = 0.95f, gScale = 1.02f, bScale = 1.14f), 0xFF1D4ED8, 0xFF0F172A),
        // Film
        FilterPreset("film_portra", "Portra 400", "Film", cm(sat = 0.94f, contrast = 0.96f, bright = 8f, rScale = 1.06f, gScale = 1.02f, bScale = 0.96f, rShift = 5f, gShift = 3f), 0xFFD97757, 0xFFF3D5B5),
        FilterPreset("film_gold", "Gold 200", "Film", cm(sat = 1.12f, contrast = 1.08f, rScale = 1.10f, gScale = 1.05f, bScale = 0.88f, rShift = 8f), 0xFFD97706, 0xFFFDE68A),
        FilterPreset("film_cinestill", "Tungsten 800", "Film", cm(sat = 1.18f, contrast = 1.16f, rScale = 0.92f, gScale = 1.03f, bScale = 1.18f, bShift = 10f), 0xFF0284C7, 0xFFF43F5E),
        // Portrait
        FilterPreset("portrait_silk", "Silk Skin", "Portrait", cm(sat = 0.92f, contrast = 0.96f, bright = 10f, rScale = 1.05f, gScale = 1.01f, bScale = 0.97f), 0xFFE7B89C, 0xFFF9E5D8),
        FilterPreset("portrait_studio", "Editorial Key", "Portrait", cm(sat = 1.04f, contrast = 1.14f, bright = 4f, rScale = 1.02f, bScale = 1.02f), 0xFF475569, 0xFFCBD5E1),
        // Landscape
        FilterPreset("land_alpine", "Alpine Crisp", "Landscape", cm(sat = 1.24f, contrast = 1.15f, rScale = 0.98f, gScale = 1.06f, bScale = 1.10f), 0xFF059669, 0xFF0EA5E9),
        FilterPreset("land_velvia", "Velvia Vivid", "Landscape", cm(sat = 1.42f, contrast = 1.20f, rScale = 1.06f, gScale = 1.04f, bScale = 1.08f), 0xFF16A34A, 0xFF2563EB),
        // B&W
        FilterPreset("bw_tri_x", "Tri-X 400", "B&W", cm(sat = 0f, contrast = 1.32f, bright = -4f), 0xFF111827, 0xFFD1D5DB),
        FilterPreset("bw_ilford", "Ilford Soft", "B&W", cm(sat = 0f, contrast = 1.06f, bright = 8f, rShift = 2f), 0xFF374151, 0xFFF3F4F6),
        FilterPreset("bw_noir", "Silver Noir", "B&W", cm(sat = 0f, contrast = 1.55f, bright = -18f), 0xFF030712, 0xFF6B7280),
        // Warm
        FilterPreset("warm_golden", "Golden Hour", "Warm", cm(sat = 1.16f, contrast = 1.05f, bright = 6f, rScale = 1.15f, gScale = 1.04f, bScale = 0.85f, rShift = 10f), 0xFFEA580C, 0xFFFDE047),
        FilterPreset("warm_amber", "Terracotta", "Warm", cm(sat = 1.08f, contrast = 1.10f, rScale = 1.14f, gScale = 0.96f, bScale = 0.84f), 0xFF9A3412, 0xFFFDBA74),
        // Cool
        FilterPreset("cool_nordic", "Nordic Slate", "Cool", cm(sat = 0.82f, contrast = 1.08f, rScale = 0.88f, gScale = 0.99f, bScale = 1.16f, bShift = 8f), 0xFF1E3A8A, 0xFF93C5FD),
        FilterPreset("cool_glacier", "Glacier", "Cool", cm(sat = 1.05f, contrast = 1.02f, bright = 8f, rScale = 0.90f, gScale = 1.04f, bScale = 1.18f), 0xFF0369A1, 0xFFBAE6FD),
        // Dreamy
        FilterPreset("dream_pastel", "Soft Pastel", "Dreamy", cm(sat = 0.84f, contrast = 0.84f, bright = 22f, rScale = 1.06f, gScale = 1.01f, bScale = 1.08f, rShift = 8f), 0xFFF9A8D4, 0xFFC4B5FD),
        FilterPreset("dream_peach", "Peach Haze", "Dreamy", cm(sat = 0.95f, contrast = 0.88f, bright = 18f, rScale = 1.12f, gScale = 1.02f, bScale = 0.96f, rShift = 10f), 0xFFFB923C, 0xFFFECDD3),
        // Aesthetic
        FilterPreset("aes_matcha", "Matcha Matte", "Aesthetic", cm(sat = 0.86f, contrast = 0.90f, bright = 12f, rScale = 0.96f, gScale = 1.06f, bScale = 0.94f, gShift = 8f), 0xFF4D7C0F, 0xFFBEF264),
        FilterPreset("aes_oat", "Oatmilk", "Aesthetic", cm(sat = 0.72f, contrast = 0.92f, bright = 16f, rScale = 1.05f, gScale = 1.03f, bScale = 0.98f), 0xFFA8A29E, 0xFFF5F5F4),
        // Moody
        FilterPreset("moody_forest", "Deep Moss", "Moody", cm(sat = 0.80f, contrast = 1.24f, bright = -14f, rScale = 0.92f, gScale = 1.03f, bScale = 0.94f), 0xFF14532D, 0xFF3F6212),
        FilterPreset("moody_obsidian", "Obsidian", "Moody", cm(sat = 0.68f, contrast = 1.32f, bright = -20f, rScale = 0.96f, gScale = 0.98f, bScale = 1.06f), 0xFF09090B, 0xFF3F3F46),
        // Minimal
        FilterPreset("min_clean", "Crisp White", "Minimal", cm(sat = 0.90f, contrast = 1.08f, bright = 12f), 0xFFE2E8F0, 0xFFFFFFFF),
        FilterPreset("min_gallery", "Gallery Matte", "Minimal", cm(sat = 0.78f, contrast = 0.95f, bright = 10f, rScale = 1.01f, bScale = 1.02f), 0xFF94A3B8, 0xFFF1F5F9)
    )

    fun byId(id: String): FilterPreset = all.firstOrNull { it.id == id } ?: all.first()

    fun blendedMatrix(id: String, intensity: Float): FloatArray? {
        if (id == "none" || intensity <= 0.001f) return null
        val target = byId(id).matrix
        val t = intensity.coerceIn(0f, 1f)
        val out = FloatArray(20)
        for (i in 0 until 20) {
            val identity = if (i == 0 || i == 6 || i == 12 || i == 18) 1f else 0f
            out[i] = identity + (target[i] - identity) * t
        }
        return out
    }
}
