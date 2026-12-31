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
  cashBalanceIdr?: number;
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
  tripId?: number | null;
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

export interface TripPlan {
  id: number;
  name: string;
  startAtMillis: number;
  endAtMillis: number;
  budgetIdr: number;
  note: string;
  createdAt: number;
}

export interface ReceiptTrainingProfile {
  id: number;
  merchantKeyword: string;
  totalLabelHint: string;
  useNextLine: boolean;
  sampleText: string;
  correctedAmountIdr: number;
  sampleCount: number;
  updatedAt: number;
}

export interface NotificationAppOption {
  label: string;
  packageName: string;
  group: 'E-Wallet' | 'Bank & m-Banking' | 'Investasi' | 'Email';
}

export const KNOWN_NOTIFICATION_APPS: NotificationAppOption[] = [
  { label: 'ShopeePay / Shopee', packageName: 'com.shopee.id', group: 'E-Wallet' },
  { label: 'GoPay / Gojek', packageName: 'com.gojek.app', group: 'E-Wallet' },
  { label: 'GoPay App', packageName: 'com.gojek.gopay', group: 'E-Wallet' },
  { label: 'DANA', packageName: 'id.dana', group: 'E-Wallet' },
  { label: 'OVO', packageName: 'ovo.id', group: 'E-Wallet' },
  { label: 'LinkAja', packageName: 'com.telkom.mwallet', group: 'E-Wallet' },
  { label: 'BYOND by BSI', packageName: 'id.co.bankbsi.byond', group: 'Bank & m-Banking' },
  { label: 'BSI Mobile (Lama)', packageName: 'com.bsm.activity2', group: 'Bank & m-Banking' },
  { label: 'Bank Jago', packageName: 'com.jago.digitalBanking', group: 'Bank & m-Banking' },
  { label: 'myBCA', packageName: 'com.bca.mybca.omni.android', group: 'Bank & m-Banking' },
  { label: 'BCA Mobile', packageName: 'com.bca', group: 'Bank & m-Banking' },
  { label: "Livin' by Mandiri", packageName: 'id.bmri.livin', group: 'Bank & m-Banking' },
  { label: 'BRImo (BRI)', packageName: 'id.co.bri.brimo', group: 'Bank & m-Banking' },
  { label: 'wondr by BNI', packageName: 'id.bni.wondr', group: 'Bank & m-Banking' },
  { label: 'BNI Mobile', packageName: 'src.com.bni', group: 'Bank & m-Banking' },
  { label: 'SeaBank', packageName: 'id.co.bankbkemobile.digitalbank', group: 'Bank & m-Banking' },
  { label: 'Jenius', packageName: 'com.btpn.dc', group: 'Bank & m-Banking' },
  { label: 'CIMB OCTO', packageName: 'id.co.cimbniaga.mobile.android', group: 'Bank & m-Banking' },
  { label: 'Blu by BCA Digital', packageName: 'com.bcadigital.blu', group: 'Bank & m-Banking' },
  { label: 'Bibit', packageName: 'com.bibit.bibitid', group: 'Investasi' },
  { label: 'Bareksa', packageName: 'com.bareksa.app', group: 'Investasi' },
  { label: 'Gmail', packageName: 'com.google.android.gm', group: 'Email' },
  { label: 'Outlook', packageName: 'com.microsoft.office.outlook', group: 'Email' },
  { label: 'Samsung Email', packageName: 'com.samsung.android.email.provider', group: 'Email' },
  { label: 'Yahoo Mail', packageName: 'com.yahoo.mobile.client.android.mail', group: 'Email' },
];

export type AiAgentProposalStatus = 'PENDING' | 'APPROVED' | 'DISCARDED';

export interface AiAgentTransactionProposal {
  id: string;
  type: 'EXPENSE' | 'INCOME' | 'TRANSFER';
  amountIdr: number;
  merchantName: string;
  note: string;
  walletId: number;
  destinationWalletId?: number | null;
  categoryId?: number | null;
  occurredAtMillis: number;
  guessedFields: string[];
  status: AiAgentProposalStatus;
}

export type AiAgentRole = 'USER' | 'ASSISTANT';

export interface AiAgentMessage {
  id: string;
  role: AiAgentRole;
  text: string;
  proposals: AiAgentTransactionProposal[];
  isAiGenerated: boolean;
  createdAtMillis: number;
}
