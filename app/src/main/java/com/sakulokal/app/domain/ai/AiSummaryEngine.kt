package com.sakulokal.app.domain.ai

import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.BudgetAllocationStatus
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class AiCategoryStat(
    val categoryName: String,
    val totalIdr: Long,
    val sharePercent: Float,
    val transactionCount: Int
)

data class AiMerchantStat(
    val label: String,
    val totalIdr: Long,
    val transactionCount: Int
)

/**
 * Payload agregat yang dikirim ke Gemini API: strictly tanpa nomor rekening, PIN, maupun teks notifikasi mentah.
 */
data class AiAggregatePayload(
    val periodType: AiPeriodType,
    val periodLabel: String,
    val rangeStartMillis: Long,
    val rangeEndMillis: Long,
    val totalIncomeIdr: Long,
    val totalExpenseIdr: Long,
    val previousExpenseIdr: Long,
    val expenseDeltaPercent: Float?,
    val transactionCount: Int,
    val categories: List<AiCategoryStat>,
    val topMerchants: List<AiMerchantStat>,
    val overBudgetCategories: List<String>,
    val savingsRatePercent: Float?
) {
    fun toAnonymizedPromptJson(): String {
        val catArr = JSONArray().apply {
            categories.take(8).forEach { stat ->
                put(
                    JSONObject().apply {
                        put("category", stat.categoryName)
                        put("totalIdr", stat.totalIdr)
                        put("sharePercent", (stat.sharePercent * 10f).roundToInt() / 10f)
                        put("txCount", stat.transactionCount)
                    }
                )
            }
        }
        val merchantArr = JSONArray().apply {
            topMerchants.take(6).forEach { m ->
                put(
                    JSONObject().apply {
                        put("label", m.label)
                        put("totalIdr", m.totalIdr)
                        put("txCount", m.transactionCount)
                    }
                )
            }
        }
        return JSONObject().apply {
            put("period", periodLabel)
            put("totalIncomeIdr", totalIncomeIdr)
            put("totalExpenseIdr", totalExpenseIdr)
            put("previousPeriodExpenseIdr", previousExpenseIdr)
            if (expenseDeltaPercent != null) put("expenseDeltaPercent", expenseDeltaPercent.roundToInt())
            if (savingsRatePercent != null) put("savingsRatePercent", savingsRatePercent.roundToInt())
            put("transactionCount", transactionCount)
            put("expenseByCategory", catArr)
            put("topMerchantSummaries", merchantArr)
            put("overBudgetCategories", JSONArray(overBudgetCategories))
        }.toString()
    }
}

object AiSummarySchedulerPolicy {
    private val dateKeyFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun cacheKeyFor(
        periodType: AiPeriodType,
        customStartMillis: Long = 0L,
        customEndMillis: Long = 0L
    ): String = when (periodType) {
        AiPeriodType.TODAY -> AiPeriodType.TODAY.cacheKeyPrefix
        AiPeriodType.WEEK -> AiPeriodType.WEEK.cacheKeyPrefix
        AiPeriodType.MONTH -> AiPeriodType.MONTH.cacheKeyPrefix
        AiPeriodType.CUSTOM -> "${AiPeriodType.CUSTOM.cacheKeyPrefix}_${customStartMillis}_${customEndMillis}"
    }

