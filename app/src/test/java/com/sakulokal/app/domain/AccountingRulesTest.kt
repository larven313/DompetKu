package com.sakulokal.app.domain

import com.google.common.truth.Truth.assertThat
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import org.junit.Assert.assertThrows
import org.junit.Test

class AccountingRulesTest {

    private val bca = Wallet(
        id = 1L,
        name = "BCA",
        type = WalletType.BANK,
        balanceIdr = 5_000_000L,
        initialBalanceIdr = 5_000_000L
    )
    private val gopay = Wallet(
        id = 2L,
        name = "GoPay",
        type = WalletType.EWALLET,
        balanceIdr = 500_000L,
        initialBalanceIdr = 500_000L
    )
    private val creditCard = Wallet(
        id = 3L,
        name = "Kartu Kredit",
        type = WalletType.CREDIT_CARD,
        balanceIdr = -1_000_000L,
        initialBalanceIdr = -1_000_000L,
        creditLimitIdr = 10_000_000L
    )

    @Test
    fun transferChangesSourceAndDestinationBalances_butRemainsNeutralInCashflow() {
        val transfer = Transaction(
            id = 10L,
            type = TransactionType.TRANSFER,
            amountIdr = 1_500_000L,
            sourceWalletId = bca.id,
            destinationWalletId = gopay.id,
            occurredAt = 1_000L
        )
        val income = Transaction(
            id = 11L,
            type = TransactionType.INCOME,
            amountIdr = 8_000_000L,
            sourceWalletId = bca.id,
            occurredAt = 1_500L
        )
        val expense = Transaction(
            id = 12L,
            type = TransactionType.EXPENSE,
            amountIdr = 350_000L,
            sourceWalletId = gopay.id,
            occurredAt = 2_000L
        )

        val deltas = AccountingRules.calculateWalletDeltas(transfer)
        assertThat(deltas).hasSize(2)
        assertThat(deltas[0].walletId).isEqualTo(bca.id)
        assertThat(deltas[0].deltaIdr).isEqualTo(-1_500_000L)
        assertThat(deltas[1].walletId).isEqualTo(gopay.id)
        assertThat(deltas[1].deltaIdr).isEqualTo(1_500_000L)

        val summary = AccountingRules.calculateCashflowSummary(
            transactions = listOf(transfer, income, expense),
            wallets = listOf(bca, gopay, creditCard),
            cycleStartMillis = 0L,
            cycleEndMillis = 5_000L
        )

        assertThat(summary.totalIncomeIdr).isEqualTo(8_000_000L)
        assertThat(summary.totalExpenseIdr).isEqualTo(350_000L)
        assertThat(summary.netCashflowIdr).isEqualTo(7_650_000L)
        assertThat(summary.netWorthIdr).isEqualTo(4_500_000L)
    }

    @Test
    fun debtRepayOnlyCountsInterestOrFeeAsExpense_notPrincipal() {
        val repay = Transaction(
            id = 20L,
            type = TransactionType.DEBT_REPAY,
            amountIdr = 1_000_000L, // pokok
            interestOrFeeIdr = 75_000L, // bunga/admin
            sourceWalletId = bca.id,
            occurredAt = 1_000L
        )

        val deltas = AccountingRules.calculateWalletDeltas(repay)
        assertThat(deltas.single().deltaIdr).isEqualTo(-1_075_000L)

        val summary = AccountingRules.calculateCashflowSummary(
            transactions = listOf(repay),
            wallets = listOf(bca),
            cycleStartMillis = 0L,
            cycleEndMillis = 5_000L
        )
        assertThat(summary.totalExpenseIdr).isEqualTo(75_000L)
    }

    @Test
    fun splitValidationAcceptsExactLongSum_andRejectsMismatch() {
        val validSplits = listOf(
            TransactionSplit(categoryId = 1L, amountIdr = 75_000L),
            TransactionSplit(categoryId = 2L, amountIdr = 25_000L)
        )
        AccountingRules.validateSplits(100_000L, validSplits)

        val invalidSplits = listOf(
            TransactionSplit(categoryId = 1L, amountIdr = 75_000L),
            TransactionSplit(categoryId = 2L, amountIdr = 20_000L)
        )
        assertThrows(IllegalArgumentException::class.java) {
            AccountingRules.validateSplits(100_000L, invalidSplits)
        }
    }

    @Test
    fun reconciliationDeltaComputesExactAdjustment() {
        assertThat(AccountingRules.calculateReconciliationDelta(500_000L, 475_000L)).isEqualTo(-25_000L)
        assertThat(AccountingRules.calculateReconciliationDelta(500_000L, 620_000L)).isEqualTo(120_000L)
    }

    @Test
    fun topUpTransferMatcherPairsBankDebitAndEwalletCreditWithinWindow() {
        val bankDebit = Transaction(
            id = 100L,
            type = TransactionType.EXPENSE,
            amountIdr = 500_000L,
            sourceWalletId = bca.id,
            occurredAt = 100_000L
        )
        val ewalletCredit = Transaction(
            id = 101L,
            type = TransactionType.INCOME,
            amountIdr = 500_000L,
            sourceWalletId = gopay.id,
            occurredAt = 145_000L // 45 detik kemudian
        )

        val pairs = AccountingRules.findTopUpTransferPair(
            transactions = listOf(bankDebit, ewalletCredit),
            walletsById = mapOf(bca.id to bca, gopay.id to gopay)
        )

        assertThat(pairs).hasSize(1)
        assertThat(pairs.single().sourceWalletId).isEqualTo(bca.id)
        assertThat(pairs.single().destinationWalletId).isEqualTo(gopay.id)
        assertThat(pairs.single().amountIdr).isEqualTo(500_000L)
    }
}
