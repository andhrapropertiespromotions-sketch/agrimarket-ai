package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LanguagePreferences
import com.example.data.AgriReferenceData
import com.example.data.AnalyticsEngine
import com.example.data.AnomalyPoint
import com.example.data.ApDistrict
import com.example.data.CommodityInfo
import com.example.data.DescriptiveStats
import com.example.data.DistrictWeather
import com.example.data.FirestoreRepository
import com.example.data.ForecastBundle
import com.example.data.GeminiAiService
import com.example.data.InsuranceDraft
import com.example.data.LeafDiagnosisResult
import com.example.data.MarketObservation
import com.example.data.OpenMeteoRepository
import com.example.data.PriceAlert
import com.example.data.PriceSeriesPoint
import com.example.data.ProduceListing
import com.example.data.RegressionResult
import com.example.data.SoilReport
import com.example.data.SupplyDemandSummary
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AgriMarketVM"

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val weather: DistrictWeather) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val text: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class ChatBubble(
    val id: Long,
    val fromUser: Boolean,
    val text: String
)

data class MarketAnalyticsSnapshot(
    val crop: CommodityInfo,
    val district: ApDistrict,
    val series: List<PriceSeriesPoint>,
    val latestPoint: PriceSeriesPoint?,
    val dailyChangePct: Double,
    val stats: DescriptiveStats,
    val supplyDemand: SupplyDemandSummary,
    val anomalies: List<AnomalyPoint>,
    val forecast: ForecastBundle,
    val districtComparison: List<Pair<String, Double>>,
    val priceArrivalReg: RegressionResult,
    val priceRainReg: RegressionResult,
    val priceTempReg: RegressionResult,
    val userObsCount: Int
)

