package com.sakulokal.app.domain.formatter

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object IndonesianFormatters {
    private val indonesiaLocale = Locale("id", "ID")

    private val idrSymbols = DecimalFormatSymbols(indonesiaLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val idrFormatter = DecimalFormat("#,##0", idrSymbols)
    private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", indonesiaLocale)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", indonesiaLocale)

    fun formatRupiah(amountIdr: Long, showPlusSign: Boolean = false): String {
        val absFormatted = idrFormatter.format(abs(amountIdr))
        return when {
            amountIdr < 0L -> "-Rp$absFormatted"
            amountIdr > 0L && showPlusSign -> "+Rp$absFormatted"
            else -> "Rp$absFormatted"
        }
    }

    fun formatForeignAmount(currencyCode: String, amountMinor: Long): String {
        val formatted = idrFormatter.format(abs(amountMinor))
        val prefix = if (amountMinor < 0L) "-" else ""
        return "$prefix$currencyCode $formatted"
    }

    fun formatDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        return localDate.format(dateFormatter)
    }

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return zoned.format(dateTimeFormatter)
    }

    /**
     * Menghitung batas awal dan akhir siklus gajian (inklusif) berdasarkan tanggal mulai siklus (1..28).
     */
    fun currentCycleBounds(
        cycleStartDay: Int,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        val safeDay = cycleStartDay.coerceIn(1, 28)
        val startDate = if (referenceDate.dayOfMonth >= safeDay) {
            referenceDate.withDayOfMonth(safeDay)
        } else {
            referenceDate.minusMonths(1).withDayOfMonth(safeDay)
        }
        val endDateExclusive = startDate.plusMonths(1)
        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        return startMillis to endMillis
    }
}
