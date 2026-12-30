import React, { useMemo, useState } from 'react';
import {
  AddIcon,
  BackspaceIcon,
  CalendarIcon,
  QrCodeScannerIcon,
  RepeatIcon,
} from './Icons';
import { CategoryDropdown } from './CategoryDropdown';
import { CategoryDeleteConfirmModal, CategoryFormModal } from './CategoryFormModal';
import { RupiahInput } from './RupiahInput';
import { WalletBrandBadge } from './WalletBrandBadge';
import {
  evaluateMiniCalculator,
  formatDateId,
  formatLiveExpressionDisplay,
  formatRupiah,
  fromDateInputValue,
  toDateInputValue,
} from '../lib/accounting';
import { learnReceiptProfileFromExample, parseReceiptTextWithProfiles } from '../lib/receiptParser';
import {
  Category,
  CustomIntervalUnit,
  InputSource,
  ReceiptTrainingProfile,
  RecurrenceFrequency,
  RecurringConfigInput,
  Transaction,
  TransactionSplit,
  TransactionType,
  TripPlan,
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
  initialIsRecurring?: boolean;
  openScanOnStart?: boolean;
  trips?: TripPlan[];
  trainingProfiles?: ReceiptTrainingProfile[];
  onClose: () => void;
  onCreateCategory: (cat: Omit<Category, 'id'>) => Category;
  onUpdateCategory: (cat: Category) => void;
  onDeleteCategory: (categoryId: number) => void;
  onSaveReceiptTraining?: (
    profile: Omit<ReceiptTrainingProfile, 'id' | 'sampleCount' | 'updatedAt'>
  ) => void;
  onSave: (tx: Omit<Transaction, 'id'>, existingId?: number, recurring?: RecurringConfigInput) => void;
}

interface PendingScanDraft {
  merchantName: string;
  amountText: string;
  receiptCode: string;
  occurredAt: number;
  rawText: string;
  confidenceNote: string;
}

