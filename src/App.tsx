import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AccountBalanceWalletIcon,
  AddIcon,
  CalendarIcon,
  CategorySvgIcon,
  CheckIcon,
  DeleteOutlineIcon,
  EditOutlineIcon,
  EyeIcon,
  EyeOffIcon,
  FilterIcon,
  HomeIcon,
  LockIcon,
  MenuIcon,
  QrCodeScannerIcon,
  ReceiptLongIcon,
  RefreshIcon,
  SearchIcon,
  SparklesIcon,
  SwapHorizIcon,
  TrackChangesIcon,
  TuneIcon,
} from './components/Icons';
import { AiAgentSection } from './components/AiAgentSection';
import { PullToRefresh } from './components/PullToRefresh';
import { ArchitectureView } from './components/ArchitectureView';
import { BudgetPlannerView, HomeBudgetPreviewCard } from './components/BudgetPlannerView';
import { CategoryDropdown } from './components/CategoryDropdown';
import { CategoryManagerSection } from './components/CategoryFormModal';
import {
  AppSettingsSection,
  DebtBookSection,
  DompetKuDrawer,
  DrawerModuleRoute,
  NotificationParserSection,
  ProductCatalogSection,
  RecurringAndGoalsSection,
} from './components/DrawerModules';
import { ExpenseAnalyticsView, HomeExpenseChartPreviewCard } from './components/ExpenseAnalyticsView';
import { QuickTransactionModal } from './components/QuickTransactionModal';
import { RupiahInput } from './components/RupiahInput';
import { TripsSection } from './components/TripsSection';
import { WalletBrandBadge, WalletBrandPickerModal } from './components/WalletBrandBadge';
import {
  calculateBudgetSummary,
  calculateCycleBounds,
  calculateSummary,
  calculateWalletDeltas,
  computeNextOccurrence,
  createDefaultBudgetSettings,
  formatDateId,
  formatRupiah,
  fromDateInputValue,
  isSalaryTransaction,
  toDateInputValue,
} from './lib/accounting';
import {
  generateLocalAiSummary,
  resolveAiPeriodWindow,
  shouldRefreshDailyCache,
} from './lib/aiSummary';
import { processAiAgentMessage } from './lib/aiAgent';
import { presentTransactionNominal } from './lib/nominalColors';
import {
  ExportDatePreset,
  exportEncryptedBackup,
  exportTemplateCsv,
  exportTransactionsCsv,
  exportTransactionsPdf,
  exportTransactionsXlsx,
  filterTransactionsForExport,
  importEncryptedBackup,
  ImportedEntry,
  parseImportedFile,
  resolveExportDateRange,
} from './lib/portability';
import { detectBrandByName } from './lib/walletBrands';
import { computeNextSalaryDueMillis } from './lib/receiptParser';
import {
  AiAgentMessage,
  AiAgentTransactionProposal,
  AiSummaryRecord,
  AppPreferences,
  BudgetSettings,
  Category,
  DateFilterPreset,
  DebtItem,
  NotificationRuleItem,
  ProductCatalogItem,
  ReceiptTrainingProfile,
  RecurringConfigInput,
  RecurringRule,
  SavingsGoalItem,
  Transaction,
  TransactionType,
  TripPlan,
  Wallet,
  WalletType,
} from './types/finance';

type TabKey = 'home' | 'analytics' | 'transactions' | 'wallets' | 'plans' | 'drawer';

const STORAGE_KEY = 'dompetku_v4_state';
const LEGACY_STORAGE_KEY = 'sakulokal_v3_state';

const DEFAULT_CATEGORIES: Category[] = [
  { id: 1, name: 'Makanan & Minuman', parentId: null, kind: 'EXPENSE', iconKey: 'food', colorHex: '#EA580C', isDefault: true },
  { id: 2, name: 'Tagihan & Utilitas', parentId: null, kind: 'EXPENSE', iconKey: 'bills', colorHex: '#0284C7', isDefault: true },
  { id: 3, name: 'Transportasi', parentId: null, kind: 'EXPENSE', iconKey: 'transport', colorHex: '#7C3AED', isDefault: true },
  { id: 4, name: 'Belanja Harian', parentId: null, kind: 'EXPENSE', iconKey: 'groceries', colorHex: '#0D9488', isDefault: true },
  { id: 5, name: 'Kesehatan', parentId: null, kind: 'EXPENSE', iconKey: 'health', colorHex: '#E11D48', isDefault: true },
  { id: 6, name: 'Hiburan & Hobi', parentId: null, kind: 'EXPENSE', iconKey: 'lifestyle', colorHex: '#DB2777', isDefault: true },
  { id: 7, name: 'Biaya Admin & Bunga', parentId: null, kind: 'DEBT_FEE', iconKey: 'bills', colorHex: '#64748B', isDefault: true },
  { id: 8, name: 'Gaji', parentId: null, kind: 'INCOME', iconKey: 'salary', colorHex: '#16A34A', isDefault: true },
  { id: 9, name: 'Bonus & Freelance', parentId: null, kind: 'INCOME', iconKey: 'bonus', colorHex: '#059669', isDefault: true },
  { id: 10, name: 'Hasil Investasi', parentId: null, kind: 'INCOME', iconKey: 'invest', colorHex: '#2563EB', isDefault: true },
  { id: 11, name: 'Hadiah & Cashback', parentId: null, kind: 'INCOME', iconKey: 'gift', colorHex: '#D97706', isDefault: true },

  // Sub-kategori bawaan
  { id: 101, name: 'Makan Harian', parentId: 1, kind: 'EXPENSE', iconKey: 'food', colorHex: '#EA580C', isDefault: true },
  { id: 102, name: 'Kopi & Camilan', parentId: 1, kind: 'EXPENSE', iconKey: 'coffee', colorHex: '#EA580C', isDefault: true },
  { id: 103, name: 'Listrik', parentId: 2, kind: 'EXPENSE', iconKey: 'bolt', colorHex: '#0284C7', isDefault: true },
  { id: 104, name: 'Sewa Rumah / Kos', parentId: 2, kind: 'EXPENSE', iconKey: 'home', colorHex: '#0284C7', isDefault: true },
  { id: 105, name: 'Internet & Pulsa', parentId: 2, kind: 'EXPENSE', iconKey: 'wifi', colorHex: '#0284C7', isDefault: true },
  { id: 106, name: 'Bensin', parentId: 3, kind: 'EXPENSE', iconKey: 'transport', colorHex: '#7C3AED', isDefault: true },
  { id: 107, name: 'Minimarket', parentId: 4, kind: 'EXPENSE', iconKey: 'groceries', colorHex: '#0D9488', isDefault: true },
  { id: 108, name: 'Gaji Pokok', parentId: 8, kind: 'INCOME', iconKey: 'salary', colorHex: '#16A34A', isDefault: true },
  { id: 109, name: 'Tunjangan', parentId: 8, kind: 'INCOME', iconKey: 'salary', colorHex: '#16A34A', isDefault: true },
];

const DEFAULT_NOTIFICATION_RULES: NotificationRuleItem[] = [
  {
    id: 1,
    ruleName: 'BYOND by BSI Keluar',
    packageName: 'id.co.bankbsi.byond, com.bsi.superapp, com.google.android.gm',
    mode: 'DRAFT_QUEUE',
    direction: 'EXPENSE',
    amountRegex: '(?:Rp|IDR)\\s*([\\d.,]+)',
    merchantRegex: '(?:\\bdi\\b|\\bke\\b|Merchant[:\\s]+)([^\\n.]+)',
    defaultWalletId: 2,
    isEnabled: true,
  },
  {
    id: 2,
    ruleName: 'ShopeePay Keluar',
    packageName: 'com.shopee.id, com.shopeepay.id, com.google.android.gm',
    mode: 'DRAFT_QUEUE',
    direction: 'EXPENSE',
    amountRegex: '(?:Rp|IDR)\\s*([\\d.,]+)',
    merchantRegex: '(?:\\bdi\\b|\\bke\\b)\\s+([^\\n.]+)',
    defaultWalletId: 4,
    isEnabled: true,
  },
  {
    id: 3,
    ruleName: 'BCA Mobile / myBCA QRIS',
    packageName: 'com.bca.mybca.omni.android, com.bca, com.google.android.gm',
    mode: 'DRAFT_QUEUE',
    direction: 'EXPENSE',
    amountRegex: '(?:IDR|Rp)\\s*([\\d.,]+)',
    merchantRegex: '(?:\\bdi\\b|\\bke\\b)\\s+([^\\n.]+)',
    defaultWalletId: 2,
    isEnabled: true,
  },
  {
    id: 4,
    ruleName: 'GoPay Transaksi',
    packageName: 'com.gojek.app, com.gopay.app, com.google.android.gm',
    mode: 'DRAFT_QUEUE',
    direction: 'EXPENSE',
    amountRegex: '(?:Rp|IDR)\\s*([\\d.,]+)',
    merchantRegex: '',
    defaultWalletId: 3,
    isEnabled: true,
  },
];

interface PersistedState {
  preferences: AppPreferences;
  wallets: Wallet[];
  categories: Category[];
  recurringRules: RecurringRule[];
  savingsGoals: SavingsGoalItem[];
  debts: DebtItem[];
  productCatalog: ProductCatalogItem[];
  notificationRules: NotificationRuleItem[];
  transactions: Transaction[];
  budgetSettings: BudgetSettings;
  trips: TripPlan[];
  receiptTrainingProfiles: ReceiptTrainingProfile[];
  aiSummaryCache: Record<string, AiSummaryRecord>;
  aiAgentMessages?: AiAgentMessage[];
  nextId: number;
}

function createEmptyState(cycleStartDay = 1, appLockEnabled = false): PersistedState {
  return {
    preferences: {
      onboardingCompleted: true,
      primaryCurrency: 'IDR',
      cycleStartDay,
      appLockEnabled,
      hideBalances: false,
      defaultWalletId: 1,
      aiAutoDailyEnabled: true,
    },
    wallets: [
      {
        id: 1,
        name: 'Uang Cash',
        type: 'CASH',
        balanceIdr: 0,
        initialBalanceIdr: 0,
      },
    ],
    categories: DEFAULT_CATEGORIES,
    recurringRules: [],
    savingsGoals: [],
    debts: [],
    productCatalog: [],
    notificationRules: DEFAULT_NOTIFICATION_RULES,
    transactions: [],
    budgetSettings: createDefaultBudgetSettings(DEFAULT_CATEGORIES),
    trips: [],
    receiptTrainingProfiles: [],
    aiSummaryCache: {},
    aiAgentMessages: [],
    nextId: 300,
  };
}

