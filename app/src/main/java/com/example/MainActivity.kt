package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.BilingualStrings
import com.example.core.LanguagePreferences
import com.example.core.VoiceSpeaker
import com.example.core.configureAppCheck
import com.example.data.FirestoreRepository
import com.example.ui.AgriMarketViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.screens.AiLabScreen
import com.example.ui.screens.HealthScreen
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SellScreen
import com.example.ui.theme.AgriMarketTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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
            AgriMarketTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AgriMarketRoot()
                }
            }
        }
    }
}

@Composable
private fun AgriMarketRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languagePrefs = remember(context) { LanguagePreferences(context) }
    val languageCode by languagePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = "en")

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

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
                languagePrefs = languagePrefs
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainWorkspace(
    uid: String,
    userEmail: String,
    languagePrefs: LanguagePreferences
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

    val languageCode by viewModel.languageCode.collectAsStateWithLifecycle()
    val strings = remember(languageCode) { BilingualStrings(languageCode) }
    val snapshot by viewModel.analytics.collectAsStateWithLifecycle()
    val horizon by viewModel.forecastHorizon.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val briefState by viewModel.marketBriefState.collectAsStateWithLifecycle()
    val userObs by viewModel.userObservations.collectAsStateWithLifecycle()
    val listings by viewModel.listings.collectAsStateWithLifecycle()
    val soilReports by viewModel.soilReports.collectAsStateWithLifecycle()
    val insuranceDrafts by viewModel.insuranceDrafts.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val leafState by viewModel.leafDiagnosisState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatStreaming by viewModel.chatStreaming.collectAsStateWithLifecycle()
    val chatBusy by viewModel.chatBusy.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback, syncError) {
        val msg = feedback ?: syncError
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val navItems = remember(languageCode) {
        listOf(
            NavItem(strings.tabOverview, Icons.Rounded.Dashboard, "nav_overview"),
            NavItem(strings.tabMarket, Icons.Rounded.ShowChart, "nav_market"),
            NavItem(strings.tabLab, Icons.Rounded.AutoAwesome, "nav_lab"),
            NavItem(strings.tabHealth, Icons.Rounded.Eco, "nav_health"),
            NavItem(strings.tabSell, Icons.Rounded.Storefront, "nav_sell")
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        Row(
                            modifier = Modifier.padding(start = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.Image(
                                painter = painterResource(id = R.drawable.ic_agrimarket_mark_1798045827133),
                                contentDescription = "AgriMarket AI logo",
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("AgriMarket AI", style = MaterialTheme.typography.titleMedium)
                            if (userEmail.isNotBlank()) {
                                Text(
                                    userEmail.substringBefore("@"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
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
                    }
                }

                when (selectedTab) {
                    0 -> OverviewScreen(
                        snapshot = snapshot,
                        weatherState = weatherState,
                        marketBriefState = briefState,
                        alerts = alerts,
                        strings = strings,
                        onSelectCrop = viewModel::selectCrop,
                        onSelectDistrict = viewModel::selectDistrict,
                        onRefreshWeather = { viewModel.refreshWeather() },
                        onGenerateBrief = viewModel::generateMarketBrief,
                        onSpeakText = { voiceSpeaker.speak(it, languageCode) },
                        onAddAlert = viewModel::addPriceAlert,
                        onToggleAlert = viewModel::toggleAlert,
                        onDeleteAlert = { viewModel.deleteItem("alerts", it) }
                    )
                    1 -> MarketScreen(
                        snapshot = snapshot,
                        horizonDays = horizon,
                        userObservations = userObs,
                        strings = strings,
                        onSelectCrop = viewModel::selectCrop,
                        onSelectDistrict = viewModel::selectDistrict,
                        onSelectHorizon = viewModel::selectHorizon,
                        onLogObservation = viewModel::logMandiObservation,
                        onDeleteObservation = { viewModel.deleteItem("marketObservations", it) }
                    )
                    2 -> AiLabScreen(
                        snapshot = snapshot,
                        messages = chatMessages,
                        streamingText = chatStreaming,
                        chatBusy = chatBusy,
                        chatError = chatError,
                        strings = strings,
                        onSendChat = viewModel::sendChatMessage,
                        onSpeakText = { voiceSpeaker.speak(it, languageCode) }
                    )
                    3 -> HealthScreen(
                        selectedCrop = snapshot.crop,
                        soilReports = soilReports,
                        diagnosisState = leafState,
                        strings = strings,
                        onAnalyzeLeaf = viewModel::analyzeLeafPhoto,
                        onResetDiagnosis = viewModel::resetLeafDiagnosis,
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
                        strings = strings,
                        onCreateListing = viewModel::createProduceListing,
                        onAdvanceListingStatus = viewModel::advanceListingStatus,
                        onDeleteListing = { viewModel.deleteItem("listings", it) },
                        onSaveInsuranceDraft = viewModel::saveInsuranceDraft,
                        onDeleteInsuranceDraft = { viewModel.deleteItem("insuranceDrafts", it) }
                    )
                }
            }
        }
    }
}
