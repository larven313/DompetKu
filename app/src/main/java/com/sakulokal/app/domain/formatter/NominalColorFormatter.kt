package com.sakulokal.app.domain.formatter

import com.sakulokal.app.domain.model.TransactionType

enum class NominalPolarity {
    POSITIVE,
    NEGATIVE,
    NEUTRAL
}

data class FormattedNominal(
    val text: String,
    val polarity: NominalPolarity
)

/**
 * Formatter terpusat untuk aturan warna & tanda nominal (+ Hijau, - Merah, Transfer Netral)
 * sehingga seluruh layar dan unit test menggunakan logika yang sama persis.
 */
object NominalColorFormatter {

    fun formatTransactionNominal(
        type: TransactionType,
        amountIdr: Long,
        interestOrFeeIdr: Long = 0L,
        hideBalance: Boolean = false
    ): FormattedNominal {
        val polarity = when (type) {
            TransactionType.INCOME,
            TransactionType.DEBT_BORROW,
            TransactionType.RECEIVABLE_COLLECT -> NominalPolarity.POSITIVE

            TransactionType.EXPENSE,
            TransactionType.DEBT_REPAY,
            TransactionType.RECEIVABLE_LEND -> NominalPolarity.NEGATIVE

            TransactionType.TRANSFER -> NominalPolarity.NEUTRAL
            TransactionType.ADJUSTMENT -> when {
                amountIdr > 0L -> NominalPolarity.POSITIVE
                amountIdr < 0L -> NominalPolarity.NEGATIVE
                else -> NominalPolarity.NEUTRAL
            }
        }

        if (hideBalance) {
            return FormattedNominal(text = "Rp••••••", polarity = polarity)
        }

        val text = when (type) {
            TransactionType.INCOME,
            TransactionType.DEBT_BORROW,
            TransactionType.RECEIVABLE_COLLECT ->
                IndonesianFormatters.formatRupiah(kotlin.math.abs(amountIdr), showPlusSign = true)

            TransactionType.EXPENSE,
            TransactionType.DEBT_REPAY,
            TransactionType.RECEIVABLE_LEND ->
                IndonesianFormatters.formatRupiah(-(kotlin.math.abs(amountIdr) + kotlin.math.abs(interestOrFeeIdr)), showPlusSign = false)

            TransactionType.TRANSFER ->
                IndonesianFormatters.formatRupiah(kotlin.math.abs(amountIdr), showPlusSign = false)

            TransactionType.ADJUSTMENT ->
                IndonesianFormatters.formatRupiah(amountIdr, showPlusSign = amountIdr > 0L)
        }

        return FormattedNominal(text = text, polarity = polarity)
    }

    fun formatSignedNominal(
        signedAmountIdr: Long,
        showPlusForPositive: Boolean = true,
        hideBalance: Boolean = false
    ): FormattedNominal {
        val polarity = when {
            signedAmountIdr > 0L -> NominalPolarity.POSITIVE
            signedAmountIdr < 0L -> NominalPolarity.NEGATIVE
            else -> NominalPolarity.NEUTRAL
        }
        val text = if (hideBalance) {
            "Rp••••••"
        } else {
            IndonesianFormatters.formatRupiah(
                amountIdr = signedAmountIdr,
                showPlusSign = showPlusForPositive && signedAmountIdr > 0L
            )
        }
        return FormattedNominal(text = text, polarity = polarity)
    }
}
