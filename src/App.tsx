import React, { useEffect, useMemo, useState } from 'react';
import {
  AccountBalanceWalletIcon,
  AddIcon,
  CalendarIcon,
  CategorySvgIcon,
  CheckIcon,
  DeleteOutlineIcon,
  EyeIcon,
  EyeOffIcon,
  FilterIcon,
  HomeIcon,
  QrCodeScannerIcon,
  ReceiptLongIcon,
  RepeatIcon,
  SearchIcon,
  SwapHorizIcon,
  TrackChangesIcon,
  TuneIcon,
} from './components/Icons';
import { ArchitectureView } from './components/ArchitectureView';
import { BudgetPlannerView, HomeBudgetPreviewCard } from './components/BudgetPlannerView';
import { CategoryDropdown } from './components/CategoryDropdown';
import { CategoryManagerSection } from './components/CategoryFormModal';
import { ExpenseAnalyticsView, HomeExpenseChartPreviewCard } from './components/ExpenseAnalyticsView';
import { QuickTransactionModal } from './components/QuickTransactionModal';
import { RupiahInput } from './components/RupiahInput';
import {
  calculateBudgetSummary,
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
  exportTemplateCsv,
  exportTransactionsCsv,
  exportTransactionsPdf,
  exportTransactionsXlsx,
  ImportedEntry,
  parseImportedFile,
} from './lib/portability';
import {
  AppPreferences,
  BudgetSettings,
  Category,
  DateFilterPreset,
  RecurringConfigInput,
  RecurringRule,
  Transaction,
  TransactionType,
  Wallet,
  WalletType,
} from './types/finance';

type TabKey = 'home' | 'analytics' | 'transactions' | 'wallets' | 'plans' | 'settings';

const STORAGE_KEY = 'sakulokal_v3_state';

const DEFAULT_CATEGORIES: Category[] = [
  { id: 1, name: 'Makanan & Minuman', parentId: null, kind: 'EXPENSE', iconKey: 'food', colorHex: '#EA580C', isDefault: true },
  { id: 2, name: 'Tagihan & Utilitas', parentId: null, kind: 'EXPENSE', iconKey: 'bills', colorHex: '#0284C7', isDefault: true },
  { id: 3, name: 'Transportasi', parentId: null, kind: 'EXPENSE', iconKey: 'transport', colorHex: '#7C3AED', isDefault: true },
  { id: 4, name: 'Belanja Harian', parentId: null, kind: 'EXPENSE', iconKey: 'groceries', colorHex: '#0D9488', isDefault: true },
  { id: 5, name: 'Kesehatan', parentId: null, kind: 'EXPENSE', iconKey: 'health', colorHex: '#E11D48', isDefault: true },
  { id: 6, name: 'Hiburan & Hobi', parentId: null, kind: 'EXPENSE', iconKey: 'lifestyle', colorHex: '#DB2777', isDefault: true },
  { id: 7, name: 'Biaya Admin & Bunga', parentId: null, kind: 'DEBT_FEE', iconKey: 'bills', colorHex: '#64748B', isDefault: true },
  { id: 8, name: 'Gaji', parentId: null, kind: 'INCOME', iconKey: 'salary', colorHex: '#047857', isDefault: true },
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
  { id: 108, name: 'Gaji Pokok', parentId: 8, kind: 'INCOME', iconKey: 'salary', colorHex: '#047857', isDefault: true },
  { id: 109, name: 'Tunjangan', parentId: 8, kind: 'INCOME', iconKey: 'salary', colorHex: '#047857', isDefault: true },
];

