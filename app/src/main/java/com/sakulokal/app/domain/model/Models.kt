package com.sakulokal.app.domain.model

data class AppPreferences(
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

data class Wallet(
    val id: Long = 0L,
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

data class Category(
    val id: Long = 0L,
    val name: String,
    val parentId: Long? = null,
    val kind: CategoryKind,
    val budgetBucket: BudgetBucket = BudgetBucket.NEEDS,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF047857L,
    val isDefault: Boolean = false
)

data class TransactionSplit(
    val id: Long = 0L,
    val transactionId: Long = 0L,
    val categoryId: Long,
    val subCategoryId: Long? = null,
    val amountIdr: Long,
    val note: String = ""
)

data class Transaction(
    val id: Long = 0L,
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
    val splits: List<TransactionSplit> = emptyList(),
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class TransactionWithDetails(
    val transaction: Transaction,
    val sourceWallet: Wallet,
    val destinationWallet: Wallet?,
    val category: Category?,
    val subCategory: Category?,
    val splitDetails: List<SplitWithCategory> = emptyList()
)

data class SplitWithCategory(
    val split: TransactionSplit,
    val category: Category
)

data class RecurringRule(
    val id: Long = 0L,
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
    val reminderDaysBefore: Int = 1,
    val autoCreateTransaction: Boolean = true,
    val note: String = "",
    val isActive: Boolean = true
)

data class TransactionFilter(
    val query: String = "",
    val datePreset: DateFilterPreset = DateFilterPreset.LAST_1_MONTH,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val types: Set<TransactionType> = emptySet(),
    val walletIds: Set<Long> = emptySet(),
    val categoryIds: Set<Long> = emptySet(),
    val tag: String? = null,
    val minAmountIdr: Long? = null,
    val maxAmountIdr: Long? = null,
    val inputSources: Set<InputSource> = emptySet(),
    val draftsOnly: Boolean = false
)

data class CashflowSummary(
    val cycleStartMillis: Long,
    val cycleEndMillis: Long,
    val totalIncomeIdr: Long,
    val totalExpenseIdr: Long,
    val netCashflowIdr: Long,
    val liquidBalanceIdr: Long,
    val investmentBalanceIdr: Long,
    val creditCardLiabilityIdr: Long,
    val netWorthIdr: Long
)

data class ImportedTransactionEntry(
    val occurredAt: Long,
    val type: TransactionType,
    val amountIdr: Long,
    val feeIdr: Long = 0L,
    val sourceWalletName: String,
    val destinationWalletName: String? = null,
    val categoryName: String? = null,
    val subCategoryName: String? = null,
    val merchantName: String = "",
    val note: String = "",
    val receiptCode: String? = null
)

data class BudgetAllocation(
    val id: Long = 0L,
    val name: String,
    val targetKind: BudgetTargetKind = BudgetTargetKind.EXPENSE_CATEGORY,
    val percentage: Int = 10,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF047857L
)

data class BudgetSettings(
    val salaryCategoryId: Long? = null,
    val manualBaseSalaryIdr: Long = 0L,
    val lastManualResetAt: Long? = null,
    val lastManualResetAnchorTxId: Long? = null,
    val allocations: List<BudgetAllocation> = emptyList()
)

data class BudgetAllocationProgress(
    val allocation: BudgetAllocation,
    val allocatedIdr: Long,
    val usedIdr: Long,
    val remainingIdr: Long,
    val progressRatio: Float,
    val status: BudgetAllocationStatus
)

data class BudgetSummary(
    val periodStartAt: Long? = null,
    val lastSalaryTx: Transaction? = null,
    val salaryBasisIdr: Long = 0L,
    val isUsingManualBasis: Boolean = true,
    val totalAllocatedPercent: Int = 0,
    val remainingPercent: Int = 100,
    val totalAllocatedIdr: Long = 0L,
    val totalExpenseUsedIdr: Long = 0L,
    val totalSavedAndInvestedIdr: Long = 0L,
    val totalUsedIdr: Long = 0L,
    val items: List<BudgetAllocationProgress> = emptyList()
)

data class SavingsGoalItem(
    val id: Long = 0L,
    val name: String,
    val targetAmountIdr: Long,
    val currentAmountIdr: Long = 0L,
    val targetDateMillis: Long,
    val linkedWalletId: Long? = null,
    val isCompleted: Boolean = false
)

data class DebtItem(
    val id: Long = 0L,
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

data class DebtPaymentItem(
    val id: Long = 0L,
    val debtId: Long,
    val transactionId: Long,
    val principalPaidIdr: Long,
    val interestOrFeePaidIdr: Long,
    val paidAt: Long
)

data class ProductCatalogItem(
    val id: Long = 0L,
    val barcode: String,
    val productName: String,
    val lastPriceIdr: Long,
    val unitLabel: String = "pcs",
    val defaultCategoryId: Long? = null,
    val merchantHint: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class NotificationRuleItem(
    val id: Long = 0L,
    val ruleName: String,
    val packageName: String,
    val appDisplayName: String,
    val isEnabled: Boolean = true,
    val mode: NotificationMode = NotificationMode.DRAFT_QUEUE,
    val direction: TransactionType = TransactionType.EXPENSE,
    val amountRegex: String,
    val merchantRegex: String? = null,
    val feeRegex: String? = null,
    val keywordTriggers: List<String> = emptyList(),
    val defaultWalletId: Long? = null,
    val defaultCategoryId: Long? = null,
    val priority: Int = 0
)

data class NotificationLogItem(
    val id: Long = 0L,
    val packageName: String,
    val title: String,
    val content: String,
    val parsedAmountIdr: Long? = null,
    val parsedDirection: TransactionType? = null,
    val matchedTransactionId: Long? = null,
    val status: String,
    val receivedAt: Long
)

data class AiSummaryRecord(
    val cacheKey: String,
    val periodType: AiPeriodType,
    val rangeStartMillis: Long,
    val rangeEndMillis: Long,
    val overviewSummary: String,
    val mostExtravagantPoint: String,
    val mostFrugalPoint: String,
    val whatToKeepPoint: String,
    val whatToChangePoint: String,
    val isAiGenerated: Boolean,
    val updatedAtMillis: Long,
    val updatedDateKey: String
)

data class HomeUiState(
    val preferences: AppPreferences = AppPreferences(),
    val summary: CashflowSummary = CashflowSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L),
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val recentTransactions: List<TransactionWithDetails> = emptyList(),
    val allPostedTransactions: List<TransactionWithDetails> = emptyList(),
    val draftCount: Int = 0,
    val budgetSettings: BudgetSettings = BudgetSettings(),
    val budgetSummary: BudgetSummary = BudgetSummary(),
    val homeAiSummary: AiSummaryRecord? = null
)