function createSampleState(cycleStartDay = 1, appLockEnabled = false): PersistedState {
  const now = Date.now();
  const day = 86_400_000;
  return {
    preferences: {
      onboardingCompleted: true,
      primaryCurrency: 'IDR',
      cycleStartDay,
      appLockEnabled,
      hideBalances: false,
      defaultWalletId: 2,
      aiAutoDailyEnabled: true,
    },
    wallets: [
      { id: 1, name: 'Uang Cash', type: 'CASH', balanceIdr: 650_000, initialBalanceIdr: 650_000 },
      { id: 2, name: 'Bank BCA', type: 'BANK', iconKey: 'brand_bca', balanceIdr: 14_250_000, initialBalanceIdr: 14_250_000, accountLabel: '•••• 4812' },
      { id: 3, name: 'GoPay', type: 'EWALLET', iconKey: 'brand_gopay', balanceIdr: 840_000, initialBalanceIdr: 840_000 },
      { id: 4, name: 'ShopeePay', type: 'EWALLET', iconKey: 'brand_shopeepay', balanceIdr: 425_000, initialBalanceIdr: 425_000 },
      { id: 5, name: 'Bibit', type: 'INVESTMENT', iconKey: 'brand_bibit', balanceIdr: 3_500_000, initialBalanceIdr: 3_500_000, cashBalanceIdr: 250_000 },
    ],
    categories: DEFAULT_CATEGORIES,
    budgetSettings: createDefaultBudgetSettings(DEFAULT_CATEGORIES),
    recurringRules: [
      {
        id: 50,
        title: 'Gaji Bulanan',
        type: 'INCOME',
        amountIdr: 12_500_000,
        interestOrFeeIdr: 0,
        walletId: 2,
        categoryId: 8,
        subCategoryId: 108,
        frequency: 'MONTHLY',
        customIntervalValue: 1,
        customIntervalUnit: 'MONTHS',
        nextDueAt: now + 25 * day,
        note: 'Gaji rutin tiap bulan',
        isActive: true,
      },
      {
        id: 51,
        title: 'Sewa Rumah',
        type: 'EXPENSE',
        amountIdr: 2_500_000,
        interestOrFeeIdr: 0,
        walletId: 2,
        categoryId: 2,
        subCategoryId: 104,
        frequency: 'MONTHLY',
        customIntervalValue: 1,
        customIntervalUnit: 'MONTHS',
        nextDueAt: now + 10 * day,
        note: 'Tagihan sewa bulanan',
        isActive: true,
      },
    ],
    savingsGoals: [
      {
        id: 70,
        name: 'Dana Darurat 6 Bulan',
        targetAmountIdr: 30_000_000,
        currentAmountIdr: 12_500_000,
        linkedWalletId: 2,
        targetDateMillis: now + 180 * day,
      },
    ],
    debts: [
      {
        id: 80,
        direction: 'RECEIVABLE',
        counterpartyName: 'Raka (Teman Kantor)',
        principalIdr: 500_000,
        remainingPrincipalIdr: 250_000,
        note: 'Patungan makan siang tim',
        isSettled: false,
        createdAt: now - 7 * day,
      },
    ],
    productCatalog: [
      {
        id: 90,
        barcode: '8992761139014',
        productName: 'Aqua Botol 600ml',
        lastPriceIdr: 4_500,
        unitLabel: 'btl',
      },
    ],
    notificationRules: DEFAULT_NOTIFICATION_RULES,
    transactions: [
      {
        id: 11,
        type: 'INCOME',
        amountIdr: 12_500_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 2,
        categoryId: 8,
        subCategoryId: 108,
        occurredAt: now - 5 * day,
        merchantName: '',
        note: 'Gaji periode berjalan',
        tags: ['rutin'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
      {
        id: 12,
        type: 'TRANSFER',
        amountIdr: 1_000_000,
        interestOrFeeIdr: 2_500,
        sourceWalletId: 2,
        destinationWalletId: 3,
        occurredAt: now - 4 * day,
        merchantName: 'Top Up GoPay',
        note: 'Admin transfer Rp2.500',
        tags: ['topup'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
      {
        id: 13,
        type: 'EXPENSE',
        amountIdr: 485_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 4,
        categoryId: 2,
        subCategoryId: 103,
        occurredAt: now - 3 * day,
        merchantName: '',
        note: 'Token Listrik PLN',
        tags: ['tagihan'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
      {
        id: 14,
        type: 'EXPENSE',
        amountIdr: 245_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 4,
        occurredAt: now - 2 * day,
        merchantName: '',
        note: 'Kebutuhan rumah tangga & snack',
        tags: ['harian'],
        receiptCode: 'ALF-20261212-8841',
        inputSource: 'OCR',
        isDraft: false,
        splits: [
          { id: 1, categoryId: 4, amountIdr: 185_000, note: 'Kebutuhan dapur' },
          { id: 2, categoryId: 1, amountIdr: 60_000, note: 'Snack & minuman' },
        ],
      },
      {
        id: 15,
        type: 'EXPENSE',
        amountIdr: 68_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 1,
        categoryId: 1,
        subCategoryId: 101,
        occurredAt: now - day,
        merchantName: '',
        note: 'Makan siang & kopi',
        tags: ['makan'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
    ],
    trips: [],
    receiptTrainingProfiles: [],
    aiSummaryCache: {},
    aiAgentMessages: [],
    nextId: 300,
  };
}

const WALLET_GROUP_LABELS: Record<WalletType, string> = {
  CASH: 'Uang Tunai',
  BANK: 'Rekening Bank',
  EWALLET: 'E-Wallet',
  CREDIT_CARD: 'Kartu Kredit',
  SAVINGS_DEPOSIT: 'Tabungan & Deposito',
  INVESTMENT: 'Aset Investasi',
};

const TYPE_LABELS: Record<TransactionType, string> = {
  EXPENSE: 'Pengeluaran',
  INCOME: 'Pemasukan',
  TRANSFER: 'Transfer',
  DEBT_BORROW: 'Pinjam Utang',
  DEBT_REPAY: 'Bayar Cicilan',
  RECEIVABLE_LEND: 'Beri Piutang',
  RECEIVABLE_COLLECT: 'Terima Pelunasan',
  ADJUSTMENT: 'Penyesuaian Saldo',
};

const DATE_PRESET_LABELS: Record<DateFilterPreset, string> = {
  LAST_1_DAY: 'Hari Ini',
  LAST_1_WEEK: 'Minggu Ini',
  LAST_1_MONTH: 'Bulan Ini',
  CYCLE: 'Siklus Gajian',
  ALL_TIME: 'Sepanjang Masa',
  CUSTOM: 'Rentang Kustom',
};

export default function App() {
  const [state, setState] = useState<PersistedState>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY) ?? localStorage.getItem(LEGACY_STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved) as Partial<PersistedState>;
        const cats = parsed.categories?.length ? parsed.categories : DEFAULT_CATEGORIES;
        return {
          preferences: {
            onboardingCompleted: parsed.preferences?.onboardingCompleted ?? true,
            primaryCurrency: parsed.preferences?.primaryCurrency ?? 'IDR',
            cycleStartDay: parsed.preferences?.cycleStartDay ?? 1,
            appLockEnabled: parsed.preferences?.appLockEnabled ?? false,
            hideBalances: parsed.preferences?.hideBalances ?? false,
            defaultWalletId: parsed.preferences?.defaultWalletId ?? 1,
            aiAutoDailyEnabled: parsed.preferences?.aiAutoDailyEnabled ?? true,
          },
          wallets: parsed.wallets ?? [],
          categories: cats,
          recurringRules: parsed.recurringRules ?? [],
          savingsGoals: parsed.savingsGoals ?? [],
          debts: parsed.debts ?? [],
          productCatalog: parsed.productCatalog ?? [],
          notificationRules: parsed.notificationRules ?? DEFAULT_NOTIFICATION_RULES,
          transactions: parsed.transactions ?? [],
          budgetSettings:
            parsed.budgetSettings && Array.isArray(parsed.budgetSettings.allocations)
              ? parsed.budgetSettings
              : createDefaultBudgetSettings(cats),
          trips: Array.isArray(parsed.trips) ? parsed.trips : [],
          receiptTrainingProfiles: Array.isArray(parsed.receiptTrainingProfiles)
            ? parsed.receiptTrainingProfiles
            : [],
          aiSummaryCache: parsed.aiSummaryCache ?? {},
          aiAgentMessages: Array.isArray(parsed.aiAgentMessages) ? parsed.aiAgentMessages : [],
          nextId: Math.max(parsed.nextId ?? 300, 300),
        };
      }
    } catch {
      // Abaikan jika korup
    }
    return createSampleState(1, false);
  });

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // Abaikan quota error
    }
  }, [state]);

  const [onboardingDay, setOnboardingDay] = useState(1);
  const [onboardingLock, setOnboardingLock] = useState(false);

  const [activeTab, setActiveTab] = useState<TabKey>('home');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [activeDrawerRoute, setActiveDrawerRoute] = useState<DrawerModuleRoute>('categories');
  const [txSubTab, setTxSubTab] = useState<'history' | 'drafts'>('history');
  const [plansSubTab, setPlansSubTab] = useState<'budget' | 'recurring'>('budget');

  const [modalConfig, setModalConfig] = useState<{
    open: boolean;
    editingTx: Transaction | null;
    initialType: TransactionType;
    initialCategoryId?: number;
    initialDestWalletId?: number;
    initialIsRecurring?: boolean;
    openScan: boolean;
  }>({ open: false, editingTx: null, initialType: 'EXPENSE', initialIsRecurring: false, openScan: false });

  const [walletFormModal, setWalletFormModal] = useState<{ open: boolean; editing: Wallet | null }>({
    open: false,
    editing: null,
  });
  const [investmentCashModal, setInvestmentCashModal] = useState<Wallet | null>(null);
  const [investmentCashText, setInvestmentCashText] = useState('');
  const [brokerInfoOpen, setBrokerInfoOpen] = useState(false);
  const [reconcileTarget, setReconcileTarget] = useState<Wallet | null>(null);
  const [resetConfirmStep, setResetConfirmStep] = useState<0 | 1 | 2>(0);
  const [sampleConfirmOpen, setSampleConfirmOpen] = useState(false);
  const [showPinLockModal, setShowPinLockModal] = useState(false);

  // Backup / Restore terenkripsi AES-256-GCM
  const [backupModal, setBackupModal] = useState<{
    mode: 'EXPORT' | 'IMPORT';
    file?: File;
  } | null>(null);
  const [backupPassphrase, setBackupPassphrase] = useState('');
  const [backupError, setBackupError] = useState<string | null>(null);

  // Filter riwayat transaksi (termasuk Sepanjang Masa)
  const [searchQuery, setSearchQuery] = useState('');
  const [datePreset, setDatePreset] = useState<DateFilterPreset>('LAST_1_MONTH');
  const [customStartDate, setCustomStartDate] = useState<string>(() =>
    toDateInputValue(Date.now() - 7 * 86_400_000)
  );
  const [customEndDate, setCustomEndDate] = useState<string>(() => toDateInputValue(Date.now()));
  const [filterTypes, setFilterTypes] = useState<TransactionType[]>([]);
  const [filterCategoryIds, setFilterCategoryIds] = useState<number[]>([]);

  const [showDateFilterPopup, setShowDateFilterPopup] = useState(false);
  const [showTypeCategoryPopup, setShowTypeCategoryPopup] = useState(false);

  const [pendingImport, setPendingImport] = useState<{ fileName: string; entries: ImportedEntry[] } | null>(null);
  const [exportRangePreset, setExportRangePreset] = useState<ExportDatePreset>('ALL_TIME');
  const [exportCustomStartDate, setExportCustomStartDate] = useState<string>(() =>
    toDateInputValue(new Date(new Date().getFullYear(), new Date().getMonth(), 1).getTime())
  );
  const [exportCustomEndDate, setExportCustomEndDate] = useState<string>(() => toDateInputValue(Date.now()));
  const [toast, setToast] = useState<{
    message: string;
    undoTxId?: number;
    undoTxIds?: number[];
    undoWalletIds?: number[];
  } | null>(null);
  const [selectedTxIds, setSelectedTxIds] = useState<number[]>([]);
  const [selectionModeEnabled, setSelectionModeEnabled] = useState(false);
  const [bulkDeleteConfirmOpen, setBulkDeleteConfirmOpen] = useState(false);
  const [selectedWalletIds, setSelectedWalletIds] = useState<number[]>([]);
  const [walletSelectionModeEnabled, setWalletSelectionModeEnabled] = useState(false);
  const [bulkDeleteWalletsConfirmOpen, setBulkDeleteWalletsConfirmOpen] = useState(false);

  const activeWallets = useMemo(
    () => state.wallets.filter((w) => !w.isArchived),
    [state.wallets]
  );

  const exportDateRange = useMemo(
    () => resolveExportDateRange(exportRangePreset, exportCustomStartDate, exportCustomEndDate),
    [exportRangePreset, exportCustomStartDate, exportCustomEndDate]
  );

  const exportFilteredTransactions = useMemo(
    () => filterTransactionsForExport(state.transactions, exportDateRange),
    [state.transactions, exportDateRange]
  );

  useEffect(() => {
    setSelectedTxIds([]);
    setSelectionModeEnabled(false);
    setBulkDeleteConfirmOpen(false);
    setSelectedWalletIds([]);
    setWalletSelectionModeEnabled(false);
    setBulkDeleteWalletsConfirmOpen(false);
  }, [activeTab, txSubTab]);

  useEffect(() => {
    if (!toast) return;
    const hasUndo = Boolean(
      toast.undoTxId !== undefined ||
        (toast.undoTxIds && toast.undoTxIds.length > 0) ||
        (toast.undoWalletIds && toast.undoWalletIds.length > 0)
    );
    const timer = setTimeout(() => setToast(null), hasUndo ? 10_000 : 3_500);
    return () => clearTimeout(timer);
  }, [toast]);

  const summary = useMemo(
    () => calculateSummary(state.transactions, activeWallets, state.preferences.cycleStartDay),
    [state.transactions, activeWallets, state.preferences.cycleStartDay]
  );

  const budgetSummary = useMemo(
    () =>
      calculateBudgetSummary(
        state.transactions,
        activeWallets,
        state.categories,
        state.budgetSettings
      ),
    [state.transactions, activeWallets, state.categories, state.budgetSettings]
  );

  // Jadwal harian 00:00 + cache anti-duplikat untuk Summarize AI Bulan Ini
  useEffect(() => {
    if (!(state.preferences.aiAutoDailyEnabled ?? true)) return;
    const monthWindow = resolveAiPeriodWindow('MONTH');
    const existing = state.aiSummaryCache[monthWindow.periodKey];
    if (!shouldRefreshDailyCache(existing)) return;
    const generated = generateLocalAiSummary(
      state.transactions,
      state.categories,
      budgetSummary,
      monthWindow
    );
    setState((prev) => ({
      ...prev,
      aiSummaryCache: {
        ...prev.aiSummaryCache,
        [monthWindow.periodKey]: generated,
      },
    }));
  }, [
    state.preferences.aiAutoDailyEnabled,
    state.aiSummaryCache,
    state.transactions,
    state.categories,
    budgetSummary,
  ]);

  const postedTransactions = useMemo(
    () =>
      state.transactions
        .filter((t) => !t.deletedAt && !t.isDraft)
        .sort((a, b) => b.occurredAt - a.occurredAt),
    [state.transactions]
  );

  const draftTransactions = useMemo(
    () =>
      state.transactions
        .filter((t) => !t.deletedAt && t.isDraft)
        .sort((a, b) => b.occurredAt - a.occurredAt),
    [state.transactions]
  );

  const filteredTransactions = useMemo(() => {
    const base = txSubTab === 'history' ? postedTransactions : draftTransactions;
    const q = searchQuery.trim().toLowerCase();

    const now = new Date();
    const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
    let rangeStart: number | null = null;
    let rangeEnd: number | null = Date.now();

    if (datePreset === 'ALL_TIME') {
      rangeStart = null;
      rangeEnd = null;
    } else if (datePreset === 'LAST_1_DAY') {
      rangeStart = startOfToday;
    } else if (datePreset === 'LAST_1_WEEK') {
      rangeStart = startOfToday - 6 * 86_400_000;
    } else if (datePreset === 'LAST_1_MONTH') {
      const m = new Date(now.getFullYear(), now.getMonth() - 1, now.getDate());
      rangeStart = m.getTime();
    } else if (datePreset === 'CYCLE') {
      const bounds = calculateCycleBounds(state.preferences.cycleStartDay);
      rangeStart = bounds.startMillis;
      rangeEnd = bounds.endMillis;
    } else {
      const s = fromDateInputValue(customStartDate) - 12 * 3_600_000;
      const e = fromDateInputValue(customEndDate) + 12 * 3_600_000 - 1;
      rangeStart = Math.min(s, e);
      rangeEnd = Math.max(s, e);
    }

    return base.filter((tx) => {
      if (rangeStart != null && tx.occurredAt < rangeStart) return false;
      if (rangeEnd != null && tx.occurredAt > rangeEnd) return false;
      if (filterTypes.length > 0 && !filterTypes.includes(tx.type)) return false;
      if (filterCategoryIds.length > 0) {
        const matchesCat =
          (tx.categoryId != null && filterCategoryIds.includes(tx.categoryId)) ||
          (tx.subCategoryId != null && filterCategoryIds.includes(tx.subCategoryId)) ||
          tx.splits.some((sp) => filterCategoryIds.includes(sp.categoryId));
        if (!matchesCat) return false;
      }
      if (!q) return true;
      const sourceName = state.wallets.find((w) => w.id === tx.sourceWalletId)?.name.toLowerCase() ?? '';
      const catName = state.categories.find((c) => c.id === tx.categoryId)?.name.toLowerCase() ?? '';
      const subName = state.categories.find((c) => c.id === tx.subCategoryId)?.name.toLowerCase() ?? '';
      return (
        tx.merchantName.toLowerCase().includes(q) ||
        tx.note.toLowerCase().includes(q) ||
        (tx.receiptCode?.toLowerCase().includes(q) ?? false) ||
        sourceName.includes(q) ||
        catName.includes(q) ||
        subName.includes(q)
      );
    });
  }, [
    txSubTab,
    postedTransactions,
    draftTransactions,
    searchQuery,
    datePreset,
    customStartDate,
    customEndDate,
    filterTypes,
    filterCategoryIds,
    state.wallets,
    state.categories,
    state.preferences.cycleStartDay,
  ]);

  const maskRupiah = (amount: number, showPlus = false) =>
    state.preferences.hideBalances ? 'Rp••••••' : formatRupiah(amount, showPlus);

  const applyWalletDeltas = (wallets: Wallet[], deltas: Array<{ walletId: number; deltaIdr: number }>, sign = 1) =>
    wallets.map((w) => {
      const match = deltas.filter((d) => d.walletId === w.id).reduce((acc, d) => acc + d.deltaIdr * sign, 0);
      return match === 0 ? w : { ...w, balanceIdr: w.balanceIdr + match };
    });

  const handleAiSendMessage = (rawText: string) => {
    const text = rawText.trim();
    if (!text) return;
    const userMsg: AiAgentMessage = {
      id: `u_${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
      role: 'USER',
      text,
      proposals: [],
      isAiGenerated: false,
      createdAtMillis: Date.now(),
    };
    const replyMsg = processAiAgentMessage({
      userText: text,
      wallets: state.wallets,
      categories: state.categories,
      transactions: state.transactions,
      budgetSettings: state.budgetSettings,
      recurringRules: state.recurringRules,
      defaultWalletId: state.preferences.defaultWalletId,
    });
    setState((prev) => ({
      ...prev,
      aiAgentMessages: [...(prev.aiAgentMessages ?? []), userMsg, replyMsg].slice(-50),
    }));
  };

  const handleAiUpdateProposal = (
    messageId: string,
    proposalId: string,
    updater: (prev: AiAgentTransactionProposal) => AiAgentTransactionProposal
  ) => {
    setState((prev) => ({
      ...prev,
      aiAgentMessages: (prev.aiAgentMessages ?? []).map((m) =>
        m.id !== messageId
          ? m
          : {
              ...m,
              proposals: m.proposals.map((p) =>
                p.id === proposalId && p.status === 'PENDING' ? updater(p) : p
              ),
            }
      ),
    }));
  };

  const handleAiApproveProposal = (messageId: string, proposalId: string) => {
    setState((prev) => {
      const msg = (prev.aiAgentMessages ?? []).find((m) => m.id === messageId);
      const prop = msg?.proposals.find((p) => p.id === proposalId);
      if (!prop || prop.status !== 'PENDING' || prop.amountIdr <= 0) return prev;
      const validWallet = prev.wallets.find((w) => w.id === prop.walletId && !w.isArchived) ?? prev.wallets.find((w) => !w.isArchived);
      if (!validWallet) return prev;
      const destWalletId =
        prop.type === 'TRANSFER'
          ? prev.wallets.find((w) => w.id === prop.destinationWalletId && !w.isArchived && w.id !== validWallet.id)?.id ??
            prev.wallets.find((w) => !w.isArchived && w.id !== validWallet.id)?.id
          : undefined;
      if (prop.type === 'TRANSFER' && !destWalletId) return prev;
      const newTx: Transaction = {
        id: prev.nextId,
        type: prop.type,
        amountIdr: prop.amountIdr,
        interestOrFeeIdr: 0,
        sourceWalletId: validWallet.id,
        destinationWalletId: destWalletId,
        categoryId: prop.type === 'TRANSFER' ? undefined : prop.categoryId ?? undefined,
        occurredAt: prop.occurredAtMillis,
        merchantName: prop.merchantName.trim() || 'Transaksi AI',
        note: prop.note || 'Dicatat lewat Asisten AI',
        tags: ['ai-agent'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      };
      const nextWallets = applyWalletDeltas(prev.wallets, calculateWalletDeltas(newTx), 1);
      setToast({ message: `Transaksi "${newTx.merchantName}" berhasil dicatat.` });
      return {
        ...prev,
        wallets: nextWallets,
        transactions: [newTx, ...prev.transactions],
        nextId: prev.nextId + 1,
        aiAgentMessages: (prev.aiAgentMessages ?? []).map((m) =>
          m.id !== messageId
            ? m
            : {
                ...m,
                proposals: m.proposals.map((p) =>
                  p.id === proposalId ? { ...p, status: 'APPROVED' as const } : p
                ),
              }
        ),
      };
    });
  };

  const handleAiApproveAllPending = (messageId: string) => {
    setState((prev) => {
      const msg = (prev.aiAgentMessages ?? []).find((m) => m.id === messageId);
      if (!msg) return prev;
      const pending = msg.proposals.filter((p) => p.status === 'PENDING' && p.amountIdr > 0);
      if (pending.length === 0) return prev;
      let nextWallets = prev.wallets;
      let nextTransactions = prev.transactions;
      let nextId = prev.nextId;
      const approvedIds = new Set<string>();
      for (const prop of pending) {
        const validWallet = nextWallets.find((w) => w.id === prop.walletId && !w.isArchived) ?? nextWallets.find((w) => !w.isArchived);
        if (!validWallet) continue;
        const destWalletId =
          prop.type === 'TRANSFER'
            ? nextWallets.find((w) => w.id === prop.destinationWalletId && !w.isArchived && w.id !== validWallet.id)?.id ??
              nextWallets.find((w) => !w.isArchived && w.id !== validWallet.id)?.id
            : undefined;
        if (prop.type === 'TRANSFER' && !destWalletId) continue;
        const newTx: Transaction = {
          id: nextId,
          type: prop.type,
          amountIdr: prop.amountIdr,
          interestOrFeeIdr: 0,
          sourceWalletId: validWallet.id,
          destinationWalletId: destWalletId,
          categoryId: prop.type === 'TRANSFER' ? undefined : prop.categoryId ?? undefined,
          occurredAt: prop.occurredAtMillis,
          merchantName: prop.merchantName.trim() || 'Transaksi AI',
          note: prop.note || 'Dicatat lewat Asisten AI',
          tags: ['ai-agent'],
          inputSource: 'MANUAL',
          isDraft: false,
          splits: [],
        };
        nextId += 1;
        nextWallets = applyWalletDeltas(nextWallets, calculateWalletDeltas(newTx), 1);
        nextTransactions = [newTx, ...nextTransactions];
        approvedIds.add(prop.id);
      }
      if (approvedIds.size > 0) {
        setToast({ message: `${approvedIds.size} transaksi berhasil disetujui & dicatat.` });
      }
      return {
        ...prev,
        wallets: nextWallets,
        transactions: nextTransactions,
        nextId,
        aiAgentMessages: (prev.aiAgentMessages ?? []).map((m) =>
          m.id !== messageId
            ? m
            : {
                ...m,
                proposals: m.proposals.map((p) =>
                  approvedIds.has(p.id) ? { ...p, status: 'APPROVED' as const } : p
                ),
              }
        ),
      };
    });
  };

  const handleAiDiscardProposal = (messageId: string, proposalId: string) => {
    setState((prev) => ({
      ...prev,
      aiAgentMessages: (prev.aiAgentMessages ?? []).map((m) =>
        m.id !== messageId
          ? m
          : {
              ...m,
              proposals: m.proposals.map((p) =>
                p.id === proposalId ? { ...p, status: 'DISCARDED' as const } : p
              ),
            }
      ),
    }));
  };

  const handleAiClearHistory = () => {
    setState((prev) => ({ ...prev, aiAgentMessages: [] }));
    setToast({ message: 'Riwayat percakapan dibersihkan.' });
  };

  const handlePullToRefresh = () => {
    if (activeTab === 'analytics') {
      const monthWindow = resolveAiPeriodWindow('MONTH');
      const fresh = generateLocalAiSummary(
        state.transactions,
        state.categories,
        budgetSummary,
        monthWindow,
        Date.now()
      );
      setState((p) => ({
        ...p,
        aiSummaryCache: { ...p.aiSummaryCache, [monthWindow.periodKey]: fresh },
      }));
      setToast({ message: 'Grafik & ringkasan AI disegarkan.' });
    } else if (
      (activeTab === 'transactions' && txSubTab === 'drafts') ||
      (activeTab === 'drawer' && activeDrawerRoute === 'notifications')
    ) {
      const msg =
        draftTransactions.length > 0
          ? `Antrean disegarkan · ${draftTransactions.length} draft menunggu konfirmasi. (Pemindaian notifikasi perangkat aktif penuh di APK Android).`
          : 'Antrean disegarkan · Tidak ada draft baru. (Pemindaian notifikasi perangkat aktif penuh di APK Android).';
      setToast({ message: msg });
    } else {
      setToast({ message: 'Data lokal disegarkan.' });
    }
  };

  const handleSaveTransaction = (
    draftTx: Omit<Transaction, 'id'>,
    existingId?: number,
    recurring?: RecurringConfigInput
  ) => {
    setState((prev) => {
      let nextWallets = prev.wallets;
      let nextTransactions = prev.transactions;
      let nextId = prev.nextId;
      let nextRecurring = prev.recurringRules;

      if (existingId != null) {
        const previousTx = prev.transactions.find((t) => t.id === existingId);
        if (previousTx) {
          nextWallets = applyWalletDeltas(nextWallets, calculateWalletDeltas(previousTx), -1);
        }
        const updatedTx: Transaction = { ...draftTx, id: existingId };
        nextWallets = applyWalletDeltas(nextWallets, calculateWalletDeltas(updatedTx), 1);
        nextTransactions = prev.transactions.map((t) => (t.id === existingId ? updatedTx : t));
        setToast({ message: 'Perubahan transaksi disimpan' });
      } else {
        const newTx: Transaction = { ...draftTx, id: nextId };
        nextId += 1;
        nextWallets = applyWalletDeltas(nextWallets, calculateWalletDeltas(newTx), 1);
        nextTransactions = [newTx, ...prev.transactions];

        if (recurring) {
          const catTitle =
            prev.categories.find((c) => c.id === draftTx.subCategoryId)?.name ??
            prev.categories.find((c) => c.id === draftTx.categoryId)?.name ??
            'Transaksi Berulang';
          const newRule: RecurringRule = {
            id: nextId,
            title: draftTx.merchantName || draftTx.note || catTitle,
            type: draftTx.type,
            amountIdr: draftTx.amountIdr,
            interestOrFeeIdr: draftTx.interestOrFeeIdr,
            walletId: draftTx.sourceWalletId,
            destinationWalletId: draftTx.destinationWalletId,
            categoryId: draftTx.categoryId,
            subCategoryId: draftTx.subCategoryId,
            frequency: recurring.frequency,
            customIntervalValue: recurring.customIntervalValue,
            customIntervalUnit: recurring.customIntervalUnit,
            nextDueAt: computeNextOccurrence(
              draftTx.occurredAt,
              recurring.frequency,
              recurring.customIntervalValue,
              recurring.customIntervalUnit
            ),
            note: draftTx.note,
            isActive: true,
          };
          nextId += 1;
          nextRecurring = [newRule, ...prev.recurringRules];
        }
        const triggersSalaryReset = isSalaryTransaction(
          newTx,
          prev.categories,
          prev.budgetSettings.salaryCategoryId
        );
        setToast({
          message: triggersSalaryReset
            ? 'Gaji tercatat! Anggaran periode baru telah direset.'
            : recurring
            ? 'Transaksi & jadwal berulang tersimpan'
            : 'Transaksi tersimpan atomik',
        });
      }

      return {
        ...prev,
        wallets: nextWallets,
        transactions: nextTransactions,
        recurringRules: nextRecurring,
        nextId,
      };
    });
  };

  const handleCreateCategory = (cat: Omit<Category, 'id'>): Category => {
    const newId = state.nextId;
    const created: Category = { ...cat, id: newId };
    setState((prev) => ({
      ...prev,
      categories: [...prev.categories, created],
      nextId: prev.nextId + 1,
    }));
    setToast({ message: `Kategori "${cat.name}" ditambahkan` });
    return created;
  };

  const handleUpdateCategory = (updated: Category) => {
    setState((prev) => {
      const previous = prev.categories.find((c) => c.id === updated.id);
      return {
        ...prev,
        categories: prev.categories.map((c) => (c.id === updated.id ? updated : c)),
        budgetSettings: {
          ...prev.budgetSettings,
          allocations: prev.budgetSettings.allocations.map((alloc) =>
            alloc.categoryId === updated.id
              ? {
                  ...alloc,
                  name:
                    previous && alloc.name.trim() === previous.name.trim()
                      ? updated.name
                      : alloc.name,
                  iconKey: updated.iconKey,
                  colorHex: updated.colorHex,
                }
              : alloc
          ),
        },
      };
    });
    setToast({ message: `Kategori "${updated.name}" diperbarui` });
  };

  const handleDeleteCategory = (categoryId: number) => {
    const target = state.categories.find((c) => c.id === categoryId);
    if (!target) return;
    const childIds = state.categories.filter((c) => c.parentId === categoryId).map((c) => c.id);
    const deletedSet = new Set<number>([categoryId, ...childIds]);

    setState((prev) => ({
      ...prev,
      categories: prev.categories.filter((c) => !deletedSet.has(c.id)),
      transactions: prev.transactions.map((tx) => {
        const hasDeletedSplit = tx.splits.some((sp) => deletedSet.has(sp.categoryId));
        return {
          ...tx,
          categoryId: tx.categoryId != null && deletedSet.has(tx.categoryId) ? undefined : tx.categoryId,
          subCategoryId:
            tx.subCategoryId != null && deletedSet.has(tx.subCategoryId) ? undefined : tx.subCategoryId,
          splits: hasDeletedSplit ? [] : tx.splits,
        };
      }),
      recurringRules: prev.recurringRules.map((rule) => ({
        ...rule,
        categoryId:
          rule.categoryId != null && deletedSet.has(rule.categoryId) ? undefined : rule.categoryId,
        subCategoryId:
          rule.subCategoryId != null && deletedSet.has(rule.subCategoryId) ? undefined : rule.subCategoryId,
      })),
      budgetSettings: {
        ...prev.budgetSettings,
        salaryCategoryId:
          prev.budgetSettings.salaryCategoryId != null &&
          deletedSet.has(prev.budgetSettings.salaryCategoryId)
            ? null
            : prev.budgetSettings.salaryCategoryId,
        allocations: prev.budgetSettings.allocations.map((alloc) =>
          alloc.categoryId != null && deletedSet.has(alloc.categoryId)
            ? { ...alloc, categoryId: undefined }
            : alloc
        ),
      },
    }));

    setFilterCategoryIds((prev) => prev.filter((id) => !deletedSet.has(id)));
    setToast({ message: `Kategori "${target.name}" dihapus` });
  };

  const handleDeleteCategories = (categoryIds: number[]) => {
    if (categoryIds.length === 0) return;
    const directSet = new Set(categoryIds);
    const childIds = state.categories
      .filter((c) => c.parentId != null && directSet.has(c.parentId))
      .map((c) => c.id);
    const deletedSet = new Set<number>([...directSet, ...childIds]);

    setState((prev) => ({
      ...prev,
      categories: prev.categories.filter((c) => !deletedSet.has(c.id)),
      transactions: prev.transactions.map((tx) => {
        const hasDeletedSplit = tx.splits.some((sp) => deletedSet.has(sp.categoryId));
        return {
          ...tx,
          categoryId: tx.categoryId != null && deletedSet.has(tx.categoryId) ? undefined : tx.categoryId,
          subCategoryId:
            tx.subCategoryId != null && deletedSet.has(tx.subCategoryId) ? undefined : tx.subCategoryId,
          splits: hasDeletedSplit ? [] : tx.splits,
        };
      }),
      recurringRules: prev.recurringRules.map((rule) => ({
        ...rule,
        categoryId:
          rule.categoryId != null && deletedSet.has(rule.categoryId) ? undefined : rule.categoryId,
        subCategoryId:
          rule.subCategoryId != null && deletedSet.has(rule.subCategoryId) ? undefined : rule.subCategoryId,
      })),
      budgetSettings: {
        ...prev.budgetSettings,
        salaryCategoryId:
          prev.budgetSettings.salaryCategoryId != null &&
          deletedSet.has(prev.budgetSettings.salaryCategoryId)
            ? null
            : prev.budgetSettings.salaryCategoryId,
        allocations: prev.budgetSettings.allocations.map((alloc) =>
          alloc.categoryId != null && deletedSet.has(alloc.categoryId)
            ? { ...alloc, categoryId: undefined }
            : alloc
        ),
      },
    }));

    setFilterCategoryIds((prev) => prev.filter((id) => !deletedSet.has(id)));
    setToast({ message: `${categoryIds.length} kategori dihapus` });
  };

  const handleDeleteRecurringRules = (ruleIds: number[]) => {
    if (ruleIds.length === 0) return;
    const idSet = new Set(ruleIds);
    setState((prev) => ({
      ...prev,
      recurringRules: prev.recurringRules.filter((r) => !idSet.has(r.id)),
    }));
    setToast({ message: `${ruleIds.length} jadwal berulang dihapus` });
  };

  const handleDeleteSavingsGoals = (goalIds: number[]) => {
    if (goalIds.length === 0) return;
    const idSet = new Set(goalIds);
    setState((prev) => ({
      ...prev,
      savingsGoals: prev.savingsGoals.filter((g) => !idSet.has(g.id)),
    }));
    setToast({ message: `${goalIds.length} target tabungan dihapus` });
  };

  const handleDeleteDebts = (debtIds: number[]) => {
    if (debtIds.length === 0) return;
    const idSet = new Set(debtIds);
    setState((prev) => ({
      ...prev,
      debts: prev.debts.filter((d) => !idSet.has(d.id)),
    }));
    setToast({ message: `${debtIds.length} catatan utang/piutang dihapus` });
  };

  const handleDeleteProducts = (ids: number[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    setState((prev) => ({
      ...prev,
      productCatalog: prev.productCatalog.filter((i) => !idSet.has(i.id)),
    }));
    setToast({ message: `${ids.length} produk dihapus dari katalog` });
  };

  const handleDeleteNotificationRules = (ids: number[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    setState((prev) => ({
      ...prev,
      notificationRules: prev.notificationRules.filter((r) => !idSet.has(r.id)),
    }));
    setToast({ message: `${ids.length} aturan notifikasi dihapus` });
  };

  const syncSalaryRecurringRule = (
    prev: PersistedState,
    cycleStartDay: number,
    preferredAmount?: number,
    onlyIfMissing = false
  ): PersistedState => {
    const existingIdx = prev.recurringRules.findIndex(
      (r) => r.note.includes('[AUTO_GAJI]') || r.title.trim().toLowerCase() === 'gaji bulanan'
    );
    const nextDue = computeNextSalaryDueMillis(cycleStartDay);
    const resolvedAmount =
      preferredAmount != null && preferredAmount > 0
        ? preferredAmount
        : prev.budgetSettings.manualBaseSalaryIdr > 0
        ? prev.budgetSettings.manualBaseSalaryIdr
        : 0;
    const salaryCatId =
      prev.budgetSettings.salaryCategoryId ??
      prev.categories.find((c) => c.kind === 'INCOME' && c.name.toLowerCase().includes('gaji'))?.id ??
      prev.categories.find((c) => c.kind === 'INCOME')?.id;
    const defaultWalletId =
      prev.preferences.defaultWalletId ?? prev.wallets.find((w) => !w.isArchived)?.id ?? 1;

    if (existingIdx >= 0) {
      if (onlyIfMissing) return prev;
      const existing = prev.recurringRules[existingIdx];
      const updated: RecurringRule = {
        ...existing,
        title: existing.title || 'Gaji Bulanan',
        type: 'INCOME',
        amountIdr: resolvedAmount > 0 ? resolvedAmount : existing.amountIdr,
        categoryId: salaryCatId ?? existing.categoryId,
        walletId: existing.walletId || defaultWalletId,
        frequency: 'MONTHLY',
        nextDueAt: nextDue,
        note: existing.note.includes('[AUTO_GAJI]')
          ? existing.note
          : `${existing.note ? `${existing.note} · ` : ''}[AUTO_GAJI]`,
        isActive: true,
      };
      return {
        ...prev,
        recurringRules: prev.recurringRules.map((r, i) => (i === existingIdx ? updated : r)),
      };
    }

    const newRule: RecurringRule = {
      id: prev.nextId,
      title: 'Gaji Bulanan',
      type: 'INCOME',
      amountIdr: resolvedAmount,
      interestOrFeeIdr: 0,
      walletId: defaultWalletId,
      categoryId: salaryCatId,
      frequency: 'MONTHLY',
      customIntervalValue: 1,
      customIntervalUnit: 'MONTHS',
      nextDueAt: nextDue,
      note: 'Otomatis dari tanggal gajian [AUTO_GAJI]',
      isActive: true,
    };
    return {
      ...prev,
      recurringRules: [newRule, ...prev.recurringRules],
      nextId: prev.nextId + 1,
    };
  };

  const autoSalarySyncedRef = useRef(false);
  useEffect(() => {
    if (!state.preferences.onboardingCompleted || autoSalarySyncedRef.current) return;
    autoSalarySyncedRef.current = true;
    const hasAutoSalary = state.recurringRules.some(
      (r) => r.note.includes('[AUTO_GAJI]') || r.title.trim().toLowerCase() === 'gaji bulanan'
    );
    if (!hasAutoSalary) {
      setState((prev) => syncSalaryRecurringRule(prev, prev.preferences.cycleStartDay, undefined, true));
    }
  }, [state.preferences.onboardingCompleted, state.preferences.cycleStartDay, state.recurringRules]);

  const handleSaveTrip = (trip: Omit<TripPlan, 'id' | 'createdAt'>, existingId?: number) => {
    setState((prev) => {
      if (existingId != null) {
        return {
          ...prev,
          trips: prev.trips.map((t) => (t.id === existingId ? { ...t, ...trip } : t)),
        };
      }
      return {
        ...prev,
        trips: [{ ...trip, id: prev.nextId, createdAt: Date.now() }, ...prev.trips],
        nextId: prev.nextId + 1,
      };
    });
    setToast({ message: existingId != null ? 'Jadwal liburan diperbarui' : 'Jadwal liburan ditambahkan' });
  };

  const handleDeleteTrips = (ids: number[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    setState((prev) => ({
      ...prev,
      trips: prev.trips.filter((t) => !idSet.has(t.id)),
      transactions: prev.transactions.map((tx) =>
        tx.tripId != null && idSet.has(tx.tripId) ? { ...tx, tripId: null } : tx
      ),
    }));
    setToast({ message: `${ids.length} jadwal liburan dihapus` });
  };

  const handleSaveReceiptTraining = (
    profile: Omit<ReceiptTrainingProfile, 'id' | 'sampleCount' | 'updatedAt'>
  ) => {
    setState((prev) => {
      const key = profile.merchantKeyword.trim().toLowerCase();
      if (!key) return prev;
      const existing = prev.receiptTrainingProfiles.find(
        (p) => p.merchantKeyword.trim().toLowerCase() === key
      );
      if (existing) {
        return {
          ...prev,
          receiptTrainingProfiles: prev.receiptTrainingProfiles.map((p) =>
            p.id === existing.id
              ? {
                  ...p,
                  totalLabelHint: profile.totalLabelHint || p.totalLabelHint,
                  useNextLine: profile.useNextLine,
                  sampleText: profile.sampleText || p.sampleText,
                  correctedAmountIdr:
                    profile.correctedAmountIdr > 0
                      ? profile.correctedAmountIdr
                      : p.correctedAmountIdr,
                  sampleCount: p.sampleCount + 1,
                  updatedAt: Date.now(),
                }
              : p
          ),
        };
      }
      return {
        ...prev,
        receiptTrainingProfiles: [
          { ...profile, id: prev.nextId, sampleCount: 1, updatedAt: Date.now() },
          ...prev.receiptTrainingProfiles,
        ],
        nextId: prev.nextId + 1,
      };
    });
    setToast({ message: `Pola struk "${profile.merchantKeyword}" berhasil dilatih` });
  };

  const handleDeleteReceiptTraining = (id: number) => {
    setState((prev) => ({
      ...prev,
      receiptTrainingProfiles: prev.receiptTrainingProfiles.filter((p) => p.id !== id),
    }));
    setToast({ message: 'Data latih struk dihapus' });
  };

  const handleRunDueRecurring = () => {
    const now = Date.now();
    let createdCount = 0;
    let salaryTriggered = false;
    setState((prev) => {
      let nextWallets = prev.wallets;
      const addedTxs: Transaction[] = [];
      let nextId = prev.nextId;
      const updatedRules = prev.recurringRules.map((rule) => {
        if (!rule.isActive || rule.nextDueAt > now) return rule;
        if (rule.amountIdr <= 0) return rule;
        let nextDue = rule.nextDueAt;
        let guard = 0;
        while (nextDue <= now && guard < 12) {
          const newTx: Transaction = {
            id: nextId,
            type: rule.type,
            amountIdr: rule.amountIdr,
            interestOrFeeIdr: rule.interestOrFeeIdr,
            sourceWalletId: rule.walletId,
            destinationWalletId: rule.destinationWalletId,
            categoryId: rule.categoryId,
            subCategoryId: rule.subCategoryId,
            occurredAt: nextDue,
            merchantName: rule.type === 'TRANSFER' ? rule.title : '',
            note: rule.note || rule.title || 'Dicatat otomatis dari jadwal berulang',
            tags: ['berulang'],
            inputSource: 'RECURRING',
            isDraft: false,
            recurringRuleId: rule.id,
            splits: [],
          };
          nextId += 1;
          createdCount += 1;
          if (isSalaryTransaction(newTx, prev.categories, prev.budgetSettings.salaryCategoryId)) {
            salaryTriggered = true;
          }
          addedTxs.push(newTx);
          nextWallets = applyWalletDeltas(nextWallets, calculateWalletDeltas(newTx), 1);
          nextDue = computeNextOccurrence(
            nextDue,
            rule.frequency,
            rule.customIntervalValue,
            rule.customIntervalUnit
          );
          guard += 1;
        }
        return { ...rule, nextDueAt: nextDue };
      });
      if (createdCount === 0) return prev;
      return {
        ...prev,
        wallets: nextWallets,
        transactions: [...addedTxs, ...prev.transactions],
        recurringRules: updatedRules,
        nextId,
      };
    });
    setToast({
      message:
        createdCount > 0
          ? salaryTriggered
            ? `${createdCount} transaksi berulang dicatat & anggaran periode baru direset`
            : `${createdCount} transaksi berulang jatuh tempo dicatat`
          : 'Belum ada transaksi berulang yang jatuh tempo',
    });
  };

  const handleSoftDelete = (txId: number) => {
    setState((prev) => {
      const target = prev.transactions.find((t) => t.id === txId && !t.deletedAt);
      if (!target) return prev;
      const reversedWallets = applyWalletDeltas(prev.wallets, calculateWalletDeltas(target), -1);
      return {
        ...prev,
        wallets: reversedWallets,
        transactions: prev.transactions.map((t) => (t.id === txId ? { ...t, deletedAt: Date.now() } : t)),
      };
    });
    setToast({ message: 'Transaksi dihapus', undoTxId: txId });
  };

  const handleBulkSoftDelete = (txIds: number[]) => {
    const uniqueIds = Array.from(new Set(txIds));
    if (uniqueIds.length === 0) return;
    const idSet = new Set(uniqueIds);
    const deletedIds: number[] = [];
    const now = Date.now();
    setState((prev) => {
      let wallets = prev.wallets;
      const nextTransactions = prev.transactions.map((t) => {
        if (!idSet.has(t.id) || t.deletedAt) return t;
        deletedIds.push(t.id);
        wallets = applyWalletDeltas(wallets, calculateWalletDeltas(t), -1);
        return { ...t, deletedAt: now };
      });
      if (deletedIds.length === 0) return prev;
      return {
        ...prev,
        wallets,
        transactions: nextTransactions,
      };
    });
    setSelectedTxIds([]);
    setSelectionModeEnabled(false);
    setBulkDeleteConfirmOpen(false);
    if (uniqueIds.length > 0) {
      setToast({
        message: `${uniqueIds.length} transaksi dihapus`,
        undoTxIds: uniqueIds,
      });
    }
  };

  const handleUndoDelete = (txId: number) => {
    setState((prev) => {
      const target = prev.transactions.find((t) => t.id === txId && t.deletedAt);
      if (!target) return prev;
      const restored: Transaction = { ...target, deletedAt: null };
      const updatedWallets = applyWalletDeltas(prev.wallets, calculateWalletDeltas(restored), 1);
      return {
        ...prev,
        wallets: updatedWallets,
        transactions: prev.transactions.map((t) => (t.id === txId ? restored : t)),
      };
    });
    setToast({ message: 'Transaksi dipulihkan' });
  };

  const handleUndoBulkDelete = (txIds: number[]) => {
    const idSet = new Set(txIds);
    if (idSet.size === 0) return;
    setState((prev) => {
      let wallets = prev.wallets;
      let restoredAny = false;
      const nextTransactions = prev.transactions.map((t) => {
        if (!idSet.has(t.id) || !t.deletedAt) return t;
        restoredAny = true;
        const restored: Transaction = { ...t, deletedAt: null };
        wallets = applyWalletDeltas(wallets, calculateWalletDeltas(restored), 1);
        return restored;
      });
      if (!restoredAny) return prev;
      return {
        ...prev,
        wallets,
        transactions: nextTransactions,
      };
    });
    setToast({ message: `${txIds.length} transaksi dipulihkan` });
  };

  const handleArchiveWallets = (walletIds: number[]) => {
    const uniqueIds = Array.from(new Set(walletIds));
    if (uniqueIds.length === 0) return;
    const idSet = new Set(uniqueIds);
    setState((prev) => {
      const nextWallets = prev.wallets.map((w) => (idSet.has(w.id) ? { ...w, isArchived: true } : w));
      const remainingActive = nextWallets.filter((w) => !w.isArchived);
      const nextDefault =
        prev.preferences.defaultWalletId != null && idSet.has(prev.preferences.defaultWalletId)
          ? remainingActive[0]?.id ?? null
          : prev.preferences.defaultWalletId;
      return {
        ...prev,
        wallets: nextWallets,
        preferences: {
          ...prev.preferences,
          defaultWalletId: nextDefault,
        },
      };
    });
    setSelectedWalletIds([]);
    setWalletSelectionModeEnabled(false);
    setBulkDeleteWalletsConfirmOpen(false);
    setToast({
      message: `${uniqueIds.length} dompet dihapus`,
      undoWalletIds: uniqueIds,
    });
  };

  const handleUndoArchiveWallets = (walletIds: number[]) => {
    const idSet = new Set(walletIds);
    if (idSet.size === 0) return;
    setState((prev) => {
      const nextWallets = prev.wallets.map((w) => (idSet.has(w.id) ? { ...w, isArchived: false } : w));
      const firstActive = nextWallets.find((w) => !w.isArchived)?.id ?? null;
      return {
        ...prev,
        wallets: nextWallets,
        preferences: {
          ...prev.preferences,
          defaultWalletId: prev.preferences.defaultWalletId ?? firstActive,
        },
      };
    });
    setToast({ message: `${walletIds.length} dompet dipulihkan` });
  };

  const handleConfirmDraft = (txId: number) => {
    setState((prev) => {
      const target = prev.transactions.find((t) => t.id === txId && t.isDraft && !t.deletedAt);
      if (!target) return prev;
      const posted: Transaction = { ...target, isDraft: false };
      const updatedWallets = applyWalletDeltas(prev.wallets, calculateWalletDeltas(posted), 1);
      return {
        ...prev,
        wallets: updatedWallets,
        transactions: prev.transactions.map((t) => (t.id === txId ? posted : t)),
      };
    });
    setToast({ message: 'Draft dikonfirmasi & saldo diperbarui' });
  };

  const handleReconcile = (walletId: number, actualBalanceIdr: number, note: string) => {
    setState((prev) => {
      const target = prev.wallets.find((w) => w.id === walletId);
      if (!target) return prev;
      const delta = actualBalanceIdr - target.balanceIdr;
      if (delta === 0) return prev;
      const adjTx: Transaction = {
        id: prev.nextId,
        type: 'ADJUSTMENT',
        amountIdr: delta,
        interestOrFeeIdr: 0,
        sourceWalletId: walletId,
        occurredAt: Date.now(),
        merchantName: 'Rekonsiliasi Saldo',
        note,
        tags: ['rekonsiliasi'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      };
      return {
        ...prev,
        wallets: prev.wallets.map((w) => (w.id === walletId ? { ...w, balanceIdr: actualBalanceIdr } : w)),
        transactions: [adjTx, ...prev.transactions],
        nextId: prev.nextId + 1,
      };
    });
    setToast({ message: 'Penyesuaian saldo dicatat' });
  };

  const handleImportEntries = (entries: ImportedEntry[]) => {
    if (entries.length === 0) return;
    let importedCount = 0;
    setState((prev) => {
      const nextWallets = [...prev.wallets];
      const nextCats = [...prev.categories];
      const addedTxs: Transaction[] = [];
      let nextId = prev.nextId;

      const getOrCreateWallet = (rawName: string): Wallet => {
        const clean = rawName.trim() || 'Uang Cash';
        const existing = nextWallets.find((w) => w.name.toLowerCase() === clean.toLowerCase());
        if (existing) return existing;
        const detectedBrand = detectBrandByName(clean);
        const lower = clean.toLowerCase();
        const inferredType: WalletType =
          detectedBrand?.defaultWalletType ??
          (lower.includes('cash') || lower.includes('tunai') || lower === 'kas'
            ? 'CASH'
            : lower.includes('kredit')
            ? 'CREDIT_CARD'
            : 'BANK');
        const created: Wallet = {
          id: nextId++,
          name: clean,
          type: inferredType,
          iconKey: detectedBrand?.key,
          balanceIdr: 0,
          initialBalanceIdr: 0,
        };
        nextWallets.push(created);
        return created;
      };

      const getOrCreateCat = (
        rawName: string | undefined,
        kind: 'EXPENSE' | 'INCOME',
        parentId: number | null = null
      ): Category | undefined => {
        const clean = rawName?.trim();
        if (!clean) return undefined;
        const found = nextCats.find(
          (c) =>
            c.name.toLowerCase() === clean.toLowerCase() &&
            c.kind === kind &&
            (parentId == null ? !c.parentId : c.parentId === parentId)
        );
        if (found) return found;
        const created: Category = {
          id: nextId++,
          name: clean,
          parentId,
          kind,
          iconKey: kind === 'INCOME' ? 'salary' : 'category',
          colorHex: kind === 'INCOME' ? '#16A34A' : '#0284C7',
          isDefault: false,
        };
        nextCats.push(created);
        return created;
      };

      for (const entry of entries) {
        if (entry.amountIdr <= 0 && entry.type !== 'ADJUSTMENT') continue;
        const srcWallet = getOrCreateWallet(entry.sourceWalletName);
        const destWallet =
          entry.type === 'TRANSFER' && entry.destinationWalletName
            ? getOrCreateWallet(entry.destinationWalletName)
            : undefined;
        const effType: TransactionType =
          entry.type === 'TRANSFER' && (!destWallet || destWallet.id === srcWallet.id)
            ? 'EXPENSE'
            : entry.type;

        const kind = effType === 'INCOME' ? 'INCOME' : 'EXPENSE';
        const parentCat =
          effType === 'TRANSFER' || effType === 'ADJUSTMENT'
            ? undefined
            : getOrCreateCat(entry.categoryName, kind, null) ??
              nextCats.find((c) => !c.parentId && c.kind === kind);
        const subCat =
          parentCat && entry.subCategoryName
            ? getOrCreateCat(entry.subCategoryName, kind, parentCat.id)
            : undefined;

        const tx: Transaction = {
          id: nextId++,
          type: effType,
          amountIdr: entry.amountIdr,
          interestOrFeeIdr: entry.feeIdr,
          sourceWalletId: srcWallet.id,
          destinationWalletId: effType === 'TRANSFER' ? destWallet?.id : undefined,
          categoryId: parentCat?.id,
          subCategoryId: subCat?.id,
          occurredAt: entry.occurredAt,
          merchantName: effType === 'TRANSFER' ? entry.merchantName : '',
          note: entry.note,
          tags: ['impor'],
          receiptCode: entry.receiptCode,
          inputSource: 'MANUAL',
          isDraft: false,
          splits: [],
        };
        addedTxs.push(tx);
        const deltas = calculateWalletDeltas(tx);
        for (const d of deltas) {
          const idx = nextWallets.findIndex((w) => w.id === d.walletId);
          if (idx >= 0) {
            nextWallets[idx] = { ...nextWallets[idx], balanceIdr: nextWallets[idx].balanceIdr + d.deltaIdr };
          }
        }
        importedCount++;
      }

      return {
        ...prev,
        wallets: nextWallets,
        categories: nextCats,
        transactions: [...addedTxs, ...prev.transactions],
        nextId,
      };
    });
    setPendingImport(null);
    setToast({ message: `Berhasil mengimpor ${importedCount} transaksi` });
  };

  if (!state.preferences.onboardingCompleted) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-4">
        <div className="w-full max-w-xl bg-white border border-slate-200 rounded-2xl p-6 sm:p-8 space-y-6">
          <div className="flex items-center gap-3.5">
            <img
              src="/assets/aistudio/DompetKu__1__dbaa206b.png"
              alt="DompetKu"
              className="h-14 w-14 rounded-2xl object-cover border border-slate-200 shrink-0"
            />
            <div>
              <p className="text-xs font-medium text-emerald-700">100% Offline-First · Tanpa Akun &amp; Cloud</p>
              <h1 className="text-2xl sm:text-3xl font-bold text-slate-900 tracking-tight">
                Selamat datang di DompetKu
              </h1>
            </div>
          </div>

          <p className="text-sm text-slate-600 leading-relaxed">
            Seluruh catatan keuangan tersimpan lokal di perangkat Anda dengan akurasi bilangan bulat Rupiah.
          </p>

          <div className="border-t border-slate-200 pt-5 space-y-4">
            <div>
              <p className="text-sm font-semibold text-slate-900">Mata Uang Utama</p>
              <p className="text-sm text-slate-600 mt-0.5">Rupiah Indonesia (IDR / Rp)</p>
            </div>

            <div>
              <p className="text-sm font-semibold text-slate-900 mb-2">Tanggal Awal Siklus Gajian</p>
              <div className="flex flex-wrap gap-2">
                {[1, 5, 10, 25, 28].map((day) => (
                  <button
                    key={day}
                    type="button"
                    onClick={() => setOnboardingDay(day)}
                    className={`min-h-[44px] px-4 rounded-xl text-sm font-medium border transition-colors ${
                      onboardingDay === day
                        ? 'bg-emerald-700 text-white border-emerald-700'
                        : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                    }`}
                  >
                    Tanggal {day}
                  </button>
                ))}
              </div>
            </div>

            <label className="flex items-center justify-between gap-4 py-2 cursor-pointer">
              <div>
                <span className="text-sm font-semibold text-slate-900 block">Kunci Aplikasi (PIN &amp; Biometrik)</span>
                <span className="text-xs text-slate-500">Opsional, dapat diubah kapan saja di Pengaturan</span>
              </div>
              <input
                type="checkbox"
                checked={onboardingLock}
                onChange={(e) => setOnboardingLock(e.target.checked)}
                className="h-5 w-5 accent-emerald-700"
              />
            </label>
          </div>

          <div className="grid sm:grid-cols-2 gap-3 pt-2">
            <button
              type="button"
              onClick={() => setState(createEmptyState(onboardingDay, onboardingLock))}
              className="min-h-[48px] px-5 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-sm font-semibold transition-colors"
            >
              Mulai Catat Keuangan
            </button>
            <button
              type="button"
              onClick={() => setState(createSampleState(onboardingDay, onboardingLock))}
              className="min-h-[48px] px-5 rounded-xl bg-white hover:bg-slate-50 text-slate-800 border border-slate-200 text-sm font-semibold transition-colors"
            >
              Mulai dengan Data Contoh
            </button>
          </div>
        </div>
      </div>
    );
  }

  const drawerTitle =
    activeDrawerRoute === 'ai_agent'
      ? 'Asisten AI Catat Cepat'
      : activeDrawerRoute === 'categories'
      ? 'Kelola Kategori & Subkategori'
      : activeDrawerRoute === 'recurring_goals'
      ? 'Tagihan Berulang & Target Tabungan'
      : activeDrawerRoute === 'trips'
      ? 'Pengeluaran Liburan'
      : activeDrawerRoute === 'debts'
      ? 'Buku Utang & Piutang'
      : activeDrawerRoute === 'catalog'
      ? 'Katalog Barcode & Latih Struk'
      : activeDrawerRoute === 'notifications'
      ? 'Otomatisasi & Parser Notifikasi'
      : activeDrawerRoute === 'import_export'
      ? 'Import & Export Data'
      : activeDrawerRoute === 'sample_data'
      ? 'Data Contoh & Privasi Lokal'
      : 'Pengaturan DompetKu';

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 pb-24 md:pb-12">
      {/* TopAppBar Material 3 Rata Kiri: Hamburger + DompetKu di kiri, maks 1 ikon utilitas di kanan (tanpa tombol Catat Cepat) */}
      <header className="sticky top-0 z-30 bg-white/95 backdrop-blur-md border-b border-slate-200">
        <div className="max-w-6xl mx-auto px-3 sm:px-6 h-14 flex items-center justify-between gap-4">
          <div className="flex items-center gap-1.5 min-w-0">
            <button
              type="button"
              onClick={() => setDrawerOpen(true)}
              aria-label="Buka menu navigasi"
              className="min-h-[44px] min-w-[44px] rounded-xl text-slate-700 hover:bg-slate-100 flex items-center justify-center shrink-0 transition-colors"
            >
              <MenuIcon />
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('home')}
              className="flex items-center gap-2 text-lg font-bold tracking-tight text-slate-900 whitespace-nowrap shrink-0 min-h-[44px] pr-2"
            >
              <img
                src="/assets/aistudio/DompetKu__1__dbaa206b.png"
                alt=""
                className="h-7 w-7 rounded-lg object-cover border border-slate-200 shrink-0"
              />
              <span>DompetKu</span>
            </button>
          </div>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            {(
              [
                ['home', 'Beranda'],
                ['transactions', 'Transaksi'],
                ['wallets', 'Dompet'],
                ['plans', 'Rencana'],
              ] as Array<[TabKey, string]>
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setActiveTab(key)}
                className={`whitespace-nowrap shrink-0 py-1 border-b-2 transition-colors ${
                  activeTab === key || (key === 'home' && activeTab === 'analytics')
                    ? 'border-emerald-700 text-emerald-800 font-semibold'
                    : 'border-transparent text-slate-600 hover:text-slate-900'
                }`}
              >
                {label}
              </button>
            ))}
          </nav>

          {/* Maksimal 1 ikon utilitas kontekstual di kanan atas: Antrean Draft (jika ada) atau Mode Privasi */}
          {draftTransactions.length > 0 ? (
            <button
              type="button"
              onClick={() => {
                setTxSubTab('drafts');
                setActiveTab('transactions');
              }}
              aria-label={`Antrean Draft (${draftTransactions.length})`}
              title={`Antrean Draft (${draftTransactions.length})`}
              className="relative min-h-[44px] min-w-[44px] rounded-xl text-slate-700 hover:bg-slate-100 flex items-center justify-center shrink-0 transition-colors"
            >
              <ReceiptLongIcon />
              <span className="absolute top-1.5 right-1.5 min-w-[17px] h-[17px] px-1 rounded-full bg-amber-600 text-white text-[10px] font-bold font-mono-num flex items-center justify-center">
                {draftTransactions.length}
              </span>
            </button>
          ) : (
            <button
              type="button"
              onClick={() =>
                setState((p) => ({
                  ...p,
                  preferences: { ...p.preferences, hideBalances: !p.preferences.hideBalances },
                }))
              }
              aria-label={state.preferences.hideBalances ? 'Tampilkan saldo' : 'Sembunyikan saldo'}
              title={state.preferences.hideBalances ? 'Tampilkan saldo' : 'Mode Privasi'}
              className="min-h-[44px] min-w-[44px] rounded-xl text-slate-700 hover:bg-slate-100 flex items-center justify-center shrink-0 transition-colors"
            >
              {state.preferences.hideBalances ? <EyeOffIcon /> : <EyeIcon />}
            </button>
          )}
        </div>
      </header>

      <main key={`${activeTab}-${activeDrawerRoute}`} className="max-w-6xl mx-auto px-4 sm:px-6 py-6 space-y-6 animate-saku-view">
        <PullToRefresh onRefresh={handlePullToRefresh} className="space-y-6">
        {activeTab === 'home' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
            <div className="lg:col-span-7 space-y-6">
              <section className="bg-emerald-900 text-white rounded-2xl p-6 space-y-5">
                <div className="flex items-center justify-between gap-4">
                  <div>
                    <p className="text-xs text-emerald-200">
                      Kekayaan Bersih · Siklus Tgl {state.preferences.cycleStartDay}
                    </p>
                    <p className="text-3xl font-bold font-mono-num tracking-tight mt-1">
                      {maskRupiah(summary.netWorth)}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      setState((p) => ({
                        ...p,
                        preferences: { ...p.preferences, hideBalances: !p.preferences.hideBalances },
                      }))
                    }
                    aria-label={state.preferences.hideBalances ? 'Tampilkan saldo' : 'Sembunyikan saldo'}
                    className="min-h-[44px] min-w-[44px] rounded-xl bg-emerald-800 hover:bg-emerald-700 flex items-center justify-center transition-colors"
                  >
                    {state.preferences.hideBalances ? <EyeOffIcon /> : <EyeIcon />}
                  </button>
                </div>

                <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 pt-4 border-t border-emerald-800/80">
                  <div className="bg-emerald-50 rounded-xl px-3.5 py-2.5">
                    <p className="text-xs font-medium text-emerald-900">Pemasukan Siklus</p>
                    <p className="text-base sm:text-lg font-bold font-mono-num text-[#16A34A] mt-0.5">
                      {state.preferences.hideBalances
                        ? '+Rp••••••'
                        : formatRupiah(summary.totalIncome, summary.totalIncome > 0)}
                    </p>
                  </div>
                  <div className="bg-rose-50 rounded-xl px-3.5 py-2.5">
                    <p className="text-xs font-medium text-rose-900">Pengeluaran Siklus</p>
                    <p className="text-base sm:text-lg font-bold font-mono-num text-[#DC2626] mt-0.5">
                      {state.preferences.hideBalances
                        ? '-Rp••••••'
                        : formatRupiah(-summary.totalExpense)}
                    </p>
                  </div>
                  <div className="col-span-2 sm:col-span-1 bg-white/10 rounded-xl px-3.5 py-2.5">
                    <p className="text-xs font-medium text-emerald-100">Arus Kas Bersih</p>
                    <p
                      className={`text-base sm:text-lg font-bold font-mono-num mt-0.5 ${
                        summary.netCashflow > 0
                          ? 'text-[#4ADE80]'
                          : summary.netCashflow < 0
                          ? 'text-[#F87171]'
                          : 'text-white'
                      }`}
                    >
                      {maskRupiah(summary.netCashflow, summary.netCashflow > 0)}
                    </p>
                  </div>
                </div>
              </section>

              <div className="grid grid-cols-2 gap-3">
                <button
                  type="button"
                  onClick={() =>
                    setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: false })
                  }
                  className="min-h-[52px] px-4 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-slate-900 text-sm font-semibold flex items-center justify-center gap-2 transition-colors"
                >
                  <AddIcon size={16} />
                  <span>Catat Transaksi</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: true })
                  }
                  className="min-h-[52px] px-4 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-slate-900 text-sm font-semibold flex items-center justify-center gap-2 transition-colors"
                >
                  <QrCodeScannerIcon />
                  <span>Scan Struk</span>
                </button>
              </div>

              <button
                type="button"
                onClick={() => {
                  setActiveDrawerRoute('ai_agent');
                  setActiveTab('drawer');
                }}
                className="w-full rounded-xl border border-emerald-200 bg-emerald-50/70 hover:bg-emerald-50 px-4 py-3 flex items-center justify-between gap-3 text-left transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <span className="w-9 h-9 rounded-lg bg-emerald-100 text-emerald-700 flex items-center justify-center shrink-0">
                    <SparklesIcon />
                  </span>
                  <div className="min-w-0">
                    <p className="text-sm font-semibold text-slate-900 truncate">Asisten AI Catat Cepat</p>
                    <p className="text-[11px] text-slate-600 truncate">
                      Tulis singkat banyak transaksi sekaligus atau tanya saldo &amp; anggaran
                    </p>
                  </div>
                </div>
                <span className="text-xs font-semibold text-emerald-700 shrink-0">Buka</span>
              </button>

              <HomeExpenseChartPreviewCard
                transactions={state.transactions}
                categories={state.categories}
                budgetSummary={budgetSummary}
                cachedMonthSummary={state.aiSummaryCache[resolveAiPeriodWindow('MONTH').periodKey]}
                cycleStartMillis={summary.startMillis}
                cycleEndMillis={summary.endMillis}
                hideBalances={state.preferences.hideBalances}
                onOpenAnalytics={() => setActiveTab('analytics')}
              />

              <HomeBudgetPreviewCard
                budgetSummary={budgetSummary}
                hideBalances={state.preferences.hideBalances}
                onOpenBudget={() => {
                  setPlansSubTab('budget');
                  setActiveTab('plans');
                }}
              />

              <section className="bg-white border border-slate-200 rounded-2xl p-5">
                {(() => {
                  const recentList = postedTransactions.slice(0, 6);
                  const visibleRecentIds = recentList.map((t) => t.id);
                  const activeRecentSelected = selectedTxIds.filter((id) => visibleRecentIds.includes(id));
                  const recentSelectionActive = selectionModeEnabled || activeRecentSelected.length > 0;
                  const allRecentSelected =
                    visibleRecentIds.length > 0 && activeRecentSelected.length === visibleRecentIds.length;
                  return (
                    <>
                      <div className="flex items-center justify-between mb-3">
                        <h2 className="text-base font-semibold text-slate-900">Transaksi Terbaru</h2>
                        <button
                          type="button"
                          onClick={() => {
                            setTxSubTab('history');
                            setActiveTab('transactions');
                          }}
                          className="text-xs font-semibold text-emerald-700 hover:underline min-h-[40px] px-2"
                        >
                          Lihat Semua
                        </button>
                      </div>

                      {recentSelectionActive && (
                        <div className="mb-3 p-2.5 rounded-xl bg-emerald-50 border border-emerald-200 flex flex-wrap items-center justify-between gap-2">
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => {
                                setSelectedTxIds([]);
                                setSelectionModeEnabled(false);
                              }}
                              className="min-h-[36px] px-2.5 rounded-lg text-xs font-semibold text-slate-700 hover:bg-emerald-100"
                            >
                              Batal
                            </button>
                            <span className="text-xs font-semibold text-emerald-950">
                              {activeRecentSelected.length} dipilih
                            </span>
                          </div>
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() =>
                                setSelectedTxIds(allRecentSelected ? [] : visibleRecentIds)
                              }
                              className="min-h-[36px] px-3 rounded-lg text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                            >
                              {allRecentSelected ? 'Kosongkan' : 'Pilih Semua'}
                            </button>
                            <button
                              type="button"
                              disabled={activeRecentSelected.length === 0}
                              onClick={() => {
                                setSelectedTxIds(activeRecentSelected);
                                setBulkDeleteConfirmOpen(true);
                              }}
                              className="min-h-[36px] px-3 rounded-lg bg-[#DC2626] disabled:opacity-40 text-white text-xs font-semibold flex items-center gap-1"
                            >
                              <DeleteOutlineIcon />
                              <span>Hapus ({activeRecentSelected.length})</span>
                            </button>
                          </div>
                        </div>
                      )}

                      {postedTransactions.length === 0 ? (
                        <p className="text-sm text-slate-500 py-6">
                          Belum ada transaksi tercatat. Ketuk tombol + di bawah untuk memulai.
                        </p>
                      ) : (
                        <div className="divide-y divide-slate-100">
                          {recentList.map((tx) => {
                            const isSelected = activeRecentSelected.includes(tx.id);
                            const toggleItem = () => {
                              setSelectionModeEnabled(true);
                              setSelectedTxIds((prev) =>
                                prev.includes(tx.id) ? prev.filter((id) => id !== tx.id) : [...prev, tx.id]
                              );
                            };
                            return (
                              <TransactionItemRow
                                key={tx.id}
                                tx={tx}
                                wallets={state.wallets}
                                categories={state.categories}
                                hideBalance={state.preferences.hideBalances}
                                isSelectionMode={recentSelectionActive}
                                isSelected={isSelected}
                                onLongPress={toggleItem}
                                onToggleSelect={toggleItem}
                                onEdit={() =>
                                  setModalConfig({ open: true, editingTx: tx, initialType: tx.type, openScan: false })
                                }
                                onDelete={() => handleSoftDelete(tx.id)}
                              />
                            );
                          })}
                        </div>
                      )}
                    </>
                  );
                })()}
              </section>
            </div>

            <aside className="lg:col-span-5 space-y-4">
              <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <h2 className="text-base font-semibold text-slate-900">Dompet Aktif</h2>
                  <button
                    type="button"
                    onClick={() => setActiveTab('wallets')}
                    className="text-xs font-semibold text-emerald-700 hover:underline min-h-[40px] px-2"
                  >
                    Kelola &amp; Transfer
                  </button>
                </div>
                <div className="divide-y divide-slate-100">
                  {activeWallets.map((w) => (
                    <div key={w.id} className="py-3 flex items-center justify-between gap-3">
                      <div className="flex items-center gap-3 min-w-0">
                        <WalletBrandBadge name={w.name} type={w.type} iconKey={w.iconKey} size={38} />
                        <div className="min-w-0">
                          <p className="text-sm font-semibold text-slate-900 truncate">{w.name}</p>
                          <p className="text-xs text-slate-500 truncate">
                            {WALLET_GROUP_LABELS[w.type]}
                            {w.accountLabel ? ` · ${w.accountLabel}` : ''}
                          </p>
                        </div>
                      </div>
                      <p className="text-sm font-semibold font-mono-num text-slate-900 shrink-0">
                        {maskRupiah(w.balanceIdr)}
                      </p>
                    </div>
                  ))}
                </div>
              </section>
            </aside>
          </div>
        )}

        {activeTab === 'analytics' && (
          <ExpenseAnalyticsView
            transactions={state.transactions}
            categories={state.categories}
            budgetSummary={budgetSummary}
            aiSummaryCache={state.aiSummaryCache}
            onSaveAiSummary={(record) => {
              setState((prev) => ({
                ...prev,
                aiSummaryCache: { ...prev.aiSummaryCache, [record.periodKey]: record },
              }));
              setToast({ message: 'Ringkasan Summarize AI diperbarui' });
            }}
            cycleStartMillis={summary.startMillis}
            cycleEndMillis={summary.endMillis}
            hideBalances={state.preferences.hideBalances}
            onBack={() => setActiveTab('home')}
          />
        )}

        {activeTab === 'transactions' && (() => {
          const visibleTxIds = filteredTransactions.map((t) => t.id);
          const activeSelectedIds = selectedTxIds.filter((id) => visibleTxIds.includes(id));
          const isSelectionMode = selectionModeEnabled || activeSelectedIds.length > 0;
          const allVisibleSelected =
            visibleTxIds.length > 0 && activeSelectedIds.length === visibleTxIds.length;
          return (
          <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-center gap-1 p-1 bg-slate-100 rounded-lg">
                <button
                  type="button"
                  onClick={() => setTxSubTab('history')}
                  className={`min-h-[40px] px-4 text-xs font-semibold rounded-md transition-colors ${
                    txSubTab === 'history' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600'
                  }`}
                >
                  Riwayat ({filteredTransactions.length})
                </button>
                <button
                  type="button"
                  onClick={() => setTxSubTab('drafts')}
                  className={`min-h-[40px] px-4 text-xs font-semibold rounded-md transition-colors ${
                    txSubTab === 'drafts' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600'
                  }`}
                >
                  Antrean Draft ({draftTransactions.length})
                </button>
              </div>
              <div className="flex items-center gap-2">
                {filteredTransactions.length > 0 && (
                  <button
                    type="button"
                    onClick={() => {
                      if (isSelectionMode) {
                        setSelectedTxIds([]);
                        setSelectionModeEnabled(false);
                      } else {
                        setSelectionModeEnabled(true);
                      }
                    }}
                    className={`min-h-[44px] px-3.5 rounded-xl border text-xs font-semibold transition-colors ${
                      isSelectionMode
                        ? 'bg-emerald-50 border-emerald-300 text-emerald-800'
                        : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    {isSelectionMode ? 'Selesai Pilih' : 'Pilih Banyak'}
                  </button>
                )}
                <button
                  type="button"
                  onClick={() =>
                    setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: false })
                  }
                  className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
                >
                  Tambah Transaksi
                </button>
              </div>
            </div>

            {isSelectionMode && (
              <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setSelectedTxIds([]);
                      setSelectionModeEnabled(false);
                    }}
                    className="min-h-[38px] px-3 rounded-lg text-xs font-semibold text-slate-700 hover:bg-emerald-100"
                  >
                    Batal
                  </button>
                  <span className="text-xs font-semibold text-emerald-950">
                    {activeSelectedIds.length} transaksi dipilih
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setSelectedTxIds(allVisibleSelected ? [] : visibleTxIds)}
                    className="min-h-[38px] px-3 rounded-lg text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                  >
                    {allVisibleSelected ? 'Kosongkan' : 'Pilih Semua'}
                  </button>
                  <button
                    type="button"
                    disabled={activeSelectedIds.length === 0}
                    onClick={() => {
                      setSelectedTxIds(activeSelectedIds);
                      setBulkDeleteConfirmOpen(true);
                    }}
                    className="min-h-[38px] px-3.5 rounded-lg bg-[#DC2626] disabled:opacity-40 text-white text-xs font-semibold flex items-center gap-1.5"
                  >
                    <DeleteOutlineIcon />
                    <span>Hapus ({activeSelectedIds.length})</span>
                  </button>
                </div>
              </div>
            )}

            {/* Filter ringkas: pencarian + chip waktu (termasuk Sepanjang Masa) & Tipe/Kategori */}
            <div className="grid grid-cols-1 sm:grid-cols-12 gap-2.5">
              <div className="sm:col-span-6 relative">
                <span className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400">
                  <SearchIcon />
                </span>
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Cari keterangan, kategori, atau dompet..."
                  className="w-full min-h-[44px] pl-10 pr-3 rounded-xl border border-slate-200 text-sm focus:outline-none focus:border-emerald-700"
                />
              </div>
              <button
                type="button"
                onClick={() => setShowDateFilterPopup(true)}
                className={`sm:col-span-3 min-h-[44px] px-3 rounded-xl border text-xs font-semibold flex items-center justify-center gap-1.5 transition-colors ${
                  datePreset !== 'LAST_1_MONTH'
                    ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                    : 'bg-slate-50 border-slate-200 text-slate-700 hover:bg-slate-100'
                }`}
              >
                <CalendarIcon />
                <span className="truncate">
                  {datePreset === 'CUSTOM'
                    ? `${customStartDate} s/d ${customEndDate}`
                    : DATE_PRESET_LABELS[datePreset]}
                </span>
              </button>
              <button
                type="button"
                onClick={() => setShowTypeCategoryPopup(true)}
                className={`sm:col-span-3 min-h-[44px] px-3 rounded-xl border text-xs font-semibold flex items-center justify-center gap-1.5 transition-colors ${
                  filterTypes.length > 0 || filterCategoryIds.length > 0
                    ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                    : 'bg-slate-50 border-slate-200 text-slate-700 hover:bg-slate-100'
                }`}
              >
                <FilterIcon />
                <span className="truncate">
                  {(() => {
                    const hasTypes = filterTypes.length > 0;
                    const hasCats = filterCategoryIds.length > 0;
                    if (!hasTypes && !hasCats) return 'Tipe & Kategori';
                    const typePart = !hasTypes
                      ? ''
                      : filterTypes.length === 1
                      ? TYPE_LABELS[filterTypes[0]]
                      : `${filterTypes.length} Tipe`;
                    const catPart = !hasCats
                      ? ''
                      : filterCategoryIds.length === 1
                      ? state.categories.find((c) => c.id === filterCategoryIds[0])?.name ?? '1 Kategori'
                      : `${filterCategoryIds.length} Kategori`;
                    if (typePart && catPart) return `${typePart} · ${catPart}`;
                    return typePart || catPart;
                  })()}
                </span>
              </button>
            </div>

            {/* Shortcut chip Sepanjang Masa & Siklus agar mudah dijangkau 1 ketukan */}
            <div className="flex flex-wrap gap-1.5">
              {(
                [
                  ['LAST_1_DAY', 'Hari Ini'],
                  ['LAST_1_WEEK', 'Minggu Ini'],
                  ['LAST_1_MONTH', 'Bulan Ini'],
                  ['CYCLE', 'Siklus Gajian'],
                  ['ALL_TIME', 'Sepanjang Masa'],
                ] as Array<[DateFilterPreset, string]>
              ).map(([preset, label]) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => setDatePreset(preset)}
                  className={`min-h-[34px] px-3 rounded-xl border text-xs font-semibold transition-colors ${
                    datePreset === preset
                      ? 'bg-emerald-700 text-white border-emerald-700'
                      : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            {(() => {
              const totalExpense = filteredTransactions
                .filter((t) => t.type === 'EXPENSE')
                .reduce((acc, t) => acc + t.amountIdr + t.interestOrFeeIdr, 0);
              const totalIncome = filteredTransactions
                .filter((t) => t.type === 'INCOME')
                .reduce((acc, t) => acc + t.amountIdr, 0);
              const showOnlyExpense = filterTypes.length === 1 && filterTypes[0] === 'EXPENSE';
              const showOnlyIncome = filterTypes.length === 1 && filterTypes[0] === 'INCOME';
              return (
                <div className={`grid gap-3 ${showOnlyExpense || showOnlyIncome ? 'grid-cols-1' : 'grid-cols-1 sm:grid-cols-2'}`}>
                  {!showOnlyExpense && (
                    <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 px-4 py-3 flex items-center justify-between gap-2">
                      <div>
                        <p className="text-[11px] font-semibold uppercase tracking-wide text-emerald-800">
                          Total Pemasukan
                        </p>
                        <p className="text-xs text-slate-600">{DATE_PRESET_LABELS[datePreset]}</p>
                      </div>
                      <p className="text-base sm:text-lg font-bold font-mono-num text-[#16A34A]">
                        {maskRupiah(totalIncome)}
                      </p>
                    </div>
                  )}
                  {!showOnlyIncome && (
                    <div className="rounded-xl border border-rose-200 bg-rose-50/70 px-4 py-3 flex items-center justify-between gap-2">
                      <div>
                        <p className="text-[11px] font-semibold uppercase tracking-wide text-rose-800">
                          Total Pengeluaran
                        </p>
                        <p className="text-xs text-slate-600">{DATE_PRESET_LABELS[datePreset]}</p>
                      </div>
                      <p className="text-base sm:text-lg font-bold font-mono-num text-[#DC2626]">
                        {maskRupiah(totalExpense)}
                      </p>
                    </div>
                  )}
                </div>
              );
            })()}

            {txSubTab === 'drafts' && (
              <div className="rounded-xl border border-emerald-200 bg-emerald-50/70 px-4 py-3">
                <p className="text-xs font-semibold text-emerald-900">Cek Notifikasi Terbaru</p>
                <p className="text-[11px] text-slate-600 mt-0.5">
                  Tarik layar ke bawah lalu lepas untuk menyegarkan antrean notifikasi aktif agar transaksi tidak telat masuk ke Antrean Draft.
                </p>
              </div>
            )}

            {filteredTransactions.length === 0 ? (
              <div className="py-8 text-center space-y-2">
                <p className="text-sm text-slate-500">Tidak ada transaksi pada rentang filter ini.</p>
                {(datePreset !== 'ALL_TIME' || filterTypes.length > 0 || filterCategoryIds.length > 0 || searchQuery) && (
                  <button
                    type="button"
                    onClick={() => {
                      setDatePreset('ALL_TIME');
                      setFilterTypes([]);
                      setFilterCategoryIds([]);
                      setSearchQuery('');
                    }}
                    className="min-h-[40px] px-4 rounded-xl text-xs font-semibold text-emerald-700 hover:underline"
                  >
                    Tampilkan Sepanjang Masa
                  </button>
                )}
              </div>
            ) : (
              <div className="divide-y divide-slate-100">
                {filteredTransactions.map((tx) => {
                  const isSelected = activeSelectedIds.includes(tx.id);
                  const toggleItem = () => {
                    setSelectionModeEnabled(true);
                    setSelectedTxIds((prev) =>
                      prev.includes(tx.id) ? prev.filter((id) => id !== tx.id) : [...prev, tx.id]
                    );
                  };
                  return (
                    <div key={tx.id} className="py-1">
                      <TransactionItemRow
                        tx={tx}
                        wallets={state.wallets}
                        categories={state.categories}
                        hideBalance={state.preferences.hideBalances}
                        isSelectionMode={isSelectionMode}
                        isSelected={isSelected}
                        onLongPress={toggleItem}
                        onToggleSelect={toggleItem}
                        onEdit={() =>
                          setModalConfig({ open: true, editingTx: tx, initialType: tx.type, openScan: false })
                        }
                        onDelete={() => handleSoftDelete(tx.id)}
                        onConfirmDraft={tx.isDraft ? () => handleConfirmDraft(tx.id) : undefined}
                      />
                    </div>
                  );
                })}
              </div>
            )}
          </section>
          );
        })()}

        {activeTab === 'wallets' && (() => {
          const visibleWalletIds = activeWallets.map((w) => w.id);
          const activeSelectedWalletIds = selectedWalletIds.filter((id) => visibleWalletIds.includes(id));
          const isWalletSelectionMode = walletSelectionModeEnabled || activeSelectedWalletIds.length > 0;
          const allWalletsSelected =
            visibleWalletIds.length > 0 && activeSelectedWalletIds.length === visibleWalletIds.length;
          return (
          <div className="space-y-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h1 className="text-xl font-bold text-slate-900">Dompet &amp; Transfer</h1>
                <p className="text-sm text-slate-500">
                  Ketuk kartu untuk edit, atau tap &amp; tahan untuk memilih dompet yang ingin dihapus.
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                {activeWallets.length > 0 && (
                  <button
                    type="button"
                    onClick={() => {
                      if (isWalletSelectionMode) {
                        setSelectedWalletIds([]);
                        setWalletSelectionModeEnabled(false);
                      } else {
                        setWalletSelectionModeEnabled(true);
                      }
                    }}
                    className={`min-h-[44px] px-3.5 rounded-xl border text-sm font-semibold transition-colors ${
                      isWalletSelectionMode
                        ? 'bg-emerald-50 border-emerald-300 text-emerald-800'
                        : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    {isWalletSelectionMode ? 'Selesai Pilih' : 'Pilih Banyak'}
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => setWalletFormModal({ open: true, editing: null })}
                  className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
                >
                  Tambah Dompet
                </button>
                <button
                  type="button"
                  onClick={() =>
                    setModalConfig({ open: true, editingTx: null, initialType: 'TRANSFER', openScan: false })
                  }
                  className="min-h-[44px] px-4 rounded-xl bg-white border border-slate-200 text-slate-800 text-sm font-semibold flex items-center gap-1.5"
                >
                  <SwapHorizIcon />
                  <span>Transfer</span>
                </button>
              </div>
            </div>

            {isWalletSelectionMode && (
              <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setSelectedWalletIds([]);
                      setWalletSelectionModeEnabled(false);
                    }}
                    className="min-h-[38px] px-3 rounded-lg text-xs font-semibold text-slate-700 hover:bg-emerald-100"
                  >
                    Batal
                  </button>
                  <span className="text-xs font-semibold text-emerald-950">
                    {activeSelectedWalletIds.length} dompet dipilih
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setSelectedWalletIds(allWalletsSelected ? [] : visibleWalletIds)}
                    className="min-h-[38px] px-3 rounded-lg text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
                  >
                    {allWalletsSelected ? 'Kosongkan' : 'Pilih Semua'}
                  </button>
                  <button
                    type="button"
                    disabled={activeSelectedWalletIds.length === 0}
                    onClick={() => {
                      setSelectedWalletIds(activeSelectedWalletIds);
                      setBulkDeleteWalletsConfirmOpen(true);
                    }}
                    className="min-h-[38px] px-3.5 rounded-lg bg-[#DC2626] disabled:opacity-40 text-white text-xs font-semibold flex items-center gap-1.5"
                  >
                    <DeleteOutlineIcon />
                    <span>Hapus ({activeSelectedWalletIds.length})</span>
                  </button>
                </div>
              </div>
            )}

            {(() => {
              const investmentWallets = activeWallets.filter((w) => w.type === 'INVESTMENT');
              if (investmentWallets.length === 0) return null;
              const totalAssets = investmentWallets.reduce((acc, w) => acc + w.balanceIdr, 0);
              const totalCash = investmentWallets.reduce((acc, w) => acc + (w.cashBalanceIdr ?? 0), 0);
              return (
                <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <h2 className="text-base font-bold text-slate-900">Investasi &amp; Kas (RDN)</h2>
                      <p className="text-xs text-slate-500 mt-0.5">
                        Pisahkan nilai aset investasi dengan saldo kas siap beli (RDN) di tiap aplikasi.
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => setBrokerInfoOpen(true)}
                      className="min-h-[38px] px-3.5 rounded-xl border border-emerald-200 bg-emerald-50 text-emerald-800 text-xs font-semibold hover:bg-emerald-100 transition-colors"
                    >
                      Hubungkan Bibit / Bareksa
                    </button>
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                    <div className="rounded-xl bg-slate-50 border border-slate-200 px-4 py-3">
                      <p className="text-[11px] font-semibold text-slate-500 uppercase">Nilai Aset</p>
                      <p className="text-base font-bold font-mono-num text-slate-900 mt-0.5">{maskRupiah(totalAssets)}</p>
                    </div>
                    <div className="rounded-xl bg-emerald-50/70 border border-emerald-200 px-4 py-3">
                      <p className="text-[11px] font-semibold text-emerald-800 uppercase">Kas / RDN</p>
                      <p className="text-base font-bold font-mono-num text-emerald-900 mt-0.5">{maskRupiah(totalCash)}</p>
                    </div>
                    <div className="rounded-xl bg-slate-900 px-4 py-3">
                      <p className="text-[11px] font-semibold text-slate-300 uppercase">Total Portofolio</p>
                      <p className="text-base font-bold font-mono-num text-white mt-0.5">
                        {maskRupiah(totalAssets + totalCash)}
                      </p>
                    </div>
                  </div>
                </section>
              );
            })()}

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {activeWallets.map((wallet) => {
                const isSelected = activeSelectedWalletIds.includes(wallet.id);
                const toggleWallet = () => {
                  setWalletSelectionModeEnabled(true);
                  setSelectedWalletIds((prev) =>
                    prev.includes(wallet.id) ? prev.filter((id) => id !== wallet.id) : [...prev, wallet.id]
                  );
                };
                return (
                  <WalletCardItem
                    key={wallet.id}
                    wallet={wallet}
                    formattedBalance={maskRupiah(wallet.balanceIdr)}
                    formattedCashBalance={
                      wallet.type === 'INVESTMENT' ? maskRupiah(wallet.cashBalanceIdr ?? 0) : undefined
                    }
                    isSelectionMode={isWalletSelectionMode}
                    isSelected={isSelected}
                    onLongPress={toggleWallet}
                    onToggleSelect={toggleWallet}
                    onEdit={() => setWalletFormModal({ open: true, editing: wallet })}
                    onReconcile={() => setReconcileTarget(wallet)}
                    onEditCash={
                      wallet.type === 'INVESTMENT'
                        ? () => {
                            setInvestmentCashModal(wallet);
                            setInvestmentCashText(
                              wallet.cashBalanceIdr && wallet.cashBalanceIdr > 0
                                ? String(wallet.cashBalanceIdr)
                                : ''
                            );
                          }
                        : undefined
                    }
                  />
                );
              })}
            </div>
          </div>
          );
        })()}

        {activeTab === 'plans' && (
          <div className="space-y-4">
            <div className="inline-flex items-center gap-1 p-1 bg-slate-200/70 rounded-xl">
              <button
                type="button"
                onClick={() => setPlansSubTab('budget')}
                className={`min-h-[40px] px-4 rounded-lg text-xs sm:text-sm font-semibold transition-colors ${
                  plansSubTab === 'budget'
                    ? 'bg-white text-emerald-800 shadow-xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Anggaran Gaji
              </button>
              <button
                type="button"
                onClick={() => setPlansSubTab('recurring')}
                className={`min-h-[40px] px-4 rounded-lg text-xs sm:text-sm font-semibold transition-colors ${
                  plansSubTab === 'recurring'
                    ? 'bg-white text-emerald-800 shadow-xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Berulang &amp; Target ({state.recurringRules.length + state.savingsGoals.length})
              </button>
            </div>

            {plansSubTab === 'budget' ? (
              <BudgetPlannerView
                settings={state.budgetSettings}
                budgetSummary={budgetSummary}
                categories={state.categories}
                wallets={activeWallets}
                hideBalances={state.preferences.hideBalances}
                onSaveSettings={(nextBudgetSettings) => {
                  setState((p) => {
                    const updated = { ...p, budgetSettings: nextBudgetSettings };
                    return syncSalaryRecurringRule(
                      updated,
                      updated.preferences.cycleStartDay,
                      nextBudgetSettings.manualBaseSalaryIdr
                    );
                  });
                  setToast({ message: 'Pengaturan anggaran & jadwal gaji disimpan' });
                }}
                onResetManualNow={() => {
                  const maxTxId = state.transactions.reduce((m, t) => Math.max(m, t.id), 0);
                  setState((p) => ({
                    ...p,
                    budgetSettings: {
                      ...p.budgetSettings,
                      lastManualResetAt: Date.now(),
                      lastManualResetAnchorTxId: maxTxId,
                    },
                  }));
                  setToast({ message: 'Periode anggaran direset mulai sekarang' });
                }}
                onRecordSalary={(salaryCategoryId) =>
                  setModalConfig({
                    open: true,
                    editingTx: null,
                    initialType: 'INCOME',
                    initialCategoryId: salaryCategoryId ?? undefined,
                    openScan: false,
                  })
                }
                onRecordTransferToTarget={(walletId) =>
                  setModalConfig({
                    open: true,
                    editingTx: null,
                    initialType: 'TRANSFER',
                    initialDestWalletId: walletId,
                    openScan: false,
                  })
                }
              />
            ) : (
              <RecurringAndGoalsSection
                recurringRules={state.recurringRules}
                savingsGoals={state.savingsGoals}
                wallets={activeWallets}
                hideBalances={state.preferences.hideBalances}
                onToggleRule={(ruleId, active) =>
                  setState((p) => ({
                    ...p,
                    recurringRules: p.recurringRules.map((r) =>
                      r.id === ruleId ? { ...r, isActive: active } : r
                    ),
                  }))
                }
                onDeleteRule={(ruleId) =>
                  setState((p) => ({
                    ...p,
                    recurringRules: p.recurringRules.filter((r) => r.id !== ruleId),
                  }))
                }
                onDeleteRules={handleDeleteRecurringRules}
                onRunDueRecurring={handleRunDueRecurring}
                onOpenNewRecurringTx={() =>
                  setModalConfig({
                    open: true,
                    editingTx: null,
                    initialType: 'EXPENSE',
                    initialIsRecurring: true,
                    openScan: false,
                  })
                }
                onAddGoal={(goal) => {
                  setState((p) => ({
                    ...p,
                    savingsGoals: [...p.savingsGoals, { ...goal, id: p.nextId }],
                    nextId: p.nextId + 1,
                  }));
                  setToast({ message: 'Target tabungan ditambahkan' });
                }}
                onContributeGoal={(goalId, amountIdr, sourceWalletId) => {
                  setState((p) => ({
                    ...p,
                    savingsGoals: p.savingsGoals.map((g) =>
                      g.id === goalId ? { ...g, currentAmountIdr: g.currentAmountIdr + amountIdr } : g
                    ),
                    wallets: p.wallets.map((w) =>
                      w.id === sourceWalletId ? { ...w, balanceIdr: w.balanceIdr - amountIdr } : w
                    ),
                  }));
                  setToast({ message: 'Setoran target tabungan berhasil dicatat' });
                }}
                onDeleteGoal={(goalId) =>
                  setState((p) => ({
                    ...p,
                    savingsGoals: p.savingsGoals.filter((g) => g.id !== goalId),
                  }))
                }
                onDeleteGoals={handleDeleteSavingsGoals}
              />
            )}
          </div>
        )}

        {activeTab === 'drawer' && (
          <div className="space-y-6">
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => setActiveTab('home')}
                className="min-h-[42px] px-3.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs sm:text-sm font-semibold text-slate-700"
              >
                ← Beranda
              </button>
              <h1 className="text-lg sm:text-xl font-bold text-slate-900">{drawerTitle}</h1>
            </div>

            {activeDrawerRoute === 'ai_agent' && (
              <AiAgentSection
                messages={state.aiAgentMessages ?? []}
                wallets={state.wallets}
                categories={state.categories}
                onSendMessage={handleAiSendMessage}
                onUpdateProposal={handleAiUpdateProposal}
                onApproveProposal={handleAiApproveProposal}
                onApproveAllPending={handleAiApproveAllPending}
                onDiscardProposal={handleAiDiscardProposal}
                onClearHistory={handleAiClearHistory}
              />
            )}

            {activeDrawerRoute === 'categories' && (
              <CategoryManagerSection
                categories={state.categories}
                onCreateCategory={handleCreateCategory}
                onUpdateCategory={handleUpdateCategory}
                onDeleteCategory={handleDeleteCategory}
                onDeleteCategories={handleDeleteCategories}
              />
            )}

            {activeDrawerRoute === 'recurring_goals' && (
              <RecurringAndGoalsSection
                recurringRules={state.recurringRules}
                savingsGoals={state.savingsGoals}
                wallets={activeWallets}
                hideBalances={state.preferences.hideBalances}
                onToggleRule={(ruleId, active) =>
                  setState((p) => ({
                    ...p,
                    recurringRules: p.recurringRules.map((r) =>
                      r.id === ruleId ? { ...r, isActive: active } : r
                    ),
                  }))
                }
                onDeleteRule={(ruleId) =>
                  setState((p) => ({
                    ...p,
                    recurringRules: p.recurringRules.filter((r) => r.id !== ruleId),
                  }))
                }
                onDeleteRules={handleDeleteRecurringRules}
                onRunDueRecurring={handleRunDueRecurring}
                onOpenNewRecurringTx={() =>
                  setModalConfig({
                    open: true,
                    editingTx: null,
                    initialType: 'EXPENSE',
                    initialIsRecurring: true,
                    openScan: false,
                  })
                }
                onAddGoal={(goal) => {
                  setState((p) => ({
                    ...p,
                    savingsGoals: [...p.savingsGoals, { ...goal, id: p.nextId }],
                    nextId: p.nextId + 1,
                  }));
                  setToast({ message: 'Target tabungan ditambahkan' });
                }}
                onContributeGoal={(goalId, amountIdr, sourceWalletId) => {
                  setState((p) => ({
                    ...p,
                    savingsGoals: p.savingsGoals.map((g) =>
                      g.id === goalId ? { ...g, currentAmountIdr: g.currentAmountIdr + amountIdr } : g
                    ),
                    wallets: p.wallets.map((w) =>
                      w.id === sourceWalletId ? { ...w, balanceIdr: w.balanceIdr - amountIdr } : w
                    ),
                  }));
                  setToast({ message: 'Setoran target tabungan berhasil dicatat' });
                }}
                onDeleteGoal={(goalId) =>
                  setState((p) => ({
                    ...p,
                    savingsGoals: p.savingsGoals.filter((g) => g.id !== goalId),
                  }))
                }
                onDeleteGoals={handleDeleteSavingsGoals}
              />
            )}

            {activeDrawerRoute === 'trips' && (
              <TripsSection
                trips={state.trips}
                transactions={postedTransactions}
                categories={state.categories}
                hideBalances={state.preferences.hideBalances}
                onSaveTrip={handleSaveTrip}
                onDeleteTrips={handleDeleteTrips}
              />
            )}

            {activeDrawerRoute === 'debts' && (
              <DebtBookSection
                debts={state.debts}
                wallets={activeWallets}
                hideBalances={state.preferences.hideBalances}
                onAddDebt={(item, walletId) => {
                  setState((p) => {
                    const newDebt: DebtItem = {
                      ...item,
                      id: p.nextId,
                      isSettled: false,
                      createdAt: Date.now(),
                    };
                    const txType: TransactionType =
                      item.direction === 'DEBT' ? 'DEBT_BORROW' : 'RECEIVABLE_LEND';
                    const newTx: Transaction = {
                      id: p.nextId + 1,
                      type: txType,
                      amountIdr: item.principalIdr,
                      interestOrFeeIdr: 0,
                      sourceWalletId: walletId,
                      occurredAt: Date.now(),
                      merchantName: item.counterpartyName,
                      note: item.note || `${item.direction === 'DEBT' ? 'Pinjaman dari' : 'Piutang ke'} ${item.counterpartyName}`,
                      tags: ['utang-piutang'],
                      inputSource: 'MANUAL',
                      isDraft: false,
                      splits: [],
                    };
                    return {
                      ...p,
                      debts: [newDebt, ...p.debts],
                      transactions: [newTx, ...p.transactions],
                      wallets: applyWalletDeltas(p.wallets, calculateWalletDeltas(newTx), 1),
                      nextId: p.nextId + 2,
                    };
                  });
                  setToast({ message: 'Catatan utang/piutang & mutasi dompet disimpan' });
                }}
                onSettlePayment={(debtId, amountIdr, feeIdr, walletId) => {
                  setState((p) => {
                    const target = p.debts.find((d) => d.id === debtId);
                    if (!target) return p;
                    const remaining = Math.max(0, target.remainingPrincipalIdr - amountIdr);
                    const txType: TransactionType =
                      target.direction === 'DEBT' ? 'DEBT_REPAY' : 'RECEIVABLE_COLLECT';
                    const tx: Transaction = {
                      id: p.nextId,
                      type: txType,
                      amountIdr,
                      interestOrFeeIdr: feeIdr,
                      sourceWalletId: walletId,
                      occurredAt: Date.now(),
                      merchantName: target.counterpartyName,
                      note: `${target.direction === 'DEBT' ? 'Bayar cicilan' : 'Terima pelunasan'} ${target.counterpartyName}`,
                      tags: ['utang-piutang'],
                      inputSource: 'MANUAL',
                      isDraft: false,
                      splits: [],
                    };
                    return {
                      ...p,
                      debts: p.debts.map((d) =>
                        d.id === debtId
                          ? { ...d, remainingPrincipalIdr: remaining, isSettled: remaining === 0 }
                          : d
                      ),
                      transactions: [tx, ...p.transactions],
                      wallets: applyWalletDeltas(p.wallets, calculateWalletDeltas(tx), 1),
                      nextId: p.nextId + 1,
                    };
                  });
                  setToast({ message: 'Pembayaran tercatat & saldo dompet diperbarui' });
                }}
                onDeleteDebt={(debtId) =>
                  setState((p) => ({ ...p, debts: p.debts.filter((d) => d.id !== debtId) }))
                }
                onDeleteDebts={handleDeleteDebts}
              />
            )}

            {activeDrawerRoute === 'catalog' && (
              <ProductCatalogSection
                items={state.productCatalog}
                trainingProfiles={state.receiptTrainingProfiles}
                onSaveTrainingProfile={handleSaveReceiptTraining}
                onDeleteTrainingProfile={handleDeleteReceiptTraining}
                onAddProduct={(item) => {
                  setState((p) => ({
                    ...p,
                    productCatalog: [{ ...item, id: p.nextId }, ...p.productCatalog],
                    nextId: p.nextId + 1,
                  }));
                  setToast({ message: `Produk "${item.productName}" disimpan` });
                }}
                onDeleteProduct={(id) =>
                  setState((p) => ({
                    ...p,
                    productCatalog: p.productCatalog.filter((i) => i.id !== id),
                  }))
                }
                onDeleteProducts={handleDeleteProducts}
              />
            )}

            {activeDrawerRoute === 'notifications' && (
              <NotificationParserSection
                rules={state.notificationRules}
                wallets={activeWallets}
                onToggleRule={(id, enabled) =>
                  setState((p) => ({
                    ...p,
                    notificationRules: p.notificationRules.map((r) =>
                      r.id === id ? { ...r, isEnabled: enabled } : r
                    ),
                  }))
                }
                onAddRule={(rule) => {
                  setState((p) => ({
                    ...p,
                    notificationRules: [...p.notificationRules, { ...rule, id: p.nextId }],
                    nextId: p.nextId + 1,
                  }));
                  setToast({ message: `Aturan "${rule.ruleName}" ditambahkan` });
                }}
                onDeleteRule={(id) =>
                  setState((p) => ({
                    ...p,
                    notificationRules: p.notificationRules.filter((r) => r.id !== id),
                  }))
                }
                onDeleteRules={handleDeleteNotificationRules}
                onRefreshNotifications={() => {
                  const enabledCount = state.notificationRules.filter((r) => r.isEnabled).length;
                  const msg = `Disegarkan · ${enabledCount} aturan aktif & ${draftTransactions.length} draft menunggu konfirmasi. Pemindaian langsung bilah notifikasi perangkat berjalan otomatis & on-demand di APK Android.`;
                  setToast({ message: 'Status antrean notifikasi disegarkan' });
                  return msg;
                }}
                onCreateDraftFromTest={(amountIdr, note, walletId, direction) => {
                  setState((p) => ({
                    ...p,
                    transactions: [
                      {
                        id: p.nextId,
                        type: direction,
                        amountIdr,
                        interestOrFeeIdr: 0,
                        sourceWalletId: walletId,
                        occurredAt: Date.now(),
                        merchantName: '',
                        note,
                        tags: ['notif'],
                        inputSource: 'NOTIFICATION',
                        isDraft: true,
                        splits: [],
                      },
                      ...p.transactions,
                    ],
                    nextId: p.nextId + 1,
                  }));
                  setToast({ message: 'Hasil parser masuk ke Antrean Draft' });
                }}
              />
            )}

            {activeDrawerRoute === 'import_export' && (
              <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-5">
                <div>
                  <h2 className="text-lg font-bold text-slate-900">Import &amp; Export Data Keuangan</h2>
                  <p className="text-sm text-slate-600 mt-1">
                    Backup &amp; Restore arsip terenkripsi AES-256-GCM (.dkbackup), atau impor/ekspor CSV, Excel (.xlsx), dan PDF.
                  </p>
                </div>

                <div className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3">
                  <div>
                    <p className="text-sm font-semibold text-slate-900 flex items-center gap-1.5">
                      <LockIcon />
                      <span>Backup &amp; Restore Terenkripsi (AES-256-GCM)</span>
                    </p>
                    <p className="text-xs text-slate-500 mt-0.5">
                      Ekspor seluruh dompet, kategori, transaksi, dan anggaran ke file .dkbackup berenkripsi sandi.
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setBackupPassphrase('');
                        setBackupError(null);
                        setBackupModal({ mode: 'EXPORT' });
                      }}
                      className="min-h-[42px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold"
                    >
                      Backup Terenkripsi (.dkbackup)
                    </button>
                    <label className="min-h-[42px] px-4 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-slate-800 text-xs sm:text-sm font-semibold inline-flex items-center justify-center cursor-pointer">
                      <span>Restore dari .dkbackup</span>
                      <input
                        type="file"
                        accept=".dkbackup,.json"
                        className="sr-only"
                        onChange={(e) => {
                          const file = e.target.files?.[0];
                          e.target.value = '';
                          if (!file) return;
                          setBackupPassphrase('');
                          setBackupError(null);
                          setBackupModal({ mode: 'IMPORT', file });
                        }}
                      />
                    </label>
                  </div>
                </div>

                <div className="bg-emerald-50/70 border border-emerald-200 rounded-xl p-4 space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <p className="text-sm font-semibold text-emerald-950">Import Catatan Spreadsheet</p>
                      <p className="text-xs text-emerald-800 mt-0.5">
                        Mendukung format .csv, .xlsx / .xls, dan .pdf.
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <label className="min-h-[42px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold inline-flex items-center justify-center cursor-pointer transition-colors">
                        <span>Pilih File (CSV / Excel / PDF)</span>
                        <input
                          type="file"
                          accept=".csv,.tsv,.txt,.xlsx,.xls,.pdf"
                          className="sr-only"
                          onChange={async (e) => {
                            const file = e.target.files?.[0];
                            e.target.value = '';
                            if (!file) return;
                            try {
                              const entries = await parseImportedFile(file);
                              if (entries.length === 0) {
                                setToast({ message: 'Tidak ada baris transaksi valid yang terbaca dari file ini' });
                                return;
                              }
                              setPendingImport({ fileName: file.name, entries });
                            } catch (err) {
                              setToast({
                                message:
                                  err instanceof Error
                                    ? err.message
                                    : 'Gagal membaca file. Pastikan format CSV, Excel, atau PDF valid.',
                              });
                            }
                          }}
                        />
                      </label>
                      <button
                        type="button"
                        onClick={() => {
                          exportTemplateCsv();
                          setToast({ message: 'Template CSV DompetKu berhasil diunduh' });
                        }}
                        className="min-h-[42px] px-4 rounded-xl bg-white border border-emerald-300 text-emerald-900 hover:bg-emerald-50 text-xs sm:text-sm font-semibold transition-colors"
                      >
                        Unduh Template CSV
                      </button>
                    </div>
                  </div>
                </div>

                <div className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                        Export Laporan Offline
                      </p>
                      <p className="text-xs text-slate-600 mt-0.5">
                        Pilih rentang waktu transaksi untuk diekspor ke CSV, Excel, atau PDF.
                      </p>
                    </div>
                    <span className="text-xs font-semibold px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-slate-700">
                      {exportFilteredTransactions.length} transaksi
                    </span>
                  </div>

                  <div className="flex flex-wrap gap-2">
                    {(
                      [
                        { id: 'TODAY', label: 'Hari Ini' },
                        { id: 'THIS_WEEK', label: 'Minggu Ini' },
                        { id: 'THIS_MONTH', label: 'Bulan Ini' },
                        { id: 'ALL_TIME', label: 'Sepanjang Masa' },
                        { id: 'CUSTOM', label: 'Custom' },
                      ] as Array<{ id: ExportDatePreset; label: string }>
                    ).map((opt) => {
                      const active = exportRangePreset === opt.id;
                      return (
                        <button
                          key={opt.id}
                          type="button"
                          onClick={() => setExportRangePreset(opt.id)}
                          className={`min-h-[38px] px-3.5 rounded-xl text-xs sm:text-sm font-semibold border transition-colors ${
                            active
                              ? 'bg-emerald-700 border-emerald-700 text-white'
                              : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-100'
                          }`}
                        >
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>

                  {exportRangePreset === 'CUSTOM' && (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-1">
                      <label className="block space-y-1">
                        <span className="text-xs font-medium text-slate-600">Dari Tanggal</span>
                        <input
                          type="date"
                          value={exportCustomStartDate}
                          onChange={(e) => setExportCustomStartDate(e.target.value)}
                          className="w-full min-h-[40px] px-3 rounded-xl border border-slate-200 bg-white text-sm text-slate-800"
                        />
                      </label>
                      <label className="block space-y-1">
                        <span className="text-xs font-medium text-slate-600">Sampai Tanggal</span>
                        <input
                          type="date"
                          value={exportCustomEndDate}
                          onChange={(e) => setExportCustomEndDate(e.target.value)}
                          className="w-full min-h-[40px] px-3 rounded-xl border border-slate-200 bg-white text-sm text-slate-800"
                        />
                      </label>
                    </div>
                  )}

                  <p className="text-xs text-slate-500">
                    Periode aktif: <span className="font-semibold text-slate-700">{exportDateRange.label}</span>
                  </p>

                  <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                    <button
                      type="button"
                      onClick={() => {
                        if (exportFilteredTransactions.length === 0) {
                          setToast({ message: 'Tidak ada transaksi pada rentang waktu yang dipilih' });
                          return;
                        }
                        exportTransactionsCsv(state.transactions, state.wallets, state.categories, exportDateRange);
                        setToast({
                          message: `CSV (${exportFilteredTransactions.length} transaksi • ${exportDateRange.label}) diunduh`,
                        });
                      }}
                      className="min-h-[44px] px-4 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-800 text-sm font-semibold transition-colors"
                    >
                      Export CSV
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        if (exportFilteredTransactions.length === 0) {
                          setToast({ message: 'Tidak ada transaksi pada rentang waktu yang dipilih' });
                          return;
                        }
                        exportTransactionsXlsx(state.transactions, state.wallets, state.categories, exportDateRange);
                        setToast({
                          message: `Excel (.xlsx) (${exportFilteredTransactions.length} transaksi • ${exportDateRange.label}) diunduh`,
                        });
                      }}
                      className="min-h-[44px] px-4 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-800 text-sm font-semibold transition-colors"
                    >
                      Export Excel (.xlsx)
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        if (exportFilteredTransactions.length === 0) {
                          setToast({ message: 'Tidak ada transaksi pada rentang waktu yang dipilih' });
                          return;
                        }
                        exportTransactionsPdf(
                          state.transactions,
                          state.wallets,
                          state.categories,
                          summary,
                          exportDateRange
                        );
                        setToast({
                          message: `Laporan PDF (${exportFilteredTransactions.length} transaksi • ${exportDateRange.label}) diunduh`,
                        });
                      }}
                      className="min-h-[44px] px-4 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-800 text-sm font-semibold transition-colors"
                    >
                      Export PDF
                    </button>
                  </div>
                </div>
              </section>
            )}

            {activeDrawerRoute === 'sample_data' && (
              <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-4">
                <div>
                  <h2 className="text-lg font-bold text-slate-900">Muat / Bersihkan Data Contoh</h2>
                  <p className="text-sm text-slate-600 mt-1">
                    Muat data contoh untuk mencoba seluruh fitur DompetKu, atau bersihkan seluruh data menjadi kosong. Keduanya meminta konfirmasi terlebih dahulu agar data asli tidak tertimpa tanpa sengaja.
                  </p>
                </div>
                <div className="flex flex-wrap gap-3">
                  <button
                    type="button"
                    onClick={() => setSampleConfirmOpen(true)}
                    className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
                  >
                    Muat Data Contoh
                  </button>
                  <button
                    type="button"
                    onClick={() => setResetConfirmStep(1)}
                    className="min-h-[44px] px-4 rounded-xl bg-white border border-rose-200 text-rose-700 text-sm font-semibold hover:bg-rose-50"
                  >
                    Bersihkan Semua Data
                  </button>
                </div>
              </section>
            )}

            {activeDrawerRoute === 'settings' && (
              <>
                <AppSettingsSection
                  preferences={state.preferences}
                  wallets={state.wallets}
                  onUpdatePreferences={(patch) => {
                    setState((p) => {
                      const next = {
                        ...p,
                        preferences: { ...p.preferences, ...patch },
                      };
                      if (patch.cycleStartDay != null) {
                        return syncSalaryRecurringRule(next, patch.cycleStartDay);
                      }
                      return next;
                    });
                    setToast({
                      message:
                        patch.cycleStartDay != null
                          ? 'Pengaturan disimpan & jadwal gaji bulanan diperbarui'
                          : 'Pengaturan disimpan',
                    });
                  }}
                  onRefreshAiSummaryNow={() => {
                    const monthWindow = resolveAiPeriodWindow('MONTH');
                    const fresh = generateLocalAiSummary(
                      state.transactions,
                      state.categories,
                      budgetSummary,
                      monthWindow,
                      Date.now()
                    );
                    setState((p) => ({
                      ...p,
                      aiSummaryCache: { ...p.aiSummaryCache, [monthWindow.periodKey]: fresh },
                    }));
                    setToast({ message: 'Summarize AI disegarkan' });
                  }}
                  onOpenLockPreview={() => setShowPinLockModal(true)}
                />
                <ArchitectureView />
              </>
            )}
          </div>
        )}
        </PullToRefresh>
      </main>

      {/* Desktop FAB (menggantikan tombol Catat Cepat yang dihapus dari TopAppBar) */}
      <button
        type="button"
        onClick={() =>
          setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: false })
        }
        className="hidden md:flex fixed bottom-6 right-6 z-40 min-h-[52px] px-5 rounded-2xl bg-emerald-700 hover:bg-emerald-800 active:scale-95 text-white text-sm font-semibold items-center gap-2 shadow-lg transition-all"
      >
        <AddIcon size={18} />
        <span>Catat Transaksi</span>
      </button>

      {/* Mobile Bottom Tab Bar 5 Slot dengan FAB + di Tengah */}
      <nav className="md:hidden fixed bottom-0 left-0 right-0 z-40 bg-white/95 backdrop-blur-md border-t border-slate-200 grid grid-cols-5 items-center h-16">
        <button
          type="button"
          onClick={() => setActiveTab('home')}
          className={`flex flex-col items-center justify-center min-h-[44px] text-[11px] font-medium ${
            activeTab === 'home' || activeTab === 'analytics' ? 'text-emerald-700 font-semibold' : 'text-slate-500'
          }`}
        >
          <HomeIcon />
          <span className="mt-0.5">Beranda</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('transactions')}
          className={`flex flex-col items-center justify-center min-h-[44px] text-[11px] font-medium ${
            activeTab === 'transactions' ? 'text-emerald-700 font-semibold' : 'text-slate-500'
          }`}
        >
          <ReceiptLongIcon />
          <span className="mt-0.5">Transaksi</span>
        </button>

        <div className="flex items-center justify-center">
          <button
            type="button"
            onClick={() =>
              setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: false })
            }
            aria-label="Tambah transaksi baru"
            className="h-11 w-11 rounded-full bg-emerald-700 hover:bg-emerald-800 active:scale-95 text-white flex items-center justify-center shadow-sm transition-transform"
          >
            <AddIcon size={20} />
          </button>
        </div>

        <button
          type="button"
          onClick={() => setActiveTab('wallets')}
          className={`flex flex-col items-center justify-center min-h-[44px] text-[11px] font-medium ${
            activeTab === 'wallets' ? 'text-emerald-700 font-semibold' : 'text-slate-500'
          }`}
        >
          <AccountBalanceWalletIcon />
          <span className="mt-0.5">Dompet</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('plans')}
          className={`flex flex-col items-center justify-center min-h-[44px] text-[11px] font-medium ${
            activeTab === 'plans' ? 'text-emerald-700 font-semibold' : 'text-slate-500'
          }`}
        >
          <TrackChangesIcon />
          <span className="mt-0.5">Rencana</span>
        </button>
      </nav>

      {/* Slide-Over Hamburger Navigation Drawer */}
      <DompetKuDrawer
        open={drawerOpen}
        activeRoute={activeTab === 'drawer' ? activeDrawerRoute : null}
        draftCount={draftTransactions.length}
        onClose={() => setDrawerOpen(false)}
        onSelectRoute={(route) => {
          setActiveDrawerRoute(route);
          setActiveTab('drawer');
        }}
      />

      {/* Pop-up Filter Waktu (termasuk Sepanjang Masa) */}
      {showDateFilterPopup && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="animate-saku-sheet bg-white rounded-2xl max-w-sm w-full p-5 space-y-3">
            <h3 className="text-base font-bold text-slate-900">Filter Waktu Transaksi</h3>
            <div className="space-y-2">
              {(
                [
                  ['LAST_1_DAY', 'Hari Ini'],
                  ['LAST_1_WEEK', 'Minggu Ini'],
                  ['LAST_1_MONTH', 'Bulan Ini (Default)'],
                  ['CYCLE', `Siklus Gajian (Tgl ${state.preferences.cycleStartDay})`],
                  ['ALL_TIME', 'Sepanjang Masa'],
                  ['CUSTOM', 'Rentang Kustom'],
                ] as Array<[DateFilterPreset, string]>
              ).map(([preset, label]) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => {
                    setDatePreset(preset);
                    if (preset !== 'CUSTOM') setShowDateFilterPopup(false);
                  }}
                  className={`w-full min-h-[44px] px-3.5 rounded-xl border text-left text-sm font-medium flex items-center justify-between ${
                    datePreset === preset
                      ? 'border-emerald-700 bg-emerald-50 text-emerald-900 font-semibold'
                      : 'border-slate-200 text-slate-700'
                  }`}
                >
                  <span>{label}</span>
                  {datePreset === preset && <CheckIcon />}
                </button>
              ))}
            </div>

            {datePreset === 'CUSTOM' && (
              <div className="grid grid-cols-2 gap-2 pt-1">
                <div>
                  <label className="text-xs text-slate-500 block mb-1">Dari Tanggal</label>
                  <input
                    type="date"
                    value={customStartDate}
                    onChange={(e) => setCustomStartDate(e.target.value)}
                    className="w-full min-h-[44px] px-2.5 rounded-xl border border-slate-200 text-xs"
                  />
                </div>
                <div>
                  <label className="text-xs text-slate-500 block mb-1">Sampai Tanggal</label>
                  <input
                    type="date"
                    value={customEndDate}
                    onChange={(e) => setCustomEndDate(e.target.value)}
                    className="w-full min-h-[44px] px-2.5 rounded-xl border border-slate-200 text-xs"
                  />
                </div>
              </div>
            )}

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowDateFilterPopup(false)}
                className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
              >
                Tutup
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Pop-up Filter Gabungan Tipe Transaksi & Kategori/Sub-Kategori */}
      {showTypeCategoryPopup && (
        <TypeAndCategoryFilterModal
          categories={state.categories}
          selectedTypes={filterTypes}
          selectedCategoryIds={filterCategoryIds}
          onApply={(types, categoryIds) => {
            setFilterTypes(types);
            setFilterCategoryIds(categoryIds);
            setShowTypeCategoryPopup(false);
          }}
          onClose={() => setShowTypeCategoryPopup(false)}
        />
      )}

      {/* Dialog Pratinjau & Konfirmasi Import Data */}
      {pendingImport && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="animate-saku-sheet bg-white rounded-2xl max-w-lg w-full p-6 space-y-4 max-h-[85vh] flex flex-col">
            <div>
              <h3 className="text-lg font-bold text-slate-900">Konfirmasi Import Data</h3>
              <p className="text-xs text-slate-500 mt-1 truncate">
                File: <span className="font-semibold text-slate-700">{pendingImport.fileName}</span> ·{' '}
                {pendingImport.entries.length} transaksi terbaca
              </p>
            </div>

            <div className="overflow-y-auto divide-y divide-slate-100 border border-slate-200 rounded-xl px-3">
              {pendingImport.entries.slice(0, 6).map((item, idx) => {
                const nom = presentTransactionNominal(item.type, item.amountIdr, item.feeIdr, false);
                return (
                  <div key={idx} className="py-2.5 flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-slate-900 truncate">
                        {item.note || item.merchantName || item.categoryName || TYPE_LABELS[item.type]}
                      </p>
                      <p className="text-xs text-slate-500 truncate">
                        {formatDateId(item.occurredAt)} · {TYPE_LABELS[item.type]} · {item.sourceWalletName}
                        {item.categoryName ? ` · ${item.categoryName}` : ''}
                      </p>
                    </div>
                    <span className={`text-sm font-semibold font-mono-num shrink-0 ${nom.colorClass}`}>
                      {nom.formatted}
                    </span>
                  </div>
                );
              })}
              {pendingImport.entries.length > 6 && (
                <p className="py-2 text-xs text-slate-500 text-center">
                  ...dan {pendingImport.entries.length - 6} baris transaksi lainnya
                </p>
              )}
            </div>

            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setPendingImport(null)}
                className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm font-medium"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={() => handleImportEntries(pendingImport.entries)}
                className="min-h-[44px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-sm font-semibold"
              >
                Import {pendingImport.entries.length} Data
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Dialog Sandi Backup/Restore AES-256-GCM */}
      {backupModal && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              try {
                setBackupError(null);
                if (backupModal.mode === 'EXPORT') {
                  await exportEncryptedBackup(state, backupPassphrase);
                  setBackupModal(null);
                  setToast({ message: 'Arsip terenkripsi .dkbackup berhasil diunduh' });
                } else if (backupModal.file) {
                  const restored = await importEncryptedBackup<PersistedState>(
                    backupModal.file,
                    backupPassphrase
                  );
                  if (!restored.wallets || !restored.transactions) {
                    throw new Error('Struktur data arsip tidak lengkap');
                  }
                  setState((prev) => ({
                    ...prev,
                    ...restored,
                    preferences: { ...prev.preferences, ...restored.preferences, onboardingCompleted: true },
                  }));
                  setBackupModal(null);
                  setToast({ message: 'Backup terenkripsi berhasil dipulihkan' });
                }
              } catch (err) {
                setBackupError(err instanceof Error ? err.message : 'Gagal memproses arsip terenkripsi');
              }
            }}
            className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-6 space-y-4"
          >
            <h3 className="text-base font-bold text-slate-900">
              {backupModal.mode === 'EXPORT'
                ? 'Sandi Backup Terenkripsi (AES-256-GCM)'
                : 'Masukkan Sandi Restore Arsip'}
            </h3>
            <p className="text-xs text-slate-500">
              {backupModal.mode === 'EXPORT'
                ? 'Buat sandi untuk mengenkripsi arsip .dkbackup. Simpan sandi ini karena tidak dapat dipulihkan jika lupa.'
                : `File dipilih: ${backupModal.file?.name}`}
            </p>
            <input
              type="password"
              value={backupPassphrase}
              onChange={(e) => setBackupPassphrase(e.target.value)}
              placeholder="Sandi minimal 4 karakter"
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
              required
            />
            {backupError && <p className="text-xs font-medium text-[#DC2626]">{backupError}</p>}
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setBackupModal(null)}
                className="min-h-[42px] px-4 rounded-xl border border-slate-200 text-sm"
              >
                Batal
              </button>
              <button
                type="submit"
                className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
              >
                {backupModal.mode === 'EXPORT' ? 'Enkripsi & Unduh' : 'Dekripsi & Pulihkan'}
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Dialog Konfirmasi Muat Data Contoh */}
      {sampleConfirmOpen && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-6 space-y-4">
            <h3 className="text-lg font-bold text-slate-900">Muat Data Contoh DompetKu?</h3>
            <p className="text-sm text-slate-600">
              Tindakan ini akan mengganti catatan saat ini dengan data simulasi contoh (BCA, GoPay, ShopeePay, Bibit, anggaran gaji, dan riwayat transaksi).
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setSampleConfirmOpen(false)}
                className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={() => {
                  setState(createSampleState(state.preferences.cycleStartDay, state.preferences.appLockEnabled));
                  setSampleConfirmOpen(false);
                  setToast({ message: 'Data contoh berhasil dimuat' });
                }}
                className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
              >
                Ya, Muat Contoh
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Dialog Simulasi Kunci PIN */}
      {showPinLockModal && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-xs w-full p-6 text-center space-y-4">
            <div className="h-12 w-12 rounded-2xl bg-emerald-50 text-emerald-700 mx-auto flex items-center justify-center">
              <LockIcon />
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900">DompetKu Terkunci</h3>
              <p className="text-xs text-slate-500 mt-1">
                Autentikasi Biometrik / PIN aktif melindungi catatan lokal Anda.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setShowPinLockModal(false)}
              className="w-full min-h-[44px] rounded-xl bg-emerald-700 text-white text-sm font-semibold"
            >
              Buka Kunci (Simulasi Biometrik)
            </button>
          </div>
        </div>
      )}

      {bulkDeleteConfirmOpen && selectedTxIds.length > 0 && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-slate-200 w-full max-w-sm p-5 space-y-4 shadow-xl">
            <div className="space-y-1.5">
              <h3 className="text-base font-bold text-slate-900">
                Hapus {selectedTxIds.length} transaksi?
              </h3>
              <p className="text-xs text-slate-600 leading-relaxed">
                Transaksi yang dipilih akan dihapus dan saldo dompet terkait akan disesuaikan otomatis.
              </p>
            </div>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setBulkDeleteConfirmOpen(false)}
                className="min-h-[40px] px-4 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={() => handleBulkSoftDelete(selectedTxIds)}
                className="min-h-[40px] px-4 rounded-xl bg-[#DC2626] text-white text-xs font-semibold"
              >
                Hapus ({selectedTxIds.length})
              </button>
            </div>
          </div>
        </div>
      )}

      {bulkDeleteWalletsConfirmOpen && selectedWalletIds.length > 0 && (
        <div className="fixed inset-0 z-50 bg-slate-900/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-slate-200 w-full max-w-sm p-5 space-y-4 shadow-xl">
            <div className="space-y-1.5">
              <h3 className="text-base font-bold text-slate-900">
                Hapus {selectedWalletIds.length} dompet?
              </h3>
              <p className="text-xs text-slate-600 leading-relaxed">
                Dompet yang dipilih akan dihapus dari daftar dompet aktif dan ringkasan saldo. Riwayat transaksi lama tetap tersimpan.
              </p>
            </div>
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setBulkDeleteWalletsConfirmOpen(false)}
                className="min-h-[40px] px-4 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={() => handleArchiveWallets(selectedWalletIds)}
                className="min-h-[40px] px-4 rounded-xl bg-[#DC2626] text-white text-xs font-semibold"
              >
                Hapus ({selectedWalletIds.length})
              </button>
            </div>
          </div>
        </div>
      )}

      {toast && (
        <div className="fixed bottom-20 md:bottom-6 left-1/2 -translate-x-1/2 z-50 bg-slate-900 text-white px-4 py-3 rounded-xl shadow-lg flex items-center gap-4 text-sm">
          <span>{toast.message}</span>
          {toast.undoTxId !== undefined && (
            <button
              type="button"
              onClick={() => handleUndoDelete(toast.undoTxId!)}
              className="text-emerald-400 font-semibold hover:underline"
            >
              Urungkan
            </button>
          )}
          {toast.undoTxIds && toast.undoTxIds.length > 0 && (
            <button
              type="button"
              onClick={() => handleUndoBulkDelete(toast.undoTxIds!)}
              className="text-emerald-400 font-semibold hover:underline"
            >
              Urungkan
            </button>
          )}
          {toast.undoWalletIds && toast.undoWalletIds.length > 0 && (
            <button
              type="button"
              onClick={() => handleUndoArchiveWallets(toast.undoWalletIds!)}
              className="text-emerald-400 font-semibold hover:underline"
            >
              Urungkan
            </button>
          )}
        </div>
      )}

      {modalConfig.open && (
        <QuickTransactionModal
          wallets={activeWallets}
          categories={state.categories}
          defaultWalletId={state.preferences.defaultWalletId}
          initialTransaction={modalConfig.editingTx}
          initialType={modalConfig.initialType}
          initialCategoryId={modalConfig.initialCategoryId}
          initialDestWalletId={modalConfig.initialDestWalletId}
          initialIsRecurring={modalConfig.initialIsRecurring}
          openScanOnStart={modalConfig.openScan}
          trips={state.trips}
          trainingProfiles={state.receiptTrainingProfiles}
          onSaveReceiptTraining={handleSaveReceiptTraining}
          onClose={() =>
            setModalConfig({
              open: false,
              editingTx: null,
              initialType: 'EXPENSE',
              initialIsRecurring: false,
              openScan: false,
            })
          }
          onCreateCategory={handleCreateCategory}
          onUpdateCategory={handleUpdateCategory}
          onDeleteCategory={handleDeleteCategory}
          onSave={handleSaveTransaction}
        />
      )}

      {investmentCashModal && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const amt = Number(investmentCashText.replace(/\D/g, '') || 0);
              setState((prev) => ({
                ...prev,
                wallets: prev.wallets.map((w) =>
                  w.id === investmentCashModal.id ? { ...w, cashBalanceIdr: amt } : w
                ),
              }));
              setInvestmentCashModal(null);
              setToast({ message: `Kas/RDN ${investmentCashModal.name} diperbarui` });
            }}
            className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 space-y-4"
          >
            <div>
              <h3 className="text-base font-bold text-slate-900">
                Atur Kas / RDN — {investmentCashModal.name}
              </h3>
              <p className="text-xs text-slate-500 mt-1">
                Masukkan saldo kas mengendap / RDN yang belum dibelikan reksa dana atau saham.
              </p>
            </div>
            <RupiahInput
              value={investmentCashText}
              onChange={setInvestmentCashText}
              ariaLabel="Nominal kas RDN"
              placeholder="Contoh: 250000"
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setInvestmentCashModal(null)}
                className="min-h-[42px] px-4 rounded-xl border border-slate-200 text-sm"
              >
                Batal
              </button>
              <button
                type="submit"
                className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
              >
                Simpan Kas
              </button>
            </div>
          </form>
        </div>
      )}

      {brokerInfoOpen && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="animate-saku-sheet bg-white rounded-2xl max-w-lg w-full p-5 sm:p-6 space-y-4">
            <h3 className="text-base font-bold text-slate-900">Skema Koneksi Bibit &amp; Bareksa</h3>
            <p className="text-xs sm:text-sm text-slate-600 leading-relaxed">
              Saat ini Bibit dan Bareksa belum menyediakan API publik pribadi untuk aplikasi pihak ketiga
              karena alasan keamanan akun dan regulasi OJK. Agar DompetKu tetap aman 100% offline tanpa
              meminta kata sandi/PIN Anda, ada 3 cara realistis yang didukung:
            </p>
            <div className="space-y-2.5 text-xs sm:text-sm text-slate-700">
              <div className="rounded-xl bg-emerald-50/70 border border-emerald-200 p-3">
                <p className="font-semibold text-emerald-900">1. Parser Notifikasi &amp; Email (Otomatis)</p>
                <p className="text-slate-600 mt-0.5">
                  Aktifkan centang Bibit, Bareksa, dan Gmail di menu Otomatisasi &amp; Parser Notifikasi
                  agar transaksi beli/jual/dividen langsung masuk sebagai draf.
                </p>
              </div>
              <div className="rounded-xl bg-slate-50 border border-slate-200 p-3">
                <p className="font-semibold text-slate-900">2. Pisahkan Nilai Aset &amp; Kas / RDN</p>
                <p className="text-slate-600 mt-0.5">
                  Perbarui nilai aset berkala lewat tombol Sesuaikan dan saldo dana mengendap lewat tombol Atur Kas.
                </p>
              </div>
              <div className="rounded-xl bg-slate-50 border border-slate-200 p-3">
                <p className="font-semibold text-slate-900">3. Impor e-Statement CSV / Excel</p>
                <p className="text-slate-600 mt-0.5">
                  Unduh mutasi bulanan dari Bibit/Bareksa lalu impor melalui menu Import &amp; Export Data.
                </p>
              </div>
            </div>
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  setBrokerInfoOpen(false);
                  setActiveDrawerRoute('notifications');
                  setActiveTab('drawer');
                }}
                className="min-h-[42px] px-4 rounded-xl border border-emerald-300 bg-emerald-50 text-emerald-800 text-xs sm:text-sm font-semibold"
              >
                Buka Otomatisasi Notifikasi
              </button>
              <button
                type="button"
                onClick={() => setBrokerInfoOpen(false)}
                className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-xs sm:text-sm font-semibold"
              >
                Mengerti
              </button>
            </div>
          </div>
        </div>
      )}

      {walletFormModal.open && (
        <WalletFormModal
          initialWallet={walletFormModal.editing}
          onClose={() => setWalletFormModal({ open: false, editing: null })}
          onSave={(walletData, existingId) => {
            setState((prev) => {
              if (existingId != null) {
                return {
                  ...prev,
                  wallets: prev.wallets.map((w) =>
                    w.id === existingId
                      ? { ...w, name: walletData.name, type: walletData.type, iconKey: walletData.iconKey, creditLimitIdr: walletData.creditLimitIdr }
                      : w
                  ),
                };
              }
              return {
                ...prev,
                wallets: [...prev.wallets, { ...walletData, id: prev.nextId }],
                nextId: prev.nextId + 1,
              };
            });
            setWalletFormModal({ open: false, editing: null });
            setToast({ message: existingId != null ? 'Dompet diperbarui' : 'Dompet baru ditambahkan' });
          }}
        />
      )}

      {reconcileTarget && (
        <ReconcileModal
          wallet={reconcileTarget}
          onClose={() => setReconcileTarget(null)}
          onConfirm={(actual, note) => {
            handleReconcile(reconcileTarget.id, actual, note);
            setReconcileTarget(null);
          }}
        />
      )}

      {resetConfirmStep > 0 && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 space-y-4">
            <h3 className="text-lg font-bold text-slate-900">
              {resetConfirmStep === 1 ? 'Bersihkan Semua Data?' : 'Konfirmasi Akhir Reset'}
            </h3>
            <p className="text-sm text-slate-600">
              {resetConfirmStep === 1
                ? 'Langkah 1 dari 2: Seluruh dompet dan transaksi lokal akan dihapus.'
                : 'Langkah 2 dari 2: Tindakan ini menghapus semua catatan secara permanen.'}
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setResetConfirmStep(0)}
                className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm font-medium"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={() => {
                  if (resetConfirmStep === 1) setResetConfirmStep(2);
                  else {
                    setState(createEmptyState(state.preferences.cycleStartDay, state.preferences.appLockEnabled));
                    setResetConfirmStep(0);
                    setToast({ message: 'Semua data telah dibersihkan' });
                  }
                }}
                className="min-h-[44px] px-4 rounded-xl bg-rose-700 text-white text-sm font-semibold"
              >
                {resetConfirmStep === 1 ? 'Lanjutkan' : 'Ya, Hapus Semua'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

const TransactionItemRow: React.FC<{
  tx: Transaction;
  wallets: Wallet[];
  categories: Category[];
  hideBalance: boolean;
  isSelectionMode?: boolean;
  isSelected?: boolean;
  onLongPress?: () => void;
  onToggleSelect?: () => void;
  onEdit: () => void;
  onDelete: () => void;
  onConfirmDraft?: () => void;
}> = ({
  tx,
  wallets,
  categories,
  hideBalance,
  isSelectionMode = false,
  isSelected = false,
  onLongPress,
  onToggleSelect,
  onEdit,
  onDelete,
  onConfirmDraft,
}) => {
  const source = wallets.find((w) => w.id === tx.sourceWalletId);
  const dest = tx.destinationWalletId ? wallets.find((w) => w.id === tx.destinationWalletId) : undefined;
  const cat = tx.categoryId ? categories.find((c) => c.id === tx.categoryId) : undefined;
  const subCat = tx.subCategoryId ? categories.find((c) => c.id === tx.subCategoryId) : undefined;
  const displayCat = subCat ?? cat;

  const longPressTimerRef = useRef<number | null>(null);
  const longPressTriggeredRef = useRef(false);
  const startPosRef = useRef<{ x: number; y: number } | null>(null);

  const clearLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
    startPosRef.current = null;
  };

  useEffect(() => () => clearLongPress(), []);

  const title =
    tx.type === 'TRANSFER'
      ? tx.merchantName || `Transfer ${source?.name ?? ''} ke ${dest?.name ?? ''}`
      : tx.note || tx.merchantName || displayCat?.name || TYPE_LABELS[tx.type];

  const nominal = presentTransactionNominal(tx.type, tx.amountIdr, tx.interestOrFeeIdr, hideBalance);

  const iconBg = displayCat ? `${displayCat.colorHex}18` : tx.type === 'TRANSFER' ? '#0284C718' : '#64748B18';
  const iconColor = displayCat?.colorHex ?? (tx.type === 'TRANSFER' ? '#0284C7' : '#64748B');

  return (
    <div
      role="button"
      tabIndex={0}
      onPointerDown={(e) => {
        if (!onLongPress) return;
        if (e.pointerType === 'mouse' && e.button !== 0) return;
        longPressTriggeredRef.current = false;
        clearLongPress();
        startPosRef.current = { x: e.clientX, y: e.clientY };
        longPressTimerRef.current = window.setTimeout(() => {
          longPressTriggeredRef.current = true;
          longPressTimerRef.current = null;
          onLongPress();
        }, 450);
      }}
      onPointerMove={(e) => {
        if (!startPosRef.current || longPressTimerRef.current === null) return;
        const dx = e.clientX - startPosRef.current.x;
        const dy = e.clientY - startPosRef.current.y;
        if (Math.hypot(dx, dy) > 10) {
          clearLongPress();
        }
      }}
      onPointerUp={clearLongPress}
      onPointerLeave={clearLongPress}
      onPointerCancel={clearLongPress}
      onContextMenu={(e) => {
        if (onLongPress && longPressTriggeredRef.current) {
          e.preventDefault();
        }
      }}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          if (isSelectionMode && onToggleSelect) onToggleSelect();
          else onEdit();
        }
      }}
      onClick={() => {
        if (longPressTriggeredRef.current) {
          longPressTriggeredRef.current = false;
          return;
        }
        if (isSelectionMode && onToggleSelect) {
          onToggleSelect();
        } else {
          onEdit();
        }
      }}
      className={`py-3 flex items-center justify-between gap-3 transition-colors rounded-xl cursor-pointer select-none ${
        isSelected
          ? 'bg-emerald-50/90 px-2.5 ring-1 ring-emerald-400/50'
          : isSelectionMode
          ? 'px-2 hover:bg-slate-50'
          : 'hover:bg-slate-50/70'
      }`}
    >
      <div className="flex items-center gap-3 min-w-0 flex-1 text-left">
        <span
          style={{ backgroundColor: iconBg, color: iconColor }}
          className="h-10 w-10 rounded-full flex items-center justify-center shrink-0"
        >
          {tx.type === 'TRANSFER' ? (
            <SwapHorizIcon />
          ) : (
            <CategorySvgIcon iconKey={displayCat?.iconKey ?? 'category'} size={18} />
          )}
        </span>
        <div className="min-w-0">
          <p className="text-sm font-semibold text-slate-900 truncate">{title}</p>
          <p className="text-xs text-slate-500 mt-0.5 truncate">
            {formatDateId(tx.occurredAt)} ·{' '}
            {tx.type === 'TRANSFER' && dest
              ? `${source?.name ?? 'Dompet'} → ${dest.name}${
                  tx.interestOrFeeIdr > 0 ? ` · Admin ${formatRupiah(tx.interestOrFeeIdr)}` : ''
                }`
              : source?.name ?? 'Dompet'}
            {tx.splits.length > 0
              ? ` · ${tx.splits.length} split`
              : cat
              ? ` · ${cat.name}${subCat ? ` · ${subCat.name}` : ''}`
              : ''}
          </p>
          {tx.type === 'TRANSFER' && tx.note && (
            <p className="text-xs text-slate-600 mt-0.5 truncate">{tx.note}</p>
          )}
        </div>
      </div>

      <div className="flex items-center gap-1.5 shrink-0">
        {!isSelectionMode && onConfirmDraft && (
          <button
            type="button"
            onPointerDown={(e) => e.stopPropagation()}
            onClick={(e) => {
              e.stopPropagation();
              onConfirmDraft();
            }}
            className="min-h-[36px] px-3 rounded-lg bg-emerald-700 text-white text-xs font-semibold flex items-center gap-1"
          >
            <CheckIcon />
            <span>Konfirmasi</span>
          </button>
        )}
        <span className={`text-sm font-semibold font-mono-num ${nominal.colorClass}`}>
          {nominal.formatted}
        </span>
        {isSelectionMode ? (
          <span
            aria-hidden="true"
            className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-lg"
          >
            <span
              className={`h-5 w-5 rounded-md border flex items-center justify-center transition-colors ${
                isSelected
                  ? 'bg-emerald-700 border-emerald-700 text-white'
                  : 'bg-white border-slate-300 text-transparent'
              }`}
            >
              <CheckIcon />
            </span>
          </span>
        ) : (
          <button
            type="button"
            onPointerDown={(e) => e.stopPropagation()}
            onClick={(e) => {
              e.stopPropagation();
              onDelete();
            }}
            aria-label="Hapus transaksi"
            className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-lg text-slate-400 hover:text-[#DC2626] hover:bg-slate-100"
          >
            <DeleteOutlineIcon />
          </button>
        )}
      </div>
    </div>
  );
};

