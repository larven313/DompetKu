package com.sakulokal.app.ui.plans

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.BuildConfig
import com.sakulokal.app.data.portability.DataPortabilityManager
import com.sakulokal.app.data.portability.EncryptedArchiveManager
import com.sakulokal.app.data.portability.ExportDateFilter
import com.sakulokal.app.data.portability.ExportDateRangePreset
import com.sakulokal.app.data.portability.PortabilityParsers
import com.sakulokal.app.data.update.GitHubAppUpdater
import com.sakulokal.app.data.update.ReleaseUpdateInfo
import com.sakulokal.app.data.update.UpdateCheckResult
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalColorFormatter
import com.sakulokal.app.domain.model.BudgetAllocation
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.ImportedTransactionEntry
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.ui.components.BulkDeleteConfirmDialog
import com.sakulokal.app.ui.components.BulkSelectionActionBar
import com.sakulokal.app.ui.components.CategoryManagementCard
import com.sakulokal.app.ui.theme.nominalColorForPolarity
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.UnknownHostException
import com.sakulokal.app.ui.components.DompetKuPullToRefreshBox
import javax.inject.Inject

sealed interface UpdatePhase {
    data object Idle : UpdatePhase
    data object Checking : UpdatePhase
    data object UpToDate : UpdatePhase
    data class Available(val info: ReleaseUpdateInfo) : UpdatePhase
    data class Downloading(val progress: Float) : UpdatePhase
    data class ReadyToInstall(val apkFile: File, val needsPermission: Boolean) : UpdatePhase
    data class Error(val message: String) : UpdatePhase
}

