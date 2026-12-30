import React, { useMemo, useState } from 'react';
import { AddIcon, DeleteOutlineIcon } from './Icons';
import {
  BulkDeleteConfirmModal,
  BulkSelectionBar,
  SelectableContainer,
  SelectionCheckIndicator,
  useMultiSelect,
} from './BulkSelectionBar';
import { RupiahInput } from './RupiahInput';
import { formatDateId, formatRupiah } from '../lib/accounting';
import { Category, Transaction, TripPlan } from '../types/finance';

function toDateTimeLocalValue(ms: number): string {
  const d = new Date(ms);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

function formatDateTimeId(ms: number): string {
  const d = new Date(ms);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${formatDateId(ms)}, ${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export const TripsSection: React.FC<{
  trips: TripPlan[];
  transactions: Transaction[];
  categories: Category[];
  hideBalances: boolean;
  onSaveTrip: (trip: Omit<TripPlan, 'id' | 'createdAt'>, existingId?: number) => void;
  onDeleteTrips: (ids: number[]) => void;
}> = ({ trips, transactions, categories, hideBalances, onSaveTrip, onDeleteTrips }) => {
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState<TripPlan | null>(null);
  const [name, setName] = useState('');
  const [startStr, setStartStr] = useState(() => toDateTimeLocalValue(Date.now()));
  const [endStr, setEndStr] = useState(() => toDateTimeLocalValue(Date.now() + 3 * 86_400_000));
  const [budgetStr, setBudgetStr] = useState('');
  const [note, setNote] = useState('');
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [confirmDelete, setConfirmDelete] = useState(false);

  const visibleIds = useMemo(() => trips.map((t) => t.id), [trips]);
  const selection = useMultiSelect(visibleIds);

  const mask = (v: number) => (hideBalances ? 'Rp••••••' : formatRupiah(v));

  const openEditor = (trip?: TripPlan) => {
    if (trip) {
      setEditing(trip);
      setName(trip.name);
      setStartStr(toDateTimeLocalValue(trip.startAtMillis));
      setEndStr(toDateTimeLocalValue(trip.endAtMillis));
      setBudgetStr(trip.budgetIdr > 0 ? String(trip.budgetIdr) : '');
      setNote(trip.note);
    } else {
      setEditing(null);
      setName('');
      const now = Date.now();
      setStartStr(toDateTimeLocalValue(now));
      setEndStr(toDateTimeLocalValue(now + 3 * 86_400_000));
      setBudgetStr('');
      setNote('');
    }
    setShowForm(true);
  };

  const now = Date.now();

  return (
    <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-bold text-slate-900">Pengeluaran Liburan</h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Atur tanggal dan jam liburan. Pengeluaran di rentang tersebut otomatis terhitung di sini dan tetap tercatat di menu Transaksi.
          </p>
        </div>
        <div className="flex items-center gap-2">
          {trips.length > 0 && (
            <button
              type="button"
              onClick={selection.toggleManualMode}
              className={`min-h-[40px] px-3.5 rounded-xl border text-xs font-semibold ${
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
            onClick={() => openEditor()}
            className="min-h-[40px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5"
          >
            <AddIcon size={15} />
            <span>Tambah Liburan</span>
          </button>
        </div>
      </div>

      {selection.isSelectionMode && (
        <BulkSelectionBar
          selectedCount={selection.activeSelectedIds.length}
          allSelected={selection.allSelected}
          totalCount={visibleIds.length}
          itemLabel="liburan"
          onClear={selection.clearSelection}
          onToggleSelectAll={selection.toggleSelectAll}
          onDelete={() => setConfirmDelete(true)}
        />
      )}

      {showForm && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            const startMs = new Date(startStr).getTime();
            const endMs = new Date(endStr).getTime();
            if (!name.trim() || Number.isNaN(startMs) || Number.isNaN(endMs) || endMs < startMs) return;
            onSaveTrip(
              {
                name: name.trim(),
                startAtMillis: startMs,
                endAtMillis: endMs,
                budgetIdr: Number(budgetStr.replace(/\D/g, '') || 0),
                note: note.trim(),
              },
              editing?.id
            );
            setShowForm(false);
          }}
          className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3"
        >
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Nama liburan (mis. Bali Akhir Tahun)"
              className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              required
            />
            <RupiahInput
              value={budgetStr}
              onChange={setBudgetStr}
              ariaLabel="Anggaran liburan"
              placeholder="Anggaran opsional Rp..."
              className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num bg-white"
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label className="text-[11px] font-semibold text-slate-600 block mb-1">
                Mulai (Tanggal &amp; Jam)
              </label>
              <input
                type="datetime-local"
                value={startStr}
                onChange={(e) => setStartStr(e.target.value)}
                className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-xs bg-white"
                required
              />
            </div>
            <div>
              <label className="text-[11px] font-semibold text-slate-600 block mb-1">
                Selesai (Tanggal &amp; Jam)
              </label>
              <input
                type="datetime-local"
                value={endStr}
                onChange={(e) => setEndStr(e.target.value)}
                className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-xs bg-white"
                required
              />
            </div>
          </div>
          <input
            type="text"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Catatan (opsional)"
            className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowForm(false)}
              className="min-h-[38px] px-3 rounded-lg border border-slate-200 bg-white text-xs font-semibold"
            >
              Batal
            </button>
            <button
              type="submit"
              className="min-h-[38px] px-4 rounded-lg bg-emerald-700 text-white text-xs font-semibold"
            >
              Simpan Jadwal
            </button>
          </div>
        </form>
      )}

      {trips.length === 0 ? (
        <p className="text-sm text-slate-500 py-4">
          Belum ada jadwal liburan. Tambahkan jadwal untuk melacak seluruh biaya perjalanan otomatis.
        </p>
      ) : (
        <div className="space-y-3">
          {trips.map((trip) => {
            const matched = transactions.filter(
              (tx) =>
                !tx.deletedAt &&
                !tx.isDraft &&
                tx.type === 'EXPENSE' &&
                ((tx.occurredAt >= trip.startAtMillis && tx.occurredAt <= trip.endAtMillis) ||
                  tx.tripId === trip.id)
            );
            const totalSpent = matched.reduce((acc, tx) => acc + tx.amountIdr + tx.interestOrFeeIdr, 0);
            const pct = trip.budgetIdr > 0 ? Math.min(100, Math.round((totalSpent / trip.budgetIdr) * 100)) : 0;
            const statusLabel =
              now < trip.startAtMillis
                ? 'Akan Datang'
                : now <= trip.endAtMillis
                ? 'Sedang Berlangsung'
                : 'Selesai';
            const isSelected = selection.activeSelectedIds.includes(trip.id);
            const isExpanded = expandedId === trip.id;

            return (
              <SelectableContainer
                key={trip.id}
                isSelectionMode={selection.isSelectionMode}
                isSelected={isSelected}
                onLongPress={() => selection.enterAndToggle(trip.id)}
                onToggleSelect={() => selection.toggleItem(trip.id)}
                className={`border rounded-xl p-4 space-y-2.5 select-none transition-colors ${
                  isSelected
                    ? 'border-emerald-500 bg-emerald-50/70 ring-1 ring-emerald-500/30 cursor-pointer'
                    : 'border-slate-200 hover:border-slate-300'
                }`}
              >
                <div className="flex items-start justify-between gap-3">
                  <button
                    type="button"
                    onClick={() => {
                      if (!selection.isSelectionMode) setExpandedId(isExpanded ? null : trip.id);
                    }}
                    className="text-left min-w-0 flex-1"
                  >
                    <div className="flex items-center gap-2 flex-wrap">
                      <h3 className="text-sm font-bold text-slate-900">{trip.name}</h3>
                      <span
                        className={`text-[11px] font-semibold px-2 py-0.5 rounded-md ${
                          statusLabel === 'Sedang Berlangsung'
                            ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                            : 'bg-slate-100 text-slate-600'
                        }`}
                      >
                        {statusLabel}
                      </span>
                    </div>
                    <p className="text-xs text-slate-500 mt-0.5">
                      {formatDateTimeId(trip.startAtMillis)} — {formatDateTimeId(trip.endAtMillis)}
                    </p>
                  </button>
                  <div className="flex items-center gap-1.5 shrink-0">
                    {selection.isSelectionMode ? (
                      <SelectionCheckIndicator isSelected={isSelected} />
                    ) : (
                      <>
                        <button
                          type="button"
                          onClick={() => openEditor(trip)}
                          className="min-h-[34px] px-2.5 rounded-lg border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          Ubah
                        </button>
                        <button
                          type="button"
                          onClick={() => onDeleteTrips([trip.id])}
                          aria-label="Hapus liburan"
                          className="min-h-[34px] min-w-[34px] rounded-lg text-slate-400 hover:text-rose-700 flex items-center justify-center"
                        >
                          <DeleteOutlineIcon />
                        </button>
                      </>
                    )}
                  </div>
                </div>

                <div className="flex items-center justify-between text-xs">
                  <span className="text-slate-500">Total Terpakai ({matched.length} transaksi)</span>
                  <span className="font-bold font-mono-num text-[#DC2626]">{mask(totalSpent)}</span>
                </div>

                {trip.budgetIdr > 0 && (
                  <div className="space-y-1">
                    <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                      <div
                        style={{ width: `${pct}%` }}
                        className={`h-full rounded-full ${
                          totalSpent > trip.budgetIdr ? 'bg-[#DC2626]' : 'bg-emerald-700'
                        }`}
                      />
                    </div>
                    <p className="text-[11px] text-slate-500 font-mono-num">
                      Anggaran {mask(trip.budgetIdr)} · Sisa {mask(Math.max(0, trip.budgetIdr - totalSpent))}
                    </p>
                  </div>
                )}

                {isExpanded && (
                  <div className="pt-2.5 border-t border-slate-100 space-y-2">
                    {matched.length === 0 ? (
                      <p className="text-xs text-slate-500">Belum ada pengeluaran pada liburan ini.</p>
                    ) : (
                      matched
                        .sort((a, b) => b.occurredAt - a.occurredAt)
                        .map((tx) => {
                          const cat = categories.find((c) => c.id === tx.categoryId);
                          const isAuto =
                            tx.occurredAt >= trip.startAtMillis && tx.occurredAt <= trip.endAtMillis;
                          return (
                            <div key={tx.id} className="flex items-center justify-between gap-3 text-xs">
                              <div className="min-w-0">
                                <p className="font-semibold text-slate-800 truncate">
                                  {cat?.name || tx.note || 'Pengeluaran'}
                                </p>
                                <p className="text-[11px] text-slate-500">
                                  {formatDateTimeId(tx.occurredAt)} ·{' '}
                                  {isAuto ? 'Otomatis (Tanggal)' : 'Ditautkan Manual'}
                                </p>
                              </div>
                              <span className="font-bold font-mono-num text-[#DC2626] shrink-0">
                                {mask(tx.amountIdr + tx.interestOrFeeIdr)}
                              </span>
                            </div>
                          );
                        })
                    )}
                  </div>
                )}
              </SelectableContainer>
            );
          })}
        </div>
      )}

      <BulkDeleteConfirmModal
        open={confirmDelete && selection.activeSelectedIds.length > 0}
        title={`Hapus ${selection.activeSelectedIds.length} Jadwal Liburan?`}
        message="Jadwal liburan yang dipilih akan dihapus. Transaksi di riwayat utama tetap aman."
        count={selection.activeSelectedIds.length}
        onCancel={() => setConfirmDelete(false)}
        onConfirm={() => {
          onDeleteTrips(selection.activeSelectedIds);
          selection.clearSelection();
          setConfirmDelete(false);
        }}
      />
    </section>
  );
};
