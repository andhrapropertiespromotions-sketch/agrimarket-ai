package com.example.data

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

// ─────────────────────────────────────────────────────────────────────────────
// 1. What-If Scenario Stress Tester & Monte Carlo Simulation
// ─────────────────────────────────────────────────────────────────────────────

data class ScenarioOutcome(
    val label: String,
    val pricePerQ: Double,
    val yieldPerAcreQ: Double,
    val totalRevenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val roiPct: Double
)

data class ScenarioStressResult(
    val base: ScenarioOutcome,
    val stressed: ScenarioOutcome,
    val bear: ScenarioOutcome,
    val bull: ScenarioOutcome,
    val breakEvenPricePerQ: Double,
    val breakEvenYieldPerAcreQ: Double,
    val profitDelta: Double
)

data class MonteCarloResult(
    val horizonDays: Int,
    val runs: Int,
    val currentPrice: Double,
    val p10Price: Double,
    val p50Price: Double,
    val p90Price: Double,
    val meanPrice: Double,
    val probAboveCurrentPct: Double,
    val probAboveMspPct: Double?,
    val mspBenchmark: Double?,
    val histogramCounts: List<Int>,
    val histMin: Double,
    val histMax: Double
)

data class CropRotationPlan(
    val currentCrop: String,
    val recommendedNext: List<String>,
    val seasonTip: String,
    val soilBenefit: String
)

// ─────────────────────────────────────────────────────────────────────────────
// 2. NPK Fertilizer & Dosage Calculator
// ─────────────────────────────────────────────────────────────────────────────

data class FertilizerPlan(
    val areaAcres: Double,
    val areaHectares: Double,
    val nDeficitKg: Double,
    val pDeficitKg: Double,
    val kDeficitKg: Double,
    val ureaBags50kg: Double,
    val dapBags50kg: Double,
    val mopBags50kg: Double,
    val estimatedCostRs: Double,
    val usedSoilCard: Boolean,
    val splitSchedule: List<Pair<String, String>>
)

// ─────────────────────────────────────────────────────────────────────────────
// 3. Weather-Aware Spray & Disease Risk Advisor
// ─────────────────────────────────────────────────────────────────────────────

data class SprayAdvisorResult(
    val verdict: String,       // "GO", "CAUTION", "HOLD"
    val headline: String,
    val bestWindow: String,
    val reasons: List<String>,
    val irrigationAdvice: String,
    val fungalRisk: String,    // "LOW", "MODERATE", "HIGH"
    val fungalNote: String
)

// ─────────────────────────────────────────────────────────────────────────────
// 4. Verified AP, Telangana & Central Government Schemes Directory
// ─────────────────────────────────────────────────────────────────────────────

data class GovtSchemeInfo(
    val id: String,
    val name: String,
    val scope: String,         // "AP", "TG", "CENTRAL"
    val category: String,
    val benefitSummary: String,
    val portalUrl: String? = null,
    val helplineNumber: String? = null
)

object AgriSmartToolsEngine {

    fun evaluateScenario(
        basePricePerQ: Double,
        baseYieldPerAcreQ: Double,
        baseCostPerAcre: Double,
        acres: Double,
        priceShockPct: Double,
        yieldShockPct: Double,
        costShockPct: Double
    ): ScenarioStressResult {
        val safeAcres = acres.coerceAtLeast(0.1)

        fun build(label: String, pMul: Double, yMul: Double, cMul: Double): ScenarioOutcome {
            val p = (basePricePerQ * pMul).coerceAtLeast(1.0)
            val y = (baseYieldPerAcreQ * yMul).coerceAtLeast(0.1)
            val rev = p * y * safeAcres
            val cost = (baseCostPerAcre * cMul * safeAcres).coerceAtLeast(1.0)
            val profit = rev - cost
            return ScenarioOutcome(
                label = label,
                pricePerQ = p,
                yieldPerAcreQ = y,
                totalRevenue = rev,
                totalCost = cost,
                netProfit = profit,
                roiPct = (profit / cost) * 100.0
            )
        }

        val base = build("Base", 1.0, 1.0, 1.0)
        val stressed = build(
            "Your Scenario",
            (1.0 + priceShockPct / 100.0).coerceAtLeast(0.2),
            (1.0 + yieldShockPct / 100.0).coerceAtLeast(0.2),
            (1.0 + costShockPct / 100.0).coerceAtLeast(0.5)
        )
        val bear = build("Bear (-20% P, -15% Y)", 0.80, 0.85, 1.08)
        val bull = build("Bull (+20% P, +10% Y)", 1.20, 1.10, 1.0)

        val bePrice = stressed.totalCost / (stressed.yieldPerAcreQ * safeAcres).coerceAtLeast(0.01)
        val beYield = (stressed.totalCost / stressed.pricePerQ.coerceAtLeast(1.0)) / safeAcres

        return ScenarioStressResult(
            base = base,
            stressed = stressed,
            bear = bear,
            bull = bull,
            breakEvenPricePerQ = bePrice,
            breakEvenYieldPerAcreQ = beYield,
            profitDelta = stressed.netProfit - base.netProfit
        )
    }

