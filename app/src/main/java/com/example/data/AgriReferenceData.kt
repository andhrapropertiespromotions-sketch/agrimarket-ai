package com.example.data

import kotlin.math.sin

data class ApDistrict(
    val name: String,
    val teluguName: String,
    val latitude: Double,
    val longitude: Double,
    val primaryMarket: String
)

data class CommodityInfo(
    val name: String,
    val teluguName: String,
    val baseModalPrice: Double,
    val baseArrivalsTonnes: Double,
    val volatilityPct: Double,
    val seasonalPeakMonth: Int,
    val harvestSign: String,
    val harvestSignTe: String,
    val preservationAdvice: String,
    val preservationAdviceTe: String,
    val soilRanges: SoilRange,
    val defaultSeason: String,
    val sumInsuredPerHa: Double
)

data class SoilRange(
    val nMin: Double, val nMax: Double,
    val pMin: Double, val pMax: Double,
    val kMin: Double, val kMax: Double,
    val phMin: Double, val phMax: Double,
    val ecMax: Double,
    val moistureMin: Double, val moistureMax: Double
)

data class PriceSeriesPoint(
    val date: String,
    val district: String,
    val market: String,
    val crop: String,
    val minPrice: Double,
    val maxPrice: Double,
    val modalPrice: Double,
    val arrivalsTonnes: Double,
    val rainfallMm: Double,
    val tempC: Double,
    val source: String
)

data class StorageFacilityInfo(
    val name: String,
    val district: String,
    val type: String,
    val note: String
)

object AgriReferenceData {
    val districts: List<ApDistrict> = listOf(
        ApDistrict("Guntur", "గుంటూరు", 16.3067, 80.4365, "Guntur Mirchi Yard"),
        ApDistrict("Krishna", "కృష్ణా", 16.5062, 80.6480, "Vijayawada Gollapudi"),
        ApDistrict("Kurnool", "కర్నూలు", 15.8281, 78.0373, "Kurnool Mandi Yard"),
        ApDistrict("Anantapur", "అనంతపురం", 14.6819, 77.6006, "Anantapur Market"),
        ApDistrict("Annamayya", "అన్నమయ్య", 13.9498, 78.5062, "Madanapalle Tomato Yard"),
        ApDistrict("East Godavari", "తూర్పు గోదావరి", 17.0005, 81.8040, "Rajahmundry Mandi"),
        ApDistrict("Nellore", "నెల్లూరు", 14.4426, 79.9865, "Nellore Grain Market"),
        ApDistrict("Visakhapatnam", "విశాఖపట్నం", 17.6868, 83.2185, "Anakapalle Jaggery & Yard")
    )

