package com.example.data

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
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

data class ProduceGradeResult(
    val grade: String,              // "A", "B", "C", "UNCERTAIN"
    val confidence: Double,
    val priceAdjustmentPct: Double, // e.g., +6.0 or -8.0 vs modal price
    val visualChecks: List<String>,
    val moistureAndFreshness: String,
    val buyerTips: List<String>,
    val uncertain: Boolean,
    val disclaimer: String
)

data class SellHoldAdvice(
    val action: String,             // "SELL_NOW", "HOLD", "PARTIAL_SELL", "WATCH_MSP"
    val headline: String,
    val confidencePct: Int,
    val riskLevel: String,          // "LOW", "MODERATE", "HIGH"
    val targetLowRs: Double,
    val targetHighRs: Double,
    val reasons: List<String>,
    val keyRisk: String,
    val nextReviewTip: String
)

data class NegotiationCoachResult(
    val gapVsModalPct: Double,
    val verdict: String,            // "FAIR", "LOWBALL", "STRONG_OFFER"
    val recommendedCounterRs: Double,
    val politeScript: String,
    val firmDataScript: String,
    val walkAwayScript: String
)

data class AdvisoryTranslateResult(
    val translatedText: String,
    val keyPoints: List<String>,
    val extractedNumbers: List<String>,
    val actionItems: List<String>
)

/**
 * Dedicated structured-output Gemini AI tools complementing the streaming chat & leaf scanner.
 * All calls use Firebase AI Logic (no API keys required) with gemini-4-hydrogen primary
 * and gemini-3.5-flash-lite failover.
 */
class GeminiProToolsService {

