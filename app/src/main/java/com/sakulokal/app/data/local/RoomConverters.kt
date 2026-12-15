package com.sakulokal.app.data.local

import androidx.room.TypeConverter
import com.sakulokal.app.domain.model.AiPeriodType
import com.sakulokal.app.domain.model.BudgetBucket
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.DebtDirection
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.WalletType

class RoomConverters {
    @TypeConverter
    fun fromAiPeriodType(value: AiPeriodType): String = value.name

    @TypeConverter
    fun toAiPeriodType(value: String): AiPeriodType = AiPeriodType.valueOf(value)

    @TypeConverter
    fun fromWalletType(value: WalletType): String = value.name

    @TypeConverter
    fun toWalletType(value: String): WalletType = WalletType.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromInputSource(value: InputSource): String = value.name

    @TypeConverter
    fun toInputSource(value: String): InputSource = InputSource.valueOf(value)

    @TypeConverter
    fun fromCategoryKind(value: CategoryKind): String = value.name

    @TypeConverter
    fun toCategoryKind(value: String): CategoryKind = CategoryKind.valueOf(value)

    @TypeConverter
    fun fromBudgetBucket(value: BudgetBucket): String = value.name

    @TypeConverter
    fun toBudgetBucket(value: String): BudgetBucket = BudgetBucket.valueOf(value)

    @TypeConverter
    fun fromRecurrenceFrequency(value: RecurrenceFrequency): String = value.name

    @TypeConverter
    fun toRecurrenceFrequency(value: String): RecurrenceFrequency = RecurrenceFrequency.valueOf(value)

    @TypeConverter
    fun fromCustomIntervalUnit(value: CustomIntervalUnit): String = value.name

    @TypeConverter
    fun toCustomIntervalUnit(value: String): CustomIntervalUnit = CustomIntervalUnit.valueOf(value)

    @TypeConverter
    fun fromDebtDirection(value: DebtDirection): String = value.name

    @TypeConverter
    fun toDebtDirection(value: String): DebtDirection = DebtDirection.valueOf(value)

    @TypeConverter
    fun fromNotificationMode(value: NotificationMode): String = value.name

    @TypeConverter
    fun toNotificationMode(value: String): NotificationMode = NotificationMode.valueOf(value)

    @TypeConverter
    fun fromStringList(list: List<String>): String =
        list.joinToString(separator = "\u001F")

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else raw.split("\u001F").filter { it.isNotBlank() }
}
