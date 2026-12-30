package com.sakulokal.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.sakulokal.app.data.ai.AiConfigStorage
import com.sakulokal.app.data.ai.GeminiAiSummaryClient
import com.sakulokal.app.data.local.SakuLokalDatabase
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.DebtEntity
import com.sakulokal.app.data.local.entity.DebtPaymentEntity
import com.sakulokal.app.data.local.entity.NotificationRuleEntity
import com.sakulokal.app.data.local.entity.ProductCatalogEntity
import com.sakulokal.app.data.local.entity.RecurringBillEntity
import com.sakulokal.app.data.local.entity.SavingsGoalEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import com.sakulokal.app.data.mapper.toDomain
import com.sakulokal.app.data.mapper.toEntity
import com.sakulokal.app.domain.ai.AiAggregatePayloadBuilder
import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.ai.LocalFinancialSummaryGenerator
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.calculator.RecurringScheduleCalculator
import com.sakulokal.app.domain.calculator.TransactionFilterEngine
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.BudgetAllocation
import com.sakulokal.app.domain.model.BudgetBucket
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.BudgetTargetKind
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.DebtDirection
import com.sakulokal.app.domain.model.DebtItem
import com.sakulokal.app.domain.model.ImportedTransactionEntry
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.NotificationLogItem
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.ProductCatalogItem
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.SavingsGoalItem
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.TripPlan
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletBrandIconResolver
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.service.ReceiptScannerHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomFinanceRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SakuLokalDatabase,
    private val aiConfigStorage: AiConfigStorage,
    private val geminiAiSummaryClient: GeminiAiSummaryClient
) : FinanceRepository {

    private val preferenceDao = database.preferenceDao()
    private val walletDao = database.walletDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val recurringBillDao = database.recurringBillDao()
    private val automationDao = database.automationDao()
    private val savingsGoalDao = database.savingsGoalDao()
    private val debtDao = database.debtDao()
    private val aiSummaryDao = database.aiSummaryDao()

    private val budgetPrefs by lazy {
        context.applicationContext.getSharedPreferences("sakulokal_budget_prefs", Context.MODE_PRIVATE)
    }
    private val storedBudgetState = MutableStateFlow<BudgetSettings?>(null)
    private val storedTrips = MutableStateFlow<List<TripPlan>>(emptyList())
    private val storedTripLinks = MutableStateFlow<Map<Long, Long>>(emptyMap())
    private val storedInvestmentCash = MutableStateFlow<Map<Long, Long>>(emptyMap())
    private val storedReceiptProfiles = MutableStateFlow<List<ReceiptTrainingProfile>>(emptyList())

    init {
        storedBudgetState.value = readBudgetSettingsFromPrefs()
        storedTrips.value = readTripsFromPrefs()
        storedTripLinks.value = readTripLinksFromPrefs()
        storedInvestmentCash.value = readInvestmentCashFromPrefs()
        storedReceiptProfiles.value = ReceiptScannerHelper.loadTrainingProfiles(context)
    }

    override fun observePreferences(): Flow<AppPreferences> =
        preferenceDao.observePreferences().map { it?.toDomain() ?: AppPreferences() }

    override fun observeWallets(): Flow<List<Wallet>> =
        walletDao.observeActiveWallets().map { list -> list.map { it.toDomain() } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeRecurringRules(): Flow<List<RecurringRule>> =
        recurringBillDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeBudgetSettings(): Flow<BudgetSettings> =
        combine(storedBudgetState, observeCategories()) { stored, cats ->
            stored ?: BudgetCalculator.createDefaultBudgetSettings(cats)
        }

    override fun observePostedTransactions(): Flow<List<TransactionWithDetails>> =
        combine(
            transactionDao.observePostedTransactions(),
            categoryDao.observeAll()
        ) { relations, categories ->
            val catMap = categories.associate { it.id to it.toDomain() }
            relations.map { it.toDomain(catMap) }
        }

    override fun observePostedTransactionsInRange(
        startMillis: Long?,
        endMillis: Long?
    ): Flow<List<TransactionWithDetails>> =
        combine(
            transactionDao.observePostedTransactionsInRange(startMillis, endMillis),
            categoryDao.observeAll()
        ) { relations, categories ->
            val catMap = categories.associate { it.id to it.toDomain() }
            relations.map { it.toDomain(catMap) }
        }

    override fun observeDraftTransactions(): Flow<List<TransactionWithDetails>> =
        combine(
            transactionDao.observeDraftTransactions(),
            categoryDao.observeAll()
        ) { relations, categories ->
            val catMap = categories.associate { it.id to it.toDomain() }
            relations.map { it.toDomain(catMap) }
        }

    override fun observeDraftCount(): Flow<Int> = transactionDao.observeDraftCount()

    override fun observeSavingsGoals(): Flow<List<SavingsGoalItem>> =
        savingsGoalDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeDebts(): Flow<List<DebtItem>> =
        debtDao.observeAllDebts().map { list -> list.map { it.toDomain() } }

    override fun observeProductCatalog(): Flow<List<ProductCatalogItem>> =
        automationDao.observeProductCatalog().map { list -> list.map { it.toDomain() } }

    override fun observeNotificationRules(): Flow<List<NotificationRuleItem>> =
        automationDao.observeNotificationRules().map { list -> list.map { it.toDomain() } }

    override fun observeNotificationLogs(): Flow<List<NotificationLogItem>> =
        automationDao.observeRecentNotificationLogs().map { list -> list.map { it.toDomain() } }

    override fun observeAiSummaries(): Flow<List<AiSummaryRecord>> =
        aiSummaryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeTrips(): Flow<List<TripPlan>> = storedTrips.asStateFlow()

    override fun observeTripLinks(): Flow<Map<Long, Long>> = storedTripLinks.asStateFlow()

    override fun observeInvestmentCashByWallet(): Flow<Map<Long, Long>> = storedInvestmentCash.asStateFlow()

    override fun observeReceiptTrainingProfiles(): Flow<List<ReceiptTrainingProfile>> =
        storedReceiptProfiles.asStateFlow()

    override suspend fun completeOnboarding(
        primaryCurrency: String,
        cycleStartDay: Int,
        enableAppLock: Boolean,
        pinHash: String?,
        pinSalt: String?
    ) {
        database.withTransaction {
            ensureDefaultCategoriesSeeded()
            var wallets = walletDao.getAllWallets()
            if (wallets.isEmpty()) {
                val now = System.currentTimeMillis()
                walletDao.insert(
                    WalletEntity(
                        name = "Uang Cash",
                        type = WalletType.CASH,
                        balanceIdr = 0L,
                        initialBalanceIdr = 0L,
                        iconKey = "cash",
                        sortOrder = 0,
                        updatedAt = now
                    )
                )
                wallets = walletDao.getAllWallets()
            }
            val current = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            val safeDay = cycleStartDay.coerceIn(1, 28)
            preferenceDao.upsert(
                current.copy(
                    onboardingCompleted = true,
                    primaryCurrency = primaryCurrency,
                    cycleStartDay = safeDay,
                    appLockEnabled = enableAppLock,
                    pinHash = pinHash,
                    pinSalt = pinSalt,
                    defaultWalletId = current.defaultWalletId ?: wallets.firstOrNull()?.id
                )
            )
            syncSalaryRecurringRuleInternal(
                cycleStartDay = safeDay,
                preferredAmountIdr = storedBudgetState.value?.manualBaseSalaryIdr?.takeIf { it > 0L },
                preferredCategoryId = storedBudgetState.value?.salaryCategoryId
            )
        }
    }

    override suspend fun updateAppPreferences(
        primaryCurrency: String?,
        cycleStartDay: Int?,
        appLockEnabled: Boolean?,
        biometricEnabled: Boolean?,
        pinHash: String?,
        pinSalt: String?
    ) {
        database.withTransaction {
            val current = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            val resolvedCycleDay = cycleStartDay?.coerceIn(1, 28) ?: current.cycleStartDay
            preferenceDao.upsert(
                current.copy(
                    primaryCurrency = primaryCurrency ?: current.primaryCurrency,
                    cycleStartDay = resolvedCycleDay,
                    appLockEnabled = appLockEnabled ?: current.appLockEnabled,
                    biometricEnabled = biometricEnabled ?: current.biometricEnabled,
                    pinHash = pinHash ?: current.pinHash,
                    pinSalt = pinSalt ?: current.pinSalt
                )
            )
            if (cycleStartDay != null) {
                syncSalaryRecurringRuleInternal(
                    cycleStartDay = resolvedCycleDay,
                    preferredAmountIdr = storedBudgetState.value?.manualBaseSalaryIdr?.takeIf { it > 0L },
                    preferredCategoryId = storedBudgetState.value?.salaryCategoryId
                )
            }
        }
    }

    override suspend fun toggleHideBalances() {
        database.withTransaction {
            val current = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            preferenceDao.upsert(current.copy(hideBalances = !current.hideBalances))
        }
    }

    override suspend fun ensureDefaultCategoriesSeeded() {
        if (categoryDao.count() > 0) return

        val foodId = categoryDao.insert(
            CategoryEntity(name = "Makanan & Minuman", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "food", colorHex = 0xFFEA580CL, isDefault = true)
        )
        val billsId = categoryDao.insert(
            CategoryEntity(name = "Tagihan & Utilitas", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "bills", colorHex = 0xFF0284C7L, isDefault = true)
        )
        val transportId = categoryDao.insert(
            CategoryEntity(name = "Transportasi", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "transport", colorHex = 0xFF7C3AEDL, isDefault = true)
        )
        val groceriesId = categoryDao.insert(
            CategoryEntity(name = "Belanja Harian", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "groceries", colorHex = 0xFF0D9488L, isDefault = true)
        )
        val healthId = categoryDao.insert(
            CategoryEntity(name = "Kesehatan", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "health", colorHex = 0xFFE11D48L, isDefault = true)
        )
        val lifestyleId = categoryDao.insert(
            CategoryEntity(name = "Hiburan & Hobi", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.WANTS, iconKey = "lifestyle", colorHex = 0xFFDB2777L, isDefault = true)
        )
        categoryDao.insert(
            CategoryEntity(name = "Biaya Admin & Bunga", kind = CategoryKind.DEBT_FEE, budgetBucket = BudgetBucket.NEEDS, iconKey = "fee", colorHex = 0xFF64748BL, isDefault = true)
        )

        val salaryId = categoryDao.insert(
            CategoryEntity(name = "Gaji", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "salary", colorHex = 0xFF047857L, isDefault = true)
        )
        val bonusId = categoryDao.insert(
            CategoryEntity(name = "Bonus & Freelance", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "bonus", colorHex = 0xFF059669L, isDefault = true)
        )
        val investId = categoryDao.insert(
            CategoryEntity(name = "Hasil Investasi", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "invest", colorHex = 0xFF2563EBL, isDefault = true)
        )
        categoryDao.insert(
            CategoryEntity(name = "Hadiah & Cashback", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "gift", colorHex = 0xFFD97706L, isDefault = true)
        )

        val subCategories = listOf(
            CategoryEntity(name = "Makan Harian", parentId = foodId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "food", colorHex = 0xFFEA580CL, isDefault = true),
            CategoryEntity(name = "Kopi & Camilan", parentId = foodId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.WANTS, iconKey = "coffee", colorHex = 0xFFEA580CL, isDefault = true),
            CategoryEntity(name = "Listrik", parentId = billsId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "bolt", colorHex = 0xFF0284C7L, isDefault = true),
            CategoryEntity(name = "Sewa Rumah / Kos", parentId = billsId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "home", colorHex = 0xFF0284C7L, isDefault = true),
            CategoryEntity(name = "Internet & Pulsa", parentId = billsId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "wifi", colorHex = 0xFF0284C7L, isDefault = true),
            CategoryEntity(name = "Bensin", parentId = transportId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "transport", colorHex = 0xFF7C3AEDL, isDefault = true),
            CategoryEntity(name = "Ojek & Taksi Online", parentId = transportId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "transport", colorHex = 0xFF7C3AEDL, isDefault = true),
            CategoryEntity(name = "Minimarket", parentId = groceriesId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "groceries", colorHex = 0xFF0D9488L, isDefault = true),
            CategoryEntity(name = "Obat & Klinik", parentId = healthId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "health", colorHex = 0xFFE11D48L, isDefault = true),
            CategoryEntity(name = "Langganan Digital", parentId = lifestyleId, kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.WANTS, iconKey = "lifestyle", colorHex = 0xFFDB2777L, isDefault = true),
            CategoryEntity(name = "Gaji Pokok", parentId = salaryId, kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "salary", colorHex = 0xFF047857L, isDefault = true),
            CategoryEntity(name = "Tunjangan", parentId = salaryId, kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "salary", colorHex = 0xFF047857L, isDefault = true),
            CategoryEntity(name = "Proyek Lepas", parentId = bonusId, kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "bonus", colorHex = 0xFF059669L, isDefault = true),
            CategoryEntity(name = "Dividen / Imbal Hasil", parentId = investId, kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "invest", colorHex = 0xFF2563EBL, isDefault = true)
        )
        categoryDao.insertAll(subCategories)
    }

    override suspend fun saveCustomCategory(category: Category): Long {
        val previous = if (category.id != 0L) categoryDao.getById(category.id)?.toDomain() else null
        val savedId = database.withTransaction {
            if (category.id == 0L) {
                categoryDao.insert(category.copy(isDefault = false).toEntity())
            } else {
                categoryDao.update(category.toEntity())
                category.id
            }
        }
        if (category.id != 0L && storedBudgetState.value != null) {
            val currentBudget = storedBudgetState.value!!
            val updatedAllocs = currentBudget.allocations.map { alloc ->
                if (alloc.categoryId == category.id) {
                    alloc.copy(
                        name = if (previous != null && alloc.name.trim() == previous.name.trim()) {
                            category.name.trim()
                        } else {
                            alloc.name
                        },
                        iconKey = category.iconKey,
                        colorHex = category.colorHex
                    )
                } else {
                    alloc
                }
            }
            if (updatedAllocs != currentBudget.allocations) {
                saveBudgetSettings(currentBudget.copy(allocations = updatedAllocs))
            }
        }
        return savedId
    }

    override suspend fun deleteCategory(categoryId: Long): Int =
        deleteCategories(listOf(categoryId))

    override suspend fun deleteCategories(categoryIds: Collection<Long>): Int {
        val targetSet = categoryIds.toSet()
        if (targetSet.isEmpty()) return 0

        val deletedIds = database.withTransaction {
            val allCategories = categoryDao.getAll()
            val directTargets = allCategories.filter { it.id in targetSet }
            if (directTargets.isEmpty()) return@withTransaction emptyList()
            val directIds = directTargets.map { it.id }.toSet()
            val childIds = allCategories.filter { it.parentId in directIds }.map { it.id }
            val allToDelete = (directIds + childIds).distinct()

            recurringBillDao.clearSubCategories(allToDelete)

            val splitTxIds = transactionDao.findTransactionIdsWithSplitCategories(allToDelete)
            if (splitTxIds.isNotEmpty()) {
                transactionDao.deleteSplitsForTransactions(splitTxIds)
            }
            transactionDao.clearSplitSubCategories(allToDelete)

            if (childIds.isNotEmpty()) {
                categoryDao.deleteByIds(childIds)
            }
            val remainingParentIds = directIds.filterNot { it in childIds }
            if (remainingParentIds.isNotEmpty()) {
                categoryDao.deleteByIds(remainingParentIds)
            }
            allToDelete
        }

        if (deletedIds.isEmpty()) return 0
        val deletedSet = deletedIds.toSet()

        storedBudgetState.value?.let { currentBudget ->
            val updatedSalaryCat = if (currentBudget.salaryCategoryId in deletedSet) null else currentBudget.salaryCategoryId
            val updatedAllocs = currentBudget.allocations.map { alloc ->
                if (alloc.categoryId != null && alloc.categoryId in deletedSet) {
                    alloc.copy(categoryId = null)
                } else {
                    alloc
                }
            }
            if (updatedSalaryCat != currentBudget.salaryCategoryId || updatedAllocs != currentBudget.allocations) {
                saveBudgetSettings(
                    currentBudget.copy(
                        salaryCategoryId = updatedSalaryCat,
                        allocations = updatedAllocs
                    )
                )
            }
        }

        return deletedIds.size
    }

    override suspend fun saveWallet(wallet: Wallet): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        val resolved = WalletBrandIconResolver.resolve(wallet.name, wallet.type, wallet.iconKey)
        val normalizedWallet = wallet.copy(iconKey = resolved.iconKey, updatedAt = now)
        if (normalizedWallet.id == 0L) {
            walletDao.insert(normalizedWallet.toEntity())
        } else {
            walletDao.update(normalizedWallet.toEntity())
            normalizedWallet.id
        }
    }

    override suspend fun archiveWallets(walletIds: Collection<Long>): Int = database.withTransaction {
        val uniqueIds = walletIds.distinct()
        if (uniqueIds.isEmpty()) return@withTransaction 0
        val now = System.currentTimeMillis()
        val affected = walletDao.archiveWallets(uniqueIds, now)
        val prefs = preferenceDao.getPreferences()
        if (prefs != null && prefs.defaultWalletId != null && prefs.defaultWalletId in uniqueIds) {
            val nextDefault = walletDao.getAllWallets().firstOrNull { !it.isArchived }?.id
            preferenceDao.upsert(prefs.copy(defaultWalletId = nextDefault))
        }
        affected
    }

    override suspend fun restoreArchivedWallets(walletIds: Collection<Long>): Int = database.withTransaction {
        val uniqueIds = walletIds.distinct()
        if (uniqueIds.isEmpty()) return@withTransaction 0
        val now = System.currentTimeMillis()
        val restored = walletDao.restoreArchivedWallets(uniqueIds, now)
        val prefs = preferenceDao.getPreferences()
        if (prefs != null && prefs.defaultWalletId == null) {
            val firstActive = walletDao.getAllWallets().firstOrNull { !it.isArchived }?.id
            if (firstActive != null) {
                preferenceDao.upsert(prefs.copy(defaultWalletId = firstActive))
            }
        }
        restored
    }

    override suspend fun reconcileWallet(walletId: Long, actualBalanceIdr: Long, note: String): Long =
        database.withTransaction {
            val wallet = requireNotNull(walletDao.getWalletById(walletId)) {
                "Dompet tidak ditemukan"
            }
            val delta = AccountingRules.calculateReconciliationDelta(wallet.balanceIdr, actualBalanceIdr)
            if (delta == 0L) return@withTransaction 0L

            val now = System.currentTimeMillis()
            val txId = transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.ADJUSTMENT,
                    amountIdr = delta,
                    sourceWalletId = walletId,
                    occurredAt = now,
                    merchantName = "Rekonsiliasi Saldo",
                    note = note,
                    inputSource = InputSource.MANUAL,
                    isDraft = false,
                    isVerified = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
            walletDao.adjustBalance(walletId = walletId, deltaIdr = delta, updatedAt = now)
            txId
        }

    override suspend fun recordTransaction(transaction: Transaction): Long =
        database.withTransaction {
            AccountingRules.validateSplits(transaction.amountIdr, transaction.splits)
            val now = System.currentTimeMillis()

            if (transaction.id != 0L) {
                val previous = transactionDao.getById(transaction.id)
                if (previous != null && !previous.isDraft && previous.deletedAt == null) {
                    AccountingRules.calculateWalletDeltas(previous.toDomain()).forEach { delta ->
                        walletDao.adjustBalance(delta.walletId, -delta.deltaIdr, now)
                    }
                }
                transactionDao.update(transaction.copy(updatedAt = now).toEntity())
                transactionDao.deleteSplitsForTransaction(transaction.id)
                if (transaction.splits.isNotEmpty()) {
                    transactionDao.insertSplits(
                        transaction.splits.map { it.toEntity(transaction.id) }
                    )
                }
                if (!transaction.isDraft && transaction.deletedAt == null) {
                    AccountingRules.calculateWalletDeltas(transaction).forEach { delta ->
                        walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
                    }
                }
                return@withTransaction transaction.id
            }

            val insertedId = transactionDao.insert(
                transaction.copy(createdAt = now, updatedAt = now).toEntity()
            )
            if (transaction.splits.isNotEmpty()) {
                transactionDao.insertSplits(
                    transaction.splits.map { it.toEntity(insertedId) }
                )
            }
            if (!transaction.isDraft && transaction.deletedAt == null) {
                AccountingRules.calculateWalletDeltas(transaction).forEach { delta ->
                    walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
                }
            }
            insertedId
        }

    override suspend fun saveRecurringRule(rule: RecurringRule): Long = database.withTransaction {
        if (rule.id == 0L) {
            recurringBillDao.insert(rule.toEntity())
        } else {
            recurringBillDao.update(rule.toEntity())
            rule.id
        }
    }

    override suspend fun toggleRecurringRuleActive(ruleId: Long, active: Boolean) {
        database.withTransaction {
            val current = recurringBillDao.getById(ruleId) ?: return@withTransaction
            recurringBillDao.update(current.copy(isActive = active))
        }
    }

    override suspend fun deleteRecurringRule(ruleId: Long) {
        deleteRecurringRules(listOf(ruleId))
    }

    override suspend fun deleteRecurringRules(ruleIds: Collection<Long>): Int {
        val distinctIds = ruleIds.distinct()
        if (distinctIds.isEmpty()) return 0
        database.withTransaction {
            distinctIds.forEach { recurringBillDao.deleteById(it) }
        }
        return distinctIds.size
    }

    override suspend fun processDueRecurringRules(nowMillis: Long): Int = database.withTransaction {
        val prefs = preferenceDao.getPreferences()
        if (prefs?.onboardingCompleted == true) {
            syncSalaryRecurringRuleInternal(
                cycleStartDay = prefs.cycleStartDay,
                preferredAmountIdr = storedBudgetState.value?.manualBaseSalaryIdr?.takeIf { it > 0L },
                preferredCategoryId = storedBudgetState.value?.salaryCategoryId,
                onlyCreateIfMissing = true
            )
        }
        val dueRules = recurringBillDao.getDueRules(nowMillis)
        var createdCount = 0
        for (rule in dueRules) {
            // Lewati eksekusi otomatis jika nominal aturan (mis. Gaji Bulanan default) belum diatur > Rp0
            if (rule.amountIdr <= 0L) continue
            var nextDue = rule.nextDueAt
            var safety = 0
            while (nextDue <= nowMillis && safety < 24) {
                val tx = Transaction(
                    type = rule.type,
                    amountIdr = rule.amountIdr,
                    interestOrFeeIdr = rule.interestOrFeeIdr,
                    sourceWalletId = rule.walletId,
                    destinationWalletId = rule.destinationWalletId,
                    categoryId = rule.categoryId,
                    subCategoryId = rule.subCategoryId,
                    occurredAt = nextDue,
                    merchantName = rule.title,
                    note = rule.note.ifBlank { "Otomatis dari jadwal berulang" },
                    inputSource = InputSource.RECURRING,
                    isDraft = !rule.autoCreateTransaction,
                    isVerified = rule.autoCreateTransaction,
                    recurringRuleId = rule.id
                )
                val insertedId = transactionDao.insert(tx.copy(createdAt = nowMillis, updatedAt = nowMillis).toEntity())
                if (!tx.isDraft) {
                    AccountingRules.calculateWalletDeltas(tx.copy(id = insertedId)).forEach { delta ->
                        walletDao.adjustBalance(delta.walletId, delta.deltaIdr, nowMillis)
                    }
                }
                createdCount++
                nextDue = RecurringScheduleCalculator.computeNextOccurrence(
                    fromEpochMillis = nextDue,
                    frequency = rule.frequency,
                    customIntervalValue = rule.customIntervalValue,
                    customIntervalUnit = rule.customIntervalUnit
                )
                safety++
            }
            recurringBillDao.update(rule.copy(nextDueAt = nextDue))
        }
        createdCount
    }

    override suspend fun saveBudgetSettings(settings: BudgetSettings) {
        writeBudgetSettingsToPrefs(settings)
        storedBudgetState.value = settings
        database.withTransaction {
            val prefs = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            syncSalaryRecurringRuleInternal(
                cycleStartDay = prefs.cycleStartDay,
                preferredAmountIdr = settings.manualBaseSalaryIdr.takeIf { it > 0L },
                preferredCategoryId = settings.salaryCategoryId
            )
        }
    }

    private suspend fun syncSalaryRecurringRuleInternal(
        cycleStartDay: Int,
        preferredAmountIdr: Long? = null,
        preferredCategoryId: Long? = null,
        onlyCreateIfMissing: Boolean = false
    ) {
        val safeDay = cycleStartDay.coerceIn(1, 28)
        val wallets = walletDao.getAllWallets().filterNot { it.isArchived }
        val defaultWalletId = preferenceDao.getPreferences()?.defaultWalletId
            ?.takeIf { id -> wallets.any { it.id == id } }
            ?: wallets.firstOrNull { it.type == WalletType.BANK }?.id
            ?: wallets.firstOrNull()?.id
            ?: return

        val categories = categoryDao.getAll()
        val salaryCategory = preferredCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
            ?: categories.firstOrNull { it.kind == CategoryKind.INCOME && it.name.contains("Gaji", ignoreCase = true) }
            ?: categories.firstOrNull { it.kind == CategoryKind.INCOME }

        val nextDueMillis = computeNextSalaryDueMillis(safeDay)
        val existingRules = recurringBillDao.observeAll().first()
        val existingSalaryRule = existingRules.firstOrNull {
            it.type == TransactionType.INCOME &&
                (it.note.contains(AUTO_SALARY_TAG) || it.title.equals("Gaji Bulanan", ignoreCase = true))
        }

        if (existingSalaryRule != null) {
            if (onlyCreateIfMissing) return
            val resolvedAmount = when {
                preferredAmountIdr != null && preferredAmountIdr > 0L -> preferredAmountIdr
                existingSalaryRule.amountIdr > 0L -> existingSalaryRule.amountIdr
                else -> 0L
            }
            recurringBillDao.update(
                existingSalaryRule.copy(
                    amountIdr = resolvedAmount,
                    categoryId = salaryCategory?.id ?: existingSalaryRule.categoryId,
                    nextDueAt = nextDueMillis,
                    isActive = true,
                    note = if (existingSalaryRule.note.contains(AUTO_SALARY_TAG)) existingSalaryRule.note else "Otomatis dari tanggal gajian (Tgl $safeDay) $AUTO_SALARY_TAG"
                )
            )
        } else {
            recurringBillDao.insert(
                RecurringBillEntity(
                    title = "Gaji Bulanan",
                    type = TransactionType.INCOME,
                    amountIdr = preferredAmountIdr ?: 0L,
                    interestOrFeeIdr = 0L,
                    walletId = defaultWalletId,
                    categoryId = salaryCategory?.id,
                    frequency = RecurrenceFrequency.MONTHLY,
                    customIntervalValue = 1,
                    customIntervalUnit = com.sakulokal.app.domain.model.CustomIntervalUnit.MONTHS,
                    nextDueAt = nextDueMillis,
                    reminderDaysBefore = 1,
                    autoCreateTransaction = false,
                    note = "Otomatis dari tanggal gajian (Tgl $safeDay) $AUTO_SALARY_TAG",
                    isActive = true
                )
            )
        }
    }

    private fun computeNextSalaryDueMillis(cycleStartDay: Int): Long {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val safeDay = cycleStartDay.coerceIn(1, 28)
        val thisMonthCandidate = today.withDayOfMonth(safeDay.coerceAtMost(today.lengthOfMonth()))
        val nextDate = if (!thisMonthCandidate.isBefore(today)) {
            thisMonthCandidate
        } else {
            val nextMonth = today.plusMonths(1)
            nextMonth.withDayOfMonth(safeDay.coerceAtMost(nextMonth.lengthOfMonth()))
        }
        return nextDate.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
    }

    override suspend fun resetBudgetPeriodNow() {
        val current = storedBudgetState.value ?: BudgetCalculator.createDefaultBudgetSettings(
            categoryDao.getAll().map { it.toDomain() }
        )
        val posted = transactionDao.observePostedTransactions().first()
        val maxTxId = posted.maxOfOrNull { it.transaction.id } ?: 0L
        val updated = current.copy(
            lastManualResetAt = System.currentTimeMillis(),
            lastManualResetAnchorTxId = maxTxId
        )
        saveBudgetSettings(updated)
    }

    override suspend fun saveSavingsGoal(goal: SavingsGoalItem): Long = database.withTransaction {
        val entity = goal.copy(
            isCompleted = goal.isCompleted || (goal.targetAmountIdr > 0L && goal.currentAmountIdr >= goal.targetAmountIdr)
        ).toEntity()
        if (entity.id == 0L) {
            savingsGoalDao.insert(entity)
        } else {
            savingsGoalDao.update(entity)
            entity.id
        }
    }

    override suspend fun contributeToSavingsGoal(
        goalId: Long,
        amountIdr: Long,
        sourceWalletId: Long
    ): Long = database.withTransaction {
        require(amountIdr > 0L) { "Nominal setoran target harus lebih dari Rp0" }
        val goal = requireNotNull(savingsGoalDao.getById(goalId)) { "Target tabungan tidak ditemukan" }
        val now = System.currentTimeMillis()
        val nextCurrent = goal.currentAmountIdr + amountIdr
        savingsGoalDao.update(
            goal.copy(
                currentAmountIdr = nextCurrent,
                isCompleted = nextCurrent >= goal.targetAmountIdr
            )
        )

        val destWalletId = goal.linkedWalletId
        if (destWalletId != null && destWalletId != sourceWalletId) {
            val transferTx = Transaction(
                type = TransactionType.TRANSFER,
                amountIdr = amountIdr,
                sourceWalletId = sourceWalletId,
                destinationWalletId = destWalletId,
                occurredAt = now,
                merchantName = "Setoran Target: ${goal.name}",
                note = "Alokasi otomatis ke target tabungan",
                inputSource = InputSource.MANUAL,
                isDraft = false,
                isVerified = true
            )
            val txId = transactionDao.insert(transferTx.copy(createdAt = now, updatedAt = now).toEntity())
            AccountingRules.calculateWalletDeltas(transferTx).forEach { delta ->
                walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
            }
            txId
        } else {
            0L
        }
    }

    override suspend fun deleteSavingsGoal(goalId: Long) {
        deleteSavingsGoals(listOf(goalId))
    }

    override suspend fun deleteSavingsGoals(goalIds: Collection<Long>): Int {
        val distinctIds = goalIds.distinct()
        if (distinctIds.isEmpty()) return 0
        database.withTransaction {
            distinctIds.forEach { savingsGoalDao.deleteById(it) }
        }
        return distinctIds.size
    }

    override suspend fun createDebt(
        direction: DebtDirection,
        counterpartyName: String,
        principalIdr: Long,
        walletId: Long,
        dueDateMillis: Long?,
        note: String
    ): Long = database.withTransaction {
        require(counterpartyName.trim().isNotEmpty()) { "Nama pihak wajib diisi" }
        require(principalIdr > 0L) { "Nominal pokok wajib lebih dari Rp0" }
        val now = System.currentTimeMillis()

        val debtId = debtDao.insertDebt(
            DebtEntity(
                direction = direction,
                counterpartyName = counterpartyName.trim(),
                principalIdr = principalIdr,
                remainingPrincipalIdr = principalIdr,
                walletId = walletId,
                dueDateMillis = dueDateMillis,
                note = note.trim(),
                isSettled = false,
                createdAt = now
            )
        )

        val txType = if (direction == DebtDirection.PAYABLE) {
            TransactionType.DEBT_BORROW
        } else {
            TransactionType.RECEIVABLE_LEND
        }
        val tx = Transaction(
            type = txType,
            amountIdr = principalIdr,
            sourceWalletId = walletId,
            occurredAt = now,
            merchantName = if (direction == DebtDirection.PAYABLE) "Utang ke ${counterpartyName.trim()}" else "Piutang ke ${counterpartyName.trim()}",
            note = note.trim().ifBlank { "Pencatatan pokok buku utang/piutang" },
            inputSource = InputSource.MANUAL,
            debtId = debtId,
            isDraft = false,
            isVerified = true
        )
        transactionDao.insert(tx.copy(createdAt = now, updatedAt = now).toEntity())
        AccountingRules.calculateWalletDeltas(tx).forEach { delta ->
            walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
        }
        debtId
    }

    override suspend fun recordDebtPayment(
        debtId: Long,
        principalPaidIdr: Long,
        interestOrFeeIdr: Long,
        walletId: Long
    ): Long = database.withTransaction {
        val debt = requireNotNull(debtDao.getDebtById(debtId)) { "Catatan utang/piutang tidak ditemukan" }
        val safePrincipal = principalPaidIdr.coerceIn(0L, debt.remainingPrincipalIdr)
        val safeFee = interestOrFeeIdr.coerceAtLeast(0L)
        require(safePrincipal > 0L || safeFee > 0L) { "Nominal pembayaran wajib diisi" }

        val now = System.currentTimeMillis()
        val txType = if (debt.direction == DebtDirection.PAYABLE) {
            TransactionType.DEBT_REPAY
        } else {
            TransactionType.RECEIVABLE_COLLECT
        }
        val tx = Transaction(
            type = txType,
            amountIdr = safePrincipal,
            interestOrFeeIdr = safeFee,
            sourceWalletId = walletId,
            occurredAt = now,
            merchantName = if (debt.direction == DebtDirection.PAYABLE) {
                "Bayar Utang: ${debt.counterpartyName}"
            } else {
                "Terima Piutang: ${debt.counterpartyName}"
            },
            note = if (safeFee > 0L) "Termasuk biaya/bunga" else "Cicilan pokok",
            inputSource = InputSource.MANUAL,
            debtId = debtId,
            isDraft = false,
            isVerified = true
        )
        val txId = transactionDao.insert(tx.copy(createdAt = now, updatedAt = now).toEntity())
        AccountingRules.calculateWalletDeltas(tx).forEach { delta ->
            walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
        }

        debtDao.insertPayment(
            DebtPaymentEntity(
                debtId = debtId,
                transactionId = txId,
                principalPaidIdr = safePrincipal,
                interestOrFeePaidIdr = safeFee,
                paidAt = now
            )
        )
        val remaining = (debt.remainingPrincipalIdr - safePrincipal).coerceAtLeast(0L)
        debtDao.updateDebt(
            debt.copy(
                remainingPrincipalIdr = remaining,
                isSettled = remaining == 0L
            )
        )
        txId
    }

    override suspend fun deleteDebt(debtId: Long) {
        deleteDebts(listOf(debtId))
    }

    override suspend fun deleteDebts(debtIds: Collection<Long>): Int {
        val distinctIds = debtIds.distinct()
        if (distinctIds.isEmpty()) return 0
        database.withTransaction {
            distinctIds.forEach { debtDao.deleteDebtById(it) }
        }
        return distinctIds.size
    }

    override suspend fun saveProductCatalogItem(item: ProductCatalogItem): Long = database.withTransaction {
        automationDao.upsertProduct(item.copy(updatedAt = System.currentTimeMillis()).toEntity())
    }

    override suspend fun deleteProductCatalogItem(id: Long) {
        deleteProductCatalogItems(listOf(id))
    }

    override suspend fun deleteProductCatalogItems(ids: Collection<Long>): Int {
        val distinctIds = ids.distinct()
        if (distinctIds.isEmpty()) return 0
        database.withTransaction {
            distinctIds.forEach { automationDao.deleteProductById(it) }
        }
        return distinctIds.size
    }

    override suspend fun ensureDefaultNotificationRulesSeeded() {
        val currentVersion = budgetPrefs.getInt(KEY_NOTIF_RULES_SEED_VERSION, 0)
        val defaults = listOf(
            NotificationRuleEntity(
                ruleName = "BYOND by BSI Keluar",
                packageName = "id.co.bankbsi.byond, com.bsi.superapp, co.id.bankbsi.byond, com.bsi.byond, com.google.android.gm, com.microsoft.office.outlook, com.android.email",
                appDisplayName = "BYOND by BSI",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.EXPENSE,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bdi\b|\bke\b|\bkepada\b|Merchant[:\s]+|Nama Merchant[:\s]+)([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("pembayaran", "transaksi", "qris", "transfer", "debit", "berhasil", "sukses"),
                priority = 12
            ),
            NotificationRuleEntity(
                ruleName = "BYOND by BSI Masuk",
                packageName = "id.co.bankbsi.byond, com.bsi.superapp, co.id.bankbsi.byond, com.bsi.byond, com.google.android.gm, com.microsoft.office.outlook, com.android.email",
                appDisplayName = "BYOND by BSI",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.INCOME,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bdari\b|Pengirim[:\s]+)([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("dana masuk", "transfer masuk", "kredit", "diterima", "top up masuk"),
                priority = 11
            ),
            NotificationRuleEntity(
                ruleName = "ShopeePay Keluar",
                packageName = "com.shopee.id, com.shopeepay.id, com.google.android.gm, com.microsoft.office.outlook, com.android.email",
                appDisplayName = "ShopeePay",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.EXPENSE,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bdi\b|\bke\b|\buntuk\b|Merchant[:\s]+)([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("shopeepay", "pembayaran", "bayar", "transfer", "qris", "berhasil", "sukses"),
                priority = 10
            ),
            NotificationRuleEntity(
                ruleName = "ShopeePay Masuk",
                packageName = "com.shopee.id, com.shopeepay.id, com.google.android.gm, com.microsoft.office.outlook, com.android.email",
                appDisplayName = "ShopeePay",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.INCOME,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bdari\b|Pengirim[:\s]+)([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("isi saldo", "top up", "saldo masuk", "dana masuk", "diterima", "cashback"),
                priority = 9
            ),
            NotificationRuleEntity(
                ruleName = "GoPay Keluar",
                packageName = "com.gojek.app, com.gopay.app, com.google.android.gm",
                appDisplayName = "GoPay / Gojek",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.EXPENSE,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bke\b|\bdi\b|\buntuk\b)\s+([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("bayar", "berhasil", "transfer", "pembayaran", "qris"),
                priority = 8
            ),
            NotificationRuleEntity(
                ruleName = "Bank Jago Keluar",
                packageName = "com.jago.digitalBanking, com.google.android.gm, com.microsoft.office.outlook",
                appDisplayName = "Bank Jago",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.EXPENSE,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bke\b|\bdi\b|Merchant[:\s]+)\s*([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("berhasil", "qris", "bayar", "transfer", "pembayaran"),
                priority = 7
            ),
            NotificationRuleEntity(
                ruleName = "myBCA / BCA Mobile",
                packageName = "com.bca.mybca.omni.android, com.bca, com.google.android.gm",
                appDisplayName = "myBCA / BCA",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.EXPENSE,
                amountRegex = """(?:IDR|Rp)\s*([0-9.,]+)""",
                merchantRegex = """(?:QRIS|\bke\b|\bdi\b)\s+([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("berhasil", "transaksi", "qris", "transfer", "pembayaran"),
                priority = 6
            ),
            NotificationRuleEntity(
                ruleName = "Livin' by Mandiri",
                packageName = "id.bmri.livin, com.google.android.gm",
                appDisplayName = "Livin' Mandiri",
                isEnabled = true,
                mode = NotificationMode.DRAFT_QUEUE,
                direction = TransactionType.EXPENSE,
                amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                merchantRegex = """(?:\bdi\b|\bke\b)\s+([A-Za-z0-9\s.&'-]{2,40})""",
                keywordTriggers = listOf("sukses", "berhasil", "qris", "bayar", "transfer"),
                priority = 5
            )
        )

        database.withTransaction {
            val existing = automationDao.observeNotificationRules().first()
            if (existing.isEmpty()) {
                defaults.forEach { automationDao.upsertNotificationRule(it) }
                return@withTransaction
            }
            if (currentVersion >= NOTIF_RULES_SEED_VERSION) return@withTransaction

            val existingByName = existing.associateBy { it.ruleName.trim().lowercase() }
            defaults.forEach { def ->
                val match = existingByName[def.ruleName.trim().lowercase()]
                if (match == null) {
                    automationDao.upsertNotificationRule(def)
                } else {
                    val existingPkgs = match.packageName.split(',', ';').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
                    val defaultPkgs = def.packageName.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
                    val mergedPkgs = (existingPkgs + defaultPkgs.map { it.lowercase() }).distinct()
                    val formattedPkgs = defaultPkgs.filter { it.lowercase() in mergedPkgs } +
                        match.packageName.split(',', ';').map { it.trim() }.filter { tok ->
                            tok.isNotEmpty() && defaultPkgs.none { it.equals(tok, ignoreCase = true) }
                        }
                    val mergedKeywords = (match.keywordTriggers + def.keywordTriggers).distinctBy { it.lowercase() }
                    automationDao.updateNotificationRule(
                        match.copy(
                            packageName = formattedPkgs.joinToString(", "),
                            amountRegex = if (match.amountRegex == """Rp\s*([0-9.,]+)""") def.amountRegex else match.amountRegex,
                            merchantRegex = def.merchantRegex ?: match.merchantRegex,
                            keywordTriggers = mergedKeywords,
                            priority = maxOf(match.priority, def.priority)
                        )
                    )
                }
            }
        }
        budgetPrefs.edit().putInt(KEY_NOTIF_RULES_SEED_VERSION, NOTIF_RULES_SEED_VERSION).apply()
    }

    override suspend fun saveNotificationRule(rule: NotificationRuleItem): Long = database.withTransaction {
        automationDao.upsertNotificationRule(rule.toEntity())
    }

    override suspend fun deleteNotificationRule(ruleId: Long) {
        deleteNotificationRules(listOf(ruleId))
    }

    override suspend fun deleteNotificationRules(ruleIds: Collection<Long>): Int {
        val distinctIds = ruleIds.distinct()
        if (distinctIds.isEmpty()) return 0
        database.withTransaction {
            distinctIds.forEach { automationDao.deleteNotificationRuleById(it) }
        }
        return distinctIds.size
    }

    override suspend fun clearNotificationLogs() {
        database.withTransaction {
            automationDao.deleteAllNotificationLogs()
        }
    }

    override suspend fun confirmDraftTransaction(transactionId: Long) {
        database.withTransaction {
            val existing = transactionDao.getById(transactionId) ?: return@withTransaction
            if (!existing.isDraft || existing.deletedAt != null) return@withTransaction
            val now = System.currentTimeMillis()
            val updated = existing.copy(isDraft = false, isVerified = true, updatedAt = now)
            transactionDao.update(updated)
            AccountingRules.calculateWalletDeltas(updated.toDomain()).forEach { delta ->
                walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
            }
        }
    }

    override suspend fun softDeleteTransaction(transactionId: Long): Transaction? =
        softDeleteTransactions(listOf(transactionId)).firstOrNull()

    override suspend fun softDeleteTransactions(transactionIds: Collection<Long>): List<Transaction> =
        database.withTransaction {
            val uniqueIds = transactionIds.distinct()
            if (uniqueIds.isEmpty()) return@withTransaction emptyList()
            val now = System.currentTimeMillis()
            val deleted = mutableListOf<Transaction>()
            for (transactionId in uniqueIds) {
                val existing = transactionDao.getById(transactionId) ?: continue
                if (existing.deletedAt != null) continue
                val domain = existing.toDomain()
                if (!existing.isDraft) {
                    AccountingRules.calculateWalletDeltas(domain).forEach { delta ->
                        walletDao.adjustBalance(delta.walletId, -delta.deltaIdr, now)
                    }
                }
                transactionDao.softDelete(transactionId, now)
                deleted += domain
            }
            deleted
        }

    override suspend fun restoreSoftDeletedTransaction(transactionId: Long): Boolean =
        restoreSoftDeletedTransactions(listOf(transactionId)) > 0

    override suspend fun restoreSoftDeletedTransactions(transactionIds: Collection<Long>): Int =
        database.withTransaction {
            val uniqueIds = transactionIds.distinct()
            if (uniqueIds.isEmpty()) return@withTransaction 0
            val now = System.currentTimeMillis()
            var restoredCount = 0
            for (transactionId in uniqueIds) {
                val existing = transactionDao.getById(transactionId) ?: continue
                if (existing.deletedAt == null) continue
                transactionDao.restoreSoftDeleted(transactionId, now)
                val restored = existing.copy(deletedAt = null).toDomain()
                if (!restored.isDraft) {
                    AccountingRules.calculateWalletDeltas(restored).forEach { delta ->
                        walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
                    }
                }
                restoredCount++
            }
            restoredCount
        }

    override suspend fun findByReceiptCode(receiptCode: String): Transaction? =
        transactionDao.findByReceiptCode(receiptCode)?.toDomain()

    override suspend fun mergeTopUpPairAsTransfer(
        debitTransactionId: Long,
        creditTransactionId: Long
    ): Long = database.withTransaction {
        val debit = requireNotNull(transactionDao.getById(debitTransactionId))
        val credit = requireNotNull(transactionDao.getById(creditTransactionId))
        val now = System.currentTimeMillis()

        if (!debit.isDraft && debit.deletedAt == null) {
            AccountingRules.calculateWalletDeltas(debit.toDomain()).forEach {
                walletDao.adjustBalance(it.walletId, -it.deltaIdr, now)
            }
        }
        if (!credit.isDraft && credit.deletedAt == null) {
            AccountingRules.calculateWalletDeltas(credit.toDomain()).forEach {
                walletDao.adjustBalance(it.walletId, -it.deltaIdr, now)
            }
        }

        transactionDao.softDelete(debit.id, now)
        transactionDao.softDelete(credit.id, now)

        val transferTx = Transaction(
            type = TransactionType.TRANSFER,
            amountIdr = debit.amountIdr,
            sourceWalletId = debit.sourceWalletId,
            destinationWalletId = credit.sourceWalletId,
            occurredAt = minOf(debit.occurredAt, credit.occurredAt),
            merchantName = "Top-Up Terhubung Otomatis",
            note = "Digabung dari notifikasi bank & e-wallet",
            inputSource = InputSource.NOTIFICATION,
            isDraft = false,
            isVerified = true,
            linkedTransferGroupId = UUID.randomUUID().toString()
        )
        val transferId = transactionDao.insert(transferTx.copy(createdAt = now, updatedAt = now).toEntity())
        AccountingRules.calculateWalletDeltas(transferTx).forEach {
            walletDao.adjustBalance(it.walletId, it.deltaIdr, now)
        }
        transferId
    }

    override fun searchAndFilter(
        transactions: List<TransactionWithDetails>,
        filter: TransactionFilter,
        cycleStartDay: Int
    ): List<TransactionWithDetails> =
        TransactionFilterEngine.filter(
            transactions = transactions,
            filter = filter,
            cycleStartDay = cycleStartDay
        )

    override suspend fun importTransactions(entries: List<ImportedTransactionEntry>): Int =
        database.withTransaction {
            if (entries.isEmpty()) return@withTransaction 0
            ensureDefaultCategoriesSeeded()
            val now = System.currentTimeMillis()

            val walletsByName = walletDao.getAllWallets()
                .filter { !it.isArchived }
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()

            suspend fun getOrCreateWallet(rawName: String): WalletEntity {
                val clean = rawName.trim().ifBlank { "Uang Cash" }
                val key = clean.lowercase()
                walletsByName[key]?.let { return it }

                val inferredType = when {
                    key.contains("cash") || key.contains("tunai") || key == "kas" -> WalletType.CASH
                    key.contains("ovo") || key.contains("gopay") || key.contains("dana") ||
                        key.contains("shopee") || key.contains("linkaja") -> WalletType.EWALLET
                    key.contains("kredit") || key.contains("credit") -> WalletType.CREDIT_CARD
                    else -> WalletType.BANK
                }
                val resolved = WalletBrandIconResolver.resolve(clean, inferredType, null)
                val newId = walletDao.insert(
                    WalletEntity(
                        name = clean,
                        type = resolved.fallbackType,
                        balanceIdr = 0L,
                        initialBalanceIdr = 0L,
                        iconKey = resolved.iconKey,
                        sortOrder = walletsByName.size,
                        updatedAt = now
                    )
                )
                val inserted = requireNotNull(walletDao.getWalletById(newId))
                walletsByName[key] = inserted
                return inserted
            }

            val allCategories = categoryDao.getAll().toMutableList()

            suspend fun getOrCreateCategory(
                rawName: String?,
                kind: CategoryKind,
                parentId: Long? = null
            ): CategoryEntity? {
                val clean = rawName?.trim().orEmpty()
                if (clean.isEmpty()) return null
                val found = allCategories.firstOrNull {
                    it.name.equals(clean, ignoreCase = true) &&
                        it.kind == kind &&
                        (parentId == null || it.parentId == parentId)
                }
                if (found != null) return found

                val newId = categoryDao.insert(
                    CategoryEntity(
                        name = clean,
                        parentId = parentId,
                        kind = kind,
                        iconKey = if (kind == CategoryKind.INCOME) "salary" else "category",
                        colorHex = if (kind == CategoryKind.INCOME) 0xFF047857L else 0xFF0284C7L,
                        isDefault = false
                    )
                )
                val entity = requireNotNull(categoryDao.getById(newId))
                allCategories.add(entity)
                return entity
            }

            var importedCount = 0
            for (entry in entries) {
                if (entry.amountIdr <= 0L && entry.type != TransactionType.ADJUSTMENT) continue
                val sourceWallet = getOrCreateWallet(entry.sourceWalletName)
                val destWallet = if (entry.type == TransactionType.TRANSFER && !entry.destinationWalletName.isNullOrBlank()) {
                    val dw = getOrCreateWallet(entry.destinationWalletName)
                    if (dw.id == sourceWallet.id) null else dw
                } else null

                val effectiveType = if (entry.type == TransactionType.TRANSFER && destWallet == null) {
                    TransactionType.EXPENSE
                } else {
                    entry.type
                }

                val catKind = if (effectiveType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                val parentCat = if (effectiveType == TransactionType.TRANSFER || effectiveType == TransactionType.ADJUSTMENT) {
                    null
                } else {
                    getOrCreateCategory(entry.categoryName, catKind, parentId = null)
                        ?: allCategories.firstOrNull { it.parentId == null && it.kind == catKind }
                }
                val subCat = if (parentCat != null && !entry.subCategoryName.isNullOrBlank()) {
                    getOrCreateCategory(entry.subCategoryName, catKind, parentId = parentCat.id)
                } else {
                    null
                }

                val tx = Transaction(
                    type = effectiveType,
                    amountIdr = entry.amountIdr,
                    interestOrFeeIdr = entry.feeIdr,
                    sourceWalletId = sourceWallet.id,
                    destinationWalletId = destWallet?.id,
                    categoryId = parentCat?.id,
                    subCategoryId = subCat?.id,
                    occurredAt = entry.occurredAt,
                    merchantName = entry.merchantName.trim(),
                    note = entry.note.trim(),
                    receiptCode = entry.receiptCode?.trim()?.ifBlank { null },
                    inputSource = InputSource.MANUAL,
                    isDraft = false,
                    isVerified = true
                )
                transactionDao.insert(tx.copy(createdAt = now, updatedAt = now).toEntity())
                AccountingRules.calculateWalletDeltas(tx).forEach { delta ->
                    walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
                }
                importedCount++
            }

            val prefs = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            if (!prefs.onboardingCompleted || prefs.defaultWalletId == null) {
                val firstWallet = walletDao.getAllWallets().firstOrNull { !it.isArchived }
                preferenceDao.upsert(
                    prefs.copy(
                        onboardingCompleted = true,
                        defaultWalletId = prefs.defaultWalletId ?: firstWallet?.id
                    )
                )
            }
            importedCount
        }

    override suspend fun buildFullBackupJson(): String {
        val wallets = walletDao.getAllWallets()
        val categories = categoryDao.getAll()
        val posted = transactionDao.observePostedTransactions().first()
        val goals = savingsGoalDao.observeAll().first()
        val rules = recurringBillDao.observeAll().first()
        val products = automationDao.observeProductCatalog().first()
        val budgetJson = budgetPrefs.getString("budget_settings_json", null)

        val root = JSONObject().apply {
            put("app", "DompetKu")
            put("schemaVersion", 4)
            put("exportedAt", System.currentTimeMillis())
            put("wallets", JSONArray().apply {
                wallets.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("type", w.type.name)
                        put("balanceIdr", w.balanceIdr)
                        put("initialBalanceIdr", w.initialBalanceIdr)
                        put("iconKey", w.iconKey)
                        put("accountLabel", w.accountLabel ?: JSONObject.NULL)
                    })
                }
            })
            put("categories", JSONArray().apply {
                categories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("parentId", c.parentId ?: JSONObject.NULL)
                        put("kind", c.kind.name)
                        put("iconKey", c.iconKey)
                        put("colorHex", c.colorHex)
                        put("isDefault", c.isDefault)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                posted.forEach { rel ->
                    val t = rel.transaction
                    put(JSONObject().apply {
                        put("type", t.type.name)
                        put("amountIdr", t.amountIdr)
                        put("interestOrFeeIdr", t.interestOrFeeIdr)
                        put("sourceWalletName", rel.sourceWallet.name)
                        put("destinationWalletName", rel.destinationWallet?.name ?: JSONObject.NULL)
                        put("categoryName", rel.category?.name ?: JSONObject.NULL)
                        put("subCategoryName", rel.subCategory?.name ?: JSONObject.NULL)
                        put("occurredAt", t.occurredAt)
                        put("merchantName", t.merchantName)
                        put("note", t.note)
                        put("receiptCode", t.receiptCode ?: JSONObject.NULL)
                    })
                }
            })
            put("savingsGoals", JSONArray().apply {
                goals.forEach { g ->
                    put(JSONObject().apply {
                        put("name", g.name)
                        put("targetAmountIdr", g.targetAmountIdr)
                        put("currentAmountIdr", g.currentAmountIdr)
                        put("targetDateMillis", g.targetDateMillis)
                        put("isCompleted", g.isCompleted)
                    })
                }
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("barcode", p.barcode)
                        put("productName", p.productName)
                        put("lastPriceIdr", p.lastPriceIdr)
                        put("unitLabel", p.unitLabel)
                        put("merchantHint", p.merchantHint ?: JSONObject.NULL)
                    })
                }
            })
            put("recurringCount", rules.size)
            if (budgetJson != null) put("budgetSettingsJson", budgetJson)
        }
        return root.toString()
    }

    override suspend fun restoreFullBackupJson(jsonPayload: String): Int {
        val root = JSONObject(jsonPayload)
        require(root.optString("app") == "DompetKu") { "Format arsip DompetKu tidak valid" }
        val txArray = root.optJSONArray("transactions") ?: JSONArray()
        val entries = buildList {
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                val txType = runCatching { TransactionType.valueOf(obj.getString("type")) }.getOrNull() ?: continue
                add(
                    ImportedTransactionEntry(
                        occurredAt = obj.getLong("occurredAt"),
                        type = txType,
                        amountIdr = obj.getLong("amountIdr"),
                        feeIdr = obj.optLong("interestOrFeeIdr", 0L),
                        sourceWalletName = obj.optString("sourceWalletName", "Uang Cash"),
                        destinationWalletName = obj.optString("destinationWalletName").takeIf { it.isNotBlank() && it != "null" },
                        categoryName = obj.optString("categoryName").takeIf { it.isNotBlank() && it != "null" },
                        subCategoryName = obj.optString("subCategoryName").takeIf { it.isNotBlank() && it != "null" },
                        merchantName = obj.optString("merchantName", ""),
                        note = obj.optString("note", ""),
                        receiptCode = obj.optString("receiptCode").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
        val importedTxCount = importTransactions(entries)

        val goalsArr = root.optJSONArray("savingsGoals") ?: JSONArray()
        database.withTransaction {
            for (i in 0 until goalsArr.length()) {
                val g = goalsArr.getJSONObject(i)
                savingsGoalDao.insert(
                    SavingsGoalEntity(
                        name = g.getString("name"),
                        targetAmountIdr = g.getLong("targetAmountIdr"),
                        currentAmountIdr = g.optLong("currentAmountIdr", 0L),
                        targetDateMillis = g.optLong("targetDateMillis", System.currentTimeMillis() + 30L * 86_400_000L),
                        isCompleted = g.optBoolean("isCompleted", false)
                    )
                )
            }
            val prodArr = root.optJSONArray("products") ?: JSONArray()
            for (i in 0 until prodArr.length()) {
                val p = prodArr.getJSONObject(i)
                automationDao.upsertProduct(
                    ProductCatalogEntity(
                        barcode = p.getString("barcode"),
                        productName = p.getString("productName"),
                        lastPriceIdr = p.getLong("lastPriceIdr"),
                        unitLabel = p.optString("unitLabel", "pcs"),
                        merchantHint = p.optString("merchantHint").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }

        root.optString("budgetSettingsJson").takeIf { it.isNotBlank() && it != "null" }?.let { rawBudget ->
            budgetPrefs.edit().putString("budget_settings_json", rawBudget).apply()
            storedBudgetState.value = readBudgetSettingsFromPrefs()
        }

        return importedTxCount
    }

    override suspend fun refreshDailyAiSummariesIfNeeded() {
        val now = System.currentTimeMillis()
        val todayKey = AiSummarySchedulerPolicy.dateKeyFor(now)
        val dailyPeriods = listOf(AiPeriodType.MONTH, AiPeriodType.WEEK, AiPeriodType.TODAY)
        for (period in dailyPeriods) {
            val cacheKey = AiSummarySchedulerPolicy.cacheKeyFor(period)
            val existing = aiSummaryDao.getByKey(cacheKey)?.toDomain()
            if (AiSummarySchedulerPolicy.shouldAutoRefreshDaily(existing, todayKey)) {
                getOrAnalyzeAiSummary(periodType = period, forceRefresh = true)
            }
        }
    }

    override suspend fun getOrAnalyzeAiSummary(
        periodType: AiPeriodType,
        customStartMillis: Long?,
        customEndMillis: Long?,
        forceRefresh: Boolean
    ): AiSummaryRecord {
        val now = System.currentTimeMillis()
        val todayKey = AiSummarySchedulerPolicy.dateKeyFor(now)
        val (startMillis, endMillis) = AiSummarySchedulerPolicy.resolvePeriodBounds(
            periodType = periodType,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis,
            nowMillis = now
        )
        val cacheKey = AiSummarySchedulerPolicy.cacheKeyFor(periodType, startMillis, endMillis)
        val existing = aiSummaryDao.getByKey(cacheKey)?.toDomain()

        if (!forceRefresh && existing != null) {
            if (periodType == AiPeriodType.CUSTOM || !AiSummarySchedulerPolicy.shouldAutoRefreshDaily(existing, todayKey)) {
                return existing
            }
        }

        val posted = observePostedTransactions().first()
        val categories = observeCategories().first()
        val budgetSummary = BudgetCalculator.calculateBudgetSummary(
            transactions = posted.map { it.transaction },
            wallets = observeWallets().first(),
            categories = categories,
            settings = observeBudgetSettings().first()
        )
        val payload = AiAggregatePayloadBuilder.build(
            transactions = posted,
            categories = categories,
            budgetSummary = budgetSummary,
            periodType = periodType,
            startMillis = startMillis,
            endMillis = endMillis
        )

        val validApiKey = aiConfigStorage.getGeminiApiKey()?.takeIf { it.isNotBlank() }
        val generated = if (validApiKey != null && (forceRefresh || aiConfigStorage.isDailyAutoSummaryEnabled())) {
            geminiAiSummaryClient.generateStructuredSummary(validApiKey, payload, now)
                .getOrElse { LocalFinancialSummaryGenerator.generate(payload, now) }
        } else {
            LocalFinancialSummaryGenerator.generate(payload, now)
        }

        aiSummaryDao.upsert(generated.toEntity())
        return generated
    }

    override suspend fun askAiFinancialQuestion(
        question: String,
        periodType: AiPeriodType,
        customStartMillis: Long?,
        customEndMillis: Long?
    ): String {
        val now = System.currentTimeMillis()
        val (startMillis, endMillis) = AiSummarySchedulerPolicy.resolvePeriodBounds(
            periodType = periodType,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis,
            nowMillis = now
        )
        val posted = observePostedTransactions().first()
        val categories = observeCategories().first()
        val budgetSummary = BudgetCalculator.calculateBudgetSummary(
            transactions = posted.map { it.transaction },
            wallets = observeWallets().first(),
            categories = categories,
            settings = observeBudgetSettings().first()
        )
        val payload = AiAggregatePayloadBuilder.build(
            transactions = posted,
            categories = categories,
            budgetSummary = budgetSummary,
            periodType = periodType,
            startMillis = startMillis,
            endMillis = endMillis
        )
        val apiKey = aiConfigStorage.getGeminiApiKey()
        return if (!apiKey.isNullOrBlank()) {
            geminiAiSummaryClient.askFinancialQuestion(apiKey, question, payload)
                .getOrElse { LocalFinancialSummaryGenerator.answerQuestionOffline(question, payload) }
        } else {
            LocalFinancialSummaryGenerator.answerQuestionOffline(question, payload)
        }
    }

    override suspend fun loadSampleSeedData() {
        database.withTransaction {
            clearAllDataInternal()
            ensureDefaultCategoriesSeeded()
            val now = System.currentTimeMillis()
            val day = 24 * 60 * 60 * 1000L

            val cashId = walletDao.insert(
                WalletEntity(name = "Uang Cash", type = WalletType.CASH, balanceIdr = 650_000L, initialBalanceIdr = 650_000L, iconKey = "cash", sortOrder = 0, updatedAt = now)
            )
            val bcaId = walletDao.insert(
                WalletEntity(name = "Bank BCA", type = WalletType.BANK, balanceIdr = 14_250_000L, initialBalanceIdr = 14_250_000L, accountLabel = "•••• 4812", iconKey = "brand:bca", sortOrder = 1, updatedAt = now)
            )
            val gopayId = walletDao.insert(
                WalletEntity(name = "GoPay", type = WalletType.EWALLET, balanceIdr = 840_000L, initialBalanceIdr = 840_000L, iconKey = "brand:gopay", sortOrder = 2, updatedAt = now)
            )
            val ovoId = walletDao.insert(
                WalletEntity(name = "OVO", type = WalletType.EWALLET, balanceIdr = 425_000L, initialBalanceIdr = 425_000L, iconKey = "brand:ovo", sortOrder = 3, updatedAt = now)
            )
            val shopeeId = walletDao.insert(
                WalletEntity(name = "ShopeePay", type = WalletType.EWALLET, balanceIdr = 310_000L, initialBalanceIdr = 310_000L, iconKey = "brand:shopeepay", sortOrder = 4, updatedAt = now)
            )

            val cats = categoryDao.getAll().associateBy { it.name }

            val seedTransactions = listOf(
                Transaction(
                    type = TransactionType.INCOME,
                    amountIdr = 12_500_000L,
                    sourceWalletId = bcaId,
                    categoryId = cats["Gaji"]?.id,
                    subCategoryId = cats["Gaji Pokok"]?.id,
                    occurredAt = now - 5 * day,
                    merchantName = "Gaji Bulanan",
                    note = "Gaji periode berjalan",
                    tags = listOf("rutin")
                ),
                Transaction(
                    type = TransactionType.TRANSFER,
                    amountIdr = 1_000_000L,
                    interestOrFeeIdr = 2_500L,
                    sourceWalletId = bcaId,
                    destinationWalletId = gopayId,
                    occurredAt = now - 4 * day,
                    merchantName = "Top Up GoPay",
                    note = "Biaya admin top up Rp2.500"
                ),
                Transaction(
                    type = TransactionType.EXPENSE,
                    amountIdr = 485_000L,
                    sourceWalletId = ovoId,
                    categoryId = cats["Tagihan & Utilitas"]?.id,
                    subCategoryId = cats["Listrik"]?.id,
                    occurredAt = now - 3 * day,
                    merchantName = "Token Listrik PLN",
                    note = "Tagihan listrik bulanan"
                ),
                Transaction(
                    type = TransactionType.EXPENSE,
                    amountIdr = 245_000L,
                    sourceWalletId = shopeeId,
                    categoryId = cats["Belanja Harian"]?.id,
                    subCategoryId = cats["Minimarket"]?.id,
                    occurredAt = now - 2 * day,
                    merchantName = "Alfamart Kemang",
                    note = "Kebutuhan rumah tangga & snack",
                    receiptCode = "ALF-20261212-8841",
                    tags = listOf("harian", "struk"),
                    inputSource = InputSource.BARCODE
                ),
                Transaction(
                    type = TransactionType.EXPENSE,
                    amountIdr = 68_000L,
                    sourceWalletId = cashId,
                    categoryId = cats["Makanan & Minuman"]?.id,
                    subCategoryId = cats["Makan Harian"]?.id,
                    occurredAt = now - day,
                    merchantName = "Warteg Bahari",
                    note = "Makan siang & es teh"
                )
            )

            seedTransactions.forEach { tx ->
                transactionDao.insert(tx.copy(createdAt = now, updatedAt = now).toEntity())
            }

            recurringBillDao.insert(
                RecurringBillEntity(
                    title = "Gaji Bulanan",
                    type = TransactionType.INCOME,
                    amountIdr = 12_500_000L,
                    walletId = bcaId,
                    categoryId = cats["Gaji"]?.id,
                    subCategoryId = cats["Gaji Pokok"]?.id,
                    frequency = RecurrenceFrequency.MONTHLY,
                    nextDueAt = now + 25 * day,
                    note = "Pemasukan gaji tetap"
                )
            )
            recurringBillDao.insert(
                RecurringBillEntity(
                    title = "Sewa Rumah",
                    type = TransactionType.EXPENSE,
                    amountIdr = 2_500_000L,
                    walletId = bcaId,
                    categoryId = cats["Tagihan & Utilitas"]?.id,
                    subCategoryId = cats["Sewa Rumah / Kos"]?.id,
                    frequency = RecurrenceFrequency.MONTHLY,
                    nextDueAt = now + 10 * day,
                    note = "Tagihan sewa bulanan"
                )
            )

            savingsGoalDao.insert(
                SavingsGoalEntity(
                    name = "Dana Darurat 6 Bulan",
                    targetAmountIdr = 25_000_000L,
                    currentAmountIdr = 9_500_000L,
                    targetDateMillis = now + 180 * day,
                    linkedWalletId = bcaId
                )
            )

            debtDao.insertDebt(
                DebtEntity(
                    direction = DebtDirection.RECEIVABLE,
                    counterpartyName = "Rekan Kantor (Budi)",
                    principalIdr = 350_000L,
                    remainingPrincipalIdr = 350_000L,
                    walletId = cashId,
                    dueDateMillis = now + 14 * day,
                    note = "Talangan makan siang tim"
                )
            )

            automationDao.upsertProduct(
                ProductCatalogEntity(
                    barcode = "8992761139014",
                    productName = "Air Mineral 600ml",
                    lastPriceIdr = 4_000L,
                    unitLabel = "botol",
                    defaultCategoryId = cats["Makanan & Minuman"]?.id,
                    merchantHint = "Minimarket",
                    updatedAt = now
                )
            )

            val prefs = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            preferenceDao.upsert(
                prefs.copy(
                    onboardingCompleted = true,
                    defaultWalletId = bcaId
                )
            )
        }
        ensureDefaultNotificationRulesSeeded()
        getOrAnalyzeAiSummary(AiPeriodType.MONTH, forceRefresh = true)
    }

    override suspend fun clearAllData() {
        database.withTransaction {
            clearAllDataInternal()
            ensureDefaultCategoriesSeeded()
            val now = System.currentTimeMillis()
            val cashId = walletDao.insert(
                WalletEntity(
                    name = "Uang Cash",
                    type = WalletType.CASH,
                    balanceIdr = 0L,
                    initialBalanceIdr = 0L,
                    iconKey = "cash",
                    sortOrder = 0,
                    updatedAt = now
                )
            )
            val prefs = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            preferenceDao.upsert(prefs.copy(defaultWalletId = cashId))
        }
    }

    private suspend fun clearAllDataInternal() {
        debtDao.deleteAllPayments()
        debtDao.deleteAllDebts()
        savingsGoalDao.deleteAll()
        automationDao.deleteAllNotificationLogs()
        automationDao.deleteAllProducts()
        aiSummaryDao.deleteAll()
        recurringBillDao.deleteAll()
        transactionDao.deleteAll()
        walletDao.deleteAll()
        budgetPrefs.edit()
            .remove("budget_settings_json")
            .remove(KEY_TRIPS_JSON)
            .remove(KEY_TRIP_LINKS_JSON)
            .remove(KEY_INVESTMENT_CASH_JSON)
            .apply()
        storedBudgetState.value = null
        storedTrips.value = emptyList()
        storedTripLinks.value = emptyMap()
        storedInvestmentCash.value = emptyMap()
    }

    override suspend fun saveTrip(trip: TripPlan): Long {
        val current = storedTrips.value.toMutableList()
        val id = if (trip.id == 0L) (current.maxOfOrNull { it.id } ?: 0L) + 1L else trip.id
        val normalized = trip.copy(id = id, name = trip.name.trim())
        val idx = current.indexOfFirst { it.id == id }
        if (idx >= 0) current[idx] = normalized else current.add(0, normalized)
        val sorted = current.sortedByDescending { it.startAtMillis }
        writeTripsToPrefs(sorted)
        storedTrips.value = sorted
        return id
    }

    override suspend fun deleteTrips(tripIds: Collection<Long>): Int {
        val idSet = tripIds.toSet()
        if (idSet.isEmpty()) return 0
        val before = storedTrips.value
        val after = before.filterNot { it.id in idSet }
        val removed = before.size - after.size
        if (removed > 0) {
            writeTripsToPrefs(after)
            storedTrips.value = after
            val cleanedLinks = storedTripLinks.value.filterValues { it !in idSet }
            writeTripLinksToPrefs(cleanedLinks)
            storedTripLinks.value = cleanedLinks
        }
        return removed
    }

    override suspend fun linkTransactionToTrip(transactionId: Long, tripId: Long?) {
        val next = storedTripLinks.value.toMutableMap()
        if (tripId == null || tripId <= 0L) {
            next.remove(transactionId)
        } else {
            next[transactionId] = tripId
        }
        writeTripLinksToPrefs(next)
        storedTripLinks.value = next
    }

    override suspend fun setInvestmentCash(walletId: Long, cashIdr: Long) {
        val next = storedInvestmentCash.value.toMutableMap()
        val safeCash = cashIdr.coerceAtLeast(0L)
        if (safeCash == 0L) {
            next.remove(walletId)
        } else {
            next[walletId] = safeCash
        }
        writeInvestmentCashToPrefs(next)
        storedInvestmentCash.value = next
    }

    override suspend fun saveReceiptTrainingProfile(profile: ReceiptTrainingProfile): Long {
        val updated = ReceiptScannerHelper.saveTrainingProfile(context, profile)
        storedReceiptProfiles.value = updated
        return updated.firstOrNull {
            it.merchantKeyword.equals(profile.merchantKeyword.trim(), ignoreCase = true)
        }?.id ?: 0L
    }

    override suspend fun deleteReceiptTrainingProfiles(ids: Collection<Long>): Int {
        val before = storedReceiptProfiles.value.size
        val updated = ReceiptScannerHelper.deleteTrainingProfiles(context, ids)
        storedReceiptProfiles.value = updated
        return (before - updated.size).coerceAtLeast(0)
    }

    private fun readTripsFromPrefs(): List<TripPlan> {
        val raw = budgetPrefs.getString(KEY_TRIPS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        TripPlan(
                            id = obj.optLong("id", (i + 1).toLong()),
                            name = obj.optString("name", "Liburan"),
                            startAtMillis = obj.optLong("startAtMillis", 0L),
                            endAtMillis = obj.optLong("endAtMillis", 0L),
                            budgetIdr = obj.optLong("budgetIdr", 0L),
                            note = obj.optString("note", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.startAtMillis }
        }.getOrDefault(emptyList())
    }

    private fun writeTripsToPrefs(trips: List<TripPlan>) {
        val arr = JSONArray()
        trips.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("startAtMillis", t.startAtMillis)
                    put("endAtMillis", t.endAtMillis)
                    put("budgetIdr", t.budgetIdr)
                    put("note", t.note)
                    put("createdAt", t.createdAt)
                }
            )
        }
        budgetPrefs.edit().putString(KEY_TRIPS_JSON, arr.toString()).apply()
    }

    private fun readTripLinksFromPrefs(): Map<Long, Long> {
        val raw = budgetPrefs.getString(KEY_TRIP_LINKS_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<Long, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val txId = k.toLongOrNull() ?: continue
                val tripId = obj.optLong(k, 0L)
                if (tripId > 0L) map[txId] = tripId
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun writeTripLinksToPrefs(links: Map<Long, Long>) {
        val obj = JSONObject()
        links.forEach { (txId, tripId) -> obj.put(txId.toString(), tripId) }
        budgetPrefs.edit().putString(KEY_TRIP_LINKS_JSON, obj.toString()).apply()
    }

    private fun readInvestmentCashFromPrefs(): Map<Long, Long> {
        val raw = budgetPrefs.getString(KEY_INVESTMENT_CASH_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<Long, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val walletId = k.toLongOrNull() ?: continue
                val cash = obj.optLong(k, 0L)
                if (cash > 0L) map[walletId] = cash
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun writeInvestmentCashToPrefs(cashMap: Map<Long, Long>) {
        val obj = JSONObject()
        cashMap.forEach { (walletId, cash) -> obj.put(walletId.toString(), cash) }
        budgetPrefs.edit().putString(KEY_INVESTMENT_CASH_JSON, obj.toString()).apply()
    }

    private fun readBudgetSettingsFromPrefs(): BudgetSettings? {
        val raw = budgetPrefs.getString("budget_settings_json", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("allocations") ?: JSONArray()
            val allocations = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val kind = runCatching {
                        BudgetTargetKind.valueOf(item.optString("targetKind", "EXPENSE_CATEGORY"))
                    }.getOrDefault(BudgetTargetKind.EXPENSE_CATEGORY)
                    add(
                        BudgetAllocation(
                            id = item.optLong("id", (i + 1).toLong()),
                            name = item.optString("name", "Pos Anggaran"),
                            targetKind = kind,
                            percentage = item.optInt("percentage", 10),
                            categoryId = if (item.has("categoryId") && !item.isNull("categoryId")) item.getLong("categoryId") else null,
                            walletId = if (item.has("walletId") && !item.isNull("walletId")) item.getLong("walletId") else null,
                            iconKey = item.optString("iconKey", "category"),
                            colorHex = item.optLong("colorHex", 0xFF047857L)
                        )
                    )
                }
            }
            BudgetSettings(
                salaryCategoryId = if (obj.has("salaryCategoryId") && !obj.isNull("salaryCategoryId")) obj.getLong("salaryCategoryId") else null,
                manualBaseSalaryIdr = obj.optLong("manualBaseSalaryIdr", 0L),
                lastManualResetAt = if (obj.has("lastManualResetAt") && !obj.isNull("lastManualResetAt")) obj.getLong("lastManualResetAt") else null,
                lastManualResetAnchorTxId = if (obj.has("lastManualResetAnchorTxId") && !obj.isNull("lastManualResetAnchorTxId")) obj.getLong("lastManualResetAnchorTxId") else null,
                allocations = allocations
            )
        }.getOrNull()
    }

    private fun writeBudgetSettingsToPrefs(settings: BudgetSettings) {
        val arr = JSONArray()
        settings.allocations.forEach { a ->
            val item = JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("targetKind", a.targetKind.name)
                put("percentage", a.percentage)
                if (a.categoryId != null) put("categoryId", a.categoryId) else put("categoryId", JSONObject.NULL)
                if (a.walletId != null) put("walletId", a.walletId) else put("walletId", JSONObject.NULL)
                put("iconKey", a.iconKey)
                put("colorHex", a.colorHex)
            }
            arr.put(item)
        }
        val root = JSONObject().apply {
            if (settings.salaryCategoryId != null) put("salaryCategoryId", settings.salaryCategoryId) else put("salaryCategoryId", JSONObject.NULL)
            put("manualBaseSalaryIdr", settings.manualBaseSalaryIdr)
            if (settings.lastManualResetAt != null) put("lastManualResetAt", settings.lastManualResetAt) else put("lastManualResetAt", JSONObject.NULL)
            if (settings.lastManualResetAnchorTxId != null) put("lastManualResetAnchorTxId", settings.lastManualResetAnchorTxId) else put("lastManualResetAnchorTxId", JSONObject.NULL)
            put("allocations", arr)
        }
        budgetPrefs.edit().putString("budget_settings_json", root.toString()).apply()
    }

    private companion object {
        const val KEY_NOTIF_RULES_SEED_VERSION = "notif_rules_seed_version"
        const val NOTIF_RULES_SEED_VERSION = 2
        const val KEY_TRIPS_JSON = "trips_plan_json"
        const val KEY_TRIP_LINKS_JSON = "trip_tx_links_json"
        const val KEY_INVESTMENT_CASH_JSON = "investment_cash_by_wallet_json"
        const val AUTO_SALARY_TAG = "[AUTO_GAJI]"
    }
}
