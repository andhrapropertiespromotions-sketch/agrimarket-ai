package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AgriNotificationHelper
import com.example.core.AgriRefreshScheduler
import com.example.core.BilingualStrings
import com.example.core.LanguagePreferences
import com.example.core.SecurityShieldManager
import com.example.core.SecurityShieldState
import com.example.core.VoiceSpeaker
import com.example.core.configureAppCheck
import com.example.data.FirestoreRepository
import com.example.ui.AgriMarketViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.components.ProfileRoleDialog
import com.example.ui.components.SecurityDashboardSheet
import com.example.ui.components.SecurityLockOverlay
import com.example.ui.procurement.ProcurementScreen
import com.example.ui.procurement.ProcurementUiState
import com.example.ui.procurement.ProcurementViewModel
import com.example.ui.screens.AiLabScreen
import com.example.ui.screens.HealthScreen
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SellScreen
import com.example.ui.theme.AgriMarketTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavItem(
    val label: String,
    val icon: ImageVector,
    val tag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val securityState by SecurityShieldManager.state.collectAsStateWithLifecycle()

            // Genuine FLAG_SECURE screenshot & app-switcher protection toggle
            LaunchedEffect(securityState.screenShieldEnabled) {
                if (securityState.screenShieldEnabled) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            AgriMarketTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AgriMarketRoot(securityState = securityState)
                }
            }
        }
    }
}

