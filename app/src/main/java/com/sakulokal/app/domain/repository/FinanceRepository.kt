package com.sakulokal.app.domain.repository

import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun observePreferences(): Flow<AppPreferences>
    fun observeWallets(): Flow<List<Wallet>>
    fun observeCategories(): Flow<List<Category>>
    fun observeRecurringRules(): Flow<List<RecurringRule>>
    fun observeBudgetSettings(): Flow<BudgetSettings>
    fun observePostedTransactions(): Flow<List<TransactionWithDetails>>
    fun observeDraftTransactions(): Flow<List<TransactionWithDetails>>
    fun observeDraftCount(): Flow<Int>

    suspend fun completeOnboarding(
        primaryCurrency: String,
        cycleStartDay: Int,
        enableAppLock: Boolean,
        pinHash: String? = null,
        pinSalt: String? = null
    )

    suspend fun toggleHideBalances()
    suspend fun ensureDefaultCategoriesSeeded()
    suspend fun saveCustomCategory(category: Category): Long

    suspend fun saveWallet(wallet: Wallet): Long
    suspend fun reconcileWallet(walletId: Long, actualBalanceIdr: Long, note: String): Long

    suspend fun recordTransaction(transaction: Transaction): Long
    suspend fun saveRecurringRule(rule: RecurringRule): Long
    suspend fun toggleRecurringRuleActive(ruleId: Long, active: Boolean)
    suspend fun deleteRecurringRule(ruleId: Long)
    suspend fun processDueRecurringRules(nowMillis: Long = System.currentTimeMillis()): Int

    suspend fun saveBudgetSettings(settings: BudgetSettings)
    suspend fun resetBudgetPeriodNow()

    suspend fun confirmDraftTransaction(transactionId: Long)
    suspend fun softDeleteTransaction(transactionId: Long): Transaction?
    suspend fun restoreSoftDeletedTransaction(transactionId: Long): Boolean
    suspend fun findByReceiptCode(receiptCode: String): Transaction?

    suspend fun mergeTopUpPairAsTransfer(
        debitTransactionId: Long,
        creditTransactionId: Long
    ): Long

    fun searchAndFilter(
        transactions: List<TransactionWithDetails>,
        filter: TransactionFilter
    ): List<TransactionWithDetails>

    suspend fun importTransactions(entries: List<com.sakulokal.app.domain.model.ImportedTransactionEntry>): Int

    suspend fun loadSampleSeedData()
    suspend fun clearAllData()
}