const WalletCardItem: React.FC<{
  wallet: Wallet;
  formattedBalance: string;
  formattedCashBalance?: string;
  isSelectionMode: boolean;
  isSelected: boolean;
  onLongPress: () => void;
  onToggleSelect: () => void;
  onEdit: () => void;
  onReconcile: () => void;
  onEditCash?: () => void;
}> = ({
  wallet,
  formattedBalance,
  formattedCashBalance,
  isSelectionMode,
  isSelected,
  onLongPress,
  onToggleSelect,
  onEdit,
  onReconcile,
  onEditCash,
}) => {
  const longPressTimerRef = useRef<number | null>(null);
  const longPressTriggeredRef = useRef(false);
  const startPosRef = useRef<{ x: number; y: number } | null>(null);

  const clearLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
    startPosRef.current = null;
  };

  useEffect(() => () => clearLongPress(), []);

  return (
    <div
      role="button"
      tabIndex={0}
      onPointerDown={(e) => {
        if (e.pointerType === 'mouse' && e.button !== 0) return;
        longPressTriggeredRef.current = false;
        clearLongPress();
        startPosRef.current = { x: e.clientX, y: e.clientY };
        longPressTimerRef.current = window.setTimeout(() => {
          longPressTriggeredRef.current = true;
          longPressTimerRef.current = null;
          onLongPress();
        }, 450);
      }}
      onPointerMove={(e) => {
        if (!startPosRef.current || longPressTimerRef.current === null) return;
        const dx = e.clientX - startPosRef.current.x;
        const dy = e.clientY - startPosRef.current.y;
        if (Math.hypot(dx, dy) > 10) {
          clearLongPress();
        }
      }}
      onPointerUp={clearLongPress}
      onPointerLeave={clearLongPress}
      onPointerCancel={clearLongPress}
      onContextMenu={(e) => {
        if (longPressTriggeredRef.current) {
          e.preventDefault();
        }
      }}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          if (isSelectionMode) onToggleSelect();
          else onEdit();
        }
      }}
      onClick={() => {
        if (longPressTriggeredRef.current) {
          longPressTriggeredRef.current = false;
          return;
        }
        if (isSelectionMode) {
          onToggleSelect();
        } else {
          onEdit();
        }
      }}
      className={`rounded-2xl p-5 flex items-start justify-between gap-4 border transition-colors cursor-pointer select-none ${
        isSelected
          ? 'bg-emerald-50/90 border-emerald-500 ring-1 ring-emerald-500/40'
          : 'bg-white border-slate-200 hover:border-slate-300'
      }`}
    >
      <div className="flex items-start gap-3.5 min-w-0">
        <WalletBrandBadge
          name={wallet.name}
          type={wallet.type}
          iconKey={wallet.iconKey}
          size={46}
        />
        <div className="space-y-0.5 min-w-0">
          <p className="text-xs text-slate-500">{WALLET_GROUP_LABELS[wallet.type]}</p>
          <h3 className="text-base font-semibold text-slate-900 truncate">{wallet.name}</h3>
          <p className="text-xl font-bold font-mono-num text-slate-900 pt-1">
            {formattedBalance}
          </p>
          {formattedCashBalance !== undefined && (
            <p className="text-xs font-mono-num font-semibold text-emerald-700 pt-0.5">
              Kas / RDN: {formattedCashBalance}
            </p>
          )}
        </div>
      </div>

      {isSelectionMode ? (
        <span
          aria-hidden="true"
          className="min-h-[40px] min-w-[40px] flex items-center justify-center shrink-0"
        >
          <span
            className={`h-5 w-5 rounded-md border flex items-center justify-center transition-colors ${
              isSelected
                ? 'bg-emerald-700 border-emerald-700 text-white'
                : 'bg-white border-slate-300 text-transparent'
            }`}
          >
            <CheckIcon />
          </span>
        </span>
      ) : (
        <div className="flex flex-col items-end gap-1.5 shrink-0">
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onPointerDown={(e) => e.stopPropagation()}
              onClick={(e) => {
                e.stopPropagation();
                onEdit();
              }}
              aria-label={`Ubah ${wallet.name}`}
              className="min-h-[40px] min-w-[40px] rounded-xl border border-slate-200 hover:bg-slate-50 text-slate-600 flex items-center justify-center"
            >
              <EditOutlineIcon />
            </button>
            <button
              type="button"
              onPointerDown={(e) => e.stopPropagation()}
              onClick={(e) => {
                e.stopPropagation();
                onReconcile();
              }}
              className="min-h-[40px] px-3 rounded-xl border border-slate-200 hover:bg-slate-50 text-xs font-semibold text-slate-700 flex items-center gap-1.5"
            >
              <TuneIcon />
              <span>Sesuaikan</span>
            </button>
          </div>
          {onEditCash && (
            <button
              type="button"
              onPointerDown={(e) => e.stopPropagation()}
              onClick={(e) => {
                e.stopPropagation();
                onEditCash();
              }}
              className="min-h-[34px] px-3 rounded-lg border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-[11px] font-semibold text-emerald-800"
            >
              Atur Kas / RDN
            </button>
          )}
        </div>
      )}
    </div>
  );
};

