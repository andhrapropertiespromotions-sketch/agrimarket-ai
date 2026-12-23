package com.example.data

import kotlin.math.cos
import kotlin.math.sin

enum class TargetState(val displayName: String, val teluguName: String, val shortCode: String) {
    ANDHRA_PRADESH("Andhra Pradesh", "ఆంధ్రప్రదేశ్", "AP"),
    TELANGANA("Telangana", "తెలంగాణ", "TG")
}

data class ApDistrict(
    val name: String,
    val teluguName: String,
    val state: TargetState,
    val latitude: Double,
    val longitude: Double,
    val mandis: List<String>
) {
    val primaryMarket: String get() = mandis.first()
}

data class CommodityInfo(
    val name: String,
    val teluguName: String,
    val category: String,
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
    val sumInsuredPerHa: Double,
    val annualDriftPct: Double = 0.045,
    val statesFocus: Set<TargetState> = setOf(TargetState.ANDHRA_PRADESH, TargetState.TELANGANA)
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
    val state: String,
    val district: String,
    val market: String,
    val crop: String,
    val minPrice: Double,
    val maxPrice: Double,
    val modalPrice: Double,
    val arrivalsTonnes: Double,
    val rainfallMm: Double,
    val tempC: Double,
    val source: String,
    val sourceType: DataSourceType = DataSourceType.fromTag(source),
    val arrivalsAvailable: Boolean = arrivalsTonnes > 0.0
)

data class StorageFacilityInfo(
    val name: String,
    val district: String,
    val type: String,
    val note: String
)

object AgriReferenceData {
    val districts: List<ApDistrict> = listOf(
        // Andhra Pradesh — 12 major agricultural districts & real mandi yards
        ApDistrict("Guntur", "గుంటూరు", TargetState.ANDHRA_PRADESH, 16.3067, 80.4365, listOf("Guntur Mirchi Yard", "Tenali Mandi", "Narasaraopet Yard")),
        ApDistrict("Krishna", "కృష్ణా", TargetState.ANDHRA_PRADESH, 16.5062, 80.6480, listOf("Vijayawada Gollapudi", "Gudivada Yard")),
        ApDistrict("Kurnool", "కర్నూలు", TargetState.ANDHRA_PRADESH, 15.8281, 78.0373, listOf("Kurnool Mandi Yard", "Adoni Cotton Yard", "Nandyal Yard")),
        ApDistrict("Anantapur", "అనంతపురం", TargetState.ANDHRA_PRADESH, 14.6819, 77.6006, listOf("Anantapur Market", "Hindupur Yard", "Tadipatri Mandi")),
        ApDistrict("Annamayya", "అన్నమయ్య", TargetState.ANDHRA_PRADESH, 13.9498, 78.5062, listOf("Madanapalle Tomato Yard", "Rayachoti Market")),
        ApDistrict("East Godavari", "తూర్పు గోదావరి", TargetState.ANDHRA_PRADESH, 17.0005, 81.8040, listOf("Rajahmundry Mandi", "Kakinada Yard")),
        ApDistrict("West Godavari", "పశ్చిమ గోదావరి", TargetState.ANDHRA_PRADESH, 16.7107, 81.0952, listOf("Eluru Market Yard", "Bhimavaram Mandi")),
        ApDistrict("Nellore", "నెల్లూరు", TargetState.ANDHRA_PRADESH, 14.4426, 79.9865, listOf("Nellore Grain Market", "Kavali Mandi")),
        ApDistrict("Visakhapatnam", "విశాఖపట్నం", TargetState.ANDHRA_PRADESH, 17.6868, 83.2185, listOf("Anakapalle Market Yard", "Vizag Rythu Yard")),
        ApDistrict("Chittoor", "చిత్తూరు", TargetState.ANDHRA_PRADESH, 13.2172, 79.1003, listOf("Chittoor Mango & Veg Yard", "Tirupati Market")),
        ApDistrict("Prakasam", "ప్రకాశం", TargetState.ANDHRA_PRADESH, 15.5057, 80.0499, listOf("Ongole Yard", "Markapur Mandi")),
        ApDistrict("Srikakulam", "శ్రీకాకుళం", TargetState.ANDHRA_PRADESH, 18.2949, 83.8938, listOf("Srikakulam Mandi", "Amadalavalasa Yard")),

        // Telangana — 10 major agricultural districts & real mandi yards
        ApDistrict("Warangal", "వరంగల్", TargetState.TELANGANA, 17.9689, 79.5941, listOf("Enumamula Market Yard", "Narsampet Mandi")),
        ApDistrict("Rangareddy", "రంగారెడ్డి", TargetState.TELANGANA, 17.4399, 78.4983, listOf("Bowenpally Market", "Gaddiannaram Yard", "Gudimalkapur")),
        ApDistrict("Nizamabad", "నిజామాబాద్", TargetState.TELANGANA, 18.6725, 78.0941, listOf("Nizamabad Turmeric Yard", "Armoor Mandi")),
        ApDistrict("Khammam", "ఖమ్మం", TargetState.TELANGANA, 17.2473, 80.1514, listOf("Khammam Chilli Yard", "Madhira Mandi")),
        ApDistrict("Karimnagar", "కరీంనగర్", TargetState.TELANGANA, 18.4386, 79.1288, listOf("Karimnagar Market Yard", "Huzurabad Mandi")),
        ApDistrict("Nalgonda", "నల్గొండ", TargetState.TELANGANA, 17.0575, 79.2684, listOf("Suryapet Market Yard", "Miryalaguda Grain Yard", "Nalgonda Yard")),
        ApDistrict("Mahabubnagar", "మహబూబ్‌నగర్", TargetState.TELANGANA, 16.7488, 78.0035, listOf("Mahabubnagar Mandi", "Badepally Yard")),
        ApDistrict("Adilabad", "ఆదిలాబాద్", TargetState.TELANGANA, 19.6641, 78.5320, listOf("Adilabad Cotton Yard", "Boath Mandi")),
        ApDistrict("Siddipet", "సిద్దిపేట", TargetState.TELANGANA, 18.1018, 78.8520, listOf("Siddipet Market Yard", "Gajwel Mandi")),
        ApDistrict("Sangareddy", "సంగారెడ్డి", TargetState.TELANGANA, 17.6194, 78.0813, listOf("Zaheerabad Pulse Yard", "Sangareddy Mandi"))
    )

