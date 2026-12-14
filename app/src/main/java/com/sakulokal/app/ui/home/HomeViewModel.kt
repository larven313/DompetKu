package com.sakulokal.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.domain.model.HomeUiState
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.ObserveHomeSummaryUseCase
import com.sakulokal.app.domain.usecase.RecordTransactionUseCase
import com.sakulokal.app.domain.usecase.RestoreTransactionUseCase
import com.sakulokal.app.domain.usecase.SoftDeleteTransactionUseCase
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
    data class ShowMessage(val message: String) : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeHomeSummaryUseCase: ObserveHomeSummaryUseCase,
    private val repository: FinanceRepository,
    private val recordTransactionUseCase: RecordTransactionUseCase,
    private val softDeleteTransactionUseCase: SoftDeleteTransactionUseCase,
    private val restoreTransactionUseCase: RestoreTransactionUseCase
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = observeHomeSummaryUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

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

    fun saveTransaction(transaction: Transaction) {
        viewModelScope.launch {
            recordTransactionUseCase(transaction)
                .onSuccess {
                    _events.emit(HomeEvent.ShowMessage("Transaksi tersimpan"))
                }
                .onFailure { err ->
                    _events.emit(HomeEvent.ShowMessage(err.message ?: "Gagal menyimpan transaksi"))
                }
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

    fun undoDelete(transactionId: Long) {
        viewModelScope.launch {
            restoreTransactionUseCase(transactionId)
        }
    }
}
