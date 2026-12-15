package com.sakulokal.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sakulokal.app.domain.model.BudgetBucket
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.WalletType

@Entity(tableName = "app_preferences")
data class AppPreferenceEntity(
    @PrimaryKey val id: Int = 1,
    val onboardingCompleted: Boolean = false,
    val primaryCurrency: String = "IDR",
    val cycleStartDay: Int = 1,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val hideBalances: Boolean = false,
    val autoSaveHighConfidenceScan: Boolean = true,
    val defaultWalletId: Long? = null
)

@Entity(
    tableName = "wallets",
    indices = [
        Index(value = ["type"]),
        Index(value = ["isArchived", "sortOrder"])
    ]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: WalletType,
    val balanceIdr: Long,
    val initialBalanceIdr: Long,
    val creditLimitIdr: Long? = null,
    val billingCycleDay: Int? = null,
    val dueDay: Int? = null,
    val accountLabel: String? = null,
    val iconKey: String = "wallet",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["parentId"]),
        Index(value = ["kind"])
    ]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val parentId: Long? = null,
    val kind: CategoryKind,
    val budgetBucket: BudgetBucket = BudgetBucket.NEEDS,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF047857L,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceWalletId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["destinationWalletId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["subCategoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["occurredAt"]),
        Index(value = ["sourceWalletId"]),
        Index(value = ["destinationWalletId"]),
        Index(value = ["categoryId"]),
        Index(value = ["subCategoryId"]),
        Index(value = ["type", "isDraft", "deletedAt"]),
        Index(value = ["receiptCode"]),
        Index(value = ["linkedTransferGroupId"]),
        Index(value = ["inputSource"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val amountIdr: Long,
    val interestOrFeeIdr: Long = 0L,
    val sourceWalletId: Long,
    val destinationWalletId: Long? = null,
    val categoryId: Long? = null,
    val subCategoryId: Long? = null,
    val occurredAt: Long,
    val merchantName: String = "",
    val note: String = "",
    val tags: List<String> = emptyList(),
    val receiptCode: String? = null,
    val receiptImagePath: String? = null,
    val inputSource: InputSource = InputSource.MANUAL,
    val isDraft: Boolean = false,
    val isVerified: Boolean = true,
    val foreignCurrencyCode: String? = null,
    val foreignAmountMinor: Long? = null,
    val exchangeRateIdrPerUnit: Long? = null,
    val linkedTransferGroupId: String? = null,
    val debtId: Long? = null,
    val recurringRuleId: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transaction_splits",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["subCategoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["categoryId"]),
        Index(value = ["subCategoryId"])
    ]
)
data class TransactionSplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transactionId: Long,
    val categoryId: Long,
    val subCategoryId: Long? = null,
    val amountIdr: Long,
    val note: String = ""
)