const WalletFormModal: React.FC<{
  initialWallet: Wallet | null;
  onClose: () => void;
  onSave: (wallet: Omit<Wallet, 'id'>, existingId?: number) => void;
}> = ({ initialWallet, onClose, onSave }) => {
  const isEditing = Boolean(initialWallet);
  const [name, setName] = useState(initialWallet?.name ?? '');
  const [type, setType] = useState<WalletType>(initialWallet?.type ?? 'EWALLET');
  const [iconKey, setIconKey] = useState<string | undefined>(initialWallet?.iconKey);
  const [manualIconPicked, setManualIconPicked] = useState(Boolean(initialWallet?.iconKey));
  const [balanceText, setBalanceText] = useState(
    initialWallet ? String(initialWallet.balanceIdr) : ''
  );
  const [creditLimit, setCreditLimit] = useState(
    initialWallet?.creditLimitIdr ? String(initialWallet.creditLimitIdr) : ''
  );
  const [showBrandPicker, setShowBrandPicker] = useState(false);

  const detectedBrand = useMemo(() => detectBrandByName(name), [name]);

  const handleNameChange = (val: string) => {
    setName(val);
    if (!manualIconPicked) {
      const matched = detectBrandByName(val);
      if (matched) {
        setIconKey(matched.key);
        setType(matched.defaultWalletType);
      } else {
        setIconKey(undefined);
      }
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const bal = Number(balanceText.replace(/[^-\d]/g, '') || 0);
          onSave(
            {
              name: name.trim() || 'Dompet Baru',
              type,
              iconKey,
              balanceIdr: bal,
              initialBalanceIdr: initialWallet?.initialBalanceIdr ?? bal,
              creditLimitIdr: creditLimit ? Number(creditLimit.replace(/\D/g, '')) : undefined,
            },
            initialWallet?.id
          );
        }}
        className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-6 space-y-4"
      >
        <div className="flex items-center justify-between gap-2">
          <h3 className="text-lg font-bold text-slate-900">
            {isEditing ? 'Ubah Dompet & Ikon' : 'Tambah Dompet Baru'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="text-xs font-semibold text-slate-500 hover:text-slate-800 px-2 py-1"
          >
            Tutup
          </button>
        </div>

        {/* Preview Ikon Brand + Pemilih Manual */}
        <div className="flex items-center justify-between gap-3 bg-slate-50 border border-slate-200 rounded-xl p-3">
          <div className="flex items-center gap-3 min-w-0">
            <WalletBrandBadge name={name} type={type} iconKey={iconKey} size={44} />
            <div className="min-w-0">
              <p className="text-xs font-semibold text-slate-800 truncate">
                {detectedBrand && !manualIconPicked
                  ? `Terdeteksi otomatis: ${detectedBrand.label}`
                  : manualIconPicked
                  ? 'Ikon dipilih manual'
                  : `Ikon tipe ${WALLET_GROUP_LABELS[type]}`}
              </p>
              <p className="text-[11px] text-slate-500">
                Ketik ShopeePay, GoPay, BCA, Mandiri, Bibit, dll.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setShowBrandPicker(true)}
            className="min-h-[38px] px-3 rounded-lg bg-white border border-slate-200 hover:bg-slate-100 text-xs font-semibold text-emerald-700 shrink-0"
          >
            Pilih Ikon
          </button>
        </div>

        <input
          type="text"
          value={name}
          onChange={(e) => handleNameChange(e.target.value)}
          placeholder="Nama dompet (contoh: ShopeePay, GoPay, BCA, SeaBank, Bibit)"
          className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
          required
        />

        <select
          value={type}
          onChange={(e) => setType(e.target.value as WalletType)}
          className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
        >
          {Object.entries(WALLET_GROUP_LABELS).map(([k, label]) => (
            <option key={k} value={k}>
              {label}
            </option>
          ))}
        </select>

        {!isEditing && (
          <div>
            <label className="text-xs font-medium text-slate-600 block mb-1">Saldo Awal</label>
            <RupiahInput
              value={balanceText}
              onChange={setBalanceText}
              allowNegative
              ariaLabel="Saldo awal dompet"
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num focus:outline-none focus:border-emerald-700"
            />
          </div>
        )}

        {type === 'CREDIT_CARD' && (
          <div>
            <label className="text-xs font-medium text-slate-600 block mb-1">Limit Kartu Kredit</label>
            <RupiahInput
              value={creditLimit}
              onChange={setCreditLimit}
              ariaLabel="Limit kartu kredit"
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num focus:outline-none focus:border-emerald-700"
            />
          </div>
        )}

        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm">
            Batal
          </button>
          <button type="submit" className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold">
            Simpan
          </button>
        </div>
      </form>

      {showBrandPicker && (
        <WalletBrandPickerModal
          walletName={name}
          walletType={type}
          selectedIconKey={iconKey}
          onSelect={(pickedKey, suggestedType) => {
            if (pickedKey) {
              setIconKey(pickedKey);
              setManualIconPicked(true);
              if (suggestedType) setType(suggestedType);
            } else {
              setManualIconPicked(false);
              const matched = detectBrandByName(name);
              setIconKey(matched?.key);
              if (matched) setType(matched.defaultWalletType);
            }
          }}
          onClose={() => setShowBrandPicker(false)}
        />
      )}
    </div>
  );
};

