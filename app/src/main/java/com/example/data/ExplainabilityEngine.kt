package com.example.data

import kotlin.math.abs

data class FarmerExplanation(
    val headlineEn: String,
    val headlineTe: String,
    val bulletsEn: List<String>,
    val bulletsTe: List<String>,
    val correlationNoticeEn: String,
    val correlationNoticeTe: String
)

/**
 * Transparent, bilingual (English / Telugu) Explainable AI helper.
 * Explains forecasts, major price movements, and validation permutation importance
 * using actual calculated numbers without claiming causation or mislabeling permutation
 * importance as SHAP.
 */
object ExplainabilityEngine {

    fun explainForecast(
        cropName: String,
        cropNameTe: String,
        forecast: ForecastBundle,
        supplyDemand: SupplyDemandSummary,
        dataQuality: DataQualityReport,
        topFeatures: List<FeatureWeight> = emptyList()
    ): FarmerExplanation {
        val endPt = forecast.points.lastOrNull()
        val changePct = forecast.expectedChangePct
        val dirEn = when (forecast.trendDirection) {
            "UPWARD" -> "upward trend"
            "DOWNWARD" -> "downward trend"
            else -> "steady / sideways range"
        }
        val dirTe = when (forecast.trendDirection) {
            "UPWARD" -> "పెరుగుదల ధోరణి"
            "DOWNWARD" -> "తగ్గుదల ధోరణి"
            else -> "స్థిరమైన / మధ్యస్థ శ్రేణి"
        }

        val bulletsEn = mutableListOf<String>()
        val bulletsTe = mutableListOf<String>()

        if (endPt != null) {
            bulletsEn.add(
                "${forecast.horizonDays}-day estimate (${forecast.modelName}): ₹${"%.0f".format(endPt.predicted)}/q " +
                    "(${"%+.1f".format(changePct)}%, expected band ₹${"%.0f".format(endPt.lowerBound)}–₹${"%.0f".format(endPt.upperBound)})."
            )
            bulletsTe.add(
                "${forecast.horizonDays} రోజుల అంచనా (${forecast.modelName}): ₹${"%.0f".format(endPt.predicted)}/క్విం. " +
                    "(${"%+.1f".format(changePct)}%, శ్రేణి ₹${"%.0f".format(endPt.lowerBound)}–₹${"%.0f".format(endPt.upperBound)})."
            )
        } else {
            bulletsEn.add("Insufficient history to generate a validated forecast for $cropName.")
            bulletsTe.add("$cropName కోసం నమ్మకమైన అంచనా వేయడానికి తగినంత పాత డేటా లేదు.")
        }

        val naive = forecast.benchmarks.firstOrNull { it.modelName.contains("Naive", ignoreCase = true) }
        val active = forecast.benchmarks.firstOrNull { it.modelName == forecast.modelName }
        if (naive != null && active != null) {
            val beatsNaive = active.rmse <= naive.rmse
            bulletsEn.add(
                if (beatsNaive) {
                    "Validation check: ${active.modelName} RMSE ₹${"%.0f".format(active.rmse)} vs Naive baseline ₹${"%.0f".format(naive.rmse)} (outperformed baseline on holdout window)."
                } else {
                    "Caution: ${active.modelName} RMSE ₹${"%.0f".format(active.rmse)} vs Naive baseline ₹${"%.0f".format(naive.rmse)} — treat forecast direction cautiously."
                }
            )
            bulletsTe.add(
                if (beatsNaive) {
                    "పరీక్ష ఫలితం: ${active.modelName} దోషం (RMSE) ₹${"%.0f".format(active.rmse)}, సాధారణ అంచనా కంటే మెరుగ్గా ఉంది (₹${"%.0f".format(naive.rmse)})."
                } else {
                    "జాగ్రత్త: ఈ అంచనా దోషం (₹${"%.0f".format(active.rmse)}) సాధారణ చివరి ధర అంచనా (₹${"%.0f".format(naive.rmse)}) కంటే ఎక్కువగా ఉంది."
                }
            )
        }

        if (supplyDemand.quadrant == "UNAVAILABLE") {
            bulletsEn.add("Official arrival quantities are unavailable; supply pressure is not estimated.")
            bulletsTe.add("అధికారిక సరుకు రాక వివరాలు అందుబాటులో లేవు; సరఫరా ఒత్తిడిని అంచనా వేయలేదు.")
        } else {
            bulletsEn.add("Supply-demand signal: ${supplyDemand.signalTitle} (Supply Index ${"%.2f".format(supplyDemand.supplyIndex)}).")
            bulletsTe.add("సరఫరా-డిమాండ్ సూచన: ${supplyDemand.signalTitle} (ఇండెక్స్ ${"%.2f".format(supplyDemand.supplyIndex)}).")
        }

        if (topFeatures.isNotEmpty()) {
            val top2 = topFeatures.take(2).joinToString(", ") {
                "${it.name} (${"%.0f".format(it.normalizedPct)}%)"
            }
            bulletsEn.add("Key model drivers (validation permutation importance, not SHAP): $top2.")
            bulletsTe.add("ముఖ్య అంశాలు (పర్ముటేషన్ ప్రాముఖ్యత — SHAP కాదు): $top2.")
        }

        if (dataQuality.officialObservations == 0) {
            bulletsEn.add("Data notice: synthetic baseline (SYNTHETIC_DEMO) is active until live AGMARKNET API or CSV/XLSX data is loaded.")
            bulletsTe.add("డేటా గమనిక: ప్రస్తుతం రిఫరెన్స్/డెమో డేటా చూపబడుతోంది; లైవ్ AGMARKNET లేదా CSV/XLSX అప్‌లోడ్ చేయండి.")
        } else {
            bulletsEn.add("Data source: ${dataQuality.officialObservations} official row(s), ${dataQuality.syntheticObservations} baseline row(s). Latest: ${dataQuality.latestDate}.")
            bulletsTe.add("డేటా మూలం: ${dataQuality.officialObservations} అధికారిక నమోదులు, ${dataQuality.syntheticObservations} రిఫరెన్స్ నమోదులు. చివరి తేదీ: ${dataQuality.latestDate}.")
        }

        return FarmerExplanation(
            headlineEn = "$cropName shows a $dirEn",
            headlineTe = "${cropNameTEFallback(cropName, cropNameTe)}: $dirTe",
            bulletsEn = bulletsEn,
            bulletsTe = bulletsTe,
            correlationNoticeEn = "Statistical correlation does not prove causation. Sudden weather, transport, or policy shocks can move mandi prices unexpectedly.",
            correlationNoticeTe = "గణాంక సంబంధం కారణత్వాన్ని నిరూపించదు. ఆకస్మిక వాతావరణ మార్పులు, రవాణా సమస్యలు లేదా ప్రభుత్వ నిర్ణయాలు ధరలను ప్రభావితం చేయవచ్చు."
        )
    }