    private fun buildJsonModel(
        modelName: String,
        schema: Schema,
        level: ThinkingLevel,
        maxTokens: Int = 2048
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    private suspend fun runJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: com.google.firebase.ai.type.Content
    ): String {
        try {
            return withTimeout(25_000L) {
                val sb = StringBuilder()
                primary.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                sb.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Fall through cleanly to lite model
        }
        return withTimeout(30_000L) {
            val sb = StringBuilder()
            fallback.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            sb.toString()
        }
    }

    // ─── 1. AI Produce Quality Grader (Vision) ───────────────────────────────
    private val gradeSchema = Schema.obj(
        properties = mapOf(
            "grade" to Schema.enumeration(listOf("A", "B", "C", "UNCERTAIN")),
            "confidence" to Schema.double(description = "0.0 to 1.0 confidence that photo clearly shows produce."),
            "priceAdjustmentPct" to Schema.double(description = "Indicative % adjustment vs modal price, e.g. +5 for Grade A or -10 for Grade C."),
            "visualChecks" to Schema.array(items = Schema.string(), description = "Observed color, size uniformity, damage, or foreign matter."),
            "moistureAndFreshness" to Schema.string(description = "Visual freshness/dryness observation."),
            "buyerTips" to Schema.array(items = Schema.string(), description = "Quick tips to get a better price at the mandi.")
        )
    )

    suspend fun gradeProducePhoto(
        bitmap: Bitmap,
        cropName: String,
        modalPrice: Double,
        languageCode: String
    ): ProduceGradeResult {
        val scaled = scaleBitmap(bitmap, 1024)
        val lang = if (languageCode == "te") "Write all descriptive text in Telugu (తెలుగు)." else "Write in crisp English."
        val prompt = content {
            image(scaled)
            text(
                """
                $lang
                Inspect this photo for produce quality grading of crop: $cropName (current modal price ₹${"%.0f".format(modalPrice)}/q).
                If the photo does NOT show agricultural produce or is blurry/dark, set grade="UNCERTAIN", confidence<=0.45, priceAdjustmentPct=0.
                Never claim official AGMARK lab certification — this is an indicative visual grade check.
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(
            buildJsonModel("gemini-4-hydrogen", gradeSchema, ThinkingLevel.LOW),
            buildJsonModel("gemini-3.5-flash-lite", gradeSchema, ThinkingLevel.MINIMAL),
            prompt
        )
        val j = JSONObject(raw)
        val conf = j.optDouble("confidence", 0.0).coerceIn(0.0, 1.0)
        val rawGrade = j.optString("grade", "UNCERTAIN")
        val uncertain = conf < 0.70 || rawGrade == "UNCERTAIN"
        return ProduceGradeResult(
            grade = if (uncertain) "UNCERTAIN" else rawGrade,
            confidence = conf,
            priceAdjustmentPct = j.optDouble("priceAdjustmentPct", 0.0).coerceIn(-35.0, 20.0),
            visualChecks = j.optStringList("visualChecks"),
            moistureAndFreshness = j.optString("moistureAndFreshness", "Not clearly visible."),
            buyerTips = j.optStringList("buyerTips"),
            uncertain = uncertain,
            disclaimer = if (uncertain) {
                "Unclear photo (<70% confidence). Retake in bright daylight showing a close-up sample."
            } else {
                "Indicative AI visual grade only — not an official AGMARK lab certificate."
            }
        )
    }

    // ─── 2. AI Sell-or-Hold Strategy Engine ──────────────────────────────────
    private val sellHoldSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(listOf("SELL_NOW", "HOLD", "PARTIAL_SELL", "WATCH_MSP")),
            "headline" to Schema.string(description = "One-line decisive recommendation."),
            "confidencePct" to Schema.integer(description = "Conservative 40 to 85% conviction based on signals."),
            "riskLevel" to Schema.enumeration(listOf("LOW", "MODERATE", "HIGH")),
            "targetLowRs" to Schema.double(description = "Indicative target lower price Rs/q."),
            "targetHighRs" to Schema.double(description = "Indicative target upper price Rs/q."),
            "reasons" to Schema.array(items = Schema.string(), description = "3 concise reasons grounded strictly in the provided metrics."),
            "keyRisk" to Schema.string(description = "Single biggest downside risk to watch."),
            "nextReviewTip" to Schema.string(description = "Specific condition or number to re-check in 3-7 days.")
        )
    )

    suspend fun evaluateSellHoldStrategy(
        groundedContext: String,
        languageCode: String
    ): SellHoldAdvice {
        val lang = if (languageCode == "te") "Respond naturally in Telugu (తెలుగు) with ₹ units." else "Respond in crisp English with ₹ units."
        val prompt = content {
            text(
                """
                $lang
                Act as an agricultural marketing strategist for Andhra Pradesh & Telangana.
                Analyze ONLY these verified live app metrics and return a practical Sell-vs-Hold decision:
                $groundedContext
                Be conservative and transparent about uncertainty. Never guarantee profit.
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(
            buildJsonModel("gemini-4-hydrogen", sellHoldSchema, ThinkingLevel.MEDIUM),
            buildJsonModel("gemini-3.5-flash-lite", sellHoldSchema, ThinkingLevel.MINIMAL),
            prompt
        )
        val j = JSONObject(raw)
        return SellHoldAdvice(
            action = j.optString("action", "PARTIAL_SELL"),
            headline = j.optString("headline", "Review market trend before full sale"),
            confidencePct = j.optInt("confidencePct", 58).coerceIn(30, 88),
            riskLevel = j.optString("riskLevel", "MODERATE"),
            targetLowRs = j.optDouble("targetLowRs", 0.0).coerceAtLeast(0.0),
            targetHighRs = j.optDouble("targetHighRs", 0.0).coerceAtLeast(0.0),
            reasons = j.optStringList("reasons"),
            keyRisk = j.optString("keyRisk", "Sudden arrival surge or weather change."),
            nextReviewTip = j.optString("nextReviewTip", "Re-check modal prices and arrivals in 5 days.")
        )
    }

    // ─── 3. AI Buyer Negotiation Coach ───────────────────────────────────────
    private val coachSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(listOf("FAIR", "LOWBALL", "STRONG_OFFER")),
            "recommendedCounterRs" to Schema.double(description = "Realistic counter-offer price in Rs/q."),
            "politeScript" to Schema.string(description = "Short polite WhatsApp/phone reply to the buyer."),
            "firmDataScript" to Schema.string(description = "Firm counter citing current modal price & top district rate."),
            "walkAwayScript" to Schema.string(description = "Courteous decline mentioning storing or selling at mandi.")
        )
    )

    suspend fun coachBuyerNegotiation(
        cropName: String,
        mandiName: String,
        modalPrice: Double,
        topDistrictInfo: String,
        mspNote: String,
        buyerOfferRs: Double,
        qtyQuintals: Double,
        languageCode: String
    ): NegotiationCoachResult {
        val gapPct = if (modalPrice > 0) ((buyerOfferRs - modalPrice) / modalPrice) * 100.0 else 0.0
        val lang = if (languageCode == "te") "Write the 3 message scripts in natural Telugu (తెలుగు)." else "Write the 3 message scripts in crisp, respectful Indian English."
        val prompt = content {
            text(
                """
                $lang
                Help a farmer negotiate a buyer offer:
                - Crop: $cropName, Quantity: $qtyQuintals quintals
                - Buyer Offer: ₹${"%.0f".format(buyerOfferRs)}/q (${"%+.1f".format(gapPct)}% vs local modal price)
                - Local Mandi ($mandiName) Modal Price: ₹${"%.0f".format(modalPrice)}/q
                - Nearby Top District Reference: $topDistrictInfo
                - MSP Context: $mspNote
                Produce 3 concise, ready-to-send negotiation scripts.
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(
            buildJsonModel("gemini-4-hydrogen", coachSchema, ThinkingLevel.LOW),
            buildJsonModel("gemini-3.5-flash-lite", coachSchema, ThinkingLevel.MINIMAL),
            prompt
        )
        val j = JSONObject(raw)
        return NegotiationCoachResult(
            gapVsModalPct = gapPct,
            verdict = j.optString("verdict", if (gapPct < -5.0) "LOWBALL" else if (gapPct > 4.0) "STRONG_OFFER" else "FAIR"),
            recommendedCounterRs = j.optDouble("recommendedCounterRs", maxOf(modalPrice, buyerOfferRs)).coerceAtLeast(1.0),
            politeScript = j.optString("politeScript", ""),
            firmDataScript = j.optString("firmDataScript", ""),
            walkAwayScript = j.optString("walkAwayScript", "")
        )
    }

    // ─── 4. AI Advisory Translator & Action Extractor ────────────────────────
    private val translateSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string(description = "Clean translated message in the target language."),
            "keyPoints" to Schema.array(items = Schema.string(), description = "Up to 3 concise takeaways."),
            "extractedNumbers" to Schema.array(items = Schema.string(), description = "Any dates, prices, phone numbers, or quantities found."),
            "actionItems" to Schema.array(items = Schema.string(), description = "Clear checklist steps for the farmer.")
        )
    )

    suspend fun translateAndExtractAdvisory(
        inputText: String,
        targetLangCode: String
    ): AdvisoryTranslateResult {
        val targetLang = if (targetLangCode == "te") "Telugu (తెలుగు)" else "simple English"
        val prompt = content {
            text(
                """
                Translate this agricultural message/SMS/notice into $targetLang, then extract key facts, numbers/dates, and action steps.
                Do not invent numbers not present in the message.
                MESSAGE:
                $inputText
                """.trimIndent()
            )
        }
        val raw = runJsonWithFallback(
            buildJsonModel("gemini-3.5-flash-lite", translateSchema, ThinkingLevel.MINIMAL),
            buildJsonModel("gemini-4-hydrogen", translateSchema, ThinkingLevel.LOW),
            prompt
        )
        val j = JSONObject(raw)
        return AdvisoryTranslateResult(
            translatedText = j.optString("translatedText", ""),
            keyPoints = j.optStringList("keyPoints"),
            extractedNumbers = j.optStringList("extractedNumbers"),
            actionItems = j.optStringList("actionItems")
        )
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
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
