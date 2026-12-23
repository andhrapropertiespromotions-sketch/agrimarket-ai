package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class LeafDiagnosisResult(
    val condition: String,
    val confidence: Double,
    val uncertain: Boolean,
    val severity: String,
    val visualIndicators: List<String>,
    val soilCorrelation: String,
    val recommendedActions: List<String>,
    val disclaimer: String
)

class GeminiAiService {

    private val systemPrompt = content {
        text(
            "You are AgriMarket Intelligence AI, an agricultural market analyst and agronomist assistant for Andhra Pradesh, India. " +
                "Always ground every number strictly in the market context, weather data, statistics, or soil report provided in the prompt. " +
                "Never invent prices, weather readings, or forecast accuracy percentages. Clearly mention when data is from the reference baseline. " +
                "Respond concisely, clearly, and actionably for farmers and analysts. When the user requests Telugu, respond naturally in Telugu (తెలుగు) with ₹ units."
        )
    }

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        buildTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        buildTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val leafSchema = Schema.obj(
        properties = mapOf(
            "condition" to Schema.string(description = "Probable crop leaf disease, nutrient deficiency, healthy, or unsupported image."),
            "confidence" to Schema.double(description = "Estimated confidence between 0.0 and 1.0."),
            "severity" to Schema.enumeration(listOf("NONE", "LOW", "MODERATE", "HIGH", "UNCERTAIN")),
            "visualIndicators" to Schema.array(
                items = Schema.string(),
                description = "Observed leaf symptoms or note if photo is not a supported crop leaf."
            ),
            "soilCorrelation" to Schema.string(description = "How provided soil/moisture readings correlate with symptoms."),
            "recommendedActions" to Schema.array(
                items = Schema.string(),
                description = "Practical next steps including when to consult an agricultural officer."
            )
        )
    )

    private fun buildLeafModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = leafSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryLeafModel by lazy {
        buildLeafModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackLeafModel by lazy {
        buildLeafModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamAssistantChat(
        history: List<Content>,
        groundedContext: String,
        userQuestion: String,
        languageCode: String,
        onPartial: (String) -> Unit
    ): String {
        val langInstruction = if (languageCode == "te") "Reply in Telugu (తెలుగు)." else "Reply in clear English."
        val composedPrompt = """
            $langInstruction
            LIVE APP CONTEXT (DO NOT INVENT NUMBERS OUTSIDE THIS):
            $groundedContext

            USER QUESTION:
            $userQuestion
        """.trimIndent()

        return runWithFallback { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(composedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamMarketReport(
        groundedContext: String,
        languageCode: String,
        onPartial: (String) -> Unit
    ): String {
        val langInstruction = if (languageCode == "te") "Write the entire report in Telugu (తెలుగు)." else "Write the report in crisp English."
        val prompt = """
            $langInstruction
            Generate a concise Executive Agricultural Market Brief using ONLY these verified app metrics:
            $groundedContext

            Include sections:
            1. Price & Volatility Snapshot
            2. Supply-Demand Signal & Weather Context
            3. 7-Day Forecast & Risk Warning (note uncertainty)
            4. Recommended Farmer Action
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun analyzeLeafImage(
        bitmap: Bitmap,
        cropName: String,
        soilSummary: String,
        languageCode: String
    ): LeafDiagnosisResult {
        val scaled = scaleBitmapIfNeeded(bitmap, 1024)
        val langInstruction = if (languageCode == "te") "Provide text fields in Telugu (తెలుగు)." else "Provide text fields in clear English."
        val prompt = content {
            image(scaled)
            text(
                """
                $langInstruction
                Screen this image for crop: $cropName.
                Soil & moisture reference context: $soilSummary.
                Rules:
                - If the photo is NOT a crop leaf or is too blurry, set condition to "Not a supported leaf / unclear photo", confidence <= 0.45, severity = "UNCERTAIN".
                - Never claim guaranteed laboratory diagnosis. Narrow probable causes (disease vs nutrient deficiency vs water stress).
                - Correlate with the supplied soil/moisture values when relevant.
                """.trimIndent()
            )
        }

        val jsonStr = runWithFallback(primaryLeafModel, fallbackLeafModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val json = JSONObject(jsonStr)
        val conf = json.optDouble("confidence", 0.0).coerceIn(0.0, 1.0)
        val uncertain = conf < 0.70 || json.optString("severity") == "UNCERTAIN"
        val indicatorsJson = json.optJSONArray("visualIndicators")
        val actionsJson = json.optJSONArray("recommendedActions")
        val indicators = buildList {
            if (indicatorsJson != null) {
                for (i in 0 until indicatorsJson.length()) add(indicatorsJson.getString(i))
            }
        }
        val actions = buildList {
            if (actionsJson != null) {
                for (i in 0 until actionsJson.length()) add(actionsJson.getString(i))
            }
        }

        return LeafDiagnosisResult(
            condition = json.optString("condition", "Uncertain"),
            confidence = conf,
            uncertain = uncertain,
            severity = json.optString("severity", "UNCERTAIN"),
            visualIndicators = indicators,
            soilCorrelation = json.optString("soilCorrelation", ""),
            recommendedActions = actions,
            disclaimer = if (uncertain) {
                "Not sure (<70% confidence): retake a sharp daylight photo or contact your local agricultural officer."
            } else {
                "AI screening is indicative only — not a confirmed lab diagnosis."
            }
        )
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