data class SettingsUpdateUiState(
    val currentVersionText: String = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
    val repositorySlug: String = "",
    val phase: UpdatePhase = UpdatePhase.Idle,
    val isPortabilityBusy: Boolean = false,
    val portabilityMessage: String? = null,
    val pendingImportEntries: List<ImportedTransactionEntry> = emptyList(),
    val pendingImportFileName: String = "",
    val exportDateFilter: ExportDateFilter = ExportDateFilter(),
    val exportMatchingCount: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: FinanceRepository,
    private val updater: GitHubAppUpdater
) : ViewModel() {

    private val _updateState = MutableStateFlow(
        SettingsUpdateUiState(repositorySlug = updater.getConfiguredRepository())
    )
    val updateState: StateFlow<SettingsUpdateUiState> = _updateState.asStateFlow()

    private var latestPostedTransactions: List<TransactionWithDetails> = emptyList()

    init {
        viewModelScope.launch {
            repository.observePostedTransactions().collect { posted ->
                latestPostedTransactions = posted
                val filter = _updateState.value.exportDateFilter
                val matched = PortabilityParsers.filterTransactionsForExport(posted, filter).size
                _updateState.update { it.copy(exportMatchingCount = matched) }
            }
        }
    }

    fun updateExportDateFilter(filter: ExportDateFilter) {
        val matched = PortabilityParsers.filterTransactionsForExport(latestPostedTransactions, filter).size
        _updateState.update {
            it.copy(
                exportDateFilter = filter,
                exportMatchingCount = matched,
                portabilityMessage = null
            )
        }
    }

    fun updateRepositorySlug(slug: String) {
        _updateState.update { it.copy(repositorySlug = slug) }
    }

    fun checkForUpdates() {
        val slug = _updateState.value.repositorySlug.trim()
        updater.saveConfiguredRepository(slug)
        viewModelScope.launch {
            _updateState.update { it.copy(phase = UpdatePhase.Checking) }
            updater.checkLatestRelease(slug)
                .onSuccess { result ->
                    val nextPhase = when (result) {
                        UpdateCheckResult.UpToDate -> UpdatePhase.UpToDate
                        is UpdateCheckResult.UpdateAvailable -> UpdatePhase.Available(result.info)
                    }
                    _updateState.update { it.copy(phase = nextPhase) }
                }
                .onFailure { err ->
                    val msg = if (err is UnknownHostException) {
                        "Tidak ada koneksi internet. Catatan keuangan tetap berjalan normal secara offline."
                    } else {
                        err.message ?: "Gagal memeriksa pembaruan"
                    }
                    _updateState.update { it.copy(phase = UpdatePhase.Error(msg)) }
                }
        }
    }

    fun downloadAndInstall(info: ReleaseUpdateInfo) {
        viewModelScope.launch {
            _updateState.update { it.copy(phase = UpdatePhase.Downloading(0f)) }
            updater.downloadApk(info.apkDownloadUrl) { progress ->
                _updateState.update { it.copy(phase = UpdatePhase.Downloading(progress)) }
            }.onSuccess { apkFile ->
                val canInstall = updater.canRequestPackageInstalls()
                _updateState.update {
                    it.copy(phase = UpdatePhase.ReadyToInstall(apkFile, needsPermission = !canInstall))
                }
                if (canInstall) {
                    updater.launchApkInstaller(apkFile)
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(phase = UpdatePhase.Error(err.message ?: "Gagal mengunduh APK pembaruan"))
                }
            }
        }
    }

    fun openInstallPermissionSettings() {
        updater.openInstallUnknownSourcesSettings()
    }

    fun installDownloadedApk(apkFile: File) {
        if (updater.canRequestPackageInstalls()) {
            updater.launchApkInstaller(apkFile)
        } else {
            updater.openInstallUnknownSourcesSettings()
        }
    }

    fun loadSampleSeedData() {
        viewModelScope.launch { repository.loadSampleSeedData() }
    }

    fun clearAllData() {
        viewModelScope.launch { repository.clearAllData() }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            val filter = _updateState.value.exportDateFilter
            val label = PortabilityParsers.formatExportRangeLabel(filter)
            runCatching {
                val posted = PortabilityParsers.filterTransactionsForExport(
                    repository.observePostedTransactions().first(),
                    filter
                )
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        DataPortabilityManager.exportCsv(out, posted)
                    } ?: error("Gagal membuka lokasi simpan CSV")
                }
                posted.size
            }.onSuccess { count ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = "Berhasil export $count transaksi ($label) ke CSV.")
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = err.message ?: "Gagal export CSV")
                }
            }
        }
    }

    fun exportCsvTemplateToUri(uri: Uri) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        DataPortabilityManager.exportCsvTemplate(out)
                    } ?: error("Gagal menyimpan template CSV")
                }
            }.onSuccess {
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = "Template CSV berhasil disimpan.")
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = err.message ?: "Gagal menyimpan template")
                }
            }
        }
    }

    fun exportXlsxToUri(uri: Uri) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            val filter = _updateState.value.exportDateFilter
            val label = PortabilityParsers.formatExportRangeLabel(filter)
            runCatching {
                val posted = PortabilityParsers.filterTransactionsForExport(
                    repository.observePostedTransactions().first(),
                    filter
                )
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        DataPortabilityManager.exportXlsx(out, posted)
                    } ?: error("Gagal membuka lokasi simpan Excel")
                }
                posted.size
            }.onSuccess { count ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = "Berhasil export $count transaksi ($label) ke Excel (.xlsx).")
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = err.message ?: "Gagal export Excel")
                }
            }
        }
    }

    fun exportPdfToUri(uri: Uri) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            val filter = _updateState.value.exportDateFilter
            val label = PortabilityParsers.formatExportRangeLabel(filter)
            runCatching {
                val allPosted = repository.observePostedTransactions().first()
                val posted = PortabilityParsers.filterTransactionsForExport(allPosted, filter)
                val wallets = repository.observeWallets().first()
                val (startMs, endMs) = PortabilityParsers.resolveExportBounds(filter)
                val summary = AccountingRules.calculateCashflowSummary(
                    transactions = posted.map { it.transaction },
                    wallets = wallets,
                    cycleStartMillis = startMs ?: 0L,
                    cycleEndMillis = endMs ?: Long.MAX_VALUE
                )
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        DataPortabilityManager.exportPdf(out, posted, summary, periodLabel = label)
                    } ?: error("Gagal membuka lokasi simpan PDF")
                }
                posted.size
            }.onSuccess { count ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = "Laporan PDF ($count transaksi • $label) berhasil disimpan.")
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = err.message ?: "Gagal export PDF")
                }
            }
        }
    }

    fun previewImportFromUri(uri: Uri) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            val name = withContext(Dispatchers.IO) {
                DataPortabilityManager.resolveDisplayName(context, uri)
            }
            val parsed = withContext(Dispatchers.IO) {
                DataPortabilityManager.parseImportFile(context, uri, name)
            }
            parsed.onSuccess { entries ->
                if (entries.isEmpty()) {
                    _updateState.update {
                        it.copy(
                            isPortabilityBusy = false,
                            portabilityMessage = "Tidak ada baris transaksi valid ditemukan di $name. Coba pakai Template CSV."
                        )
                    }
                } else {
                    _updateState.update {
                        it.copy(
                            isPortabilityBusy = false,
                            pendingImportEntries = entries,
                            pendingImportFileName = name.ifBlank { "Dokumen Impor" }
                        )
                    }
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(isPortabilityBusy = false, portabilityMessage = err.message ?: "Gagal membaca file impor")
                }
            }
        }
    }

    fun confirmPendingImport() {
        val entries = _updateState.value.pendingImportEntries
        if (entries.isEmpty()) return
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true) }
            runCatching {
                repository.importTransactions(entries)
            }.onSuccess { imported ->
                _updateState.update {
                    it.copy(
                        isPortabilityBusy = false,
                        pendingImportEntries = emptyList(),
                        pendingImportFileName = "",
                        portabilityMessage = "Berhasil mengimpor $imported transaksi ke penyimpanan lokal."
                    )
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isPortabilityBusy = false,
                        pendingImportEntries = emptyList(),
                        pendingImportFileName = "",
                        portabilityMessage = err.message ?: "Gagal menyimpan data impor"
                    )
                }
            }
        }
    }

    fun dismissPendingImport() {
        _updateState.update {
            it.copy(pendingImportEntries = emptyList(), pendingImportFileName = "")
        }
    }

    fun exportEncryptedBackupToUri(uri: Uri, password: String) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            runCatching {
                val payload = repository.buildFullBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        EncryptedArchiveManager.encryptJsonToStream(payload, password, out)
                    } ?: error("Gagal membuka lokasi simpan arsip terenkripsi")
                }
            }.onSuccess {
                _updateState.update {
                    it.copy(
                        isPortabilityBusy = false,
                        portabilityMessage = "Arsip backup terenkripsi AES-256-GCM (.dkbackup) berhasil disimpan."
                    )
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isPortabilityBusy = false,
                        portabilityMessage = err.message ?: "Gagal membuat arsip terenkripsi"
                    )
                }
            }
        }
    }

    fun restoreEncryptedBackupFromUri(uri: Uri, password: String) {
        viewModelScope.launch {
            _updateState.update { it.copy(isPortabilityBusy = true, portabilityMessage = null) }
            runCatching {
                val jsonPayload = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        EncryptedArchiveManager.decryptJsonFromStream(input, password).getOrThrow()
                    } ?: error("Gagal membuka file arsip terenkripsi")
                }
                repository.restoreFullBackupJson(jsonPayload)
            }.onSuccess { restoredTxCount ->
                _updateState.update {
                    it.copy(
                        isPortabilityBusy = false,
                        portabilityMessage = "Berhasil memulihkan backup terenkripsi ($restoredTxCount transaksi)."
                    )
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(
                        isPortabilityBusy = false,
                        portabilityMessage = err.message ?: "Kata sandi salah atau file backup tidak valid"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlansOverviewScreen(
    recurringRules: List<RecurringRule>,
    wallets: List<Wallet>,
    categories: List<Category>,
    budgetSettings: BudgetSettings,
    budgetSummary: BudgetSummary,
    hideBalances: Boolean,
    initialSubTab: Int = 0,
    onSaveBudgetSettings: (BudgetSettings) -> Unit,
    onResetBudgetNow: () -> Unit,
    onRecordSalary: (Long?) -> Unit,
    onRecordGoalTransfer: (Long?) -> Unit,
    onToggleRuleActive: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onRunDueNow: () -> Unit,
    onOpenNewTransaction: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteRules: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteRule) }
) {
    val walletMap = remember(wallets) { wallets.associateBy { it.id } }
    val haptic = LocalHapticFeedback.current
    var selectedSubTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var showAddAllocationDialog by remember { mutableStateOf(false) }
    var editingAllocation by remember { mutableStateOf<BudgetAllocation?>(null) }
    var showBasisDialog by remember { mutableStateOf(false) }

    var selectedBudgetIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteBudgetsConfirm by remember { mutableStateOf(false) }
    var selectedRuleIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteRulesConfirm by remember { mutableStateOf(false) }

    val visibleBudgetIds = remember(budgetSummary.items) {
        budgetSummary.items.map { it.allocation.id }.toSet()
    }
    val activeSelectedBudgetIds = selectedBudgetIds.intersect(visibleBudgetIds)
    val isBudgetSelectionMode = selectedSubTab == 0 && activeSelectedBudgetIds.isNotEmpty()

    val visibleRuleIds = remember(recurringRules) {
        recurringRules.map { it.id }.toSet()
    }
    val activeSelectedRuleIds = selectedRuleIds.intersect(visibleRuleIds)
    val isRuleSelectionMode = selectedSubTab == 1 && activeSelectedRuleIds.isNotEmpty()

    BackHandler(enabled = isBudgetSelectionMode || isRuleSelectionMode) {
        if (selectedSubTab == 0) selectedBudgetIds = emptySet()
        else selectedRuleIds = emptySet()
    }

    val salaryCategoryId = remember(categories, budgetSettings.salaryCategoryId) {
        BudgetCalculator.resolveSalaryCategoryId(categories, budgetSettings.salaryCategoryId)
    }

    DompetKuPullToRefreshBox(modifier = modifier) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Anggaran Gaji", maxLines = 1)
                }
                SegmentedButton(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Berulang (${recurringRules.size})", maxLines = 1)
                }
            }
        }

        if (selectedSubTab == 0) {
            if (isBudgetSelectionMode) {
                item(key = "budget_selection_bar") {
                    BulkSelectionActionBar(
                        selectedCount = activeSelectedBudgetIds.size,
                        totalCount = visibleBudgetIds.size,
                        onClearSelection = { selectedBudgetIds = emptySet() },
                        onToggleSelectAll = {
                            val allSelected = activeSelectedBudgetIds.size == visibleBudgetIds.size
                            selectedBudgetIds = if (allSelected) emptySet() else visibleBudgetIds
                        },
                        onDeleteSelected = { showBulkDeleteBudgetsConfirm = true }
                    )
                }
            } else {
                item {
                    BudgetSummaryHeaderCard(
                        budgetSummary = budgetSummary,
                        hideBalances = hideBalances,
                        onRecordSalary = { onRecordSalary(salaryCategoryId) },
                        onOpenBasisSettings = { showBasisDialog = true },
                        onResetManualNow = onResetBudgetNow
                    )
                }

                item {
                    BudgetDistributionCard(
                        budgetSummary = budgetSummary,
                        hideBalances = hideBalances,
                        onAddAllocation = {
                            editingAllocation = null
                            showAddAllocationDialog = true
                        }
                    )
                }
            }

            if (budgetSummary.items.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Belum ada pos anggaran", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tambahkan pos persentase seperti Makan, Belanja, Tabungan, atau Investasi yang otomatis kereset saat gaji masuk.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(budgetSummary.items, key = { "budget_${it.allocation.id}" }) { item ->
                    val allocId = item.allocation.id
                    val isSelected = allocId in activeSelectedBudgetIds
                    val toggleBudget = {
                        selectedBudgetIds = if (allocId in selectedBudgetIds) {
                            selectedBudgetIds - allocId
                        } else {
                            selectedBudgetIds + allocId
                        }
                    }
                    BudgetAllocationCard(
                        item = item,
                        categories = categories,
                        wallets = wallets,
                        hideBalances = hideBalances,
                        onEdit = {
                            editingAllocation = item.allocation
                            showAddAllocationDialog = true
                        },
                        onDelete = {
                            onSaveBudgetSettings(
                                budgetSettings.copy(
                                    allocations = budgetSettings.allocations.filterNot { it.id == allocId }
                                )
                            )
                        },
                        onQuickTransfer = onRecordGoalTransfer,
                        isSelectionMode = isBudgetSelectionMode,
                        isSelected = isSelected,
                        onLongPress = toggleBudget,
                        onToggleSelect = toggleBudget
                    )
                }
            }
        } else {
            if (isRuleSelectionMode) {
                item(key = "plans_rule_selection_bar") {
                    BulkSelectionActionBar(
                        selectedCount = activeSelectedRuleIds.size,
                        totalCount = visibleRuleIds.size,
                        onClearSelection = { selectedRuleIds = emptySet() },
                        onToggleSelectAll = {
                            val allSelected = activeSelectedRuleIds.size == visibleRuleIds.size
                            selectedRuleIds = if (allSelected) emptySet() else visibleRuleIds
                        },
                        onDeleteSelected = { showBulkDeleteRulesConfirm = true }
                    )
                }
            } else {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Repeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text("Jadwal Transaksi Berulang", style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                text = "Gaji bulanan, tagihan listrik, sewa rumah, atau langganan otomatis dicatat sesuai jadwal tanpa perlu input ulang.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onOpenNewTransaction,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Buat Jadwal")
                                }
                                OutlinedButton(
                                    onClick = onRunDueNow,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Cek Jatuh Tempo")
                                }
                            }
                        }
                    }
                }
            }

            if (recurringRules.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Belum ada transaksi berulang", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Saat mencatat transaksi baru, centang 'Transaksi Berulang?' untuk menjadwalkan per hari, minggu, bulan, tahun, atau custom.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recurringRules, key = { it.id }) { rule ->
                    val isSelected = rule.id in activeSelectedRuleIds
                    val toggleRule = {
                        selectedRuleIds = if (rule.id in selectedRuleIds) {
                            selectedRuleIds - rule.id
                        } else {
                            selectedRuleIds + rule.id
                        }
                    }
                    Card(
                        colors = if (isSelected) {
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                            )
                        } else {
                            CardDefaults.cardColors()
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = {
                                    if (isRuleSelectionMode) {
                                        toggleRule()
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleRule()
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.title, style = MaterialTheme.typography.titleMedium)
                                val typeText = when (rule.type) {
                                    TransactionType.INCOME -> "Pemasukan"
                                    TransactionType.TRANSFER -> "Transfer"
                                    else -> "Pengeluaran"
                                }
                                val freqText = when (rule.frequency) {
                                    RecurrenceFrequency.DAILY -> "Per Hari"
                                    RecurrenceFrequency.WEEKLY -> "Per Minggu"
                                    RecurrenceFrequency.MONTHLY -> "Per Bulan"
                                    RecurrenceFrequency.YEARLY -> "Per Tahun"
                                    RecurrenceFrequency.CUSTOM -> {
                                        val unitLabel = when (rule.customIntervalUnit) {
                                            CustomIntervalUnit.DAYS -> "Hari"
                                            CustomIntervalUnit.WEEKS -> "Minggu"
                                            CustomIntervalUnit.MONTHS -> "Bulan"
                                            CustomIntervalUnit.YEARS -> "Tahun"
                                        }
                                        "Setiap ${rule.customIntervalValue} $unitLabel"
                                    }
                                }
                                val walletName = walletMap[rule.walletId]?.name ?: "Dompet"
                                Text(
                                    text = "$typeText · $freqText · $walletName",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Berikutnya: ${IndonesianFormatters.formatDate(rule.nextDueAt)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val formattedRuleAmount = NominalColorFormatter.formatTransactionNominal(
                                    type = rule.type,
                                    amountIdr = rule.amountIdr,
                                    interestOrFeeIdr = rule.interestOrFeeIdr
                                )
                                Text(
                                    text = formattedRuleAmount.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = nominalColorForPolarity(formattedRuleAmount.polarity)
                                )
                            }
                            if (isRuleSelectionMode) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = null
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = rule.isActive,
                                        onCheckedChange = { active -> onToggleRuleActive(rule.id, active) }
                                    )
                                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus jadwal berulang"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pengaturan, Data Contoh & Cek Pembaruan")
            }
        }
    }
    }

    if (showAddAllocationDialog) {
        BudgetAllocationDialog(
            initialAllocation = editingAllocation,
            categories = categories,
            wallets = wallets,
            salaryBasisIdr = budgetSummary.salaryBasisIdr,
            currentTotalPercent = budgetSummary.totalAllocatedPercent,
            onDismiss = {
                showAddAllocationDialog = false
                editingAllocation = null
            },
            onSave = { saved ->
                val nextList = if (saved.id != 0L) {
                    budgetSettings.allocations.map { if (it.id == saved.id) saved else it }
                } else {
                    val nextId = (budgetSettings.allocations.maxOfOrNull { it.id } ?: 0L) + 1L
                    budgetSettings.allocations + saved.copy(id = nextId)
                }
                onSaveBudgetSettings(budgetSettings.copy(allocations = nextList))
                showAddAllocationDialog = false
                editingAllocation = null
            }
        )
    }

    if (showBasisDialog) {
        BudgetBasisSettingsDialog(
            settings = budgetSettings,
            categories = categories,
            onDismiss = { showBasisDialog = false },
            onSave = { updated ->
                onSaveBudgetSettings(updated)
                showBasisDialog = false
            }
        )
    }

    if (showBulkDeleteBudgetsConfirm && activeSelectedBudgetIds.isNotEmpty()) {
        val count = activeSelectedBudgetIds.size
        BulkDeleteConfirmDialog(
            title = "Hapus $count Pos Anggaran?",
            message = "Pos anggaran yang dipilih akan dihapus dari pembagian gaji Anda. Catatan transaksi lama tetap aman.",
            onDismiss = { showBulkDeleteBudgetsConfirm = false },
            onConfirm = {
                onSaveBudgetSettings(
                    budgetSettings.copy(
                        allocations = budgetSettings.allocations.filterNot { it.id in activeSelectedBudgetIds }
                    )
                )
                selectedBudgetIds = emptySet()
                showBulkDeleteBudgetsConfirm = false
            }
        )
    }

    if (showBulkDeleteRulesConfirm && activeSelectedRuleIds.isNotEmpty()) {
        val count = activeSelectedRuleIds.size
        BulkDeleteConfirmDialog(
            title = "Hapus $count Jadwal Berulang?",
            message = "Jadwal transaksi berulang yang dipilih akan dihapus. Transaksi yang sudah tercatat sebelumnya tidak ikut terhapus.",
            onDismiss = { showBulkDeleteRulesConfirm = false },
            onConfirm = {
                onDeleteRules(activeSelectedRuleIds.toList())
                selectedRuleIds = emptySet()
                showBulkDeleteRulesConfirm = false
            }
        )
    }
}

