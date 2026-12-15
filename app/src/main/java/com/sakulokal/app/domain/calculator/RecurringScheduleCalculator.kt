package com.sakulokal.app.domain.calculator

import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.RecurrenceFrequency
import java.time.Instant
import java.time.ZoneId

object RecurringScheduleCalculator {
    fun computeNextOccurrence(
        fromEpochMillis: Long,
        frequency: RecurrenceFrequency,
        customIntervalValue: Int = 1,
        customIntervalUnit: CustomIntervalUnit = CustomIntervalUnit.MONTHS,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val safeValue = customIntervalValue.coerceAtLeast(1).toLong()
        val zoned = Instant.ofEpochMilli(fromEpochMillis).atZone(zoneId)
        val next = when (frequency) {
            RecurrenceFrequency.DAILY -> zoned.plusDays(1)
            RecurrenceFrequency.WEEKLY -> zoned.plusWeeks(1)
            RecurrenceFrequency.MONTHLY -> zoned.plusMonths(1)
            RecurrenceFrequency.YEARLY -> zoned.plusYears(1)
            RecurrenceFrequency.CUSTOM -> when (customIntervalUnit) {
                CustomIntervalUnit.DAYS -> zoned.plusDays(safeValue)
                CustomIntervalUnit.WEEKS -> zoned.plusWeeks(safeValue)
                CustomIntervalUnit.MONTHS -> zoned.plusMonths(safeValue)
                CustomIntervalUnit.YEARS -> zoned.plusYears(safeValue)
            }
        }
        return next.toInstant().toEpochMilli()
    }
}
