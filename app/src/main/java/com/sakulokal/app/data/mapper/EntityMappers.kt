package com.sakulokal.app.data.mapper

import com.sakulokal.app.data.local.dao.TransactionRelation
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.RecurringBillEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.TransactionSplitEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.SplitWithCategory
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet

fun AppPreferenceEntity.toDomain(): AppPreferences = AppPreferences(
    onboardingCompleted = onboardingCompleted,
    primaryCurrency = primaryCurrency,
    cycleStartDay = cycleStartDay,
    appLockEnabled = appLockEnabled,
    biometricEnabled = biometricEnabled,
    pinHash = pinHash,
    pinSalt = pinSalt,
    hideBalances = hideBalances,
    autoSaveHighConfidenceScan = autoSaveHighConfidenceScan,
    defaultWalletId = defaultWalletId
)

fun AppPreferences.toEntity(): AppPreferenceEntity = AppPreferenceEntity(
    id = 1,
    onboardingCompleted = onboardingCompleted,
    primaryCurrency = primaryCurrency,
    cycleStartDay = cycleStartDay,
    appLockEnabled = appLockEnabled,
    biometricEnabled = biometricEnabled,
    pinHash = pinHash,
    pinSalt = pinSalt,
    hideBalances = hideBalances,
    autoSaveHighConfidenceScan = autoSaveHighConfidenceScan,
    defaultWalletId = defaultWalletId
)

fun WalletEntity.toDomain(): Wallet = Wallet(
    id = id,
    name = name,
    type = type,
    balanceIdr = balanceIdr,
    initialBalanceIdr = initialBalanceIdr,
    creditLimitIdr = creditLimitIdr,
    billingCycleDay = billingCycleDay,
    dueDay = dueDay,
    accountLabel = accountLabel,
    iconKey = iconKey,
    isArchived = isArchived,
    sortOrder = sortOrder,
    updatedAt = updatedAt
)

fun Wallet.toEntity(): WalletEntity = WalletEntity(
    id = id,
    name = name,
    type = type,
    balanceIdr = balanceIdr,
    initialBalanceIdr = initialBalanceIdr,
    creditLimitIdr = creditLimitIdr,
    billingCycleDay = billingCycleDay,
    dueDay = dueDay,
    accountLabel = accountLabel,
    iconKey = iconKey,
    isArchived = isArchived,
    sortOrder = sortOrder,
    updatedAt = updatedAt
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    parentId = parentId,
    kind = kind,
    budgetBucket = budgetBucket,
    iconKey = iconKey,
    colorHex = colorHex,
    isDefault = isDefault
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    parentId = parentId,
    kind = kind,
    budgetBucket = budgetBucket,
    iconKey = iconKey,
    colorHex = colorHex,
    isDefault = isDefault
)

fun RecurringBillEntity.toDomain(): RecurringRule = RecurringRule(
    id = id,
    title = title,
    type = type,
    amountIdr = amountIdr,
    interestOrFeeIdr = interestOrFeeIdr,
    walletId = walletId,
    destinationWalletId = destinationWalletId,
    categoryId = categoryId,
    subCategoryId = subCategoryId,
    frequency = frequency,
    customIntervalValue = customIntervalValue,
    customIntervalUnit = customIntervalUnit,
    nextDueAt = nextDueAt,
    reminderDaysBefore = reminderDaysBefore,
    autoCreateTransaction = autoCreateTransaction,
    note = note,
    isActive = isActive
)

fun RecurringRule.toEntity(): RecurringBillEntity = RecurringBillEntity(
    id = id,
    title = title,
    type = type,
    amountIdr = amountIdr,
    interestOrFeeIdr = interestOrFeeIdr,
    walletId = walletId,
    destinationWalletId = destinationWalletId,
    categoryId = categoryId,
    subCategoryId = subCategoryId,
    frequency = frequency,
    customIntervalValue = customIntervalValue,
    customIntervalUnit = customIntervalUnit,
    nextDueAt = nextDueAt,
    reminderDaysBefore = reminderDaysBefore,
    autoCreateTransaction = autoCreateTransaction,
    note = note,
    isActive = isActive
)

fun TransactionSplitEntity.toDomain(): TransactionSplit = TransactionSplit(
    id = id,
    transactionId = transactionId,
    categoryId = categoryId,
    subCategoryId = subCategoryId,
    amountIdr = amountIdr,
    note = note
)

fun TransactionSplit.toEntity(transactionId: Long): TransactionSplitEntity = TransactionSplitEntity(
    id = id,
    transactionId = transactionId,
    categoryId = categoryId,
    subCategoryId = subCategoryId,
    amountIdr = amountIdr,
    note = note
)

fun TransactionEntity.toDomain(splits: List<TransactionSplit> = emptyList()): Transaction = Transaction(
    id = id,
    type = type,
    amountIdr = amountIdr,
    interestOrFeeIdr = interestOrFeeIdr,
    sourceWalletId = sourceWalletId,
    destinationWalletId = destinationWalletId,
    categoryId = categoryId,
    subCategoryId = subCategoryId,
    occurredAt = occurredAt,
    merchantName = merchantName,
    note = note,
    tags = tags,
    receiptCode = receiptCode,
    receiptImagePath = receiptImagePath,
    inputSource = inputSource,
    isDraft = isDraft,
    isVerified = isVerified,
    foreignCurrencyCode = foreignCurrencyCode,
    foreignAmountMinor = foreignAmountMinor,
    exchangeRateIdrPerUnit = exchangeRateIdrPerUnit,
    linkedTransferGroupId = linkedTransferGroupId,
    debtId = debtId,
    recurringRuleId = recurringRuleId,
    splits = splits,
    deletedAt = deletedAt,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    type = type,
    amountIdr = amountIdr,
    interestOrFeeIdr = interestOrFeeIdr,
    sourceWalletId = sourceWalletId,
    destinationWalletId = destinationWalletId,
    categoryId = categoryId,
    subCategoryId = subCategoryId,
    occurredAt = occurredAt,
    merchantName = merchantName,
    note = note,
    tags = tags,
    receiptCode = receiptCode,
    receiptImagePath = receiptImagePath,
    inputSource = inputSource,
    isDraft = isDraft,
    isVerified = isVerified,
    foreignCurrencyCode = foreignCurrencyCode,
    foreignAmountMinor = foreignAmountMinor,
    exchangeRateIdrPerUnit = exchangeRateIdrPerUnit,
    linkedTransferGroupId = linkedTransferGroupId,
    debtId = debtId,
    recurringRuleId = recurringRuleId,
    deletedAt = deletedAt,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun TransactionRelation.toDomain(categoriesById: Map<Long, Category>): TransactionWithDetails {
    val domainSplits = splits.map { it.toDomain() }
    val splitDetails = domainSplits.mapNotNull { split ->
        categoriesById[split.categoryId]?.let { cat ->
            SplitWithCategory(split = split, category = cat)
        }
    }
    return TransactionWithDetails(
        transaction = transaction.toDomain(domainSplits),
        sourceWallet = sourceWallet.toDomain(),
        destinationWallet = destinationWallet?.toDomain(),
        category = category?.toDomain(),
        subCategory = subCategory?.toDomain(),
        splitDetails = splitDetails
    )
}
