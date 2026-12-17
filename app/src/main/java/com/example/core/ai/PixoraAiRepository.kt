package com.example.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.engine.AdjustmentValues
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PixoraAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class AiToolCategory(val label: String) {
    ALL("All"),
    BACKGROUND("Background"),
    EDIT("Edit & Fill"),
    ENHANCE("Enhance"),
    CREATIVE("Creative"),
    ANALYZE("Analyze")
}

enum class AiStudioTool(
    val title: String,
    val subtitle: String,
    val category: AiToolCategory,
    val needsPrompt: Boolean,
    val promptHint: String,
    val supportsMask: Boolean = false,
    val isTextAnalysis: Boolean = false,
    val isTextToImageOnly: Boolean = false
) {
    BG_REMOVER("Background Remover", "Isolate the main subject on a clean backdrop", AiToolCategory.BACKGROUND, false, "Optional: keep soft floor shadow"),
    BG_GENERATOR("Background Generator", "Create a brand-new studio or scenic backdrop", AiToolCategory.BACKGROUND, true, "e.g., Warm sunlit travertine studio with soft shadow", isTextToImageOnly = false),
    BG_REPLACEMENT("Background Replacement", "Swap the existing background seamlessly", AiToolCategory.BACKGROUND, true, "e.g., Golden-hour Mediterranean terrace at sunset"),
    SKY_REPLACEMENT("Sky Replacement", "Transform the sky mood and lighting", AiToolCategory.BACKGROUND, true, "e.g., Dramatic pastel twilight clouds with warm glow"),
    OBJECT_REMOVER("Object Remover", "Erase unwanted distractions cleanly", AiToolCategory.EDIT, true, "e.g., Remove the person and lamppost on the left", supportsMask = true),
    OBJECT_REPLACEMENT("Object Replacement", "Swap a selected item with anything", AiToolCategory.EDIT, true, "e.g., Replace the ceramic vase with brass sculpture", supportsMask = true),
    GENERATIVE_FILL("Generative Fill", "Paint an area and fill it naturally", AiToolCategory.EDIT, true, "e.g., Add delicate blooming olive branches", supportsMask = true),
    IMAGE_EXPAND("Image Expand", "Outpaint wider framing matching the scene", AiToolCategory.EDIT, false, "Optional: describe what extends around the edges"),
    SMART_CUTOUT("Smart Cutout", "Precision studio sticker cutout with clean edges", AiToolCategory.EDIT, false, "Optional: focus on a specific subject"),
    OUTFIT_COLOR("Outfit Color Changer", "Recolor clothing while preserving fabric folds", AiToolCategory.EDIT, true, "e.g., Deep forest emerald wool coat"),
    ENHANCER("Image Enhancer", "Boost crispness, clarity, and dynamic range", AiToolCategory.ENHANCE, false, "Optional: emphasize micro-contrast and clean detail"),
    RESTORATION("Photo Restoration", "Repair faded tones, dust, and grain naturally", AiToolCategory.ENHANCE, false, "Optional: preserve authentic vintage character"),
    PORTRAIT_RETOUCH("Portrait Retouch", "Balanced studio lighting and natural skin polish", AiToolCategory.ENHANCE, false, "Optional: subtle catchlights and soft warmth"),
    COLORIZATION("Image Colorization", "Restore lifelike color to monochrome photos", AiToolCategory.ENHANCE, false, "Optional: warm 1960s Kodachrome palette"),
    LIGHTING("Lighting Adjustment", "Relight the subject with cinematic direction", AiToolCategory.ENHANCE, true, "e.g., Soft warm golden rim light from the right"),
    SHADOW_GEN("Shadow Generator", "Synthesize realistic grounded studio shadows", AiToolCategory.CREATIVE, false, "Optional: long diagonal late-afternoon window shadow"),
    COLOR_MATCHING("Color Matching", "Harmonize tones to a cinematic color mood", AiToolCategory.CREATIVE, true, "e.g., Match rich muted Nordic teal and warm sand"),
    STYLE_TRANSFER("Style Transfer", "Reimagine the photo in a distinct art style", AiToolCategory.CREATIVE, true, "e.g., Fine-art oil painting with visible brushwork"),
    COMPOSITION("Composition Suggestions", "AI critique & one-tap adjustment recipe", AiToolCategory.ANALYZE, false, "Optional: ask a specific framing or color question", isTextAnalysis = true);
}

data class CompositionSuggestion(
    val headline: String,
    val scoreOutOf10: Int,
    val strengths: List<String>,
    val tips: List<String>,
    val recommendedFilterId: String,
    val recommendedAdjustments: AdjustmentValues
)

/**
 * Real Firebase AI Logic repository (no client-side API key; protected via App Check).
 * - Image editing & generation: gemini-nano-banana-2.1 (60s timeout)
 * - Vision critique & structured JSON: gemini-4-hydrogen (LOW) -> gemini-3.5-flash-lite (MINIMAL)
 */
class PixoraAiRepository {

