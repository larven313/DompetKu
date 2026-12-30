package com.sakulokal.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.HomeUiState
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.DeleteCategoryUseCase
import com.sakulokal.app.domain.usecase.ObserveHomeSummaryUseCase
import com.sakulokal.app.domain.usecase.RecordTransactionUseCase
import com.sakulokal.app.domain.usecase.RecurringInputConfig
import com.sakulokal.app.domain.usecase.RestoreTransactionUseCase
import com.sakulokal.app.domain.usecase.RestoreTransactionsUseCase
import com.sakulokal.app.domain.usecase.SaveCustomCategoryUseCase
import com.sakulokal.app.domain.usecase.SoftDeleteTransactionUseCase
import com.sakulokal.app.domain.usecase.SoftDeleteTransactionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeEvent {
    data class ShowUndoDelete(val transactionId: Long, val message: String) : HomeEvent
    data class ShowUndoBulkDelete(val transactionIds: List<Long>, val message: String) : HomeEvent
    data class ShowMessage(val message: String) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeHomeSummaryUseCase: ObserveHomeSummaryUseCase,
    private val repository: FinanceRepository,
    private val recordTransactionUseCase: RecordTransactionUseCase,
    private val saveCustomCategoryUseCase: SaveCustomCategoryUseCase,
    private val deleteCategoryUseCase: DeleteCategoryUseCase,
    private val softDeleteTransactionUseCase: SoftDeleteTransactionUseCase,
    private val softDeleteTransactionsUseCase: SoftDeleteTransactionsUseCase,
    private val restoreTransactionUseCase: RestoreTransactionUseCase,
    private val restoreTransactionsUseCase: RestoreTransactionsUseCase
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = observeHomeSummaryUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val processed = repository.processDueRecurringRules()
            if (processed > 0) {
                _events.emit(HomeEvent.ShowMessage("$processed transaksi berulang jatuh tempo dicatat otomatis"))
            }
            runCatching { repository.refreshDailyAiSummariesIfNeeded() }
        }
    }

    fun completeOnboarding(cycleStartDay: Int, enableAppLock: Boolean, loadSampleData: Boolean) {
        viewModelScope.launch {
            repository.completeOnboarding(
                primaryCurrency = "IDR",
                cycleStartDay = cycleStartDay,
                enableAppLock = enableAppLock
            )
            if (loadSampleData) {
                repository.loadSampleSeedData()
            }
        }
    }

    fun toggleHideBalances() {
        viewModelScope.launch { repository.toggleHideBalances() }
    }

    fun saveTransaction(
        transaction: Transaction,
        recurringConfig: RecurringInputConfig? = null,
        selectedTripId: Long? = null
    ) {
        viewModelScope.launch {
            val isEdit = transaction.id != 0L
            val currentState = uiState.value
            val isSalaryReset = !isEdit && BudgetCalculator.isSalaryTransaction(
                tx = transaction,
                categories = currentState.categories,
                salaryCategoryId = currentState.budgetSettings.salaryCategoryId
            )
            recordTransactionUseCase(transaction, recurringConfig)
                .onSuccess { savedId ->
                    if (selectedTripId != null) {
                        repository.linkTransactionToTrip(savedId, selectedTripId.takeIf { it > 0L })
                    } else if (isEdit) {
                        repository.linkTransactionToTrip(savedId, null)
                    }
                    val msg = when {
                        isEdit -> "Perubahan transaksi disimpan"
                        isSalaryReset -> "Gaji tercatat! Anggaran periode baru telah direset."
                        recurringConfig != null -> "Transaksi & jadwal berulang tersimpan"
                        selectedTripId != null && selectedTripId > 0L -> "Transaksi dicatat & ditautkan ke liburan"
                        else -> "Transaksi tersimpan"
                    }
                    _events.emit(HomeEvent.ShowMessage(msg))
                }
                .onFailure { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal menyimpan transaksi"))
                }
        }
    }

    fun saveBudgetSettings(settings: BudgetSettings) {
        viewModelScope.launch {
            repository.saveBudgetSettings(settings)
            _events.emit(HomeEvent.ShowMessage("Pengaturan anggaran disimpan"))
        }
    }

    fun resetBudgetPeriodNow() {
        viewModelScope.launch {
            repository.resetBudgetPeriodNow()
            _events.emit(HomeEvent.ShowMessage("Periode anggaran direset mulai sekarang"))
        }
    }

    fun saveCustomCategory(category: Category, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val isEdit = category.id != 0L
            saveCustomCategoryUseCase(category)
                .onSuccess { newId ->
                    val verb = if (isEdit) "diperbarui" else "ditambahkan"
                    _events.emit(HomeEvent.ShowMessage("Kategori \"${category.name.trim()}\" $verb"))
                    onSaved(newId)
                }
                .onFailure { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal menyimpan kategori"))
                }
        }
    }

    fun deleteCategory(categoryId: Long, categoryName: String) {
        viewModelScope.launch {
            deleteCategoryUseCase(categoryId)
                .onSuccess { count ->
                    if (count > 0) {
                        _events.emit(HomeEvent.ShowMessage("Kategori \"$categoryName\" dihapus"))
                    }
                }
                .onFailure { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal menghapus kategori"))
                }
        }
    }

    fun deleteCategories(categoryIds: List<Long>) {
        if (categoryIds.isEmpty()) return
        viewModelScope.launch {
            runCatching { repository.deleteCategories(categoryIds) }
                .onSuccess { count ->
                    if (count > 0) {
                        _events.emit(HomeEvent.ShowMessage("${categoryIds.distinct().size} kategori dihapus"))
                    }
                }
                .onFailure { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal menghapus kategori"))
                }
        }
    }

    fun toggleRecurringRuleActive(ruleId: Long, active: Boolean) {
        viewModelScope.launch {
            repository.toggleRecurringRuleActive(ruleId, active)
        }
    }

    fun deleteRecurringRule(ruleId: Long) {
        viewModelScope.launch {
            repository.deleteRecurringRule(ruleId)
            _events.emit(HomeEvent.ShowMessage("Jadwal transaksi berulang dihapus"))
        }
    }

    fun deleteRecurringRules(ruleIds: List<Long>) {
        if (ruleIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteRecurringRules(ruleIds)
            if (count > 0) {
                _events.emit(HomeEvent.ShowMessage("$count jadwal transaksi berulang dihapus"))
            }
        }
    }

    fun runDueRecurringNow() {
        viewModelScope.launch {
            val count = repository.processDueRecurringRules()
            val msg = if (count > 0) {
                "$count transaksi berulang jatuh tempo dicatat"
            } else {
                "Belum ada transaksi berulang yang jatuh tempo saat ini"
            }
            _events.emit(HomeEvent.ShowMessage(msg))
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            val deleted = softDeleteTransactionUseCase(transactionId)
            if (deleted != null) {
                _events.emit(
                    HomeEvent.ShowUndoDelete(
                        transactionId = deleted.id,
                        message = "Transaksi dihapus"
                    )
                )
            }
        }
    }

    fun deleteTransactions(transactionIds: List<Long>) {
        if (transactionIds.isEmpty()) return
        viewModelScope.launch {
            val deleted = softDeleteTransactionsUseCase(transactionIds)
            if (deleted.isNotEmpty()) {
                _events.emit(
                    HomeEvent.ShowUndoBulkDelete(
                        transactionIds = deleted.map { it.id },
                        message = "${deleted.size} transaksi dihapus"
                    )
                )
            }
        }
    }

    fun undoDelete(transactionId: Long) {
        viewModelScope.launch {
            restoreTransactionUseCase(transactionId)
        }
    }

    fun undoBulkDelete(transactionIds: List<Long>) {
        if (transactionIds.isEmpty()) return
        viewModelScope.launch {
            val restored = restoreTransactionsUseCase(transactionIds)
            if (restored > 0) {
                _events.emit(HomeEvent.ShowMessage("$restored transaksi dipulihkan"))
            }
        }
    }
}