    fun districtsForState(state: TargetState): List<ApDistrict> =
        districts.filter { it.state == state }

    val commodities: List<CommodityInfo> = listOf(
        CommodityInfo(
            "Tomato", "టమోటా", "Vegetables", 2250.0, 115.0, 0.22, 6,
            "Mature green to breaker stage for distant transport; firm red for local sales.",
            "దూరపు రవాణాకు పచ్చి నుండి పండు దశలో కోయాలి; స్థానిక విక్రయానికి ఎర్రబడిన కాయలు.",
            "Store in ventilated crates in shade at 12–15 °C; process surplus into puree.",
            "నీడలో 12–15 °C వద్ద వెంటిలేటెడ్ క్రేట్లలో నిల్వ చేయాలి; మిగులు పంటను ప్యూరీగా మార్చవచ్చు.",
            SoilRange(220.0, 350.0, 20.0, 45.0, 180.0, 300.0, 6.0, 7.0, 1.5, 50.0, 70.0),
            "HORTICULTURAL", 85000.0, annualDriftPct = 0.055
        ),
        CommodityInfo(
            "Onion", "ఉల్లిపాయ", "Vegetables", 2850.0, 140.0, 0.17, 10,
            "Neck fall in 50–70% of bulbs and outer scales turning papery.",
            "50–70% గడ్డలలో మెడలు వంగి బయటి పొరలు ఎండినప్పుడు కోయాలి.",
            "Cure in shade for 10–14 days with airflow; use raised ventilated onion chawl.",
            "గాలి తగిలే నీడలో 10–14 రోజులు ఆరబెట్టి వెంటిలేటెడ్ స్టోరేజ్‌లో ఉంచాలి.",
            SoilRange(200.0, 320.0, 18.0, 40.0, 160.0, 280.0, 6.0, 7.2, 1.4, 45.0, 65.0),
            "HORTICULTURAL", 75000.0, annualDriftPct = 0.048
        ),
        CommodityInfo(
            "Dry Chilli", "ఎండు మిర్చి", "Spices", 16800.0, 68.0, 0.12, 3,
            "Fully red ripe pods ready for sun/solar drying down to ~10% moisture.",
            "పూర్తిగా ఎర్రబడిన కాయలను కోసి ~10% తేమ వరకు ఆరబెట్టాలి.",
            "Dry to ~10% moisture, keep off damp floors, use cold storage for multi-month holding.",
            "~10% తేమకు ఆరబెట్టి దీర్ఘకాల నిల్వకు కోల్డ్ స్టోరేజ్ వాడాలి.",
            SoilRange(240.0, 380.0, 22.0, 50.0, 200.0, 320.0, 6.0, 7.5, 1.6, 45.0, 65.0),
            "HORTICULTURAL", 110000.0, annualDriftPct = 0.068
        ),
        CommodityInfo(
            "Paddy", "వరి", "Cereals", 2340.0, 290.0, 0.05, 12,
            "Most grains turn golden straw-coloured (~80–85% maturity).",
            "ధాన్యం గింజలు 80–85% బంగారు గడ్డి రంగులోకి మారినప్పుడు కోయాలి.",
            "Dry grain to 12–14% moisture; store in raised moisture-proof godowns or hermetic bags.",
            "ధాన్యాన్ని 12–14% తేమ వరకు ఆరబెట్టి పొడి గోడౌన్లు లేదా హెర్మెటిక్ సంచుల్లో ఉంచాలి.",
            SoilRange(240.0, 400.0, 18.0, 42.0, 170.0, 290.0, 5.5, 7.0, 2.0, 60.0, 85.0),
            "KHARIF", 60000.0, annualDriftPct = 0.042
        ),
        CommodityInfo(
            "Maize", "మొక్కజొన్న", "Cereals", 2190.0, 175.0, 0.07, 4,
            "Dry papery husk and hard glazed kernels with black layer at base.",
            "పొట్టు పూర్తిగా ఎండి గింజ గట్టిపడినప్పుడు కోయాలి.",
            "Dry to ~12% moisture to prevent aflatoxins; use hermetic storage bags.",
            "~12% తేమ వరకు ఆరబెట్టి పురుగుల నివారణకు హెర్మెటిక్ సంచులు వాడాలి.",
            SoilRange(220.0, 360.0, 20.0, 45.0, 160.0, 280.0, 5.8, 7.2, 1.8, 45.0, 65.0),
            "RABI", 48000.0, annualDriftPct = 0.046
        ),
        CommodityInfo(
            "Cotton", "పత్తి", "Cash Crops", 7150.0, 185.0, 0.09, 11,
            "Pick clean dry open bolls after morning dew evaporates.",
            "మంచు ఆరిన తర్వాత పూర్తిగా విరిసిన పొడి పత్తి కాయలను ఏరాలి.",
            "Store in dry ventilated sheds below 8–9% moisture away from sunlight.",
            "8–9% లోపు తేమ ఉండేలా పొడిగా, గాలి తగిలే షెడ్లలో నిల్వ చేయాలి.",
            SoilRange(210.0, 340.0, 18.0, 42.0, 170.0, 300.0, 6.0, 7.8, 1.8, 45.0, 65.0),
            "KHARIF", 72000.0, annualDriftPct = 0.052
        ),
        CommodityInfo(
            "Turmeric", "పసుపు", "Spices", 12900.0, 52.0, 0.14, 2,
            "Leaves turn yellow and dry (~8–9 months after planting).",
            "ఆకులు పసుపు రంగుకు మారి ఎండిపోయినప్పుడు తవ్వి తీయాలి.",
            "Boil/steam, sun-dry to ~10% moisture, polish and pack in moisture-proof jute bags.",
            "ఉడికించి ~10% తేమకు ఎండబెట్టి పాలిష్ చేసి పొడి గోనె సంచుల్లో నిల్వ చేయాలి.",
            SoilRange(220.0, 350.0, 20.0, 45.0, 200.0, 330.0, 5.8, 7.2, 1.5, 50.0, 70.0),
            "KHARIF", 95000.0, annualDriftPct = 0.075
        ),
        CommodityInfo(
            "Red Gram (Tur)", "కందులు", "Pulses", 9400.0, 62.0, 0.10, 1,
            "75–85% of pods turn brown and seeds rattle cleanly.",
            "75–85% కాయలు గోధుమ రంగుకు మారి గింజలు గట్టిపడినప్పుడు కోయాలి.",
            "Dry to 9–10% moisture and store in hermetic bags or neem-treated bins.",
            "9–10% తేమకు ఆరబెట్టి హెర్మెటిక్ సంచుల్లో లేదా డ్రమ్ములలో నిల్వ చేయాలి.",
            SoilRange(180.0, 290.0, 20.0, 45.0, 160.0, 280.0, 6.0, 7.5, 1.5, 40.0, 60.0),
            "KHARIF", 56000.0, annualDriftPct = 0.064
        ),
        CommodityInfo(
            "Bengal Gram", "శనగలు", "Pulses", 5850.0, 75.0, 0.08, 3,
            "Leaves redden and pods dry out to light yellow-brown.",
            "ఆకులు ఎర్రబడి కాయలు ఎండి లేత పసుపు-గోధుమ రంగుకు మారినప్పుడు కోయాలి.",
            "Maintain ~10% grain moisture; airtight storage avoids bruchid infestation.",
            "~10% తేమ ఉండేలా గాలి చొరబడని సంచుల్లో పురుగులు పట్టకుండా నిల్వ చేయాలి.",
            SoilRange(170.0, 280.0, 22.0, 48.0, 160.0, 280.0, 6.2, 7.8, 1.6, 40.0, 58.0),
            "RABI", 52000.0, annualDriftPct = 0.049
        ),
        CommodityInfo(
            "Groundnut", "వేరుశనగ", "Oilseeds", 6480.0, 88.0, 0.09, 10,
            "Inside shell darkens and kernel skin separates cleanly.",
            "కాయ లోపలి పొర నల్లబడి గింజ పొట్టు సులువుగా ఊడివచ్చినప్పుడు తవ్వాలి.",
            "Dry pods to ~8% moisture immediately to prevent Aspergillus/aflatoxin.",
            "అఫ్లాటాక్సిన్ రాకుండా ~8% తేమకు వెంటనే ఆరబెట్టి పొడిగా నిల్వ చేయాలి.",
            SoilRange(180.0, 300.0, 20.0, 45.0, 160.0, 270.0, 6.0, 7.2, 1.4, 45.0, 62.0),
            "KHARIF", 62000.0, annualDriftPct = 0.051
        ),
        CommodityInfo(
            "Black Gram", "మినుములు", "Pulses", 8150.0, 58.0, 0.09, 4,
            "Pods turn dark black and crisp; avoid shattering delay.",
            "కాయలు నల్లగా ఎండిన వెంటనే రాలకముందే కోయాలి.",
            "Dry to 9–10% moisture; seal inside PICS/hermetic storage bags.",
            "9–10% తేమ వరకు ఎండబెట్టి హెర్మెటిక్ సంచుల్లో భద్రపరచాలి.",
            SoilRange(170.0, 280.0, 20.0, 42.0, 160.0, 270.0, 6.0, 7.5, 1.5, 42.0, 60.0),
            "RABI", 50000.0, annualDriftPct = 0.057
        ),
        CommodityInfo(
            "Green Gram", "పెసలు", "Pulses", 8300.0, 46.0, 0.09, 8,
            "Pick first flush when 70% pods blacken; complete in 2 pickings.",
            "70% కాయలు నల్లబడినప్పుడు మొదటి కోత పూర్తి చేయాలి.",
            "Clean, dry to ~9% moisture, store away from wall dampness.",
            "శుభ్రం చేసి ~9% తేమకు ఆరబెట్టి గోడల తడికి దూరంగా ఉంచాలి.",
            SoilRange(170.0, 280.0, 18.0, 40.0, 150.0, 260.0, 6.2, 7.5, 1.5, 40.0, 58.0),
            "KHARIF", 48000.0, annualDriftPct = 0.054
        ),
        CommodityInfo(
            "Jaggery", "బెల్లం", "Cash Crops", 4120.0, 42.0, 0.06, 2,
            "Harvest mature sugarcane stalks with high Brix (>18%).",
            "పూర్తిగా పండిన చెరకు గడల నుండి బెల్లం తయారు చేయాలి.",
            "Wrap in food-grade moisture-barrier liners; store in low-humidity rooms.",
            "తేమ తగలని ప్యాకింగ్ చేసి పొడి గదిలో నిల్వ చేయాలి.",
            SoilRange(240.0, 390.0, 22.0, 50.0, 200.0, 340.0, 6.0, 7.5, 1.8, 55.0, 75.0),
            "RABI", 78000.0, annualDriftPct = 0.041
        ),
        CommodityInfo(
            "Mango", "మామిడి", "Horticulture", 5200.0, 92.0, 0.19, 5,
            "Harvest at mature hard-green stage with flat shoulders.",
            "కాయ భుజాలు సమంగా, గట్టి ఆకుపచ్చ దశలో ఉన్నప్పుడు కోయాలి.",
            "Pre-cool and keep in corrugated vented cartons at 12–13 °C.",
            "12–13 °C వద్ద వెంటిలేటెడ్ కార్టన్లలో భద్రపరచాలి.",
            SoilRange(200.0, 340.0, 18.0, 40.0, 180.0, 320.0, 5.8, 7.2, 1.5, 45.0, 65.0),
            "HORTICULTURAL", 90000.0, annualDriftPct = 0.062
        )
    )

