import React, { useMemo, useState } from 'react';
import {
  AddIcon,
  BackspaceIcon,
  CATEGORY_COLOR_PALETTE,
  CATEGORY_ICON_OPTIONS,
  CalendarIcon,
  CategorySvgIcon,
  CheckIcon,
  QrCodeScannerIcon,
  RepeatIcon,
  fileToCustomIconDataUrl,
} from './Icons';
import { CategoryDropdown } from './CategoryDropdown';
import { RupiahInput } from './RupiahInput';
import {
  evaluateMiniCalculator,
  formatDateId,
  formatLiveExpressionDisplay,
  formatRupiah,
  fromDateInputValue,
  toDateInputValue,
} from '../lib/accounting';
import {
  Category,
  CustomIntervalUnit,
  InputSource,
  RecurrenceFrequency,
  RecurringConfigInput,
  Transaction,
  TransactionSplit,
  TransactionType,
  Wallet,
} from '../types/finance';

interface QuickTransactionModalProps {
  wallets: Wallet[];
  categories: Category[];
  defaultWalletId: number | null;
  initialTransaction?: Transaction | null;
  initialType?: TransactionType;
  initialCategoryId?: number;
  initialDestWalletId?: number;
  openScanOnStart?: boolean;
  onClose: () => void;
  onCreateCategory: (cat: Omit<Category, 'id'>) => Category;
  onSave: (tx: Omit<Transaction, 'id'>, existingId?: number, recurring?: RecurringConfigInput) => void;
}

interface PendingScanDraft {
  merchantName: string;
  amountText: string;
  receiptCode: string;
  occurredAt: number;
}

