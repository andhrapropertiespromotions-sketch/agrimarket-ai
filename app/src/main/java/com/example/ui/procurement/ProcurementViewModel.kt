package com.example.ui.procurement

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.procurement.CommodityAggregate
import com.example.data.procurement.DistrictAggregate
import com.example.data.procurement.MandalAggregate
import com.example.data.procurement.ProcurementCsvParser
import com.example.data.procurement.ProcurementDataset
import com.example.data.procurement.ProcurementDiskCache
import com.example.data.procurement.ProcurementExporter
import com.example.data.procurement.ProcurementRbkRecord
import com.example.data.procurement.ProcurementRepository
import com.example.data.procurement.ProcurementSeasonGroup
import com.example.data.procurement.RbkSortOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ProcurementUiState {
    data object Loading : ProcurementUiState
    data class Ready(val dataset: ProcurementDataset) : ProcurementUiState
    data class Error(val message: String) : ProcurementUiState
}

data class ProcurementFilterState(
    val seasonGroup: ProcurementSeasonGroup = ProcurementSeasonGroup.ALL,
    val districtCommodityFilter: String = "ALL",
    val rbkDistrictFilter: String = "ALL",
    val rbkMandalFilter: String = "ALL",
    val rbkSearchQuery: String = "",
    val rbkSortOption: RbkSortOption = RbkSortOption.QTY_DESC,
    val rbkVisibleCount: Int = PAGE_SIZE,
    val mandalDistrictFilter: String = "ALL"
) {
    companion object {
        const val PAGE_SIZE = 30
    }
}