interface PersistedState {
  preferences: AppPreferences;
  wallets: Wallet[];
  categories: Category[];
  recurringRules: RecurringRule[];
  transactions: Transaction[];
  budgetSettings: BudgetSettings;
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
    transactions: [],
    budgetSettings: createDefaultBudgetSettings(DEFAULT_CATEGORIES),
    nextId: 200,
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
    },
    wallets: [
      { id: 1, name: 'Uang Cash', type: 'CASH', balanceIdr: 650_000, initialBalanceIdr: 650_000 },
      { id: 2, name: 'Bank BSI', type: 'BANK', balanceIdr: 14_250_000, initialBalanceIdr: 14_250_000, accountLabel: '•••• 4812' },
      { id: 3, name: 'GoPay', type: 'EWALLET', balanceIdr: 840_000, initialBalanceIdr: 840_000 },
      { id: 4, name: 'OVO', type: 'EWALLET', balanceIdr: 425_000, initialBalanceIdr: 425_000 },
      { id: 5, name: 'ShopeePay', type: 'EWALLET', balanceIdr: 310_000, initialBalanceIdr: 310_000 },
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
        merchantName: 'Gaji Bulanan',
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
        merchantName: 'Token Listrik PLN',
        note: 'Tagihan listrik bulanan',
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
        sourceWalletId: 5,
        occurredAt: now - 2 * day,
        merchantName: 'Alfamart Kemang',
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
        merchantName: 'Warteg Bahari',
        note: 'Makan siang',
        tags: ['makan'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
    ],
    nextId: 200,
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
  LAST_1_DAY: '1 Hari Lalu',
  LAST_1_WEEK: '1 Minggu Lalu',
  LAST_1_MONTH: '1 Bulan Lalu',
  CUSTOM: 'Custom Tanggal',
};

