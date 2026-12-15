package com.sakulokal.app.domain

import com.google.common.truth.Truth.assertThat
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.model.BudgetAllocation
import com.sakulokal.app.domain.model.BudgetAllocationStatus
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.BudgetTargetKind
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import org.junit.Test

class BudgetCalculatorTest {

    private val bankWallet = Wallet(1L, "Bank BSI", WalletType.BANK, 10_000_000L, 10_000_000L)
    private val savingsWallet = Wallet(2L, "Tabungan Darurat", WalletType.SAVINGS_DEPOSIT, 5_000_000L, 5_000_000L)
    private val investWallet = Wallet(3L, "Reksa Dana Bibit", WalletType.INVESTMENT, 3_000_000L, 3_000_000L)

    private val salaryCat = Category(10L, "Gaji", null, CategoryKind.INCOME, iconKey = "salary")
    private val foodCat = Category(20L, "Makanan & Minuman", null, CategoryKind.EXPENSE, iconKey = "food")
    private val foodSubCat = Category(21L, "Makan Siang", 20L, CategoryKind.EXPENSE, iconKey = "food")

    private val categories = listOf(salaryCat, foodCat, foodSubCat)
    private val wallets = listOf(bankWallet, savingsWallet, investWallet)

    @Test
    fun resetsBudgetUsageWhenNewSalaryIncomeArrives() {
        val settings = BudgetSettings(
            salaryCategoryId = salaryCat.id,
            allocations = listOf(
                BudgetAllocation(
                    id = 1L,
                    name = "Makan",
                    targetKind = BudgetTargetKind.EXPENSE_CATEGORY,
                    percentage = 30,
                    categoryId = foodCat.id
                ),
                BudgetAllocation(
                    id = 2L,
                    name = "Tabungan",
                    targetKind = BudgetTargetKind.SAVINGS,
                    percentage = 20
                ),
                BudgetAllocation(
                    id = 3L,
                    name = "Investasi",
                    targetKind = BudgetTargetKind.INVESTMENT,
                    percentage = 10
                )
            )
        )

        val dayMs = 86_400_000L
        val oldSalaryTime = 1_700_000_000_000L
        val oldExpenseTime = oldSalaryTime + 2 * dayMs
        val newSalaryTime = oldSalaryTime + 30 * dayMs
        val newExpenseTime = newSalaryTime + dayMs

        val transactions = listOf(
            Transaction(
                id = 1L,
                type = TransactionType.INCOME,
                amountIdr = 8_000_000L,
                sourceWalletId = bankWallet.id,
                categoryId = salaryCat.id,
                occurredAt = oldSalaryTime
            ),
            Transaction(
                id = 2L,
                type = TransactionType.EXPENSE,
                amountIdr = 2_000_000L,
                sourceWalletId = bankWallet.id,
                categoryId = foodCat.id,
                occurredAt = oldExpenseTime
            ),
            Transaction(
                id = 3L,
                type = TransactionType.INCOME,
                amountIdr = 10_000_000L,
                sourceWalletId = bankWallet.id,
                categoryId = salaryCat.id,
                occurredAt = newSalaryTime
            ),
            Transaction(
                id = 4L,
                type = TransactionType.EXPENSE,
                amountIdr = 500_000L,
                sourceWalletId = bankWallet.id,
                categoryId = foodCat.id,
                subCategoryId = foodSubCat.id,
                occurredAt = newExpenseTime
            ),
            Transaction(
                id = 5L,
                type = TransactionType.TRANSFER,
                amountIdr = 2_000_000L,
                sourceWalletId = bankWallet.id,
                destinationWalletId = savingsWallet.id,
                occurredAt = newExpenseTime
            ),
            Transaction(
                id = 6L,
                type = TransactionType.TRANSFER,
                amountIdr = 500_000L,
                sourceWalletId = bankWallet.id,
                destinationWalletId = investWallet.id,
                occurredAt = newExpenseTime
            )
        )

        val summary = BudgetCalculator.calculateBudgetSummary(
            transactions = transactions,
            wallets = wallets,
            categories = categories,
            settings = settings
        )

        assertThat(summary.salaryBasisIdr).isEqualTo(10_000_000L)
        assertThat(summary.isUsingManualBasis).isFalse()
        assertThat(summary.lastSalaryTx?.id).isEqualTo(3L)

        val foodProgress = summary.items[0]
        assertThat(foodProgress.allocatedIdr).isEqualTo(3_000_000L)
        assertThat(foodProgress.usedIdr).isEqualTo(500_000L)
        assertThat(foodProgress.remainingIdr).isEqualTo(2_500_000L)
        assertThat(foodProgress.status).isEqualTo(BudgetAllocationStatus.AMAN)

        val savingsProgress = summary.items[1]
        assertThat(savingsProgress.allocatedIdr).isEqualTo(2_000_000L)
        assertThat(savingsProgress.usedIdr).isEqualTo(2_000_000L)
        assertThat(savingsProgress.status).isEqualTo(BudgetAllocationStatus.TERCAPAI)

        val investProgress = summary.items[2]
        assertThat(investProgress.allocatedIdr).isEqualTo(1_000_000L)
        assertThat(investProgress.usedIdr).isEqualTo(500_000L)
        assertThat(investProgress.status).isEqualTo(BudgetAllocationStatus.AMAN)
    }
}
