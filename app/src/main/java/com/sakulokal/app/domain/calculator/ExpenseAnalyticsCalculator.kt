package com.sakulokal.app.domain.calculator

import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AnalyticsPeriod(val label: String, val days: Int?) {
    CYCLE("Siklus Ini", null),
    LAST_7_DAYS("7 Hari", 7),
    LAST_30_DAYS("30 Hari", 30),
    ALL("Semua", null)
}

data class CategoryExpenseSlice(
    val categoryId: Long?,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val amountIdr: Long,
    val percentage: Float,
    val transactionCount: Int
)

enum class BarChartSeriesFilter(val label: String) {
    BOTH("Keduanya"),
    EXPENSE("Pengeluaran"),
    INCOME("Pemasukan")
}

data class DailyExpensePoint(
    val date: LocalDate,
    val shortLabel: String,
    val fullDateLabel: String,
    val amountIdr: Long,
    val incomeIdr: Long = 0L
)

data class ExpenseAnalyticsSummary(
    val totalExpenseIdr: Long,
    val totalIncomeIdr: Long = 0L,
    val averageDailyExpenseIdr: Long,
    val averageDailyIncomeIdr: Long = 0L,
    val transactionCount: Int,
    val topCategory: CategoryExpenseSlice?,
    val categorySlices: List<CategoryExpenseSlice>,
    val dailyPoints: List<DailyExpensePoint>,
    val topTransactions: List<TransactionWithDetails>
)

/**
 * Kalkulator analitik pengeluaran & pemasukan mengikuti kaidah Business Intelligence:
 * - Kategori diurutkan menurun (terbesar ke terkecil) agar mudah dibaca.
 * - Mengelompokkan pecahan split transaction secara akurat per kategori.
 * - Menyertakan biaya admin transfer & bunga cicilan sebagai komponen pengeluaran operasional.
 * - Menyediakan data harian pengeluaran maupun pemasukan untuk grafik batang pembanding.
 */
object ExpenseAnalyticsCalculator {

