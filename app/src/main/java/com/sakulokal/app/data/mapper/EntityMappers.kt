package com.sakulokal.app.data.mapper

import com.sakulokal.app.data.local.dao.TransactionRelation
import com.sakulokal.app.data.local.entity.AiSummaryCacheEntity
import com.sakulokal.app.data.local.entity.AppPreferenceEntity
import com.sakulokal.app.data.local.entity.CategoryEntity
import com.sakulokal.app.data.local.entity.DebtEntity
import com.sakulokal.app.data.local.entity.DebtPaymentEntity
import com.sakulokal.app.data.local.entity.NotificationLogEntity
import com.sakulokal.app.data.local.entity.NotificationRuleEntity
import com.sakulokal.app.data.local.entity.ProductCatalogEntity
import com.sakulokal.app.data.local.entity.RecurringBillEntity
import com.sakulokal.app.data.local.entity.SavingsGoalEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.TransactionSplitEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.DebtItem
import com.sakulokal.app.domain.model.DebtPaymentItem
import com.sakulokal.app.domain.model.NotificationLogItem
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.ProductCatalogItem
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.SavingsGoalItem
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

fun SavingsGoalEntity.toDomain(): SavingsGoalItem = SavingsGoalItem(
    id = id,
    name = name,
    targetAmountIdr = targetAmountIdr,
    currentAmountIdr = currentAmountIdr,
    targetDateMillis = targetDateMillis,
    linkedWalletId = linkedWalletId,
    isCompleted = isCompleted
)

fun SavingsGoalItem.toEntity(): SavingsGoalEntity = SavingsGoalEntity(
    id = id,
    name = name,
    targetAmountIdr = targetAmountIdr,
    currentAmountIdr = currentAmountIdr,
    targetDateMillis = targetDateMillis,
    linkedWalletId = linkedWalletId,
    isCompleted = isCompleted
)

fun DebtEntity.toDomain(): DebtItem = DebtItem(
    id = id,
    direction = direction,
    counterpartyName = counterpartyName,
    principalIdr = principalIdr,
    remainingPrincipalIdr = remainingPrincipalIdr,
    walletId = walletId,
    dueDateMillis = dueDateMillis,
    note = note,
    isSettled = isSettled,
    createdAt = createdAt
)

fun DebtItem.toEntity(): DebtEntity = DebtEntity(
    id = id,
    direction = direction,
    counterpartyName = counterpartyName,
    principalIdr = principalIdr,
    remainingPrincipalIdr = remainingPrincipalIdr,
    walletId = walletId,
    dueDateMillis = dueDateMillis,
    note = note,
    isSettled = isSettled,
    createdAt = createdAt
)

fun DebtPaymentEntity.toDomain(): DebtPaymentItem = DebtPaymentItem(
    id = id,
    debtId = debtId,
    transactionId = transactionId,
    principalPaidIdr = principalPaidIdr,
    interestOrFeePaidIdr = interestOrFeePaidIdr,
    paidAt = paidAt
)

fun ProductCatalogEntity.toDomain(): ProductCatalogItem = ProductCatalogItem(
    id = id,
    barcode = barcode,
    productName = productName,
    lastPriceIdr = lastPriceIdr,
    unitLabel = unitLabel,
    defaultCategoryId = defaultCategoryId,
    merchantHint = merchantHint,
    updatedAt = updatedAt
)

fun ProductCatalogItem.toEntity(): ProductCatalogEntity = ProductCatalogEntity(
    id = id,
    barcode = barcode,
    productName = productName,
    lastPriceIdr = lastPriceIdr,
    unitLabel = unitLabel,
    defaultCategoryId = defaultCategoryId,
    merchantHint = merchantHint,
    updatedAt = updatedAt
)

fun NotificationRuleEntity.toDomain(): NotificationRuleItem = NotificationRuleItem(
    id = id,
    ruleName = ruleName,
    packageName = packageName,
    appDisplayName = appDisplayName,
    isEnabled = isEnabled,
    mode = mode,
    direction = direction,
    amountRegex = amountRegex,
    merchantRegex = merchantRegex,
    feeRegex = feeRegex,
    keywordTriggers = keywordTriggers,
    defaultWalletId = defaultWalletId,
    defaultCategoryId = defaultCategoryId,
    priority = priority
)

fun NotificationRuleItem.toEntity(): NotificationRuleEntity = NotificationRuleEntity(
    id = id,
    ruleName = ruleName,
    packageName = packageName,
    appDisplayName = appDisplayName,
    isEnabled = isEnabled,
    mode = mode,
    direction = direction,
    amountRegex = amountRegex,
    merchantRegex = merchantRegex,
    feeRegex = feeRegex,
    keywordTriggers = keywordTriggers,
    defaultWalletId = defaultWalletId,
    defaultCategoryId = defaultCategoryId,
    priority = priority
)

fun NotificationLogEntity.toDomain(): NotificationLogItem = NotificationLogItem(
    id = id,
    packageName = packageName,
    title = title,
    content = content,
    parsedAmountIdr = parsedAmountIdr,
    parsedDirection = parsedDirection,
    matchedTransactionId = matchedTransactionId,
    status = status,
    receivedAt = receivedAt
)

fun AiSummaryCacheEntity.toDomain(): AiSummaryRecord = AiSummaryRecord(
    cacheKey = cacheKey,
    periodType = periodType,
    rangeStartMillis = rangeStartMillis,
    rangeEndMillis = rangeEndMillis,
    overviewSummary = overviewSummary,
    mostExtravagantPoint = mostExtravagantPoint,
    mostFrugalPoint = mostFrugalPoint,
    whatToKeepPoint = whatToKeepPoint,
    whatToChangePoint = whatToChangePoint,
    isAiGenerated = isAiGenerated,
    updatedAtMillis = updatedAtMillis,
    updatedDateKey = updatedDateKey
)

fun AiSummaryRecord.toEntity(): AiSummaryCacheEntity = AiSummaryCacheEntity(
    cacheKey = cacheKey,
    periodType = periodType,
    rangeStartMillis = rangeStartMillis,
    rangeEndMillis = rangeEndMillis,
    overviewSummary = overviewSummary,
    mostExtravagantPoint = mostExtravagantPoint,
    mostFrugalPoint = mostFrugalPoint,
    whatToKeepPoint = whatToKeepPoint,
    whatToChangePoint = whatToChangePoint,
    isAiGenerated = isAiGenerated,
    updatedAtMillis = updatedAtMillis,
    updatedDateKey = updatedDateKey
)