    fun explainMajorPriceMove(
        point: PriceSeriesPoint,
        previousPoint: PriceSeriesPoint?,
        zScore: Double? = null
    ): FarmerExplanation {
        val prev = previousPoint?.modalPrice?.takeIf { it > 0.0 }
        val pct = if (prev != null) ((point.modalPrice - prev) / prev) * 100.0 else 0.0
        val directionEn = if (pct >= 0) "rose" else "fell"
        val directionTe = if (pct >= 0) "పెరిగింది" else "తగ్గింది"

        val bulletsEn = mutableListOf(
            "Observed ₹${"%.0f".format(point.modalPrice)}/q on ${point.date} at ${point.market} (${point.sourceType.label})."
        )
        val bulletsTe = mutableListOf(
            "${point.date} న ${point.market} లో ₹${"%.0f".format(point.modalPrice)}/క్విం. నమోదైంది (${point.sourceType.label})."
        )
        if (prev != null) {
            bulletsEn.add("Change vs prior observation: ${"%+.1f".format(pct)}% (from ₹${"%.0f".format(prev)}/q).")
            bulletsTe.add("ముందు నమోదుతో పోలిస్తే మార్పు: ${"%+.1f".format(pct)}% (₹${"%.0f".format(prev)} నుండి).")
        }
        if (zScore != null && abs(zScore) >= 2.0) {
            bulletsEn.add("Statistical alert: |Z-score| = ${"%.2f".format(abs(zScore))}, indicating an unusual deviation from typical historical prices.")
            bulletsTe.add("అసాధారణ ధర హెచ్చరిక: |Z-స్కోర్| = ${"%.2f".format(abs(zScore))}; సాధారణ చారిత్రక ధరలతో పోలిస్తే పెద్ద మార్పు.")
        }
        if (point.arrivalsAvailable) {
            bulletsEn.add("Reported arrivals: ${"%.1f".format(point.arrivalsTonnes)} tonnes.")
            bulletsTe.add("నమోదైన సరుకు రాక: ${"%.1f".format(point.arrivalsTonnes)} టన్నులు.")
        } else {
            bulletsEn.add("Arrival data unavailable for this observation.")
            bulletsTe.add("ఈ నమోదుకు సరుకు రాక వివరాలు అందుబాటులో లేవు.")
        }

        return FarmerExplanation(
            headlineEn = "${point.crop} $directionEn by ${"%.1f".format(abs(pct))}%",
            headlineTe = "${point.crop} ధర ${"%.1f".format(abs(pct))}% $directionTe",
            bulletsEn = bulletsEn,
            bulletsTe = bulletsTe,
            correlationNoticeEn = "Price moves coincide with arrivals and weather patterns, but correlation alone does not prove a single cause.",
            correlationNoticeTe = "ధరల మార్పులు సరుకు రాక మరియు వాతావరణంతో కలిసి కనిపించవచ్చు, కానీ ఒక్క అంశమే కారణమని నిర్ధారించలేము."
        )
    }

    private fun cropNameTEFallback(en: String, te: String): String = te.ifBlank { en }
}