    private val shortFmt = DateTimeFormatter.ofPattern("dd/MM", Locale("id", "ID"))
    private val fullFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("id", "ID"))

    fun computeForRange(
        transactions: List<TransactionWithDetails>,
        categories: List<Category>,
        startMillis: Long,
        endMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): ExpenseAnalyticsSummary {
        val safeStart = minOf(startMillis, endMillis)
        val safeEnd = maxOf(startMillis, endMillis)
        val startDate = Instant.ofEpochMilli(safeStart).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(safeEnd).atZone(zoneId).toLocalDate()
        val span = (endDate.toEpochDay() - startDate.toEpochDay() + 1).toInt().coerceAtLeast(1)
        return computeScoped(
            transactions = transactions,
            categories = categories,
            startMillis = safeStart,
            endMillis = safeEnd,
            daySpan = span,
            anchorEndDate = endDate,
            isAllTime = false,
            zoneId = zoneId
        )
    }

    fun compute(
        transactions: List<TransactionWithDetails>,
        categories: List<Category>,
        period: AnalyticsPeriod,
        cycleStartMillis: Long,
        cycleEndMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): ExpenseAnalyticsSummary {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()

        val (startMillis, endMillis, daySpan) = when (period) {
            AnalyticsPeriod.CYCLE -> {
                val startD = Instant.ofEpochMilli(cycleStartMillis).atZone(zoneId).toLocalDate()
                val endD = today.coerceAtLeast(startD)
                val span = (endD.toEpochDay() - startD.toEpochDay() + 1).toInt().coerceAtLeast(1)
                Triple(cycleStartMillis, cycleEndMillis, span)
            }
            AnalyticsPeriod.LAST_7_DAYS -> {
                val startD = today.minusDays(6)
                Triple(
                    startD.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    nowMillis,
                    7
                )
            }
            AnalyticsPeriod.LAST_30_DAYS -> {
                val startD = today.minusDays(29)
                Triple(
                    startD.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    nowMillis,
                    30
                )
            }
            AnalyticsPeriod.ALL -> {
                Triple(0L, Long.MAX_VALUE, 30)
            }
        }

        return computeScoped(
            transactions = transactions,
            categories = categories,
            startMillis = startMillis,
            endMillis = endMillis,
            daySpan = daySpan,
            anchorEndDate = today,
            isAllTime = period == AnalyticsPeriod.ALL,
            zoneId = zoneId
        )
    }

    private fun computeScoped(
        transactions: List<TransactionWithDetails>,
        categories: List<Category>,
        startMillis: Long,
        endMillis: Long,
        daySpan: Int,
        anchorEndDate: LocalDate,
        isAllTime: Boolean,
        zoneId: ZoneId
    ): ExpenseAnalyticsSummary {
        val catMap = categories.associateBy { it.id }

        val scoped = transactions.filter { item ->
            val tx = item.transaction
            !tx.isDraft && tx.deletedAt == null && tx.occurredAt in startMillis..endMillis
        }

        data class MutableBucket(
            val categoryId: Long?,
            val name: String,
            val iconKey: String,
            val colorHex: Long,
            var amount: Long = 0L,
            var count: Int = 0
        )

        val buckets = linkedMapOf<String, MutableBucket>()
        val dailyExpenseTotals = linkedMapOf<LocalDate, Long>()
        val dailyIncomeTotals = linkedMapOf<LocalDate, Long>()
        var totalExpense = 0L
        var totalIncome = 0L
        val expenseTxs = mutableListOf<TransactionWithDetails>()

        fun addBucket(catId: Long?, name: String, iconKey: String, colorHex: Long, amount: Long) {
            if (amount <= 0L) return
            val key = "${catId ?: -1}_$name"
            val bucket = buckets.getOrPut(key) {
                MutableBucket(catId, name, iconKey, colorHex)
            }
            bucket.amount += amount
            bucket.count += 1
        }

        for (item in scoped) {
            val tx = item.transaction
            val txDate = Instant.ofEpochMilli(tx.occurredAt).atZone(zoneId).toLocalDate()

            when (tx.type) {
                TransactionType.INCOME -> {
                    totalIncome += tx.amountIdr
                    dailyIncomeTotals[txDate] = (dailyIncomeTotals[txDate] ?: 0L) + tx.amountIdr
                }
                TransactionType.EXPENSE -> {
                    val amt = tx.amountIdr + tx.interestOrFeeIdr
                    totalExpense += amt
                    expenseTxs.add(item)
                    dailyExpenseTotals[txDate] = (dailyExpenseTotals[txDate] ?: 0L) + amt

                    if (tx.splits.isNotEmpty()) {
                        tx.splits.forEach { sp ->
                            val c = catMap[sp.categoryId]
                            addBucket(
                                catId = c?.id,
                                name = c?.name ?: "Lainnya",
                                iconKey = c?.iconKey ?: "category",
                                colorHex = c?.colorHex ?: 0xFF64748BL,
                                amount = sp.amountIdr
                            )
                        }
                    } else {
                        val parentCat = item.category ?: tx.categoryId?.let { catMap[it] }
                        addBucket(
                            catId = parentCat?.id,
                            name = parentCat?.name ?: "Tanpa Kategori",
                            iconKey = parentCat?.iconKey ?: "category",
                            colorHex = parentCat?.colorHex ?: 0xFF64748BL,
                            amount = amt
                        )
                    }
                }
                TransactionType.DEBT_REPAY,
                TransactionType.TRANSFER -> {
                    if (tx.interestOrFeeIdr > 0L) {
                        totalExpense += tx.interestOrFeeIdr
                        expenseTxs.add(item)
                        dailyExpenseTotals[txDate] = (dailyExpenseTotals[txDate] ?: 0L) + tx.interestOrFeeIdr
                        addBucket(
                            catId = null,
                            name = "Biaya Admin & Bunga",
                            iconKey = "fee",
                            colorHex = 0xFF64748BL,
                            amount = tx.interestOrFeeIdr
                        )
                    }
                }
                else -> Unit
            }
        }

        val sortedSlices = buckets.values
            .sortedByDescending { it.amount }
            .map { b ->
                val pct = if (totalExpense > 0L) (b.amount.toFloat() / totalExpense.toFloat()) * 100f else 0f
                CategoryExpenseSlice(
                    categoryId = b.categoryId,
                    name = b.name,
                    iconKey = b.iconKey,
                    colorHex = b.colorHex,
                    amountIdr = b.amount,
                    percentage = pct,
                    transactionCount = b.count
                )
            }

        val allDates = (dailyExpenseTotals.keys + dailyIncomeTotals.keys).toSortedSet()

        // Bangun titik harian agar tren grafik konsisten dan mudah dibaca
        val dailyPoints = if (isAllTime) {
            allDates.toList()
                .takeLast(14)
                .map { d ->
                    DailyExpensePoint(
                        date = d,
                        shortLabel = d.format(shortFmt),
                        fullDateLabel = d.format(fullFmt),
                        amountIdr = dailyExpenseTotals[d] ?: 0L,
                        incomeIdr = dailyIncomeTotals[d] ?: 0L
                    )
                }
        } else {
            val daysToRender = daySpan.coerceIn(1, 14)
            (daysToRender - 1 downTo 0).map { offset ->
                val d = anchorEndDate.minusDays(offset.toLong())
                DailyExpensePoint(
                    date = d,
                    shortLabel = d.format(shortFmt),
                    fullDateLabel = d.format(fullFmt),
                    amountIdr = dailyExpenseTotals[d] ?: 0L,
                    incomeIdr = dailyIncomeTotals[d] ?: 0L
                )
            }
        }

        val actualDayCount = if (isAllTime) {
            allDates.size.coerceAtLeast(1)
        } else {
            daySpan.coerceAtLeast(1)
        }

        return ExpenseAnalyticsSummary(
            totalExpenseIdr = totalExpense,
            totalIncomeIdr = totalIncome,
            averageDailyExpenseIdr = totalExpense / actualDayCount,
            averageDailyIncomeIdr = totalIncome / actualDayCount,
            transactionCount = expenseTxs.size,
            topCategory = sortedSlices.firstOrNull(),
            categorySlices = sortedSlices,
            dailyPoints = dailyPoints,
            topTransactions = expenseTxs.sortedByDescending {
                if (it.transaction.type == TransactionType.EXPENSE) it.transaction.amountIdr + it.transaction.interestOrFeeIdr
                else it.transaction.interestOrFeeIdr
            }.take(8)
        )
    }
}
