package com.sakulokal.app.domain.calculator

import com.sakulokal.app.domain.model.CashflowSummary
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType

data class WalletBalanceDelta(
    val walletId: Long,
    val deltaIdr: Long
)

data class TopUpPairCandidate(
    val debitTransactionId: Long,
    val creditTransactionId: Long,
    val sourceWalletId: Long,
    val destinationWalletId: Long,
    val amountIdr: Long,
    val occurredAt: Long
)

object AccountingRules {

    /**
     * Validasi pecahan split transaksi: seluruh nominal pecahan (Long) harus positif dan
     * jumlah totalnya harus sama persis dengan nominal transaksi utama.
     */
    fun validateSplits(totalAmountIdr: Long, splits: List<TransactionSplit>) {
        if (splits.isEmpty()) return
        require(totalAmountIdr > 0L) { "Nominal transaksi harus lebih dari Rp0" }
        splits.forEach { split ->
            require(split.amountIdr > 0L) { "Setiap pecahan split harus lebih dari Rp0" }
        }
        val splitSum = splits.sumOf { it.amountIdr }
        require(splitSum == totalAmountIdr) {
            "Total pecahan split ($splitSum) harus sama persis dengan total transaksi ($totalAmountIdr)"
        }
    }

    /**
     * Menghitung delta saldo dompet untuk satu transaksi yang diposting (non-draft).
     * Aturan akuntansi:
     * - TRANSFER mengubah saldo dompet sumber (-amount) dan tujuan (+amount).
     * - DEBT_REPAY / RECEIVABLE_COLLECT memisahkan pokok dan bunga/biaya admin:
     *   total keluar dari dompet = pokok + interestOrFeeIdr, namun hanya interestOrFeeIdr yang dihitung sebagai pengeluaran.
     */
    fun calculateWalletDeltas(transaction: Transaction): List<WalletBalanceDelta> {
        if (transaction.isDraft || transaction.deletedAt != null) return emptyList()

        return when (transaction.type) {
            TransactionType.INCOME,
            TransactionType.DEBT_BORROW,
            TransactionType.RECEIVABLE_COLLECT -> listOf(
                WalletBalanceDelta(
                    walletId = transaction.sourceWalletId,
                    deltaIdr = transaction.amountIdr
                )
            )

            TransactionType.EXPENSE,
            TransactionType.RECEIVABLE_LEND -> listOf(
                WalletBalanceDelta(
                    walletId = transaction.sourceWalletId,
                    deltaIdr = -(transaction.amountIdr + transaction.interestOrFeeIdr)
                )
            )

            TransactionType.DEBT_REPAY -> listOf(
                WalletBalanceDelta(
                    walletId = transaction.sourceWalletId,
                    deltaIdr = -(transaction.amountIdr + transaction.interestOrFeeIdr)
                )
            )

            TransactionType.TRANSFER -> {
                val destId = requireNotNull(transaction.destinationWalletId) {
                    "Dompet tujuan wajib diisi untuk transaksi transfer"
                }
                require(destId != transaction.sourceWalletId) {
                    "Dompet sumber dan tujuan transfer tidak boleh sama"
                }
                listOf(
                    WalletBalanceDelta(
                        walletId = transaction.sourceWalletId,
                        deltaIdr = -(transaction.amountIdr + transaction.interestOrFeeIdr)
                    ),
                    WalletBalanceDelta(
                        walletId = destId,
                        deltaIdr = transaction.amountIdr
                    )
                )
            }

            TransactionType.ADJUSTMENT -> listOf(
                WalletBalanceDelta(
                    walletId = transaction.sourceWalletId,
                    deltaIdr = transaction.amountIdr
                )
            )
        }
    }