    /**
     * Runs a seeded geometric-Brownian-motion Monte Carlo simulation (1,000 paths)
     * parameterized by the commodity's real observed drift & annualized volatility.
     */
    fun runMonteCarlo(
        currentPrice: Double,
        annualizedVolPct: Double,
        annualDriftPct: Double,
        horizonDays: Int,
        mspBenchmark: Double?,
        runs: Int = 1000
    ): MonteCarloResult {
        val safePrice = currentPrice.coerceAtLeast(10.0)
        val sigmaAnnual = (annualizedVolPct / 100.0).coerceIn(0.08, 0.85)
        val muAnnual = (annualDriftPct / 100.0).coerceIn(-0.20, 0.35)
        val dt = horizonDays.coerceIn(7, 365) / 252.0
        val drift = (muAnnual - 0.5 * sigmaAnnual * sigmaAnnual) * dt
        val volStep = sigmaAnnual * sqrt(dt)

        val rng = Random(42_000 + horizonDays * 31 + safePrice.toInt())
        val finals = DoubleArray(runs)

        for (i in 0 until runs) {
            // Box-Muller transform for standard normal draw
            val u1 = rng.nextDouble().coerceAtLeast(1e-7)
            val u2 = rng.nextDouble()
            val z = sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
            finals[i] = (safePrice * exp(drift + volStep * z)).coerceAtLeast(safePrice * 0.2)
        }
        finals.sort()

        val p10 = finals[(runs * 0.10).toInt().coerceIn(0, runs - 1)]
        val p50 = finals[(runs * 0.50).toInt().coerceIn(0, runs - 1)]
        val p90 = finals[(runs * 0.90).toInt().coerceIn(0, runs - 1)]
        val mean = finals.average()
        val aboveCurrent = (finals.count { it >= safePrice }.toDouble() / runs) * 100.0
        val aboveMsp = mspBenchmark?.takeIf { it > 0.0 }?.let { msp ->
            (finals.count { it >= msp }.toDouble() / runs) * 100.0
        }

        val hMin = finals.first()
        val hMax = max(finals.last(), hMin + 1.0)
        val bins = IntArray(10)
        val bw = (hMax - hMin) / 10.0
        for (v in finals) {
            val idx = ((v - hMin) / bw).toInt().coerceIn(0, 9)
            bins[idx]++
        }

        return MonteCarloResult(
            horizonDays = horizonDays,
            runs = runs,
            currentPrice = safePrice,
            p10Price = p10,
            p50Price = p50,
            p90Price = p90,
            meanPrice = mean,
            probAboveCurrentPct = aboveCurrent,
            probAboveMspPct = aboveMsp,
            mspBenchmark = mspBenchmark?.takeIf { it > 0.0 },
            histogramCounts = bins.toList(),
            histMin = hMin,
            histMax = hMax
        )
    }