const ReconcileModal: React.FC<{
  wallet: Wallet;
  onClose: () => void;
  onConfirm: (actualBalanceIdr: number, note: string) => void;
}> = ({ wallet, onClose, onConfirm }) => {
  const [actualText, setActualText] = useState(String(wallet.balanceIdr));
  const [note, setNote] = useState('Penyesuaian saldo riil');
  const actual = Number(actualText.replace(/[^-\d]/g, '') || 0);
  const delta = actual - wallet.balanceIdr;

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <div className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-6 space-y-4">
        <h3 className="text-lg font-bold text-slate-900">Rekonsiliasi {wallet.name}</h3>
        <p className="text-sm text-slate-600">
          Saldo tercatat saat ini:{' '}
          <span className="font-mono-num font-semibold text-slate-900">{formatRupiah(wallet.balanceIdr)}</span>
        </p>
        <div>
          <label className="text-xs font-medium text-slate-600 block mb-1">Saldo Riil Saat Ini</label>
          <RupiahInput
            value={actualText}
            onChange={setActualText}
            allowNegative
            ariaLabel="Saldo riil saat ini"
            className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num focus:outline-none focus:border-emerald-700"
          />
        </div>
        <p className="text-sm">
          Selisih penyesuaian:{' '}
          <span
            className={`font-mono-num font-semibold ${
              delta > 0 ? 'text-[#16A34A]' : delta < 0 ? 'text-[#DC2626]' : 'text-slate-600'
            }`}
          >
            {formatRupiah(delta, delta > 0)}
          </span>
        </p>
        <input
          type="text"
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="Catatan rekonsiliasi"
          className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
        />
        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm">
            Batal
          </button>
          <button
            type="button"
            onClick={() => onConfirm(actual, note)}
            className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
          >
            Sesuaikan Saldo
          </button>
        </div>
      </div>
    </div>
  );
};

