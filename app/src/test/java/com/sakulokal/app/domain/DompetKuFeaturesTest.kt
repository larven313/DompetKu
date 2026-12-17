package com.sakulokal.app.domain

import com.google.common.truth.Truth.assertThat
import com.sakulokal.app.domain.ai.AiAggregatePayloadBuilder
import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.ai.LocalFinancialSummaryGenerator
import com.sakulokal.app.domain.calculator.TransactionFilterEngine
import com.sakulokal.app.domain.formatter.NominalColorFormatter
import com.sakulokal.app.domain.formatter.NominalPolarity
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.DateFilterPreset
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletBrandIconResolver
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.service.IncomingRuleMatchResult
import com.sakulokal.app.service.NotificationRegexEvaluator
import com.sakulokal.app.service.NotificationSkipReason
import com.sakulokal.app.ui.drawer.PinSecurityHelper
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DompetKuFeaturesTest {

    @Test
    fun walletBrandResolverDetectsBrandsPrioritizesSpecificNamesAndSupportsManualOverride() {
        val shopee = WalletBrandIconResolver.resolve("ShopeePay Utama", WalletType.EWALLET)
        assertThat(shopee.brand?.id).isEqualTo("shopeepay")
        assertThat(shopee.badgeMonogram).isEqualTo("SP")

        val gopay = WalletBrandIconResolver.resolve("GoPay Harian", WalletType.EWALLET)
        assertThat(gopay.brand?.id).isEqualTo("gopay")

        val bca = WalletBrandIconResolver.resolve("BCA Operasional", WalletType.BANK)
        assertThat(bca.brand?.id).isEqualTo("bca")

        // "Blu by BCA Digital" harus menang dari keyword lebih pendek "bca"
        val blu = WalletBrandIconResolver.resolve("Blu by BCA Digital", WalletType.BANK)
        assertThat(blu.brand?.id).isEqualTo("blu")

        val bibit = WalletBrandIconResolver.resolve("Bibit Reksadana", WalletType.INVESTMENT)
        assertThat(bibit.brand?.id).isEqualTo("bibit")

        // Override manual brand untuk nama kustom
        val manualOverride = WalletBrandIconResolver.resolve(
            walletName = "Dompet Gaji Kantor",
            walletType = WalletType.BANK,
            explicitIconKey = "brand:mandiri"
        )
        assertThat(manualOverride.brand?.id).isEqualTo("mandiri")
        assertThat(manualOverride.badgeMonogram).isEqualTo("MDR")

        // Fallback tipe dompet saat nama kustom tidak cocok brand mana pun
        val customCash = WalletBrandIconResolver.resolve("Dompet Saku", WalletType.CASH)
        assertThat(customCash.brand).isNull()
        assertThat(customCash.fallbackType).isEqualTo(WalletType.CASH)
        assertThat(customCash.label).isEqualTo("Uang Tunai")
    }

    @Test
    fun nominalColorFormatterEnforcesGreenPlusRedMinusAndNeutralTransferRules() {
        val income = NominalColorFormatter.formatTransactionNominal(TransactionType.INCOME, 5_000_000L)
        assertThat(income.polarity).isEqualTo(NominalPolarity.POSITIVE)
        assertThat(income.text).isEqualTo("+Rp5.000.000")

        val collect = NominalColorFormatter.formatTransactionNominal(TransactionType.RECEIVABLE_COLLECT, 250_000L)
        assertThat(collect.polarity).isEqualTo(NominalPolarity.POSITIVE)
        assertThat(collect.text).isEqualTo("+Rp250.000")

        val expense = NominalColorFormatter.formatTransactionNominal(
            type = TransactionType.EXPENSE,
            amountIdr = 45_000L,
            interestOrFeeIdr = 2_500L
        )
        assertThat(expense.polarity).isEqualTo(NominalPolarity.NEGATIVE)
        assertThat(expense.text).isEqualTo("-Rp47.500")

        val transfer = NominalColorFormatter.formatTransactionNominal(TransactionType.TRANSFER, 1_000_000L)
        assertThat(transfer.polarity).isEqualTo(NominalPolarity.NEUTRAL)
        assertThat(transfer.text).isEqualTo("Rp1.000.000")
        assertThat(transfer.text.startsWith("+")).isFalse()
        assertThat(transfer.text.startsWith("-")).isFalse()

        val adjPlus = NominalColorFormatter.formatTransactionNominal(TransactionType.ADJUSTMENT, 15_000L)
        assertThat(adjPlus.polarity).isEqualTo(NominalPolarity.POSITIVE)
        assertThat(adjPlus.text).isEqualTo("+Rp15.000")

        val adjMinus = NominalColorFormatter.formatTransactionNominal(TransactionType.ADJUSTMENT, -15_000L)
        assertThat(adjMinus.polarity).isEqualTo(NominalPolarity.NEGATIVE)
        assertThat(adjMinus.text).isEqualTo("-Rp15.000")

        val hidden = NominalColorFormatter.formatTransactionNominal(
            type = TransactionType.INCOME,
            amountIdr = 5_000_000L,
            hideBalance = true
        )
        assertThat(hidden.polarity).isEqualTo(NominalPolarity.POSITIVE)
        assertThat(hidden.text).isEqualTo("Rp••••••")
    }

    @Test
    fun allTimeTransactionFilterIncludesMultiYearHistoryAndCombinesWithTypeAndCategory() {
        val zone = ZoneId.of("Asia/Jakarta")
        val wallet = Wallet(1L, "BCA", WalletType.BANK, 1_000_000L, 1_000_000L)
        val foodCat = Category(10L, "Makanan & Minuman", null, CategoryKind.EXPENSE)
        val salaryCat = Category(20L, "Gaji", null, CategoryKind.INCOME)

        fun txAtYear(id: Long, year: Int, type: TransactionType, category: Category, note: String): TransactionWithDetails {
            val ms = LocalDate.of(year, 5, 10).atStartOfDay(zone).toInstant().toEpochMilli()
            return TransactionWithDetails(
                transaction = Transaction(
                    id = id,
                    type = type,
                    amountIdr = 100_000L,
                    sourceWalletId = 1L,
                    categoryId = category.id,
                    occurredAt = ms,
                    note = note
                ),
                sourceWallet = wallet,
                destinationWallet = null,
                category = category,
                subCategory = null
            )
        }

        val items = listOf(
            txAtYear(1L, 2021, TransactionType.EXPENSE, foodCat, "Sarapan Lama"),
            txAtYear(2L, 2024, TransactionType.INCOME, salaryCat, "Bonus 2024"),
            txAtYear(3L, 2026, TransactionType.EXPENSE, foodCat, "Kopi Harian")
        )

        val nowMs = LocalDate.of(2026, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli()

        // Sepanjang Masa tanpa filter lain -> semua 3 tahun muncul
        val allTime = TransactionFilterEngine.filter(
            transactions = items,
            filter = TransactionFilter(datePreset = DateFilterPreset.ALL_TIME),
            nowMillis = nowMs,
            zoneId = zone
        )
        assertThat(allTime).hasSize(3)

        // Kombinasi Sepanjang Masa + Tipe EXPENSE + Kategori foodCat -> hanya 2021 & 2026
        val combined = TransactionFilterEngine.filter(
            transactions = items,
            filter = TransactionFilter(
                datePreset = DateFilterPreset.ALL_TIME,
                types = setOf(TransactionType.EXPENSE),
                categoryIds = setOf(10L),
                query = "Kopi"
            ),
            nowMillis = nowMs,
            zoneId = zone
        )
        assertThat(combined.map { it.transaction.id }).containsExactly(3L)
    }

    @Test
    fun aiSummarySchedulerPolicyPreventsSameDayDuplicateAndCalculatesMidnightDelay() {
        val zone = ZoneId.of("Asia/Jakarta")
        val beforeMidnight = LocalDateTime.of(2026, 12, 15, 23, 45, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val delay = AiSummarySchedulerPolicy.millisUntilNextMidnight(beforeMidnight, zone)
        assertThat(delay).isEqualTo(15L * 60_000L)

        val todayKey = "2026-12-15"
        val existingToday = AiSummaryRecord(
            cacheKey = "DAILY_MONTH",
            periodType = AiPeriodType.MONTH,
            rangeStartMillis = 1L,
            rangeEndMillis = 2L,
            overviewSummary = "Ringkasan bulan ini",
            mostExtravagantPoint = "Makanan",
            mostFrugalPoint = "Transportasi",
            whatToKeepPoint = "Tabungan rutin",
            whatToChangePoint = "Kurangi jajan",
            isAiGenerated = true,
            updatedAtMillis = beforeMidnight,
            updatedDateKey = todayKey
        )

        assertThat(AiSummarySchedulerPolicy.shouldAutoRefreshDaily(null, todayKey)).isTrue()
        assertThat(AiSummarySchedulerPolicy.shouldAutoRefreshDaily(existingToday, todayKey)).isFalse()
        assertThat(AiSummarySchedulerPolicy.shouldAutoRefreshDaily(existingToday, "2026-12-16")).isTrue()
    }

    @Test
    fun aiAggregatePayloadScrubsSensitiveDigitsAndLocalGeneratorProducesFourStructuredPoints() {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = LocalDateTime.of(2026, 12, 15, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val wallet = Wallet(1L, "BCA", WalletType.BANK, 2_000_000L, 2_000_000L)
        val food = Category(1L, "Makanan & Minuman", null, CategoryKind.EXPENSE)
        val transport = Category(2L, "Transportasi", null, CategoryKind.EXPENSE)

        assertThat(AiAggregatePayloadBuilder.sanitizeLabel("Transfer Rek 1234567890"))
            .isEqualTo("Transfer Rek ***")

        val txs = listOf(
            TransactionWithDetails(
                transaction = Transaction(
                    id = 1L,
                    type = TransactionType.EXPENSE,
                    amountIdr = 400_000L,
                    sourceWalletId = 1L,
                    categoryId = 1L,
                    occurredAt = now,
                    merchantName = "Resto Rek 987654321"
                ),
                sourceWallet = wallet,
                destinationWallet = null,
                category = food,
                subCategory = null
            ),
            TransactionWithDetails(
                transaction = Transaction(
                    id = 2L,
                    type = TransactionType.EXPENSE,
                    amountIdr = 50_000L,
                    sourceWalletId = 1L,
                    categoryId = 2L,
                    occurredAt = now,
                    merchantName = "KRL Commuter"
                ),
                sourceWallet = wallet,
                destinationWallet = null,
                category = transport,
                subCategory = null
            )
        )

        val bounds = AiSummarySchedulerPolicy.resolvePeriodBounds(AiPeriodType.MONTH, nowMillis = now, zoneId = zone)
        val payload = AiAggregatePayloadBuilder.build(
            transactions = txs,
            categories = listOf(food, transport),
            budgetSummary = BudgetSummary(),
            periodType = AiPeriodType.MONTH,
            startMillis = bounds.first,
            endMillis = bounds.second,
            zoneId = zone
        )

        assertThat(payload.totalExpenseIdr).isEqualTo(450_000L)
        assertThat(payload.topMerchants.first().label).doesNotContain("987654321")
        assertThat(payload.topMerchants.first().label).contains("***")

        val generated = LocalFinancialSummaryGenerator.generate(payload, nowMillis = now, zoneId = zone)
        assertThat(generated.overviewSummary).isNotEmpty()
        assertThat(generated.mostExtravagantPoint).contains("Makanan & Minuman")
        assertThat(generated.mostFrugalPoint).contains("Transportasi")
        assertThat(generated.whatToKeepPoint).isNotEmpty()
        assertThat(generated.whatToChangePoint).isNotEmpty()
    }

    @Test
    fun notificationRegexEvaluatorAndPinSecurityWorkOffline() {
        val rule = NotificationRuleItem(
            id = 1L,
            ruleName = "QRIS BCA",
            packageName = "com.bca",
            appDisplayName = "BCA Mobile",
            isEnabled = true,
            mode = NotificationMode.DRAFT_QUEUE,
            direction = TransactionType.EXPENSE,
            amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
            merchantRegex = """di\s+([A-Za-z0-9\s]+)$""",
            keywordTriggers = listOf("berhasil", "QRIS")
        )
        val preview = NotificationRegexEvaluator.evaluate(
            rule = rule,
            title = "BCA Mobile",
            content = "Pembayaran QRIS berhasil Rp 75.500 di Kopi Kenangan"
        )
        assertThat(preview).isNotNull()
        assertThat(preview!!.amountIdr).isEqualTo(75_500L)
        assertThat(preview.merchant).isEqualTo("Kopi Kenangan")

        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashPin("123456", salt)
        assertThat(PinSecurityHelper.verifyPin("123456", salt, hash)).isTrue()
        assertThat(PinSecurityHelper.verifyPin("654321", salt, hash)).isFalse()
    }

    @Test
    fun byondBsiAndShopeePayNotificationEvaluationSupportsGmailAndRejectsPromos() {
        assertThat(WalletBrandIconResolver.detectBrandFromName("BYOND by BSI")?.id).isEqualTo("bsi")

        val byondRule = NotificationRuleItem(
            id = 2L,
            ruleName = "BYOND by BSI Keluar",
            packageName = "id.co.bankbsi.byond, com.bsi.superapp, com.google.android.gm",
            appDisplayName = "BYOND by BSI",
            isEnabled = true,
            mode = NotificationMode.DRAFT_QUEUE,
            direction = TransactionType.EXPENSE,
            amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
            merchantRegex = """(?:\bdi\b|\bke\b|\bkepada\b|Merchant[:\s]+)([A-Za-z0-9\s.&'-]{2,40})""",
            keywordTriggers = listOf("pembayaran", "transaksi", "qris", "transfer", "debit", "berhasil")
        )

        val gmailByondResult = NotificationRegexEvaluator.evaluateIncoming(
            rule = byondRule,
            packageName = "com.google.android.gm",
            title = "BYOND by BSI",
            content = "Transaksi Pembayaran QRIS MPM Kamu Berhasil\nBerikut merupakan detail transaksi anda :\nNominal Transaksi\nRp 105.000,00\nTanggal\n17 Des 2026"
        )
        assertThat(gmailByondResult).isInstanceOf(IncomingRuleMatchResult.Matched::class.java)
        val matchedByond = (gmailByondResult as IncomingRuleMatchResult.Matched).preview
        assertThat(matchedByond.amountIdr).isEqualTo(105_000L)
        assertThat(matchedByond.merchant).contains("QRIS MPM")

        val promoEmailResult = NotificationRegexEvaluator.evaluateIncoming(
            rule = byondRule,
            packageName = "com.google.android.gm",
            title = "Lazada",
            content = "Promo gajian diskon hingga Rp 150.000 checkout sekarang"
        )
        assertThat(promoEmailResult).isEqualTo(IncomingRuleMatchResult.Skipped(NotificationSkipReason.EMAIL_PROMO_FILTERED))

        val shopeeRule = NotificationRuleItem(
            id = 3L,
            ruleName = "ShopeePay Keluar",
            packageName = "com.shopee.id, com.shopeepay.id, com.google.android.gm",
            appDisplayName = "ShopeePay",
            isEnabled = true,
            mode = NotificationMode.DRAFT_QUEUE,
            direction = TransactionType.EXPENSE,
            amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
            merchantRegex = """(?:\bdi\b|\bke\b)\s+([A-Za-z0-9\s.&'-]{2,32})""",
            keywordTriggers = listOf("shopeepay", "pembayaran", "bayar", "berhasil")
        )
        val shopeeResult = NotificationRegexEvaluator.evaluateIncoming(
            rule = shopeeRule,
            packageName = "com.shopeepay.id",
            title = "ShopeePay",
            content = "Pembayaran ShopeePay Rp 42.500 di Alfamart berhasil"
        )
        assertThat(shopeeResult).isInstanceOf(IncomingRuleMatchResult.Matched::class.java)
        val matchedShopee = (shopeeResult as IncomingRuleMatchResult.Matched).preview
        assertThat(matchedShopee.amountIdr).isEqualTo(42_500L)
        assertThat(matchedShopee.merchant).isEqualTo("Alfamart")
    }
}