    fun rotationSuggestionFor(cropName: String): CropRotationPlan {
        val c = cropName.lowercase()
        return when {
            c.contains("paddy") || c.contains("rice") -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Blackgram (Urad)", "Greengram (Moong)", "Maize"),
                seasonTip = "Follow Kharif Paddy with a short-duration Rabi pulse using residual soil moisture.",
                soilBenefit = "Pulses fix 35–45 kg/ha natural nitrogen, cutting next-season Urea demand by ~20%."
            )
            c.contains("chilli") -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Maize", "Cotton", "Groundnut"),
                seasonTip = "Avoid planting Solanaceae (Tomato/Brinjal) back-to-back after Chilli.",
                soilBenefit = "Breaks wilt, thrips, and mite cycles while balancing deep phosphorus uptake."
            )
            c.contains("cotton") -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Redgram (Tur)", "Soybean", "Chilli"),
                seasonTip = "Rotate or intercrop Cotton with Redgram or short-duration pulses in black soils.",
                soilBenefit = "Disrupts pink bollworm overwintering and restores soil organic matter."
            )
            c.contains("turmeric") -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Maize", "Blackgram", "Sugarcane"),
                seasonTip = "Give heavy-feeder Turmeric fields a 1–2 season legume or cereal rest.",
                soilBenefit = "Suppresses rhizome rot pathogens and replenishes depleted potassium."
            )
            c.contains("tomato") -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Onion", "Groundnut", "Greengram"),
                seasonTip = "Switch from Tomato to bulb crops (Onion) or legumes for the next cycle.",
                soilBenefit = "Cuts leaf-curl virus and bacterial wilt carryover sharply."
            )
            c.contains("groundnut") || c.contains("blackgram") || c.contains("redgram") -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Paddy", "Maize", "Chilli"),
                seasonTip = "Capitalize on pulse-enriched soil by planting a high-value cereal or cash crop next.",
                soilBenefit = "Legume root nodules leave bio-available nitrogen ready for heavy feeders."
            )
            else -> CropRotationPlan(
                currentCrop = cropName,
                recommendedNext = listOf("Blackgram (Urad)", "Groundnut", "Maize"),
                seasonTip = "Alternate deep-rooted cash crops with shallow-rooted legumes each year.",
                soilBenefit = "Improves microbial diversity, moisture retention, and yield stability."
            )
        }
    }

    fun calculateFertilizerBags(
        crop: CommodityInfo,
        areaAcres: Double,
        soilReport: SoilReport?
    ): FertilizerPlan {
        val safeAcres = areaAcres.coerceAtLeast(0.1)
        val ha = safeAcres * 0.404686

        // Target optimal midpoint per ha from crop's reference SoilRange
        val targetN = (crop.soilRanges.nMin + crop.soilRanges.nMax) / 2.0
        val targetP = (crop.soilRanges.pMin + crop.soilRanges.pMax) / 2.0
        val targetK = (crop.soilRanges.kMin + crop.soilRanges.kMax) / 2.0

        // Standard baseline application when no soil card is saved (scaled conservatively)
        val curN = soilReport?.nitrogen ?: (targetN * 0.55)
        val curP = soilReport?.phosphorus ?: (targetP * 0.60)
        val curK = soilReport?.potassium ?: (targetK * 0.65)

        val nGapPerHa = (targetN - curN).coerceIn(25.0, 180.0)
        val pGapPerHa = (targetP - curP).coerceIn(10.0, 90.0)
        val kGapPerHa = (targetK - curK).coerceIn(10.0, 100.0)

        val totalN = nGapPerHa * ha
        val totalP = pGapPerHa * ha
        val totalK = kGapPerHa * ha

        // DAP supplies 46% P2O5 and 18% N; Urea supplies 46% N; MOP supplies 60% K2O
        val dapKg = totalP / 0.46
        val nFromDap = dapKg * 0.18
        val remainingN = (totalN - nFromDap).coerceAtLeast(0.0)
        val ureaKg = remainingN / 0.46
        val mopKg = totalK / 0.60

        val ureaBags = ureaKg / 45.0 // Govt neem-coated Urea bag is 45 kg
        val dapBags = dapKg / 50.0
        val mopBags = mopKg / 50.0

        // Indicative subsidized MRP in AP/Telangana (₹267 Urea 45kg, ₹1350 DAP 50kg, ₹1650 MOP 50kg)
        val estCost = (ureaBags * 267.0) + (dapBags * 1350.0) + (mopBags * 1650.0)

        val schedule = listOf(
            "Basal (At Sowing)" to "100% DAP (${"%.1f".format(dapBags)} bags) + 50% MOP (${"%.1f".format(mopBags * 0.5)} bags) + 33% Urea (${"%.1f".format(ureaBags * 0.33)} bags)",
            "Top-Dress 1 (25–30 DAS)" to "33% Urea (${"%.1f".format(ureaBags * 0.33)} bags) — apply on moist soil after weeding",
            "Top-Dress 2 (50–60 DAS)" to "34% Urea (${"%.1f".format(ureaBags * 0.34)} bags) + 50% MOP (${"%.1f".format(mopBags * 0.5)} bags) at flowering/panicle initiation"
        )

        return FertilizerPlan(
            areaAcres = safeAcres,
            areaHectares = ha,
            nDeficitKg = totalN,
            pDeficitKg = totalP,
            kDeficitKg = totalK,
            ureaBags50kg = ureaBags,
            dapBags50kg = dapBags,
            mopBags50kg = mopBags,
            estimatedCostRs = estCost,
            usedSoilCard = soilReport != null,
            splitSchedule = schedule
        )
    }

    fun evaluateSprayWindow(weather: DistrictWeather): SprayAdvisorResult {
        val reasons = mutableListOf<String>()
        var severity = 0 // 0=GO, 1=CAUTION, 2=HOLD

        if (weather.precipitationMm >= 1.5) {
            severity = 2
            reasons.add("Active rain (${"%.1f".format(weather.precipitationMm)} mm) will wash off foliar spray.")
        } else if (weather.precipitationMm >= 0.2) {
            severity = max(severity, 1)
            reasons.add("Light drizzle (${"%.1f".format(weather.precipitationMm)} mm) — wait for dry leaves.")
        }

        if (weather.windKmh >= 18.0) {
            severity = 2
            reasons.add("High wind (${"%.0f".format(weather.windKmh)} km/h) causes chemical drift & wasted dose.")
        } else if (weather.windKmh >= 12.0) {
            severity = max(severity, 1)
            reasons.add("Moderate breeze (${"%.0f".format(weather.windKmh)} km/h) — use coarse flat-fan nozzle.")
        }

        if (weather.tempC >= 37.0) {
            severity = max(severity, 1)
            reasons.add("Heat stress (${"%.1f".format(weather.tempC)}°C) risks leaf scorching during midday spray.")
        }

        if (reasons.isEmpty()) {
            reasons.add("Calm wind (${"%.0f".format(weather.windKmh)} km/h), dry canopy, and safe temperature (${"%.1f".format(weather.tempC)}°C).")
        }

        val verdict = when (severity) {
            0 -> "GO"
            1 -> "CAUTION"
            else -> "HOLD"
        }
        val headline = when (severity) {
            0 -> "Ideal window for foliar spray"
            1 -> "Spray only in early morning / late evening"
            else -> "Delay spraying until weather clears"
        }
        val bestWindow = when {
            weather.precipitationMm >= 1.0 -> "Re-check after 6 hrs of dry sunshine"
            weather.tempC >= 34.0 -> "5:30 AM – 8:00 AM or 4:45 PM – 6:15 PM"
            else -> "6:00 AM – 9:30 AM (calm breeze)"
        }

        val irrigationAdvice = when {
            weather.precipitationMm >= 8.0 -> "Skip irrigation today — natural rainfall covers topsoil moisture. Ensure field drainage."
            weather.tempC >= 35.0 && weather.humidityPct < 45 -> "High evaporation today. Prefer drip/furrow irrigation in the evening to reduce loss."
            weather.humidityPct >= 82 -> "High humidity slows drying. Water lightly at root zone only; avoid overhead sprinklers."
            else -> "Normal irrigation schedule. Check moisture 5–7 cm below soil surface before watering."
        }

        val (fungalRisk, fungalNote) = when {
            weather.humidityPct >= 80 && weather.tempC in 18.0..30.0 ->
                "HIGH" to "Warm & humid (${weather.humidityPct}% RH, ${"%.1f".format(weather.tempC)}°C) favors Blast, Blight & Downy Mildew. Scout lower leaves."
            weather.humidityPct >= 68 || weather.precipitationMm >= 1.0 ->
                "MODERATE" to "Elevated moisture can trigger leaf spot or powdery mildew in dense canopies."
            else ->
                "LOW" to "Dry conditions suppress most fungal spores; watch for sucking pests (thrips/mites) instead."
        }

        return SprayAdvisorResult(
            verdict = verdict,
            headline = headline,
            bestWindow = bestWindow,
            reasons = reasons,
            irrigationAdvice = irrigationAdvice,
            fungalRisk = fungalRisk,
            fungalNote = fungalNote
        )
    }

    val schemesDirectory: List<GovtSchemeInfo> = listOf(
        GovtSchemeInfo(
            id = "kcc_helpline",
            name = "Kisan Call Centre (24×7 Toll-Free)",
            scope = "CENTRAL",
            category = "Advisory",
            benefitSummary = "Speak directly with agricultural experts in Telugu or English for pest, seed, and scheme guidance.",
            helplineNumber = "18001801551"
        ),
        GovtSchemeInfo(
            id = "pm_kisan",
            name = "PM-KISAN Samman Nidhi",
            scope = "CENTRAL",
            category = "Income Support",
            benefitSummary = "₹6,000 per year transferred in 3 equal installments directly to eligible farmer bank accounts.",
            portalUrl = "https://pmkisan.gov.in"
        ),
        GovtSchemeInfo(
            id = "pmfby",
            name = "PMFBY Crop Insurance",
            scope = "CENTRAL",
            category = "Insurance",
            benefitSummary = "Capped farmer premium: 2% Kharif, 1.5% Rabi, 5% Horticultural crops against natural calamities.",
            portalUrl = "https://pmfby.gov.in"
        ),
        GovtSchemeInfo(
            id = "enam",
            name = "e-NAM National Agri Market",
            scope = "CENTRAL",
            category = "Trading",
            benefitSummary = "Online transparent bidding across linked AP & Telangana market yards for better price discovery.",
            portalUrl = "https://enam.gov.in"
        ),
        GovtSchemeInfo(
            id = "ap_karshak",
            name = "AP Rythu Bharosa / Karshak Portal",
            scope = "AP",
            category = "State Support",
            benefitSummary = "Official Andhra Pradesh agriculture portal for input subsidy, e-Crop booking, and RBK services.",
            portalUrl = "https://karshak.ap.gov.in"
        ),
        GovtSchemeInfo(
            id = "ap_agrimarket",
            name = "AP Marketing Dept (Daily Prices)",
            scope = "AP",
            category = "Mandi Rates",
            benefitSummary = "Official daily market yard arrivals and rates published by Andhra Pradesh Agricultural Marketing.",
            portalUrl = "https://marketing.ap.gov.in"
        ),
        GovtSchemeInfo(
            id = "tg_rythu_bandhu",
            name = "Telangana Rythu Bandhu / Rythu Bharosa",
            scope = "TG",
            category = "Investment Support",
            benefitSummary = "Per-acre seasonal investment assistance for Kharif and Yasangi (Rabi) cultivation in Telangana.",
            portalUrl = "https://rythubandhu.telangana.gov.in"
        ),
        GovtSchemeInfo(
            id = "tg_agri",
            name = "Telangana Department of Agriculture",
            scope = "TG",
            category = "State Support",
            benefitSummary = "Soil health, Rythu Bima insurance status, seed distribution, and district advisory bulletins.",
            portalUrl = "https://agri.telangana.gov.in"
        )
    )
}

