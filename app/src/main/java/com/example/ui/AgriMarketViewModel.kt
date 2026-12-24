package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LanguagePreferences
import com.example.data.AdvancedAnalyticsEngine
import com.example.data.AgmarknetDiskCache
import com.example.data.AgmarknetFetchBatch
import com.example.data.AgmarknetPriceRecord
import com.example.data.AgriReferenceData
import com.example.data.AiReasoningMode
import com.example.data.AnalyticsEngine
import com.example.data.AnomalyPoint
import com.example.data.ApDistrict
import com.example.data.BestMandiFinder
import com.example.data.BestMandiOption
import com.example.data.BuyerRequirement
import com.example.data.ChatChartEngine
import com.example.data.ChatChartSpec
import com.example.data.ChatChartType
import com.example.data.CommodityInfo
import com.example.data.CropCycle
import com.example.data.CsvExportScope
import com.example.data.CsvExporter
import com.example.data.CsvImporter
import com.example.data.DailyArchiveWeather
import com.example.data.DataGovRepository
import com.example.data.DataQualityAnalyzer
import com.example.data.DataQualityReport
import com.example.data.DescriptiveStats
import com.example.data.ExplainabilityEngine
import com.example.data.FarmerExplanation
import com.example.data.IsolationAnomaly
import com.example.data.IsolationForestDetector
import com.example.data.PdfReportExporter
import com.example.data.ProduceEnquiry
import com.example.data.UserProfile
import com.example.data.XlsxExporter
import com.example.data.XlsxImporter
import com.example.data.DistrictWeather
import com.example.data.FarmExpense
import com.example.data.FirestoreRepository
import com.example.data.FiveYearAnalysis
import com.example.data.FiveYearAnalytics
import com.example.data.ForecastBundle
import com.example.data.GeminiAiService
import com.example.data.InsuranceDraft
import com.example.data.KccQueryRecord
import com.example.data.LeafDiagnosisResult
import com.example.data.MarketObservation
import com.example.data.MissingDataGovKeyException
import com.example.data.MspComparison
import com.example.data.MspReference
import com.example.data.NextYearCropRecommendation
import com.example.data.OpenMeteoDiskCache
import com.example.data.OpenMeteoRepository
import com.example.data.PowerBiExportScope
import com.example.data.PowerBiExporter
import com.example.data.PriceAlert
import com.example.data.PriceSeriesPoint
import com.example.data.ProduceListing
import com.example.data.QuantAnalyticsSnapshot
import com.example.data.RegressionResult
import com.example.data.ScannedSoilValues
import com.example.data.SmartAlertEvaluator
import com.example.data.SmartAlertItem
import com.example.data.SoilReport
import com.example.data.SupplyDemandSummary
import com.example.data.TargetState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AgriMarketVM"

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val weather: DistrictWeather) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface ArchiveWeatherUiState {
    data object Idle : ArchiveWeatherUiState
    data object Loading : ArchiveWeatherUiState
    data class Success(val daysLoaded: Int, val districtName: String) : ArchiveWeatherUiState
    data class Error(val message: String) : ArchiveWeatherUiState
}

sealed interface KccUiState {
    data object Idle : KccUiState
    data object MissingKey : KccUiState
    data object Loading : KccUiState
    data class Success(val records: List<KccQueryRecord>, val stateName: String) : KccUiState
    data class Error(val message: String) : KccUiState
}

sealed interface AgmarknetUiState {
    data object Idle : AgmarknetUiState
    data object MissingKey : AgmarknetUiState
    data object Loading : AgmarknetUiState
    data class Success(val recordsCount: Int, val stateName: String) : AgmarknetUiState
    data class Error(val message: String) : AgmarknetUiState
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
    val text: String,
    val charts: List<ChatChartSpec> = emptyList(),
    val modelBadge: String? = null
)

private data class MarketSelectionKey(
    val state: TargetState,
    val crop: CommodityInfo,
    val district: ApDistrict,
    val mandi: String
)

data class MarketAnalyticsSnapshot(
    val state: TargetState,
    val crop: CommodityInfo,
    val district: ApDistrict,
    val mandi: String,
    val series: List<PriceSeriesPoint>,
    val latestPoint: PriceSeriesPoint?,
    val dailyChangePct: Double,
    val stats: DescriptiveStats,
    val supplyDemand: SupplyDemandSummary,
    val anomalies: List<AnomalyPoint>,
    val forecast: ForecastBundle,
    val fiveYear: FiveYearAnalysis,
    val districtComparison: List<Pair<String, Double>>,
    val priceArrivalReg: RegressionResult,
    val priceRainReg: RegressionResult,
    val priceTempReg: RegressionResult,
    val userObsCount: Int,
    val archiveWeatherCount: Int,
    val liveAgmarknetCount: Int = 0,
    val importedCsvCount: Int = 0,
    val mspComparison: MspComparison? = null
)