    val commodities: List<CommodityInfo> = listOf(
        CommodityInfo(
            name = "Tomato",
            teluguName = "టమోటా",
            baseModalPrice = 2250.0,
            baseArrivalsTonnes = 115.0,
            volatilityPct = 0.14,
            seasonalPeakMonth = 6,
            harvestSign = "Mature green to breaker stage for distant transport; firm red for local sales.",
            harvestSignTe = "దూరపు రవాణాకు పచ్చి నుండి పండు దశలో కోయాలి; స్థానిక విక్రయానికి ఎర్రబడిన కాయలు.",
            preservationAdvice = "Store in ventilated crates in shade at 12–15 °C (mature green); process surplus into puree.",
            preservationAdviceTe = "నీడలో 12–15 °C వద్ద వెంటిలేటెడ్ క్రేట్లలో నిల్వ చేయాలి; మిగులు పంటను ప్యూరీగా మార్చవచ్చు.",
            soilRanges = SoilRange(220.0, 350.0, 20.0, 45.0, 180.0, 300.0, 6.0, 7.0, 1.5, 50.0, 70.0),
            defaultSeason = "HORTICULTURAL",
            sumInsuredPerHa = 85000.0
        ),
        CommodityInfo(
            name = "Onion",
            teluguName = "ఉల్లిపాయ",
            baseModalPrice = 2850.0,
            baseArrivalsTonnes = 140.0,
            volatilityPct = 0.11,
            seasonalPeakMonth = 10,
            harvestSign = "Neck fall in 50–70% of bulbs and outer scales turning papery.",
            harvestSignTe = "50–70% గడ్డలలో మెడలు వంగి బయటి పొరలు ఎండినప్పుడు కోయాలి.",
            preservationAdvice = "Cure in shade for 10–14 days with good airflow; use raised ventilated onion chawl structures.",
            preservationAdviceTe = "గాలి తగిలే నీడలో 10–14 రోజులు ఆరబెట్టి, ఎత్తుగా ఉన్న వెంటిలేటెడ్ స్టోరేజ్‌లో ఉంచాలి.",
            soilRanges = SoilRange(200.0, 320.0, 18.0, 40.0, 160.0, 280.0, 6.0, 7.2, 1.4, 45.0, 65.0),
            defaultSeason = "HORTICULTURAL",
            sumInsuredPerHa = 75000.0
        ),
        CommodityInfo(
            name = "Dry Chilli",
            teluguName = "ఎండు మిర్చి",
            baseModalPrice = 16800.0,
            baseArrivalsTonnes = 68.0,
            volatilityPct = 0.08,
            seasonalPeakMonth = 3,
            harvestSign = "Fully red ripe pods ready for sun/solar drying down to ~10% moisture.",
            harvestSignTe = "పూర్తిగా ఎర్రబడిన కాయలను కోసి ~10% తేమ వరకు ఆరబెట్టాలి.",
            preservationAdvice = "Dry to ~10% moisture, keep off damp floors, and prefer cold storage for multi-month holding.",
            preservationAdviceTe = "~10% తేమకు ఆరబెట్టి తడి నేలలకు దూరంగా, దీర్ఘకాల నిల్వకు కోల్డ్ స్టోరేజ్ వాడాలి.",
            soilRanges = SoilRange(240.0, 380.0, 22.0, 50.0, 200.0, 320.0, 6.0, 7.5, 1.6, 45.0, 65.0),
            defaultSeason = "HORTICULTURAL",
            sumInsuredPerHa = 110000.0
        ),
        CommodityInfo(
            name = "Paddy",
            teluguName = "వరి",
            baseModalPrice = 2340.0,
            baseArrivalsTonnes = 290.0,
            volatilityPct = 0.04,
            seasonalPeakMonth = 12,
            harvestSign = "Most grains turn golden straw-coloured (~80–85% maturity).",
            harvestSignTe = "ధాన్యం గింజలు 80–85% బంగారు గడ్డి రంగులోకి మారినప్పుడు కోయాలి.",
            preservationAdvice = "Dry grain to 12–14% moisture; store in clean, raised, moisture-proof godowns or hermetic bags.",
            preservationAdviceTe = "ధాన్యాన్ని 12–14% తేమ వరకు ఆరబెట్టి పొడి గోడౌన్లు లేదా హెర్మెటిక్ సంచుల్లో నిల్వ చేయాలి.",
            soilRanges = SoilRange(240.0, 400.0, 18.0, 42.0, 170.0, 290.0, 5.5, 7.0, 2.0, 60.0, 85.0),
            defaultSeason = "KHARIF",
            sumInsuredPerHa = 60000.0
        ),
        CommodityInfo(
            name = "Maize",
            teluguName = "మొక్కజొన్న",
            baseModalPrice = 2190.0,
            baseArrivalsTonnes = 175.0,
            volatilityPct = 0.05,
            seasonalPeakMonth = 4,
            harvestSign = "Dry papery husk and hard glazed kernels with black layer at base.",
            harvestSignTe = "పొట్టు పూర్తిగా ఎండి గింజ గట్టిపడినప్పుడు కోయాలి.",
            preservationAdvice = "Dry to ~12% moisture to prevent aflatoxins; control insects with hermetic storage bags.",
            preservationAdviceTe = "~12% తేమ వరకు ఆరబెట్టి పురుగుల నివారణకు హెర్మెటిక్ సంచులను ఉపయోగించాలి.",
            soilRanges = SoilRange(220.0, 360.0, 20.0, 45.0, 160.0, 280.0, 5.8, 7.2, 1.8, 45.0, 65.0),
            defaultSeason = "RABI",
            sumInsuredPerHa = 48000.0
        )
    )

    val storageTypesGuide: List<StorageFacilityInfo> = listOf(
        StorageFacilityInfo(
            name = "APSWC State Warehouses",
            district = "All AP Districts",
            type = "Dry Godown (Grain / Chilli)",
            note = "Verify live capacity & warehouse receipts directly with the local depot office."
        ),
        StorageFacilityInfo(
            name = "WDRA Registered Warehouses",
            district = "Guntur, Kurnool, Nellore, Krishna",
            type = "Negotiable Receipt Storage",
            note = "Supports pledge finance (e-NWR) while waiting for better market prices."
        ),
        StorageFacilityInfo(
            name = "Horticulture Cold Storages",
            district = "Guntur, Annamayya, Anantapur",
            type = "Temperature-Controlled",
            note = "Recommended for dry chilli color retention and short-term tomato cooling."
        ),
        StorageFacilityInfo(
            name = "Solar Cold Rooms / Hermetic Bags",
            district = "FPO / Village Level",
            type = "Decentralized Low-Cost",
            note = "Reduces post-harvest spoilage for perishables and insect damage in maize/paddy."
        )
    )

