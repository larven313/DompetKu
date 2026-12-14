package com.sakulokal.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.FilterTransactionsUseCase
import com.sakulokal.app.ui.home.TransactionRowItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionsUiState(
    val filter: TransactionFilter = TransactionFilter(),
    val posted: List<TransactionWithDetails> = emptyList(),
    val drafts: List<TransactionWithDetails> = emptyList(),
    val hideBalances: Boolean = false
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val filterTransactionsUseCase: FilterTransactionsUseCase
) : ViewModel() {

    private val filterFlow = MutableStateFlow(TransactionFilter())

    val uiState: StateFlow<TransactionsUiState> = combine(
        filterFlow,
        repository.observePostedTransactions(),
        repository.observeDraftTransactions(),
        repository.observePreferences()
    ) { filter, posted, drafts, prefs ->
        TransactionsUiState(
            filter = filter,
            posted = filterTransactionsUseCase(posted, filter),
            drafts = filterTransactionsUseCase(drafts, filter),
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

    fun toggleTypeFilter(type: TransactionType) {
        val current = filterFlow.value.types.toMutableSet()
        if (!current.add(type)) current.remove(type)
        filterFlow.value = filterFlow.value.copy(types = current)
    }

    fun confirmDraft(transactionId: Long) {
        viewModelScope.launch {
            repository.confirmDraftTransaction(transactionId)
        }
    }
}

@Composable
fun TransactionsScreen(
    state: TransactionsUiState,
    initialTab: Int = 0,
    onQueryChange: (String) -> Unit,
    onToggleTypeFilter: (TransactionType) -> Unit,
    onConfirmDraft: (Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(modifier = modifier.fillMaxSize()) {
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

        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.filter.query,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Cari merchant, catatan, tag, atau kode struk") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        TransactionType.EXPENSE to "Pengeluaran",
                        TransactionType.INCOME to "Pemasukan",
                        TransactionType.TRANSFER to "Transfer",
                        TransactionType.ADJUSTMENT to "Penyesuaian"
                    )
                ) { (type, label) ->
                    FilterChip(
                        selected = type in state.filter.types,
                        onClick = { onToggleTypeFilter(type) },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (selectedTab == 0) {
            val grouped = remember(state.posted) {
                state.posted.groupBy { IndonesianFormatters.formatDate(it.transaction.occurredAt) }
            }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                grouped.forEach { (dateLabel, itemsForDate) ->
                    item(key = "header_$dateLabel") {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(itemsForDate, key = { it.transaction.id }) { item ->
                        TransactionRowItem(
                            item = item,
                            hideBalance = state.hideBalances,
                            onDelete = { onDeleteTransaction(item.transaction.id) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.drafts, key = { it.transaction.id }) { draft ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = draft.transaction.merchantName.ifBlank { "Draft Transaksi" },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${IndonesianFormatters.formatRupiah(draft.transaction.amountIdr)} · ${draft.sourceWallet.name} · ${draft.transaction.inputSource.name}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onConfirmDraft(draft.transaction.id) }) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                    Text("Konfirmasi & Catat")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