class AgriMarketViewModel(
    private val repository: FirestoreRepository,
    private val languagePrefs: LanguagePreferences,
    private val weatherRepo: OpenMeteoRepository = OpenMeteoRepository(),
    private val dataGovRepo: DataGovRepository = DataGovRepository(),
    private val geminiAi: GeminiAiService = GeminiAiService()
) : ViewModel() {

    private val defaultState = TargetState.ANDHRA_PRADESH
    private val defaultDistrict = AgriReferenceData.districtsForState(defaultState).first()

    private val _selectedState = MutableStateFlow(defaultState)
    val selectedState: StateFlow<TargetState> = _selectedState.asStateFlow()

    private val _selectedCrop = MutableStateFlow(AgriReferenceData.commodities.first())
    val selectedCrop: StateFlow<CommodityInfo> = _selectedCrop.asStateFlow()

    private val _selectedDistrict = MutableStateFlow(defaultDistrict)
    val selectedDistrict: StateFlow<ApDistrict> = _selectedDistrict.asStateFlow()

    private val _selectedMandi = MutableStateFlow(defaultDistrict.primaryMarket)
    val selectedMandi: StateFlow<String> = _selectedMandi.asStateFlow()

    private val _forecastHorizon = MutableStateFlow(7)
    val forecastHorizon: StateFlow<Int> = _forecastHorizon.asStateFlow()

    private val _seasonFilter = MutableStateFlow("ALL")
    val seasonFilter: StateFlow<String> = _seasonFilter.asStateFlow()

    val languageCode: StateFlow<String> = languagePrefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "en")

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _archiveWeatherState = MutableStateFlow<ArchiveWeatherUiState>(ArchiveWeatherUiState.Idle)
    val archiveWeatherState: StateFlow<ArchiveWeatherUiState> = _archiveWeatherState.asStateFlow()

    // In-memory cache per district so switching crops or mandis in the same district is instant
    private val archiveCache = mutableMapOf<String, Map<String, DailyArchiveWeather>>()
    private val _activeArchiveMap = MutableStateFlow<Map<String, DailyArchiveWeather>>(emptyMap())

    // data.gov.in live state caches (per TargetState)
    private val _kccState = MutableStateFlow<KccUiState>(
        if (dataGovRepo.isKeyConfigured()) KccUiState.Idle else KccUiState.MissingKey
    )
    val kccState: StateFlow<KccUiState> = _kccState.asStateFlow()

    private val _agmarknetState = MutableStateFlow<AgmarknetUiState>(
        if (dataGovRepo.isKeyConfigured()) AgmarknetUiState.Idle else AgmarknetUiState.MissingKey
    )
    val agmarknetState: StateFlow<AgmarknetUiState> = _agmarknetState.asStateFlow()

    private val agmarknetCache = mutableMapOf<TargetState, List<AgmarknetPriceRecord>>()
    private val _activeAgmarknetList = MutableStateFlow<List<AgmarknetPriceRecord>>(emptyList())
    private val kccCache = mutableMapOf<TargetState, List<KccQueryRecord>>()

    private val _lastAgmarknetRefreshMs = MutableStateFlow<Long?>(null)
    val lastAgmarknetRefreshMs: StateFlow<Long?> = _lastAgmarknetRefreshMs.asStateFlow()

    private val _lastFetchMeta = MutableStateFlow<AgmarknetFetchBatch?>(null)
    val lastFetchMeta: StateFlow<AgmarknetFetchBatch?> = _lastFetchMeta.asStateFlow()

    private val _isAdminUser = MutableStateFlow(false)
    val isAdminUser: StateFlow<Boolean> = _isAdminUser.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _exportingCsv = MutableStateFlow(false)
    val exportingCsv: StateFlow<Boolean> = _exportingCsv.asStateFlow()

    private val _exportingPowerBi = MutableStateFlow(false)
    val exportingPowerBi: StateFlow<Boolean> = _exportingPowerBi.asStateFlow()

    private val _pushingPowerBi = MutableStateFlow(false)
    val pushingPowerBi: StateFlow<Boolean> = _pushingPowerBi.asStateFlow()

    private val _importingCsv = MutableStateFlow(false)
    val importingCsv: StateFlow<Boolean> = _importingCsv.asStateFlow()

    private val _importedCsvRecords = MutableStateFlow<List<AgmarknetPriceRecord>>(emptyList())
    val importedCsvRecords: StateFlow<List<AgmarknetPriceRecord>> = _importedCsvRecords.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _procurementSummary = MutableStateFlow("")
    fun updateProcurementSummary(summary: String) {
        _procurementSummary.value = summary
    }

    // Best-mandi transport-adjusted parameters
    private data class MandiRankParams(
        val qtyQuintals: Double = 20.0,
        val ratePerKmPerQ: Double = 0.55,
        val commissionPct: Double = 2.0,
        val includeBothStates: Boolean = true
    )

    private val _mandiRankParams = MutableStateFlow(MandiRankParams())

    val mandiQtyQuintals: StateFlow<Double> = _mandiRankParams
        .combine(_selectedCrop) { p, _ -> p.qtyQuintals }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 20.0)

    val mandiTransportRate: StateFlow<Double> = _mandiRankParams
        .combine(_selectedCrop) { p, _ -> p.ratePerKmPerQ }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0.55)

    val mandiIncludeBothStates: StateFlow<Boolean> = _mandiRankParams
        .combine(_selectedCrop) { p, _ -> p.includeBothStates }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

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

    val cropCycles: StateFlow<List<CropCycle>> = repository.observeCropCycles()
        .catch { err -> handleStreamError("crop cycles", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val farmExpenses: StateFlow<List<FarmExpense>> = repository.observeFarmExpenses()
        .catch { err -> handleStreamError("farm expenses", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val buyerRequirements: StateFlow<List<BuyerRequirement>> = repository.observeBuyerRequirements()
        .catch { err -> handleStreamError("buyer requirements", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userProfiles: StateFlow<List<UserProfile>> = repository.observeUserProfiles()
        .catch { err -> handleStreamError("profile", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val enquiries: StateFlow<List<ProduceEnquiry>> = repository.observeEnquiries()
        .catch { err -> handleStreamError("enquiries", err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val selectionFlow = combine(
        _selectedState,
        _selectedCrop,
        _selectedDistrict,
        _selectedMandi
    ) { state, crop, district, mandi ->
        MarketSelectionKey(state, crop, district, mandi)
    }

    private val externalMarketFeedsFlow = combine(
        _activeArchiveMap,
        _activeAgmarknetList,
        _importedCsvRecords
    ) { archiveMap, liveAgmarknet, csvRows ->
        Triple(archiveMap, liveAgmarknet, csvRows)
    }

    // Derived 5-year analytics engine snapshot computed off the main thread
    val analytics: StateFlow<MarketAnalyticsSnapshot> = combine(
        selectionFlow,
        _forecastHorizon,
        userObservations,
        externalMarketFeedsFlow
    ) { sel, horizon, userObs, feeds ->
        val (archiveMap, liveAgmarknet, csvRows) = feeds
        val series = AgriReferenceData.buildFiveYearSeries(
            crop = sel.crop,
            district = sel.district,
            mandiName = sel.mandi,
            userObservations = userObs,
            archiveWeatherByDate = archiveMap,
            liveAgmarknetRecords = liveAgmarknet,
            importedCsvRecords = csvRows,
            daysBack = 1825
        )
        val recentSeries = series.takeLast(180)
        val latest = series.lastOrNull()
        val prev = series.getOrNull(series.lastIndex - 1)
        val changePct = if (latest != null && prev != null && prev.modalPrice > 0.0) {
            ((latest.modalPrice - prev.modalPrice) / prev.modalPrice) * 100.0
        } else 0.0

        val prices = series.map { it.modalPrice }
        val arrivals = series.map { it.arrivalsTonnes }
        val rains = series.map { it.rainfallMm }
        val temps = series.map { it.tempC }

        val comparison = AgriReferenceData.districtsForState(sel.state).map { d ->
            val ds = AgriReferenceData.buildFiveYearSeries(
                crop = sel.crop,
                district = d,
                mandiName = d.primaryMarket,
                userObservations = userObs,
                liveAgmarknetRecords = liveAgmarknet,
                importedCsvRecords = csvRows,
                daysBack = 60
            )
            d.name to (ds.lastOrNull()?.modalPrice ?: sel.crop.baseModalPrice)
        }.sortedByDescending { it.second }

        val matchingUserCount = userObs.count {
            it.crop.equals(sel.crop.name, true) && it.district.equals(sel.district.name, true)
        }
        val matchingLiveCount = series.count { it.source == "DATA_GOV_AGMARKNET" }
        val matchingCsvCount = series.count { it.source == "CSV_IMPORT" }
        val mspComp = latest?.let { MspReference.compareWithMsp(it.modalPrice, sel.crop.name) }

        MarketAnalyticsSnapshot(
            state = sel.state,
            crop = sel.crop,
            district = sel.district,
            mandi = sel.mandi,
            series = series,
            latestPoint = latest,
            dailyChangePct = changePct,
            stats = AnalyticsEngine.descriptiveStats(prices),
            supplyDemand = AnalyticsEngine.supplyDemandAnalysis(recentSeries),
            anomalies = AnalyticsEngine.detectAnomalies(recentSeries),
            forecast = AnalyticsEngine.generateForecast(recentSeries, horizon),
            fiveYear = FiveYearAnalytics.analyzeFiveYears(series),
            districtComparison = comparison,
            priceArrivalReg = AnalyticsEngine.linearRegression(arrivals, prices),
            priceRainReg = AnalyticsEngine.linearRegression(rains, prices),
            priceTempReg = AnalyticsEngine.linearRegression(temps, prices),
            userObsCount = matchingUserCount,
            archiveWeatherCount = archiveMap.size,
            liveAgmarknetCount = matchingLiveCount,
            importedCsvCount = matchingCsvCount,
            mspComparison = mspComp
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            initialSnapshot()
        )

    // Executive quantitative analytics (Bollinger, SMA, RSI-14, VaR, drawdown, heatmap, lag corr)
    val quantAnalytics: StateFlow<QuantAnalyticsSnapshot> = analytics
        .map { AdvancedAnalyticsEngine.compute(it.series) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            AdvancedAnalyticsEngine.compute(emptyList())
        )

    // Transport-adjusted Best Mandi to Sell rankings
    val bestMandis: StateFlow<List<BestMandiOption>> = combine(
        selectionFlow,
        _mandiRankParams,
        userObservations,
        _activeAgmarknetList,
        _importedCsvRecords
    ) { sel, params, userObs, liveRows, csvRows ->
        BestMandiFinder.rankBestMandis(
            originDistrict = sel.district,
            currentMandi = sel.mandi,
            crop = sel.crop,
            quantityQuintals = params.qtyQuintals,
            transportRatePerKmPerQ = params.ratePerKmPerQ,
            commissionPct = params.commissionPct,
            userObservations = userObs,
            liveAgmarknetRecords = liveRows,
            importedCsvRecords = csvRows,
            includeBothStates = params.includeBothStates
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Smart alerts combining Open-Meteo rain forecast, MSP threshold, 5Y peak, stale-data & custom user rules
    val smartAlerts: StateFlow<List<SmartAlertItem>> = combine(
        analytics,
        _weatherState,
        alerts
    ) { snap, weather, userAlerts ->
        SmartAlertEvaluator.evaluate(
            crop = snap.crop,
            district = snap.district,
            series = snap.series,
            mspComparison = snap.mspComparison,
            weather = (weather as? WeatherUiState.Success)?.weather,
            userAlerts = userAlerts
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Next-year best crop rankings computed across all 14 AP/Telangana commodities off main thread
    val nextYearRecommendations: StateFlow<List<NextYearCropRecommendation>> = combine(
        _selectedDistrict,
        _selectedMandi,
        userObservations,
        _seasonFilter
    ) { district, mandi, userObs, season ->
        FiveYearAnalytics.recommendNextYearCrops(
            district = district,
            mandiName = mandi,
            userObservations = userObs,
            seasonFilter = season
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Gemini AI states
    private val _marketBriefState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val marketBriefState: StateFlow<AiTaskState<String>> = _marketBriefState.asStateFlow()

    private val _leafDiagnosisState = MutableStateFlow<AiTaskState<LeafDiagnosisResult>>(AiTaskState.Idle)
    val leafDiagnosisState: StateFlow<AiTaskState<LeafDiagnosisResult>> = _leafDiagnosisState.asStateFlow()

    private val _soilScanState = MutableStateFlow<AiTaskState<ScannedSoilValues>>(AiTaskState.Idle)
    val soilScanState: StateFlow<AiTaskState<ScannedSoilValues>> = _soilScanState.asStateFlow()

    private val _aiReasoningMode = MutableStateFlow(AiReasoningMode.AUTO_VISUAL)
    val aiReasoningMode: StateFlow<AiReasoningMode> = _aiReasoningMode.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatBubble>>(
        listOf(
            ChatBubble(
                id = 1L,
                fromUser = false,
                text = "Ask me anything in English or Telugu — I combine Gemini NLP reasoning with live 5-year Andhra Pradesh & Telangana data and automatically attach interactive plots (Line, Area, Bar, H-Bar, Donut, Scatter, Box, Histogram & Radar). Tap any plot button below to visualize instantly!",
                modelBadge = "Gemini NLP • Auto-Viz"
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
        refreshArchiveWeather(_selectedDistrict.value)
        if (dataGovRepo.isKeyConfigured()) {
            refreshAgmarknetPrices(_selectedState.value)
            refreshKccQueries(_selectedState.value)
        }
    }

    private fun initialSnapshot(): MarketAnalyticsSnapshot {
        val st = defaultState
        val c = AgriReferenceData.commodities.first()
        val d = defaultDistrict
        val m = d.primaryMarket
        val s = AgriReferenceData.buildFiveYearSeries(c, d, m, daysBack = 365)
        val recent = s.takeLast(180)
        return MarketAnalyticsSnapshot(
            state = st,
            crop = c,
            district = d,
            mandi = m,
            series = s,
            latestPoint = s.lastOrNull(),
            dailyChangePct = 0.0,
            stats = AnalyticsEngine.descriptiveStats(s.map { it.modalPrice }),
            supplyDemand = AnalyticsEngine.supplyDemandAnalysis(recent),
            anomalies = AnalyticsEngine.detectAnomalies(recent),
            forecast = AnalyticsEngine.generateForecast(recent, 7),
            fiveYear = FiveYearAnalytics.analyzeFiveYears(s),
            districtComparison = AgriReferenceData.districtsForState(st).map { it.name to c.baseModalPrice },
            priceArrivalReg = AnalyticsEngine.linearRegression(s.map { it.arrivalsTonnes }, s.map { it.modalPrice }),
            priceRainReg = AnalyticsEngine.linearRegression(s.map { it.rainfallMm }, s.map { it.modalPrice }),
            priceTempReg = AnalyticsEngine.linearRegression(s.map { it.tempC }, s.map { it.modalPrice }),
            userObsCount = 0,
            archiveWeatherCount = 0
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

    fun selectState(state: TargetState) {
        if (_selectedState.value == state) return
        val firstDist = AgriReferenceData.districtsForState(state).first()
        _selectedState.value = state
        _selectedDistrict.value = firstDist
        _selectedMandi.value = firstDist.primaryMarket
        _marketBriefState.value = AiTaskState.Idle
        refreshWeather(firstDist)
        refreshArchiveWeather(firstDist)
        if (dataGovRepo.isKeyConfigured()) {
            refreshAgmarknetPrices(state)
            refreshKccQueries(state)
        }
        viewModelScope.launch { languagePrefs.setDistrict(firstDist.name) }
    }

    fun selectCrop(crop: CommodityInfo) {
        _selectedCrop.value = crop
        _marketBriefState.value = AiTaskState.Idle
        viewModelScope.launch { languagePrefs.setCrop(crop.name) }
    }

    fun selectDistrict(district: ApDistrict) {
        _selectedState.value = district.state
        _selectedDistrict.value = district
        _selectedMandi.value = district.primaryMarket
        _marketBriefState.value = AiTaskState.Idle
        refreshWeather(district)
        refreshArchiveWeather(district)
        viewModelScope.launch { languagePrefs.setDistrict(district.name) }
    }

    fun selectMandi(mandi: String) {
        _selectedMandi.value = mandi
        _marketBriefState.value = AiTaskState.Idle
    }

    fun selectHorizon(days: Int) {
        _forecastHorizon.value = days
    }

    fun selectSeasonFilter(season: String) {
        _seasonFilter.value = season
    }

    fun toggleLanguage() {
        val next = if (languageCode.value == "te") "en" else "te"
        viewModelScope.launch { languagePrefs.setLanguage(next) }
    }

    fun loadCachedWeather(context: Context, district: ApDistrict = _selectedDistrict.value) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            OpenMeteoDiskCache.loadForecast(appCtx, district.name)?.let { cached ->
                if (_weatherState.value !is WeatherUiState.Success) {
                    _weatherState.value = WeatherUiState.Success(cached)
                }
            }
            if (archiveCache[district.name].isNullOrEmpty()) {
                OpenMeteoDiskCache.loadArchive(appCtx, district.name)?.let { cachedArch ->
                    archiveCache[district.name] = cachedArch
                    if (_selectedDistrict.value.name == district.name) {
                        _activeArchiveMap.value = cachedArch
                        _archiveWeatherState.value = ArchiveWeatherUiState.Success(cachedArch.size, district.name)
                    }
                }
            }
        }
    }

    fun refreshWeather(district: ApDistrict = _selectedDistrict.value, context: Context? = null) {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            weatherRepo.fetchDistrictWeather(district)
                .onSuccess { w ->
                    if (context != null) OpenMeteoDiskCache.saveForecast(context.applicationContext, w)
                    _weatherState.value = WeatherUiState.Success(w)
                }
                .onFailure { e ->
                    Log.w(TAG, "Open-Meteo weather fetch failed", e)
                    val fallback = context?.let { OpenMeteoDiskCache.loadForecast(it.applicationContext, district.name) }
                    if (fallback != null) {
                        _weatherState.value = WeatherUiState.Success(fallback)
                    } else {
                        _weatherState.value = WeatherUiState.Error(
                            "Unable to reach Open-Meteo API right now. Tap refresh to retry."
                        )
                    }
                }
        }
    }

    fun refreshArchiveWeather(
        district: ApDistrict = _selectedDistrict.value,
        force: Boolean = false,
        context: Context? = null
    ) {
        val cached = archiveCache[district.name]
        if (!force && cached != null && cached.isNotEmpty()) {
            _activeArchiveMap.value = cached
            _archiveWeatherState.value = ArchiveWeatherUiState.Success(cached.size, district.name)
            return
        }
        viewModelScope.launch {
            _archiveWeatherState.value = ArchiveWeatherUiState.Loading
            weatherRepo.fetchFiveYearArchiveWeather(district)
                .onSuccess { map ->
                    if (map.isNotEmpty()) {
                        archiveCache[district.name] = map
                        if (context != null) OpenMeteoDiskCache.saveArchive(context.applicationContext, district.name, map)
                    }
                    if (_selectedDistrict.value.name == district.name) {
                        _activeArchiveMap.value = map
                        _archiveWeatherState.value = ArchiveWeatherUiState.Success(map.size, district.name)
                    }
                }
                .onFailure { e ->
                    Log.w(TAG, "Open-Meteo 5Y archive fetch failed", e)
                    val diskFallback = context?.let { OpenMeteoDiskCache.loadArchive(it.applicationContext, district.name) }
                    if (diskFallback != null && diskFallback.isNotEmpty()) {
                        archiveCache[district.name] = diskFallback
                        if (_selectedDistrict.value.name == district.name) {
                            _activeArchiveMap.value = diskFallback
                            _archiveWeatherState.value = ArchiveWeatherUiState.Success(diskFallback.size, district.name)
                        }
                    } else if (_selectedDistrict.value.name == district.name) {
                        _archiveWeatherState.value = ArchiveWeatherUiState.Error(
                            "5Y archive weather offline; using seasonal baseline."
                        )
                    }
                }
        }
    }

    private fun buildGroundedContext(): String {
        val snap = analytics.value
        val fy = snap.fiveYear
        val w = (weatherState.value as? WeatherUiState.Success)?.weather
        val fc = snap.forecast
        val compLine = snap.districtComparison.joinToString(", ") { "${it.first}: ₹${"%.0f".format(it.second)}/q" }
        val bmLine = fc.benchmarks.joinToString(" | ") { "${it.modelName}: MAE ₹${"%.0f".format(it.mae)}, RMSE ₹${"%.0f".format(it.rmse)}, sMAPE ${"%.1f".format(it.smapePct)}%" }
        val topCropsLine = nextYearRecommendations.value.take(3).joinToString(" | ") {
            "${it.crop.name}: score ${"%.0f".format(it.suitabilityScore)}/100, proj ₹${"%.0f".format(it.projectedNextYearAvg)}/q (${"%+.1f".format(it.expectedUpsidePct)}% vs 5Y avg, peaks ${AgriReferenceData.monthShort(it.bestSellingMonth)})"
        }
        val arrText = if (snap.latestPoint?.arrivalsAvailable == true) {
            "${"%.1f".format(snap.latestPoint.arrivalsTonnes)} t"
        } else {
            "Arrival data unavailable"
        }
        val sdText = if (snap.supplyDemand.quadrant == "UNAVAILABLE") {
            "Arrival data unavailable"
        } else {
            "${snap.supplyDemand.signalTitle} (Supply Index ${"%.2f".format(snap.supplyDemand.supplyIndex)}, 7d price trend ${"%.1f".format(snap.supplyDemand.priceTrendPct)}%)"
        }
        val refreshStatus = _lastAgmarknetRefreshMs.value?.let { ts ->
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            "Last AGMARKNET sync: ${fmt.format(Date(ts))}${if (_lastFetchMeta.value?.fromCache == true) " (cached)" else ""}"
        } ?: if (dataGovRepo.isKeyConfigured()) "AGMARKNET sync pending" else "Pending DATA_GOV_API_KEY configuration"
        return buildString {
            appendLine("State: ${snap.state.displayName}, District: ${snap.district.name}, Mandi Yard: ${snap.mandi}, Crop: ${snap.crop.name}")
            appendLine("Data Source Type: ${snap.latestPoint?.sourceType?.name ?: "SYNTHETIC_DEMO"} (${snap.latestPoint?.source ?: "REFERENCE_5Y_SERIES"}) | Official rows in view: ${snap.series.count { it.sourceType.isOfficial }} / ${snap.series.size} | User Imported (USER_IMPORTED): ${snap.userObsCount} | Real Open-Meteo 5Y archive weather days: ${snap.archiveWeatherCount} | $refreshStatus")
            appendLine("Latest modal price: ₹${"%.0f".format(snap.latestPoint?.modalPrice ?: 0.0)}/q (${"%.1f".format(snap.dailyChangePct)}% daily change) on ${snap.latestPoint?.date} | Arrivals: $arrText")
            appendLine("Note: Any row tagged SYNTHETIC_DEMO is an illustrative reference baseline, NOT an official mandi price quote.")
            appendLine("5-Year Summary (${fy.totalDaysCount} daily rows): avg ₹${"%.0f".format(fy.fiveYearAvg)}, range ₹${"%.0f".format(fy.fiveYearMin)}–₹${"%.0f".format(fy.fiveYearMax)}, CAGR ${"%+.1f".format(fy.cagrPct)}%")
            appendLine("Seasonality: Best selling month ${AgriReferenceData.monthShort(fy.bestSellingMonth)}, Lowest month ${AgriReferenceData.monthShort(fy.lowestPriceMonth)}")
            appendLine("Year-5 Holdout Backtest (trained on Y1–Y4): MAE ₹${"%.0f".format(fy.backtestMae)}, RMSE ₹${"%.0f".format(fy.backtestRmse)}, sMAPE ${"%.1f".format(fy.backtestSmapePct)}%")
            appendLine("Next-Year Projected Avg: ₹${"%.0f".format(fy.nextYearProjectedAvg)}/q (band ₹${"%.0f".format(fy.nextYearLow)}–₹${"%.0f".format(fy.nextYearHigh)})")
            if (topCropsLine.isNotBlank()) {
                appendLine("Top 3 Recommended Next-Year Crops (${_seasonFilter.value}): $topCropsLine")
            }
            appendLine("Series stats (n=${snap.stats.count}): mean ₹${"%.0f".format(snap.stats.mean)}, median ₹${"%.0f".format(snap.stats.median)}, mode ₹${"%.0f".format(snap.stats.mode)}, std ₹${"%.0f".format(snap.stats.stdDev)}, CV ${"%.1f".format(snap.stats.coeffOfVariationPct)}%, IQR ₹${"%.0f".format(snap.stats.iqr)}, kurtosis ${"%.2f".format(snap.stats.kurtosis)}")
            appendLine("Supply-Demand: $sdText")
            appendLine("Correlations: Price-Arrivals r=${"%.2f".format(snap.priceArrivalReg.pearsonR)}, Price-Rain r=${"%.2f".format(snap.priceRainReg.pearsonR)}, Price-Temp r=${"%.2f".format(snap.priceTempReg.pearsonR)}")
            appendLine("${snap.state.shortCode} district prices today: $compLine")
            appendLine("Short-term Forecast (${fc.horizonDays}d): ${fc.trendDirection} (${"%.1f".format(fc.expectedChangePct)}%), end est ₹${"%.0f".format(fc.points.lastOrNull()?.predicted ?: 0.0)} (band ₹${"%.0f".format(fc.points.lastOrNull()?.lowerBound ?: 0.0)}–₹${"%.0f".format(fc.points.lastOrNull()?.upperBound ?: 0.0)})")
            appendLine("Walk-forward benchmarks: $bmLine")
            if (w != null) {
                val mode = if (w.fromCache) "Cached Forecast" else "Live Forecast"
                appendLine("Open-Meteo $mode (${w.observedAt}): ${w.tempC}°C, humidity ${w.humidityPct}%, rain ${w.precipitationMm}mm, wind ${w.windKmh} km/h")
            }
            val procCtx = _procurementSummary.value
            if (procCtx.isNotBlank()) {
                appendLine(procCtx)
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

    fun setAiReasoningMode(mode: AiReasoningMode) {
        _aiReasoningMode.value = mode
    }

    fun generateInstantPlot(type: ChatChartType) {
        val snap = analytics.value
        val spec = ChatChartEngine.buildSpec(
            type = type,
            snapshot = snap,
            quant = quantAnalytics.value,
            nextYearRecs = nextYearRecommendations.value
        )
        _chatMessages.value = _chatMessages.value + ChatBubble(
            id = nextMsgId++,
            fromUser = false,
            text = "${type.label} generated from live ${snap.crop.name} (${snap.district.name}) data. Switch plot types anytime using the chips below the chart.",
            charts = listOf(spec),
            modelBadge = "Live Visual Engine"
        )
    }

    fun generateAllPlotsShowcase() {
        val snap = analytics.value
        val specs = ChatChartEngine.buildCharts(
            types = ChatChartType.entries.toList(),
            snapshot = snap,
            quant = quantAnalytics.value,
            nextYearRecs = nextYearRecommendations.value
        )
        _chatMessages.value = _chatMessages.value + ChatBubble(
            id = nextMsgId++,
            fromUser = false,
            text = "Generated all ${specs.size} visualizations for ${snap.crop.name} (${snap.mandi}, ${snap.district.name}): Line, Area, Bar, Ranked Horizontal Bar, Donut, Scatter + OLS Trendline, 5-Year Box & Whisker, Histogram, and Radar Scorecard.",
            charts = specs,
            modelBadge = "All-Plots Visual Suite"
        )
    }

    fun switchChartTypeInMessage(messageId: Long, chartIndex: Int, nextType: ChatChartType) {
        val newSpec = ChatChartEngine.buildSpec(
            type = nextType,
            snapshot = analytics.value,
            quant = quantAnalytics.value,
            nextYearRecs = nextYearRecommendations.value
        )
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id != messageId || chartIndex !in msg.charts.indices) msg
            else {
                val updated = msg.charts.toMutableList()
                updated[chartIndex] = newSpec
                msg.copy(charts = updated)
            }
        }
    }

    fun sendChatMessage(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _chatBusy.value) return
        val mode = _aiReasoningMode.value
        _chatError.value = null
        _chatBusy.value = true
        _chatStreaming.value = ""
        _chatMessages.value = _chatMessages.value + ChatBubble(nextMsgId++, true, trimmed)

        viewModelScope.launch {
            try {
                // Fast keyword check for instant visual intent; Gemini NLP handles free-form prompts
                val intentTypes = if (mode == AiReasoningMode.FAST) {
                    ChatChartEngine.detectKeywordIntents(trimmed)
                } else {
                    geminiAi.classifyVisualIntent(trimmed)
                }
                val charts = if (intentTypes.isNotEmpty()) {
                    ChatChartEngine.buildCharts(
                        types = intentTypes,
                        snapshot = analytics.value,
                        quant = quantAnalytics.value,
                        nextYearRecs = nextYearRecommendations.value
                    )
                } else emptyList()

                val reply = geminiAi.streamAssistantChat(
                    history = chatHistory.toList(),
                    groundedContext = buildGroundedContext(),
                    userQuestion = trimmed,
                    languageCode = languageCode.value,
                    reasoningMode = mode,
                    onPartial = { partial -> _chatStreaming.value = partial }
                )
                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    _chatMessages.value = _chatMessages.value + ChatBubble(
                        id = nextMsgId++,
                        fromUser = false,
                        text = reply,
                        charts = charts,
                        modelBadge = "${mode.badge} • ${mode.modelLabel}"
                    )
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

    fun scanSoilHealthCard(bitmap: Bitmap) {
        viewModelScope.launch {
            _soilScanState.value = AiTaskState.Loading
            try {
                val res = geminiAi.scanSoilHealthCard(bitmap)
                _soilScanState.value = AiTaskState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Soil card scan timed out", e)
                _soilScanState.value = AiTaskState.Error("Soil card scan timed out. Retry with a clearer photo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Soil card scan failed", e)
                _soilScanState.value = AiTaskState.Error(e.localizedMessage ?: "Could not read soil card photo.")
            }
        }
    }

    fun resetSoilScan() {
        _soilScanState.value = AiTaskState.Idle
    }

    fun updateMandiRankParams(qty: Double, ratePerKmPerQ: Double, includeBothStates: Boolean) {
        _mandiRankParams.value = MandiRankParams(
            qtyQuintals = qty.coerceIn(1.0, 5000.0),
            ratePerKmPerQ = ratePerKmPerQ.coerceIn(0.0, 10.0),
            commissionPct = _mandiRankParams.value.commissionPct,
            includeBothStates = includeBothStates
        )
    }

    fun loadCachedCsv(context: Context) {
        viewModelScope.launch {
            val cached = CsvImporter.loadCached(context.applicationContext)
            if (cached.isNotEmpty()) {
                _importedCsvRecords.value = cached
            }
        }
    }

    private val _lastImportMeta = MutableStateFlow(Pair(0, 0)) // (duplicates, missingValues)

    val dataQualityReport: StateFlow<DataQualityReport> = combine(
        analytics,
        _lastImportMeta
    ) { snap, meta ->
        DataQualityAnalyzer.analyze(
            series = snap.series,
            csvDuplicates = meta.first,
            csvMissingValues = meta.second,
            weatherCoveredDays = snap.archiveWeatherCount
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            DataQualityAnalyzer.analyze(emptyList())
        )

    val isolationAnomalies: StateFlow<List<IsolationAnomaly>> = analytics.map { snap ->
        IsolationForestDetector.detect(snap.series.takeLast(365))
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val forecastExplanation: StateFlow<FarmerExplanation> = combine(
        analytics,
        dataQualityReport
    ) { snap, qr ->
        ExplainabilityEngine.explainForecast(
            cropName = snap.crop.name,
            cropNameTe = snap.crop.teluguName,
            forecast = snap.forecast,
            supplyDemand = snap.supplyDemand,
            dataQuality = qr
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            ExplainabilityEngine.explainForecast(
                cropName = defaultCropFallbackName(),
                cropNameTe = defaultCropFallbackNameTe(),
                forecast = initialSnapshot().forecast,
                supplyDemand = initialSnapshot().supplyDemand,
                dataQuality = DataQualityAnalyzer.analyze(emptyList())
            )
        )

    private fun defaultCropFallbackName(): String = AgriReferenceData.commodities.first().name
    private fun defaultCropFallbackNameTe(): String = AgriReferenceData.commodities.first().teluguName

    fun importCsvFromUri(context: Context, uri: Uri, displayName: String = "agmarknet.csv") {
        if (_importingCsv.value) return
        viewModelScope.launch {
            _importingCsv.value = true
            CsvImporter.importFromUri(context.applicationContext, uri, displayName)
                .onSuccess { summary ->
                    _importedCsvRecords.value = summary.records
                    _lastImportMeta.value = summary.duplicateRows to summary.missingValues
                    val extras = buildString {
                        if (summary.skippedRows > 0) append(", ${summary.skippedRows} skipped")
                        if (summary.duplicateRows > 0) append(", ${summary.duplicateRows} deduped")
                    }
                    _feedbackMessage.value = "Imported ${summary.records.size} official mandi rows$extras."
                }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Could not parse selected CSV."
                }
            _importingCsv.value = false
        }
    }

    fun importXlsxFromUri(context: Context, uri: Uri, displayName: String = "agmarknet.xlsx") {
        if (_importingCsv.value) return
        viewModelScope.launch {
            _importingCsv.value = true
            XlsxImporter.importFromUri(context.applicationContext, uri, displayName)
                .onSuccess { summary ->
                    _importedCsvRecords.value = summary.records
                    _lastImportMeta.value = summary.duplicateRows to summary.missingValues
                    val extras = buildString {
                        if (summary.skippedRows > 0) append(", ${summary.skippedRows} skipped")
                        if (summary.duplicateRows > 0) append(", ${summary.duplicateRows} deduped")
                    }
                    _feedbackMessage.value = "Imported ${summary.records.size} rows from Excel (.xlsx)$extras."
                }
                .onFailure { err ->
                    _syncError.value = err.localizedMessage ?: "Could not parse selected .xlsx file."
                }
            _importingCsv.value = false
        }
    }

    fun exportXlsxToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val series = analytics.value.series
            XlsxExporter.exportSeriesToUri(context.applicationContext, uri, series)
                .onSuccess { count -> _feedbackMessage.value = "Exported $count rows to Excel (.xlsx)." }
                .onFailure { err -> _syncError.value = "XLSX export failed: ${err.localizedMessage ?: "Storage error"}" }
        }
    }

    fun exportPdfReportToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val snap = analytics.value
            val qr = dataQualityReport.value
            val isoCount = isolationAnomalies.value.size
            PdfReportExporter.exportMarketReportPdf(
                context = context.applicationContext,
                uri = uri,
                crop = snap.crop,
                district = snap.district,
                mandi = snap.mandi,
                stats = snap.stats,
                supplyDemand = snap.supplyDemand,
                qualityReport = qr,
                forecast = snap.forecast,
                anomalies = snap.anomalies,
                isolationCount = isoCount
            ).onSuccess {
                _feedbackMessage.value = "Exported PDF Market & Data Quality Brief."
            }.onFailure { err ->
                _syncError.value = "PDF export failed: ${err.localizedMessage ?: "Storage error"}"
            }
        }
    }

    fun clearImportedCsv(context: Context) {
        viewModelScope.launch {
            CsvImporter.clearCached(context.applicationContext)
            _importedCsvRecords.value = emptyList()
            _lastImportMeta.value = 0 to 0
            _feedbackMessage.value = "Cleared imported CSV/Excel data."
        }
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

    fun refreshKccQueries(state: TargetState = _selectedState.value, force: Boolean = false) {
        if (!dataGovRepo.isKeyConfigured()) {
            _kccState.value = KccUiState.MissingKey
            return
        }
        val cached = kccCache[state]
        if (!force && cached != null) {
            _kccState.value = KccUiState.Success(cached, state.displayName)
            return
        }
        viewModelScope.launch {
            _kccState.value = KccUiState.Loading
            dataGovRepo.fetchKccQueries(state)
                .onSuccess { rows ->
                    kccCache[state] = rows
                    if (_selectedState.value == state) {
                        _kccState.value = KccUiState.Success(rows, state.displayName)
                    }
                }
                .onFailure { err ->
                    if (_selectedState.value == state) {
                        _kccState.value = if (err is MissingDataGovKeyException) {
                            KccUiState.MissingKey
                        } else {
                            KccUiState.Error(err.localizedMessage ?: "Failed to load KCC queries.")
                        }
                    }
                }
        }
    }

    fun loadCachedAgmarknet(context: Context, state: TargetState = _selectedState.value) {
        viewModelScope.launch {
            val batch = AgmarknetDiskCache.load(context.applicationContext, state) ?: return@launch
            if (batch.records.isNotEmpty()) {
                agmarknetCache[state] = batch.records
                _lastFetchMeta.value = batch
                _lastAgmarknetRefreshMs.value = batch.fetchedAtEpochMs
                if (_selectedState.value == state) {
                    _activeAgmarknetList.value = batch.records
                    _agmarknetState.value = AgmarknetUiState.Success(batch.records.size, state.displayName)
                }
            }
        }
    }

    fun refreshAgmarknetPrices(
        state: TargetState = _selectedState.value,
        force: Boolean = false,
        context: Context? = null
    ) {
        if (!dataGovRepo.isKeyConfigured()) {
            _agmarknetState.value = AgmarknetUiState.MissingKey
            return
        }
        val cached = agmarknetCache[state]
        if (!force && cached != null) {
            _activeAgmarknetList.value = cached
            _agmarknetState.value = AgmarknetUiState.Success(cached.size, state.displayName)
            return
        }
        viewModelScope.launch {
            _agmarknetState.value = AgmarknetUiState.Loading
            dataGovRepo.fetchAgmarknetBatch(state)
                .onSuccess { batch ->
                    agmarknetCache[state] = batch.records
                    _lastFetchMeta.value = batch
                    _lastAgmarknetRefreshMs.value = batch.fetchedAtEpochMs
                    if (context != null) {
                        AgmarknetDiskCache.save(context.applicationContext, state, batch)
                    }
                    if (_selectedState.value == state) {
                        _activeAgmarknetList.value = batch.records
                        _agmarknetState.value = AgmarknetUiState.Success(batch.records.size, state.displayName)
                    }
                }
                .onFailure { err ->
                    if (_selectedState.value == state) {
                        _agmarknetState.value = if (err is MissingDataGovKeyException) {
                            AgmarknetUiState.MissingKey
                        } else {
                            AgmarknetUiState.Error(err.localizedMessage ?: "Failed to load live mandi prices.")
                        }
                    }
                }
        }
    }

    fun refreshAdminClaim() {
        viewModelScope.launch {
            _isAdminUser.value = repository.checkAdminClaim()
        }
    }

    fun saveUserProfile(
        displayName: String,
        role: String,
        district: String,
        contactRef: String,
        preferredLanguage: String
    ) {
        viewModelScope.launch {
            repository.saveUserProfile(
                UserProfile(
                    displayName = displayName,
                    role = role,
                    district = district,
                    contactRef = contactRef,
                    preferredLanguage = preferredLanguage
                )
            ).onSuccess {
                _feedbackMessage.value = "Profile saved ($role)."
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Could not save profile."
            }
        }
    }

    fun addEnquiry(
        crop: String,
        district: String,
        counterpartyName: String,
        qtyQuintals: Double,
        offeredPrice: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addEnquiry(
                ProduceEnquiry(
                    listingCrop = crop,
                    district = district,
                    counterpartyName = counterpartyName,
                    quantityQuintals = qtyQuintals,
                    offeredPricePerQuintal = offeredPrice,
                    status = "pending",
                    notes = notes
                )
            ).onSuccess {
                _feedbackMessage.value = "Produce enquiry recorded."
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Could not record enquiry."
            }
        }
    }

    fun advanceEnquiryStatus(enquiryId: String, nextStatus: String) {
        viewModelScope.launch {
            repository.updateEnquiryStatus(enquiryId, nextStatus)
                .onSuccess { _feedbackMessage.value = "Enquiry marked $nextStatus." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Status update failed." }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri, scope: CsvExportScope) {
        if (_exportingCsv.value) return
        viewModelScope.launch {
            _exportingCsv.value = true
            CsvExporter.exportToUri(
                context = context.applicationContext,
                uri = uri,
                scope = scope,
                state = _selectedState.value,
                district = _selectedDistrict.value,
                mandi = _selectedMandi.value,
                crop = _selectedCrop.value,
                userObservations = userObservations.value,
                archiveWeatherByDate = _activeArchiveMap.value,
                liveAgmarknetRecords = _activeAgmarknetList.value
            ).onSuccess { count ->
                _feedbackMessage.value = "Exported $count daily rows (2021–2026) to CSV."
            }.onFailure { err ->
                Log.e(TAG, "CSV export failed", err)
                _syncError.value = "CSV export failed: ${err.localizedMessage ?: "Storage error"}"
            }
            _exportingCsv.value = false
        }
    }

    fun exportPowerBiZip(context: Context, uri: Uri, scope: PowerBiExportScope) {
        if (_exportingPowerBi.value) return
        viewModelScope.launch {
            _exportingPowerBi.value = true
            PowerBiExporter.exportStarSchemaZip(
                context = context.applicationContext,
                uri = uri,
                scope = scope,
                state = _selectedState.value,
                district = _selectedDistrict.value,
                mandi = _selectedMandi.value,
                crop = _selectedCrop.value,
                userObservations = userObservations.value,
                archiveWeatherByDate = _activeArchiveMap.value,
                liveAgmarknetRecords = _activeAgmarknetList.value,
                importedCsvRecords = _importedCsvRecords.value
            ).onSuccess { count ->
                _feedbackMessage.value = "Exported Power BI ZIP ($count fact rows + 3 dims + DAX)."
            }.onFailure { err ->
                Log.e(TAG, "Power BI ZIP export failed", err)
                _syncError.value = "Power BI export failed: ${err.localizedMessage ?: "Storage error"}"
            }
            _exportingPowerBi.value = false
        }
    }

    fun pushPowerBiTick(pushUrl: String) {
        if (_pushingPowerBi.value) return
        viewModelScope.launch {
            _pushingPowerBi.value = true
            PowerBiExporter.pushLiveTick(
                pushUrl = pushUrl,
                snapshot = analytics.value,
                quant = quantAnalytics.value
            ).onSuccess {
                _feedbackMessage.value = "Pushed live snapshot to Power BI Service."
            }.onFailure { err ->
                _syncError.value = err.localizedMessage ?: "Power BI live push failed."
            }
            _pushingPowerBi.value = false
        }
    }

    fun addCropCycle(
        crop: String, district: String, season: String, sowingDate: String,
        areaHa: Double, expectedYieldQ: Double, notes: String
    ) {
        viewModelScope.launch {
            repository.addCropCycle(
                CropCycle(
                    crop = crop, district = district, season = season, sowingDate = sowingDate,
                    areaHectares = areaHa, expectedYieldQuintals = expectedYieldQ,
                    status = "active", notes = notes
                )
            ).onSuccess { _feedbackMessage.value = "Crop cycle added to calendar." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Could not save crop cycle." }
        }
    }

    fun advanceCropCycleStatus(cycleId: String, nextStatus: String) {
        viewModelScope.launch {
            repository.updateCropCycleStatus(cycleId, nextStatus)
                .onSuccess { _feedbackMessage.value = "Crop marked $nextStatus." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Status update failed." }
        }
    }

    fun addFarmExpense(crop: String, category: String, amount: Double, date: String, notes: String) {
        viewModelScope.launch {
            repository.addFarmExpense(
                FarmExpense(crop = crop, category = category, amount = amount, expenseDate = date, notes = notes)
            ).onSuccess { _feedbackMessage.value = "Expense logged (₹${"%.0f".format(amount)})." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Could not save expense." }
        }
    }

    fun addBuyerRequirement(
        companyName: String, crop: String, district: String,
        requiredQtyQ: Double, offeredPrice: Double, contactRef: String,
        verificationStatus: String, notes: String
    ) {
        viewModelScope.launch {
            repository.addBuyerRequirement(
                BuyerRequirement(
                    companyName = companyName, crop = crop, district = district,
                    requiredQtyQuintals = requiredQtyQ, offeredPricePerQuintal = offeredPrice,
                    contactRef = contactRef, verificationStatus = verificationStatus, notes = notes
                )
            ).onSuccess { _feedbackMessage.value = "Buyer requirement saved." }
                .onFailure { _syncError.value = it.localizedMessage ?: "Could not save buyer inquiry." }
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