const TypeAndCategoryFilterModal: React.FC<{
  categories: Category[];
  selectedTypes: TransactionType[];
  selectedCategoryIds: number[];
  onApply: (types: TransactionType[], categoryIds: number[]) => void;
  onClose: () => void;
}> = ({ categories, selectedTypes, selectedCategoryIds, onApply, onClose }) => {
  const [draftTypes, setDraftTypes] = useState<TransactionType[]>(selectedTypes);
  const [draftCatIds, setDraftCatIds] = useState<number[]>(selectedCategoryIds);

  const [activeKind, setActiveKind] = useState<'EXPENSE' | 'INCOME'>(() => {
    const firstCat = categories.find((c) => selectedCategoryIds.includes(c.id));
    if (firstCat) return firstCat.kind === 'INCOME' ? 'INCOME' : 'EXPENSE';
    if (selectedTypes.includes('INCOME') && !selectedTypes.includes('EXPENSE')) return 'INCOME';
    return 'EXPENSE';
  });

  const [parentId, setParentId] = useState<number | undefined>(() => {
    const firstSelected = categories.find((c) => selectedCategoryIds.includes(c.id));
    if (!firstSelected) return undefined;
    return firstSelected.parentId ?? firstSelected.id;
  });
  const [subId, setSubId] = useState<number | undefined>(() => {
    const firstSelected = categories.find((c) => selectedCategoryIds.includes(c.id) && c.parentId != null);
    return firstSelected?.id;
  });

  const hasExpenseType = draftTypes.includes('EXPENSE');
  const hasIncomeType = draftTypes.includes('INCOME');
  const onlyNonCategoryTypes =
    draftTypes.length > 0 && !hasExpenseType && !hasIncomeType;

  const effectiveKind: 'EXPENSE' | 'INCOME' =
    hasExpenseType && !hasIncomeType
      ? 'EXPENSE'
      : hasIncomeType && !hasExpenseType
      ? 'INCOME'
      : activeKind;

  const parentOptions = useMemo(
    () => categories.filter((c) => c.parentId == null && c.kind === effectiveKind),
    [categories, effectiveKind]
  );

  const subOptions = useMemo(
    () => (parentId != null ? categories.filter((c) => c.parentId === parentId) : []),
    [categories, parentId]
  );

  const currentTargetId = onlyNonCategoryTypes ? undefined : subId ?? parentId;

  const toggleType = (t: TransactionType) => {
    setDraftTypes((prev) => {
      const exists = prev.includes(t);
      const next = exists ? prev.filter((x) => x !== t) : [...prev, t];
      if (!exists && (t === 'EXPENSE' || t === 'INCOME')) {
        if (t !== effectiveKind) {
          setActiveKind(t);
          setParentId(undefined);
          setSubId(undefined);
        }
      }
      return next;
    });
  };

  const addCurrentSelectionToDraft = () => {
    if (currentTargetId == null) return;
    setDraftCatIds((prev) => (prev.includes(currentTargetId) ? prev : [...prev, currentTargetId]));
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <div className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 space-y-4 max-h-[90vh] overflow-y-auto">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h3 className="text-base font-bold text-slate-900">Filter Tipe &amp; Kategori</h3>
            <p className="text-xs text-slate-500">Pilih tipe transaksi atau rincian kategori &amp; sub-kategori</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="min-h-[36px] px-2.5 rounded-lg text-xs font-medium text-slate-500 hover:bg-slate-100"
          >
            Tutup
          </button>
        </div>

        <div className="space-y-2">
          <p className="text-xs font-semibold text-slate-700">Tipe Transaksi (Opsional)</p>
          <div className="grid grid-cols-2 gap-2">
            {(
              [
                ['EXPENSE', 'Pengeluaran', 'bg-rose-50 border-rose-300 text-[#DC2626]'],
                ['INCOME', 'Pemasukan', 'bg-emerald-50 border-emerald-300 text-[#16A34A]'],
                ['TRANSFER', 'Transfer', 'bg-sky-50 border-sky-300 text-sky-800'],
                ['ADJUSTMENT', 'Penyesuaian Saldo', 'bg-amber-50 border-amber-300 text-amber-800'],
              ] as Array<[TransactionType, string, string]>
            ).map(([t, label, activeCls]) => {
              const checked = draftTypes.includes(t);
              return (
                <button
                  key={t}
                  type="button"
                  onClick={() => toggleType(t)}
                  className={`min-h-[40px] px-3 rounded-xl border text-xs font-semibold flex items-center justify-between gap-1.5 transition-colors ${
                    checked ? activeCls : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  <span className="truncate">{label}</span>
                  {checked && <CheckIcon />}
                </button>
              );
            })}
          </div>
        </div>

        {onlyNonCategoryTypes ? (
          <div className="bg-slate-50 border border-slate-200 rounded-xl px-3.5 py-3 text-xs text-slate-600">
            Transfer dan Penyesuaian Saldo tidak memiliki kategori. Aktifkan juga{' '}
            <span className="font-semibold text-slate-800">Pengeluaran</span> atau{' '}
            <span className="font-semibold text-slate-800">Pemasukan</span> jika ingin memfilter kategori.
          </div>
        ) : (
          <div className="bg-slate-50 border border-slate-200 rounded-2xl p-3.5 space-y-3">
            {!(hasExpenseType && !hasIncomeType) && !(hasIncomeType && !hasExpenseType) && (
              <div className="grid grid-cols-2 gap-1.5 bg-slate-200/70 p-1 rounded-xl">
                <button
                  type="button"
                  onClick={() => {
                    setActiveKind('EXPENSE');
                    setParentId(undefined);
                    setSubId(undefined);
                  }}
                  className={`min-h-[36px] rounded-lg text-xs font-semibold transition-colors ${
                    effectiveKind === 'EXPENSE'
                      ? 'bg-[#DC2626] text-white shadow-xs'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  Kategori Pengeluaran
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setActiveKind('INCOME');
                    setParentId(undefined);
                    setSubId(undefined);
                  }}
                  className={`min-h-[36px] rounded-lg text-xs font-semibold transition-colors ${
                    effectiveKind === 'INCOME'
                      ? 'bg-[#16A34A] text-white shadow-xs'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  Kategori Pemasukan
                </button>
              </div>
            )}

            <CategoryDropdown
              label={effectiveKind === 'EXPENSE' ? 'Kategori Pengeluaran' : 'Kategori Pemasukan'}
              placeholder={`Semua Kategori ${effectiveKind === 'EXPENSE' ? 'Pengeluaran' : 'Pemasukan'}`}
              allowEmptyOptionLabel={`Semua Kategori ${effectiveKind === 'EXPENSE' ? 'Pengeluaran' : 'Pemasukan'}`}
              options={parentOptions}
              selectedId={parentId}
              onChange={(nextParentId) => {
                setParentId(nextParentId);
                setSubId(undefined);
              }}
            />

            <CategoryDropdown
              label="Sub-Kategori (Opsional)"
              placeholder={
                parentId == null
                  ? 'Pilih kategori utama terlebih dahulu'
                  : 'Hanya Kategori Utama (Semua Sub-Kategori)'
              }
              allowEmptyOptionLabel="Hanya Kategori Utama (Semua Sub-Kategori)"
              disabled={parentId == null}
              options={subOptions}
              selectedId={subId}
              onChange={(nextSubId) => setSubId(nextSubId)}
            />

            {currentTargetId != null && (
              <button
                type="button"
                onClick={addCurrentSelectionToDraft}
                className="w-full min-h-[40px] rounded-xl border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-emerald-800 text-xs font-semibold transition-colors"
              >
                + Tambah ke Daftar Filter ({categories.find((c) => c.id === currentTargetId)?.name})
              </button>
            )}
          </div>
        )}

        {!onlyNonCategoryTypes && draftCatIds.length > 0 && (
          <div className="space-y-1.5">
            <p className="text-xs font-semibold text-slate-600">Kategori Terpilih ({draftCatIds.length})</p>
            <div className="flex flex-wrap gap-1.5">
              {draftCatIds.map((id) => {
                const cat = categories.find((c) => c.id === id);
                if (!cat) return null;
                return (
                  <button
                    key={id}
                    type="button"
                    onClick={() => setDraftCatIds((prev) => prev.filter((x) => x !== id))}
                    className="min-h-[32px] px-2.5 rounded-lg bg-slate-100 hover:bg-rose-50 text-xs font-medium text-slate-800 hover:text-rose-800 flex items-center gap-1.5 transition-colors"
                  >
                    <span style={{ color: cat.colorHex }}>
                      <CategorySvgIcon iconKey={cat.iconKey} size={13} />
                    </span>
                    <span>{cat.name}</span>
                    <span className="text-slate-400">×</span>
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div className="flex justify-end gap-2 pt-2 border-t border-slate-100">
          {(draftTypes.length > 0 ||
            draftCatIds.length > 0 ||
            selectedTypes.length > 0 ||
            selectedCategoryIds.length > 0 ||
            currentTargetId != null) && (
            <button
              type="button"
              onClick={() => onApply([], [])}
              className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm"
            >
              Semua
            </button>
          )}
          <button
            type="button"
            onClick={() => {
              if (onlyNonCategoryTypes) {
                onApply(draftTypes, []);
                return;
              }
              const mergedCats =
                draftCatIds.length > 0
                  ? currentTargetId != null && !draftCatIds.includes(currentTargetId)
                    ? [...draftCatIds, currentTargetId]
                    : draftCatIds
                  : currentTargetId != null
                  ? [currentTargetId]
                  : [];
              onApply(draftTypes, mergedCats);
            }}
            className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
          >
            Terapkan
          </button>
        </div>
      </div>
    </div>
  );
};
