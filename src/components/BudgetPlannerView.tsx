import React, { useMemo, useState } from 'react';
import {
  AddIcon,
  CATEGORY_COLOR_PALETTE,
  CATEGORY_ICON_OPTIONS,
  CategorySvgIcon,
  DeleteOutlineIcon,
  RepeatIcon,
  TuneIcon,
} from './Icons';
import {
  BulkDeleteConfirmModal,
  BulkSelectionBar,
  SelectableContainer,
  SelectionCheckIndicator,
  useMultiSelect,
} from './BulkSelectionBar';
import { CategoryDropdown } from './CategoryDropdown';
import { RupiahInput } from './RupiahInput';
import {
  BudgetSummary,
  formatDateId,
  formatRupiah,
  resolveSalaryCategoryId,
} from '../lib/accounting';
import {
  BudgetAllocation,
  BudgetSettings,
  BudgetTargetKind,
  Category,
  Wallet,
} from '../types/finance';

const KIND_LABELS: Record<BudgetTargetKind, string> = {
  EXPENSE_CATEGORY: 'Pengeluaran',
  SAVINGS: 'Tabungan',
  INVESTMENT: 'Investasi',
};

interface HomeBudgetPreviewCardProps {
  budgetSummary: BudgetSummary;
  hideBalances: boolean;
  onOpenBudget: () => void;
}

export const HomeBudgetPreviewCard: React.FC<HomeBudgetPreviewCardProps> = ({
  budgetSummary,
  hideBalances,
  onOpenBudget,
}) => {
  const mask = (val: number) => (hideBalances ? 'Rp••••••' : formatRupiah(val));
  const topItems = budgetSummary.items.slice(0, 3);
  const overallRatio =
    budgetSummary.totalAllocatedIdr > 0
      ? Math.min(1, budgetSummary.totalUsedIdr / budgetSummary.totalAllocatedIdr)
      : 0;

  return (
    <section
      onClick={onOpenBudget}
      role="button"
      tabIndex={0}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onOpenBudget();
        }
      }}
      className="bg-white border border-slate-200 hover:border-emerald-300 rounded-2xl p-5 space-y-3.5 cursor-pointer transition-colors"
    >
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold text-emerald-700">
            Anggaran Gaji · Reset Otomatis Saat Gajian
          </p>
          <h2 className="text-base font-bold text-slate-900 mt-0.5">
            {budgetSummary.lastSalaryTx
              ? `Periode Gaji ${formatDateId(budgetSummary.lastSalaryTx.occurredAt)}`
              : budgetSummary.periodStartAt
              ? `Periode Mulai ${formatDateId(budgetSummary.periodStartAt)}`
              : 'Menunggu Pemasukan Gaji'}
          </h2>
        </div>
        <span className="text-xs font-semibold text-emerald-700 whitespace-nowrap">
          Atur Pos →
        </span>
      </div>

      <div className="flex items-baseline justify-between gap-3">
        <div>
          <p className="text-xs text-slate-500">
            {budgetSummary.isUsingManualBasis ? 'Estimasi Basis Gaji' : 'Gaji Diterima'}
          </p>
          <p className="text-lg font-bold font-mono-num text-slate-900">
            {mask(budgetSummary.salaryBasisIdr)}
          </p>
        </div>
        <div className="text-right">
          <p className="text-xs text-slate-500">Terpakai &amp; Tersimpan</p>
          <p className="text-sm font-bold font-mono-num text-slate-800">
            {mask(budgetSummary.totalUsedIdr)}{' '}
            <span className="text-xs font-normal text-slate-500">
              / {budgetSummary.totalAllocatedPercent}%
            </span>
          </p>
        </div>
      </div>

      <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
        <div
          className="h-full rounded-full bg-emerald-700 transition-all duration-300"
          style={{ width: `${Math.round(overallRatio * 100)}%` }}
        />
      </div>

      {topItems.length > 0 && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-3 border-t border-slate-100">
          {topItems.map((item) => {
            const pct = Math.min(100, Math.round(item.progressRatio * 100));
            const barColor =
              item.status === 'MELEBIHI'
                ? 'bg-[#DC2626]'
                : item.status === 'HAMPIR_HABIS'
                ? 'bg-amber-500'
                : 'bg-[#16A34A]';
            return (
              <div
                key={item.allocation.id}
                className="space-y-1.5"
              >
                <div className="flex items-center justify-between gap-1.5">
                  <span className="text-xs font-semibold text-slate-800 truncate">
                    {item.allocation.name}
                  </span>
                  <span className="text-[11px] font-mono-num font-bold text-slate-600">
                    {item.allocation.percentage}%
                  </span>
                </div>
                <div className="h-1.5 rounded-full bg-slate-100 overflow-hidden">
                  <div
                    className={`h-full rounded-full ${barColor}`}
                    style={{ width: `${pct}%` }}
                  />
                </div>
                <p className="text-[11px] font-mono-num text-slate-600 truncate">
                  {mask(item.usedIdr)} / {mask(item.allocatedIdr)}
                </p>
              </div>
            );
          })}
        </div>
      )}
    </section>
  );
};

