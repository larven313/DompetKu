package com.sakulokal.app.domain

import com.google.common.truth.Truth.assertThat
import com.sakulokal.app.domain.calculator.MiniCalculator
import com.sakulokal.app.domain.calculator.RecurringScheduleCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.RecurrenceFrequency
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MiniCalculatorAndFormattersTest {

    @Test
    fun miniCalculatorEvaluatesOperatorPrecedenceUsingLong() {
        val result = MiniCalculator.evaluateToLong("25.000*2+15.000-5.000")
        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).isEqualTo(60_000L)
    }

    @Test
    fun miniCalculatorFormatsLiveRupiahSeparatorsWhileTyping() {
        assertThat(MiniCalculator.formatLiveExpressionDisplay("")).isEqualTo("Rp. 0")
        assertThat(MiniCalculator.formatLiveExpressionDisplay("50000")).isEqualTo("Rp. 50.000")
        assertThat(MiniCalculator.formatLiveExpressionDisplay("25000*2+5000")).isEqualTo("Rp. 25.000 × 2 + Rp. 5.000")
        assertThat(MiniCalculator.formatLiveExpressionDisplay("100000/4-5000")).isEqualTo("Rp. 100.000 ÷ 4 - Rp. 5.000")
    }

    @Test
    fun miniCalculatorRejectsDivisionByZero() {
        val result = MiniCalculator.evaluateToLong("100000/0")
        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun currencyFormatterFormatsIndonesianRupiahWithoutDecimals() {
        assertThat(IndonesianFormatters.formatRupiah(1_250_000L)).isEqualTo("Rp1.250.000")
        assertThat(IndonesianFormatters.formatRupiah(-45_000L)).isEqualTo("-Rp45.000")
        assertThat(IndonesianFormatters.formatRupiah(500_000L, showPlusSign = true)).isEqualTo("+Rp500.000")
    }

    @Test
    fun paydayCycleBoundsHandlesCustomStartDay25() {
        val zone = ZoneId.of("Asia/Jakarta")
        val ref = LocalDate.of(2026, 12, 14)
        val (startMillis, endMillis) = IndonesianFormatters.currentCycleBounds(
            cycleStartDay = 25,
            referenceDate = ref,
            zoneId = zone
        )
        assertThat(IndonesianFormatters.formatDate(startMillis, zone)).contains("25 Nov 2026")
        assertThat(IndonesianFormatters.formatDate(endMillis, zone)).contains("24 Des 2026")
    }

    @Test
    fun recurringScheduleCalculatesCustomEvery14Days() {
        val zone = ZoneId.of("Asia/Jakarta")
        val base = LocalDate.of(2026, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val next = RecurringScheduleCalculator.computeNextOccurrence(
            fromEpochMillis = base,
            frequency = RecurrenceFrequency.CUSTOM,
            customIntervalValue = 14,
            customIntervalUnit = CustomIntervalUnit.DAYS,
            zoneId = zone
        )
        val nextDate = Instant.ofEpochMilli(next).atZone(zone).toLocalDate()
        assertThat(nextDate).isEqualTo(LocalDate.of(2026, 12, 15))
    }
}
