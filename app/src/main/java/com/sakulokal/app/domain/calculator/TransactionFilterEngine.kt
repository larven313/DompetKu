package com.sakulokal.app.domain.calculator

import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.DateFilterPreset
import com.sakulokal.app.domain.model.TransactionFilter
import com.sakulokal.app.domain.model.TransactionWithDetails
import java.time.LocalDate
import java.time.ZoneId

object TransactionFilterEngine {

    fun filter(
        transactions: List<TransactionWithDetails>,
        filter: TransactionFilter,
        cycleStartDay: Int = 1,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<TransactionWithDetails> {
        val today = LocalDate.now(zoneId)
        val (effectiveStart, effectiveEnd) = when (filter.datePreset) {
            DateFilterPreset.LAST_1_DAY -> {
                today.atStartOfDay(zoneId).toInstant().toEpochMilli() to nowMillis
            }
            DateFilterPreset.LAST_1_WEEK -> {
                today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli() to nowMillis
            }
            DateFilterPreset.LAST_1_MONTH -> {
                today.minusMonths(1).atStartOfDay(zoneId).toInstant().toEpochMilli() to nowMillis
            }
            DateFilterPreset.CYCLE -> {
                IndonesianFormatters.currentCycleBounds(cycleStartDay, referenceDate = today, zoneId = zoneId)
            }
            DateFilterPreset.ALL_TIME -> {
                null to null
            }
            DateFilterPreset.CUSTOM -> {
                filter.startDateMillis to filter.endDateMillis
            }
        }

        val q = filter.query.trim().lowercase()
        return transactions.filter { item ->
            val tx = item.transaction
            val matchesQuery = q.isEmpty() ||
                tx.merchantName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                (tx.receiptCode?.lowercase()?.contains(q) == true) ||
                (item.category?.name?.lowercase()?.contains(q) == true) ||
                (item.subCategory?.name?.lowercase()?.contains(q) == true) ||
                item.sourceWallet.name.lowercase().contains(q) ||
                tx.tags.any { it.lowercase().contains(q) }

            val matchesDateStart = effectiveStart == null || tx.occurredAt >= effectiveStart
            val matchesDateEnd = effectiveEnd == null || tx.occurredAt <= effectiveEnd
            val matchesType = filter.types.isEmpty() || tx.type in filter.types
            val matchesWallet = filter.walletIds.isEmpty() ||
                tx.sourceWalletId in filter.walletIds ||
                (tx.destinationWalletId != null && tx.destinationWalletId in filter.walletIds)
            val matchesCategory = filter.categoryIds.isEmpty() ||
                tx.categoryId in filter.categoryIds ||
                tx.subCategoryId in filter.categoryIds ||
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
}