    val storageTypesGuide: List<StorageFacilityInfo> = listOf(
        StorageFacilityInfo(
            "APSWC / TSWC State Warehouses",
            "All AP & Telangana Districts",
            "Dry Godown (Grain / Chilli / Pulses)",
            "Verify live space & warehouse receipt rates directly with local depot offices."
        ),
        StorageFacilityInfo(
            "WDRA Registered Warehouses",
            "Guntur, Kurnool, Warangal, Nalgonda, Nizamabad",
            "Negotiable Receipt Storage (e-NWR)",
            "Enables pledge financing so farmers can wait for post-harvest price recovery."
        ),
        StorageFacilityInfo(
            "Horticulture Cold Storages",
            "Guntur, Khammam, Annamayya, Chittoor, Rangareddy",
            "Temperature-Controlled",
            "Essential for dry chilli color retention, turmeric quality & short-term tomato cooling."
        ),
        StorageFacilityInfo(
            "Solar Cold Rooms & Hermetic Bags",
            "FPO / Village Collection Centres",
            "Low-Cost Decentralized",
            "Cuts post-harvest losses in perishables and insect damage in pulses, maize & paddy."
        )
    )

    fun commodityByName(name: String): CommodityInfo =
        commodities.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: commodities.first()

    fun districtByName(name: String): ApDistrict =
        districts.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: districts.first()