@Composable
private fun AgriMarketRoot(securityState: SecurityShieldState) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val languagePrefs = remember(context) { LanguagePreferences(context) }
    val languageCode by languagePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = "en")

    // Immediate startup scan + periodic 15s runtime monitor while the app is visible
    LaunchedEffect(lifecycleOwner, securityState.monitorEnabled) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            SecurityShieldManager.runSecurityAudit(context, reason = "App open check")
            while (securityState.monitorEnabled) {
                delay(15_000L)
                SecurityShieldManager.runSecurityAudit(context, reason = "Background monitor")
            }
        }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentUser == null) {
            AuthScreen(
                languageCode = languageCode,
                onToggleLanguage = {
                    scope.launch {
                        languagePrefs.setLanguage(if (languageCode == "te") "en" else "te")
                    }
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = currentUser!!.uid
            key(uid) {
                MainWorkspace(
                    uid = uid,
                    userEmail = currentUser?.email ?: "",
                    languagePrefs = languagePrefs,
                    securityState = securityState
                )
            }
        }

        // Full-screen lock overlay shielding the entire app on active threat or drill
        if (securityState.isLocked) {
            SecurityLockOverlay(
                state = securityState,
                onResolveAndUnlock = {
                    scope.launch { SecurityShieldManager.resolveAndVerify(context) }
                },
                onRescanOnly = {
                    scope.launch { SecurityShieldManager.runSecurityAudit(context, reason = "Manual re-scan") }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainWorkspace(
    uid: String,
    userEmail: String,
    languagePrefs: LanguagePreferences,
    securityState: SecurityShieldState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val voiceSpeaker = remember(context) { VoiceSpeaker(context) }
    DisposableEffect(voiceSpeaker) {
        onDispose { voiceSpeaker.release() }
    }

    val viewModel: AgriMarketViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                AgriMarketViewModel(
                    repository = FirestoreRepository(context.applicationContext),
                    languagePrefs = languagePrefs
                )
            }
        }
    )

    val procurementViewModel: ProcurementViewModel = viewModel(
        key = "procurement_$uid"
    )
    val procurementUiState by procurementViewModel.uiState.collectAsStateWithLifecycle()

    val languageCode by viewModel.languageCode.collectAsStateWithLifecycle()
    val strings = remember(languageCode) { BilingualStrings(languageCode) }
    val snapshot by viewModel.analytics.collectAsStateWithLifecycle()
    val horizon by viewModel.forecastHorizon.collectAsStateWithLifecycle()
    val seasonFilter by viewModel.seasonFilter.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val archiveWeatherState by viewModel.archiveWeatherState.collectAsStateWithLifecycle()
    val kccState by viewModel.kccState.collectAsStateWithLifecycle()
    val agmarknetState by viewModel.agmarknetState.collectAsStateWithLifecycle()
    val nextYearRecs by viewModel.nextYearRecommendations.collectAsStateWithLifecycle()
    val briefState by viewModel.marketBriefState.collectAsStateWithLifecycle()
    val userObs by viewModel.userObservations.collectAsStateWithLifecycle()
    val listings by viewModel.listings.collectAsStateWithLifecycle()
    val soilReports by viewModel.soilReports.collectAsStateWithLifecycle()
    val insuranceDrafts by viewModel.insuranceDrafts.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val smartAlerts by viewModel.smartAlerts.collectAsStateWithLifecycle()
    val bestMandis by viewModel.bestMandis.collectAsStateWithLifecycle()
    val mandiQty by viewModel.mandiQtyQuintals.collectAsStateWithLifecycle()
    val mandiRate by viewModel.mandiTransportRate.collectAsStateWithLifecycle()
    val mandiBothStates by viewModel.mandiIncludeBothStates.collectAsStateWithLifecycle()
    val cropCycles by viewModel.cropCycles.collectAsStateWithLifecycle()
    val farmExpenses by viewModel.farmExpenses.collectAsStateWithLifecycle()
    val buyerRequirements by viewModel.buyerRequirements.collectAsStateWithLifecycle()
    val leafState by viewModel.leafDiagnosisState.collectAsStateWithLifecycle()
    val soilScanState by viewModel.soilScanState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreaming by viewModel.chatStreaming.collectAsStateWithLifecycle()
    val chatBusy by viewModel.chatBusy.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val aiReasoningMode by viewModel.aiReasoningMode.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val exportingCsv by viewModel.exportingCsv.collectAsStateWithLifecycle()
    val exportingPowerBi by viewModel.exportingPowerBi.collectAsStateWithLifecycle()
    val pushingPowerBi by viewModel.pushingPowerBi.collectAsStateWithLifecycle()
    val quantAnalytics by viewModel.quantAnalytics.collectAsStateWithLifecycle()
    val importingCsv by viewModel.importingCsv.collectAsStateWithLifecycle()
    val importedCsvRecords by viewModel.importedCsvRecords.collectAsStateWithLifecycle()
    val dataQualityReport by viewModel.dataQualityReport.collectAsStateWithLifecycle()
    val isolationAnomalies by viewModel.isolationAnomalies.collectAsStateWithLifecycle()
    val userProfiles by viewModel.userProfiles.collectAsStateWithLifecycle()
    val enquiries by viewModel.enquiries.collectAsStateWithLifecycle()
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val lastAgmarknetRefreshMs by viewModel.lastAgmarknetRefreshMs.collectAsStateWithLifecycle()
    val lastFetchMeta by viewModel.lastFetchMeta.collectAsStateWithLifecycle()
    val forecastExplanation by viewModel.forecastExplanation.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully; helper checks grant status before posting */ }

    LaunchedEffect(Unit) {
        AgriNotificationHelper.ensureChannels(context)
        AgriRefreshScheduler.schedulePeriodicRefresh(context)
        viewModel.loadCachedCsv(context)
        viewModel.loadCachedAgmarknet(context)
        viewModel.loadCachedWeather(context)
        viewModel.refreshAdminClaim()
        procurementViewModel.ensureLoaded(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AgriNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(procurementUiState) {
        if (procurementUiState is ProcurementUiState.Ready) {
            viewModel.updateProcurementSummary(procurementViewModel.buildAiContext())
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback, syncError) {
        val msg = feedback ?: syncError
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var marketInitialMode by remember { mutableIntStateOf(0) }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showProcurement by remember { mutableStateOf(false) }
    var showNavMenu by remember { mutableStateOf(false) }
    val navItems = remember(languageCode) {
        listOf(
            NavItem(strings.tabOverview, Icons.Rounded.Dashboard, "nav_overview"),
            NavItem(strings.tabMarket, Icons.Rounded.ShowChart, "nav_market"),
            NavItem(strings.tabLab, Icons.Rounded.AutoAwesome, "nav_lab"),
            NavItem(strings.tabHealth, Icons.Rounded.Eco, "nav_health"),
            NavItem(strings.tabSell, Icons.Rounded.Storefront, "nav_sell")
        )
    }

    if (showProcurement) {
        ProcurementScreen(
            viewModel = procurementViewModel,
            isAdminUser = isAdminUser,
            strings = strings,
            onBack = { showProcurement = false },
            onSummaryUpdated = viewModel::updateProcurementSummary
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        Box {
                            IconButton(
                                onClick = { showNavMenu = true },
                                modifier = Modifier.testTag("nav_procurement")
                            ) {
                                Icon(
                                    Icons.Rounded.Menu,
                                    contentDescription = strings.procMenuTitle,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showNavMenu,
                                onDismissRequest = { showNavMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.procMenuTitle) },
                                    leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                                    onClick = {
                                        showNavMenu = false
                                        showProcurement = true
                                    },
                                    modifier = Modifier.testTag("menu_apmarkfed_procurement")
                                )
                            }
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.foundation.Image(
                                painter = painterResource(id = R.drawable.ic_agrimarket_mark_1798045827133),
                                contentDescription = "AgriMarket AI logo",
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(7.dp))
                            )
                            Column {
                                Text("AgriMarket AI", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                if (userEmail.isNotBlank()) {
                                    Text(
                                        userEmail.substringBefore("@"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier.testTag("profile_role_button")
                        ) {
                            Icon(
                                Icons.Rounded.AccountCircle,
                                contentDescription = strings.profileRoleTitle
                            )
                        }
                        IconButton(
                            onClick = { showSecuritySheet = true },
                            modifier = Modifier.testTag("security_shield_button")
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = "Open Security Shield",
                                tint = when {
                                    securityState.isLocked || securityState.score < 55 -> MaterialTheme.colorScheme.error
                                    securityState.score < 80 -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        TextButton(
                            onClick = { viewModel.toggleLanguage() },
                            modifier = Modifier.testTag("app_language_toggle")
                        ) {
                            Icon(Icons.Rounded.Translate, contentDescription = "Toggle Telugu/English", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (languageCode == "te") "EN" else "తె")
                        }
                        IconButton(
                            onClick = { performSignOut(credentialManager, scope) },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEachIndexed { idx, item ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        navItems.forEachIndexed { idx, item ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                        NavigationRailItem(
                            selected = false,
                            onClick = { showProcurement = true },
                            icon = { Icon(Icons.Rounded.Inventory2, contentDescription = strings.procMenuTitle) },
                            label = { Text(strings.pick("Procurement", "సేకరణ"), maxLines = 1) },
                            modifier = Modifier.testTag("rail_apmarkfed_procurement")
                        )
                    }
                }

                when (selectedTab) {
                    0 -> OverviewScreen(
                        snapshot = snapshot,
                        weatherState = weatherState,
                        marketBriefState = briefState,
                        topRecommendation = nextYearRecs.firstOrNull(),
                        alerts = alerts,
                        smartAlerts = smartAlerts,
                        strings = strings,
                        onSelectState = viewModel::selectState,
                        onSelectCrop = viewModel::selectCrop,
                        onSelectDistrict = viewModel::selectDistrict,
                        onSelectMandi = viewModel::selectMandi,
                        onOpenFiveYear = {
                            marketInitialMode = 1
                            selectedTab = 1
                        },
                        onOpenNextYear = {
                            marketInitialMode = 2
                            selectedTab = 1
                        },
                        onRefreshWeather = { viewModel.refreshWeather(context = context) },
                        onGenerateBrief = viewModel::generateMarketBrief,
                        onSpeakText = { voiceSpeaker.speak(it, languageCode) },
                        onAddAlert = viewModel::addPriceAlert,
                        onToggleAlert = viewModel::toggleAlert,
                        onDeleteAlert = { viewModel.deleteItem("alerts", it) }
                    )
                    1 -> MarketScreen(
                        snapshot = snapshot,
                        horizonDays = horizon,
                        seasonFilter = seasonFilter,
                        archiveWeatherState = archiveWeatherState,
                        agmarknetState = agmarknetState,
                        exportingCsv = exportingCsv,
                        importingCsv = importingCsv,
                        importedCsvTotalRows = importedCsvRecords.size,
                        bestMandis = bestMandis,
                        mandiQtyQuintals = mandiQty,
                        mandiTransportRate = mandiRate,
                        mandiBothStates = mandiBothStates,
                        nextYearRecs = nextYearRecs,
                        userObservations = userObs,
                        strings = strings,
                        initialMode = marketInitialMode,
                        onSelectState = viewModel::selectState,
                        onSelectCrop = viewModel::selectCrop,
                        onSelectDistrict = viewModel::selectDistrict,
                        onSelectMandi = viewModel::selectMandi,
                        onSelectHorizon = viewModel::selectHorizon,
                        onSelectSeason = viewModel::selectSeasonFilter,
                        onRefreshArchiveWeather = { viewModel.refreshArchiveWeather(force = true, context = context) },
                        onRefreshAgmarknet = { viewModel.refreshAgmarknetPrices(force = true, context = context) },
                        onUpdateMandiRankParams = viewModel::updateMandiRankParams,
                        onAskGeminiAboutCrop = { rec ->
                            viewModel.selectCrop(rec.crop)
                            val prompt = "Based on the past 5 years in ${snapshot.district.name}, ${snapshot.state.displayName} (${snapshot.mandi}), why is ${rec.crop.name} ranked top for next year with a projected average of ₹${"%.0f".format(rec.projectedNextYearAvg)}/q and suitability score ${"%.0f".format(rec.suitabilityScore)}/100? Also share practical sowing & selling-month advice."
                            viewModel.sendChatMessage(prompt)
                            selectedTab = 2
                        },
                        onExportCsv = { uri, exportScope ->
                            viewModel.exportCsvToUri(context, uri, exportScope)
                        },
                        onImportCsv = { uri ->
                            viewModel.importCsvFromUri(context, uri)
                        },
                        onClearImportedCsv = {
                            viewModel.clearImportedCsv(context)
                        },
                        dataQualityReport = dataQualityReport,
                        isolationAnomalyCount = isolationAnomalies.size,
                        onImportXlsx = { uri -> viewModel.importXlsxFromUri(context, uri) },
                        onExportXlsx = { uri -> viewModel.exportXlsxToUri(context, uri) },
                        onExportPdf = { uri -> viewModel.exportPdfReportToUri(context, uri) },
                        onLogObservation = viewModel::logMandiObservation,
                        onDeleteObservation = { viewModel.deleteItem("marketObservations", it) }
                    )
                    2 -> AiLabScreen(
                        snapshot = snapshot,
                        quantAnalytics = quantAnalytics,
                        exportingPowerBi = exportingPowerBi,
                        pushingPowerBi = pushingPowerBi,
                        messages = chatMessages,
                        streamingText = chatStreaming,
                        chatBusy = chatBusy,
                        chatError = chatError,
                        kccState = kccState,
                        aiReasoningMode = aiReasoningMode,
                        strings = strings,
                        onSendChat = viewModel::sendChatMessage,
                        onSetReasoningMode = viewModel::setAiReasoningMode,
                        onGeneratePlot = viewModel::generateInstantPlot,
                        onGenerateAllPlots = viewModel::generateAllPlotsShowcase,
                        onSwitchChartType = viewModel::switchChartTypeInMessage,
                        onRefreshKcc = { viewModel.refreshKccQueries(force = true) },
                        onExportPowerBiZip = { uri, exportScope ->
                            viewModel.exportPowerBiZip(context, uri, exportScope)
                        },
                        onPushPowerBiTick = viewModel::pushPowerBiTick,
                        onSpeakText = { voiceSpeaker.speak(it, languageCode) }
                    )
                    3 -> HealthScreen(
                        selectedCrop = snapshot.crop,
                        selectedDistrict = snapshot.district,
                        latestPrice = snapshot.latestPoint?.modalPrice ?: snapshot.crop.baseModalPrice,
                        weatherState = weatherState,
                        soilReports = soilReports,
                        diagnosisState = leafState,
                        soilScanState = soilScanState,
                        strings = strings,
                        onAnalyzeLeaf = viewModel::analyzeLeafPhoto,
                        onResetDiagnosis = viewModel::resetLeafDiagnosis,
                        onScanSoilCard = viewModel::scanSoilHealthCard,
                        onResetSoilScan = viewModel::resetSoilScan,
                        onSaveSoilReport = viewModel::saveSoilReport,
                        onDeleteSoilReport = { viewModel.deleteItem("soilReports", it) },
                        onSpeakText = { voiceSpeaker.speak(it, languageCode) }
                    )
                    else -> SellScreen(
                        selectedCrop = snapshot.crop,
                        selectedDistrict = snapshot.district,
                        latestPrice = snapshot.latestPoint?.modalPrice ?: snapshot.crop.baseModalPrice,
                        listings = listings,
                        insuranceDrafts = insuranceDrafts,
                        buyerRequirements = buyerRequirements,
                        cropCycles = cropCycles,
                        farmExpenses = farmExpenses,
                        strings = strings,
                        onCreateListing = viewModel::createProduceListing,
                        onAdvanceListingStatus = viewModel::advanceListingStatus,
                        onDeleteListing = { viewModel.deleteItem("listings", it) },
                        onAddBuyerRequirement = viewModel::addBuyerRequirement,
                        onDeleteBuyerRequirement = { viewModel.deleteItem("buyerRequirements", it) },
                        onAddCropCycle = viewModel::addCropCycle,
                        onAdvanceCropCycleStatus = viewModel::advanceCropCycleStatus,
                        onDeleteCropCycle = { viewModel.deleteItem("cropCycles", it) },
                        onAddFarmExpense = viewModel::addFarmExpense,
                        onDeleteFarmExpense = { viewModel.deleteItem("farmExpenses", it) },
                        onSaveInsuranceDraft = viewModel::saveInsuranceDraft,
                        onDeleteInsuranceDraft = { viewModel.deleteItem("insuranceDrafts", it) }
                    )
                }
            }
        }
    }

    if (showSecuritySheet) {
        SecurityDashboardSheet(
            state = securityState,
            onRunScan = {
                scope.launch { SecurityShieldManager.runSecurityAudit(context, reason = "Manual scan") }
            },
            onToggleMonitor = SecurityShieldManager::toggleMonitor,
            onToggleStrictLock = SecurityShieldManager::toggleStrictAutoLock,
            onToggleScreenShield = SecurityShieldManager::toggleScreenShield,
            onRunDrill = SecurityShieldManager::triggerSafetyDrill,
            onManualLock = SecurityShieldManager::lockManually,
            onDismiss = { showSecuritySheet = false }
        )
    }

    if (showProfileDialog) {
        ProfileRoleDialog(
            userEmail = userEmail,
            profile = userProfiles.firstOrNull(),
            isAdminClaim = isAdminUser,
            defaultDistrict = snapshot.district.name,
            defaultCrop = snapshot.crop.name,
            languageCode = languageCode,
            lastRefreshMs = lastAgmarknetRefreshMs,
            lastFetchMeta = lastFetchMeta,
            enquiries = enquiries,
            forecastExplanation = forecastExplanation,
            strings = strings,
            onSaveProfile = viewModel::saveUserProfile,
            onAddEnquiry = viewModel::addEnquiry,
            onAdvanceEnquiryStatus = viewModel::advanceEnquiryStatus,
            onDismiss = { showProfileDialog = false }
        )
    }
}