export default function App() {
  const [state, setState] = useState<PersistedState>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved) as PersistedState;
        const cats = parsed.categories?.length ? parsed.categories : DEFAULT_CATEGORIES;
        return {
          ...parsed,
          categories: cats,
          recurringRules: parsed.recurringRules ?? [],
          budgetSettings:
            parsed.budgetSettings && Array.isArray(parsed.budgetSettings.allocations)
              ? parsed.budgetSettings
              : createDefaultBudgetSettings(cats),
        };
      }
    } catch {
      // Abaikan jika korup
    }
    return {
      preferences: {
        onboardingCompleted: false,
        primaryCurrency: 'IDR',
        cycleStartDay: 1,
        appLockEnabled: false,
        hideBalances: false,
        defaultWalletId: null,
      },
      wallets: [],
      categories: DEFAULT_CATEGORIES,
      recurringRules: [],
      transactions: [],
      budgetSettings: createDefaultBudgetSettings(DEFAULT_CATEGORIES),
      nextId: 200,
    };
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
  const [txSubTab, setTxSubTab] = useState<'history' | 'drafts'>('history');
  const [plansSubTab, setPlansSubTab] = useState<'budget' | 'recurring'>('budget');

  const [modalConfig, setModalConfig] = useState<{
    open: boolean;
    editingTx: Transaction | null;
    initialType: TransactionType;
    initialCategoryId?: number;
    initialDestWalletId?: number;
    openScan: boolean;
  }>({ open: false, editingTx: null, initialType: 'EXPENSE', openScan: false });

  const [showAddWallet, setShowAddWallet] = useState(false);
  const [reconcileTarget, setReconcileTarget] = useState<Wallet | null>(null);
  const [resetConfirmStep, setResetConfirmStep] = useState<0 | 1 | 2>(0);

  // Filter ringkas transaksi: default 1 Bulan Lalu + pop-up dialog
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

  const [toast, setToast] = useState<{ message: string; undoTxId?: number } | null>(null);

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), toast.undoTxId ? 10_000 : 3_500);
    return () => clearTimeout(timer);
  }, [toast]);

  const summary = useMemo(
    () => calculateSummary(state.transactions, state.wallets, state.preferences.cycleStartDay),
    [state.transactions, state.wallets, state.preferences.cycleStartDay]
  );

  const budgetSummary = useMemo(
    () =>
      calculateBudgetSummary(
        state.transactions,
        state.wallets,
        state.categories,
        state.budgetSettings
      ),
    [state.transactions, state.wallets, state.categories, state.budgetSettings]
  );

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

    if (datePreset === 'LAST_1_DAY') {
      rangeStart = startOfToday;
    } else if (datePreset === 'LAST_1_WEEK') {
      rangeStart = startOfToday - 6 * 86_400_000;
    } else if (datePreset === 'LAST_1_MONTH') {
      const m = new Date(now.getFullYear(), now.getMonth() - 1, now.getDate());
      rangeStart = m.getTime();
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
  ]);

  const maskRupiah = (amount: number, showPlus = false) =>
    state.preferences.hideBalances ? 'Rp••••••' : formatRupiah(amount, showPlus);

  const applyWalletDeltas = (wallets: Wallet[], deltas: Array<{ walletId: number; deltaIdr: number }>, sign = 1) =>
    wallets.map((w) => {
      const match = deltas.filter((d) => d.walletId === w.id).reduce((acc, d) => acc + d.deltaIdr * sign, 0);
      return match === 0 ? w : { ...w, balanceIdr: w.balanceIdr + match };
    });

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
            title: draftTx.merchantName || catTitle,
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
            merchantName: rule.title,
            note: rule.note || 'Dicatat otomatis dari jadwal berulang',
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
      let nextWallets = [...prev.wallets];
      let nextCats = [...prev.categories];
      const addedTxs: Transaction[] = [];
      let nextId = prev.nextId;

      const getOrCreateWallet = (rawName: string): Wallet => {
        const clean = rawName.trim() || 'Uang Cash';
        const existing = nextWallets.find((w) => w.name.toLowerCase() === clean.toLowerCase());
        if (existing) return existing;
        const lower = clean.toLowerCase();
        const inferredType: WalletType =
          lower.includes('cash') || lower.includes('tunai')
            ? 'CASH'
            : lower.includes('ovo') || lower.includes('gopay') || lower.includes('dana') || lower.includes('shopee')
            ? 'EWALLET'
            : lower.includes('kredit')
            ? 'CREDIT_CARD'
            : 'BANK';
        const created: Wallet = {
          id: nextId++,
          name: clean,
          type: inferredType,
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
          colorHex: kind === 'INCOME' ? '#047857' : '#0284C7',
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
          merchantName: entry.merchantName,
          note: entry.note,
          tags: ['impor'],
          receiptCode: entry.receiptCode,
          inputSource: 'MANUAL',
          isDraft: false,
          splits: [],
        };
        addedTxs.push(tx);
        nextWallets = applyWalletDeltas(nextWallets, calculateWalletDeltas(tx), 1);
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
          <div className="space-y-2">
            <p className="text-xs font-medium text-emerald-700">100% Offline-First · Tanpa Akun & Cloud</p>
            <h1 className="text-2xl sm:text-3xl font-bold text-slate-900 tracking-tight">
              Selamat datang di SakuLokal
            </h1>
            <p className="text-sm text-slate-600 leading-relaxed">
              Seluruh catatan keuangan tersimpan lokal dengan tipe bilangan bulat Rupiah yang akurat dan mudah digunakan.
            </p>
          </div>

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
                <span className="text-sm font-semibold text-slate-900 block">Kunci Aplikasi (PIN & Biometrik)</span>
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

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 pb-24 md:pb-10">
      {/* Top Bar Contract: 3 zona, whitespace-nowrap, tanpa subteks di sebelah brand */}
      <header className="sticky top-0 z-30 bg-white/95 backdrop-blur-md border-b border-slate-200">
        <div className="max-w-6xl mx-auto px-4 sm:px-6 h-14 flex items-center justify-between gap-8">
          <button
            type="button"
            onClick={() => setActiveTab('home')}
            className="text-lg font-bold tracking-tight text-slate-900 whitespace-nowrap shrink-0"
          >
            SakuLokal
          </button>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            {(
              [
                ['home', 'Beranda'],
                ['transactions', 'Transaksi'],
                ['wallets', 'Dompet'],
                ['plans', 'Rencana'],
                ['settings', 'Pengaturan'],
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

          <button
            type="button"
            onClick={() =>
              setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: false })
            }
            className="min-h-[40px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5 whitespace-nowrap shrink-0 transition-colors"
          >
            <AddIcon size={16} />
            <span>Catat Cepat</span>
          </button>
        </div>
      </header>

      <main key={activeTab} className="max-w-6xl mx-auto px-4 sm:px-6 py-6 space-y-6 animate-saku-view">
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
                    <p className="text-base sm:text-lg font-bold font-mono-num text-emerald-700 mt-0.5">
                      {maskRupiah(summary.totalIncome, true)}
                    </p>
                  </div>
                  <div className="bg-rose-50 rounded-xl px-3.5 py-2.5">
                    <p className="text-xs font-medium text-rose-900">Pengeluaran Siklus</p>
                    <p className="text-base sm:text-lg font-bold font-mono-num text-rose-700 mt-0.5">
                      {maskRupiah(-summary.totalExpense)}
                    </p>
                  </div>
                  <div className="col-span-2 sm:col-span-1 bg-white/10 rounded-xl px-3.5 py-2.5">
                    <p className="text-xs font-medium text-emerald-100">Arus Kas Bersih</p>
                    <p className="text-base sm:text-lg font-bold font-mono-num text-white mt-0.5">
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

              <HomeExpenseChartPreviewCard
                transactions={state.transactions}
                categories={state.categories}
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

                {postedTransactions.length === 0 ? (
                  <p className="text-sm text-slate-500 py-6">
                    Belum ada transaksi tercatat. Ketuk tombol + di bawah atau Catat Transaksi untuk memulai.
                  </p>
                ) : (
                  <div className="divide-y divide-slate-100">
                    {postedTransactions.slice(0, 6).map((tx) => (
                      <TransactionItemRow
                        key={tx.id}
                        tx={tx}
                        wallets={state.wallets}
                        categories={state.categories}
                        hideBalance={state.preferences.hideBalances}
                        onEdit={() =>
                          setModalConfig({ open: true, editingTx: tx, initialType: tx.type, openScan: false })
                        }
                        onDelete={() => handleSoftDelete(tx.id)}
                      />
                    ))}
                  </div>
                )}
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
                    Kelola & Transfer
                  </button>
                </div>
                <div className="divide-y divide-slate-100">
                  {state.wallets.map((w) => (
                    <div key={w.id} className="py-3 flex items-center justify-between gap-4">
                      <div>
                        <p className="text-sm font-semibold text-slate-900">{w.name}</p>
                        <p className="text-xs text-slate-500">
                          {WALLET_GROUP_LABELS[w.type]}
                          {w.accountLabel ? ` · ${w.accountLabel}` : ''}
                        </p>
                      </div>
                      <p className="text-sm font-semibold font-mono-num text-slate-900">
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
            cycleStartMillis={summary.startMillis}
            cycleEndMillis={summary.endMillis}
            hideBalances={state.preferences.hideBalances}
            onBack={() => setActiveTab('home')}
          />
        )}

        {activeTab === 'transactions' && (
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

            {/* Filter super ringkas: cari + 2 tombol (Waktu & Tipe/Kategori) yang membuka pop-up gabungan */}
            <div className="grid grid-cols-1 sm:grid-cols-12 gap-2.5">
              <div className="sm:col-span-6 relative">
                <span className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400">
                  <SearchIcon />
                </span>
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Cari catatan, toko, kategori, atau dompet..."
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

            {filteredTransactions.length === 0 ? (
              <div className="py-8 text-center space-y-2">
                <p className="text-sm text-slate-500">Tidak ada transaksi pada rentang filter ini.</p>
                {(datePreset !== 'LAST_1_MONTH' || filterTypes.length > 0 || filterCategoryIds.length > 0 || searchQuery) && (
                  <button
                    type="button"
                    onClick={() => {
                      setDatePreset('LAST_1_MONTH');
                      setFilterTypes([]);
                      setFilterCategoryIds([]);
                      setSearchQuery('');
                    }}
                    className="min-h-[40px] px-4 rounded-xl text-xs font-semibold text-emerald-700 hover:underline"
                  >
                    Reset ke 1 Bulan Lalu
                  </button>
                )}
              </div>
            ) : (
              <div className="divide-y divide-slate-100">
                {filteredTransactions.map((tx) => (
                  <div key={tx.id} className="py-1">
                    <TransactionItemRow
                      tx={tx}
                      wallets={state.wallets}
                      categories={state.categories}
                      hideBalance={state.preferences.hideBalances}
                      onEdit={() =>
                        setModalConfig({ open: true, editingTx: tx, initialType: tx.type, openScan: false })
                      }
                      onDelete={() => handleSoftDelete(tx.id)}
                      onConfirmDraft={tx.isDraft ? () => handleConfirmDraft(tx.id) : undefined}
                    />
                  </div>
                ))}
              </div>
            )}
          </section>
        )}

        {activeTab === 'wallets' && (
          <div className="space-y-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h1 className="text-xl font-bold text-slate-900">Dompet & Transfer</h1>
                <p className="text-sm text-slate-500">
                  Tambahkan dompet tunai, bank, atau e-wallet dan transfer antardompet kapan saja.
                </p>
              </div>
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => setShowAddWallet(true)}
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

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {state.wallets.map((wallet) => (
                <div
                  key={wallet.id}
                  className="bg-white border border-slate-200 rounded-2xl p-5 flex items-start justify-between gap-4"
                >
                  <div className="space-y-1">
                    <p className="text-xs text-slate-500">{WALLET_GROUP_LABELS[wallet.type]}</p>
                    <h3 className="text-base font-semibold text-slate-900">{wallet.name}</h3>
                    <p className="text-xl font-bold font-mono-num text-slate-900 pt-1">
                      {maskRupiah(wallet.balanceIdr)}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setReconcileTarget(wallet)}
                    className="min-h-[44px] px-3 rounded-xl border border-slate-200 hover:bg-slate-50 text-xs font-semibold text-slate-700 flex items-center gap-1.5"
                  >
                    <TuneIcon />
                    <span>Sesuaikan</span>
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}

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
                Transaksi Berulang ({state.recurringRules.length})
              </button>
            </div>

            {plansSubTab === 'budget' ? (
              <BudgetPlannerView
                settings={state.budgetSettings}
                budgetSummary={budgetSummary}
                categories={state.categories}
                wallets={state.wallets}
                hideBalances={state.preferences.hideBalances}
                onSaveSettings={(nextBudgetSettings) => {
                  setState((p) => ({ ...p, budgetSettings: nextBudgetSettings }));
                  setToast({ message: 'Pengaturan anggaran disimpan' });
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
              <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h1 className="text-xl font-bold text-slate-900">Jadwal Transaksi Berulang</h1>
                    <p className="text-sm text-slate-500">
                      Kelola pemasukan rutin (gaji) dan tagihan berkala (listrik, sewa rumah).
                    </p>
                  </div>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() =>
                        setModalConfig({ open: true, editingTx: null, initialType: 'EXPENSE', openScan: false })
                      }
                      className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
                    >
                      Buat Jadwal
                    </button>
                    <button
                      type="button"
                      onClick={handleRunDueRecurring}
                      className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Cek Jatuh Tempo
                    </button>
                  </div>
                </div>

                {state.recurringRules.length === 0 ? (
                  <p className="text-sm text-slate-500 py-4">
                    Belum ada jadwal berulang. Centang "Transaksi Berulang?" saat mencatat transaksi baru.
                  </p>
                ) : (
                  <div className="divide-y divide-slate-100">
                    {state.recurringRules.map((rule) => {
                      const wallet = state.wallets.find((w) => w.id === rule.walletId);
                      const freqText =
                        rule.frequency === 'DAILY'
                          ? 'Per Hari'
                          : rule.frequency === 'WEEKLY'
                          ? 'Per Minggu'
                          : rule.frequency === 'MONTHLY'
                          ? 'Per Bulan'
                          : rule.frequency === 'YEARLY'
                          ? 'Per Tahun'
                          : `Setiap ${rule.customIntervalValue} ${rule.customIntervalUnit}`;
                      return (
                        <div key={rule.id} className="py-3.5 flex items-center justify-between gap-4">
                          <div className="min-w-0">
                            <div className="flex items-center gap-2">
                              <span className="text-emerald-700">
                                <RepeatIcon />
                              </span>
                              <p className="text-sm font-semibold text-slate-900 truncate">{rule.title}</p>
                            </div>
                            <p className="text-xs text-slate-500 mt-0.5">
                              {TYPE_LABELS[rule.type]} · {freqText} · {wallet?.name ?? 'Dompet'} · Berikutnya{' '}
                              {formatDateId(rule.nextDueAt)}
                            </p>
                          </div>
                          <div className="flex items-center gap-3 shrink-0">
                            <span className="text-sm font-semibold font-mono-num text-slate-900">
                              {formatRupiah(rule.amountIdr)}
                            </span>
                            <input
                              type="checkbox"
                              checked={rule.isActive}
                              aria-label="Aktifkan jadwal berulang"
                              onChange={(e) =>
                                setState((p) => ({
                                  ...p,
                                  recurringRules: p.recurringRules.map((r) =>
                                    r.id === rule.id ? { ...r, isActive: e.target.checked } : r
                                  ),
                                }))
                              }
                              className="h-4 w-4 accent-emerald-700"
                            />
                            <button
                              type="button"
                              onClick={() =>
                                setState((p) => ({
                                  ...p,
                                  recurringRules: p.recurringRules.filter((r) => r.id !== rule.id),
                                }))
                              }
                              aria-label="Hapus jadwal"
                              className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-lg text-slate-400 hover:text-rose-700"
                            >
                              <DeleteOutlineIcon />
                            </button>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            )}

            <button
              type="button"
              onClick={() => setActiveTab('settings')}
              className="w-full md:hidden min-h-[48px] px-4 rounded-2xl bg-white border border-slate-200 text-sm font-semibold text-slate-800"
            >
              Pengaturan &amp; Data Lokal
            </button>
          </div>
        )}

        {activeTab === 'settings' && (
          <div className="space-y-6">
            <CategoryManagerSection
              categories={state.categories}
              onCreateCategory={handleCreateCategory}
              onUpdateCategory={handleUpdateCategory}
              onDeleteCategory={handleDeleteCategory}
            />

            <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-5">
              <div>
                <h1 className="text-xl font-bold text-slate-900">Import &amp; Export Data Keuangan</h1>
                <p className="text-sm text-slate-600 mt-1">
                  Impor catatan lama Anda dari file CSV, Excel (.xlsx), atau PDF langsung di perangkat, atau ekspor laporan untuk arsip pribadi.
                </p>
              </div>

              <div className="bg-emerald-50/70 border border-emerald-200 rounded-xl p-4 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <p className="text-sm font-semibold text-emerald-950">Import Pencatatan Sebelumnya</p>
                    <p className="text-xs text-emerald-800 mt-0.5">
                      Mendukung format .csv, .xlsx / .xls, dan .pdf. Dompet serta kategori baru akan dibuat otomatis jika belum ada.
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <label className="min-h-[44px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold inline-flex items-center justify-center cursor-pointer transition-colors">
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
                        setToast({ message: 'Template CSV berhasil diunduh' });
                      }}
                      className="min-h-[44px] px-4 rounded-xl bg-white border border-emerald-300 text-emerald-900 hover:bg-emerald-50 text-xs sm:text-sm font-semibold transition-colors"
                    >
                      Unduh Template CSV
                    </button>
                  </div>
                </div>
              </div>

              <div className="space-y-2.5">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Export Laporan Offline
                </p>
                <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                  <button
                    type="button"
                    onClick={() => {
                      exportTransactionsCsv(state.transactions, state.wallets, state.categories);
                      setToast({ message: 'File CSV transaksi berhasil diunduh' });
                    }}
                    className="min-h-[44px] px-4 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-800 text-sm font-semibold transition-colors"
                  >
                    Export CSV
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      exportTransactionsXlsx(state.transactions, state.wallets, state.categories);
                      setToast({ message: 'File Excel (.xlsx) berhasil diunduh' });
                    }}
                    className="min-h-[44px] px-4 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-800 text-sm font-semibold transition-colors"
                  >
                    Export Excel (.xlsx)
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      exportTransactionsPdf(state.transactions, state.wallets, state.categories, summary);
                      setToast({ message: 'Laporan PDF berhasil diunduh' });
                    }}
                    className="min-h-[44px] px-4 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-800 text-sm font-semibold transition-colors"
                  >
                    Export PDF
                  </button>
                </div>
              </div>
            </section>

            <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-4">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Data Contoh &amp; Privasi Lokal</h2>
                <p className="text-sm text-slate-600 mt-1">
                  Muat data contoh untuk mencoba fitur, atau reset seluruh data lokal dengan konfirmasi ganda.
                </p>
              </div>
              <div className="flex flex-wrap gap-3">
                <button
                  type="button"
                  onClick={() => {
                    setState(createSampleState(state.preferences.cycleStartDay, state.preferences.appLockEnabled));
                    setToast({ message: 'Data contoh berhasil dimuat' });
                  }}
                  className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
                >
                  Muat Data Contoh
                </button>
                <button
                  type="button"
                  onClick={() => setResetConfirmStep(1)}
                  className="min-h-[44px] px-4 rounded-xl bg-white border border-rose-200 text-rose-700 text-sm font-semibold hover:bg-rose-50"
                >
                  Reset Total Data
                </button>
              </div>
            </section>

            <ArchitectureView />
          </div>
        )}
      </main>

      {/* Mobile Bottom Tab Bar 5 Slot dengan Shortcut + di Tengah */}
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
            activeTab === 'plans' || activeTab === 'settings' ? 'text-emerald-700 font-semibold' : 'text-slate-500'
          }`}
        >
          <TrackChangesIcon />
          <span className="mt-0.5">Rencana</span>
        </button>
      </nav>

      {/* Pop-up Filter Waktu */}
      {showDateFilterPopup && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="animate-saku-sheet bg-white rounded-2xl max-w-sm w-full p-5 space-y-3">
            <h3 className="text-base font-bold text-slate-900">Filter Waktu Transaksi</h3>
            <div className="space-y-2">
              {(
                [
                  ['LAST_1_DAY', '1 Hari Lalu (Hari Ini)'],
                  ['LAST_1_WEEK', '1 Minggu Lalu'],
                  ['LAST_1_MONTH', '1 Bulan Lalu (Default)'],
                  ['CUSTOM', 'Custom Tanggal'],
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
              {pendingImport.entries.slice(0, 6).map((item, idx) => (
                <div key={idx} className="py-2.5 flex items-center justify-between gap-3">
                  <div className="min-w-0">
                    <p className="text-sm font-semibold text-slate-900 truncate">
                      {item.merchantName || item.categoryName || TYPE_LABELS[item.type]}
                    </p>
                    <p className="text-xs text-slate-500 truncate">
                      {formatDateId(item.occurredAt)} · {TYPE_LABELS[item.type]} · {item.sourceWalletName}
                      {item.categoryName ? ` · ${item.categoryName}` : ''}
                    </p>
                  </div>
                  <span
                    className={`text-sm font-semibold font-mono-num shrink-0 ${
                      item.type === 'INCOME'
                        ? 'text-emerald-700'
                        : item.type === 'EXPENSE'
                        ? 'text-rose-700'
                        : 'text-slate-900'
                    }`}
                  >
                    {formatRupiah(
                      item.type === 'EXPENSE' ? -item.amountIdr : item.amountIdr,
                      item.type === 'INCOME'
                    )}
                  </span>
                </div>
              ))}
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
        </div>
      )}

      {modalConfig.open && (
        <QuickTransactionModal
          wallets={state.wallets}
          categories={state.categories}
          defaultWalletId={state.preferences.defaultWalletId}
          initialTransaction={modalConfig.editingTx}
          initialType={modalConfig.initialType}
          initialCategoryId={modalConfig.initialCategoryId}
          initialDestWalletId={modalConfig.initialDestWalletId}
          openScanOnStart={modalConfig.openScan}
          onClose={() => setModalConfig({ open: false, editingTx: null, initialType: 'EXPENSE', openScan: false })}
          onCreateCategory={handleCreateCategory}
          onUpdateCategory={handleUpdateCategory}
          onDeleteCategory={handleDeleteCategory}
          onSave={handleSaveTransaction}
        />
      )}

      {showAddWallet && (
        <AddWalletModal
          onClose={() => setShowAddWallet(false)}
          onSave={(wallet) => {
            setState((prev) => ({
              ...prev,
              wallets: [...prev.wallets, { ...wallet, id: prev.nextId }],
              nextId: prev.nextId + 1,
            }));
            setShowAddWallet(false);
            setToast({ message: 'Dompet baru ditambahkan' });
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
              {resetConfirmStep === 1 ? 'Reset Total Data?' : 'Konfirmasi Akhir Reset'}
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
                    setToast({ message: 'Semua data telah direset' });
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
  onEdit: () => void;
  onDelete: () => void;
  onConfirmDraft?: () => void;
}> = ({ tx, wallets, categories, hideBalance, onEdit, onDelete, onConfirmDraft }) => {
  const source = wallets.find((w) => w.id === tx.sourceWalletId);
  const dest = tx.destinationWalletId ? wallets.find((w) => w.id === tx.destinationWalletId) : undefined;
  const cat = tx.categoryId ? categories.find((c) => c.id === tx.categoryId) : undefined;
  const subCat = tx.subCategoryId ? categories.find((c) => c.id === tx.subCategoryId) : undefined;
  const displayCat = subCat ?? cat;

  const title =
    tx.merchantName ||
    displayCat?.name ||
    (tx.type === 'TRANSFER'
      ? `Transfer ${source?.name ?? ''} ke ${dest?.name ?? ''}`
      : TYPE_LABELS[tx.type]);

  const signed =
    tx.type === 'INCOME' || tx.type === 'DEBT_BORROW' || tx.type === 'RECEIVABLE_COLLECT'
      ? tx.amountIdr
      : tx.type === 'EXPENSE' || tx.type === 'DEBT_REPAY' || tx.type === 'RECEIVABLE_LEND'
      ? -(tx.amountIdr + tx.interestOrFeeIdr)
      : tx.amountIdr;

  const amountColor =
    tx.type === 'INCOME'
      ? 'text-emerald-700'
      : tx.type === 'EXPENSE' || tx.type === 'DEBT_REPAY'
      ? 'text-rose-700'
      : 'text-slate-900';

  const iconBg = displayCat ? `${displayCat.colorHex}18` : tx.type === 'TRANSFER' ? '#0284C718' : '#64748B18';
  const iconColor = displayCat?.colorHex ?? (tx.type === 'TRANSFER' ? '#0284C7' : '#64748B');

  return (
    <div className="py-3 flex items-center justify-between gap-3">
      <button
        type="button"
        onClick={onEdit}
        className="flex items-center gap-3 min-w-0 flex-1 text-left hover:opacity-85 transition-opacity"
      >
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
          {tx.note && (
            <p className="text-xs text-slate-600 mt-0.5 truncate">{tx.note}</p>
          )}
        </div>
      </button>

      <div className="flex items-center gap-1.5 shrink-0">
        {onConfirmDraft && (
          <button
            type="button"
            onClick={onConfirmDraft}
            className="min-h-[36px] px-3 rounded-lg bg-emerald-700 text-white text-xs font-semibold flex items-center gap-1"
          >
            <CheckIcon />
            <span>Konfirmasi</span>
          </button>
        )}
        <span className={`text-sm font-semibold font-mono-num ${amountColor}`}>
          {hideBalance
            ? 'Rp••••••'
            : formatRupiah(signed, tx.type === 'INCOME' || tx.type === 'ADJUSTMENT')}
        </span>
        <button
          type="button"
          onClick={onDelete}
          aria-label="Hapus transaksi"
          className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-lg text-slate-400 hover:text-rose-700 hover:bg-slate-100"
        >
          <DeleteOutlineIcon />
        </button>
      </div>
    </div>
  );
};

const AddWalletModal: React.FC<{
  onClose: () => void;
  onSave: (wallet: Omit<Wallet, 'id'>) => void;
}> = ({ onClose, onSave }) => {
  const [name, setName] = useState('');
  const [type, setType] = useState<WalletType>('EWALLET');
  const [balanceText, setBalanceText] = useState('');
  const [creditLimit, setCreditLimit] = useState('');

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const bal = Number(balanceText.replace(/[^-\d]/g, '') || 0);
          onSave({
            name: name.trim() || 'Dompet Baru',
            type,
            balanceIdr: bal,
            initialBalanceIdr: bal,
            creditLimitIdr: creditLimit ? Number(creditLimit.replace(/\D/g, '')) : undefined,
          });
        }}
        className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-6 space-y-4"
      >
        <h3 className="text-lg font-bold text-slate-900">Tambah Dompet Baru</h3>
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="Nama dompet (contoh: OVO, GoPay, BSI, Uang Cash)"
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
          <span className="font-mono-num font-semibold text-emerald-800">{formatRupiah(delta, true)}</span>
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

        {/* Bagian 1: Tipe Transaksi (termasuk Transfer & Penyesuaian Saldo) */}
        <div className="space-y-2">
          <p className="text-xs font-semibold text-slate-700">Tipe Transaksi (Opsional)</p>
          <div className="grid grid-cols-2 gap-2">
            {(
              [
                ['EXPENSE', 'Pengeluaran', 'bg-rose-50 border-rose-300 text-rose-800'],
                ['INCOME', 'Pemasukan', 'bg-emerald-50 border-emerald-300 text-emerald-800'],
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

        {/* Bagian 2: Kategori & Sub-Kategori Dropdown (untuk Pengeluaran / Pemasukan) */}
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
                      ? 'bg-rose-700 text-white shadow-xs'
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
                      ? 'bg-emerald-700 text-white shadow-xs'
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
