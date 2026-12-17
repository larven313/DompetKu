package com.sakulokal.app.domain.usecase

import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.calculator.RecurringScheduleCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.HomeUiState
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.repository.FinanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class ObserveHomeSummaryUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    operator fun invoke(): Flow<HomeUiState> {
        val coreFlow = combine(
            repository.observePreferences(),
            repository.observeWallets(),
            repository.observeCategories(),
            repository.observeRecurringRules(),
            repository.observePostedTransactions()
        ) { prefs, wallets, categories, rules, posted ->
            CoreBundle(prefs, wallets, categories, rules, posted)
        }
        return combine(
            coreFlow,
            repository.observeDraftCount(),
            repository.observeBudgetSettings(),
            repository.observeAiSummaries()
        ) { core, draftCount, budgetSettings, aiSummaries ->
            val (startMillis, endMillis) = IndonesianFormatters.currentCycleBounds(core.prefs.cycleStartDay)
            val postedTxs = core.posted.map { it.transaction }
            val summary = AccountingRules.calculateCashflowSummary(
                transactions = postedTxs,
                wallets = core.wallets,
                cycleStartMillis = startMillis,
                cycleEndMillis = endMillis
            )
            val budgetSummary = BudgetCalculator.calculateBudgetSummary(
                transactions = postedTxs,
                wallets = core.wallets,
                categories = core.categories,
                settings = budgetSettings
            )
            val monthKey = AiSummarySchedulerPolicy.cacheKeyFor(AiPeriodType.MONTH)
            val homeAi = aiSummaries.firstOrNull { it.cacheKey == monthKey }
                ?: aiSummaries.firstOrNull { it.periodType == AiPeriodType.MONTH }

            HomeUiState(
                preferences = core.prefs,
                summary = summary,
                wallets = core.wallets,
                categories = core.categories,
                recurringRules = core.recurringRules,
                recentTransactions = core.posted.take(8),
                allPostedTransactions = core.posted,
                draftCount = draftCount,
                budgetSettings = budgetSettings,
                budgetSummary = budgetSummary,
                homeAiSummary = homeAi
            )
        }
    }

    private data class CoreBundle(
        val prefs: com.sakulokal.app.domain.model.AppPreferences,
        val wallets: List<com.sakulokal.app.domain.model.Wallet>,
        val categories: List<Category>,
        val recurringRules: List<RecurringRule>,
        val posted: List<TransactionWithDetails>
    )
}

data class RecurringInputConfig(
    val title: String,
    val frequency: RecurrenceFrequency,
    val customIntervalValue: Int = 1,
    val customIntervalUnit: CustomIntervalUnit = CustomIntervalUnit.MONTHS
)

class RecordTransactionUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(
        transaction: Transaction,
        recurringConfig: RecurringInputConfig? = null
    ): Result<Long> = runCatching {
        require(transaction.amountIdr > 0L) { "Nominal transaksi harus lebih dari Rp0" }
        AccountingRules.validateSplits(transaction.amountIdr, transaction.splits)

        if (transaction.type == TransactionType.TRANSFER) {
            val destId = requireNotNull(transaction.destinationWalletId) {
                "Pilih dompet tujuan transfer"
            }
            require(destId != transaction.sourceWalletId) {
                "Dompet asal dan tujuan tidak boleh sama"
            }
        }

        if (!transaction.receiptCode.isNullOrBlank()) {
            val duplicate = repository.findByReceiptCode(transaction.receiptCode)
            if (duplicate != null && duplicate.id != transaction.id) {
                return@runCatching repository.recordTransaction(
                    transaction.copy(isDraft = true, isVerified = false)
                )
            }
        }

        val savedId = repository.recordTransaction(transaction)

        if (recurringConfig != null && transaction.id == 0L) {
            val nextDue = RecurringScheduleCalculator.computeNextOccurrence(
                fromEpochMillis = transaction.occurredAt,
                frequency = recurringConfig.frequency,
                customIntervalValue = recurringConfig.customIntervalValue,
                customIntervalUnit = recurringConfig.customIntervalUnit
            )
            repository.saveRecurringRule(
                RecurringRule(
                    title = recurringConfig.title.ifBlank { transaction.merchantName.ifBlank { "Transaksi Berulang" } },
                    type = transaction.type,
                    amountIdr = transaction.amountIdr,
                    interestOrFeeIdr = transaction.interestOrFeeIdr,
                    walletId = transaction.sourceWalletId,
                    destinationWalletId = transaction.destinationWalletId,
                    categoryId = transaction.categoryId,
                    subCategoryId = transaction.subCategoryId,
                    frequency = recurringConfig.frequency,
                    customIntervalValue = recurringConfig.customIntervalValue,
                    customIntervalUnit = recurringConfig.customIntervalUnit,
                    nextDueAt = nextDue,
                    autoCreateTransaction = true,
                    note = transaction.note
                )
            )
        }

        savedId
    }
}

class SaveCustomCategoryUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(category: Category): Result<Long> = runCatching {
        require(category.name.trim().isNotEmpty()) { "Nama kategori wajib diisi" }
        repository.saveCustomCategory(category.copy(name = category.name.trim()))
    }
}

class DeleteCategoryUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(categoryId: Long): Result<Int> = runCatching {
        repository.deleteCategory(categoryId)
    }
}

class ReconcileWalletUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(
        walletId: Long,
        actualBalanceIdr: Long,
        note: String = "Rekonsiliasi saldo manual"
    ): Result<Long> = runCatching {
        repository.reconcileWallet(walletId, actualBalanceIdr, note)
    }
}

class SoftDeleteTransactionUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(transactionId: Long): Transaction? =
        repository.softDeleteTransaction(transactionId)
}

class SoftDeleteTransactionsUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(transactionIds: Collection<Long>): List<Transaction> =
        repository.softDeleteTransactions(transactionIds)
}

class RestoreTransactionUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(transactionId: Long): Boolean =
        repository.restoreSoftDeletedTransaction(transactionId)
}

class RestoreTransactionsUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(transactionIds: Collection<Long>): Int =
        repository.restoreSoftDeletedTransactions(transactionIds)
}

class FilterTransactionsUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    operator fun invoke(
        transactions: List<TransactionWithDetails>,
        filter: TransactionFilter,
        cycleStartDay: Int = 1
    ): List<TransactionWithDetails> = repository.searchAndFilter(transactions, filter, cycleStartDay)
}