interface BudgetPlannerViewProps {
  settings: BudgetSettings;
  budgetSummary: BudgetSummary;
  categories: Category[];
  wallets: Wallet[];
  hideBalances: boolean;
  onSaveSettings: (next: BudgetSettings) => void;
  onResetManualNow: () => void;
  onRecordSalary: (salaryCategoryId: number | null) => void;
  onRecordTransferToTarget: (walletId?: number) => void;
}

export const BudgetPlannerView: React.FC<BudgetPlannerViewProps> = ({
  settings,
  budgetSummary,
  categories,
  wallets,
  hideBalances,
  onSaveSettings,
  onResetManualNow,
  onRecordSalary,
  onRecordTransferToTarget,
}) => {
  const [editingAllocation, setEditingAllocation] = useState<BudgetAllocation | null>(null);
  const [prefillCategoryId, setPrefillCategoryId] = useState<number | undefined>(undefined);
  const [showAddAllocation, setShowAddAllocation] = useState(false);
  const [showBasisSettings, setShowBasisSettings] = useState(false);
  const [confirmBulkDelete, setConfirmBulkDelete] = useState(false);

  const visibleAllocationIds = useMemo(
    () => budgetSummary.items.map((i) => i.allocation.id),
    [budgetSummary.items]
  );
  const selection = useMultiSelect(visibleAllocationIds);

  const salaryCategoryId = useMemo(
    () => resolveSalaryCategoryId(categories, settings.salaryCategoryId),
    [categories, settings.salaryCategoryId]
  );

  const mask = (val: number) => (hideBalances ? 'Rp••••••' : formatRupiah(val));

  const handleSaveAllocation = (alloc: Omit<BudgetAllocation, 'id'>, existingId?: number) => {
    const nextAllocations =
      existingId != null
        ? settings.allocations.map((a) => (a.id === existingId ? { ...alloc, id: existingId } : a))
        : [
            ...settings.allocations,
            {
              ...alloc,
              id: settings.allocations.reduce((m, a) => Math.max(m, a.id), 0) + 1,
            },
          ];
    onSaveSettings({ ...settings, allocations: nextAllocations });
    setShowAddAllocation(false);
    setEditingAllocation(null);
  };

  const handleDeleteAllocation = (id: number) => {
    onSaveSettings({
      ...settings,
      allocations: settings.allocations.filter((a) => a.id !== id),
    });
  };

  const handleBulkDeleteAllocations = (ids: number[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    onSaveSettings({
      ...settings,
      allocations: settings.allocations.filter((a) => !idSet.has(a.id)),
    });
    selection.clearSelection();
  };

  return (
    <div className="space-y-4">
      {/* Header & Ringkasan Periode Gaji */}
      <section className="bg-emerald-900 text-white rounded-2xl p-6 space-y-5">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-1">
            <p className="text-xs font-semibold text-emerald-200">
              Anggaran Persentase · Kereset Otomatis Saat Gaji Masuk
            </p>
            <h1 className="text-2xl font-bold font-mono-num tracking-tight">
              {mask(budgetSummary.salaryBasisIdr)}
            </h1>
            <p className="text-xs text-emerald-100">
              {budgetSummary.lastSalaryTx
                ? `Basis gaji terakhir pada ${formatDateId(budgetSummary.lastSalaryTx.occurredAt)}`
                : budgetSummary.periodStartAt
                ? `Periode direset manual sejak ${formatDateId(budgetSummary.periodStartAt)}`
                : 'Belum ada pemasukan gaji tercatat · memakai estimasi basis'}
            </p>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => onRecordSalary(salaryCategoryId)}
              className="min-h-[42px] px-4 rounded-xl bg-white text-emerald-900 hover:bg-emerald-50 text-xs sm:text-sm font-semibold flex items-center gap-1.5 transition-colors"
            >
              <AddIcon size={16} />
              <span>Catat Gaji (Reset)</span>
            </button>
            <button
              type="button"
              onClick={() => setShowBasisSettings(true)}
              className="min-h-[42px] px-3.5 rounded-xl bg-emerald-800 hover:bg-emerald-700 text-white text-xs font-semibold flex items-center gap-1.5 transition-colors"
            >
              <TuneIcon />
              <span>Atur Basis</span>
            </button>
            <button
              type="button"
              onClick={onResetManualNow}
              className="min-h-[42px] px-3.5 rounded-xl bg-emerald-800/70 hover:bg-emerald-700 text-emerald-100 text-xs font-semibold flex items-center gap-1.5 transition-colors"
            >
              <RepeatIcon />
              <span>Reset Periode</span>
            </button>
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 pt-4 border-t border-emerald-800/80">
          <div className="bg-white/10 rounded-xl px-3.5 py-2.5">
            <p className="text-xs text-emerald-100">Total Dialokasikan</p>
            <p className="text-base font-bold font-mono-num text-white mt-0.5">
              {mask(budgetSummary.totalAllocatedIdr)}{' '}
              <span className="text-xs font-normal text-emerald-200">
                ({budgetSummary.totalAllocatedPercent}%)
              </span>
            </p>
          </div>
          <div className="bg-rose-50 rounded-xl px-3.5 py-2.5">
            <p className="text-xs font-medium text-rose-900">Pengeluaran Periode Ini</p>
            <p className="text-base font-bold font-mono-num text-[#DC2626] mt-0.5">
              {hideBalances ? '-Rp••••••' : formatRupiah(-budgetSummary.totalExpenseUsedIdr)}
            </p>
          </div>
          <div className="col-span-2 sm:col-span-1 bg-emerald-50 rounded-xl px-3.5 py-2.5">
            <p className="text-xs font-medium text-emerald-900">Tabungan &amp; Investasi</p>
            <p className="text-base font-bold font-mono-num text-[#16A34A] mt-0.5">
              {hideBalances ? '+Rp••••••' : formatRupiah(budgetSummary.totalSavedAndInvestedIdr, budgetSummary.totalSavedAndInvestedIdr > 0)}
            </p>
          </div>
        </div>
      </section>

      {/* Meter Total Persentase Alokasi */}
      <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">Distribusi Persentase Gaji</h2>
            <p className="text-xs text-slate-500 mt-0.5">
              {budgetSummary.totalAllocatedPercent === 100
                ? 'Pas 100% gaji sudah dibagi ke seluruh pos anggaran.'
                : budgetSummary.totalAllocatedPercent < 100
                ? `Masih ada ${budgetSummary.remainingPercent}% (${mask(
                    Math.round((budgetSummary.salaryBasisIdr * budgetSummary.remainingPercent) / 100)
                  )}) yang belum dialokasikan.`
                : `Total alokasi melebihi 100% sebesar ${Math.abs(
                    budgetSummary.remainingPercent
                  )}%. Kurangi sebagian pos agar pas 100%.`}
            </p>
          </div>
          <span
            className={`px-3 py-1 rounded-full text-xs font-bold font-mono-num ${
              budgetSummary.totalAllocatedPercent === 100
                ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                : budgetSummary.totalAllocatedPercent < 100
                ? 'bg-amber-50 text-amber-800 border border-amber-200'
                : 'bg-rose-50 text-rose-800 border border-rose-200'
            }`}
          >
            Total {budgetSummary.totalAllocatedPercent}% / 100%
          </span>
        </div>

        {/* Stacked Segment Bar */}
        <div className="h-3 rounded-full bg-slate-100 overflow-hidden flex">
          {budgetSummary.items.map((item) => {
            const denom = Math.max(100, budgetSummary.totalAllocatedPercent);
            const widthPct = (item.allocation.percentage / denom) * 100;
            if (widthPct <= 0) return null;
            return (
              <div
                key={item.allocation.id}
                title={`${item.allocation.name}: ${item.allocation.percentage}%`}
                style={{
                  width: `${widthPct}%`,
                  backgroundColor: item.allocation.colorHex,
                }}
                className="h-full transition-all duration-300"
              />
            );
          })}
        </div>
      </section>

      {/* Daftar Pos Anggaran */}
      <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-bold text-slate-900">Pos Anggaran</h2>
            <p className="text-xs text-slate-500">
              Tap &amp; tahan pos anggaran untuk memilih banyak dan hapus sekaligus.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {budgetSummary.items.length > 0 && (
              <button
                type="button"
                onClick={selection.toggleManualMode}
                className={`min-h-[42px] px-3.5 rounded-xl border text-xs sm:text-sm font-semibold transition-colors ${
                  selection.isSelectionMode
                    ? 'bg-emerald-50 border-emerald-300 text-emerald-800'
                    : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
                }`}
              >
                {selection.isSelectionMode ? 'Selesai Pilih' : 'Pilih Banyak'}
              </button>
            )}
            <button
              type="button"
              onClick={() => {
                setEditingAllocation(null);
                setPrefillCategoryId(undefined);
                setShowAddAllocation(true);
              }}
              className="min-h-[42px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5 transition-colors"
            >
              <AddIcon size={16} />
              <span>Tambah Pos</span>
            </button>
          </div>
        </div>

        {selection.isSelectionMode && (
          <BulkSelectionBar
            selectedCount={selection.activeSelectedIds.length}
            allSelected={selection.allSelected}
            totalCount={visibleAllocationIds.length}
            itemLabel="pos"
            onClear={selection.clearSelection}
            onToggleSelectAll={selection.toggleSelectAll}
            onDelete={() => setConfirmBulkDelete(true)}
          />
        )}

        {(budgetSummary.salaryBasisIdr === 0 ||
          (budgetSummary.periodExpenseCount === 0 && budgetSummary.totalAllPostedExpenseCount > 0) ||
          budgetSummary.unbudgetedCategories.length > 0) && (
          <div className="rounded-xl bg-slate-50 border border-slate-200 px-4 py-3 space-y-2.5">
            {budgetSummary.salaryBasisIdr === 0 && (
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <p className="text-slate-700">
                  <span className="font-semibold text-slate-900">Pagu masih Rp0:</span>{' '}
                  Belum ada pemasukan <span className="font-semibold">Gaji</span> pada periode ini dan estimasi basis gaji belum diisi.
                </p>
                <div className="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={() => onRecordSalary(salaryCategoryId)}
                    className="px-2.5 py-1.5 rounded-lg bg-emerald-700 text-white font-semibold hover:bg-emerald-800"
                  >
                    Catat Gaji
                  </button>
                  <button
                    type="button"
                    onClick={() => setShowBasisSettings(true)}
                    className="px-2.5 py-1.5 rounded-lg bg-white border border-slate-200 text-slate-700 font-semibold hover:bg-slate-100"
                  >
                    Isi Basis
                  </button>
                </div>
              </div>
            )}

            {budgetSummary.periodExpenseCount === 0 && budgetSummary.totalAllPostedExpenseCount > 0 && (
              <p className="text-xs text-slate-700">
                <span className="font-semibold text-slate-900">Belum ada pengeluaran di periode aktif:</span>{' '}
                Terdapat {budgetSummary.totalAllPostedExpenseCount} pengeluaran tercatat pada tanggal sebelum{' '}
                {budgetSummary.periodStartAt ? formatDateId(budgetSummary.periodStartAt) : 'reset periode terakhir'}, sehingga otomatis tidak masuk ke anggaran berjalan.
              </p>
            )}

            {budgetSummary.unbudgetedCategories.length > 0 && (
              <div className="space-y-1.5">
                <p className="text-xs text-slate-700">
                  <span className="font-semibold text-slate-900">
                    Pengeluaran di luar pos ({mask(budgetSummary.unbudgetedExpenseIdr)}):
                  </span>{' '}
                  Kategori berikut sudah punya transaksi, tetapi belum tertaut ke Pos Anggaran:
                </p>
                <div className="flex flex-wrap gap-1.5">
                  {budgetSummary.unbudgetedCategories.slice(0, 6).map((cat) => (
                    <button
                      key={cat.categoryId}
                      type="button"
                      onClick={() => {
                        setEditingAllocation(null);
                        setPrefillCategoryId(cat.categoryId);
                        setShowAddAllocation(true);
                      }}
                      className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-white border border-slate-200 hover:border-emerald-400 text-[11px] font-semibold text-slate-800"
                    >
                      <span>{cat.categoryName}</span>
                      <span className="font-mono-num text-[#DC2626]">{mask(cat.totalIdr)}</span>
                      <span className="text-emerald-700">+ Pos</span>
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {budgetSummary.items.length === 0 ? (
          <div className="py-8 text-center space-y-2">
            <p className="text-sm text-slate-500">
              Belum ada pos anggaran. Tambahkan pos seperti Makan, Belanja, Tabungan, atau Investasi.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3.5">
            {budgetSummary.items.map((item) => {
              const { allocation, allocatedIdr, usedIdr, remainingIdr, progressRatio, status } = item;
              const linkedCat =
                allocation.categoryId != null
                  ? categories.find((c) => c.id === allocation.categoryId)
                  : undefined;
              const linkedWallet =
                allocation.walletId != null
                  ? wallets.find((w) => w.id === allocation.walletId)
                  : undefined;

              const isGoalKind = allocation.targetKind !== 'EXPENSE_CATEGORY';
              const targetDescription =
                allocation.targetKind === 'EXPENSE_CATEGORY'
                  ? linkedCat
                    ? `Kategori: ${linkedCat.name}`
                    : 'Belum tertaut kategori'
                  : linkedWallet
                  ? `Transfer ke: ${linkedWallet.name}`
                  : allocation.targetKind === 'SAVINGS'
                  ? 'Transfer ke dompet Tabungan & Deposito'
                  : 'Transfer ke dompet Aset Investasi';

              const barColorClass =
                status === 'MELEBIHI'
                  ? 'bg-rose-600'
                  : status === 'HAMPIR_HABIS'
                  ? 'bg-amber-500'
                  : status === 'TERCAPAI'
                  ? 'bg-emerald-600'
                  : 'bg-emerald-700';

              const statusBadge =
                status === 'MELEBIHI'
                  ? { label: 'Melebihi', cls: 'bg-rose-50 text-rose-800 border-rose-200' }
                  : status === 'HAMPIR_HABIS'
                  ? { label: 'Hampir Habis', cls: 'bg-amber-50 text-amber-800 border-amber-200' }
                  : status === 'TERCAPAI'
                  ? { label: 'Target Tercapai', cls: 'bg-emerald-50 text-emerald-800 border-emerald-200' }
                  : { label: isGoalKind ? 'Dalam Proses' : 'Aman', cls: 'bg-slate-50 text-slate-700 border-slate-200' };

              const isSelected = selection.activeSelectedIds.includes(allocation.id);
              return (
                <SelectableContainer
                  key={allocation.id}
                  isSelectionMode={selection.isSelectionMode}
                  isSelected={isSelected}
                  onLongPress={() => selection.enterAndToggle(allocation.id)}
                  onToggleSelect={() => selection.toggleItem(allocation.id)}
                  className={`border rounded-2xl p-4 space-y-3 transition-colors select-none ${
                    isSelected
                      ? 'border-emerald-500 bg-emerald-50/70 ring-1 ring-emerald-500/30 cursor-pointer'
                      : selection.isSelectionMode
                      ? 'border-slate-200 hover:border-emerald-300 cursor-pointer'
                      : 'border-slate-200 hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-3 min-w-0">
                      <span
                        style={{
                          backgroundColor: `${allocation.colorHex}18`,
                          color: allocation.colorHex,
                        }}
                        className="h-10 w-10 rounded-full flex items-center justify-center shrink-0"
                      >
                        <CategorySvgIcon iconKey={allocation.iconKey} size={18} />
                      </span>
                      <div className="min-w-0">
                        <div className="flex items-center gap-2 flex-wrap">
                          <h3 className="text-sm font-bold text-slate-900 truncate">
                            {allocation.name}
                          </h3>
                          <span className="px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 text-[11px] font-bold font-mono-num">
                            {allocation.percentage}%
                          </span>
                        </div>
                        <p className="text-xs text-slate-500 truncate mt-0.5">
                          {KIND_LABELS[allocation.targetKind]} · {targetDescription}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-1.5 shrink-0">
                      <span
                        className={`px-2 py-0.5 rounded-md border text-[11px] font-semibold shrink-0 ${statusBadge.cls}`}
                      >
                        {statusBadge.label}
                      </span>
                      {selection.isSelectionMode && (
                        <SelectionCheckIndicator isSelected={isSelected} />
                      )}
                    </div>
                  </div>

                  <div className="space-y-1.5">
                    <div className="flex items-baseline justify-between text-xs">
                      <span className="text-slate-600">
                        {isGoalKind ? 'Terkumpul' : 'Terpakai'}:{' '}
                        <span className="font-bold font-mono-num text-slate-900">
                          {mask(usedIdr)}
                        </span>
                      </span>
                      <span className="text-slate-500">
                        Pagu:{' '}
                        <span className="font-semibold font-mono-num text-slate-800">
                          {mask(allocatedIdr)}
                        </span>
                      </span>
                    </div>

                    <div className="h-2.5 rounded-full bg-slate-100 overflow-hidden">
                      <div
                        className={`h-full rounded-full transition-all duration-300 ${barColorClass}`}
                        style={{ width: `${Math.min(100, Math.round(progressRatio * 100))}%` }}
                      />
                    </div>

                    <div className="flex items-center justify-between text-xs pt-0.5">
                      <span
                        className={`font-semibold font-mono-num ${
                          remainingIdr < 0
                            ? 'text-rose-700'
                            : isGoalKind
                            ? 'text-emerald-700'
                            : 'text-slate-700'
                        }`}
                      >
                        {isGoalKind
                          ? remainingIdr <= 0
                            ? 'Target terpenuhi!'
                            : `Kurang ${mask(remainingIdr)} lagi`
                          : remainingIdr >= 0
                          ? `Sisa ${mask(remainingIdr)}`
                          : `Lewat ${mask(Math.abs(remainingIdr))}`}
                      </span>
                      <span className="text-[11px] font-mono-num text-slate-500">
                        {Math.round(progressRatio * 100)}%
                      </span>
                    </div>
                  </div>

                  {!selection.isSelectionMode && (
                    <div className="flex items-center justify-between gap-2 pt-2 border-t border-slate-100">
                      {isGoalKind ? (
                        <button
                          type="button"
                          onClick={() => onRecordTransferToTarget(allocation.walletId)}
                          className="text-xs font-semibold text-emerald-700 hover:underline min-h-[36px]"
                        >
                          + Catat Transfer {KIND_LABELS[allocation.targetKind]}
                        </button>
                      ) : (
                        <span className="text-[11px] text-slate-400">Otomatis dari transaksi</span>
                      )}
                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => {
                            setEditingAllocation(allocation);
                            setShowAddAllocation(true);
                          }}
                          className="min-h-[36px] px-2.5 rounded-lg text-xs font-semibold text-slate-700 hover:bg-slate-100"
                        >
                          Ubah
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDeleteAllocation(allocation.id)}
                          aria-label={`Hapus pos ${allocation.name}`}
                          className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-lg text-slate-400 hover:text-rose-700 hover:bg-rose-50"
                        >
                          <DeleteOutlineIcon />
                        </button>
                      </div>
                    </div>
                  )}
                </SelectableContainer>
              );
            })}
          </div>
        )}
      </section>

      {showAddAllocation && (
        <BudgetAllocationModal
          initialAllocation={editingAllocation}
          prefillCategoryId={prefillCategoryId}
          categories={categories}
          wallets={wallets}
          salaryBasisIdr={budgetSummary.salaryBasisIdr}
          currentTotalPercent={budgetSummary.totalAllocatedPercent}
          onClose={() => {
            setShowAddAllocation(false);
            setEditingAllocation(null);
            setPrefillCategoryId(undefined);
          }}
          onSave={(alloc) => {
            handleSaveAllocation(alloc, editingAllocation?.id);
            setPrefillCategoryId(undefined);
          }}
        />
      )}

      {showBasisSettings && (
        <BudgetBasisSettingsModal
          settings={settings}
          categories={categories}
          onClose={() => setShowBasisSettings(false)}
          onSave={(updated) => {
            onSaveSettings(updated);
            setShowBasisSettings(false);
          }}
        />
      )}
      <BulkDeleteConfirmModal
        open={confirmBulkDelete && selection.activeSelectedIds.length > 0}
        title={`Hapus ${selection.activeSelectedIds.length} Pos Anggaran?`}
        message="Pos anggaran yang dipilih akan dihapus dari pembagian gaji Anda. Catatan transaksi lama tetap aman."
        count={selection.activeSelectedIds.length}
        onCancel={() => setConfirmBulkDelete(false)}
        onConfirm={() => {
          handleBulkDeleteAllocations(selection.activeSelectedIds);
          setConfirmBulkDelete(false);
        }}
      />
    </div>
  );
};

const BudgetAllocationModal: React.FC<{
  initialAllocation: BudgetAllocation | null;
  prefillCategoryId?: number;
  categories: Category[];
  wallets: Wallet[];
  salaryBasisIdr: number;
  currentTotalPercent: number;
  onClose: () => void;
  onSave: (alloc: Omit<BudgetAllocation, 'id'>) => void;
}> = ({
  initialAllocation,
  prefillCategoryId,
  categories,
  wallets,
  salaryBasisIdr,
  currentTotalPercent,
  onClose,
  onSave,
}) => {
  const expenseCategories = useMemo(
    () => categories.filter((c) => c.kind === 'EXPENSE'),
    [categories]
  );
  const parentExpenseCategories = useMemo(
    () => expenseCategories.filter((c) => !c.parentId),
    [expenseCategories]
  );

  const defaultPrefillCat = useMemo(
    () =>
      (prefillCategoryId != null
        ? expenseCategories.find((c) => c.id === prefillCategoryId)
        : undefined) ?? parentExpenseCategories[0],
    [expenseCategories, parentExpenseCategories, prefillCategoryId]
  );

  const [targetKind, setTargetKind] = useState<BudgetTargetKind>(
    initialAllocation?.targetKind ?? 'EXPENSE_CATEGORY'
  );
  const [categoryId, setCategoryId] = useState<number | undefined>(() => {
    if (initialAllocation?.categoryId != null) return initialAllocation.categoryId;
    return defaultPrefillCat?.id;
  });
  const [walletId, setWalletId] = useState<number | undefined>(initialAllocation?.walletId);
  const [name, setName] = useState(
    initialAllocation?.name ?? defaultPrefillCat?.name ?? 'Makan & Minuman'
  );
  const [percentageText, setPercentageText] = useState(
    String(initialAllocation?.percentage ?? 10)
  );
  const [iconKey, setIconKey] = useState(
    initialAllocation?.iconKey ?? defaultPrefillCat?.iconKey ?? 'food'
  );
  const [colorHex, setColorHex] = useState(
    initialAllocation?.colorHex ?? defaultPrefillCat?.colorHex ?? CATEGORY_COLOR_PALETTE[0]
  );

  const otherPercent =
    currentTotalPercent - (initialAllocation ? initialAllocation.percentage : 0);
  const remainingAvailable = Math.max(0, 100 - otherPercent);
  const numericPercent = Math.max(0, Math.min(100, Number(percentageText.replace(/\D/g, '') || 0)));
  const previewAmount = Math.round((salaryBasisIdr * numericPercent) / 100);

  const parentCatId = useMemo(() => {
    if (categoryId == null) return undefined;
    const cat = categories.find((c) => c.id === categoryId);
    return cat?.parentId ?? cat?.id;
  }, [categories, categoryId]);

  const subCatId = useMemo(() => {
    if (categoryId == null) return undefined;
    const cat = categories.find((c) => c.id === categoryId);
    return cat?.parentId != null ? cat.id : undefined;
  }, [categories, categoryId]);

  const subOptions = useMemo(
    () => (parentCatId != null ? expenseCategories.filter((c) => c.parentId === parentCatId) : []),
    [expenseCategories, parentCatId]
  );

  const handleKindChange = (nextKind: BudgetTargetKind) => {
    setTargetKind(nextKind);
    if (!initialAllocation) {
      if (nextKind === 'EXPENSE_CATEGORY') {
        const cat = parentExpenseCategories[0];
        setCategoryId(cat?.id);
        setName(cat?.name ?? 'Pengeluaran');
        setIconKey(cat?.iconKey ?? 'food');
        setColorHex(cat?.colorHex ?? '#EA580C');
      } else if (nextKind === 'SAVINGS') {
        setName('Tabungan');
        setIconKey('wallet');
        setColorHex('#047857');
      } else {
        setName('Investasi');
        setIconKey('invest');
        setColorHex('#7C3AED');
      }
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (numericPercent <= 0) return;
          onSave({
            name: name.trim() || KIND_LABELS[targetKind],
            targetKind,
            percentage: numericPercent,
            categoryId: targetKind === 'EXPENSE_CATEGORY' ? categoryId : undefined,
            walletId: targetKind !== 'EXPENSE_CATEGORY' ? walletId : undefined,
            iconKey,
            colorHex,
          });
        }}
        className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 sm:p-6 space-y-4 max-h-[90vh] overflow-y-auto"
      >
        <div className="flex items-center justify-between">
          <h3 className="text-lg font-bold text-slate-900">
            {initialAllocation ? 'Ubah Pos Anggaran' : 'Tambah Pos Anggaran'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="text-xs font-semibold text-slate-500 hover:text-slate-800 px-2 py-1"
          >
            Tutup
          </button>
        </div>

        {/* Pilih Jenis Pos */}
        <div className="space-y-1.5">
          <p className="text-xs font-semibold text-slate-700">Jenis Pos Anggaran</p>
          <div className="grid grid-cols-3 gap-2">
            {(['EXPENSE_CATEGORY', 'SAVINGS', 'INVESTMENT'] as BudgetTargetKind[]).map((kind) => (
              <button
                key={kind}
                type="button"
                onClick={() => handleKindChange(kind)}
                className={`min-h-[40px] px-2 rounded-xl border text-xs font-semibold transition-colors ${
                  targetKind === kind
                    ? 'bg-emerald-700 text-white border-emerald-700'
                    : 'bg-white text-slate-700 border-slate-200 hover:bg-slate-50'
                }`}
              >
                {KIND_LABELS[kind]}
              </button>
            ))}
          </div>
        </div>

        {/* Target Kategori / Dompet */}
        {targetKind === 'EXPENSE_CATEGORY' ? (
          <div className="bg-slate-50 border border-slate-200 rounded-2xl p-3 space-y-2.5">
            <CategoryDropdown
              label="Kategori Pengeluaran"
              placeholder="Pilih kategori pengeluaran"
              options={parentExpenseCategories}
              selectedId={parentCatId}
              onChange={(nextParent) => {
                setCategoryId(nextParent);
                const cat = categories.find((c) => c.id === nextParent);
                if (cat && !initialAllocation) {
                  setName(cat.name);
                  setIconKey(cat.iconKey);
                  setColorHex(cat.colorHex);
                }
              }}
            />
            {subOptions.length > 0 && (
              <CategoryDropdown
                label="Sub-Kategori Spesifik (Opsional)"
                placeholder="Semua Sub-Kategori"
                allowEmptyOptionLabel="Semua Sub-Kategori (Kategori Utama)"
                options={subOptions}
                selectedId={subCatId}
                onChange={(nextSub) => {
                  if (nextSub != null) {
                    setCategoryId(nextSub);
                    const sub = categories.find((c) => c.id === nextSub);
                    if (sub && !initialAllocation) {
                      setName(sub.name);
                      setIconKey(sub.iconKey);
                    }
                  } else {
                    setCategoryId(parentCatId);
                  }
                }}
              />
            )}
          </div>
        ) : (
          <div className="space-y-1.5">
            <label className="text-xs font-semibold text-slate-700 block">
              Dompet Tujuan {KIND_LABELS[targetKind]} (Opsional)
            </label>
            <select
              value={walletId ?? ''}
              onChange={(e) => setWalletId(e.target.value ? Number(e.target.value) : undefined)}
              className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
            >
              <option value="">
                Otomatis (semua dompet bertipe{' '}
                {targetKind === 'SAVINGS' ? 'Tabungan & Deposito' : 'Aset Investasi'})
              </option>
              {wallets.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>
            <p className="text-[11px] text-slate-500">
              Terhitung otomatis saat Anda melakukan Transfer ke dompet tujuan ini.
            </p>
          </div>
        )}

        <div>
          <label className="text-xs font-semibold text-slate-700 block mb-1">Nama Pos Anggaran</label>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Misal: Makan Harian, Belanja Bulanan, Tabungan"
            className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm"
            required
          />
        </div>

        {/* Persentase & Preview Nominal */}
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <label className="text-xs font-semibold text-slate-700">Persentase dari Gaji (%)</label>
            <span className="text-xs font-mono-num font-bold text-emerald-700">
              = {formatRupiah(previewAmount)}
            </span>
          </div>
          <div className="flex items-center gap-2">
            <input
              type="number"
              min={1}
              max={100}
              value={percentageText}
              onChange={(e) => setPercentageText(e.target.value)}
              className="w-24 min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num font-bold"
              required
            />
            <span className="text-sm font-semibold text-slate-600">%</span>
            {remainingAvailable > 0 && (
              <button
                type="button"
                onClick={() => setPercentageText(String(remainingAvailable))}
                className="ml-auto min-h-[36px] px-3 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-800 text-xs font-semibold"
              >
                Pakai Sisa ({remainingAvailable}%)
              </button>
            )}
          </div>
          <div className="flex flex-wrap gap-1.5">
            {[5, 10, 15, 20, 25, 30].map((preset) => (
              <button
                key={preset}
                type="button"
                onClick={() => setPercentageText(String(preset))}
                className={`min-h-[32px] px-2.5 rounded-lg border text-xs font-mono-num font-semibold ${
                  numericPercent === preset
                    ? 'bg-emerald-700 text-white border-emerald-700'
                    : 'bg-slate-50 text-slate-700 border-slate-200 hover:bg-slate-100'
                }`}
              >
                {preset}%
              </button>
            ))}
          </div>
          {otherPercent + numericPercent > 100 && (
            <p className="text-xs text-rose-700">
              Perhatian: Total alokasi menjadi {otherPercent + numericPercent}% (melebihi 100%).
            </p>
          )}
        </div>

        {/* Ikon & Warna */}
        <div className="space-y-2">
          <p className="text-xs font-semibold text-slate-700">Ikon &amp; Warna</p>
          <div className="flex flex-wrap gap-1.5">
            {CATEGORY_ICON_OPTIONS.slice(0, 10).map((opt) => (
              <button
                key={opt.key}
                type="button"
                onClick={() => setIconKey(opt.key)}
                title={opt.label}
                style={{ color: iconKey === opt.key ? colorHex : '#475569' }}
                className={`h-9 w-9 rounded-lg border flex items-center justify-center ${
                  iconKey === opt.key ? 'border-emerald-700 bg-emerald-50' : 'border-slate-200 bg-white'
                }`}
              >
                <CategorySvgIcon iconKey={opt.key} size={16} />
              </button>
            ))}
          </div>
          <div className="flex flex-wrap gap-2 pt-1">
            {CATEGORY_COLOR_PALETTE.map((hex) => (
              <button
                key={hex}
                type="button"
                onClick={() => setColorHex(hex)}
                aria-label={`Pilih warna ${hex}`}
                style={{ backgroundColor: hex }}
                className={`h-7 w-7 rounded-full border-2 transition-transform ${
                  colorHex === hex ? 'border-slate-900 scale-110' : 'border-white'
                }`}
              />
            ))}
          </div>
        </div>

        <div className="flex justify-end gap-2 pt-2 border-t border-slate-100">
          <button
            type="button"
            onClick={onClose}
            className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm font-medium"
          >
            Batal
          </button>
          <button
            type="submit"
            disabled={numericPercent <= 0}
            className="min-h-[44px] px-5 rounded-xl bg-emerald-700 hover:bg-emerald-800 disabled:opacity-50 text-white text-sm font-semibold"
          >
            Simpan Pos
          </button>
        </div>
      </form>
    </div>
  );
};

const BudgetBasisSettingsModal: React.FC<{
  settings: BudgetSettings;
  categories: Category[];
  onClose: () => void;
  onSave: (next: BudgetSettings) => void;
}> = ({ settings, categories, onClose, onSave }) => {
  const incomeCategories = useMemo(
    () => categories.filter((c) => !c.parentId && c.kind === 'INCOME'),
    [categories]
  );
  const [salaryCategoryId, setSalaryCategoryId] = useState<number | null>(() =>
    resolveSalaryCategoryId(categories, settings.salaryCategoryId)
  );
  const [manualBaseText, setManualBaseText] = useState(
    settings.manualBaseSalaryIdr > 0 ? String(settings.manualBaseSalaryIdr) : ''
  );

  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const parsedBase = Number(manualBaseText.replace(/\D/g, '') || 0);
          onSave({
            ...settings,
            salaryCategoryId,
            manualBaseSalaryIdr: parsedBase,
          });
        }}
        className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 sm:p-6 space-y-4"
      >
        <div>
          <h3 className="text-lg font-bold text-slate-900">Pengaturan Siklus &amp; Basis Gaji</h3>
          <p className="text-xs text-slate-500 mt-1">
            Setiap kali Anda mencatat Pemasukan pada kategori pemicu di bawah, anggaran otomatis kereset untuk periode gaji baru.
          </p>
        </div>

        <CategoryDropdown
          label="Kategori Pemasukan Pemicu Reset (Gaji)"
          placeholder="Pilih kategori gaji"
          options={incomeCategories}
          selectedId={salaryCategoryId ?? undefined}
          onChange={(id) => setSalaryCategoryId(id ?? null)}
        />

        <div>
          <label className="text-xs font-semibold text-slate-700 block mb-1">
            Estimasi Basis Gaji (Jika Belum Ada Gaji di Periode Ini)
          </label>
          <RupiahInput
            value={manualBaseText}
            onChange={setManualBaseText}
            ariaLabel="Estimasi basis gaji"
            className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num focus:outline-none focus:border-emerald-700"
          />
          <p className="text-[11px] text-slate-500 mt-1">
            Begitu pemasukan Gaji dicatat, nominal anggaran otomatis mengikuti gaji yang diterima.
          </p>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm"
          >
            Batal
          </button>
          <button
            type="submit"
            className="min-h-[44px] px-5 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
          >
            Simpan
          </button>
        </div>
      </form>
    </div>
  );
};
