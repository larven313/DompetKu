package com.sakulokal.app.data.repository

import androidx.room.withTransaction
import com.sakulokal.app.data.local.SakuLokalDatabase
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import com.sakulokal.app.data.mapper.toDomain
import com.sakulokal.app.data.mapper.toEntity
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.BudgetBucket
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.domain.repository.FinanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomFinanceRepository @Inject constructor(
    private val database: SakuLokalDatabase
) : FinanceRepository {

    private val preferenceDao = database.preferenceDao()
    private val walletDao = database.walletDao()
    private val categoryDao = database.categoryDao()
    private val transactionDao = database.transactionDao()

    override fun observePreferences(): Flow<AppPreferences> =
        preferenceDao.observePreferences().map { it?.toDomain() ?: AppPreferences() }

    override fun observeWallets(): Flow<List<Wallet>> =
        walletDao.observeActiveWallets().map { list -> list.map { it.toDomain() } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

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
                        name = "Dompet Tunai",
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
        val defaults = listOf(
            CategoryEntity(name = "Makanan & Minuman", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "food", isDefault = true),
            CategoryEntity(name = "Transportasi", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "transport", isDefault = true),
            CategoryEntity(name = "Belanja Harian", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "groceries", isDefault = true),
            CategoryEntity(name = "Tagihan & Utilitas", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "bills", isDefault = true),
            CategoryEntity(name = "Kesehatan", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.NEEDS, iconKey = "health", isDefault = true),
            CategoryEntity(name = "Hiburan & Hobi", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.WANTS, iconKey = "lifestyle", isDefault = true),
            CategoryEntity(name = "Kopi & Nongkrong", kind = CategoryKind.EXPENSE, budgetBucket = BudgetBucket.WANTS, iconKey = "coffee", isDefault = true),
            CategoryEntity(name = "Biaya Admin & Bunga", kind = CategoryKind.DEBT_FEE, budgetBucket = BudgetBucket.NEEDS, iconKey = "fee", isDefault = true),
            CategoryEntity(name = "Gaji", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "salary", isDefault = true),
            CategoryEntity(name = "Bonus & Freelance", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "bonus", isDefault = true),
            CategoryEntity(name = "Hasil Investasi", kind = CategoryKind.INCOME, budgetBucket = BudgetBucket.SAVINGS, iconKey = "invest", isDefault = true)
        )
        categoryDao.insertAll(defaults)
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
                // Reverse saldo transaksi sebelumnya jika sebelumnya non-draft dan tidak terhapus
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

        // Reverse saldo masing-masing transaksi lama jika sebelumnya ter-post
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
        val q = filter.query.trim().lowercase()
        return transactions.filter { item ->
            val tx = item.transaction
            val matchesQuery = q.isEmpty() ||
                tx.merchantName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                (tx.receiptCode?.lowercase()?.contains(q) == true) ||
                (item.category?.name?.lowercase()?.contains(q) == true) ||
                item.sourceWallet.name.lowercase().contains(q) ||
                tx.tags.any { it.lowercase().contains(q) }

            val matchesDateStart = filter.startDateMillis == null || tx.occurredAt >= filter.startDateMillis
            val matchesDateEnd = filter.endDateMillis == null || tx.occurredAt <= filter.endDateMillis
            val matchesType = filter.types.isEmpty() || tx.type in filter.types
            val matchesWallet = filter.walletIds.isEmpty() ||
                tx.sourceWalletId in filter.walletIds ||
                (tx.destinationWalletId != null && tx.destinationWalletId in filter.walletIds)
            val matchesCategory = filter.categoryIds.isEmpty() ||
                tx.categoryId in filter.categoryIds ||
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

    override suspend fun loadSampleSeedData() {
        database.withTransaction {
            clearAllDataInternal()
            ensureDefaultCategoriesSeeded()
            val now = System.currentTimeMillis()
            val day = 24 * 60 * 60 * 1000L

            val cashId = walletDao.insert(
                WalletEntity(name = "Dompet Tunai", type = WalletType.CASH, balanceIdr = 650_000L, initialBalanceIdr = 650_000L, iconKey = "cash", sortOrder = 0, updatedAt = now)
            )
            val bankId = walletDao.insert(
                WalletEntity(name = "BCA Tahapan", type = WalletType.BANK, balanceIdr = 14_250_000L, initialBalanceIdr = 14_250_000L, accountLabel = "•••• 4812", iconKey = "bank", sortOrder = 1, updatedAt = now)
            )
            val ewalletId = walletDao.insert(
                WalletEntity(name = "GoPay", type = WalletType.EWALLET, balanceIdr = 840_000L, initialBalanceIdr = 840_000L, iconKey = "ewallet", sortOrder = 2, updatedAt = now)
            )
            val ccId = walletDao.insert(
                WalletEntity(name = "Kartu Kredit Mandiri", type = WalletType.CREDIT_CARD, balanceIdr = -1_450_000L, initialBalanceIdr = -1_450_000L, creditLimitIdr = 15_000_000L, billingCycleDay = 20, dueDay = 5, iconKey = "credit_card", sortOrder = 3, updatedAt = now)
            )
            val invId = walletDao.insert(
                WalletEntity(name = "Reksa Dana Pasar Uang", type = WalletType.INVESTMENT, balanceIdr = 25_000_000L, initialBalanceIdr = 25_000_000L, iconKey = "investment", sortOrder = 4, updatedAt = now)
            )

            val cats = categoryDao.getAll().associateBy { it.name }

            val seedTransactions = listOf(
                Transaction(
                    type = TransactionType.INCOME,
                    amountIdr = 12_500_000L,
                    sourceWalletId = bankId,
                    categoryId = cats["Gaji"]?.id,
                    occurredAt = now - 5 * day,
                    merchantName = "Gaji Bulanan",
                    note = "Gaji periode berjalan",
                    tags = listOf("rutin")
                ),
                Transaction(
                    type = TransactionType.TRANSFER,
                    amountIdr = 1_000_000L,
                    sourceWalletId = bankId,
                    destinationWalletId = ewalletId,
                    occurredAt = now - 4 * day,
                    merchantName = "Top Up GoPay",
                    note = "Saldo harian transportasi & makan"
                ),
                Transaction(
                    type = TransactionType.EXPENSE,
                    amountIdr = 245_000L,
                    sourceWalletId = ewalletId,
                    categoryId = cats["Belanja Harian"]?.id,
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
                    occurredAt = now - day,
                    merchantName = "Warteg Bahari",
                    note = "Makan siang & es teh"
                ),
                Transaction(
                    type = TransactionType.EXPENSE,
                    amountIdr = 450_000L,
                    sourceWalletId = ccId,
                    categoryId = cats["Tagihan & Utilitas"]?.id,
                    occurredAt = now - 6 * 3600_000L,
                    merchantName = "Biznet Home",
                    note = "Draft tagihan otomatis menunggu konfirmasi",
                    inputSource = InputSource.NOTIFICATION,
                    isDraft = true,
                    isVerified = false
                )
            )

            seedTransactions.forEach { tx ->
                transactionDao.insert(tx.copy(createdAt = now, updatedAt = now).toEntity())
            }

            val prefs = preferenceDao.getPreferences() ?: AppPreferenceEntity()
            preferenceDao.upsert(
                prefs.copy(
                    onboardingCompleted = true,
                    defaultWalletId = bankId
                )
            )
            // Pastikan wallet investasi ikut terhitung tanpa transaksi
            walletDao.getWalletById(invId)
        }
    }

    override suspend fun clearAllData() {
        database.withTransaction {
            clearAllDataInternal()
            ensureDefaultCategoriesSeeded()
            val now = System.currentTimeMillis()
            val cashId = walletDao.insert(
                WalletEntity(
                    name = "Dompet Tunai",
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
        transactionDao.deleteAll()
        walletDao.deleteAll()
    }
}
