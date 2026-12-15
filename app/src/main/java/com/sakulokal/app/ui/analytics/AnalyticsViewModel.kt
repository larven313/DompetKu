package com.sakulokal.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.data.ai.AiConfigState
import com.sakulokal.app.data.ai.AiConfigStorage
import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyticsUiState(
    val selectedPeriod: AiPeriodType = AiPeriodType.MONTH,
    val customStartMillis: Long = System.currentTimeMillis() - 14L * 86_400_000L,
    val customEndMillis: Long = System.currentTimeMillis(),
    val isLoadingSummary: Boolean = false,
    val activeSummary: AiSummaryRecord? = null,
    val questionInput: String = "",
    val qaAnswer: String? = null,
    val isAnsweringQuestion: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    aiConfigStorage: AiConfigStorage
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AnalyticsUiState(
            customStartMillis = AiSummarySchedulerPolicy.resolvePeriodBounds(AiPeriodType.WEEK).first,
            customEndMillis = System.currentTimeMillis()
        )
    )
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    val aiConfigState: StateFlow<AiConfigState> = aiConfigStorage.configState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = aiConfigStorage.configState.value
    )

    init {
        loadSummaryForCurrentPeriod(forceRefresh = false)
    }

    fun selectPeriod(periodType: AiPeriodType) {
        _uiState.update {
            it.copy(
                selectedPeriod = periodType,
                qaAnswer = null,
                errorMessage = null
            )
        }
        if (periodType != AiPeriodType.CUSTOM) {
            loadSummaryForCurrentPeriod(forceRefresh = false)
        }
    }

    fun updateCustomRange(startMillis: Long, endMillis: Long) {
        val normalizedStart = minOf(startMillis, endMillis)
        val normalizedEnd = maxOf(startMillis, endMillis)
        _uiState.update {
            it.copy(
                selectedPeriod = AiPeriodType.CUSTOM,
                customStartMillis = normalizedStart,
                customEndMillis = normalizedEnd,
                qaAnswer = null
            )
        }
    }

    fun analyzeNow() {
        loadSummaryForCurrentPeriod(forceRefresh = true)
    }

    fun loadSummaryForCurrentPeriod(forceRefresh: Boolean = false) {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSummary = true, errorMessage = null) }
            runCatching {
                repository.getOrAnalyzeAiSummary(
                    periodType = current.selectedPeriod,
                    customStartMillis = current.customStartMillis,
                    customEndMillis = current.customEndMillis,
                    forceRefresh = forceRefresh
                )
            }.onSuccess { record ->
                _uiState.update {
                    it.copy(
                        isLoadingSummary = false,
                        activeSummary = record,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingSummary = false,
                        errorMessage = err.message ?: "Gagal menganalisis ringkasan AI"
                    )
                }
            }
        }
    }

    fun updateQuestionInput(text: String) {
        _uiState.update { it.copy(questionInput = text) }
    }

    fun askAiQuestion() {
        val current = _uiState.value
        val trimmed = current.questionInput.trim()
        if (trimmed.isEmpty() || current.isAnsweringQuestion) return

        viewModelScope.launch {
            _uiState.update { it.copy(isAnsweringQuestion = true, errorMessage = null) }
            runCatching {
                repository.askAiFinancialQuestion(
                    question = trimmed,
                    periodType = current.selectedPeriod,
                    customStartMillis = current.customStartMillis,
                    customEndMillis = current.customEndMillis
                )
            }.onSuccess { answer ->
                _uiState.update {
                    it.copy(
                        isAnsweringQuestion = false,
                        qaAnswer = answer,
                        questionInput = ""
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAnsweringQuestion = false,
                        errorMessage = err.message ?: "Gagal menjawab pertanyaan"
                    )
                }
            }
        }
    }
}
