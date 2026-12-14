import React, { useEffect, useMemo, useState } from 'react';
import {
  AccountBalanceWalletIcon,
  AddIcon,
  CheckIcon,
  DeleteOutlineIcon,
  EyeIcon,
  EyeOffIcon,
  HomeIcon,
  InsightsIcon,
  QrCodeScannerIcon,
  ReceiptLongIcon,
  SearchIcon,
  TrackChangesIcon,
  TuneIcon,
} from './components/Icons';
import { ArchitectureView } from './components/ArchitectureView';
import {
  calculateSummary,
  calculateWalletDeltas,
  evaluateMiniCalculator,
  formatDateId,
  formatRupiah,
} from './lib/accounting';
import {
  AppPreferences,
  Category,
  InputSource,
  Transaction,
  TransactionSplit,
  TransactionType,
  Wallet,
  WalletType,
} from './types/finance';

type TabKey = 'home' | 'transactions' | 'wallets' | 'plans' | 'settings';

const STORAGE_KEY = 'sakulokal_stage1_state_v1';

const DEFAULT_CATEGORIES: Category[] = [
  { id: 1, name: 'Makanan & Minuman', kind: 'EXPENSE' },
  { id: 2, name: 'Transportasi', kind: 'EXPENSE' },
  { id: 3, name: 'Belanja Harian', kind: 'EXPENSE' },
  { id: 4, name: 'Tagihan & Utilitas', kind: 'EXPENSE' },
  { id: 5, name: 'Kesehatan', kind: 'EXPENSE' },
  { id: 6, name: 'Hiburan & Hobi', kind: 'EXPENSE' },
  { id: 7, name: 'Biaya Admin & Bunga', kind: 'DEBT_FEE' },
  { id: 8, name: 'Gaji', kind: 'INCOME' },
  { id: 9, name: 'Bonus & Freelance', kind: 'INCOME' },
  { id: 10, name: 'Hasil Investasi', kind: 'INCOME' },
];

interface PersistedState {
  preferences: AppPreferences;
  wallets: Wallet[];
  transactions: Transaction[];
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
        name: 'Dompet Tunai',
        type: 'CASH',
        balanceIdr: 0,
        initialBalanceIdr: 0,
      },
    ],
    transactions: [],
    nextId: 100,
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
      { id: 1, name: 'Dompet Tunai', type: 'CASH', balanceIdr: 650_000, initialBalanceIdr: 650_000 },
      { id: 2, name: 'BCA Tahapan', type: 'BANK', balanceIdr: 14_250_000, initialBalanceIdr: 14_250_000, accountLabel: '•••• 4812' },
      { id: 3, name: 'GoPay', type: 'EWALLET', balanceIdr: 840_000, initialBalanceIdr: 840_000 },
      {
        id: 4,
        name: 'Kartu Kredit Mandiri',
        type: 'CREDIT_CARD',
        balanceIdr: -1_450_000,
        initialBalanceIdr: -1_450_000,
        creditLimitIdr: 15_000_000,
        billingCycleDay: 20,
        dueDay: 5,
      },
      { id: 5, name: 'Reksa Dana Pasar Uang', type: 'INVESTMENT', balanceIdr: 25_000_000, initialBalanceIdr: 25_000_000 },
    ],
    transactions: [
      {
        id: 11,
        type: 'INCOME',
        amountIdr: 12_500_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 2,
        categoryId: 8,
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
        interestOrFeeIdr: 0,
        sourceWalletId: 2,
        destinationWalletId: 3,
        occurredAt: now - 4 * day,
        merchantName: 'Top Up GoPay',
        note: 'Saldo harian makan & transportasi',
        tags: ['topup'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
      {
        id: 13,
        type: 'EXPENSE',
        amountIdr: 245_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 3,
        occurredAt: now - 2 * day,
        merchantName: 'Alfamart Kemang',
        note: 'Belanja rumah tangga & camilan (Split 2 kategori)',
        tags: ['harian', 'struk'],
        receiptCode: 'ALF-20261212-8841',
        inputSource: 'BARCODE',
        isDraft: false,
        splits: [
          { id: 1, categoryId: 3, amountIdr: 185_000, note: 'Kebutuhan dapur' },
          { id: 2, categoryId: 1, amountIdr: 60_000, note: 'Snack & minuman' },
        ],
      },
      {
        id: 14,
        type: 'EXPENSE',
        amountIdr: 68_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 1,
        categoryId: 1,
        occurredAt: now - day,
        merchantName: 'Warteg Bahari',
        note: 'Makan siang',
        tags: ['makan'],
        inputSource: 'MANUAL',
        isDraft: false,
        splits: [],
      },
      {
        id: 15,
        type: 'EXPENSE',
        amountIdr: 450_000,
        interestOrFeeIdr: 0,
        sourceWalletId: 4,
        categoryId: 4,
        occurredAt: now - 3_600_000 * 4,
        merchantName: 'Biznet Home',
        note: 'Menunggu konfirmasi antrean draft',
        tags: ['internet'],
        inputSource: 'NOTIFICATION',
        isDraft: true,
        splits: [],
      },
    ],
    nextId: 100,
  };
}