    fun dateKeyFor(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().format(dateKeyFormatter)

    /**
     * Menghitung delay menuju tepat pukul 00:00:00 hari berikutnya pada zona waktu lokal.
     */
    fun millisUntilNextMidnight(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val nextMidnight = zoned.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return (nextMidnight - nowMillis).coerceAtLeast(1_000L)
    }

    /**
     * Menjaga stabilitas cache harian:
     * Jika ringkasan untuk tanggal hari ini sudah ada di SQLite, jangan memanggil API lagi.
     */
    fun shouldAutoRefreshDaily(
        existing: AiSummaryRecord?,
        todayDateKey: String
    ): Boolean {
        if (existing == null) return true
        return existing.updatedDateKey != todayDateKey
    }

    fun resolvePeriodBounds(
        periodType: AiPeriodType,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return when (periodType) {
            AiPeriodType.TODAY -> {
                val start = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
                start to nowMillis
            }
            AiPeriodType.WEEK -> {
                val start = today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
                start to nowMillis
            }
            AiPeriodType.MONTH -> {
                val start = today.withDayOfMonth(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                start to nowMillis
            }
            AiPeriodType.CUSTOM -> {
                val s = customStartMillis ?: today.minusDays(14).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val e = customEndMillis ?: nowMillis
                minOf(s, e) to maxOf(s, e)
            }
        }
    }
}

object AiAggregatePayloadBuilder {
    private val sensitiveDigitSequence = Regex("""\b\d{6,}\b""")

    fun sanitizeLabel(raw: String): String {
        return raw
            .replace(sensitiveDigitSequence, "***")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(40)
    }

    fun build(
        transactions: List<TransactionWithDetails>,
        categories: List<Category>,
        budgetSummary: BudgetSummary,
        periodType: AiPeriodType,
        startMillis: Long,
        endMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AiAggregatePayload {
        val catMap = categories.associateBy { it.id }
        val spanMillis = (endMillis - startMillis).coerceAtLeast(86_400_000L)
        val prevEnd = startMillis - 1L
        val prevStart = prevEnd - spanMillis

        val active = transactions.filter { !it.transaction.isDraft && it.transaction.deletedAt == null }
        val currentTxs = active.filter { it.transaction.occurredAt in startMillis..endMillis }
        val prevTxs = active.filter { it.transaction.occurredAt in prevStart..prevEnd }

        var totalIncome = 0L
        var totalExpense = 0L
        var prevExpense = 0L

        val categoryTotals = linkedMapOf<String, Pair<Long, Int>>()
        val merchantTotals = linkedMapOf<String, Pair<Long, Int>>()

        for (item in prevTxs) {
            val tx = item.transaction
            when (tx.type) {
                TransactionType.EXPENSE -> prevExpense += tx.amountIdr + tx.interestOrFeeIdr
                TransactionType.DEBT_REPAY, TransactionType.TRANSFER -> prevExpense += tx.interestOrFeeIdr
                else -> Unit
            }
        }

        for (item in currentTxs) {
            val tx = item.transaction
            when (tx.type) {
                TransactionType.INCOME -> totalIncome += tx.amountIdr
                TransactionType.EXPENSE -> {
                    val amt = tx.amountIdr + tx.interestOrFeeIdr
                    totalExpense += amt
                    if (tx.splits.isNotEmpty()) {
                        tx.splits.forEach { sp ->
                            val cName = catMap[sp.categoryId]?.name ?: "Lainnya"
                            val prev = categoryTotals[cName] ?: (0L to 0)
                            categoryTotals[cName] = (prev.first + sp.amountIdr) to (prev.second + 1)
                        }
                    } else {
                        val cName = item.category?.name ?: tx.categoryId?.let { catMap[it]?.name } ?: "Tanpa Kategori"
                        val prev = categoryTotals[cName] ?: (0L to 0)
                        categoryTotals[cName] = (prev.first + amt) to (prev.second + 1)
                    }
                    val label = sanitizeLabel(
                        tx.merchantName.ifBlank { item.subCategory?.name ?: item.category?.name ?: "Pengeluaran" }
                    ).ifBlank { "Pengeluaran" }
                    val prevM = merchantTotals[label] ?: (0L to 0)
                    merchantTotals[label] = (prevM.first + amt) to (prevM.second + 1)
                }
                TransactionType.DEBT_REPAY, TransactionType.TRANSFER -> {
                    if (tx.interestOrFeeIdr > 0L) {
                        totalExpense += tx.interestOrFeeIdr
                        val prev = categoryTotals["Biaya Admin & Bunga"] ?: (0L to 0)
                        categoryTotals["Biaya Admin & Bunga"] = (prev.first + tx.interestOrFeeIdr) to (prev.second + 1)
                    }
                }
                else -> Unit
            }
        }

        val sortedCats = categoryTotals.entries
            .sortedByDescending { it.value.first }
            .map { (name, pair) ->
                val pct = if (totalExpense > 0L) (pair.first.toFloat() / totalExpense.toFloat()) * 100f else 0f
                AiCategoryStat(name, pair.first, pct, pair.second)
            }

        val sortedMerchants = merchantTotals.entries
            .sortedByDescending { it.value.first }
            .map { (label, pair) -> AiMerchantStat(label, pair.first, pair.second) }

        val deltaPercent = if (prevExpense > 0L) {
            ((totalExpense - prevExpense).toFloat() / prevExpense.toFloat()) * 100f
        } else null

        val overBudget = budgetSummary.items
            .filter { it.status == BudgetAllocationStatus.MELEBIHI }
            .map { it.allocation.name }

        val savingsRate = if (totalIncome > 0L) {
            (((totalIncome - totalExpense).toFloat() / totalIncome.toFloat()) * 100f)
        } else null

        val periodLabel = when (periodType) {
            AiPeriodType.TODAY -> "Hari Ini"
            AiPeriodType.WEEK -> "Minggu Ini (7 Hari)"
            AiPeriodType.MONTH -> "Bulan Ini"
            AiPeriodType.CUSTOM -> "${IndonesianFormatters.formatDate(startMillis, zoneId)} - ${IndonesianFormatters.formatDate(endMillis, zoneId)}"
        }

        return AiAggregatePayload(
            periodType = periodType,
            periodLabel = periodLabel,
            rangeStartMillis = startMillis,
            rangeEndMillis = endMillis,
            totalIncomeIdr = totalIncome,
            totalExpenseIdr = totalExpense,
            previousExpenseIdr = prevExpense,
            expenseDeltaPercent = deltaPercent,
            transactionCount = currentTxs.size,
            categories = sortedCats,
            topMerchants = sortedMerchants,
            overBudgetCategories = overBudget,
            savingsRatePercent = savingsRate
        )
    }
}

object LocalFinancialSummaryGenerator {

    fun generate(
        payload: AiAggregatePayload,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AiSummaryRecord {
        val todayKey = AiSummarySchedulerPolicy.dateKeyFor(nowMillis, zoneId)
        val cacheKey = AiSummarySchedulerPolicy.cacheKeyFor(
            periodType = payload.periodType,
            customStartMillis = payload.rangeStartMillis,
            customEndMillis = payload.rangeEndMillis
        )

        if (payload.totalExpenseIdr == 0L && payload.totalIncomeIdr == 0L) {
            return AiSummaryRecord(
                cacheKey = cacheKey,
                periodType = payload.periodType,
                rangeStartMillis = payload.rangeStartMillis,
                rangeEndMillis = payload.rangeEndMillis,
                overviewSummary = "Belum ada transaksi tercatat pada periode ${payload.periodLabel.lowercase()}. Catat pengeluaran atau pemasukan harian agar analisis pola belanja aktif secara otomatis.",
                mostExtravagantPoint = "Belum ada pos pengeluaran yang mendominasi pada periode ini.",
                mostFrugalPoint = "Pengeluaran masih Rp0 sehingga seluruh saldo tetap terjaga.",
                whatToKeepPoint = "Terus biasakan membuka DompetKu setelah bertransaksi agar pencatatan tetap disiplin.",
                whatToChangePoint = "Tambahkan catatan pengeluaran utama Anda atau aktifkan parser notifikasi m-banking.",
                isAiGenerated = false,
                updatedAtMillis = nowMillis,
                updatedDateKey = todayKey
            )
        }

        val topCat = payload.categories.firstOrNull()
        val secondCat = payload.categories.getOrNull(1)
        val smallestCat = payload.categories.lastOrNull()

        val deltaSentence = when {
            payload.expenseDeltaPercent == null -> ""
            payload.expenseDeltaPercent > 5f -> " Pengeluaran naik ${payload.expenseDeltaPercent.roundToInt()}% dibanding periode sebelumnya."
            payload.expenseDeltaPercent < -5f -> " Pengeluaran turun ${(-payload.expenseDeltaPercent).roundToInt()}% dibanding periode sebelumnya."
            else -> " Pengeluaran relatif stabil dibanding periode sebelumnya."
        }

        val savingsSentence = when {
            payload.totalIncomeIdr <= 0L -> ""
            (payload.savingsRatePercent ?: 0f) >= 20f -> " Sisa arus kas positif sebesar ${payload.savingsRatePercent?.roundToInt()}% dari pemasukan."
            (payload.savingsRatePercent ?: 0f) < 0f -> " Pengeluaran periode ini melebihi pemasukan tercatat."
            else -> " Arus kas masih positif dengan rasio sisa ${payload.savingsRatePercent?.roundToInt() ?: 0}%."
        }

        val overview = buildString {
            append("Total pengeluaran periode ${payload.periodLabel.lowercase()} mencapai ${IndonesianFormatters.formatRupiah(payload.totalExpenseIdr)}.")
            if (topCat != null) {
                append(" Pos terbesar berasal dari ${topCat.categoryName} (${topCat.sharePercent.roundToInt()}%).")
            }
            append(deltaSentence)
            append(savingsSentence)
        }.trim()

        val extravagant = if (topCat != null) {
            buildString {
                append("${topCat.categoryName} menjadi pengeluaran terbesar sebesar ${IndonesianFormatters.formatRupiah(topCat.totalIdr)} (${topCat.sharePercent.roundToInt()}%, ${topCat.transactionCount} transaksi).")
                if (secondCat != null) {
                    append(" Diikuti oleh ${secondCat.categoryName} sebesar ${IndonesianFormatters.formatRupiah(secondCat.totalIdr)}.")
                }
            }
        } else {
            "Belum ada transaksi pengeluaran yang tercatat pada periode ini."
        }

        val frugal = when {
            smallestCat != null && payload.categories.size > 1 ->
                "${smallestCat.categoryName} paling terkendali dengan total hanya ${IndonesianFormatters.formatRupiah(smallestCat.totalIdr)} (${smallestCat.sharePercent.roundToInt()}%)."
            payload.expenseDeltaPercent != null && payload.expenseDeltaPercent < 0f ->
                "Berhasil menekan total belanja turun ${(-payload.expenseDeltaPercent).roundToInt()}% dibanding periode sebelumnya."
            else ->
                "Tidak ada lonjakan transaksi kecil di luar kategori utama."
        }

        val keep = when {
            (payload.savingsRatePercent ?: 0f) >= 20f ->
                "Pertahankan rasio tabungan bersih ${payload.savingsRatePercent?.roundToInt()}% dan kebiasaan mencatat ${payload.transactionCount} transaksi secara rutin."
            payload.overBudgetCategories.isEmpty() && payload.totalExpenseIdr > 0L ->
                "Pertahankan kendali belanja agar seluruh pos anggaran tetap berada di bawah batas periode ini."
            else ->
                "Pertahankan kedisiplinan mencatat transaksi di hari yang sama agar pola kas selalu akurat."
        }

        val change = when {
            payload.overBudgetCategories.isNotEmpty() ->
                "Kurangi belanja pada pos yang melewati anggaran: ${payload.overBudgetCategories.joinToString(", ")}."
            topCat != null && topCat.sharePercent >= 40f ->
                "Evaluasi frekuensi ${topCat.categoryName} yang menyerap ${topCat.sharePercent.roundToInt()}% pengeluaran; tetapkan batas harian yang lebih ketat."
            (payload.expenseDeltaPercent ?: 0f) > 15f ->
                "Tekan pengeluaran impulsif minggu ini agar selisih kenaikan +${payload.expenseDeltaPercent?.roundToInt()}% kembali ke rata-rata."
            else ->
                "Sisihkan sebagian alokasi dari kategori terbesar ke pos tabungan atau investasi di awal siklus."
        }

        return AiSummaryRecord(
            cacheKey = cacheKey,
            periodType = payload.periodType,
            rangeStartMillis = payload.rangeStartMillis,
            rangeEndMillis = payload.rangeEndMillis,
            overviewSummary = overview,
            mostExtravagantPoint = extravagant,
            mostFrugalPoint = frugal,
            whatToKeepPoint = keep,
            whatToChangePoint = change,
            isAiGenerated = false,
            updatedAtMillis = nowMillis,
            updatedDateKey = todayKey
        )
    }

    fun answerQuestionOffline(question: String, payload: AiAggregatePayload): String {
        val q = question.trim().lowercase(Locale("id", "ID"))
        val topCat = payload.categories.firstOrNull()
        val topMerch = payload.topMerchants.firstOrNull()
        return when {
            q.contains("boros") || q.contains("terbesar") || q.contains("banyak") -> {
                if (topCat != null) {
                    "Pada periode ${payload.periodLabel.lowercase()}, pos paling besar adalah ${topCat.categoryName} senilai ${IndonesianFormatters.formatRupiah(topCat.totalIdr)} (${topCat.sharePercent.roundToInt()}%)." +
                        (topMerch?.let { " Transaksi terbanyak terkait '${it.label}' (${IndonesianFormatters.formatRupiah(it.totalIdr)})." } ?: "")
                } else {
                    "Belum ada data pengeluaran yang cukup pada periode ${payload.periodLabel.lowercase()}."
                }
            }
            q.contains("hemat") || q.contains("tabung") || q.contains("saran") || q.contains("ubah") -> {
                val cut10Pct = (topCat?.totalIdr ?: payload.totalExpenseIdr) / 10L
                val targetName = topCat?.categoryName ?: "pengeluaran utama"
                "Jika Anda memangkas 10% dari pos $targetName, Anda bisa menghemat sekitar ${IndonesianFormatters.formatRupiah(cut10Pct)} pada periode ini untuk dialihkan ke tabungan."
            }
            else -> {
                "Ringkasan ${payload.periodLabel}: Pemasukan ${IndonesianFormatters.formatRupiah(payload.totalIncomeIdr)}, Pengeluaran ${IndonesianFormatters.formatRupiah(payload.totalExpenseIdr)} (${payload.transactionCount} transaksi)." +
                    (topCat?.let { " Kategori utama: ${it.categoryName} (${it.sharePercent.roundToInt()}%)." } ?: "")
            }
        }
    }
}