class ProcurementViewModel(
    private val repository: ProcurementRepository = ProcurementRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProcurementUiState>(ProcurementUiState.Loading)
    val uiState: StateFlow<ProcurementUiState> = _uiState.asStateFlow()

    private val _filters = MutableStateFlow(ProcurementFilterState())
    val filters: StateFlow<ProcurementFilterState> = _filters.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _exportBusy = MutableStateFlow(false)
    val exportBusy: StateFlow<Boolean> = _exportBusy.asStateFlow()

    private var loadedOnce = false

    val isRemoteApiConfigured: Boolean
        get() = repository.isRemoteApiConfigured()

    fun ensureLoaded(context: Context) {
        if (loadedOnce && _uiState.value is ProcurementUiState.Ready) return
        loadedOnce = true
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _uiState.value = ProcurementUiState.Loading
            try {
                val res = repository.loadInitial(appCtx)
                _uiState.value = ProcurementUiState.Ready(res.dataset)
                _statusMessage.value = res.statusNote
                if (repository.isRemoteApiConfigured()) {
                    refresh(appCtx, forceRemote = true, silent = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ProcurementUiState.Error(
                    e.localizedMessage ?: "Unable to load APMARKFED procurement datasets."
                )
            }
        }
    }

    fun refresh(context: Context, forceRemote: Boolean = true, silent: Boolean = false) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            if (!silent) _isRefreshing.value = true
            try {
                val res = repository.refresh(appCtx, forceRemote = forceRemote)
                _uiState.value = ProcurementUiState.Ready(res.dataset)
                if (!silent || res.dataset.isOfflineFallback) {
                    _statusMessage.value = res.statusNote
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_uiState.value !is ProcurementUiState.Ready) {
                    _uiState.value = ProcurementUiState.Error(
                        e.localizedMessage ?: "Failed to refresh procurement data."
                    )
                } else {
                    _statusMessage.value = "Refresh failed: ${e.localizedMessage ?: "Network error"}"
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun setSeasonGroup(group: ProcurementSeasonGroup) {
        _filters.update { it.copy(seasonGroup = group, rbkVisibleCount = ProcurementFilterState.PAGE_SIZE) }
    }

    fun setDistrictCommodityFilter(commodity: String) {
        _filters.update { it.copy(districtCommodityFilter = commodity) }
    }

    fun setRbkDistrictFilter(district: String) {
        _filters.update {
            it.copy(
                rbkDistrictFilter = district,
                rbkMandalFilter = "ALL",
                rbkVisibleCount = ProcurementFilterState.PAGE_SIZE
            )
        }
    }

    fun setRbkMandalFilter(mandal: String) {
        _filters.update { it.copy(rbkMandalFilter = mandal, rbkVisibleCount = ProcurementFilterState.PAGE_SIZE) }
    }

    fun setRbkSearchQuery(query: String) {
        _filters.update { it.copy(rbkSearchQuery = query, rbkVisibleCount = ProcurementFilterState.PAGE_SIZE) }
    }

    fun setRbkSortOption(option: RbkSortOption) {
        _filters.update { it.copy(rbkSortOption = option, rbkVisibleCount = ProcurementFilterState.PAGE_SIZE) }
    }

    fun loadMoreRbks() {
        _filters.update { it.copy(rbkVisibleCount = it.rbkVisibleCount + ProcurementFilterState.PAGE_SIZE) }
    }

    fun setMandalDistrictFilter(district: String) {
        _filters.update { it.copy(mandalDistrictFilter = district) }
    }

    fun filteredDistricts(dataset: ProcurementDataset, f: ProcurementFilterState): List<DistrictAggregate> =
        ProcurementCsvParser.filterDistrictAggregates(
            records = dataset.seasonRecords,
            rbkRecords = dataset.rbkRecords,
            commodityFilter = f.districtCommodityFilter,
            seasonGroup = f.seasonGroup
        )

    fun filteredRbks(dataset: ProcurementDataset, f: ProcurementFilterState): List<ProcurementRbkRecord> =
        ProcurementCsvParser.filterAndSortRbks(
            rbkRecords = dataset.rbkRecords,
            districtFilter = f.rbkDistrictFilter,
            mandalFilter = f.rbkMandalFilter,
            seasonGroup = f.seasonGroup,
            searchQuery = f.rbkSearchQuery,
            sortOption = f.rbkSortOption
        )

    fun filteredMandals(dataset: ProcurementDataset, f: ProcurementFilterState): List<MandalAggregate> =
        dataset.mandalAggregates.filter {
            f.mandalDistrictFilter == "ALL" || it.district.equals(f.mandalDistrictFilter, ignoreCase = true)
        }

    fun availableMandalsForDistrict(dataset: ProcurementDataset, district: String): List<String> =
        dataset.rbkRecords
            .filter { district == "ALL" || it.district.equals(district, ignoreCase = true) }
            .map { it.mandal }
            .distinct()
            .sorted()

    fun availableDistrictsForRbk(dataset: ProcurementDataset): List<String> =
        dataset.rbkRecords.map { it.district }.distinct().sorted()

    fun availableCommodities(dataset: ProcurementDataset): List<CommodityAggregate> =
        dataset.commodityAggregates

    fun buildAiContext(): String {
        val ds = (_uiState.value as? ProcurementUiState.Ready)?.dataset ?: return ""
        return ProcurementCsvParser.buildAiProcurementSummary(ds)
    }

    fun importAdminCsv(
        context: Context,
        uri: Uri,
        isSeasonWise: Boolean,
        isAdminUser: Boolean
    ) {
        if (!isAdminUser) {
            _statusMessage.value = "Admin claim required to import official procurement CSV files."
            return
        }
        val current = (_uiState.value as? ProcurementUiState.Ready)?.dataset ?: run {
            _statusMessage.value = "Wait for procurement data to finish loading before importing."
            return
        }
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val text = withContext(Dispatchers.IO) {
                    appCtx.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("Unable to read selected CSV file.")
                }
                val updated = withContext(Dispatchers.Default) {
                    repository.parseAndMergeAdminImport(
                        existing = current,
                        seasonCsvText = if (isSeasonWise) text else null,
                        rbkCsvText = if (!isSeasonWise) text else null
                    )
                }
                withContext(Dispatchers.IO) { ProcurementDiskCache.save(appCtx, updated) }
                _uiState.value = ProcurementUiState.Ready(updated)
                _statusMessage.value = "Imported & deduplicated CSV. ${updated.overview.seasonWiseRecordCount} season-wise rows, ${updated.overview.rbkRecordCount} RBK rows."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = "CSV import failed: ${e.localizedMessage ?: "Invalid file format"}"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun exportPdfReport(context: Context, uri: Uri) {
        val current = (_uiState.value as? ProcurementUiState.Ready)?.dataset ?: return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _exportBusy.value = true
            val res = withContext(Dispatchers.IO) {
                ProcurementExporter.writePdfReportToUri(appCtx, uri, current)
            }
            _exportBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = { "APMARKFED PDF report saved successfully." },
                onFailure = { "PDF export failed: ${it.localizedMessage ?: "Write error"}" }
            )
        }
    }

    fun exportCsv(context: Context, uri: Uri, rbkDataset: Boolean, isAdminUser: Boolean) {
        if (!isAdminUser) {
            _statusMessage.value = "Admin role required to export full raw CSV datasets."
            return
        }
        val current = (_uiState.value as? ProcurementUiState.Ready)?.dataset ?: return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _exportBusy.value = true
            val res = withContext(Dispatchers.IO) {
                val csv = if (rbkDataset) {
                    ProcurementCsvParser.toRbkCsv(current)
                } else {
                    ProcurementCsvParser.toSummaryCsv(current)
                }
                ProcurementExporter.writeCsvToUri(appCtx, uri, csv)
            }
            _exportBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = { if (rbkDataset) "RBK CSV exported." else "Season-wise CSV exported." },
                onFailure = { "CSV export failed: ${it.localizedMessage ?: "Write error"}" }
            )
        }
    }
}
