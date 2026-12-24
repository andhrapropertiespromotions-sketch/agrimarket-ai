package com.example.ui.procurement

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BilingualStrings
import com.example.data.procurement.ProcurementDataSource
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcurementScreen(
    viewModel: ProcurementViewModel,
    isAdminUser: Boolean,
    strings: BilingualStrings,
    onBack: () -> Unit,
    onSummaryUpdated: (String) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val exportBusy by viewModel.exportBusy.collectAsStateWithLifecycle()

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded(context)
    }

    LaunchedEffect(uiState) {
        if (uiState is ProcurementUiState.Ready) {
            onSummaryUpdated(viewModel.buildAiContext())
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.exportPdfReport(context, uri)
    }
    val seasonCsvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsv(context, uri, rbkDataset = false, isAdminUser = isAdminUser)
    }
    val rbkCsvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsv(context, uri, rbkDataset = true, isAdminUser = isAdminUser)
    }
    val seasonCsvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAdminCsv(context, uri, isSeasonWise = true, isAdminUser = isAdminUser)
    }
    val rbkCsvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAdminCsv(context, uri, isSeasonWise = false, isAdminUser = isAdminUser)
    }

    val tabs = remember(strings.code) {
        listOf(
            strings.procTabDashboard,
            strings.procTabSeasonal,
            strings.procTabDistricts,
            strings.procTabRbks,
            strings.procTabMandals,
            strings.procTabCommodities,
            strings.procTabReports
        )
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("proc_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.pick("Back", "వెనుకకు")
                        )
                    }
                },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            strings.procTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            strings.pick("Andhra Pradesh", "ఆంధ్రప్రదేశ్"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.refresh(context, forceRemote = true) },
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("proc_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = strings.pick("Refresh procurement data", "డేటా రిఫ్రెష్ చేయండి")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact data source banner
            val readyDataset = (uiState as? ProcurementUiState.Ready)?.dataset
            if (readyDataset != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (strings.isTelugu) readyDataset.source.labelTe else readyDataset.source.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusPill(
                            text = when {
                                readyDataset.isOfflineFallback -> strings.pick("Offline Cache", "ఆఫ్‌లైన్")
                                readyDataset.source == ProcurementDataSource.LIVE_API -> strings.pick("Live API", "లైవ్ API")
                                readyDataset.source == ProcurementDataSource.ADMIN_IMPORTED_CSV -> strings.pick("Imported", "దిగుమతి")
                                else -> strings.pick("Bundled CSV", "అధికారిక CSV")
                            },
                            containerColor = when {
                                readyDataset.isOfflineFallback -> MaterialTheme.colorScheme.tertiaryContainer
                                readyDataset.source == ProcurementDataSource.LIVE_API -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = when {
                                readyDataset.isOfflineFallback -> MaterialTheme.colorScheme.onTertiaryContainer
                                readyDataset.source == ProcurementDataSource.LIVE_API -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }

            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("proc_tab_$idx")
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh(context, forceRemote = true) },
                modifier = Modifier.fillMaxSize()
            ) {
                when (val state = uiState) {
                    is ProcurementUiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.testTag("proc_loading_spinner"))
                                Text(
                                    strings.pick("Loading APMARKFED datasets...", "APMARKFED డేటా లోడ్ అవుతోంది..."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    is ProcurementUiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
                                Text(state.message, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = { viewModel.refresh(context, forceRemote = true) },
                                    modifier = Modifier.testTag("proc_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.pick("Retry", "మళ్ళీ ప్రయత్నించండి"))
                                }
                            }
                        }
                    }
                    is ProcurementUiState.Ready -> {
                        val ds = state.dataset
                        when (selectedTab) {
                            0 -> ProcurementDashboardPane(
                                dataset = ds,
                                strings = strings,
                                onNavigateTab = { selectedTab = it }
                            )
                            1 -> ProcurementSeasonalPane(
                                dataset = ds,
                                selectedGroup = filters.seasonGroup,
                                strings = strings,
                                onSelectGroup = viewModel::setSeasonGroup
                            )
                            2 -> ProcurementDistrictPane(
                                dataset = ds,
                                districts = remember(ds, filters.districtCommodityFilter, filters.seasonGroup) {
                                    viewModel.filteredDistricts(ds, filters)
                                },
                                selectedCommodity = filters.districtCommodityFilter,
                                selectedSeasonGroup = filters.seasonGroup,
                                strings = strings,
                                onSelectCommodity = viewModel::setDistrictCommodityFilter,
                                onSelectSeasonGroup = viewModel::setSeasonGroup
                            )
                            3 -> ProcurementRbkPane(
                                dataset = ds,
                                filteredRecords = remember(
                                    ds,
                                    filters.rbkDistrictFilter,
                                    filters.rbkMandalFilter,
                                    filters.seasonGroup,
                                    filters.rbkSearchQuery,
                                    filters.rbkSortOption
                                ) {
                                    viewModel.filteredRbks(ds, filters)
                                },
                                filterState = filters,
                                availableDistricts = remember(ds) { viewModel.availableDistrictsForRbk(ds) },
                                availableMandals = remember(ds, filters.rbkDistrictFilter) {
                                    viewModel.availableMandalsForDistrict(ds, filters.rbkDistrictFilter)
                                },
                                strings = strings,
                                onSearchChange = viewModel::setRbkSearchQuery,
                                onDistrictChange = viewModel::setRbkDistrictFilter,
                                onMandalChange = viewModel::setRbkMandalFilter,
                                onSortChange = viewModel::setRbkSortOption,
                                onSeasonGroupChange = viewModel::setSeasonGroup,
                                onLoadMore = viewModel::loadMoreRbks
                            )
                            4 -> ProcurementMandalPane(
                                mandals = remember(ds, filters.mandalDistrictFilter) {
                                    viewModel.filteredMandals(ds, filters)
                                },
                                availableDistricts = remember(ds) { viewModel.availableDistrictsForRbk(ds) },
                                selectedDistrict = filters.mandalDistrictFilter,
                                strings = strings,
                                onSelectDistrict = viewModel::setMandalDistrictFilter
                            )
                            5 -> ProcurementCommodityPane(
                                dataset = ds,
                                strings = strings
                            )
                            else -> ProcurementReportsPane(
                                dataset = ds,
                                isAdminUser = isAdminUser,
                                exportBusy = exportBusy,
                                isRemoteApiConfigured = viewModel.isRemoteApiConfigured,
                                strings = strings,
                                onExportPdf = { pdfExportLauncher.launch("apmarkfed_procurement_report.pdf") },
                                onExportSeasonCsv = { seasonCsvExportLauncher.launch("apmarkfed_seasonwise_export.csv") },
                                onExportRbkCsv = { rbkCsvExportLauncher.launch("apmarkfed_rbkwise_export.csv") },
                                onImportSeasonCsv = { seasonCsvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
                                onImportRbkCsv = { rbkCsvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) }
                            )
                        }
                    }
                }
            }
        }
    }
}