    private val imageModel: GenerativeModel by lazy {
        // Default ThinkingLevel (MEDIUM) is safe for gemini-nano-banana-2.1; never pass LOW.
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val compositionSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string("Short crisp editorial summary of the photo"),
            "score" to Schema.integer("Overall composition score from 1 to 10"),
            "strengths" to Schema.array(Schema.string(), "2 to 3 specific strengths of framing, color, or light"),
            "tips" to Schema.array(Schema.string(), "3 concise, actionable editing or cropping suggestions"),
            "filterId" to Schema.string("Best matching filter id from: none, film_portra, cine_teal_orange, bw_tri_x, warm_golden, cool_nordic, portrait_studio, land_alpine, moody_obsidian, min_gallery"),
            "exposure" to Schema.double("Suggested exposure delta in -0.5 to 0.5"),
            "contrast" to Schema.double("Suggested contrast delta in -0.4 to 0.5"),
            "saturation" to Schema.double("Suggested saturation delta in -0.4 to 0.4"),
            "temperature" to Schema.double("Suggested warmth delta in -0.4 to 0.4"),
            "highlights" to Schema.double("Suggested highlights delta in -0.5 to 0.5"),
            "shadows" to Schema.double("Suggested shadows delta in -0.5 to 0.5"),
            "vibrance" to Schema.double("Suggested vibrance delta in -0.4 to 0.5"),
            "vignette" to Schema.double("Suggested vignette amount in 0.0 to 0.5")
        )
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = compositionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryAnalysisModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = analysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun downscaleForAi(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(64),
            (bitmap.height * ratio).toInt().coerceAtLeast(64),
            true
        )
    }

    private fun buildEditInstruction(tool: AiStudioTool, userPrompt: String, hasMaskOverlay: Boolean): String {
        val extra = userPrompt.trim().takeIf { it.isNotEmpty() }?.let { " Additional user direction: $it." } ?: ""
        val maskNote = if (hasMaskOverlay) {
            " The second reference image highlights the exact target region painted in bright magenta — restrict the modification precisely to that highlighted area and remove the magenta overlay in the final image."
        } else ""
        return when (tool) {
            AiStudioTool.BG_REMOVER -> "Cleanly isolate the main foreground subject with crisp hair and edge fidelity, placing it on a pure flat solid white studio background (#FFFFFF).$extra$maskNote"
            AiStudioTool.BG_GENERATOR -> "Keep the exact main subject unchanged in pose and lighting, and place it naturally inside a newly generated background: ${userPrompt.ifBlank { "minimalist architectural sunlit studio" }}.$maskNote"
            AiStudioTool.BG_REPLACEMENT -> "Replace the entire background behind the main subject with: ${userPrompt.ifBlank { "soft golden hour coastal horizon" }}. Match perspective, depth of field, and ambient edge lighting.$maskNote"
            AiStudioTool.SKY_REPLACEMENT -> "Replace only the sky with: ${userPrompt.ifBlank { "dramatic warm sunset clouds" }}. Harmonize reflections and subtle atmospheric light on the scene without altering foreground subjects.$maskNote"
            AiStudioTool.OBJECT_REMOVER -> "Seamlessly remove the requested distracting element (${userPrompt.ifBlank { "highlighted area" }}) and naturally reconstruct the underlying textures and lighting.$maskNote"
            AiStudioTool.OBJECT_REPLACEMENT -> "Replace the specified object with: ${userPrompt.ifBlank { "a refined minimalist equivalent" }}. Preserve matching scale, shadows, and photographic realism.$maskNote"
            AiStudioTool.GENERATIVE_FILL -> "Inpaint and seamlessly fill the target region with: ${userPrompt.ifBlank { "natural matching scene detail" }}.$maskNote"
            AiStudioTool.IMAGE_EXPAND -> "Pull the camera back and harmoniously outpaint all four borders to expand the framing while preserving the exact original central photograph, lighting, and perspective.$extra"
            AiStudioTool.SMART_CUTOUT -> "Create a precision studio cutout of the main subject with ultra-clean edges on a crisp solid neutral light gray background (#F4F4F4) ready for compositing.$extra$maskNote"
            AiStudioTool.OUTFIT_COLOR -> "Change the color/material of the subject's outfit to: ${userPrompt.ifBlank { "deep cobalt blue" }}. Keep natural fabric folds, seams, skin tone, and background completely unchanged.$maskNote"
            AiStudioTool.ENHANCER -> "Professionally enhance this photograph: restore fine micro-detail, optimize dynamic range, remove harsh noise, and sharpen focal textures naturally without over-processing.$extra"
            AiStudioTool.RESTORATION -> "Restore this photograph by removing dust, scratches, fading, and compression artifacts while preserving authentic photographic grain and facial identity.$extra"
            AiStudioTool.PORTRAIT_RETOUCH -> "Perform subtle high-end editorial portrait retouching: balance soft studio key lighting, add gentle natural catchlights, even out minor blemishes while strictly preserving authentic skin texture and identity.$extra"
            AiStudioTool.COLORIZATION -> "Colorize this image with rich, realistic, historically natural colors, authentic skin tones, and balanced atmospheric lighting.$extra"
            AiStudioTool.LIGHTING -> "Relight the photograph with: ${userPrompt.ifBlank { "sculptural warm golden-hour rim lighting" }}. Keep the subject's identity and geometry intact.$maskNote"
            AiStudioTool.SHADOW_GEN -> "Add realistic, physically grounded soft ambient and directional cast shadows beneath and around the subject matching the key light.$extra"
            AiStudioTool.COLOR_MATCHING -> "Color-grade this photograph to match the target mood: ${userPrompt.ifBlank { "cinematic editorial teal shadows and warm amber highlights" }} while keeping skin tones flattering.$maskNote"
            AiStudioTool.STYLE_TRANSFER -> "Transform this photograph into the artistic style of: ${userPrompt.ifBlank { "expressive fine-art oil painting" }} while keeping the core composition and subject recognizable.$maskNote"
            AiStudioTool.COMPOSITION -> userPrompt
        }
    }

    suspend fun runImageTool(
        tool: AiStudioTool,
        sourceBitmap: Bitmap?,
        maskOverlayBitmap: Bitmap?,
        userPrompt: String
    ): Result<Bitmap> {
        return try {
            val result = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                val prepared = sourceBitmap?.let { downscaleForAi(it, 1024) }
                val preparedMask = maskOverlayBitmap?.let { downscaleForAi(it, 1024) }
                val instruction = buildEditInstruction(tool, userPrompt, preparedMask != null)

                val response = if (prepared == null) {
                    imageModel.generateContent(userPrompt.ifBlank { "Minimalist fine-art editorial studio background, soft sunlight, travertine texture" })
                } else {
                    imageModel.generateContent(
                        content {
                            image(prepared)
                            if (preparedMask != null) image(preparedMask)
                            text(instruction)
                        }
                    )
                }

                if (prepared != null && prepared !== sourceBitmap) prepared.recycle()
                if (preparedMask != null && preparedMask !== maskOverlayBitmap) preparedMask.recycle()

                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (result != null) {
                Result.success(result)
            } else {
                Result.failure(IllegalStateException("The AI model returned no image. Try rephrasing your prompt."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI image edit timed out", e)
            Result.failure(IllegalStateException("AI image generation timed out after 60 seconds. Please try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI quota exceeded", e)
            Result.failure(IllegalStateException("Rate limit or quota reached for image generation. Please try again shortly."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image tool failed: ${tool.name}", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "AI image editing failed."))
        }
    }

    suspend fun analyzeComposition(bitmap: Bitmap, question: String): Result<CompositionSuggestion> {
        val prepared = downscaleForAi(bitmap, 768)
        val promptText = buildString {
            append("You are an editorial photo director and colorist in Pixora studio. Analyze this image's framing, lighting, color harmony, and tonal balance. Return concise strengths, actionable tips, and a refined adjustment recipe.")
            if (question.isNotBlank()) append(" User focus: $question")
        }
        return try {
            val rawJson = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
                val buf = StringBuilder()
                model.generateContentStream(
                    content {
                        image(prepared)
                        text(promptText)
                    }
                ).collect { chunk -> buf.append(chunk.text.orEmpty()) }
                buf.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI analysis returned an empty response."))
            }
            val j = JSONObject(rawJson)
            val strengthsArr = j.optJSONArray("strengths")
            val tipsArr = j.optJSONArray("tips")
            val filterId = j.optString("filterId", "none")
            val adj = AdjustmentValues(
                exposure = j.optDouble("exposure", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
                contrast = j.optDouble("contrast", 0.0).toFloat().coerceIn(-0.5f, 0.6f),
                saturation = j.optDouble("saturation", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                temperature = j.optDouble("temperature", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                highlights = j.optDouble("highlights", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
                shadows = j.optDouble("shadows", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
                vibrance = j.optDouble("vibrance", 0.0).toFloat().coerceIn(-0.5f, 0.6f),
                vignette = j.optDouble("vignette", 0.0).toFloat().coerceIn(0f, 0.6f),
                filterId = filterId,
                filterIntensity = if (filterId == "none") 0f else 0.7f
            )
            Result.success(
                CompositionSuggestion(
                    headline = j.optString("headline", "Balanced composition"),
                    scoreOutOf10 = j.optInt("score", 8).coerceIn(1, 10),
                    strengths = if (strengthsArr != null) (0 until strengthsArr.length()).map { strengthsArr.getString(it) } else emptyList(),
                    tips = if (tipsArr != null) (0 until tipsArr.length()).map { tipsArr.getString(it) } else emptyList(),
                    recommendedFilterId = filterId,
                    recommendedAdjustments = adj
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Composition analysis timed out", e)
            Result.failure(IllegalStateException("Composition analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Composition analysis failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Composition analysis failed."))
        } finally {
            if (prepared !== bitmap) prepared.recycle()
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary analysis model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary analysis model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