const WALLET_GROUP_LABELS: Record<WalletType, string> = {
  CASH: 'Uang Tunai',
  BANK: 'Rekening Bank',
  EWALLET: 'E-Wallet',
  CREDIT_CARD: 'Kartu Kredit',
  SAVINGS_DEPOSIT: 'Tabungan & Deposito',
  INVESTMENT: 'Aset Investasi Manual',
};

const TYPE_LABELS: Record<TransactionType, string> = {
  EXPENSE: 'Pengeluaran',
  INCOME: 'Pemasukan',
  TRANSFER: 'Transfer',
  DEBT_BORROW: 'Pinjam Utang',
  DEBT_REPAY: 'Bayar Cicilan Utang',
  RECEIVABLE_LEND: 'Beri Piutang',
  RECEIVABLE_COLLECT: 'Terima Pelunasan',
  ADJUSTMENT: 'Penyesuaian Saldo',
};

export default function App() {
  const [state, setState] = useState<PersistedState>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved) return JSON.parse(saved) as PersistedState;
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
      transactions: [],
      nextId: 100,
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
  const [showQuickAdd, setShowQuickAdd] = useState(false);
  const [showAddWallet, setShowAddWallet] = useState(false);
  const [reconcileTarget, setReconcileTarget] = useState<Wallet | null>(null);
  const [resetConfirmStep, setResetConfirmStep] = useState<0 | 1 | 2>(0);

  // Pencarian & filter gabungan transaksi
  const [searchQuery, setSearchQuery] = useState('');
  const [filterType, setFilterType] = useState<TransactionType | 'ALL'>('ALL');
  const [filterWalletId, setFilterWalletId] = useState<number | 'ALL'>('ALL');
  const [filterSource, setFilterSource] = useState<InputSource | 'ALL'>('ALL');

  // Snackbar & Undo 10 detik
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
    return base.filter((tx) => {
      if (filterType !== 'ALL' && tx.type !== filterType) return false;
      if (
        filterWalletId !== 'ALL' &&
        tx.sourceWalletId !== filterWalletId &&
        tx.destinationWalletId !== filterWalletId
      ) {
        return false;
      }
      if (filterSource !== 'ALL' && tx.inputSource !== filterSource) return false;
      if (!q) return true;
      const sourceName = state.wallets.find((w) => w.id === tx.sourceWalletId)?.name.toLowerCase() ?? '';
      const catName = DEFAULT_CATEGORIES.find((c) => c.id === tx.categoryId)?.name.toLowerCase() ?? '';
      return (
        tx.merchantName.toLowerCase().includes(q) ||
        tx.note.toLowerCase().includes(q) ||
        (tx.receiptCode?.toLowerCase().includes(q) ?? false) ||
        sourceName.includes(q) ||
        catName.includes(q) ||
        tx.tags.some((tag) => tag.toLowerCase().includes(q))
      );
    });
  }, [txSubTab, postedTransactions, draftTransactions, searchQuery, filterType, filterWalletId, filterSource, state.wallets]);

  const maskRupiah = (amount: number, showPlus = false) =>
    state.preferences.hideBalances ? 'Rp••••••' : formatRupiah(amount, showPlus);

  const applyWalletDeltas = (wallets: Wallet[], deltas: Array<{ walletId: number; deltaIdr: number }>, sign = 1) =>
    wallets.map((w) => {
      const match = deltas.filter((d) => d.walletId === w.id).reduce((acc, d) => acc + d.deltaIdr * sign, 0);
      return match === 0 ? w : { ...w, balanceIdr: w.balanceIdr + match };
    });

  const handleSaveTransaction = (draftTx: Omit<Transaction, 'id'>) => {
    setState((prev) => {
      const duplicateReceipt =
        draftTx.receiptCode &&
        prev.transactions.some(
          (t) => !t.deletedAt && t.receiptCode?.toLowerCase() === draftTx.receiptCode?.toLowerCase()
        );

      const newTx: Transaction = {
        ...draftTx,
        id: prev.nextId,
        isDraft: Boolean(draftTx.isDraft || duplicateReceipt),
      };

      const nextWallets = applyWalletDeltas(prev.wallets, calculateWalletDeltas(newTx), 1);
      setToast({
        message: duplicateReceipt
          ? 'Kode struk terdeteksi duplikat — masuk Antrean Draft'
          : 'Transaksi tersimpan atomik',
      });
      return {
        ...prev,
        wallets: nextWallets,
        transactions: [newTx, ...prev.transactions],
        nextId: prev.nextId + 1,
      };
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
        transactions: prev.transactions.map((t) =>
          t.id === txId ? { ...t, deletedAt: Date.now() } : t
        ),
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
              Seluruh catatan keuangan tersimpan lokal dengan tipe bilangan bulat Rupiah (tanpa galat desimal).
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
                ['settings', 'Insight'],
              ] as Array<[TabKey, string]>
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setActiveTab(key)}
                className={`whitespace-nowrap shrink-0 py-1 border-b-2 transition-colors ${
                  activeTab === key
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
            onClick={() => setShowQuickAdd(true)}
            className="min-h-[40px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5 whitespace-nowrap shrink-0 transition-colors"
          >
            <AddIcon />
            <span>Catat Cepat</span>
          </button>
        </div>
      </header>

      <main className="max-w-6xl mx-auto px-4 sm:px-6 py-6 space-y-6">
        {activeTab === 'home' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
            <div className="lg:col-span-7 space-y-6">
              {/* Kartu Kekayaan Bersih & Arus Kas */}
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

                <div className="grid grid-cols-2 sm:grid-cols-3 gap-4 pt-4 border-t border-emerald-800/80">
                  <div>
                    <p className="text-xs text-emerald-200">Pemasukan Siklus</p>
                    <p className="text-base sm:text-lg font-semibold font-mono-num mt-0.5">
                      {maskRupiah(summary.totalIncome, true)}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-emerald-200">Pengeluaran Siklus</p>
                    <p className="text-base sm:text-lg font-semibold font-mono-num mt-0.5">
                      {maskRupiah(-summary.totalExpense)}
                    </p>
                  </div>
                  <div className="col-span-2 sm:col-span-1">
                    <p className="text-xs text-emerald-200">Arus Kas Bersih</p>
                    <p className="text-base sm:text-lg font-semibold font-mono-num mt-0.5">
                      {maskRupiah(summary.netCashflow, summary.netCashflow > 0)}
                    </p>
                  </div>
                </div>
              </section>

              {/* Aksi Cepat */}
              <div className="grid grid-cols-2 gap-3">
                <button
                  type="button"
                  onClick={() => setShowQuickAdd(true)}
                  className="min-h-[52px] px-4 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-slate-900 text-sm font-semibold flex items-center justify-center gap-2 transition-colors"
                >
                  <AddIcon />
                  <span>Transaksi & Split</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    setToast({
                      message: 'Pemindai CameraX Barcode + QRIS + OCR offline dijadwalkan pada Tahap 2',
                    })
                  }
                  className="min-h-[52px] px-4 rounded-xl bg-white border border-slate-200 hover:bg-slate-50 text-slate-900 text-sm font-semibold flex items-center justify-center gap-2 transition-colors"
                >
                  <QrCodeScannerIcon />
                  <span>Scan Barcode Struk</span>
                </button>
              </div>

              {draftTransactions.length > 0 && (
                <div className="bg-white border border-slate-200 rounded-2xl p-4 flex items-center justify-between gap-4">
                  <div>
                    <p className="text-sm font-semibold text-slate-900">
                      {draftTransactions.length} Transaksi di Antrean Draft
                    </p>
                    <p className="text-xs text-slate-500 mt-0.5">
                      Menunggu konfirmasi agar saldo dompet diperbarui
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setTxSubTab('drafts');
                      setActiveTab('transactions');
                    }}
                    className="min-h-[44px] px-4 rounded-xl bg-emerald-50 text-emerald-800 text-xs font-semibold hover:bg-emerald-100 whitespace-nowrap"
                  >
                    Tinjau Draft
                  </button>
                </div>
              )}

              {/* Transaksi Terbaru */}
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
                    Belum ada transaksi tercatat. Ketuk Catat Cepat untuk memulai.
                  </p>
                ) : (
                  <div className="divide-y divide-slate-100">
                    {postedTransactions.slice(0, 6).map((tx) => (
                      <TransactionItemRow
                        key={tx.id}
                        tx={tx}
                        wallets={state.wallets}
                        hideBalance={state.preferences.hideBalances}
                        onDelete={() => handleSoftDelete(tx.id)}
                      />
                    ))}
                  </div>
                )}
              </section>
            </div>

            {/* Kolom kanan desktop: ringkasan dompet */}
            <aside className="lg:col-span-5 space-y-4">
              <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <h2 className="text-base font-semibold text-slate-900">Dompet Aktif</h2>
                  <button
                    type="button"
                    onClick={() => setActiveTab('wallets')}
                    className="text-xs font-semibold text-emerald-700 hover:underline min-h-[40px] px-2"
                  >
                    Kelola & Rekonsiliasi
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

        {activeTab === 'transactions' && (
          <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-center gap-1 p-1 bg-slate-100 rounded-lg">
                <button
                  type="button"
                  onClick={() => setTxSubTab('history')}
                  className={`min-h-[40px] px-4 text-xs font-semibold rounded-md transition-colors ${
                    txSubTab === 'history' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
                  }`}
                >
                  Riwayat ({postedTransactions.length})
                </button>
                <button
                  type="button"
                  onClick={() => setTxSubTab('drafts')}
                  className={`min-h-[40px] px-4 text-xs font-semibold rounded-md transition-colors ${
                    txSubTab === 'drafts' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
                  }`}
                >
                  Antrean Draft ({draftTransactions.length})
                </button>
              </div>
              <button
                type="button"
                onClick={() => setShowQuickAdd(true)}
                className="min-h-[44px] px-4 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
              >
                Tambah Transaksi
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
              <div className="sm:col-span-2 relative">
                <span className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400">
                  <SearchIcon />
                </span>
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Cari merchant, catatan, tag, atau kode struk..."
                  className="w-full min-h-[44px] pl-10 pr-3 rounded-xl border border-slate-200 text-sm focus:outline-none focus:border-emerald-700"
                />
              </div>
              <select
                value={filterType}
                onChange={(e) => setFilterType(e.target.value as TransactionType | 'ALL')}
                className="min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              >
                <option value="ALL">Semua Jenis</option>
                <option value="EXPENSE">Pengeluaran</option>
                <option value="INCOME">Pemasukan</option>
                <option value="TRANSFER">Transfer</option>
                <option value="DEBT_REPAY">Bayar Cicilan Utang</option>
                <option value="ADJUSTMENT">Penyesuaian Saldo</option>
              </select>
              <select
                value={filterWalletId}
                onChange={(e) =>
                  setFilterWalletId(e.target.value === 'ALL' ? 'ALL' : Number(e.target.value))
                }
                className="min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              >
                <option value="ALL">Semua Dompet</option>
                {state.wallets.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex flex-wrap gap-2">
              {(['ALL', 'MANUAL', 'BARCODE', 'OCR', 'NOTIFICATION'] as const).map((src) => (
                <button
                  key={src}
                  type="button"
                  onClick={() => setFilterSource(src)}
                  className={`min-h-[36px] px-3 rounded-lg text-xs font-medium border transition-colors ${
                    filterSource === src
                      ? 'bg-slate-900 text-white border-slate-900'
                      : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  {src === 'ALL' ? 'Semua Sumber' : src}
                </button>
              ))}
            </div>

            {filteredTransactions.length === 0 ? (
              <p className="text-sm text-slate-500 py-8 text-center">
                Tidak ada transaksi yang sesuai filter.
              </p>
            ) : (
              <div className="divide-y divide-slate-100">
                {filteredTransactions.map((tx) => (
                  <div key={tx.id} className="py-1">
                    <TransactionItemRow
                      tx={tx}
                      wallets={state.wallets}
                      hideBalance={state.preferences.hideBalances}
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
                <h1 className="text-xl font-bold text-slate-900">Dompet & Aset</h1>
                <p className="text-sm text-slate-500">
                  Transfer antardompet bersifat netral dan tidak memengaruhi laporan arus kas.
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
                  onClick={() => setShowQuickAdd(true)}
                  className="min-h-[44px] px-4 rounded-xl bg-white border border-slate-200 text-slate-800 text-sm font-semibold"
                >
                  Transfer Cepat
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
                    {wallet.creditLimitIdr && (
                      <p className="text-xs text-slate-500">
                        Limit {formatRupiah(wallet.creditLimitIdr)} · Jatuh tempo tgl {wallet.dueDay ?? 5}
                      </p>
                    )}
                  </div>
                  <button
                    type="button"
                    onClick={() => setReconcileTarget(wallet)}
                    className="min-h-[44px] px-3 rounded-xl border border-slate-200 hover:bg-slate-50 text-xs font-semibold text-slate-700 flex items-center gap-1.5"
                  >
                    <TuneIcon />
                    <span>Rekonsiliasi</span>
                  </button>
                </div>
              ))}
            </div>
          </div>
        )}

        {activeTab === 'plans' && (
          <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-3">
            <h1 className="text-xl font-bold text-slate-900">Rencana Keuangan</h1>
            <p className="text-sm text-slate-600 leading-relaxed max-w-2xl">
              Anggaran kategori & alokasi persentase 100%, tagihan berulang (WorkManager), target tabungan, serta buku utang/piutang akan diaktifkan penuh pada Tahap 3. Skema 14 tabel Room dan aturan akuntansi pokok vs bunga sudah terpasang pada Tahap 1.
            </p>
          </section>
        )}

        {activeTab === 'settings' && (
          <div className="space-y-6">
            <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-4">
              <div>
                <h1 className="text-xl font-bold text-slate-900">Pengaturan & Data Lokal</h1>
                <p className="text-sm text-slate-600 mt-1">
                  Muat data contoh opsional untuk menguji fitur, atau hapus seluruh data lokal dengan konfirmasi ganda.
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

      {/* Bottom Tab Bar Mobile (Thumb Zone, <=15% tinggi layar) */}
      <nav className="md:hidden fixed bottom-0 left-0 right-0 z-40 bg-white/95 backdrop-blur-md border-t border-slate-200 grid grid-cols-5 h-16">
        {(
          [
            ['home', 'Beranda', <HomeIcon key="h" />],
            ['transactions', 'Transaksi', <ReceiptLongIcon key="t" />],
            ['wallets', 'Dompet', <AccountBalanceWalletIcon key="w" />],
            ['plans', 'Rencana', <TrackChangesIcon key="p" />],
            ['settings', 'Insight', <InsightsIcon key="s" />],
          ] as Array<[TabKey, string, React.ReactNode]>
        ).map(([key, label, icon]) => (
          <button
            key={key}
            type="button"
            onClick={() => setActiveTab(key)}
            className={`flex flex-col items-center justify-center min-h-[44px] text-[11px] font-medium ${
              activeTab === key ? 'text-emerald-700 font-semibold' : 'text-slate-500'
            }`}
          >
            {icon}
            <span className="mt-0.5">{label}</span>
          </button>
        ))}
      </nav>

      {/* Snackbar + Undo 10 detik */}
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

      {showQuickAdd && (
        <QuickTransactionModal
          wallets={state.wallets}
          defaultWalletId={state.preferences.defaultWalletId}
          onClose={() => setShowQuickAdd(false)}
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
  hideBalance: boolean;
  onDelete: () => void;
  onConfirmDraft?: () => void;
}> = ({ tx, wallets, hideBalance, onDelete, onConfirmDraft }) => {
  const source = wallets.find((w) => w.id === tx.sourceWalletId);
  const dest = tx.destinationWalletId ? wallets.find((w) => w.id === tx.destinationWalletId) : undefined;
  const cat = tx.categoryId ? DEFAULT_CATEGORIES.find((c) => c.id === tx.categoryId) : undefined;

  const title =
    tx.merchantName ||
    cat?.name ||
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

  return (
    <div className="py-3 flex items-center justify-between gap-3">
      <div className="min-w-0">
        <p className="text-sm font-semibold text-slate-900 truncate">{title}</p>
        <p className="text-xs text-slate-500 mt-0.5 truncate">
          {formatDateId(tx.occurredAt)} · {source?.name ?? 'Dompet'}
          {tx.splits.length > 0 ? ` · ${tx.splits.length} split` : cat ? ` · ${cat.name}` : ''}
          {tx.receiptCode ? ` · ${tx.receiptCode}` : ''}
          {tx.tags.length > 0 ? ` · ${tx.tags.map((t) => `#${t}`).join(' ')}` : ''}
        </p>
      </div>
      <div className="flex items-center gap-2 shrink-0">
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
          className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-lg text-slate-400 hover:text-rose-700 hover:bg-slate-100"
        >
          <DeleteOutlineIcon />
        </button>
      </div>
    </div>
  );
};

const QuickTransactionModal: React.FC<{
  wallets: Wallet[];
  defaultWalletId: number | null;
  onClose: () => void;
  onSave: (tx: Omit<Transaction, 'id'>) => void;
}> = ({ wallets, defaultWalletId, onClose, onSave }) => {
  const [type, setType] = useState<TransactionType>('EXPENSE');
  const [expr, setExpr] = useState('');
  const [feeExpr, setFeeExpr] = useState('0');
  const [sourceWalletId, setSourceWalletId] = useState(defaultWalletId ?? wallets[0]?.id ?? 1);
  const [destWalletId, setDestWalletId] = useState(
    wallets.find((w) => w.id !== (defaultWalletId ?? wallets[0]?.id))?.id ?? wallets[0]?.id ?? 1
  );
  const [categoryId, setCategoryId] = useState(1);
  const [merchantName, setMerchantName] = useState('');
  const [note, setNote] = useState('');
  const [tagsText, setTagsText] = useState('');
  const [receiptCode, setReceiptCode] = useState('');
  const [useSplit, setUseSplit] = useState(false);
  const [splits, setSplits] = useState<Array<{ categoryId: number; amount: string; note: string }>>([
    { categoryId: 1, amount: '', note: '' },
    { categoryId: 3, amount: '', note: '' },
  ]);
  const [error, setError] = useState<string | null>(null);

  const evalResult = useMemo(() => evaluateMiniCalculator(expr), [expr]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!evalResult.ok || evalResult.value <= 0) {
      setError(evalResult.ok ? 'Nominal harus lebih dari Rp0' : evalResult.error);
      return;
    }
    if (type === 'TRANSFER' && sourceWalletId === destWalletId) {
      setError('Dompet sumber dan tujuan tidak boleh sama');
      return;
    }

    let parsedSplits: TransactionSplit[] = [];
    if (useSplit && type === 'EXPENSE') {
      parsedSplits = splits.map((s, idx) => ({
        id: idx + 1,
        categoryId: s.categoryId,
        amountIdr: Number(s.amount.replace(/\D/g, '') || 0),
        note: s.note,
      }));
      const sum = parsedSplits.reduce((acc, s) => acc + s.amountIdr, 0);
      if (sum !== evalResult.value || parsedSplits.some((s) => s.amountIdr <= 0)) {
        setError(`Total pecahan split (${formatRupiah(sum)}) harus sama persis dengan ${formatRupiah(evalResult.value)}`);
        return;
      }
    }

    onSave({
      type,
      amountIdr: evalResult.value,
      interestOrFeeIdr: type === 'DEBT_REPAY' ? Number(feeExpr.replace(/\D/g, '') || 0) : 0,
      sourceWalletId,
      destinationWalletId: type === 'TRANSFER' ? destWalletId : undefined,
      categoryId: !useSplit && type !== 'TRANSFER' ? categoryId : undefined,
      occurredAt: Date.now(),
      merchantName: merchantName.trim(),
      note: note.trim(),
      tags: tagsText
        .split(',')
        .map((t) => t.trim())
        .filter(Boolean),
      receiptCode: receiptCode.trim() || undefined,
      inputSource: 'MANUAL',
      isDraft: false,
      splits: parsedSplits,
    });
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4">
      <form
        onSubmit={handleSubmit}
        className="bg-white w-full sm:max-w-lg rounded-t-3xl sm:rounded-2xl p-6 max-h-[90vh] overflow-y-auto space-y-4"
      >
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-slate-900">Catat Transaksi Cepat</h2>
          <button type="button" onClick={onClose} className="min-h-[40px] px-3 text-sm text-slate-500">
            Tutup
          </button>
        </div>

        <div className="grid grid-cols-4 gap-1.5 bg-slate-100 p-1 rounded-xl">
          {(
            [
              ['EXPENSE', 'Keluar'],
              ['INCOME', 'Masuk'],
              ['TRANSFER', 'Transfer'],
              ['DEBT_REPAY', 'Cicilan'],
            ] as Array<[TransactionType, string]>
          ).map(([t, label]) => (
            <button
              key={t}
              type="button"
              onClick={() => {
                setType(t);
                if (t !== 'EXPENSE') setUseSplit(false);
                if (t === 'INCOME') setCategoryId(8);
                if (t === 'EXPENSE') setCategoryId(1);
              }}
              className={`min-h-[40px] rounded-lg text-xs font-semibold transition-colors ${
                type === t ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div>
          <label className="text-xs font-medium text-slate-600 block mb-1">
            Nominal atau Rumus Kalkulator Mini (contoh: 25000*2+5000)
          </label>
          <input
            type="text"
            value={expr}
            onChange={(e) => {
              setExpr(e.target.value);
              setError(null);
            }}
            placeholder="0"
            className="w-full min-h-[48px] px-3.5 rounded-xl border border-slate-200 font-mono-num text-lg font-bold focus:outline-none focus:border-emerald-700"
          />
          <div className="flex items-center justify-between mt-1.5">
            <span className="text-xs text-slate-500 font-mono-num">
              {evalResult.ok ? `Hasil: ${formatRupiah(evalResult.value)}` : 'Masukkan angka / ekspresi'}
            </span>
            <div className="flex gap-1">
              {['+', '-', '*', '/', '000'].map((op) => (
                <button
                  key={op}
                  type="button"
                  onClick={() => setExpr((prev) => prev + op)}
                  className="px-2.5 py-1 rounded-lg border border-slate-200 text-xs font-mono-num hover:bg-slate-50"
                >
                  {op}
                </button>
              ))}
            </div>
          </div>
        </div>

        {type === 'DEBT_REPAY' && (
          <div>
            <label className="text-xs font-medium text-slate-600 block mb-1">
              Porsi Bunga / Biaya Admin (Rp) — hanya bagian ini dicatat sebagai pengeluaran
            </label>
            <input
              type="text"
              value={feeExpr}
              onChange={(e) => setFeeExpr(e.target.value.replace(/\D/g, ''))}
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 font-mono-num text-sm"
            />
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="text-xs font-medium text-slate-600 block mb-1">Dompet Sumber</label>
            <select
              value={sourceWalletId}
              onChange={(e) => setSourceWalletId(Number(e.target.value))}
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
            >
              {wallets.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>
          </div>
          {type === 'TRANSFER' ? (
            <div>
              <label className="text-xs font-medium text-slate-600 block mb-1">Dompet Tujuan</label>
              <select
                value={destWalletId}
                onChange={(e) => setDestWalletId(Number(e.target.value))}
                className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              >
                {wallets
                  .filter((w) => w.id !== sourceWalletId)
                  .map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.name}
                    </option>
                  ))}
              </select>
            </div>
          ) : (
            !useSplit && (
              <div>
                <label className="text-xs font-medium text-slate-600 block mb-1">Kategori</label>
                <select
                  value={categoryId}
                  onChange={(e) => setCategoryId(Number(e.target.value))}
                  className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
                >
                  {DEFAULT_CATEGORIES.filter((c) =>
                    type === 'INCOME' ? c.kind === 'INCOME' : c.kind === 'EXPENSE'
                  ).map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
            )
          )}
        </div>

        {type === 'EXPENSE' && (
          <div className="border border-slate-200 rounded-xl p-3 space-y-2.5">
            <label className="flex items-center justify-between text-xs font-semibold text-slate-800 cursor-pointer">
              <span>Pecah ke Beberapa Kategori (Split Transaksi)</span>
              <input
                type="checkbox"
                checked={useSplit}
                onChange={(e) => setUseSplit(e.target.checked)}
                className="h-4 w-4 accent-emerald-700"
              />
            </label>
            {useSplit && (
              <div className="space-y-2">
                {splits.map((sp, idx) => (
                  <div key={idx} className="grid grid-cols-12 gap-2">
                    <select
                      value={sp.categoryId}
                      onChange={(e) => {
                        const next = [...splits];
                        next[idx] = { ...sp, categoryId: Number(e.target.value) };
                        setSplits(next);
                      }}
                      className="col-span-6 min-h-[40px] px-2 rounded-lg border border-slate-200 text-xs bg-white"
                    >
                      {DEFAULT_CATEGORIES.filter((c) => c.kind === 'EXPENSE').map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.name}
                        </option>
                      ))}
                    </select>
                    <input
                      type="text"
                      placeholder="Nominal Rp"
                      value={sp.amount}
                      onChange={(e) => {
                        const next = [...splits];
                        next[idx] = { ...sp, amount: e.target.value.replace(/\D/g, '') };
                        setSplits(next);
                      }}
                      className="col-span-6 min-h-[40px] px-2 rounded-lg border border-slate-200 text-xs font-mono-num"
                    />
                  </div>
                ))}
                <button
                  type="button"
                  onClick={() => setSplits([...splits, { categoryId: 1, amount: '', note: '' }])}
                  className="text-xs font-semibold text-emerald-700"
                >
                  + Tambah Pecahan
                </button>
              </div>
            )}
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input
            type="text"
            value={merchantName}
            onChange={(e) => setMerchantName(e.target.value)}
            placeholder="Merchant / Judul"
            className="min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
          />
          <input
            type="text"
            value={receiptCode}
            onChange={(e) => setReceiptCode(e.target.value)}
            placeholder="Kode Struk / Faktur (opsional)"
            className="min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input
            type="text"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Catatan singkat"
            className="min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
          />
          <input
            type="text"
            value={tagsText}
            onChange={(e) => setTagsText(e.target.value)}
            placeholder="Tag (pisahkan koma)"
            className="min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
          />
        </div>

        {error && <p className="text-xs font-medium text-rose-700">{error}</p>}

        <button
          type="submit"
          className="w-full min-h-[48px] rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-sm font-semibold transition-colors"
        >
          Simpan Transaksi
        </button>
      </form>
    </div>
  );
};

const AddWalletModal: React.FC<{
  onClose: () => void;
  onSave: (wallet: Omit<Wallet, 'id'>) => void;
}> = ({ onClose, onSave }) => {
  const [name, setName] = useState('');
  const [type, setType] = useState<WalletType>('BANK');
  const [balanceText, setBalanceText] = useState('0');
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
        className="bg-white rounded-2xl max-w-md w-full p-6 space-y-4"
      >
        <h3 className="text-lg font-bold text-slate-900">Tambah Dompet Baru</h3>
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="Nama dompet (contoh: Bank Mandiri)"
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
        <input
          type="text"
          value={balanceText}
          onChange={(e) => setBalanceText(e.target.value.replace(/[^-\d]/g, ''))}
          placeholder="Saldo awal (Rp)"
          className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
        />
        {type === 'CREDIT_CARD' && (
          <input
            type="text"
            value={creditLimit}
            onChange={(e) => setCreditLimit(e.target.value.replace(/\D/g, ''))}
            placeholder="Limit kartu kredit (Rp)"
            className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
          />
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
      <div className="bg-white rounded-2xl max-w-md w-full p-6 space-y-4">
        <h3 className="text-lg font-bold text-slate-900">Rekonsiliasi {wallet.name}</h3>
        <p className="text-sm text-slate-600">
          Saldo tercatat saat ini:{' '}
          <span className="font-mono-num font-semibold text-slate-900">{formatRupiah(wallet.balanceIdr)}</span>
        </p>
        <input
          type="text"
          value={actualText}
          onChange={(e) => setActualText(e.target.value.replace(/[^-\d]/g, ''))}
          placeholder="Saldo riil saat ini (Rp)"
          className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
        />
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