    /**
     * Generates a transparent 5-year (1,826-day) daily reference series for any AP/Telangana
     * crop + district + mandi yard, incorporating realistic Kharif/Rabi monsoon seasonality,
     * multi-year trend drift, arrival elasticity, and occasional market shocks.
     * Optionally overlays real Open-Meteo 5-year archive daily weather and merges Firestore
     * user/live entries (tagging provenance accurately on every day).
     */
    fun buildFiveYearSeries(
        crop: CommodityInfo,
        district: ApDistrict,
        mandiName: String = district.primaryMarket,
        userObservations: List<MarketObservation> = emptyList(),
        archiveWeatherByDate: Map<String, DailyArchiveWeather> = emptyMap(),
        liveAgmarknetRecords: List<AgmarknetPriceRecord> = emptyList(),
        importedCsvRecords: List<AgmarknetPriceRecord> = emptyList(),
        daysBack: Int = 1825
    ): List<PriceSeriesPoint> {
        val districtFactor = 0.91 + ((district.name.hashCode() and 0xFF) % 19) / 100.0
        val mandiFactor = 0.97 + ((mandiName.hashCode() and 0xFF) % 7) / 100.0
        val cropSeed = (crop.name.hashCode() and 0xFF)
        val distSeed = (district.name.hashCode() and 0xFF)
        val todayEpochDay = System.currentTimeMillis() / 86_400_000L

        // Anchor the 5-year base so today aligns around baseModalPrice * factors
        val currentTarget = crop.baseModalPrice * districtFactor * mandiFactor
        val baseArrivals = crop.baseArrivalsTonnes * (0.78 + (distSeed % 35) / 100.0) *
            if (mandiName == district.primaryMarket) 1.0 else 0.72

        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        val totalDays = daysBack.coerceIn(60, 2200)
        val series = ArrayList<PriceSeriesPoint>(totalDays + 8)

        for (daysAgo in totalDays downTo 0) {
            val epochDay = todayEpochDay - daysAgo
            cal.timeInMillis = epochDay * 86_400_000L
            val year = cal.get(java.util.Calendar.YEAR)
            val month = cal.get(java.util.Calendar.MONTH) + 1
            val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
            val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
            val iso = "%04d-%02d-%02d".format(year, month, day)

            val yearsAgo = daysAgo / 365.25
            val driftMultiplier = Math.pow(1.0 + crop.annualDriftPct, -yearsAgo)

            // Seasonal cycle peaks near crop.seasonalPeakMonth
            val monthAngle = ((month - crop.seasonalPeakMonth) / 12.0) * 2.0 * Math.PI
            val seasonalFactor = 1.0 + cos(monthAngle) * (crop.volatilityPct * 1.15)

            // Subtle multi-year commodity cycle + daily market noise
            val multiYearWave = sin((epochDay + cropSeed * 5) * 0.009) * crop.volatilityPct * 0.42
            val shortWave = sin((epochDay + distSeed * 3) * 0.17) * crop.volatilityPct * 0.22
            val microNoise = cos((epochDay * 13 + cropSeed + distSeed) * 0.73) * crop.volatilityPct * 0.09

            // Realistic occasional spike / glut shock in recent & prior years
            val shock = when {
                crop.name == "Tomato" && month in 6..7 && (year % 2 == 0) && day in 8..22 -> 0.34
                crop.name == "Onion" && month in 9..11 && year == 2024 && day in 5..24 -> 0.28
                crop.name == "Dry Chilli" && month == 2 && day in 10..20 -> -0.14
                else -> 0.0
            }

            val modal = (currentTarget * driftMultiplier * (seasonalFactor + multiYearWave + shortWave + microNoise + shock))
                .coerceAtLeast(250.0)
            val spread = modal * (0.06 + crop.volatilityPct * 0.25)

            val sundayFactor = if (dow == java.util.Calendar.SUNDAY) 0.42 else 1.0
            val arrivalSeason = 1.0 - cos(monthAngle) * 0.32
            val arrivals = (baseArrivals * arrivalSeason * sundayFactor * (1.0 - shock * 0.65) *
                (1.0 + sin(epochDay * 0.11) * 0.18)).coerceAtLeast(8.0)

            // Prefer REAL Open-Meteo 5-year archive weather when loaded!
            val realWeather = archiveWeatherByDate[iso]
            val rain = realWeather?.rainMm ?: run {
                val monsoon = if (month in 6..10) 1.0 else if (month in 11..12) 0.35 else 0.12
                ((sin((epochDay + distSeed) * 0.37) + 0.45).coerceAtLeast(0.0) * 14.0 * monsoon)
            }
            val temp = realWeather?.tempMeanC ?: run {
                val summer = sin(((month - 2) / 12.0) * 2.0 * Math.PI)
                27.8 + summer * 5.8 + (distSeed % 3) * 0.4
            }

            series.add(
                PriceSeriesPoint(
                    date = iso,
                    state = district.state.displayName,
                    district = district.name,
                    market = mandiName,
                    crop = crop.name,
                    minPrice = (modal - spread).coerceAtLeast(100.0),
                    maxPrice = modal + spread,
                    modalPrice = modal,
                    arrivalsTonnes = arrivals,
                    rainfallMm = rain,
                    tempC = temp,
                    source = "REFERENCE_5Y_SERIES",
                    sourceType = DataSourceType.SYNTHETIC_DEMO,
                    arrivalsAvailable = true
                )
            )
        }

        // Overlay live AGMARKNET records from data.gov.in onto matching dates
        val matchingLive = liveAgmarknetRecords.filter { rec ->
            rec.district.equals(district.name, ignoreCase = true) &&
                commodityMatches(rec.commodity, crop.name)
        }
        if (matchingLive.isNotEmpty()) {
            val indexByDate = series.withIndex().associate { it.value.date to it.index }.toMutableMap()
            matchingLive.forEach { rec ->
                val rw = archiveWeatherByDate[rec.dateIso]
                val pt = PriceSeriesPoint(
                    date = rec.dateIso,
                    state = rec.state,
                    district = rec.district,
                    market = rec.market.ifBlank { mandiName },
                    crop = crop.name,
                    minPrice = rec.minPrice,
                    maxPrice = rec.maxPrice,
                    modalPrice = rec.modalPrice,
                    arrivalsTonnes = rec.arrivalsTonnes ?: 0.0,
                    rainfallMm = rw?.rainMm ?: 0.0,
                    tempC = rw?.tempMeanC ?: 28.0,
                    source = "DATA_GOV_AGMARKNET",
                    sourceType = DataSourceType.OFFICIAL_API,
                    arrivalsAvailable = rec.arrivalsTonnes != null && rec.arrivalsTonnes > 0.0
                )
                val idx = indexByDate[rec.dateIso]
                if (idx != null) {
                    series[idx] = pt
                } else {
                    indexByDate[rec.dateIso] = series.size
                    series.add(pt)
                }
            }
            series.sortBy { it.date }
        }

        // Overlay user-imported official AGMARKNET CSV records (overrides baseline & live sample)
        val matchingCsv = importedCsvRecords.filter { rec ->
            (rec.district.isBlank() || rec.district.equals(district.name, ignoreCase = true)) &&
                commodityMatches(rec.commodity, crop.name)
        }
        if (matchingCsv.isNotEmpty()) {
            val indexByDate = series.withIndex().associate { it.value.date to it.index }.toMutableMap()
            matchingCsv.forEach { rec ->
                val rw = archiveWeatherByDate[rec.dateIso]
                val pt = PriceSeriesPoint(
                    date = rec.dateIso,
                    state = rec.state.ifBlank { district.state.displayName },
                    district = rec.district.ifBlank { district.name },
                    market = rec.market.ifBlank { mandiName },
                    crop = crop.name,
                    minPrice = rec.minPrice,
                    maxPrice = rec.maxPrice,
                    modalPrice = rec.modalPrice,
                    arrivalsTonnes = rec.arrivalsTonnes ?: 0.0,
                    rainfallMm = rw?.rainMm ?: 0.0,
                    tempC = rw?.tempMeanC ?: 28.0,
                    source = if (rec.sourceType == DataSourceType.OFFICIAL_CSV) "CSV_IMPORT" else rec.sourceType.name,
                    sourceType = DataSourceType.OFFICIAL_CSV,
                    arrivalsAvailable = rec.arrivalsTonnes != null && rec.arrivalsTonnes > 0.0
                )
                val idx = indexByDate[rec.dateIso]
                if (idx != null) {
                    series[idx] = pt
                } else {
                    indexByDate[rec.dateIso] = series.size
                    series.add(pt)
                }
            }
            series.sortBy { it.date }
        }

        // Overlay user-entered / live Firestore observations onto matching dates (highest priority)
        val matchingUser = userObservations.filter {
            it.crop.equals(crop.name, ignoreCase = true) &&
                it.district.equals(district.name, ignoreCase = true)
        }
        if (matchingUser.isNotEmpty()) {
            val indexByDate = series.withIndex().associate { it.value.date to it.index }
            matchingUser.forEach { obs ->
                val rw = archiveWeatherByDate[obs.observationDate]
                val pt = PriceSeriesPoint(
                    date = obs.observationDate,
                    state = district.state.displayName,
                    district = obs.district,
                    market = obs.market,
                    crop = obs.crop,
                    minPrice = obs.minPrice,
                    maxPrice = obs.maxPrice,
                    modalPrice = obs.modalPrice,
                    arrivalsTonnes = obs.arrivalsTonnes,
                    rainfallMm = rw?.rainMm ?: 0.0,
                    tempC = rw?.tempMeanC ?: 28.0,
                    source = obs.sourceType,
                    sourceType = DataSourceType.fromTag(obs.sourceType),
                    arrivalsAvailable = obs.arrivalsTonnes > 0.0
                )
                val idx = indexByDate[obs.observationDate]
                if (idx != null) series[idx] = pt else series.add(pt)
            }
            series.sortBy { it.date }
        }
        return series
    }

    private fun commodityMatches(apiCommodity: String, localName: String): Boolean {
        val a = apiCommodity.lowercase()
        val b = localName.lowercase()
        return a == b || a.contains(b) || b.contains(a) ||
            (b == "dry chilli" && (a.contains("chilli") || a.contains("chilies"))) ||
            (b.startsWith("red gram") && (a.contains("arhar") || a.contains("tur") || a.contains("red gram"))) ||
            (b == "bengal gram" && (a.contains("gram") && !a.contains("black") && !a.contains("green") && !a.contains("red")))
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

    fun monthShort(month: Int): String = when (month) {
        1 -> "Jan"; 2 -> "Feb"; 3 -> "Mar"; 4 -> "Apr"; 5 -> "May"; 6 -> "Jun"
        7 -> "Jul"; 8 -> "Aug"; 9 -> "Sep"; 10 -> "Oct"; 11 -> "Nov"; else -> "Dec"
    }
}
