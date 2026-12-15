package com.sakulokal.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sakulokal.app.domain.model.BudgetBucket
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.DebtDirection
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.TransactionType

@Entity(
    tableName = "product_catalog_items",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["defaultCategoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["defaultCategoryId"]),
        Index(value = ["productName"])
    ]
)
data class ProductCatalogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val barcode: String,
    val productName: String,
    val lastPriceIdr: Long,
    val unitLabel: String = "pcs",
    val defaultCategoryId: Long? = null,
    val merchantHint: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notification_rules",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["defaultWalletId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["defaultCategoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["packageName", "isEnabled"]),
        Index(value = ["defaultWalletId"]),
        Index(value = ["defaultCategoryId"])
    ]
)
data class NotificationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ruleName: String,
    val packageName: String,
    val appDisplayName: String,
    val isEnabled: Boolean = true,
    val mode: NotificationMode = NotificationMode.DRAFT_QUEUE,
    val direction: TransactionType,
    val amountRegex: String,
    val merchantRegex: String? = null,
    val feeRegex: String? = null,
    val keywordTriggers: List<String> = emptyList(),
    val defaultWalletId: Long? = null,
    val defaultCategoryId: Long? = null,
    val priority: Int = 0
)

@Entity(
    tableName = "notification_logs",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchedTransactionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["contentHash", "receivedAt"]),
        Index(value = ["packageName", "receivedAt"]),
        Index(value = ["matchedTransactionId"])
    ]
)
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val title: String,
    val content: String,
    val contentHash: String,
    val parsedAmountIdr: Long? = null,
    val parsedDirection: TransactionType? = null,
    val matchedTransactionId: Long? = null,
    val status: String,
    val receivedAt: Long
)

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["categoryId", "periodKey"], unique = true),
        Index(value = ["periodKey"])
    ]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val categoryId: Long?,
    val periodKey: String,
    val limitIdr: Long,
    val rolloverEnabled: Boolean = false,
    val rolloverCarryoverIdr: Long = 0L,
    val warningThresholdPercent: Int = 80
)

@Entity(
    tableName = "budget_allocation_templates",
    indices = [Index(value = ["bucket"], unique = true)]
)
data class BudgetAllocationTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bucket: BudgetBucket,
    val percentage: Int
)

@Entity(
    tableName = "recurring_bills",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["nextDueAt", "isActive"]),
        Index(value = ["walletId"]),
        Index(value = ["categoryId"])
    ]
)
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val type: TransactionType,
    val amountIdr: Long,
    val interestOrFeeIdr: Long = 0L,
    val walletId: Long,
    val destinationWalletId: Long? = null,
    val categoryId: Long? = null,
    val subCategoryId: Long? = null,
    val frequency: RecurrenceFrequency,
    val customIntervalValue: Int = 1,
    val customIntervalUnit: CustomIntervalUnit = CustomIntervalUnit.MONTHS,
    val nextDueAt: Long,
    val reminderDaysBefore: Int = 2,
    val autoCreateTransaction: Boolean = true,
    val note: String = "",
    val isActive: Boolean = true
)

@Entity(
    tableName = "savings_goals",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedWalletId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["linkedWalletId"])]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val targetAmountIdr: Long,
    val currentAmountIdr: Long = 0L,
    val targetDateMillis: Long,
    val linkedWalletId: Long? = null,
    val isCompleted: Boolean = false
)

@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["direction", "isSettled"]),
        Index(value = ["walletId"]),
        Index(value = ["dueDateMillis"])
    ]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val direction: DebtDirection,
    val counterpartyName: String,
    val principalIdr: Long,
    val remainingPrincipalIdr: Long,
    val walletId: Long,
    val dueDateMillis: Long? = null,
    val note: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["debtId"]),
        Index(value = ["transactionId"])
    ]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val debtId: Long,
    val transactionId: Long,
    val principalPaidIdr: Long,
    val interestOrFeePaidIdr: Long,
    val paidAt: Long
)