export const QuickTransactionModal: React.FC<QuickTransactionModalProps> = ({
  wallets,
  categories,
  defaultWalletId,
  initialTransaction,
  initialType = 'EXPENSE',
  initialCategoryId,
  initialDestWalletId,
  initialIsRecurring = false,
  openScanOnStart = false,
  trips = [],
  trainingProfiles = [],
  onClose,
  onCreateCategory,
  onUpdateCategory,
  onDeleteCategory,
  onSaveReceiptTraining,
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

  const [categoryId, setCategoryId] = useState<number | undefined>(() => {
    if (initialTransaction?.categoryId != null) return initialTransaction.categoryId;
    if (initialCategoryId != null) {
      const target = categories.find((c) => c.id === initialCategoryId);
      if (target) return target.parentId ?? target.id;
    }
    return categories.find((c) => !c.parentId && c.kind === (type === 'INCOME' ? 'INCOME' : 'EXPENSE'))?.id;
  });
  const [subCategoryId, setSubCategoryId] = useState<number | undefined>(() => {
    if (initialTransaction?.subCategoryId != null) return initialTransaction.subCategoryId;
    if (initialCategoryId != null) {
      const target = categories.find((c) => c.id === initialCategoryId);
      if (target?.parentId != null) return target.id;
    }
    return undefined;
  });

  const activeCategoryId = useMemo(() => {
    if (categoryId != null && parentCategories.some((c) => c.id === categoryId)) {
      return categoryId;
    }
    return parentCategories[0]?.id;
  }, [categoryId, parentCategories]);

  const subCategories = useMemo(
    () => (activeCategoryId != null ? categories.filter((c) => c.parentId === activeCategoryId) : []),
    [categories, activeCategoryId]
  );

  const activeSubCategoryId = useMemo(() => {
    if (subCategoryId != null && subCategories.some((c) => c.id === subCategoryId)) {
      return subCategoryId;
    }
    return undefined;
  }, [subCategoryId, subCategories]);

  const [occurredAt, setOccurredAt] = useState<number>(
    () => initialTransaction?.occurredAt ?? Date.now()
  );

  const [isRecurring, setIsRecurring] = useState(() => (!isEditing ? initialIsRecurring : false));
  const [frequency, setFrequency] = useState<RecurrenceFrequency>('MONTHLY');
  const [customIntervalValue, setCustomIntervalValue] = useState('2');
  const [customIntervalUnit, setCustomIntervalUnit] = useState<CustomIntervalUnit>('WEEKS');
  const [linkTripChecked, setLinkTripChecked] = useState(() => Boolean(initialTransaction?.tripId));
  const [selectedTripId, setSelectedTripId] = useState<number | null>(
    () => initialTransaction?.tripId ?? null
  );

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
  const [saveScanAsTraining, setSaveScanAsTraining] = useState(true);

  const [showCategoryModal, setShowCategoryModal] = useState<{
    parentId: number | null;
    editing?: Category | null;
  } | null>(null);
  const [deleteCategoryTarget, setDeleteCategoryTarget] = useState<Category | null>(null);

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
    const fakeText = `${cleanMerchant || 'Struk Belanja'}\nTOTAL BELANJA Rp ${digitsMatch ? digitsMatch[1] : '87.500,00'}`;
    const parsed = parseReceiptTextWithProfiles(fakeText, trainingProfiles);
    setPendingScan({
      merchantName: parsed.merchantName,
      amountText: parsed.amountIdr > 0 ? String(parsed.amountIdr) : '87500',
      receiptCode: parsed.receiptCode || `STRUK-${String(Date.now()).slice(-6)}`,
      occurredAt: Date.now(),
      rawText: fakeText,
      confidenceNote: parsed.confidenceNote,
    });
  };

  const handleSampleScan = () => {
    const sampleRaw = 'ALFAMART KEMANG\nTOTAL ITEM 3\nSUBTOTAL 94.500\nTOTAL BELANJA Rp 94.500,00\nTUNAI 100.000\nKEMBALI 5.500';
    const parsed = parseReceiptTextWithProfiles(sampleRaw, trainingProfiles);
    setPendingScan({
      merchantName: parsed.merchantName,
      amountText: String(parsed.amountIdr || 94500),
      receiptCode: parsed.receiptCode || `ALF-${String(Date.now()).slice(-6)}`,
      occurredAt: Date.now(),
      rawText: sampleRaw,
      confidenceNote: parsed.confidenceNote,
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

    const nowMs = Date.now();
    const autoTripMatch =
      type === 'EXPENSE'
        ? trips.find((tr) => occurredAt >= tr.startAtMillis && occurredAt <= tr.endAtMillis)
        : undefined;
    const upcomingTripsList =
      type === 'EXPENSE' ? trips.filter((tr) => tr.endAtMillis >= nowMs) : [];
    const resolvedTripId =
      type === 'EXPENSE' && !autoTripMatch && linkTripChecked && upcomingTripsList.length > 0
        ? selectedTripId ?? upcomingTripsList[0].id
        : null;

    onSave(
      {
        type,
        amountIdr: evalResult.value,
        interestOrFeeIdr: adminFee,
        sourceWalletId,
        destinationWalletId: type === 'TRANSFER' ? destWalletId : undefined,
        categoryId: !useSplit && type !== 'TRANSFER' ? activeCategoryId : undefined,
        subCategoryId: !useSplit && type !== 'TRANSFER' ? activeSubCategoryId : undefined,
        occurredAt,
        merchantName: type === 'TRANSFER' ? merchantName.trim() : '',
        note: note.trim(),
        tags: initialTransaction?.tags ?? [],
        receiptCode: receiptCode.trim() || undefined,
        inputSource,
        isDraft: initialTransaction?.isDraft ?? false,
        splits: parsedSplits,
        tripId: resolvedTripId,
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
                    {pendingScan.confidenceNote && (
                      <p className="text-[11px] font-medium text-emerald-700">{pendingScan.confidenceNote}</p>
                    )}
                    <label className="flex items-center gap-2 text-[11px] text-slate-600 cursor-pointer">
                      <input
                        type="checkbox"
                        checked={saveScanAsTraining}
                        onChange={(e) => setSaveScanAsTraining(e.target.checked)}
                        className="h-4 w-4 accent-emerald-700"
                      />
                      <span>Simpan koreksi sebagai data latih struk toko ini</span>
                    </label>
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
                          const correctedAmt = Number(pendingScan.amountText.replace(/\D/g, '') || 0);
                          if (
                            saveScanAsTraining &&
                            onSaveReceiptTraining &&
                            pendingScan.rawText &&
                            scannedMerchant &&
                            correctedAmt > 0
                          ) {
                            onSaveReceiptTraining(
                              learnReceiptProfileFromExample(
                                scannedMerchant,
                                pendingScan.rawText,
                                correctedAmt
                              )
                            );
                          }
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
                  className={`min-h-[44px] px-3 rounded-xl border text-xs font-semibold flex items-center gap-2 transition-colors ${
                    sourceWalletId === w.id
                      ? 'bg-emerald-700 text-white border-emerald-700'
                      : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  <WalletBrandBadge name={w.name} type={w.type} iconKey={w.iconKey} size={22} />
                  <span>{w.name} ({formatRupiah(w.balanceIdr)})</span>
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
                          className={`min-h-[44px] px-3 rounded-xl border text-xs font-semibold flex items-center gap-2 transition-colors ${
                            destWalletId === w.id
                              ? 'bg-emerald-700 text-white border-emerald-700'
                              : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                          }`}
                        >
                          <WalletBrandBadge name={w.name} type={w.type} iconKey={w.iconKey} size={22} />
                          <span>{w.name}</span>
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
                  selectedId={activeCategoryId}
                  onChange={(nextId) => {
                    if (nextId != null) {
                      setCategoryId(nextId);
                      setSubCategoryId(undefined);
                    }
                  }}
                  onEditItem={(cat) => setShowCategoryModal({ parentId: null, editing: cat })}
                  onDeleteItem={(cat) => setDeleteCategoryTarget(cat)}
                  actionButton={
                    <button
                      type="button"
                      onClick={() => setShowCategoryModal({ parentId: null, editing: null })}
                      className="min-h-[32px] px-2 rounded-lg text-xs font-semibold text-emerald-700 hover:bg-emerald-100/70 flex items-center gap-1"
                    >
                      <AddIcon size={13} />
                      <span>Kategori Baru</span>
                    </button>
                  }
                />

                <CategoryDropdown
                  label={`Sub-Kategori ${
                    parentCategories.find((c) => c.id === activeCategoryId)?.name ?? ''
                  } (Opsional)`}
                  placeholder="Hanya Kategori Utama (Tanpa Sub-Kategori)"
                  allowEmptyOptionLabel="Hanya Kategori Utama (Tanpa Sub-Kategori)"
                  disabled={activeCategoryId == null}
                  options={subCategories}
                  selectedId={activeSubCategoryId}
                  onChange={(nextSubId) => setSubCategoryId(nextSubId)}
                  onEditItem={(sub) => setShowCategoryModal({ parentId: activeCategoryId ?? null, editing: sub })}
                  onDeleteItem={(sub) => setDeleteCategoryTarget(sub)}
                  actionButton={
                    activeCategoryId != null ? (
                      <button
                        type="button"
                        onClick={() => setShowCategoryModal({ parentId: activeCategoryId, editing: null })}
                        className="min-h-[32px] px-2 rounded-lg text-xs font-semibold text-emerald-700 hover:bg-emerald-100/70 flex items-center gap-1"
                      >
                        <AddIcon size={13} />
                        <span>Sub-Kategori</span>
                      </button>
                    ) : undefined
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

        {/* 7b. Pengeluaran Liburan (otomatis jika tanggal+jam cocok, atau pilihan manual jika ada liburan mendatang) */}
        {type === 'EXPENSE' &&
          trips.length > 0 &&
          (() => {
            const autoMatched = trips.find(
              (tr) => occurredAt >= tr.startAtMillis && occurredAt <= tr.endAtMillis
            );
            const upcomingTrips = trips
              .filter((tr) => tr.endAtMillis >= Date.now())
              .sort((a, b) => a.startAtMillis - b.startAtMillis);
            if (autoMatched) {
              return (
                <div className="border border-emerald-200 bg-emerald-50 rounded-xl p-3 space-y-0.5">
                  <p className="text-xs font-bold text-emerald-900">
                    Otomatis masuk ke liburan: {autoMatched.name}
                  </p>
                  <p className="text-[11px] text-emerald-700">
                    Transaksi ini tetap tercatat normal di menu Transaksi.
                  </p>
                </div>
              );
            }
            if (upcomingTrips.length === 0) return null;
            return (
              <div className="border border-slate-200 rounded-xl p-3.5 space-y-2.5">
                <label className="flex items-center justify-between gap-3 cursor-pointer">
                  <div>
                    <span className="text-sm font-semibold text-slate-900 block">
                      Masuk ke Anggaran Liburan?
                    </span>
                    <span className="text-xs text-slate-500">
                      Untuk tiket atau hotel yang dibayar di luar tanggal liburan
                    </span>
                  </div>
                  <input
                    type="checkbox"
                    checked={linkTripChecked}
                    onChange={(e) => {
                      const next = e.target.checked;
                      setLinkTripChecked(next);
                      setSelectedTripId(next ? selectedTripId ?? upcomingTrips[0].id : null);
                    }}
                    className="h-5 w-5 accent-emerald-700"
                  />
                </label>
                {linkTripChecked && upcomingTrips.length > 1 && (
                  <div className="flex flex-wrap gap-1.5 pt-1 border-t border-slate-100">
                    {upcomingTrips.map((tr) => (
                      <button
                        key={tr.id}
                        type="button"
                        onClick={() => setSelectedTripId(tr.id)}
                        className={`min-h-[36px] px-3 rounded-lg border text-xs font-semibold transition-colors ${
                          (selectedTripId ?? upcomingTrips[0].id) === tr.id
                            ? 'bg-emerald-700 text-white border-emerald-700'
                            : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                        }`}
                      >
                        {tr.name}
                      </button>
                    ))}
                  </div>
                )}
                {linkTripChecked && upcomingTrips.length === 1 && (
                  <p className="text-xs font-semibold text-emerald-700">
                    Akan dicatat ke: {upcomingTrips[0].name}
                  </p>
                )}
              </div>
            );
          })()}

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

      {/* Dialog Tambah / Ubah Kategori & Sub-Kategori */}
      {showCategoryModal && (
        <CategoryFormModal
          kind={type === 'INCOME' ? 'INCOME' : 'EXPENSE'}
          parentCategory={
            showCategoryModal.parentId != null
              ? categories.find((c) => c.id === showCategoryModal.parentId)
              : undefined
          }
          initialCategory={showCategoryModal.editing}
          onDismiss={() => setShowCategoryModal(null)}
          onSave={(data) => {
            if (data.id != null) {
              onUpdateCategory({
                id: data.id,
                name: data.name,
                parentId: data.parentId,
                kind: data.kind,
                iconKey: data.iconKey,
                colorHex: data.colorHex,
                isDefault: data.isDefault,
              });
            } else {
              const created = onCreateCategory({
                name: data.name,
                parentId: data.parentId,
                kind: data.kind,
                iconKey: data.iconKey,
                colorHex: data.colorHex,
                isDefault: false,
              });
              if (created.parentId == null) {
                setCategoryId(created.id);
                setSubCategoryId(undefined);
              } else {
                setCategoryId(created.parentId);
                setSubCategoryId(created.id);
              }
            }
            setShowCategoryModal(null);
          }}
        />
      )}

      {deleteCategoryTarget && (
        <CategoryDeleteConfirmModal
          category={deleteCategoryTarget}
          subCategoryCount={categories.filter((c) => c.parentId === deleteCategoryTarget.id).length}
          onCancel={() => setDeleteCategoryTarget(null)}
          onConfirm={() => {
            const deletedId = deleteCategoryTarget.id;
            if (categoryId === deletedId) {
              setCategoryId(undefined);
              setSubCategoryId(undefined);
            } else if (subCategoryId === deletedId) {
              setSubCategoryId(undefined);
            }
            onDeleteCategory(deletedId);
            setDeleteCategoryTarget(null);
          }}
        />
      )}
    </div>
  );
};
