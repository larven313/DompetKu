package com.sakulokal.app.domain

import androidx.compose.ui.text.AnnotatedString
import com.google.common.truth.Truth.assertThat
import com.sakulokal.app.data.portability.ExportDateFilter
import com.sakulokal.app.data.portability.ExportDateRangePreset
import com.sakulokal.app.data.portability.PortabilityParsers
import com.sakulokal.app.domain.calculator.AnalyticsPeriod
import com.sakulokal.app.domain.calculator.ExpenseAnalyticsCalculator
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.ui.theme.RupiahVisualTransformation
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ExpenseAnalyticsAndPortabilityTest {

    @Test
    fun rupiahVisualTransformationFormatsInlineWithReversibleOffsets() {
        val vt = RupiahVisualTransformation()

        val empty = vt.filter(AnnotatedString(""))
        assertThat(empty.text.text).isEqualTo("Rp. ")
        assertThat(empty.offsetMapping.originalToTransformed(0)).isEqualTo(4)
        assertThat(empty.offsetMapping.transformedToOriginal(2)).isEqualTo(0)

        val million = vt.filter(AnnotatedString("1250000"))
        assertThat(million.text.text).isEqualTo("Rp. 1.250.000")
        assertThat(million.offsetMapping.originalToTransformed(7)).isEqualTo(13)
        assertThat(million.offsetMapping.transformedToOriginal(13)).isEqualTo(7)

        val negative = vt.filter(AnnotatedString("-50000"))
        assertThat(negative.text.text).isEqualTo("-Rp. 50.000")
        assertThat(negative.offsetMapping.originalToTransformed(6)).isEqualTo(11)
    }

    @Test
    fun csvParserHandlesSemicolonIndonesianFormatsAndTypes() {
        val csv = """
            Tanggal;Tipe;Nominal;Biaya Admin;Dompet Sumber;Dompet Tujuan;Kategori;Sub Kategori;Judul;Catatan
            2026-12-01;Pemasukan;Rp. 8.500.000;0;Bank BSI;;Gaji;Gaji Pokok;Gaji Kantor;Bulan Des
            03/12/2026;Pengeluaran;125000;0;OVO;;Tagihan & Utilitas;Listrik;Token PLN;Prabayar
            05/12/2026;Transfer;500.000;2.500;Bank BSI;GoPay;;;Top Up GoPay;Saldo harian
        """.trimIndent()

        val entries = PortabilityParsers.parseCsvText(csv)
        assertThat(entries).hasSize(3)
        assertThat(entries[0].type).isEqualTo(TransactionType.INCOME)
        assertThat(entries[0].amountIdr).isEqualTo(8_500_000L)
        assertThat(entries[1].type).isEqualTo(TransactionType.EXPENSE)
        assertThat(entries[1].subCategoryName).isEqualTo("Listrik")
        assertThat(entries[2].type).isEqualTo(TransactionType.TRANSFER)
        assertThat(entries[2].feeIdr).isEqualTo(2_500L)
        assertThat(entries[2].destinationWalletName).isEqualTo("GoPay")
    }

    @Test
    fun csvParserHandlesSignedAmountReportsAndSubCategoryDash() {
        val csv = """
            Tanggal (DD-MM-YYYY),Kategori,Keterangan,Sumber Keuangan,Jumlah (Rp.)
            02-05-2026,Makan dan Minum,nasi ayam,kas,-19000
            26-05-2026,Gaji,gaji petik,kas,5228300
            09-06-2026,Lainnya - Hutang,om menghutang,kas,-1000000
        """.trimIndent()

        val entries = PortabilityParsers.parseCsvText(csv)
        assertThat(entries).hasSize(3)
        assertThat(entries[0].type).isEqualTo(TransactionType.EXPENSE)
        assertThat(entries[0].amountIdr).isEqualTo(19_000L)
        assertThat(entries[0].note).isEqualTo("nasi ayam")
        assertThat(entries[1].type).isEqualTo(TransactionType.INCOME)
        assertThat(entries[1].amountIdr).isEqualTo(5_228_300L)
        assertThat(entries[2].categoryName).isEqualTo("Lainnya")
        assertThat(entries[2].subCategoryName).isEqualTo("Hutang")
    }

    @Test
    fun pdfLineParserExtractsDatedTransactions() {
        val samplePdfText = """
            Laporan Keuangan DompetKu
            2026-12-10  |  Pengeluaran  |  Indomaret Kemang  |  Belanja  Rp85.500
            2026-12-11  |  Pemasukan    |  Bonus Proyek      |  Gaji     +Rp1.500.000
        """.trimIndent()

        val entries = PortabilityParsers.parsePdfTextLines(samplePdfText)
        assertThat(entries).hasSize(2)
        assertThat(entries[0].type).isEqualTo(TransactionType.EXPENSE)
        assertThat(entries[0].amountIdr).isEqualTo(85_500L)
        assertThat(entries[1].type).isEqualTo(TransactionType.INCOME)
        assertThat(entries[1].amountIdr).isEqualTo(1_500_000L)
    }

    @Test
    fun expenseAnalyticsRanksCategoriesDescendingAndIncludesSplits() {
        val now = System.currentTimeMillis()
        val wallet = Wallet(1L, "Cash", WalletType.CASH, 500_000L, 500_000L)
        val food = Category(1L, "Makanan", null, CategoryKind.EXPENSE)
        val bills = Category(2L, "Tagihan", null, CategoryKind.EXPENSE)

        val txs = listOf(
            TransactionWithDetails(
                transaction = Transaction(
                    id = 1L,
                    type = TransactionType.EXPENSE,
                    amountIdr = 300_000L,
                    sourceWalletId = 1L,
                    categoryId = 2L,
                    occurredAt = now
                ),
                sourceWallet = wallet,
                destinationWallet = null,
                category = bills,
                subCategory = null
            ),
            TransactionWithDetails(
                transaction = Transaction(
                    id = 2L,
                    type = TransactionType.EXPENSE,
                    amountIdr = 150_000L,
                    sourceWalletId = 1L,
                    occurredAt = now,
                    splits = listOf(
                        TransactionSplit(1L, 2L, 1L, amountIdr = 100_000L),
                        TransactionSplit(2L, 2L, 2L, amountIdr = 50_000L)
                    )
                ),
                sourceWallet = wallet,
                destinationWallet = null,
                category = null,
                subCategory = null
            ),
            TransactionWithDetails(
                transaction = Transaction(
                    id = 3L,
                    type = TransactionType.INCOME,
                    amountIdr = 2_000_000L,
                    sourceWalletId = 1L,
                    occurredAt = now
                ),
                sourceWallet = wallet,
                destinationWallet = null,
                category = null,
                subCategory = null
            )
        )

        val summary = ExpenseAnalyticsCalculator.compute(
            transactions = txs,
            categories = listOf(food, bills),
            period = AnalyticsPeriod.ALL,
            cycleStartMillis = now - 86_400_000L,
            cycleEndMillis = now + 86_400_000L
        )

        assertThat(summary.totalExpenseIdr).isEqualTo(450_000L)
        assertThat(summary.totalIncomeIdr).isEqualTo(2_000_000L)
        assertThat(summary.dailyPoints.last().incomeIdr).isEqualTo(2_000_000L)
        assertThat(summary.categorySlices.first().name).isEqualTo("Tagihan")
        assertThat(summary.categorySlices.first().amountIdr).isEqualTo(350_000L)
        assertThat(summary.categorySlices[1].name).isEqualTo("Makanan")
        assertThat(summary.categorySlices[1].amountIdr).isEqualTo(100_000L)
    }

    @Test
    fun exportDateRangeFilteringMatchesAllPresetsAndCustom() {
        val zone = ZoneId.of("Asia/Jakarta")
        val refDate = LocalDate.of(2026, 12, 16) // Rabu
        val wallet = Wallet(1L, "Cash", WalletType.CASH, 500_000L, 500_000L)
        fun txAt(id: Long, date: LocalDate): TransactionWithDetails = TransactionWithDetails(
            transaction = Transaction(
                id = id,
                type = TransactionType.EXPENSE,
                amountIdr = 10_000L,
                sourceWalletId = 1L,
                occurredAt = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            ),
            sourceWallet = wallet,
            destinationWallet = null,
            category = null,
            subCategory = null
        )

        val list = listOf(
            txAt(1L, LocalDate.of(2026, 12, 16)), // Hari ini (Rabu)
            txAt(2L, LocalDate.of(2026, 12, 14)), // Senin minggu ini
            txAt(3L, LocalDate.of(2026, 12, 2)),  // Bulan ini, minggu lalu
            txAt(4L, LocalDate.of(2026, 11, 20))  // Bulan lalu
        )

        assertThat(
            PortabilityParsers.filterTransactionsForExport(list, ExportDateFilter(ExportDateRangePreset.TODAY), refDate, zone)
                .map { it.transaction.id }
        ).containsExactly(1L)

        assertThat(
            PortabilityParsers.filterTransactionsForExport(list, ExportDateFilter(ExportDateRangePreset.THIS_WEEK), refDate, zone)
                .map { it.transaction.id }
        ).containsExactly(1L, 2L)

        assertThat(
            PortabilityParsers.filterTransactionsForExport(list, ExportDateFilter(ExportDateRangePreset.THIS_MONTH), refDate, zone)
                .map { it.transaction.id }
        ).containsExactly(1L, 2L, 3L)

        assertThat(
            PortabilityParsers.filterTransactionsForExport(list, ExportDateFilter(ExportDateRangePreset.ALL_TIME), refDate, zone)
                .map { it.transaction.id }
        ).containsExactly(1L, 2L, 3L, 4L)

        val customStart = LocalDate.of(2026, 11, 15).atStartOfDay(zone).toInstant().toEpochMilli()
        val customEnd = LocalDate.of(2026, 12, 5).atStartOfDay(zone).toInstant().toEpochMilli()
        assertThat(
            PortabilityParsers.filterTransactionsForExport(
                list,
                ExportDateFilter(ExportDateRangePreset.CUSTOM, customStart, customEnd),
                refDate,
                zone
            ).map { it.transaction.id }
        ).containsExactly(3L, 4L)
    }
}