export const QuickTransactionModal: React.FC<QuickTransactionModalProps> = ({
  wallets,
  categories,
  defaultWalletId,
  initialTransaction,
  initialType = 'EXPENSE',
  initialCategoryId,
  initialDestWalletId,
  openScanOnStart = false,
  onClose,
  onCreateCategory,
  onSave,
}) => {
  const isEditing = Boolean(initialTransaction);

  const [type, setType] = useState<TransactionType>(() => {
    if (initialTransaction) {
      if (
        initialTransaction.type === 'EXPENSE' ||
        initialTransaction.type === 'INCOME' ||
        initialTransaction.type === 'TRANSFER'
      ) {
        return initialTransaction.type;
      }
      return 'EXPENSE';
    }
    return initialType;
  });

  const [expr, setExpr] = useState(() => (initialTransaction ? String(initialTransaction.amountIdr) : ''));
  const [transferFeeText, setTransferFeeText] = useState(() =>
    initialTransaction && initialTransaction.interestOrFeeIdr > 0
      ? String(initialTransaction.interestOrFeeIdr)
      : ''
  );

  const [sourceWalletId, setSourceWalletId] = useState(
    initialTransaction?.sourceWalletId ?? defaultWalletId ?? wallets[0]?.id ?? 1
  );
  const [destWalletId, setDestWalletId] = useState(
    initialTransaction?.destinationWalletId ??
      initialDestWalletId ??
      wallets.find((w) => w.id !== (initialTransaction?.sourceWalletId ?? defaultWalletId ?? wallets[0]?.id))?.id ??
      wallets[0]?.id ??
      1
  );

  const parentCategories = useMemo(() => {
    const kind = type === 'INCOME' ? 'INCOME' : 'EXPENSE';
    return categories.filter((c) => !c.parentId && c.kind === kind);
  }, [categories, type]);

  const [categoryId, setCategoryId] = useState<number>(() => {
    if (initialTransaction?.categoryId != null) return initialTransaction.categoryId;
    if (initialCategoryId != null) {
      const target = categories.find((c) => c.id === initialCategoryId);
      if (target) return target.parentId ?? target.id;
    }
    return categories.find((c) => !c.parentId && c.kind === (type === 'INCOME' ? 'INCOME' : 'EXPENSE'))?.id ?? 1;
  });
  const [subCategoryId, setSubCategoryId] = useState<number | undefined>(() => {
    if (initialTransaction?.subCategoryId != null) return initialTransaction.subCategoryId;
    if (initialCategoryId != null) {
      const target = categories.find((c) => c.id === initialCategoryId);
      if (target?.parentId != null) return target.id;
    }
    return undefined;
  });

  const subCategories = useMemo(
    () => categories.filter((c) => c.parentId === categoryId),
    [categories, categoryId]
  );

  const [occurredAt, setOccurredAt] = useState<number>(
    () => initialTransaction?.occurredAt ?? Date.now()
  );

  const [isRecurring, setIsRecurring] = useState(false);
  const [frequency, setFrequency] = useState<RecurrenceFrequency>('MONTHLY');
  const [customIntervalValue, setCustomIntervalValue] = useState('2');
  const [customIntervalUnit, setCustomIntervalUnit] = useState<CustomIntervalUnit>('WEEKS');

  const [merchantName, setMerchantName] = useState(
    initialTransaction?.type === 'TRANSFER' ? initialTransaction.merchantName : ''
  );
  const [note, setNote] = useState(
    initialTransaction
      ? initialTransaction.note || (initialTransaction.type !== 'TRANSFER' ? initialTransaction.merchantName : '')
      : ''
  );
  const [receiptCode, setReceiptCode] = useState(initialTransaction?.receiptCode ?? '');
  const [inputSource, setInputSource] = useState<InputSource>(
    initialTransaction?.inputSource ?? 'MANUAL'
  );

  const [useSplit, setUseSplit] = useState(Boolean(initialTransaction?.splits.length));
  const [splits, setSplits] = useState<Array<{ categoryId: number; amount: string; note: string }>>(() =>
    initialTransaction?.splits.length
      ? initialTransaction.splits.map((s) => ({
          categoryId: s.categoryId,
          amount: String(s.amountIdr),
          note: s.note,
        }))
      : [
          { categoryId: parentCategories[0]?.id ?? 1, amount: '', note: '' },
          { categoryId: parentCategories[1]?.id ?? parentCategories[0]?.id ?? 1, amount: '', note: '' },
        ]
  );

  const [showScanPanel, setShowScanPanel] = useState(openScanOnStart && !isEditing && type === 'EXPENSE');
  const [pendingScan, setPendingScan] = useState<PendingScanDraft | null>(null);

  const [showCategoryModal, setShowCategoryModal] = useState<{ parentId: number | null } | null>(null);
  const [newCatName, setNewCatName] = useState('');
  const [newCatIcon, setNewCatIcon] = useState('category');
  const [newCatIconMode, setNewCatIconMode] = useState<'PRESET' | 'CUSTOM'>('PRESET');
  const [newCatCustomIcon, setNewCatCustomIcon] = useState<string>('');
  const [newCatIconError, setNewCatIconError] = useState<string | null>(null);
  const [newCatColor, setNewCatColor] = useState(CATEGORY_COLOR_PALETTE[0]);

  const [error, setError] = useState<string | null>(null);

  const liveFormattedDisplay = useMemo(() => formatLiveExpressionDisplay(expr), [expr]);
  const evalResult = useMemo(() => evaluateMiniCalculator(expr), [expr]);
  const hasOperator = useMemo(() => /[+\-*/×÷]/.test(expr), [expr]);

  const appendKey = (key: string) => {
    setError(null);
    if (key === 'C') {
      setExpr('');
      return;
    }
    if (key === 'BACK') {
      setExpr((prev) => prev.slice(0, -1));
      return;
    }
    if (key === '=') {
      if (evalResult.ok) setExpr(String(evalResult.value));
      return;
    }
    if (['+', '-', '×', '÷'].includes(key)) {
      const mapped = key === '×' ? '*' : key === '÷' ? '/' : key;
      setExpr((prev) => {
        if (!prev) return prev;
        if (/[+\-*/]$/.test(prev)) return prev.slice(0, -1) + mapped;
        return prev + mapped;
      });
      return;
    }
    if (key === '000') {
      setExpr((prev) => (prev && /\d$/.test(prev) ? `${prev}000` : prev));
      return;
    }
    setExpr((prev) => (prev === '0' ? key : prev + key));
  };

  const handleReceiptFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const digitsMatch = file.name.match(/(\d{4,7})/);
    const cleanMerchant = file.name.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ').trim();
    setPendingScan({
      merchantName: cleanMerchant || 'Struk Pembayaran',
      amountText: digitsMatch ? digitsMatch[1] : '87500',
      receiptCode: `STRUK-${String(Date.now()).slice(-6)}`,
      occurredAt: Date.now(),
    });
  };

  const handleSampleScan = () => {
    setPendingScan({
      merchantName: 'Indomaret Kemang Timur',
      amountText: '94500',
      receiptCode: `IDM-${String(Date.now()).slice(-6)}`,
      occurredAt: Date.now(),
    });
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!evalResult.ok || evalResult.value <= 0) {
      setError(evalResult.ok ? 'Nominal harus lebih dari Rp0' : evalResult.error);
      return;
    }
    if (type === 'TRANSFER' && (sourceWalletId === destWalletId || wallets.length < 2)) {
      setError('Pilih dompet tujuan yang berbeda dari dompet sumber');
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
        setError(
          `Total pecahan split (${formatRupiah(sum)}) harus sama persis dengan ${formatRupiah(evalResult.value)}`
        );
        return;
      }
    }

    const adminFee = type === 'TRANSFER' ? Number(transferFeeText.replace(/\D/g, '') || 0) : 0;

    const recurringConfig: RecurringConfigInput | undefined =
      !isEditing && isRecurring
        ? {
            frequency,
            customIntervalValue: Math.max(1, Number(customIntervalValue || 1)),
            customIntervalUnit,
          }
        : undefined;

    onSave(
      {
        type,
        amountIdr: evalResult.value,
        interestOrFeeIdr: adminFee,
        sourceWalletId,
        destinationWalletId: type === 'TRANSFER' ? destWalletId : undefined,
        categoryId: !useSplit && type !== 'TRANSFER' ? categoryId : undefined,
        subCategoryId: !useSplit && type !== 'TRANSFER' ? subCategoryId : undefined,
        occurredAt,
        merchantName: type === 'TRANSFER' ? merchantName.trim() : '',
        note: note.trim(),
        tags: initialTransaction?.tags ?? [],
        receiptCode: receiptCode.trim() || undefined,
        inputSource,
        isDraft: initialTransaction?.isDraft ?? false,
        splits: parsedSplits,
      },
      initialTransaction?.id,
      recurringConfig
    );
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-end sm:items-center justify-center p-0 sm:p-4">
      <form
        onSubmit={handleSubmit}
        className="animate-saku-sheet bg-white w-full sm:max-w-lg rounded-t-3xl sm:rounded-2xl p-5 sm:p-6 max-h-[92vh] overflow-y-auto space-y-4"
      >
        <div className="flex items-center justify-between gap-4">
          <div>
            <h2 className="text-lg font-bold text-slate-900">
              {isEditing ? 'Ubah Transaksi' : 'Catat Transaksi'}
            </h2>
            <p className="text-xs text-slate-500">Langkah cepat dan mudah untuk pencatatan harian</p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="min-h-[44px] px-3 rounded-xl text-sm font-medium text-slate-600 hover:bg-slate-100"
          >
            Tutup
          </button>
        </div>

        {/* 1. Pilih Tipe Transaksi */}
        <div className="grid grid-cols-3 gap-1.5 bg-slate-100 p-1 rounded-xl">
          {(
            [
              ['EXPENSE', 'Pengeluaran'],
              ['INCOME', 'Pemasukan'],
              ['TRANSFER', 'Transfer'],
            ] as Array<[TransactionType, string]>
          ).map(([t, label]) => (
            <button
              key={t}
              type="button"
              onClick={() => {
                setType(t);
                if (t !== 'EXPENSE') setUseSplit(false);
                const nextKind = t === 'INCOME' ? 'INCOME' : 'EXPENSE';
                const firstCat = categories.find((c) => !c.parentId && c.kind === nextKind);
                if (firstCat) setCategoryId(firstCat.id);
                setSubCategoryId(undefined);
              }}
              className={`min-h-[44px] rounded-lg text-xs sm:text-sm font-semibold whitespace-nowrap transition-colors ${
                type === t ? 'bg-emerald-700 text-white shadow-xs' : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        {/* 2. Scan Struk Pembayaran (khusus Pengeluaran) */}
        {type === 'EXPENSE' && (
          <div className="space-y-2.5">
            <button
              type="button"
              onClick={() => setShowScanPanel((prev) => !prev)}
              className="w-full min-h-[44px] px-4 rounded-xl bg-emerald-50 hover:bg-emerald-100 text-emerald-800 text-sm font-semibold flex items-center justify-center gap-2 transition-colors"
            >
              <QrCodeScannerIcon />
              <span>Scan Struk Pembayaran</span>
            </button>

            {showScanPanel && (
              <div className="border border-slate-200 rounded-xl p-3.5 space-y-3 bg-slate-50">
                <p className="text-xs text-slate-600">
                  Pilih foto struk belanja atau uji contoh scan struk, lalu periksa hasilnya secara manual sebelum disimpan.
                </p>
                <div className="grid grid-cols-2 gap-2">
                  <label className="min-h-[44px] px-3 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-800 flex items-center justify-center cursor-pointer text-center">
                    <span>Pilih Foto Struk</span>
                    <input
                      type="file"
                      accept="image/*"
                      capture="environment"
                      onChange={handleReceiptFileChange}
                      className="hidden"
                    />
                  </label>
                  <button
                    type="button"
                    onClick={handleSampleScan}
                    className="min-h-[44px] px-3 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-800"
                  >
                    Simulasi Scan Struk
                  </button>
                </div>

                {pendingScan && (
                  <div className="bg-white border border-emerald-200 rounded-xl p-3.5 space-y-2.5">
                    <p className="text-xs font-bold text-emerald-800">
                      Periksa Hasil Scan Struk (Pastikan Data Benar)
                    </p>
                    <input
                      type="text"
                      value={pendingScan.merchantName}
                      onChange={(e) =>
                        setPendingScan((prev) => (prev ? { ...prev, merchantName: e.target.value } : prev))
                      }
                      placeholder="Nama toko"
                      className="w-full min-h-[44px] px-3 rounded-lg border border-slate-200 text-sm"
                    />
                    <div className="grid grid-cols-2 gap-2">
                      <RupiahInput
                        value={pendingScan.amountText}
                        onChange={(val) =>
                          setPendingScan((prev) => (prev ? { ...prev, amountText: val } : prev))
                        }
                        ariaLabel="Nominal struk"
                        className="min-h-[44px] px-3 rounded-lg border border-slate-200 text-sm font-mono-num"
                      />
                      <input
                        type="text"
                        value={pendingScan.receiptCode}
                        onChange={(e) =>
                          setPendingScan((prev) => (prev ? { ...prev, receiptCode: e.target.value } : prev))
                        }
                        placeholder="Kode struk"
                        className="min-h-[44px] px-3 rounded-lg border border-slate-200 text-sm font-mono-num"
                      />
                    </div>
                    <div className="flex gap-2 pt-1">
                      <button
                        type="button"
                        onClick={() => setPendingScan(null)}
                        className="flex-1 min-h-[44px] rounded-lg border border-slate-200 text-xs font-medium text-slate-600"
                      >
                        Abaikan
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          const scannedMerchant = pendingScan.merchantName.trim();
                          if (scannedMerchant) {
                            setNote((prev) =>
                              prev.trim() ? `${scannedMerchant} · ${prev.trim()}` : scannedMerchant
                            );
                          }
                          setExpr(pendingScan.amountText);
                          setReceiptCode(pendingScan.receiptCode);
                          setOccurredAt(pendingScan.occurredAt);
                          setInputSource('OCR');
                          setPendingScan(null);
                          setShowScanPanel(false);
                        }}
                        className="flex-1 min-h-[44px] rounded-lg bg-emerald-700 text-white text-xs font-semibold"
                      >
                        Data Benar, Terapkan
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {/* 3. Kalkulator Nominal: Rp langsung tampil di dalam layar utama */}
        <div className="bg-slate-100 rounded-2xl p-3.5 space-y-2.5">
          <div className="bg-white border border-slate-200 rounded-xl px-4 py-3 flex items-center justify-between gap-3">
            <input
              type="text"
              value={expr ? liveFormattedDisplay : ''}
              onChange={(e) => {
                const raw = e.target.value
                  .replace(/rp\.?/gi, '')
                  .replace(/\./g, '')
                  .replace(/×/g, '*')
                  .replace(/÷/g, '/')
                  .replace(/[^\d+\-*/]/g, '');
                setExpr(raw);
                setError(null);
              }}
              placeholder="Rp. 0"
              aria-label="Nominal transaksi"
              className="w-full bg-transparent text-2xl font-bold font-mono-num text-slate-900 focus:outline-none"
            />
            {hasOperator && evalResult.ok && (
              <button
                type="button"
                onClick={() => appendKey('=')}
                className="min-h-[36px] px-3 rounded-lg bg-emerald-50 text-emerald-800 text-xs font-semibold whitespace-nowrap shrink-0"
              >
                = Hitung
              </button>
            )}
          </div>

          <div className="grid grid-cols-4 gap-1.5">
            {['7', '8', '9', '÷', '4', '5', '6', '×', '1', '2', '3', '-', '0', '000', 'BACK', '+'].map(
              (key) => {
                const isOp = ['+', '-', '×', '÷'].includes(key);
                const isBack = key === 'BACK';
                return (
                  <button
                    key={key}
                    type="button"
                    onClick={() => appendKey(key)}
                    aria-label={isBack ? 'Hapus digit' : `Tombol ${key}`}
                    className={`min-h-[44px] rounded-xl font-mono-num text-sm font-semibold flex items-center justify-center transition-colors ${
                      isOp
                        ? 'bg-emerald-100 hover:bg-emerald-200 text-emerald-900'
                        : isBack
                        ? 'bg-rose-100 hover:bg-rose-200 text-rose-800'
                        : 'bg-white hover:bg-slate-50 text-slate-900 border border-slate-200'
                    }`}
                  >
                    {isBack ? <BackspaceIcon /> : key}
                  </button>
                );
              }
            )}
          </div>
          <div className="grid grid-cols-2 gap-1.5">
            <button
              type="button"
              onClick={() => appendKey('C')}
              className="min-h-[40px] rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700"
            >
              Bersihkan (C)
            </button>
            <button
              type="button"
              onClick={() => appendKey('=')}
              disabled={!hasOperator || !evalResult.ok}
              className="min-h-[40px] rounded-xl bg-emerald-700 disabled:bg-slate-300 text-white text-xs font-semibold"
            >
              = Selesai Hitung
            </button>
          </div>
        </div>

        {/* 4. Dompet Sumber & Tujuan + Admin Opsional */}
        <div className="space-y-3">
          <div>
            <label className="text-xs font-semibold text-slate-700 block mb-1.5">
              {type === 'TRANSFER' ? 'Dari Dompet' : 'Pilih Dompet'}
            </label>
            <div className="flex flex-wrap gap-2">
              {wallets.map((w) => (
                <button
                  key={w.id}
                  type="button"
                  onClick={() => {
                    setSourceWalletId(w.id);
                    if (destWalletId === w.id) {
                      const alt = wallets.find((other) => other.id !== w.id);
                      if (alt) setDestWalletId(alt.id);
                    }
                  }}
                  className={`min-h-[44px] px-3.5 rounded-xl border text-xs font-semibold transition-colors ${
                    sourceWalletId === w.id
                      ? 'bg-emerald-700 text-white border-emerald-700'
                      : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  {w.name} ({formatRupiah(w.balanceIdr)})
                </button>
              ))}
            </div>
          </div>

          {type === 'TRANSFER' && (
            <div className="space-y-3 pt-1">
              <div>
                <label className="text-xs font-semibold text-slate-700 block mb-1.5">
                  Ke Dompet Tujuan
                </label>
                {wallets.filter((w) => w.id !== sourceWalletId).length === 0 ? (
                  <p className="text-xs text-rose-700">
                    Tambahkan minimal 2 dompet di tab Dompet untuk melakukan transfer.
                  </p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {wallets
                      .filter((w) => w.id !== sourceWalletId)
                      .map((w) => (
                        <button
                          key={w.id}
                          type="button"
                          onClick={() => setDestWalletId(w.id)}
                          className={`min-h-[44px] px-3.5 rounded-xl border text-xs font-semibold transition-colors ${
                            destWalletId === w.id
                              ? 'bg-emerald-700 text-white border-emerald-700'
                              : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                          }`}
                        >
                          {w.name}
                        </button>
                      ))}
                  </div>
                )}
              </div>

              <div>
                <label className="text-xs font-semibold text-slate-700 block mb-1">
                  Biaya Admin Transfer (opsional)
                </label>
                <RupiahInput
                  value={transferFeeText}
                  onChange={setTransferFeeText}
                  ariaLabel="Biaya admin transfer"
                  className="w-full min-h-[44px] px-3.5 rounded-xl border border-slate-200 text-sm font-mono-num"
                />
              </div>
            </div>
          )}
        </div>

        {/* 5. Pilihan Kategori & Sub-Kategori via Dropdown Rapi (Terpisah Pemasukan vs Pengeluaran) */}
        {type !== 'TRANSFER' && (
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <span className="text-xs font-semibold text-slate-700">Kategori</span>
                <span
                  className={`px-2 py-0.5 rounded-md text-[11px] font-semibold ${
                    type === 'INCOME'
                      ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                      : 'bg-rose-50 text-rose-800 border border-rose-200'
                  }`}
                >
                  {type === 'INCOME' ? 'Pemasukan' : 'Pengeluaran'}
                </span>
              </div>
              {type === 'EXPENSE' && (
                <label className="flex items-center gap-2 text-xs font-medium text-slate-700 cursor-pointer">
                  <span>Split</span>
                  <input
                    type="checkbox"
                    checked={useSplit}
                    onChange={(e) => setUseSplit(e.target.checked)}
                    className="h-4 w-4 accent-emerald-700"
                  />
                </label>
              )}
            </div>

            {!useSplit ? (
              <div className="bg-slate-50 border border-slate-200 rounded-2xl p-3.5 space-y-3">
                <CategoryDropdown
                  label={type === 'INCOME' ? 'Kategori Pemasukan' : 'Kategori Pengeluaran'}
                  placeholder="Pilih kategori"
                  options={parentCategories}
                  selectedId={categoryId}
                  onChange={(nextId) => {
                    if (nextId != null) {
                      setCategoryId(nextId);
                      setSubCategoryId(undefined);
                    }
                  }}
                  actionButton={
                    <button
                      type="button"
                      onClick={() => {
                        setNewCatName('');
                        setNewCatIcon(type === 'INCOME' ? 'salary' : 'category');
                        setNewCatIconMode('PRESET');
                        setNewCatCustomIcon('');
                        setNewCatIconError(null);
                        setNewCatColor(CATEGORY_COLOR_PALETTE[1]);
                        setShowCategoryModal({ parentId: null });
                      }}
                      className="min-h-[32px] px-2 rounded-lg text-xs font-semibold text-emerald-700 hover:bg-emerald-100/70 flex items-center gap-1"
                    >
                      <AddIcon size={13} />
                      <span>Kategori Baru</span>
                    </button>
                  }
                />

                <CategoryDropdown
                  label={`Sub-Kategori ${
                    parentCategories.find((c) => c.id === categoryId)?.name ?? ''
                  } (Opsional)`}
                  placeholder="Hanya Kategori Utama (Tanpa Sub-Kategori)"
                  allowEmptyOptionLabel="Hanya Kategori Utama (Tanpa Sub-Kategori)"
                  options={subCategories}
                  selectedId={subCategoryId}
                  onChange={(nextSubId) => setSubCategoryId(nextSubId)}
                  actionButton={
                    <button
                      type="button"
                      onClick={() => {
                        const parent = parentCategories.find((c) => c.id === categoryId);
                        setNewCatName('');
                        setNewCatIcon(
                          parent?.iconKey && !parent.iconKey.startsWith('data:image/')
                            ? parent.iconKey
                            : 'category'
                        );
                        setNewCatIconMode('PRESET');
                        setNewCatCustomIcon('');
                        setNewCatIconError(null);
                        setNewCatColor(parent?.colorHex ?? CATEGORY_COLOR_PALETTE[0]);
                        setShowCategoryModal({ parentId: categoryId });
                      }}
                      className="min-h-[32px] px-2 rounded-lg text-xs font-semibold text-emerald-700 hover:bg-emerald-100/70 flex items-center gap-1"
                    >
                      <AddIcon size={13} />
                      <span>Sub-Kategori</span>
                    </button>
                  }
                />
              </div>
            ) : (
              <div className="border border-slate-200 rounded-xl p-3 space-y-2">
                {splits.map((sp, idx) => (
                  <div key={idx} className="grid grid-cols-12 gap-2">
                    <select
                      value={sp.categoryId}
                      onChange={(e) => {
                        const next = [...splits];
                        next[idx] = { ...sp, categoryId: Number(e.target.value) };
                        setSplits(next);
                      }}
                      className="col-span-6 min-h-[44px] px-2 rounded-lg border border-slate-200 text-xs bg-white"
                    >
                      {parentCategories.map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.name}
                        </option>
                      ))}
                    </select>
                    <RupiahInput
                      value={sp.amount}
                      onChange={(val) => {
                        const next = [...splits];
                        next[idx] = { ...sp, amount: val };
                        setSplits(next);
                      }}
                      ariaLabel={`Nominal pecahan ${idx + 1}`}
                      className="col-span-6 min-h-[44px] px-2.5 rounded-lg border border-slate-200 text-xs font-mono-num"
                    />
                  </div>
                ))}
                <button
                  type="button"
                  onClick={() =>
                    setSplits([...splits, { categoryId: parentCategories[0]?.id ?? 1, amount: '', note: '' }])
                  }
                  className="text-xs font-semibold text-emerald-700 min-h-[36px]"
                >
                  + Tambah Pecahan
                </button>
              </div>
            )}
          </div>
        )}

        {/* 6. Pilih Tanggal dari Komponen Kalender */}
        <div className="border border-slate-200 rounded-xl px-3.5 py-2.5 flex items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <span className="text-emerald-700">
              <CalendarIcon />
            </span>
            <div>
              <span className="text-xs text-slate-500 block">Tanggal Transaksi</span>
              <span className="text-sm font-semibold text-slate-900">{formatDateId(occurredAt)}</span>
            </div>
          </div>
          <input
            type="date"
            value={toDateInputValue(occurredAt)}
            onChange={(e) => {
              if (e.target.value) setOccurredAt(fromDateInputValue(e.target.value));
            }}
            aria-label="Pilih tanggal transaksi"
            className="min-h-[40px] px-2.5 rounded-lg border border-slate-200 text-xs font-medium text-slate-700 bg-slate-50"
          />
        </div>

        {/* 7. Toggle Checkbox Transaksi Berulang */}
        {!isEditing && (
          <div className="border border-slate-200 rounded-xl p-3.5 space-y-3">
            <label className="flex items-center justify-between gap-3 cursor-pointer">
              <div className="flex items-center gap-2.5">
                <span className="text-emerald-700">
                  <RepeatIcon />
                </span>
                <div>
                  <span className="text-sm font-semibold text-slate-900 block">Transaksi Berulang?</span>
                  <span className="text-xs text-slate-500">
                    Cocok untuk gaji, tagihan listrik, sewa rumah
                  </span>
                </div>
              </div>
              <input
                type="checkbox"
                checked={isRecurring}
                onChange={(e) => setIsRecurring(e.target.checked)}
                className="h-5 w-5 accent-emerald-700"
              />
            </label>

            {isRecurring && (
              <div className="space-y-2.5 pt-1 border-t border-slate-100">
                <span className="text-xs font-medium text-slate-600 block">Ulangi setiap:</span>
                <div className="flex flex-wrap gap-1.5">
                  {(
                    [
                      ['DAILY', 'Per Hari'],
                      ['WEEKLY', 'Per Minggu'],
                      ['MONTHLY', 'Per Bulan'],
                      ['YEARLY', 'Per Tahun'],
                      ['CUSTOM', 'Custom'],
                    ] as Array<[RecurrenceFrequency, string]>
                  ).map(([freq, label]) => (
                    <button
                      key={freq}
                      type="button"
                      onClick={() => setFrequency(freq)}
                      className={`min-h-[40px] px-3 rounded-lg border text-xs font-semibold transition-colors ${
                        frequency === freq
                          ? 'bg-emerald-700 text-white border-emerald-700'
                          : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                      }`}
                    >
                      {label}
                    </button>
                  ))}
                </div>

                {frequency === 'CUSTOM' && (
                  <div className="flex items-center gap-2">
                    <span className="text-xs text-slate-600">Setiap</span>
                    <input
                      type="number"
                      min={1}
                      max={365}
                      value={customIntervalValue}
                      onChange={(e) => setCustomIntervalValue(e.target.value.replace(/\D/g, ''))}
                      className="w-20 min-h-[40px] px-2.5 rounded-lg border border-slate-200 text-sm font-mono-num"
                    />
                    <select
                      value={customIntervalUnit}
                      onChange={(e) => setCustomIntervalUnit(e.target.value as CustomIntervalUnit)}
                      className="flex-1 min-h-[40px] px-2.5 rounded-lg border border-slate-200 text-xs bg-white"
                    >
                      <option value="DAYS">Hari</option>
                      <option value="WEEKS">Minggu</option>
                      <option value="MONTHS">Bulan</option>
                      <option value="YEARS">Tahun</option>
                    </select>
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {/* 8. Keterangan Opsional (Judul/Nama Toko dihilangkan untuk Pengeluaran & Pemasukan) */}
        <div className="space-y-2.5">
          {type === 'TRANSFER' && (
            <input
              type="text"
              value={merchantName}
              onChange={(e) => setMerchantName(e.target.value)}
              placeholder="Judul transfer (opsional, misal: Top Up OVO)"
              className="w-full min-h-[44px] px-3.5 rounded-xl border border-slate-200 text-sm"
            />
          )}
          <input
            type="text"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Keterangan (opsional)"
            className="w-full min-h-[44px] px-3.5 rounded-xl border border-slate-200 text-sm"
          />
        </div>

        {error && <p className="text-xs font-medium text-rose-700">{error}</p>}

        <button
          type="submit"
          className="w-full min-h-[48px] rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-sm font-semibold transition-colors"
        >
          {isEditing ? 'Simpan Perubahan' : 'Simpan Transaksi'}
        </button>
      </form>

      {/* Dialog Tambah Kategori / Sub-Kategori Custom */}
      {showCategoryModal && (
        <div className="fixed inset-0 z-[60] bg-black/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-5 space-y-4 max-h-[90vh] overflow-y-auto">
            <h3 className="text-base font-bold text-slate-900">
              {showCategoryModal.parentId == null
                ? 'Buat Kategori Custom'
                : `Tambah Sub-Kategori di ${
                    categories.find((c) => c.id === showCategoryModal.parentId)?.name ?? ''
                  }`}
            </h3>
            <input
              type="text"
              value={newCatName}
              onChange={(e) => setNewCatName(e.target.value)}
              placeholder={
                showCategoryModal.parentId == null
                  ? 'Nama kategori (misal: Pendidikan)'
                  : 'Nama sub-kategori (misal: Listrik, Sewa)'
              }
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
            />

            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <p className="text-xs font-medium text-slate-600">Ikon Kategori</p>
                <div className="grid grid-cols-2 gap-1 bg-slate-100 p-0.5 rounded-lg">
                  <button
                    type="button"
                    onClick={() => {
                      setNewCatIconMode('PRESET');
                      setNewCatIconError(null);
                    }}
                    className={`min-h-[28px] px-2.5 rounded-md text-[11px] font-semibold transition-colors ${
                      newCatIconMode === 'PRESET'
                        ? 'bg-white text-slate-900 shadow-xs'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Dari Koleksi
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setNewCatIconMode('CUSTOM');
                      setNewCatIconError(null);
                    }}
                    className={`min-h-[28px] px-2.5 rounded-md text-[11px] font-semibold transition-colors ${
                      newCatIconMode === 'CUSTOM'
                        ? 'bg-white text-slate-900 shadow-xs'
                        : 'text-slate-600 hover:text-slate-900'
                    }`}
                  >
                    Impor Ikon Sendiri
                  </button>
                </div>
              </div>

              {newCatIconMode === 'PRESET' ? (
                <div className="grid grid-cols-8 gap-1.5">
                  {CATEGORY_ICON_OPTIONS.map((opt) => {
                    const active = newCatIcon === opt.key;
                    return (
                      <button
                        key={opt.key}
                        type="button"
                        onClick={() => setNewCatIcon(opt.key)}
                        title={opt.label}
                        style={{
                          backgroundColor: active ? `${newCatColor}22` : undefined,
                          color: active ? newCatColor : undefined,
                          borderColor: active ? newCatColor : undefined,
                        }}
                        className={`h-10 w-10 rounded-full border flex items-center justify-center ${
                          active ? '' : 'border-slate-200 text-slate-600'
                        }`}
                      >
                        <CategorySvgIcon iconKey={opt.key} size={17} />
                      </button>
                    );
                  })}
                </div>
              ) : (
                <div className="bg-slate-50 border border-slate-200 rounded-xl p-3.5 space-y-3">
                  <div className="flex items-center gap-3">
                    <span
                      style={{
                        backgroundColor: `${newCatColor}20`,
                        color: newCatColor,
                        borderColor: newCatColor,
                      }}
                      className="h-12 w-12 rounded-full border flex items-center justify-center shrink-0 overflow-hidden"
                    >
                      <CategorySvgIcon
                        iconKey={newCatCustomIcon || newCatIcon}
                        size={newCatCustomIcon ? 42 : 22}
                      />
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="text-xs font-semibold text-slate-800">
                        {newCatCustomIcon ? 'Ikon custom siap dipakai' : 'Unggah / impor ikon dari file'}
                      </p>
                      <p className="text-[11px] text-slate-500 mt-0.5">
                        Mendukung file PNG, JPG, WebP, atau SVG hasil ekspor.
                      </p>
                    </div>
                  </div>
                  <label className="w-full min-h-[42px] px-3 rounded-xl border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-emerald-800 text-xs font-semibold flex items-center justify-center cursor-pointer transition-colors">
                    <span>{newCatCustomIcon ? 'Ganti File Ikon' : 'Pilih File Ikon (PNG / SVG / JPG)'}</span>
                    <input
                      type="file"
                      accept="image/png,image/jpeg,image/webp,image/svg+xml,image/*"
                      className="hidden"
                      onChange={async (e) => {
                        const file = e.target.files?.[0];
                        e.target.value = '';
                        if (!file) return;
                        try {
                          setNewCatIconError(null);
                          const dataUrl = await fileToCustomIconDataUrl(file);
                          setNewCatCustomIcon(dataUrl);
                        } catch (err) {
                          setNewCatIconError(
                            err instanceof Error ? err.message : 'Gagal memproses file ikon'
                          );
                        }
                      }}
                    />
                  </label>
                  {newCatIconError && <p className="text-xs text-rose-700">{newCatIconError}</p>}
                </div>
              )}
            </div>

            <div>
              <p className="text-xs font-medium text-slate-600 mb-2">Pilih Warna</p>
              <div className="flex flex-wrap gap-2">
                {CATEGORY_COLOR_PALETTE.map((hex) => {
                  const active = newCatColor === hex;
                  return (
                    <button
                      key={hex}
                      type="button"
                      onClick={() => setNewCatColor(hex)}
                      style={{ backgroundColor: hex }}
                      className={`h-8 w-8 rounded-full flex items-center justify-center text-white ${
                        active ? 'ring-2 ring-offset-2 ring-slate-900' : ''
                      }`}
                    >
                      {active && <CheckIcon />}
                    </button>
                  );
                })}
              </div>
            </div>
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowCategoryModal(null)}
                className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm"
              >
                Batal
              </button>
              <button
                type="button"
                disabled={
                  !newCatName.trim() || (newCatIconMode === 'CUSTOM' && !newCatCustomIcon)
                }
                onClick={() => {
                  const parentCat =
                    showCategoryModal.parentId != null
                      ? categories.find((c) => c.id === showCategoryModal.parentId)
                      : undefined;
                  const finalIconKey =
                    newCatIconMode === 'CUSTOM' && newCatCustomIcon ? newCatCustomIcon : newCatIcon;
                  const created = onCreateCategory({
                    name: newCatName.trim(),
                    parentId: showCategoryModal.parentId,
                    kind: parentCat?.kind ?? (type === 'INCOME' ? 'INCOME' : 'EXPENSE'),
                    iconKey: finalIconKey,
                    colorHex: newCatColor,
                    isDefault: false,
                  });
                  if (created.parentId == null) {
                    setCategoryId(created.id);
                    setSubCategoryId(undefined);
                  } else {
                    setCategoryId(created.parentId);
                    setSubCategoryId(created.id);
                  }
                  setShowCategoryModal(null);
                }}
                className="min-h-[44px] px-4 rounded-xl bg-emerald-700 disabled:bg-slate-300 text-white text-sm font-semibold"
              >
                Simpan
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
