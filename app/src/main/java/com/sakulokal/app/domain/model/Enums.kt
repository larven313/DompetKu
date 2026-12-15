package com.sakulokal.app.domain.model

enum class WalletType {
    CASH,
    BANK,
    EWALLET,
    CREDIT_CARD,
    SAVINGS_DEPOSIT,
    INVESTMENT
}

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    DEBT_BORROW,
    DEBT_REPAY,
    RECEIVABLE_LEND,
    RECEIVABLE_COLLECT,
    ADJUSTMENT
}

enum class InputSource {
    MANUAL,
    BARCODE,
    OCR,
    NOTIFICATION,
    RECURRING
}

enum class CategoryKind {
    EXPENSE,
    INCOME,
    DEBT_FEE
}

enum class BudgetBucket {
    NEEDS,
    WANTS,
    SAVINGS
}

enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM
}

enum class CustomIntervalUnit {
    DAYS,
    WEEKS,
    MONTHS,
    YEARS
}

enum class DateFilterPreset {
    LAST_1_DAY,
    LAST_1_WEEK,
    LAST_1_MONTH,
    CUSTOM
}

enum class DebtDirection {
    PAYABLE,
    RECEIVABLE
}

enum class NotificationMode {
    AUTO_RECORD,
    DRAFT_QUEUE
}

enum class BudgetTargetKind {
    EXPENSE_CATEGORY,
    SAVINGS,
    INVESTMENT
}

enum class BudgetAllocationStatus {
    AMAN,
    HAMPIR_HABIS,
    MELEBIHI,
    TERCAPAI
}