@Composable
fun InsightAndSettingsScreen(
    updateState: SettingsUpdateUiState,
    categories: List<Category>,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (Long, String) -> Unit,
    onRepositorySlugChange: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: (ReleaseUpdateInfo) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onExportCsvTemplate: (Uri) -> Unit,
    onExportXlsx: (Uri) -> Unit,
    onExportPdf: (Uri) -> Unit,
    onUpdateExportDateFilter: (ExportDateFilter) -> Unit = {},
    onPreviewImportFile: (Uri) -> Unit,
    onConfirmImport: () -> Unit,
    onDismissImport: () -> Unit,
    onLoadSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var confirmResetStep by remember { mutableStateOf(0) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsv(uri) }

    val exportTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsvTemplate(uri) }

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri -> if (uri != null) onExportXlsx(uri) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> if (uri != null) onExportPdf(uri) }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onPreviewImportFile(uri) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onBack != null) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Text("Pengaturan & Pembaruan", style = MaterialTheme.typography.titleLarge)
                }
            }
        }

        item {
            CategoryManagementCard(
                categories = categories,
                onSaveCategory = onSaveCategory,
                onDeleteCategory = onDeleteCategory
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Pembaruan Aplikasi (Online Opsional)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Versi terpasang: ${updateState.currentVersionText}. Aplikasi tetap berjalan 100% offline dan hanya terhubung ke GitHub Releases saat Anda mengetuk tombol Cek Pembaruan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = updateState.repositorySlug,
                        onValueChange = onRepositorySlugChange,
                        label = { Text("Repository GitHub (username/repo)") },
                        placeholder = { Text("contoh: larven313/DompetKu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (val phase = updateState.phase) {
                        UpdatePhase.Idle -> Unit
                        UpdatePhase.Checking -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text("Memeriksa rilis terbaru di GitHub...", style = MaterialTheme.typography.bodyMedium)
                        }
                        UpdatePhase.UpToDate -> {
                            Text(
                                text = "Aplikasi sudah menggunakan versi terbaru.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is UpdatePhase.Available -> {
                            val sizeMb = if (phase.info.apkSizeBytes > 0L) {
                                String.format("%.1f MB", phase.info.apkSizeBytes / (1024f * 1024f))
                            } else {
                                "Ukuran tidak diketahui"
                            }
                            Text(
                                text = "Tersedia pembaruan ${phase.info.versionTag} ($sizeMb)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (phase.info.releaseNotes.isNotBlank()) {
                                Text(
                                    text = phase.info.releaseNotes.take(240),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onDownloadAndInstall(phase.info) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Unduh & Pasang ${phase.info.versionTag}")
                            }
                        }
                        is UpdatePhase.Downloading -> {
                            LinearProgressIndicator(
                                progress = { phase.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Mengunduh APK... ${(phase.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is UpdatePhase.ReadyToInstall -> {
                            Text(
                                text = if (phase.needsPermission) {
                                    "APK selesai diunduh. Izinkan 'Instal aplikasi tidak dikenal' untuk DompetKu lalu ketuk Pasang Sekarang."
                                } else {
                                    "APK selesai diunduh dan siap dipasang."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (phase.needsPermission) {
                                OutlinedButton(
                                    onClick = onOpenInstallPermission,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Buka Izin Instalasi")
                                }
                            }
                            Button(
                                onClick = { onInstallDownloadedApk(phase.apkFile) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pasang Sekarang")
                            }
                        }
                        is UpdatePhase.Error -> {
                            Text(
                                text = phase.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Button(
                        onClick = onCheckForUpdates,
                        enabled = updateState.phase !is UpdatePhase.Checking && updateState.phase !is UpdatePhase.Downloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cek Pembaruan")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Import & Export Data (CSV, Excel, PDF)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Impor catatan keuangan lama Anda dari file CSV, Excel (.xlsx), atau PDF langsung di perangkat tanpa internet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (updateState.isPortabilityBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    updateState.portabilityMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            importFileLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/pdf"
                                )
                            )
                        },
                        enabled = !updateState.isPortabilityBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Data (CSV / Excel .xlsx / PDF)")
                    }
                    OutlinedButton(
                        onClick = { exportTemplateLauncher.launch("template_import_dompetku.csv") },
                        enabled = !updateState.isPortabilityBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh Template CSV")
                    }
                    ExportDateRangeSelector(
                        filter = updateState.exportDateFilter,
                        matchingCount = updateState.exportMatchingCount,
                        onFilterChange = onUpdateExportDateFilter
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportCsvLauncher.launch(
                                    PortabilityParsers.suggestedExportFileName(
                                        "dompetku_transaksi",
                                        "csv",
                                        updateState.exportDateFilter
                                    )
                                )
                            },
                            enabled = !updateState.isPortabilityBusy && updateState.exportMatchingCount > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                exportXlsxLauncher.launch(
                                    PortabilityParsers.suggestedExportFileName(
                                        "dompetku_transaksi",
                                        "xlsx",
                                        updateState.exportDateFilter
                                    )
                                )
                            },
                            enabled = !updateState.isPortabilityBusy && updateState.exportMatchingCount > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export Excel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                exportPdfLauncher.launch(
                                    PortabilityParsers.suggestedExportFileName(
                                        "dompetku_laporan",
                                        "pdf",
                                        updateState.exportDateFilter
                                    )
                                )
                            },
                            enabled = !updateState.isPortabilityBusy && updateState.exportMatchingCount > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Export PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Data Contoh & Privasi Lokal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Seluruh data keuangan disimpan terenkripsi lokal (Room + SQLCipher) dan tidak pernah dikirim ke server mana pun.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onLoadSampleData,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Muat Data Contoh")
                    }
                    OutlinedButton(
                        onClick = { confirmResetStep = 1 },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset Total Data")
                    }
                }
            }
        }
    }

    if (confirmResetStep == 1) {
        AlertDialog(
            onDismissRequest = { confirmResetStep = 0 },
            title = { Text("Reset Semua Data?") },
            text = { Text("Langkah 1/2: Seluruh transaksi dan dompet akan dihapus permanen dari penyimpanan lokal.") },
            confirmButton = {
                Button(onClick = { confirmResetStep = 2 }) { Text("Lanjutkan") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetStep = 0 }) { Text("Batal") }
            }
        )
    } else if (confirmResetStep == 2) {
        AlertDialog(
            onDismissRequest = { confirmResetStep = 0 },
            title = { Text("Konfirmasi Akhir Reset") },
            text = { Text("Langkah 2/2: Tindakan ini tidak dapat dibatalkan.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        confirmResetStep = 0
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus Semua")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetStep = 0 }) { Text("Batal") }
            }
        )
    }

    if (updateState.pendingImportEntries.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissImport,
            title = { Text("Konfirmasi Import Data") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Ditemukan ${updateState.pendingImportEntries.size} transaksi dari ${updateState.pendingImportFileName}. Dompet atau kategori baru akan dibuat otomatis jika belum ada.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider()
                    updateState.pendingImportEntries.take(8).forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.merchantName.ifBlank { entry.categoryName ?: "Transaksi" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${IndonesianFormatters.formatDate(entry.occurredAt)} · ${entry.sourceWalletName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = IndonesianFormatters.formatRupiah(entry.amountIdr),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (updateState.pendingImportEntries.size > 8) {
                        Text(
                            text = "...dan ${updateState.pendingImportEntries.size - 8} transaksi lainnya",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = onConfirmImport) {
                    Text("Import ${updateState.pendingImportEntries.size} Data")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissImport) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExportDateRangeSelector(
    filter: ExportDateFilter,
    matchingCount: Int,
    onFilterChange: (ExportDateFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    val (resolvedStart, resolvedEnd) = remember(filter) {
        PortabilityParsers.resolveExportBounds(filter)
    }
    val effectiveStart = filter.customStartMillis ?: resolvedStart ?: System.currentTimeMillis()
    val effectiveEnd = filter.customEndMillis ?: resolvedEnd ?: System.currentTimeMillis()
    val activeLabel = remember(filter) { PortabilityParsers.formatExportRangeLabel(filter) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rentang Waktu Export",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$matchingCount transaksi",
                style = MaterialTheme.typography.labelMedium,
                color = if (matchingCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExportDateRangePreset.entries.forEach { preset ->
                FilterChip(
                    selected = filter.preset == preset,
                    onClick = {
                        if (preset == ExportDateRangePreset.CUSTOM && filter.customStartMillis == null) {
                            val now = System.currentTimeMillis()
                            onFilterChange(
                                filter.copy(
                                    preset = preset,
                                    customStartMillis = resolvedStart ?: now,
                                    customEndMillis = resolvedEnd ?: now
                                )
                            )
                        } else {
                            onFilterChange(filter.copy(preset = preset))
                        }
                    },
                    label = { Text(preset.label) }
                )
            }
        }

        if (filter.preset == ExportDateRangePreset.CUSTOM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pickingStart = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = IndonesianFormatters.formatDate(effectiveStart),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { pickingEnd = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = IndonesianFormatters.formatDate(effectiveEnd),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Text(
            text = "Periode: $activeLabel",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (pickingStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = effectiveStart)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { chosen ->
                        onFilterChange(
                            filter.copy(
                                preset = ExportDateRangePreset.CUSTOM,
                                customStartMillis = chosen,
                                customEndMillis = filter.customEndMillis ?: effectiveEnd
                            )
                        )
                    }
                    pickingStart = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = effectiveEnd)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { chosen ->
                        onFilterChange(
                            filter.copy(
                                preset = ExportDateRangePreset.CUSTOM,
                                customStartMillis = filter.customStartMillis ?: effectiveStart,
                                customEndMillis = chosen
                            )
                        )
                    }
                    pickingEnd = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEnd = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }
}

