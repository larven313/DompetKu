package com.sakulokal.app.domain.calculator

import com.sakulokal.app.domain.model.BudgetAllocation
import com.sakulokal.app.domain.model.BudgetAllocationProgress
import com.sakulokal.app.domain.model.BudgetAllocationStatus
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.BudgetTargetKind
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

object BudgetCalculator {

    private fun startOfDayMillis(epochMillis: Long): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(epochMillis)
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }

    fun resolveSalaryCategoryId(categories: List<Category>, configuredId: Long?): Long? {
        if (configuredId != null && categories.any { it.id == configuredId }) {
            return configuredId
        }
        val byName = categories.firstOrNull {
            it.parentId == null && it.kind == CategoryKind.INCOME && it.name.contains("gaji", ignoreCase = true)
        }
        if (byName != null) return byName.id
        return categories.firstOrNull {
            it.parentId == null && it.kind == CategoryKind.INCOME && it.iconKey == "salary"
        }?.id
    }

    fun isSalaryTransaction(
        tx: Transaction,
        categories: List<Category>,
        salaryCategoryId: Long?
    ): Boolean {
        if (tx.type != TransactionType.INCOME || tx.isDraft || tx.deletedAt != null) return false
        val targetCatId = resolveSalaryCategoryId(categories, salaryCategoryId)
        if (targetCatId != null) {
            if (tx.categoryId == targetCatId || tx.subCategoryId == targetCatId) return true
            val subCat = tx.subCategoryId?.let { subId -> categories.firstOrNull { it.id == subId } }
            if (subCat?.parentId == targetCatId) return true
        }
        val txCat = tx.categoryId?.let { id -> categories.firstOrNull { it.id == id } }
        val txSub = tx.subCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
        return txCat?.iconKey == "salary" ||
            txSub?.iconKey == "salary" ||
            (txCat?.name?.contains("gaji", ignoreCase = true) == true) ||
            (txSub?.name?.contains("gaji", ignoreCase = true) == true)
    }

    fun createDefaultBudgetSettings(categories: List<Category>): BudgetSettings {
        val parentExpense = categories.filter { it.parentId == null && it.kind == CategoryKind.EXPENSE }
        fun findExp(keyword: String, fallbackIdx: Int): Category? =
            parentExpense.firstOrNull { it.name.contains(keyword, ignoreCase = true) }
                ?: parentExpense.getOrNull(fallbackIdx)

        val foodCat = findExp("makan", 0)
        val billsCat = findExp("tagihan", 1)
        val groceriesCat = findExp("belanja", 3)
        val salaryCatId = resolveSalaryCategoryId(categories, null)

        return BudgetSettings(
            salaryCategoryId = salaryCatId,
            manualBaseSalaryIdr = 0L,
            lastManualResetAt = null,
            lastManualResetAnchorTxId = null,
            allocations = listOf(
                BudgetAllocation(
                    id = 1L,
                    name = "Makan & Minuman",
                    targetKind = BudgetTargetKind.EXPENSE_CATEGORY,
                    percentage = 30,
                    categoryId = foodCat?.id,
                    iconKey = foodCat?.iconKey ?: "food",
                    colorHex = foodCat?.colorHex ?: 0xFFEA580CL
                ),
                BudgetAllocation(
                    id = 2L,
                    name = "Belanja & Kebutuhan",
                    targetKind = BudgetTargetKind.EXPENSE_CATEGORY,
                    percentage = 20,
                    categoryId = groceriesCat?.id,
                    iconKey = groceriesCat?.iconKey ?: "groceries",
                    colorHex = groceriesCat?.colorHex ?: 0xFF0D9488L
                ),
                BudgetAllocation(
                    id = 3L,
                    name = "Tagihan & Utilitas",
                    targetKind = BudgetTargetKind.EXPENSE_CATEGORY,
                    percentage = 20,
                    categoryId = billsCat?.id,
                    iconKey = billsCat?.iconKey ?: "bills",
                    colorHex = billsCat?.colorHex ?: 0xFF0284C7L
                ),
                BudgetAllocation(
                    id = 4L,
                    name = "Tabungan",
                    targetKind = BudgetTargetKind.SAVINGS,
                    percentage = 20,
                    iconKey = "wallet",
                    colorHex = 0xFF047857L
                ),
                BudgetAllocation(
                    id = 5L,
                    name = "Investasi",
                    targetKind = BudgetTargetKind.INVESTMENT,
                    percentage = 10,
                    iconKey = "invest",
                    colorHex = 0xFF7C3AEDL
                )
            )
        )
    }

    fun calculateBudgetSummary(
        transactions: List<Transaction>,
        wallets: List<Wallet>,
        categories: List<Category>,
        settings: BudgetSettings
    ): BudgetSummary {
        val posted = transactions.filter { !it.isDraft && it.deletedAt == null }
        val salaryCatId = resolveSalaryCategoryId(categories, settings.salaryCategoryId)

        val latestSalary = posted
            .filter { isSalaryTransaction(it, categories, salaryCatId) }
            .sortedWith(
                compareByDescending<Transaction> { startOfDayMillis(it.occurredAt) }
                    .thenByDescending { it.id }
                    .thenByDescending { it.occurredAt }
            )
            .firstOrNull()

        val manualResetAt = settings.lastManualResetAt ?: 0L
        val manualAnchorId = settings.lastManualResetAnchorTxId ?: 0L

        val isManualResetNewer = manualResetAt > 0L && (
            latestSalary == null ||
                startOfDayMillis(manualResetAt) > startOfDayMillis(latestSalary.occurredAt) ||
                (startOfDayMillis(manualResetAt) == startOfDayMillis(latestSalary.occurredAt) &&
                    manualAnchorId >= latestSalary.id)
            )

        val activeSalaryTx = if (isManualResetNewer) null else latestSalary
        val periodStartAt = when {
            isManualResetNewer -> manualResetAt
            activeSalaryTx != null -> activeSalaryTx.occurredAt
            else -> null
        }

        val isUsingManualBasis = activeSalaryTx == null
        val salaryBasisIdr = activeSalaryTx?.amountIdr ?: settings.manualBaseSalaryIdr.coerceAtLeast(0L)

        val periodTxs = posted.filter { tx ->
            when {
                isManualResetNewer -> {
                    val txDay = startOfDayMillis(tx.occurredAt)
                    val resetDay = startOfDayMillis(manualResetAt)
                    txDay > resetDay || (txDay == resetDay && tx.id > manualAnchorId)
                }
                activeSalaryTx != null -> {
                    if (tx.id == activeSalaryTx.id) return@filter false
                    val txDay = startOfDayMillis(tx.occurredAt)
                    val salaryDay = startOfDayMillis(activeSalaryTx.occurredAt)
                    txDay > salaryDay || (txDay == salaryDay && (!isSalaryTransaction(tx, categories, salaryCatId) || tx.id > activeSalaryTx.id))
                }
                else -> true
            }
        }

        val walletsById = wallets.associateBy { it.id }
        val categoriesById = categories.associateBy { it.id }

        fun matchesCategory(alloc: BudgetAllocation, txCatId: Long?, txSubId: Long?): Boolean {
            val targetCatId = alloc.categoryId
            val target = targetCatId?.let { categoriesById[it] }
            if (target != null) {
                if (target.parentId != null) {
                    return txSubId == targetCatId || txCatId == targetCatId
                }
                if (txCatId == targetCatId || txSubId == targetCatId) return true
                if (txSubId != null) {
                    return categoriesById[txSubId]?.parentId == targetCatId
                }
                return false
            }
            val txCatName = txCatId?.let { categoriesById[it]?.name }?.lowercase().orEmpty()
            val txSubName = txSubId?.let { categoriesById[it]?.name }?.lowercase().orEmpty()
            if (txCatName.isEmpty() && txSubName.isEmpty()) return false
            val firstWord = alloc.name.lowercase().split(' ', '&', '/').firstOrNull().orEmpty()
            return firstWord.length >= 4 && (txCatName.contains(firstWord) || txSubName.contains(firstWord))
        }

        var totalExpenseUsed = 0L
        var totalSavedAndInvested = 0L

        val items = settings.allocations.map { alloc ->
            val allocatedIdr = ((salaryBasisIdr.toDouble() * alloc.percentage) / 100.0).roundToLong()
            var usedIdr = 0L

            if (alloc.targetKind == BudgetTargetKind.EXPENSE_CATEGORY) {
                for (tx in periodTxs) {
                    if (tx.type != TransactionType.EXPENSE) continue
                    if (tx.splits.isNotEmpty()) {
                        for (sp in tx.splits) {
                            if (matchesCategory(alloc, sp.categoryId, sp.subCategoryId)) {
                                usedIdr += sp.amountIdr
                            }
                        }
                    } else if (matchesCategory(alloc, tx.categoryId, tx.subCategoryId)) {
                        usedIdr += tx.amountIdr
                    }
                }
                totalExpenseUsed += usedIdr
            } else {
                val isSavings = alloc.targetKind == BudgetTargetKind.SAVINGS
                for (tx in periodTxs) {
                    if (tx.type == TransactionType.TRANSFER && tx.destinationWalletId != null) {
                        val dest = walletsById[tx.destinationWalletId] ?: continue
                        val matchesWallet = alloc.walletId != null && dest.id == alloc.walletId
                        val matchesDefault = alloc.walletId == null && if (isSavings) {
                            dest.type == WalletType.SAVINGS_DEPOSIT ||
                                dest.name.contains("tabung", ignoreCase = true) ||
                                dest.name.contains("deposito", ignoreCase = true)
                        } else {
                            dest.type == WalletType.INVESTMENT ||
                                dest.name.contains("invest", ignoreCase = true) ||
                                dest.name.contains("reksa", ignoreCase = true) ||
                                dest.name.contains("saham", ignoreCase = true) ||
                                dest.name.contains("bibit", ignoreCase = true) ||
                                dest.name.contains("emas", ignoreCase = true)
                        }
                        if (matchesWallet || matchesDefault) {
                            usedIdr += tx.amountIdr
                        }
                    } else if (tx.type == TransactionType.EXPENSE && alloc.categoryId != null) {
                        if (tx.splits.isNotEmpty()) {
                            for (sp in tx.splits) {
                                if (matchesCategory(alloc, sp.categoryId, sp.subCategoryId)) {
                                    usedIdr += sp.amountIdr
                                }
                            }
                        } else if (matchesCategory(alloc, tx.categoryId, tx.subCategoryId)) {
                            usedIdr += tx.amountIdr
                        }
                    }
                }
                totalSavedAndInvested += usedIdr
            }

            val remainingIdr = allocatedIdr - usedIdr
            val progressRatio = when {
                allocatedIdr > 0L -> (usedIdr.toFloat() / allocatedIdr.toFloat())
                usedIdr > 0L -> 1f
                else -> 0f
            }

            val status = if (alloc.targetKind == BudgetTargetKind.EXPENSE_CATEGORY) {
                when {
                    (allocatedIdr > 0L && usedIdr > allocatedIdr) || (allocatedIdr == 0L && usedIdr > 0L) ->
                        BudgetAllocationStatus.MELEBIHI
                    progressRatio >= 0.8f -> BudgetAllocationStatus.HAMPIR_HABIS
                    else -> BudgetAllocationStatus.AMAN
                }
            } else {
                if (allocatedIdr > 0L && usedIdr >= allocatedIdr) {
                    BudgetAllocationStatus.TERCAPAI
                } else {
                    BudgetAllocationStatus.AMAN
                }
            }

            BudgetAllocationProgress(
                allocation = alloc,
                allocatedIdr = allocatedIdr,
                usedIdr = usedIdr,
                remainingIdr = remainingIdr,
                progressRatio = progressRatio,
                status = status
            )
        }

        val totalAllocatedPercent = settings.allocations.sumOf { it.percentage }
        val totalAllocatedIdr = items.sumOf { it.allocatedIdr }

        return BudgetSummary(
            periodStartAt = periodStartAt,
            lastSalaryTx = activeSalaryTx,
            salaryBasisIdr = salaryBasisIdr,
            isUsingManualBasis = isUsingManualBasis,
            totalAllocatedPercent = totalAllocatedPercent,
            remainingPercent = 100 - totalAllocatedPercent,
            totalAllocatedIdr = totalAllocatedIdr,
            totalExpenseUsedIdr = totalExpenseUsed,
            totalSavedAndInvestedIdr = totalSavedAndInvested,
            totalUsedIdr = totalExpenseUsed + totalSavedAndInvested,
            items = items
        )
    }
}
