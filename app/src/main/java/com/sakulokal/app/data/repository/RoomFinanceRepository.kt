package com.sakulokal.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.sakulokal.app.data.local.SakuLokalDatabase
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.RecurringBillEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import com.sakulokal.app.data.mapper.toDomain
import com.sakulokal.app.data.mapper.toEntity
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.calculator.RecurringScheduleCalculator
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.BudgetAllocation
import com.sakulokal.app.domain.model.BudgetBucket
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.BudgetTargetKind
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.DateFilterPreset
import com.sakulokal.app.domain.model.ImportedTransactionEntry
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomFinanceRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: SakuLokalDatabase
) : FinanceRepository {

    private val preferenceDao = database.preferenceDao()
    private val walletDao = database.walletDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()
    private val recurringBillDao = database.recurringBillDao()

    private val budgetPrefs by lazy {
        context.applicationContext.getSharedPreferences("sakulokal_budget_prefs", Context.MODE_PRIVATE)
    }
    private val storedBudgetState = MutableStateFlow<BudgetSettings?>(null)

    init {
        storedBudgetState.value = readBudgetSettingsFromPrefs()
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

    override fun observeDraftTransactions(): Flow<List<TransactionWithDetails>> =
        combine(
            transactionDao.observeDraftTransactions(),
            categoryDao.observeAll()
        ) { relations, categories ->
            val catMap = categories.associate { it.id to it.toDomain() }
            relations.map { it.toDomain(catMap) }
        }

    override fun observeDraftCount(): Flow<Int> = transactionDao.observeDraftCount()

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
            preferenceDao.upsert(
                current.copy(
                    onboardingCompleted = true,
                    primaryCurrency = primaryCurrency,
                    cycleStartDay = cycleStartDay.coerceIn(1, 28),
                    appLockEnabled = enableAppLock,
                    pinHash = pinHash,
                    pinSalt = pinSalt,
                    defaultWalletId = current.defaultWalletId ?: wallets.firstOrNull()?.id
                )
            )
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

        // Kategori induk dengan warna bervariatif & ikon + subkategori bawaan yang umum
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

    override suspend fun saveCustomCategory(category: Category): Long = database.withTransaction {
        if (category.id == 0L) {
            categoryDao.insert(category.copy(isDefault = false).toEntity())
        } else {
            categoryDao.update(category.toEntity())
            category.id
        }
    }

    override suspend fun saveWallet(wallet: Wallet): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        if (wallet.id == 0L) {
            walletDao.insert(wallet.copy(updatedAt = now).toEntity())
        } else {
            walletDao.update(wallet.copy(updatedAt = now).toEntity())
            wallet.id
        }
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
        database.withTransaction {
            recurringBillDao.deleteById(ruleId)
        }
    }

    override suspend fun processDueRecurringRules(nowMillis: Long): Int = database.withTransaction {
        val dueRules = recurringBillDao.getDueRules(nowMillis)
        var createdCount = 0
        for (rule in dueRules) {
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
        database.withTransaction {
            val existing = transactionDao.getById(transactionId) ?: return@withTransaction null
            if (existing.deletedAt != null) return@withTransaction null
            val now = System.currentTimeMillis()
            val domain = existing.toDomain()
            if (!existing.isDraft) {
                AccountingRules.calculateWalletDeltas(domain).forEach { delta ->
                    walletDao.adjustBalance(delta.walletId, -delta.deltaIdr, now)
                }
            }
            transactionDao.softDelete(transactionId, now)
            domain
        }

    override suspend fun restoreSoftDeletedTransaction(transactionId: Long): Boolean =
        database.withTransaction {
            val existing = transactionDao.getById(transactionId) ?: return@withTransaction false
            if (existing.deletedAt == null) return@withTransaction false
            val now = System.currentTimeMillis()
            transactionDao.restoreSoftDeleted(transactionId, now)
            val restored = existing.copy(deletedAt = null).toDomain()
            if (!restored.isDraft) {
                AccountingRules.calculateWalletDeltas(restored).forEach { delta ->
                    walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
                }
            }
            true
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
        filter: TransactionFilter
    ): List<TransactionWithDetails> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowMillis = System.currentTimeMillis()

        val (effectiveStart, effectiveEnd) = when (filter.datePreset) {
            DateFilterPreset.LAST_1_DAY -> {
                today.atStartOfDay(zone).toInstant().toEpochMilli() to nowMillis
            }
            DateFilterPreset.LAST_1_WEEK -> {
                today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli() to nowMillis
            }
            DateFilterPreset.LAST_1_MONTH -> {
                today.minusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli() to nowMillis
            }
            DateFilterPreset.CUSTOM -> {
                filter.startDateMillis to filter.endDateMillis
            }
        }

        val q = filter.query.trim().lowercase()
        return transactions.filter { item ->
            val tx = item.transaction
            val matchesQuery = q.isEmpty() ||
                tx.merchantName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                (tx.receiptCode?.lowercase()?.contains(q) == true) ||
                (item.category?.name?.lowercase()?.contains(q) == true) ||
                (item.subCategory?.name?.lowercase()?.contains(q) == true) ||
                item.sourceWallet.name.lowercase().contains(q) ||
                tx.tags.any { it.lowercase().contains(q) }

            val matchesDateStart = effectiveStart == null || tx.occurredAt >= effectiveStart
            val matchesDateEnd = effectiveEnd == null || tx.occurredAt <= effectiveEnd
            val matchesType = filter.types.isEmpty() || tx.type in filter.types
            val matchesWallet = filter.walletIds.isEmpty() ||
                tx.sourceWalletId in filter.walletIds ||
                (tx.destinationWalletId != null && tx.destinationWalletId in filter.walletIds)
            val matchesCategory = filter.categoryIds.isEmpty() ||
                tx.categoryId in filter.categoryIds ||
                tx.subCategoryId in filter.categoryIds ||
                tx.splits.any { it.categoryId in filter.categoryIds }
            val matchesTag = filter.tag.isNullOrBlank() || tx.tags.any { it.equals(filter.tag, ignoreCase = true) }
            val matchesMin = filter.minAmountIdr == null || tx.amountIdr >= filter.minAmountIdr
            val matchesMax = filter.maxAmountIdr == null || tx.amountIdr <= filter.maxAmountIdr
            val matchesSource = filter.inputSources.isEmpty() || tx.inputSource in filter.inputSources
            val matchesDraft = !filter.draftsOnly || tx.isDraft

            matchesQuery && matchesDateStart && matchesDateEnd && matchesType &&
                matchesWallet && matchesCategory && matchesTag &&
                matchesMin && matchesMax && matchesSource && matchesDraft
        }
    }

    override suspend fun importTransactions(entries: List<ImportedTransactionEntry>): Int =
        database.withTransaction {
            if (entries.isEmpty()) return@withTransaction 0
            ensureDefaultCategoriesSeeded()
            val now = System.currentTimeMillis()

            val walletsByName = walletDao.getAllWallets()
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()

            suspend fun getOrCreateWallet(rawName: String): WalletEntity {
                val clean = rawName.trim().ifBlank { "Uang Cash" }
                val key = clean.lowercase()
                walletsByName[key]?.let { return it }

                val inferredType = when {
                    key.contains("cash") || key.contains("tunai") -> WalletType.CASH
                    key.contains("ovo") || key.contains("gopay") || key.contains("dana") ||
                        key.contains("shopee") || key.contains("linkaja") -> WalletType.EWALLET
                    key.contains("kredit") || key.contains("credit") -> WalletType.CREDIT_CARD
                    else -> WalletType.BANK
                }
                val newId = walletDao.insert(
                    WalletEntity(
                        name = clean,
                        type = inferredType,
                        balanceIdr = 0L,
                        initialBalanceIdr = 0L,
                        iconKey = inferredType.name.lowercase(),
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
                val firstWallet = walletDao.getAllWallets().firstOrNull()
                preferenceDao.upsert(
                    prefs.copy(
                        onboardingCompleted = true,
                        defaultWalletId = prefs.defaultWalletId ?: firstWallet?.id
                    )
                )
            }
            importedCount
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
            val bsiId = walletDao.insert(
                WalletEntity(name = "Bank BSI", type = WalletType.BANK, balanceIdr = 14_250_000L, initialBalanceIdr = 14_250_000L, accountLabel = "•••• 4812", iconKey = "bank", sortOrder = 1, updatedAt = now)
            )
            val gopayId = walletDao.insert(
                WalletEntity(name = "GoPay", type = WalletType.EWALLET, balanceIdr = 840_000L, initialBalanceIdr = 840_000L, iconKey = "ewallet", sortOrder = 2, updatedAt = now)
            )
            val ovoId = walletDao.insert(
                WalletEntity(name = "OVO", type = WalletType.EWALLET, balanceIdr = 425_000L, initialBalanceIdr = 425_000L, iconKey = "ewallet", sortOrder = 3, updatedAt = now)
            )
            val shopeeId = walletDao.insert(
                WalletEntity(name = "ShopeePay", type = WalletType.EWALLET, balanceIdr = 310_000L, initialBalanceIdr = 310_000L, iconKey = "ewallet", sortOrder = 4, updatedAt = now)
            )

            val cats = categoryDao.getAll().associateBy { it.name }

            val seedTransactions = listOf(
                Transaction(
                    type = TransactionType.INCOME,
                    amountIdr = 12_500_000L,
                    sourceWalletId = bsiId,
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
                    sourceWalletId = bsiId,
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
                    walletId = bsiId,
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
                    walletId = bsiId,
                    categoryId = cats["Tagihan & Utilitas"]?.id,
                    subCategoryId = cats["Sewa Rumah / Kos"]?.id,
                    frequency = RecurrenceFrequency.MONTHLY,
                    nextDueAt = now + 10 * day,
                    note = "Tagihan sewa bulanan"
                )
            )

            val prefs = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            preferenceDao.upsert(
                prefs.copy(
                    onboardingCompleted = true,
                    defaultWalletId = bsiId
                )
            )
        }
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
        recurringBillDao.deleteAll()
        transactionDao.deleteAll()
        walletDao.deleteAll()
        budgetPrefs.edit().remove("budget_settings_json").apply()
        storedBudgetState.value = null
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
}
