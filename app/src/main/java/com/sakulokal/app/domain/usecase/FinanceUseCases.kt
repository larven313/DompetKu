package com.sakulokal.app.domain.usecase

import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.HomeUiState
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
    operator fun invoke(): Flow<HomeUiState> = combine(
        repository.observePreferences(),
        repository.observeWallets(),
        repository.observeCategories(),
        repository.observePostedTransactions(),
        repository.observeDraftCount()
    ) { prefs, wallets, categories, posted, draftCount ->
        val (startMillis, endMillis) = IndonesianFormatters.currentCycleBounds(prefs.cycleStartDay)
        val summary = AccountingRules.calculateCashflowSummary(
            transactions = posted.map { it.transaction },
            wallets = wallets,
            cycleStartMillis = startMillis,
            cycleEndMillis = endMillis
        )
        HomeUiState(
            preferences = prefs,
            summary = summary,
            wallets = wallets,
            categories = categories,
            recentTransactions = posted.take(8),
            draftCount = draftCount
        )
    }
}

class RecordTransactionUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(transaction: Transaction): Result<Long> = runCatching {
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
                // Simpan sebagai draft agar user bisa meninjau duplikat
                return@runCatching repository.recordTransaction(
                    transaction.copy(isDraft = true, isVerified = false)
                )
            }
        }

        repository.recordTransaction(transaction)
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

class RestoreTransactionUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    suspend operator fun invoke(transactionId: Long): Boolean =
        repository.restoreSoftDeletedTransaction(transactionId)
}

class FilterTransactionsUseCase @Inject constructor(
    private val repository: FinanceRepository
) {
    operator fun invoke(
        transactions: List<TransactionWithDetails>,
        filter: TransactionFilter
    ): List<TransactionWithDetails> = repository.searchAndFilter(transactions, filter)
}