object MandiUnitConverter {
    // 1 Acre = 40 Guntas = 100 Cents = 0.404686 Hectares = 4840 Sq. Yards
    fun acresFromUnit(value: Double, unit: String): Double = when (unit) {
        "Acres" -> value
        "Hectares" -> value / 0.404686
        "Guntas" -> value / 40.0
        "Cents" -> value / 100.0
        "Sq. Yards" -> value / 4840.0
        else -> value
    }

    fun convertLand(value: Double, fromUnit: String): Map<String, Double> {
        val ac = acresFromUnit(value.coerceAtLeast(0.0), fromUnit)
        return linkedMapOf(
            "Acres" to ac,
            "Hectares" to ac * 0.404686,
            "Guntas (TG/AP)" to ac * 40.0,
            "Cents (AP)" to ac * 100.0,
            "Sq. Yards" to ac * 4840.0
        )
    }

    fun kgFromUnit(value: Double, unit: String): Double = when (unit) {
        "Quintals" -> value * 100.0
        "Kg" -> value
        "Tonnes" -> value * 1000.0
        "50kg Bags" -> value * 50.0
        "40kg Bags (Chilli)" -> value * 40.0
        else -> value
    }

    fun convertWeight(value: Double, fromUnit: String): Map<String, Double> {
        val kg = kgFromUnit(value.coerceAtLeast(0.0), fromUnit)
        return linkedMapOf(
            "Quintals (q)" to kg / 100.0,
            "Kilograms (kg)" to kg,
            "Metric Tonnes" to kg / 1000.0,
            "50 kg Bags" to kg / 50.0,
            "40 kg Chilli Bags" to kg / 40.0
        )
    }

    fun convertPriceFromQuintal(pricePerQ: Double): Map<String, Double> {
        val p = pricePerQ.coerceAtLeast(0.0)
        return linkedMapOf(
            "₹ / Quintal" to p,
            "₹ / Kilogram" to p / 100.0,
            "₹ / Metric Tonne" to p * 10.0,
            "₹ / 50 kg Bag" to p * 0.5,
            "₹ / 40 kg Bag" to p * 0.4
        )
    }
}