    fun commodityByName(name: String): CommodityInfo =
        commodities.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: commodities.first()

    fun districtByName(name: String): ApDistrict =
        districts.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: districts.first()

    /**
     * Generates a transparent 45-day REFERENCE baseline series (explicitly labeled REFERENCE_BASELINE)
     * so analytics, supply-demand, and walk-forward forecast benchmarking are immediately usable even
     * before a user uploads official AGMARKNET CSV observations.
     * User-logged Firestore observations override or append to matching dates.
     */
    fun buildReferenceSeries(
        crop: CommodityInfo,
        district: ApDistrict,
        userObservations: List<MarketObservation> = emptyList()
    ): List<PriceSeriesPoint> {
        val districtFactor = when (district.name) {
            "Guntur" -> 1.04
            "Krishna" -> 1.02
            "Kurnool" -> 0.96
            "Anantapur" -> 0.94
            "Annamayya" -> 1.07
            "East Godavari" -> 0.98
            "Nellore" -> 1.01
            else -> 1.03
        }
        val cropSeed = crop.name.hashCode() and 0xFF
        val distSeed = district.name.hashCode() and 0xFF
        val basePrice = crop.baseModalPrice * districtFactor
        val baseArrivals = crop.baseArrivalsTonnes * (0.85 + (distSeed % 30) / 100.0)

        val todayEpochDay = System.currentTimeMillis() / 86_400_000L
        val generated = (44 downTo 0).map { daysAgo ->
            val dayIndex = 44 - daysAgo
            val epochDay = todayEpochDay - daysAgo
            val isoDate = formatEpochDay(epochDay)
            val wave1 = sin((dayIndex + (cropSeed % 7)) * 0.24)
            val wave2 = sin((dayIndex + (distSeed % 11)) * 0.62) * 0.45
            val drift = (dayIndex - 22) * 0.0022
            val shock = if (daysAgo == 4 && crop.name == "Tomato") 0.26
            else if (daysAgo == 11 && crop.name == "Onion") -0.19
            else 0.0

            val modal = (basePrice * (1.0 + drift + (wave1 + wave2) * crop.volatilityPct * 0.55 + shock))
                .coerceAtLeast(300.0)
            val spread = modal * (0.08 + crop.volatilityPct * 0.35)
            val arrivals = (baseArrivals * (1.0 - wave1 * 0.28 + if (shock < 0) 0.42 else if (shock > 0) -0.35 else 0.0))
                .coerceAtLeast(12.0)
            val rain = ((sin((dayIndex + distSeed) * 0.45) + 0.35).coerceAtLeast(0.0) * 14.0)
            val temp = 26.5 + sin(dayIndex * 0.2) * 3.8 + (distSeed % 3) * 0.6

            PriceSeriesPoint(
                date = isoDate,
                district = district.name,
                market = district.primaryMarket,
                crop = crop.name,
                minPrice = (modal - spread).coerceAtLeast(100.0),
                maxPrice = modal + spread,
                modalPrice = modal,
                arrivalsTonnes = arrivals,
                rainfallMm = rain,
                tempC = temp,
                source = "REFERENCE_BASELINE"
            )
        }.toMutableList()

        // Merge user-entered Firestore observations (tagged with their real provenance!)
        val matchingUser = userObservations.filter {
            it.crop.equals(crop.name, ignoreCase = true) &&
                it.district.equals(district.name, ignoreCase = true)
        }
        matchingUser.forEach { obs ->
            val point = PriceSeriesPoint(
                date = obs.observationDate,
                district = obs.district,
                market = obs.market,
                crop = obs.crop,
                minPrice = obs.minPrice,
                maxPrice = obs.maxPrice,
                modalPrice = obs.modalPrice,
                arrivalsTonnes = obs.arrivalsTonnes,
                rainfallMm = 0.0,
                tempC = 28.0,
                source = obs.sourceType
            )
            val existingIdx = generated.indexOfFirst { it.date == obs.observationDate }
            if (existingIdx >= 0) {
                generated[existingIdx] = point
            } else {
                generated.add(point)
            }
        }
        return generated.sortedBy { it.date }
    }

    fun formatEpochDay(epochDay: Long): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = epochDay * 86_400_000L
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(y, m, d)
    }

    fun todayIso(): String = formatEpochDay(System.currentTimeMillis() / 86_400_000L)
}
