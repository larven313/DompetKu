package com.sakulokal.app.domain.repository

import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.DebtDirection
import com.sakulokal.app.domain.model.DebtItem
import com.sakulokal.app.domain.model.NotificationLogItem
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.ProductCatalogItem
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.SavingsGoalItem
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.TripPlan
import com.sakulokal.app.domain.model.Wallet
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun observePreferences(): Flow<AppPreferences>
    fun observeWallets(): Flow<List<Wallet>>
    fun observeCategories(): Flow<List<Category>>
    fun observeRecurringRules(): Flow<List<RecurringRule>>
    fun observeBudgetSettings(): Flow<BudgetSettings>
    fun observePostedTransactions(): Flow<List<TransactionWithDetails>>
    fun observePostedTransactionsInRange(startMillis: Long?, endMillis: Long?): Flow<List<TransactionWithDetails>>
    fun observeDraftTransactions(): Flow<List<TransactionWithDetails>>
    fun observeDraftCount(): Flow<Int>

    // Drawer secondary modules
    fun observeSavingsGoals(): Flow<List<SavingsGoalItem>>
    fun observeDebts(): Flow<List<DebtItem>>
    fun observeProductCatalog(): Flow<List<ProductCatalogItem>>
    fun observeNotificationRules(): Flow<List<NotificationRuleItem>>
    fun observeNotificationLogs(): Flow<List<NotificationLogItem>>
    fun observeAiSummaries(): Flow<List<AiSummaryRecord>>
    fun observeTrips(): Flow<List<TripPlan>>
    fun observeTripLinks(): Flow<Map<Long, Long>>
    fun observeInvestmentCashByWallet(): Flow<Map<Long, Long>>
    fun observeReceiptTrainingProfiles(): Flow<List<ReceiptTrainingProfile>>

    suspend fun completeOnboarding(
        primaryCurrency: String,
        cycleStartDay: Int,
        enableAppLock: Boolean,
        pinHash: String? = null,
        pinSalt: String? = null
    )

    suspend fun updateAppPreferences(
        primaryCurrency: String? = null,
        cycleStartDay: Int? = null,
        appLockEnabled: Boolean? = null,
        biometricEnabled: Boolean? = null,
        pinHash: String? = null,
        pinSalt: String? = null
    )

    suspend fun toggleHideBalances()
    suspend fun ensureDefaultCategoriesSeeded()
    suspend fun saveCustomCategory(category: Category): Long
    suspend fun deleteCategory(categoryId: Long): Int
    suspend fun deleteCategories(categoryIds: Collection<Long>): Int

    suspend fun saveWallet(wallet: Wallet): Long
    suspend fun archiveWallets(walletIds: Collection<Long>): Int
    suspend fun restoreArchivedWallets(walletIds: Collection<Long>): Int
    suspend fun reconcileWallet(walletId: Long, actualBalanceIdr: Long, note: String): Long

    suspend fun recordTransaction(transaction: Transaction): Long
    suspend fun saveRecurringRule(rule: RecurringRule): Long
    suspend fun toggleRecurringRuleActive(ruleId: Long, active: Boolean)
    suspend fun deleteRecurringRule(ruleId: Long)
    suspend fun deleteRecurringRules(ruleIds: Collection<Long>): Int
    suspend fun processDueRecurringRules(nowMillis: Long = System.currentTimeMillis()): Int

    suspend fun saveBudgetSettings(settings: BudgetSettings)
    suspend fun resetBudgetPeriodNow()

    suspend fun saveSavingsGoal(goal: SavingsGoalItem): Long
    suspend fun contributeToSavingsGoal(goalId: Long, amountIdr: Long, sourceWalletId: Long): Long
    suspend fun deleteSavingsGoal(goalId: Long)
    suspend fun deleteSavingsGoals(goalIds: Collection<Long>): Int

    suspend fun createDebt(
        direction: DebtDirection,
        counterpartyName: String,
        principalIdr: Long,
        walletId: Long,
        dueDateMillis: Long?,
        note: String
    ): Long

    suspend fun recordDebtPayment(
        debtId: Long,
        principalPaidIdr: Long,
        interestOrFeeIdr: Long,
        walletId: Long
    ): Long

    suspend fun deleteDebt(debtId: Long)
    suspend fun deleteDebts(debtIds: Collection<Long>): Int

    suspend fun saveProductCatalogItem(item: ProductCatalogItem): Long
    suspend fun deleteProductCatalogItem(id: Long)
    suspend fun deleteProductCatalogItems(ids: Collection<Long>): Int

    suspend fun ensureDefaultNotificationRulesSeeded()
    suspend fun saveNotificationRule(rule: NotificationRuleItem): Long
    suspend fun deleteNotificationRule(ruleId: Long)
    suspend fun deleteNotificationRules(ruleIds: Collection<Long>): Int
    suspend fun clearNotificationLogs()

    suspend fun confirmDraftTransaction(transactionId: Long)
    suspend fun softDeleteTransaction(transactionId: Long): Transaction?
    suspend fun softDeleteTransactions(transactionIds: Collection<Long>): List<Transaction>
    suspend fun restoreSoftDeletedTransaction(transactionId: Long): Boolean
    suspend fun restoreSoftDeletedTransactions(transactionIds: Collection<Long>): Int
    suspend fun findByReceiptCode(receiptCode: String): Transaction?

    suspend fun mergeTopUpPairAsTransfer(
        debitTransactionId: Long,
        creditTransactionId: Long
    ): Long

    fun searchAndFilter(
        transactions: List<TransactionWithDetails>,
        filter: TransactionFilter,
        cycleStartDay: Int = 1
    ): List<TransactionWithDetails>

    suspend fun importTransactions(entries: List<com.sakulokal.app.domain.model.ImportedTransactionEntry>): Int
    suspend fun buildFullBackupJson(): String
    suspend fun restoreFullBackupJson(jsonPayload: String): Int

    suspend fun refreshDailyAiSummariesIfNeeded()
    suspend fun getOrAnalyzeAiSummary(
        periodType: AiPeriodType,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        forceRefresh: Boolean = false
    ): AiSummaryRecord
    suspend fun askAiFinancialQuestion(
        question: String,
        periodType: AiPeriodType,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null
    ): String

    suspend fun saveTrip(trip: TripPlan): Long
    suspend fun deleteTrips(tripIds: Collection<Long>): Int
    suspend fun linkTransactionToTrip(transactionId: Long, tripId: Long?)
    suspend fun setInvestmentCash(walletId: Long, cashIdr: Long)
    suspend fun saveReceiptTrainingProfile(profile: ReceiptTrainingProfile): Long
    suspend fun deleteReceiptTrainingProfiles(ids: Collection<Long>): Int
    suspend fun loadSampleSeedData()
    suspend fun clearAllData()
}
