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

export interface AppPreferences {
  onboardingCompleted: boolean;
  primaryCurrency: string;
  cycleStartDay: number;
  appLockEnabled: boolean;
  hideBalances: boolean;
  defaultWalletId: number | null;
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
}

export interface Category {
  id: number;
  name: string;
  kind: 'EXPENSE' | 'INCOME' | 'DEBT_FEE';
}

export interface TransactionSplit {
  id: number;
  categoryId: number;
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
  occurredAt: number;
  merchantName: string;
  note: string;
  tags: string[];
  receiptCode?: string;
  inputSource: InputSource;
  isDraft: boolean;
  foreignCurrencyCode?: string;
  foreignAmountMinor?: number;
  exchangeRateIdrPerUnit?: number;
  splits: TransactionSplit[];
  deletedAt?: number | null;
}
