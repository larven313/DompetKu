package com.sakulokal.app.ui.transactions

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalColorFormatter
import com.sakulokal.app.domain.formatter.NominalPolarity
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.DateFilterPreset
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.FilterTransactionsUseCase
import com.sakulokal.app.service.FinanceNotificationListenerService
import com.sakulokal.app.ui.home.TransactionRowItem
import com.sakulokal.app.ui.theme.CategoryIconCatalog
import com.sakulokal.app.ui.theme.nominalColorForPolarity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionsUiState(
    val filter: TransactionFilter = TransactionFilter(datePreset = DateFilterPreset.LAST_1_MONTH),
    val categories: List<Category> = emptyList(),
    val posted: List<TransactionWithDetails> = emptyList(),
    val drafts: List<TransactionWithDetails> = emptyList(),
    val hideBalances: Boolean = false
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val filterTransactionsUseCase: FilterTransactionsUseCase
) : ViewModel() {

    private val filterFlow = MutableStateFlow(TransactionFilter(datePreset = DateFilterPreset.LAST_1_MONTH))

    val uiState: StateFlow<TransactionsUiState> = combine(
        filterFlow,
        repository.observeCategories(),
        repository.observePostedTransactions(),
        repository.observeDraftTransactions(),
        repository.observePreferences()
    ) { filter, categories, posted, drafts, prefs ->
        TransactionsUiState(
            filter = filter,
            categories = categories,
            posted = filterTransactionsUseCase(posted, filter, prefs.cycleStartDay),
            drafts = filterTransactionsUseCase(drafts, filter, prefs.cycleStartDay),
            hideBalances = prefs.hideBalances
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TransactionsUiState()
    )

    fun updateQuery(query: String) {
        filterFlow.value = filterFlow.value.copy(query = query)
    }

    fun setDateFilter(
        preset: DateFilterPreset,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null
    ) {
        filterFlow.value = filterFlow.value.copy(
            datePreset = preset,
            startDateMillis = if (preset == DateFilterPreset.CUSTOM) customStartMillis else null,
            endDateMillis = if (preset == DateFilterPreset.CUSTOM) customEndMillis else null
        )
    }

    fun setTypeFilters(types: Set<TransactionType>) {
        filterFlow.value = filterFlow.value.copy(types = types)
    }

    fun setCategoryFilters(categoryIds: Set<Long>) {
        filterFlow.value = filterFlow.value.copy(categoryIds = categoryIds)
    }

    fun resetFilters() {
        filterFlow.value = TransactionFilter(datePreset = DateFilterPreset.LAST_1_MONTH)
    }

    fun confirmDraft(transactionId: Long) {
        viewModelScope.launch {
            repository.confirmDraftTransaction(transactionId)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    state: TransactionsUiState,
    initialTab: Int = 0,
    onQueryChange: (String) -> Unit,
    onSetDateFilter: (DateFilterPreset, Long?, Long?) -> Unit,
    onSetTypeFilters: (Set<TransactionType>) -> Unit,
    onSetCategoryFilters: (Set<Long>) -> Unit,
    onResetFilters: () -> Unit,
    onConfirmDraft: (Long) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onDeleteTransactions: (List<Long>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showDateFilterPopup by remember { mutableStateOf(false) }
    var showTypeCategoryPopup by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var isScanningNotifications by remember { mutableStateOf(false) }
    var notificationScanMessage by remember { mutableStateOf<String?>(null) }
    val currentVisibleIds = remember(selectedTab, state.posted, state.drafts) {
        if (selectedTab == 0) state.posted.map { it.transaction.id }.toSet()
        else state.drafts.map { it.transaction.id }.toSet()
    }
    val activeSelectedIds = selectedIds.intersect(currentVisibleIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    LaunchedEffect(selectedTab) {
        selectedIds = emptySet()
    }

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    val dateLabel = when (state.filter.datePreset) {
        DateFilterPreset.LAST_1_DAY -> "Hari Ini"
        DateFilterPreset.LAST_1_WEEK -> "Minggu Ini"
        DateFilterPreset.LAST_1_MONTH -> "Bulan Ini"
        DateFilterPreset.CYCLE -> "Siklus Gajian"
        DateFilterPreset.ALL_TIME -> "Sepanjang Masa"
        DateFilterPreset.CUSTOM -> {
            val s = state.filter.startDateMillis?.let { IndonesianFormatters.formatDate(it) } ?: "Awal"
            val e = state.filter.endDateMillis?.let { IndonesianFormatters.formatDate(it) } ?: "Akhir"
            "$s - $e"
        }
    }

    val typeAndCategoryLabel = remember(state.filter.types, state.filter.categoryIds, state.categories) {
        val hasTypes = state.filter.types.isNotEmpty()
        val hasCats = state.filter.categoryIds.isNotEmpty()
        when {
            !hasTypes && !hasCats -> "Tipe & Kategori"
            else -> {
                val typePart = when {
                    !hasTypes -> ""
                    state.filter.types.size == 1 -> when (state.filter.types.first()) {
                        TransactionType.EXPENSE -> "Pengeluaran"
                        TransactionType.INCOME -> "Pemasukan"
                        TransactionType.TRANSFER -> "Transfer"
                        TransactionType.ADJUSTMENT -> "Penyesuaian"
                        else -> state.filter.types.first().name
                    }
                    else -> "${state.filter.types.size} Tipe"
                }
                val catPart = when {
                    !hasCats -> ""
                    state.filter.categoryIds.size == 1 -> {
                        val singleId = state.filter.categoryIds.first()
                        state.categories.find { it.id == singleId }?.name ?: "1 Kategori"
                    }
                    else -> "${state.filter.categoryIds.size} Kategori"
                }
                if (typePart.isNotEmpty() && catPart.isNotEmpty()) "$typePart · $catPart"
                else typePart.ifEmpty { catPart }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .animateContentSize()
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Riwayat (${state.posted.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Antrean Draft (${state.drafts.size})") }
            )
        }

        if (isSelectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Batal pilih")
                    }
                    Text(
                        text = "${activeSelectedIds.size} dipilih",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    val allSelected = activeSelectedIds.size == currentVisibleIds.size && currentVisibleIds.isNotEmpty()
                    TextButton(
                        onClick = {
                            selectedIds = if (allSelected) emptySet() else currentVisibleIds
                        }
                    ) {
                        Text(if (allSelected) "Kosongkan" else "Pilih Semua")
                    }
                    Button(
                        onClick = { showBulkDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus (${activeSelectedIds.size})")
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = state.filter.query,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text("Cari catatan, toko, kategori, atau dompet") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Filter ringkas: 2 tombol (Waktu & Gabungan Tipe/Kategori) agar tidak boros tempat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showDateFilterPopup = true },
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.filter.datePreset != DateFilterPreset.LAST_1_MONTH) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = "Filter waktu",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = { showTypeCategoryPopup = true },
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.filter.types.isNotEmpty() || state.filter.categoryIds.isNotEmpty()) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FilterList,
                            contentDescription = "Filter tipe & kategori transaksi",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = typeAndCategoryLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Chip cepat rentang waktu termasuk Sepanjang Masa & Siklus Gajian
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val quickPresets = listOf(
                    DateFilterPreset.LAST_1_DAY to "Hari Ini",
                    DateFilterPreset.LAST_1_WEEK to "Minggu Ini",
                    DateFilterPreset.LAST_1_MONTH to "Bulan Ini",
                    DateFilterPreset.CYCLE to "Siklus Gajian",
                    DateFilterPreset.ALL_TIME to "Sepanjang Masa",
                    DateFilterPreset.CUSTOM to "Rentang Kustom"
                )
                items(quickPresets) { (preset, label) ->
                    FilterChip(
                        selected = state.filter.datePreset == preset,
                        onClick = {
                            if (preset == DateFilterPreset.CUSTOM) {
                                showDateFilterPopup = true
                            } else {
                                onSetDateFilter(preset, null, null)
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (selectedTab == 0) {
                val filteredTotals = remember(state.posted) {
                    val totalIn = state.posted
                        .filter { it.transaction.type == TransactionType.INCOME }
                        .sumOf { it.transaction.amountIdr }
                    val totalOut = state.posted
                        .filter { it.transaction.type == TransactionType.EXPENSE }
                        .sumOf { it.transaction.amountIdr + it.transaction.interestOrFeeIdr }
                    totalIn to totalOut
                }
                val showExpenseOnly = state.filter.types == setOf(TransactionType.EXPENSE)
                val showIncomeOnly = state.filter.types == setOf(TransactionType.INCOME)
                val showBoth = !showExpenseOnly && !showIncomeOnly
                val incomeColor = nominalColorForPolarity(NominalPolarity.POSITIVE)
                val expenseColor = nominalColorForPolarity(NominalPolarity.NEGATIVE)
                val maskAmount: (Long) -> String = { v ->
                    if (state.hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(v)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    when {
                        showExpenseOnly -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Total Pengeluaran ($dateLabel)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${state.posted.size} transaksi cocok filter",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = maskAmount(filteredTotals.second),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = expenseColor
                                )
                            }
                        }
                        showIncomeOnly -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Total Pemasukan ($dateLabel)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${state.posted.size} transaksi cocok filter",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = maskAmount(filteredTotals.first),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = incomeColor
                                )
                            }
                        }
                        showBoth -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Total Pemasukan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = maskAmount(filteredTotals.first),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = incomeColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Total Pengeluaran",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = maskAmount(filteredTotals.second),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = expenseColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            if (state.posted.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Belum ada transaksi pada rentang ini",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Ketuk transaksi untuk mengubah riwayat, atau ubah filter waktu dan kategori.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.filter.datePreset != DateFilterPreset.LAST_1_MONTH ||
                        state.filter.types.isNotEmpty() ||
                        state.filter.categoryIds.isNotEmpty() ||
                        state.filter.query.isNotBlank()
                    ) {
                        TextButton(onClick = onResetFilters) {
                            Text("Kembalikan ke Default (1 Bulan Lalu)")
                        }
                    }
                }
            } else {
                val grouped = remember(state.posted) {
                    state.posted.groupBy { IndonesianFormatters.formatDate(it.transaction.occurredAt) }
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (dateHeader, itemsForDate) ->
                        item(key = "header_$dateHeader") {
                            Text(
                                text = dateHeader,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(itemsForDate, key = { it.transaction.id }) { item ->
                            val txId = item.transaction.id
                            val isSelected = txId in activeSelectedIds
                            TransactionRowItem(
                                item = item,
                                hideBalance = state.hideBalances,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedIds = if (isSelected) selectedIds - txId else selectedIds + txId
                                    } else {
                                        onEditTransaction(item)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSelected) selectedIds - txId else selectedIds + txId
                                },
                                onDelete = { onDeleteTransaction(txId) }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cek Notifikasi Terbaru",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Pindai ulang notifikasi aktif agar transaksi tidak telat masuk.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (isScanningNotifications) return@Button
                                        scope.launch {
                                            isScanningNotifications = true
                                            val result = FinanceNotificationListenerService.scanActiveNotificationsNow(context)
                                            notificationScanMessage = result.message
                                            isScanningNotifications = false
                                        }
                                    },
                                    enabled = !isScanningNotifications
                                ) {
                                    if (isScanningNotifications) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isScanningNotifications) "Memindai..." else "Refresh")
                                }
                            }
                            if (!notificationScanMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = notificationScanMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (state.drafts.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Belum ada antrean draft transaksi saat ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(state.drafts, key = { it.transaction.id }) { draft ->
                    val draftId = draft.transaction.id
                    val isSelected = draftId in activeSelectedIds
                    val formattedDraft = NominalColorFormatter.formatTransactionNominal(
                        type = draft.transaction.type,
                        amountIdr = draft.transaction.amountIdr,
                        interestOrFeeIdr = draft.transaction.interestOrFeeIdr,
                        hideBalance = state.hideBalances
                    )
                    Card(
                        colors = if (isSelected) {
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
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
                                    if (isSelectionMode) {
                                        selectedIds = if (isSelected) selectedIds - draftId else selectedIds + draftId
                                    } else {
                                        onEditTransaction(draft)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selectedIds = if (isSelected) selectedIds - draftId else selectedIds + draftId
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = draft.transaction.merchantName.ifBlank { "Draft Transaksi" },
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formattedDraft.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = nominalColorForPolarity(formattedDraft.polarity)
                                )
                                if (isSelectionMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = null
                                    )
                                }
                            }
                            Text(
                                text = "${draft.sourceWallet.name} · ${draft.transaction.inputSource.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isSelectionMode) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onConfirmDraft(draftId) }) {
                                        Icon(Icons.Outlined.Check, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Konfirmasi & Catat")
                                    }
                                    OutlinedButton(onClick = { onEditTransaction(draft) }) {
                                        Text("Ubah")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBulkDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Hapus ${activeSelectedIds.size} transaksi?") },
            text = {
                Text("Transaksi yang dipilih akan dihapus dan saldo dompet terkait akan disesuaikan otomatis.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = activeSelectedIds.toList()
                        showBulkDeleteConfirm = false
                        selectedIds = emptySet()
                        onDeleteTransactions(idsToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showDateFilterPopup) {
        DateFilterDialog(
            currentPreset = state.filter.datePreset,
            currentStartMillis = state.filter.startDateMillis,
            currentEndMillis = state.filter.endDateMillis,
            onDismiss = { showDateFilterPopup = false },
            onApply = { preset, start, end ->
                onSetDateFilter(preset, start, end)
                showDateFilterPopup = false
            }
        )
    }

    if (showTypeCategoryPopup) {
        TypeAndCategoryFilterDialog(
            categories = state.categories,
            currentTypes = state.filter.types,
            currentCategoryIds = state.filter.categoryIds,
            onDismiss = { showTypeCategoryPopup = false },
            onApply = { types, ids ->
                onSetTypeFilters(types)
                onSetCategoryFilters(ids)
                showTypeCategoryPopup = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateFilterDialog(
    currentPreset: DateFilterPreset,
    currentStartMillis: Long?,
    currentEndMillis: Long?,
    onDismiss: () -> Unit,
    onApply: (DateFilterPreset, Long?, Long?) -> Unit
) {
    var selectedPreset by remember { mutableStateOf(currentPreset) }
    var customStart by remember {
        mutableStateOf(currentStartMillis ?: (System.currentTimeMillis() - 7 * 86_400_000L))
    }
    var customEnd by remember {
        mutableStateOf(currentEndMillis ?: System.currentTimeMillis())
    }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter Waktu Transaksi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    DateFilterPreset.LAST_1_DAY to "Hari Ini",
                    DateFilterPreset.LAST_1_WEEK to "Minggu Ini (7 Hari)",
                    DateFilterPreset.LAST_1_MONTH to "Bulan Ini (Default)",
                    DateFilterPreset.CYCLE to "Siklus Gajian",
                    DateFilterPreset.ALL_TIME to "Sepanjang Masa (Semua Riwayat)",
                    DateFilterPreset.CUSTOM to "Rentang Kustom"
                )
                options.forEach { (preset, label) ->
                    val active = selectedPreset == preset
                    Surface(
                        onClick = { selectedPreset = preset },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (active) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (selectedPreset == DateFilterPreset.CUSTOM) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { pickingStart = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Dari: ${IndonesianFormatters.formatDate(customStart)}")
                    }
                    OutlinedButton(
                        onClick = { pickingEnd = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sampai: ${IndonesianFormatters.formatDate(customEnd)}")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startOfStart = customStart
                    val endOfEnd = customEnd + 86_399_000L
                    onApply(
                        selectedPreset,
                        if (selectedPreset == DateFilterPreset.CUSTOM) minOf(startOfStart, endOfEnd) else null,
                        if (selectedPreset == DateFilterPreset.CUSTOM) maxOf(startOfStart, endOfEnd) else null
                    )
                }
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (pickingStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = customStart)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { customStart = it }
                    pickingStart = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = customEnd)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { customEnd = it }
                    pickingEnd = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEnd = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeAndCategoryFilterDialog(
    categories: List<Category>,
    currentTypes: Set<TransactionType>,
    currentCategoryIds: Set<Long>,
    onDismiss: () -> Unit,
    onApply: (Set<TransactionType>, Set<Long>) -> Unit
) {
    var draftTypes by remember { mutableStateOf(currentTypes) }
    var draftIds by remember { mutableStateOf(currentCategoryIds) }
    var activeKind by remember {
        val firstSelected = categories.firstOrNull { it.id in currentCategoryIds }
        val kindFromCat = firstSelected?.kind
        val kindFromType = when {
            TransactionType.INCOME in currentTypes && TransactionType.EXPENSE !in currentTypes -> CategoryKind.INCOME
            else -> CategoryKind.EXPENSE
        }
        mutableStateOf(kindFromCat ?: kindFromType)
    }
    var parentId by remember {
        val firstSelected = categories.firstOrNull { it.id in currentCategoryIds }
        mutableStateOf(firstSelected?.let { it.parentId ?: it.id })
    }
    var subId by remember {
        val firstSelectedSub = categories.firstOrNull { it.id in currentCategoryIds && it.parentId != null }
        mutableStateOf(firstSelectedSub?.id)
    }

    val hasExpenseType = TransactionType.EXPENSE in draftTypes
    val hasIncomeType = TransactionType.INCOME in draftTypes
    val onlyNonCategoryTypes = draftTypes.isNotEmpty() && !hasExpenseType && !hasIncomeType

    val effectiveKind = when {
        hasExpenseType && !hasIncomeType -> CategoryKind.EXPENSE
        hasIncomeType && !hasExpenseType -> CategoryKind.INCOME
        else -> activeKind
    }

    val parentOptions = remember(categories, effectiveKind) {
        categories.filter { it.parentId == null && it.kind == effectiveKind }
    }
    val subOptions = remember(categories, parentId) {
        if (parentId == null) emptyList() else categories.filter { it.parentId == parentId }
    }
    val currentTargetId = if (onlyNonCategoryTypes) null else (subId ?: parentId)
    val isIncomeKind = effectiveKind == CategoryKind.INCOME

    val typeItems = listOf(
        Triple(TransactionType.EXPENSE, "Pengeluaran", Icons.Outlined.ArrowUpward),
        Triple(TransactionType.INCOME, "Pemasukan", Icons.Outlined.ArrowDownward),
        Triple(TransactionType.TRANSFER, "Transfer", Icons.Outlined.SwapHoriz),
        Triple(TransactionType.ADJUSTMENT, "Penyesuaian", Icons.Outlined.Tune)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter Tipe & Kategori") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pilih tipe transaksi atau rincian kategori & sub-kategorinya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Bagian 1: Grid 2x2 Tipe Transaksi (termasuk Transfer & Penyesuaian Saldo)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tipe Transaksi (Opsional)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    typeItems.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (type, label, icon) ->
                                val checked = type in draftTypes
                                val activeColor = when (type) {
                                    TransactionType.EXPENSE -> Color(0xFFBE123C)
                                    TransactionType.INCOME -> Color(0xFF047857)
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Surface(
                                    onClick = {
                                        val next = if (checked) draftTypes - type else draftTypes + type
                                        draftTypes = next
                                        if (!checked && (type == TransactionType.EXPENSE || type == TransactionType.INCOME)) {
                                            val newKind = if (type == TransactionType.INCOME) {
                                                CategoryKind.INCOME
                                            } else {
                                                CategoryKind.EXPENSE
                                            }
                                            if (newKind != effectiveKind) {
                                                activeKind = newKind
                                                parentId = null
                                                subId = null
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (checked) activeColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (checked) 1.5.dp else 1.dp,
                                        color = if (checked) activeColor else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (checked) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (checked) activeColor else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (checked) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Terpilih",
                                                tint = activeColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bagian 2: Dropdown Kategori & Sub-Kategori (untuk Pengeluaran / Pemasukan)
                if (onlyNonCategoryTypes) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Transfer dan Penyesuaian Saldo tidak memiliki kategori. Aktifkan juga Pengeluaran atau Pemasukan bila ingin memfilter kategori.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!(hasExpenseType && !hasIncomeType) && !(hasIncomeType && !hasExpenseType)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val expenseActive = effectiveKind == CategoryKind.EXPENSE
                                        Surface(
                                            onClick = {
                                                activeKind = CategoryKind.EXPENSE
                                                parentId = null
                                                subId = null
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (expenseActive) Color(0xFFBE123C) else Color.Transparent,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = "Pengeluaran",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (expenseActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                activeKind = CategoryKind.INCOME
                                                parentId = null
                                                subId = null
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (!expenseActive) Color(0xFF047857) else Color.Transparent,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = "Pemasukan",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (!expenseActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            val kindWord = if (isIncomeKind) "Pemasukan" else "Pengeluaran"
                            FilterCategoryDropdown(
                                label = "Kategori $kindWord",
                                placeholder = "Semua Kategori $kindWord",
                                allowEmptyOptionLabel = "Semua Kategori $kindWord",
                                options = parentOptions,
                                selectedId = parentId,
                                onSelect = { nextParentId ->
                                    parentId = nextParentId
                                    subId = null
                                }
                            )

                            FilterCategoryDropdown(
                                label = "Sub-Kategori (Opsional)",
                                placeholder = if (parentId == null) {
                                    "Pilih kategori utama dahulu"
                                } else {
                                    "Hanya Kategori Utama (Semua Sub)"
                                },
                                allowEmptyOptionLabel = "Hanya Kategori Utama (Semua Sub)",
                                options = subOptions,
                                selectedId = subId,
                                enabled = parentId != null,
                                onSelect = { nextSubId ->
                                    subId = nextSubId
                                }
                            )

                            if (currentTargetId != null) {
                                val targetName = categories.firstOrNull { it.id == currentTargetId }?.name.orEmpty()
                                OutlinedButton(
                                    onClick = { draftIds = draftIds + currentTargetId },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "+ Tambah ke Daftar Filter ($targetName)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (draftIds.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Kategori Terpilih (${draftIds.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                draftIds.forEach { id ->
                                    val cat = categories.firstOrNull { it.id == id }
                                    if (cat != null) {
                                        val catColor = CategoryIconCatalog.colorFromHex(cat.colorHex)
                                        FilterChip(
                                            selected = true,
                                            onClick = { draftIds = draftIds - id },
                                            leadingIcon = {
                                                CategoryIconCatalog.CategoryIconGlyph(
                                                    iconKey = cat.iconKey,
                                                    tint = catColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "Hapus",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            label = { Text(cat.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onlyNonCategoryTypes) {
                        onApply(draftTypes, emptySet())
                    } else {
                        val mergedCats = when {
                            draftIds.isNotEmpty() && currentTargetId != null -> draftIds + currentTargetId
                            draftIds.isNotEmpty() -> draftIds
                            currentTargetId != null -> setOf(currentTargetId)
                            else -> emptySet()
                        }
                        onApply(draftTypes, mergedCats)
                    }
                }
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            Row {
                if (draftTypes.isNotEmpty() ||
                    draftIds.isNotEmpty() ||
                    currentTypes.isNotEmpty() ||
                    currentCategoryIds.isNotEmpty() ||
                    currentTargetId != null
                ) {
                    TextButton(onClick = { onApply(emptySet(), emptySet()) }) {
                        Text("Semua")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    )
}

@Composable
private fun FilterCategoryDropdown(
    label: String,
    placeholder: String,
    allowEmptyOptionLabel: String,
    options: List<Category>,
    selectedId: Long?,
    enabled: Boolean = true,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = remember(options, selectedId) {
        options.firstOrNull { it.id == selectedId }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { if (enabled) expanded = true },
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (expanded) 1.5.dp else 1.dp,
                    color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (selectedOption != null) {
                            val optColor = CategoryIconCatalog.colorFromHex(selectedOption.colorHex)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(optColor.copy(alpha = 0.16f))
                            ) {
                                CategoryIconCatalog.CategoryIconGlyph(
                                    iconKey = selectedOption.iconKey,
                                    tint = optColor,
                                    modifier = Modifier.size(
                                        if (CategoryIconCatalog.isCustomIcon(selectedOption.iconKey)) 22.dp else 15.dp
                                    )
                                )
                            }
                            Text(
                                text = selectedOption.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = allowEmptyOptionLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selectedId == null) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selectedId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (selectedId == null) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Terpilih",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    }
                )

                options.forEach { cat ->
                    val isSelected = selectedId == cat.id
                    val catColor = CategoryIconCatalog.colorFromHex(cat.colorHex)
                    DropdownMenuItem(
                        leadingIcon = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.16f))
                            ) {
                                CategoryIconCatalog.CategoryIconGlyph(
                                    iconKey = cat.iconKey,
                                    tint = catColor,
                                    modifier = Modifier.size(
                                        if (CategoryIconCatalog.isCustomIcon(cat.iconKey)) 22.dp else 15.dp
                                    )
                                )
                            }
                        },
                        text = {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Terpilih",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = {
                            onSelect(cat.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

