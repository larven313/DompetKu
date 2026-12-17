export type WalletType =
  | 'CASH'
  | 'BANK'
  | 'EWALLET'
  | 'CREDIT_CARD'
  | 'SAVINGS_DEPOSIT'
  | 'INVESTMENT';

export type TransactionType =
  | 'INCOME'
  | 'EXPENSE'
  | 'TRANSFER'
  | 'DEBT_BORROW'
  | 'DEBT_REPAY'
  | 'RECEIVABLE_LEND'
  | 'RECEIVABLE_COLLECT'
  | 'ADJUSTMENT';

export type InputSource = 'MANUAL' | 'BARCODE' | 'OCR' | 'NOTIFICATION' | 'RECURRING';

export type RecurrenceFrequency = 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'YEARLY' | 'CUSTOM';

export type CustomIntervalUnit = 'DAYS' | 'WEEKS' | 'MONTHS' | 'YEARS';

export type DateFilterPreset =
  | 'LAST_1_DAY'
  | 'LAST_1_WEEK'
  | 'LAST_1_MONTH'
  | 'CYCLE'
  | 'ALL_TIME'
  | 'CUSTOM';

export interface AppPreferences {
  onboardingCompleted: boolean;
  primaryCurrency: string;
  cycleStartDay: number;
  appLockEnabled: boolean;
  hideBalances: boolean;
  defaultWalletId: number | null;
  aiAutoDailyEnabled?: boolean;
  darkMode?: boolean;
}

export interface Wallet {
  id: number;
  name: string;
  type: WalletType;
  balanceIdr: number;
  initialBalanceIdr: number;
  creditLimitIdr?: number;
  billingCycleDay?: number;
  dueDay?: number;
  accountLabel?: string;
  iconKey?: string;
  isArchived?: boolean;
}

export interface Category {
  id: number;
  name: string;
  parentId?: number | null;
  kind: 'EXPENSE' | 'INCOME' | 'DEBT_FEE';
  iconKey: string;
  colorHex: string;
  isDefault?: boolean;
}

export interface TransactionSplit {
  id: number;
  categoryId: number;
  subCategoryId?: number;
  amountIdr: number;
  note: string;
}

export interface Transaction {
  id: number;
  type: TransactionType;
  amountIdr: number;
  interestOrFeeIdr: number;
  sourceWalletId: number;
  destinationWalletId?: number;
  categoryId?: number;
  subCategoryId?: number;
  occurredAt: number;
  merchantName: string;
  note: string;
  tags: string[];
  receiptCode?: string;
  inputSource: InputSource;
  isDraft: boolean;
  recurringRuleId?: number;
  foreignCurrencyCode?: string;
  foreignAmountMinor?: number;
  exchangeRateIdrPerUnit?: number;
  splits: TransactionSplit[];
  deletedAt?: number | null;
}

export interface RecurringRule {
  id: number;
  title: string;
  type: TransactionType;
  amountIdr: number;
  interestOrFeeIdr: number;
  walletId: number;
  destinationWalletId?: number;
  categoryId?: number;
  subCategoryId?: number;
  frequency: RecurrenceFrequency;
  customIntervalValue: number;
  customIntervalUnit: CustomIntervalUnit;
  nextDueAt: number;
  note: string;
  isActive: boolean;
}

export interface RecurringConfigInput {
  frequency: RecurrenceFrequency;
  customIntervalValue: number;
  customIntervalUnit: CustomIntervalUnit;
}

export type BudgetTargetKind = 'EXPENSE_CATEGORY' | 'SAVINGS' | 'INVESTMENT';

export interface BudgetAllocation {
  id: number;
  name: string;
  targetKind: BudgetTargetKind;
  percentage: number;
  categoryId?: number;
  walletId?: number;
  iconKey: string;
  colorHex: string;
}

export interface BudgetSettings {
  salaryCategoryId: number | null;
  manualBaseSalaryIdr: number;
  lastManualResetAt: number | null;
  lastManualResetAnchorTxId: number | null;
  allocations: BudgetAllocation[];
}

export interface SavingsGoalItem {
  id: number;
  name: string;
  targetAmountIdr: number;
  currentAmountIdr: number;
  linkedWalletId?: number;
  targetDateMillis?: number;
  note?: string;
}

export interface DebtItem {
  id: number;
  direction: 'DEBT' | 'RECEIVABLE';
  counterpartyName: string;
  principalIdr: number;
  remainingPrincipalIdr: number;
  dueDateMillis?: number;
  note: string;
  isSettled: boolean;
  createdAt: number;
}

export interface ProductCatalogItem {
  id: number;
  barcode: string;
  productName: string;
  lastPriceIdr: number;
  unitLabel: string;
  defaultCategoryId?: number;
  merchantHint?: string;
}

export interface NotificationRuleItem {
  id: number;
  ruleName: string;
  packageName: string;
  mode: 'AUTO_RECORD' | 'DRAFT_QUEUE';
  direction: 'EXPENSE' | 'INCOME' | 'TRANSFER';
  amountRegex: string;
  merchantRegex: string;
  defaultWalletId: number;
  defaultCategoryId?: number;
  isEnabled: boolean;
}

export type AiPeriodType = 'TODAY' | 'WEEK' | 'MONTH' | 'CUSTOM';

export interface AiSummaryRecord {
  periodKey: string;
  periodType: AiPeriodType;
  overview: string;
  mostWasteful: string;
  mostFrugal: string;
  keepDoing: string;
  mustChange: string;
  source: 'LOCAL';
  updatedAt: number;
}