    /**
     * Menghitung arus kas bersih siklus berjalan dengan aturan netralitas transfer & pokok utang:
     * - TRANSFER dan ADJUSTMENT tidak pernah dihitung sebagai pemasukan atau pengeluaran.
     * - Pokok utang/piutang tidak masuk arus kas operasional; hanya porsi interestOrFeeIdr pada
     *   DEBT_REPAY (dan biaya admin transfer bila ada) yang tercatat sebagai pengeluaran.
     */
    fun calculateCashflowSummary(
        transactions: List<Transaction>,
        wallets: List<Wallet>,
        cycleStartMillis: Long,
        cycleEndMillis: Long
    ): CashflowSummary {
        var income = 0L
        var expense = 0L

        transactions.asSequence()
            .filter { !it.isDraft && it.deletedAt == null }
            .filter { it.occurredAt in cycleStartMillis..cycleEndMillis }
            .forEach { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> income += tx.amountIdr
                    TransactionType.EXPENSE -> expense += tx.amountIdr
                    TransactionType.DEBT_REPAY -> expense += tx.interestOrFeeIdr
                    TransactionType.TRANSFER -> {
                        // Transfer antardompet milik sendiri netral dari income/expense.
                        // Jika ada biaya admin transfer eksplisit, hanya biaya admin yang jadi pengeluaran.
                        expense += tx.interestOrFeeIdr
                    }
                    TransactionType.DEBT_BORROW,
                    TransactionType.RECEIVABLE_LEND,
                    TransactionType.RECEIVABLE_COLLECT,
                    TransactionType.ADJUSTMENT -> Unit
                }
            }

        var liquid = 0L
        var investments = 0L
        var creditLiability = 0L

        wallets.filter { !it.isArchived }.forEach { wallet ->
            when (wallet.type) {
                WalletType.CASH,
                WalletType.BANK,
                WalletType.EWALLET,
                WalletType.SAVINGS_DEPOSIT -> liquid += wallet.balanceIdr
                WalletType.INVESTMENT -> investments += wallet.balanceIdr
                WalletType.CREDIT_CARD -> {
                    // Saldo kartu kredit negatif merepresentasikan tagihan berjalan
                    if (wallet.balanceIdr < 0L) {
                        creditLiability += -wallet.balanceIdr
                    } else {
                        liquid += wallet.balanceIdr
                    }
                }
            }
        }

        val netWorth = liquid + investments - creditLiability
        return CashflowSummary(
            cycleStartMillis = cycleStartMillis,
            cycleEndMillis = cycleEndMillis,
            totalIncomeIdr = income,
            totalExpenseIdr = expense,
            netCashflowIdr = income - expense,
            liquidBalanceIdr = liquid,
            investmentBalanceIdr = investments,
            creditCardLiabilityIdr = creditLiability,
            netWorthIdr = netWorth
        )
    }

    /**
     * Menghitung selisih rekonsiliasi: saldo riil dikurangi saldo tercatat saat ini.
     */
    fun calculateReconciliationDelta(recordedBalanceIdr: Long, actualBalanceIdr: Long): Long =
        actualBalanceIdr - recordedBalanceIdr

    /**
     * Mencocokkan pasangan notifikasi top-up (debit dari m-banking dan kredit ke e-wallet)
     * dengan nominal sama dalam jendela waktu singkat (default 5 menit) agar digabung menjadi TRANSFER.
     */
    fun findTopUpTransferPair(
        transactions: List<Transaction>,
        walletsById: Map<Long, Wallet>,
        windowMillis: Long = 5 * 60 * 1000L
    ): List<TopUpPairCandidate> {
        val active = transactions.filter { it.deletedAt == null && it.type != TransactionType.TRANSFER }
        val debits = active.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                walletsById[tx.sourceWalletId]?.type == WalletType.BANK
        }
        val credits = active.filter { tx ->
            tx.type == TransactionType.INCOME &&
                walletsById[tx.sourceWalletId]?.type == WalletType.EWALLET
        }.toMutableList()

        val matches = mutableListOf<TopUpPairCandidate>()
        for (debit in debits) {
            val matchIndex = credits.indexOfFirst { credit ->
                credit.amountIdr == debit.amountIdr &&
                    kotlin.math.abs(credit.occurredAt - debit.occurredAt) <= windowMillis
            }
            if (matchIndex >= 0) {
                val credit = credits.removeAt(matchIndex)
                matches.add(
                    TopUpPairCandidate(
                        debitTransactionId = debit.id,
                        creditTransactionId = credit.id,
                        sourceWalletId = debit.sourceWalletId,
                        destinationWalletId = credit.sourceWalletId,
                        amountIdr = debit.amountIdr,
                        occurredAt = minOf(debit.occurredAt, credit.occurredAt)
                    )
                )
            }
        }
        return matches
    }
}