class AgriMarketViewModel(
    private val repository: FirestoreRepository,
    private val languagePrefs: LanguagePreferences,
    private val weatherRepo: OpenMeteoRepository = OpenMeteoRepository(),
    private val geminiAi: GeminiAiService = GeminiAiService()
) : ViewModel() {

    private val _selectedCrop = MutableStateFlow(AgriReferenceData.commodities.first())
    val selectedCrop: StateFlow<CommodityInfo> = _selectedCrop.asStateFlow()

    private val _selectedDistrict = MutableStateFlow(AgriReferenceData.districts.first())
    val selectedDistrict: StateFlow<ApDistrict> = _selectedDistrict.asStateFlow()

    private val _forecastHorizon = MutableStateFlow(7)
    val forecastHorizon: StateFlow<Int> = _forecastHorizon.asStateFlow()

    val languageCode: StateFlow<String> = languagePrefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "en")

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    // Firestore streams with strict two-tier CancellationException unwrapping
    val userObservations: StateFlow<List<MarketObservation>> = repository.observeMarketObservations()
        .catch { err -> handleStreamError("observations", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val listings: StateFlow<List<ProduceListing>> = repository.observeListings()
        .catch { err -> handleStreamError("listings", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val soilReports: StateFlow<List<SoilReport>> = repository.observeSoilReports()
        .catch { err -> handleStreamError("soil reports", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val insuranceDrafts: StateFlow<List<InsuranceDraft>> = repository.observeInsuranceDrafts()
        .catch { err -> handleStreamError("insurance drafts", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val alerts: StateFlow<List<PriceAlert>> = repository.observeAlerts()
        .catch { err -> handleStreamError("alerts", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Derived analytics engine snapshot
    val analytics: StateFlow<MarketAnalyticsSnapshot> = combine(
        _selectedCrop,
        _selectedDistrict,
        _forecastHorizon,
        userObservations
    ) { crop, district, horizon, userObs ->
        val series = AgriReferenceData.buildReferenceSeries(crop, district, userObs)
        val latest = series.lastOrNull()
        val prev = series.getOrNull(series.lastIndex - 1)
        val changePct = if (latest != null && prev != null && prev.modalPrice > 0.0) {
            ((latest.modalPrice - prev.modalPrice) / prev.modalPrice) * 100.0
        } else 0.0

        val prices = series.map { it.modalPrice }
        val arrivals = series.map { it.arrivalsTonnes }
        val rains = series.map { it.rainfallMm }
        val temps = series.map { it.tempC }

        val comparison = AgriReferenceData.districts.map { d ->
            val ds = AgriReferenceData.buildReferenceSeries(crop, d, userObs)
            d.name to (ds.lastOrNull()?.modalPrice ?: crop.baseModalPrice)
        }.sortedByDescending { it.second }

        val matchingUserCount = userObs.count {
            it.crop.equals(crop.name, true) && it.district.equals(district.name, true)
        }

        MarketAnalyticsSnapshot(
            crop = crop,
            district = district,
            series = series,
            latestPoint = latest,
            dailyChangePct = changePct,
            stats = AnalyticsEngine.descriptiveStats(prices),
            supplyDemand = AnalyticsEngine.supplyDemandAnalysis(series),
            anomalies = AnalyticsEngine.detectAnomalies(series),
            forecast = AnalyticsEngine.generateForecast(series, horizon),
            districtComparison = comparison,
            priceArrivalReg = AnalyticsEngine.linearRegression(arrivals, prices),
            priceRainReg = AnalyticsEngine.linearRegression(rains, prices),
            priceTempReg = AnalyticsEngine.linearRegression(temps, prices),
            userObsCount = matchingUserCount
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        initialSnapshot()
    )

    // Gemini AI states
    private val _marketBriefState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val marketBriefState: StateFlow<AiTaskState<String>> = _marketBriefState.asStateFlow()

    private val _leafDiagnosisState = MutableStateFlow<AiTaskState<LeafDiagnosisResult>>(AiTaskState.Idle)
    val leafDiagnosisState: StateFlow<AiTaskState<LeafDiagnosisResult>> = _leafDiagnosisState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatBubble>>(
        listOf(
            ChatBubble(
                id = 1L,
                fromUser = false,
                text = "Ask me anything about Andhra Pradesh mandi prices, weather-price correlation, supply signals, or your 7/15/30-day forecast. Switch to Telugu (తెలుగు) anytime!"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatBubble>> = _chatMessages.asStateFlow()

    private val _chatStreaming = MutableStateFlow<String?>(null)
    val chatStreaming: StateFlow<String?> = _chatStreaming.asStateFlow()

    private val _chatBusy = MutableStateFlow(false)
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val chatHistory = mutableListOf<Content>()
    private var nextMsgId = 2L

    init {
        refreshWeather(_selectedDistrict.value)
    }

    private fun initialSnapshot(): MarketAnalyticsSnapshot {
        val c = AgriReferenceData.commodities.first()
        val d = AgriReferenceData.districts.first()
        val s = AgriReferenceData.buildReferenceSeries(c, d)
        return MarketAnalyticsSnapshot(
            crop = c,
            district = d,
            series = s,
            latestPoint = s.lastOrNull(),
            dailyChangePct = 0.0,
            stats = AnalyticsEngine.descriptiveStats(s.map { it.modalPrice }),
            supplyDemand = AnalyticsEngine.supplyDemandAnalysis(s),
            anomalies = AnalyticsEngine.detectAnomalies(s),
            forecast = AnalyticsEngine.generateForecast(s, 7),
            districtComparison = AgriReferenceData.districts.map { it.name to c.baseModalPrice },
            priceArrivalReg = AnalyticsEngine.linearRegression(s.map { it.arrivalsTonnes }, s.map { it.modalPrice }),
            priceRainReg = AnalyticsEngine.linearRegression(s.map { it.rainfallMm }, s.map { it.modalPrice }),
            priceTempReg = AnalyticsEngine.linearRegression(s.map { it.tempC }, s.map { it.modalPrice }),
            userObsCount = 0
        )
    }

    private suspend fun handleStreamError(label: String, error: Throwable) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.e(TAG, "Stream error on $label", root)
        _syncError.value = "Sync issue ($label): ${root.localizedMessage ?: "Permission or network error"}"
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
        _syncError.value = null
    }

    fun selectCrop(crop: CommodityInfo) {
        _selectedCrop.value = crop
        _marketBriefState.value = AiTaskState.Idle
        viewModelScope.launch { languagePrefs.setCrop(crop.name) }
    }

    fun selectDistrict(district: ApDistrict) {
        _selectedDistrict.value = district
        _marketBriefState.value = AiTaskState.Idle
        refreshWeather(district)
        viewModelScope.launch { languagePrefs.setDistrict(district.name) }
    }

    fun selectHorizon(days: Int) {
        _forecastHorizon.value = days
    }

    fun toggleLanguage() {
        val next = if (languageCode.value == "te") "en" else "te"
        viewModelScope.launch { languagePrefs.setLanguage(next) }
    }

    fun refreshWeather(district: ApDistrict = _selectedDistrict.value) {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            weatherRepo.fetchDistrictWeather(district)
                .onSuccess { _weatherState.value = WeatherUiState.Success(it) }
                .onFailure { e ->
                    Log.w(TAG, "Open-Meteo weather fetch failed", e)
                    _weatherState.value = WeatherUiState.Error(
                        "Unable to reach Open-Meteo API right now. Tap refresh to retry."
                    )
                }
        }
    }

    private fun buildGroundedContext(): String {
        val snap = analytics.value
        val w = (weatherState.value as? WeatherUiState.Success)?.weather
        val fc = snap.forecast
        val compLine = snap.districtComparison.joinToString(", ") { "${it.first}: ₹${"%.0f".format(it.second)}/q" }
        val bmLine = fc.benchmarks.joinToString(" | ") { "${it.modelName}: MAE ₹${"%.0f".format(it.mae)}, RMSE ₹${"%.0f".format(it.rmse)}, sMAPE ${"%.1f".format(it.smapePct)}%" }
        return buildString {
            appendLine("Crop: ${snap.crop.name}, District: ${snap.district.name}, Market: ${snap.district.primaryMarket}")
            appendLine("Provenance: ${snap.latestPoint?.source ?: "REFERENCE_BASELINE"} (User Firestore entries for pair: ${snap.userObsCount})")
            appendLine("Latest modal price: ₹${"%.0f".format(snap.latestPoint?.modalPrice ?: 0.0)}/q (${"%.1f".format(snap.dailyChangePct)}% daily change) on ${snap.latestPoint?.date}")
            appendLine("Series stats (n=${snap.stats.count}): mean ₹${"%.0f".format(snap.stats.mean)}, median ₹${"%.0f".format(snap.stats.median)}, std ₹${"%.0f".format(snap.stats.stdDev)}, CV ${"%.1f".format(snap.stats.coeffOfVariationPct)}%, IQR ₹${"%.0f".format(snap.stats.iqr)}")
            appendLine("Supply-Demand: ${snap.supplyDemand.signalTitle} (Supply Index ${"%.2f".format(snap.supplyDemand.supplyIndex)}, 7d price trend ${"%.1f".format(snap.supplyDemand.priceTrendPct)}%)")
            appendLine("Correlations: Price-Arrivals r=${"%.2f".format(snap.priceArrivalReg.pearsonR)}, Price-Rain r=${"%.2f".format(snap.priceRainReg.pearsonR)}, Price-Temp r=${"%.2f".format(snap.priceTempReg.pearsonR)}")
            appendLine("District prices today: $compLine")
            appendLine("Forecast (${fc.horizonDays}d): ${fc.trendDirection} (${"%.1f".format(fc.expectedChangePct)}%), end est ₹${"%.0f".format(fc.points.lastOrNull()?.predicted ?: 0.0)} (band ₹${"%.0f".format(fc.points.lastOrNull()?.lowerBound ?: 0.0)}–₹${"%.0f".format(fc.points.lastOrNull()?.upperBound ?: 0.0)})")
            appendLine("Walk-forward benchmarks: $bmLine")
            appendLine("Active anomaly count: ${snap.anomalies.size}")
            if (w != null) {
                appendLine("Live Open-Meteo weather (${w.observedAt}): ${w.tempC}°C, humidity ${w.humidityPct}%, rain ${w.precipitationMm}mm, wind ${w.windKmh} km/h")
            }
        }
    }

    fun generateMarketBrief() {
        viewModelScope.launch {
            _marketBriefState.value = AiTaskState.Loading
            try {
                val result = geminiAi.streamMarketReport(
                    groundedContext = buildGroundedContext(),
                    languageCode = languageCode.value,
                    onPartial = { partial -> _marketBriefState.value = AiTaskState.Streaming(partial) }
                )
                if (result.isNotBlank()) {
                    _marketBriefState.value = AiTaskState.Success(result)
                } else {
                    _marketBriefState.value = AiTaskState.Error("Gemini returned an empty market brief.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Market brief timed out", e)
                _marketBriefState.value = AiTaskState.Error("AI brief timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Market brief failed", e)
                _marketBriefState.value = AiTaskState.Error(e.localizedMessage ?: "AI brief failed.")
            }
        }
    }

    fun sendChatMessage(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _chatBusy.value) return
        _chatError.value = null
        _chatBusy.value = true
        _chatStreaming.value = ""
        _chatMessages.value = _chatMessages.value + ChatBubble(nextMsgId++, true, trimmed)

        viewModelScope.launch {
            try {
                val reply = geminiAi.streamAssistantChat(
                    history = chatHistory.toList(),
                    groundedContext = buildGroundedContext(),
                    userQuestion = trimmed,
                    languageCode = languageCode.value,
                    onPartial = { partial -> _chatStreaming.value = partial }
                )
                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    _chatMessages.value = _chatMessages.value + ChatBubble(nextMsgId++, false, reply)
                } else {
                    _chatError.value = "Received empty response from Gemini."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatError.value = "Response timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatError.value = e.localizedMessage ?: "Failed to reach Gemini AI."
            } finally {
                _chatStreaming.value = null
                _chatBusy.value = false
            }
        }
    }

    fun analyzeLeafPhoto(bitmap: Bitmap) {
        viewModelScope.launch {
            _leafDiagnosisState.value = AiTaskState.Loading
            val crop = _selectedCrop.value
            val latestSoil = soilReports.value.firstOrNull { it.crop.equals(crop.name, true) }
            val soilContext = if (latestSoil != null) {
                "N=${latestSoil.nitrogen} kg/ha, P=${latestSoil.phosphorus} kg/ha, K=${latestSoil.potassium} kg/ha, pH=${latestSoil.ph}, EC=${latestSoil.ec} dS/m, Moisture=${latestSoil.moisturePct}%, testDate=${latestSoil.testDate}"
            } else {
                "No Soil Health Card uploaded yet for ${crop.name}."
            }
            try {
                val res = geminiAi.analyzeLeafImage(
                    bitmap = bitmap,
                    cropName = crop.name,
                    soilSummary = soilContext,
                    languageCode = languageCode.value
                )
                _leafDiagnosisState.value = AiTaskState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Leaf screening timed out", e)
                _leafDiagnosisState.value = AiTaskState.Error("Leaf screening timed out. Try a smaller photo or retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Leaf screening failed", e)
                _leafDiagnosisState.value = AiTaskState.Error(e.localizedMessage ?: "Leaf analysis failed.")
            }
        }
    }

    fun resetLeafDiagnosis() {
        _leafDiagnosisState.value = AiTaskState.Idle
    }

    // Firestore mutations
    fun logMandiObservation(
        crop: String, district: String, market: String, date: String,
        minPrice: Double, maxPrice: Double, modalPrice: Double, arrivalsTonnes: Double, notes: String
    ) {
        viewModelScope.launch {
            repository.addMarketObservation(
                MarketObservation(
                    crop = crop, district = district, market = market, observationDate = date,
                    minPrice = minPrice, maxPrice = maxPrice, modalPrice = modalPrice,
                    arrivalsTonnes = arrivalsTonnes, sourceType = "MANUAL_USER", notes = notes
                )
            ).onSuccess {
                _feedbackMessage.value = "Saved mandi observation to cloud."
            }.onFailure {
                _syncError.value = it.localizedMessage ?: "Could not save observation."
            }
        }
    }

    fun createProduceListing(
        crop: String, district: String, qtyQuintals: Double, expectedPrice: Double, grade: String, notes: String
    ) {
        viewModelScope.launch {
            repository.addListing(
                ProduceListing(
                    crop = crop, district = district, quantityQuintals = qtyQuintals,
                    expectedPrice = expectedPrice, grade = grade, status = "open", notes = notes
                )
            ).onSuccess {
                _feedbackMessage.value = "Listing published to your Direct Sell board."
            }.onFailure {
                _syncError.value = it.localizedMessage ?: "Could not save listing."
            }
        }
    }

    fun advanceListingStatus(listingId: String, nextStatus: String) {
        viewModelScope.launch {
            repository.updateListingStatus(listingId, nextStatus)
                .onSuccess { _feedbackMessage.value = "Listing marked $nextStatus." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Status update failed." }
        }
    }

    fun saveSoilReport(
        crop: String, testDate: String, n: Double, p: Double, k: Double,
        ph: Double, ec: Double, moisturePct: Double, notes: String
    ) {
        viewModelScope.launch {
            repository.addSoilReport(
                SoilReport(
                    crop = crop, testDate = testDate, nitrogen = n, phosphorus = p,
                    potassium = k, ph = ph, ec = ec, moisturePct = moisturePct, notes = notes
                )
            ).onSuccess { _feedbackMessage.value = "Soil Health Card saved." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Failed to save soil report." }
        }
    }

    fun saveInsuranceDraft(crop: String, district: String, season: String, areaHa: Double) {
        val info = AgriReferenceData.commodityByName(crop)
        val sumInsured = info.sumInsuredPerHa * areaHa
        val capRate = when (season) {
            "KHARIF" -> 0.02
            "RABI" -> 0.015
            else -> 0.05
        }
        val premium = sumInsured * capRate
        viewModelScope.launch {
            repository.addInsuranceDraft(
                InsuranceDraft(
                    crop = crop, district = district, season = season,
                    areaHectares = areaHa, sumInsured = sumInsured,
                    estimatedPremium = premium, status = "READY_FOR_PORTAL"
                )
            ).onSuccess {
                _feedbackMessage.value = "PMFBY details prepared — NOT yet submitted."
            }.onFailure {
                _syncError.value = it.localizedMessage ?: "Could not save draft."
            }
        }
    }

    fun addPriceAlert(crop: String, district: String, condition: String, threshold: Double, notes: String) {
        viewModelScope.launch {
            repository.addPriceAlert(
                PriceAlert(
                    crop = crop, district = district, condition = condition,
                    thresholdPrice = threshold, active = true, notes = notes
                )
            ).onSuccess { _feedbackMessage.value = "Price alert saved." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Could not save alert." }
        }
    }

    fun toggleAlert(alertId: String, active: Boolean) {
        viewModelScope.launch {
            repository.togglePriceAlert(alertId, active)
                .onFailure { _syncError.value = it.localizedMessage ?: "Could not toggle alert." }
        }
    }

    fun deleteItem(subcollection: String, id: String) {
        viewModelScope.launch {
            repository.deleteDocument(subcollection, id)
                .onSuccess { _feedbackMessage.value = "Removed record." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Delete failed." }
        }
    }
}
