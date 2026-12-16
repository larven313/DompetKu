import React, { useMemo, useState } from 'react';
import {
  AddIcon,
  CloseIcon,
  DeleteOutlineIcon,
  LockIcon,
  RepeatIcon,
  SparklesIcon,
} from './Icons';
import { RupiahInput } from './RupiahInput';
import { WalletBrandBadge } from './WalletBrandBadge';
import { formatDateId, formatRupiah, fromDateInputValue, toDateInputValue } from '../lib/accounting';
import { presentTransactionNominal } from '../lib/nominalColors';
import {
  AppPreferences,
  Category,
  DebtItem,
  NotificationRuleItem,
  ProductCatalogItem,
  RecurringRule,
  SavingsGoalItem,
  Wallet,
} from '../types/finance';

export type DrawerModuleRoute =
  | 'categories'
  | 'recurring_goals'
  | 'debts'
  | 'catalog'
  | 'notifications'
  | 'import_export'
  | 'sample_data'
  | 'settings';

export const DRAWER_NAV_GROUPS: Array<{
  groupLabel: string;
  items: Array<{ key: DrawerModuleRoute; label: string; subtitle: string }>;
}> = [
  {
    groupLabel: 'Perencanaan & Pencatatan',
    items: [
      { key: 'categories', label: 'Kelola Kategori & Subkategori', subtitle: 'Tambah, ubah ikon/warna & hapus' },
      { key: 'recurring_goals', label: 'Tagihan Berulang & Target Tabungan', subtitle: 'Jadwal rutin & target dana' },
      { key: 'debts', label: 'Buku Utang & Piutang', subtitle: 'Cicilan bayar & terima pelunasan' },
    ],
  },
  {
    groupLabel: 'Otomatisasi & Katalog',
    items: [
      { key: 'catalog', label: 'Katalog Barcode Produk', subtitle: 'Daftar harga barang hasil scan' },
      { key: 'notifications', label: 'Otomatisasi & Parser Notifikasi', subtitle: 'Allowlist m-banking & uji regex' },
    ],
  },
  {
    groupLabel: 'Data & Sistem Lokal',
    items: [
      { key: 'import_export', label: 'Import & Export Data', subtitle: 'Backup AES-256-GCM, CSV, Excel & PDF' },
      { key: 'sample_data', label: 'Muat / Bersihkan Data Contoh', subtitle: 'Simulasi cepat dengan konfirmasi' },
      { key: 'settings', label: 'Pengaturan', subtitle: 'Siklus gajian, privasi, PIN & Summarize AI' },
    ],
  },
];

export const DompetKuDrawer: React.FC<{
  open: boolean;
  activeRoute: DrawerModuleRoute | null;
  draftCount: number;
  onClose: () => void;
  onSelectRoute: (route: DrawerModuleRoute) => void;
}> = ({ open, activeRoute, draftCount, onClose, onSelectRoute }) => {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex">
      <div
        onClick={onClose}
        className="fixed inset-0 bg-black/45 backdrop-blur-xs transition-opacity"
      />
      <aside className="relative z-10 w-[310px] max-w-[86vw] bg-white h-full border-r border-slate-200 flex flex-col shadow-2xl">
        <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <img
              src="/assets/aistudio/DompetKu__1__dbaa206b.png"
              alt="DompetKu"
              className="h-9 w-9 rounded-xl object-cover shrink-0 border border-slate-200"
            />
            <div className="min-w-0">
              <p className="text-base font-bold text-slate-900 truncate">DompetKu</p>
              <p className="text-[11px] text-slate-500">Offline-First · Penyimpanan Lokal</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Tutup menu"
            className="min-h-[40px] min-w-[40px] rounded-xl text-slate-500 hover:bg-slate-100 flex items-center justify-center"
          >
            <CloseIcon />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-5">
          {DRAWER_NAV_GROUPS.map((group) => (
            <div key={group.groupLabel} className="space-y-1">
              <p className="px-3 text-[11px] font-bold uppercase tracking-wider text-slate-400">
                {group.groupLabel}
              </p>
              {group.items.map((item) => {
                const active = activeRoute === item.key;
                return (
                  <button
                    key={item.key}
                    type="button"
                    onClick={() => {
                      onSelectRoute(item.key);
                      onClose();
                    }}
                    className={`w-full px-3 py-2.5 rounded-xl text-left transition-colors ${
                      active
                        ? 'bg-emerald-50 text-emerald-900'
                        : 'text-slate-700 hover:bg-slate-50'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className={`text-sm ${active ? 'font-bold text-emerald-900' : 'font-semibold text-slate-900'}`}>
                        {item.label}
                      </span>
                      {item.key === 'notifications' && draftCount > 0 && (
                        <span className="text-[11px] font-bold font-mono-num text-amber-700">
                          {draftCount} draft
                        </span>
                      )}
                    </div>
                    <p className="text-[11px] text-slate-500 mt-0.5">{item.subtitle}</p>
                  </button>
                );
              })}
            </div>
          ))}
        </nav>

        <div className="px-5 py-3 border-t border-slate-100 text-[11px] text-slate-500">
          Tanpa akun · Tanpa sinkronisasi cloud
        </div>
      </aside>
    </div>
  );
};

// --- 2. Tagihan Berulang & Target Tabungan ---
export const RecurringAndGoalsSection: React.FC<{
  recurringRules: RecurringRule[];
  savingsGoals: SavingsGoalItem[];
  wallets: Wallet[];
  hideBalances: boolean;
  onToggleRule: (ruleId: number, active: boolean) => void;
  onDeleteRule: (ruleId: number) => void;
  onRunDueRecurring: () => void;
  onOpenNewRecurringTx: () => void;
  onAddGoal: (goal: Omit<SavingsGoalItem, 'id'>) => void;
  onContributeGoal: (goalId: number, amountIdr: number, sourceWalletId: number) => void;
  onDeleteGoal: (goalId: number) => void;
}> = ({
  recurringRules,
  savingsGoals,
  wallets,
  hideBalances,
  onToggleRule,
  onDeleteRule,
  onRunDueRecurring,
  onOpenNewRecurringTx,
  onAddGoal,
  onContributeGoal,
  onDeleteGoal,
}) => {
  const [showGoalForm, setShowGoalForm] = useState(false);
  const [goalName, setGoalName] = useState('');
  const [goalTarget, setGoalTarget] = useState('');
  const [goalWalletId, setGoalWalletId] = useState<number | undefined>(undefined);
  const [goalDate, setGoalDate] = useState(() => toDateInputValue(Date.now() + 180 * 86_400_000));

  const [contributeTarget, setContributeTarget] = useState<SavingsGoalItem | null>(null);
  const [contributeAmount, setContributeAmount] = useState('');
  const [contributeWalletId, setContributeWalletId] = useState(wallets[0]?.id ?? 1);

  const mask = (v: number) => (hideBalances ? 'Rp••••••' : formatRupiah(v));

  return (
    <div className="space-y-6">
      <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Target Tabungan</h2>
            <p className="text-xs text-slate-500 mt-0.5">
              Pantau progres dana darurat, liburan, atau pembelian barang impian secara offline
            </p>
          </div>
          <button
            type="button"
            onClick={() => setShowGoalForm((p) => !p)}
            className="min-h-[42px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5"
          >
            <AddIcon size={15} />
            <span>Target Baru</span>
          </button>
        </div>

        {showGoalForm && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const targetAmt = Number(goalTarget.replace(/\D/g, '') || 0);
              if (!goalName.trim() || targetAmt <= 0) return;
              onAddGoal({
                name: goalName.trim(),
                targetAmountIdr: targetAmt,
                currentAmountIdr: 0,
                linkedWalletId: goalWalletId,
                targetDateMillis: fromDateInputValue(goalDate),
              });
              setGoalName('');
              setGoalTarget('');
              setShowGoalForm(false);
            }}
            className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3"
          >
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <input
                type="text"
                value={goalName}
                onChange={(e) => setGoalName(e.target.value)}
                placeholder="Nama target (misal: Dana Darurat)"
                className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
                required
              />
              <RupiahInput
                value={goalTarget}
                onChange={setGoalTarget}
                ariaLabel="Nominal target tabungan"
                placeholder="Target Rp..."
                className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num bg-white"
              />
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <select
                value={goalWalletId ?? ''}
                onChange={(e) => setGoalWalletId(e.target.value ? Number(e.target.value) : undefined)}
                className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              >
                <option value="">Dompet Penampung (Opsional)</option>
                {wallets.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name}
                  </option>
                ))}
              </select>
              <input
                type="date"
                value={goalDate}
                onChange={(e) => setGoalDate(e.target.value)}
                className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowGoalForm(false)}
                className="min-h-[38px] px-3 rounded-lg border border-slate-200 bg-white text-xs font-semibold"
              >
                Batal
              </button>
              <button
                type="submit"
                className="min-h-[38px] px-4 rounded-lg bg-emerald-700 text-white text-xs font-semibold"
              >
                Simpan Target
              </button>
            </div>
          </form>
        )}

        {savingsGoals.length === 0 ? (
          <p className="text-sm text-slate-500 py-3">Belum ada target tabungan.</p>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3.5">
            {savingsGoals.map((goal) => {
              const pct =
                goal.targetAmountIdr > 0
                  ? Math.min(100, Math.round((goal.currentAmountIdr / goal.targetAmountIdr) * 100))
                  : 0;
              const linkedWallet = wallets.find((w) => w.id === goal.linkedWalletId);
              return (
                <div
                  key={goal.id}
                  className="border border-slate-200 rounded-xl p-4 space-y-2.5"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <h3 className="text-sm font-bold text-slate-900 truncate">{goal.name}</h3>
                      <p className="text-xs text-slate-500">
                        {goal.targetDateMillis ? `Target ${formatDateId(goal.targetDateMillis)}` : 'Tanpa tenggat'}
                        {linkedWallet ? ` · ${linkedWallet.name}` : ''}
                      </p>
                    </div>
                    <span className="text-xs font-bold font-mono-num text-[#16A34A]">{pct}%</span>
                  </div>
                  <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                    <div
                      style={{ width: `${pct}%` }}
                      className="h-full rounded-full bg-[#16A34A]"
                    />
                  </div>
                  <div className="flex items-center justify-between text-xs font-mono-num">
                    <span className="font-semibold text-slate-800">{mask(goal.currentAmountIdr)}</span>
                    <span className="text-slate-500">dari {mask(goal.targetAmountIdr)}</span>
                  </div>
                  <div className="flex items-center justify-between gap-2 pt-1.5 border-t border-slate-100">
                    <button
                      type="button"
                      onClick={() => {
                        setContributeTarget(goal);
                        setContributeAmount('');
                      }}
                      className="text-xs font-semibold text-emerald-700 hover:underline min-h-[34px]"
                    >
                      + Setor Dana
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteGoal(goal.id)}
                      className="min-h-[34px] min-w-[34px] rounded-lg text-slate-400 hover:text-rose-700 flex items-center justify-center"
                      aria-label={`Hapus target ${goal.name}`}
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

      <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Tagihan &amp; Pemasukan Berulang</h2>
            <p className="text-xs text-slate-500">
              Jadwal otomatis gaji bulanan, listrik, internet, atau sewa tempat tinggal
            </p>
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={onOpenNewRecurringTx}
              className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
            >
              Buat Jadwal
            </button>
            <button
              type="button"
              onClick={onRunDueRecurring}
              className="min-h-[42px] px-4 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Cek Jatuh Tempo
            </button>
          </div>
        </div>

        {recurringRules.length === 0 ? (
          <p className="text-sm text-slate-500 py-3">
            Belum ada jadwal berulang. Centang "Transaksi Berulang?" saat mencatat transaksi baru.
          </p>
        ) : (
          <div className="divide-y divide-slate-100">
            {recurringRules.map((rule) => {
              const wallet = wallets.find((w) => w.id === rule.walletId);
              const nominal = presentTransactionNominal(rule.type, rule.amountIdr, rule.interestOrFeeIdr, hideBalances);
              return (
                <div key={rule.id} className="py-3 flex items-center justify-between gap-3">
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <span className="text-emerald-700">
                        <RepeatIcon />
                      </span>
                      <p className="text-sm font-semibold text-slate-900 truncate">{rule.title}</p>
                    </div>
                    <p className="text-xs text-slate-500 mt-0.5">
                      {wallet?.name ?? 'Dompet'} · Berikutnya {formatDateId(rule.nextDueAt)}
                    </p>
                  </div>
                  <div className="flex items-center gap-2.5 shrink-0">
                    <span className={`text-sm font-semibold font-mono-num ${nominal.colorClass}`}>
                      {nominal.formatted}
                    </span>
                    <input
                      type="checkbox"
                      checked={rule.isActive}
                      onChange={(e) => onToggleRule(rule.id, e.target.checked)}
                      className="h-4 w-4 accent-emerald-700"
                    />
                    <button
                      type="button"
                      onClick={() => onDeleteRule(rule.id)}
                      className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-lg text-slate-400 hover:text-rose-700"
                      aria-label="Hapus jadwal"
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

      {contributeTarget && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const amt = Number(contributeAmount.replace(/\D/g, '') || 0);
              if (amt <= 0) return;
              onContributeGoal(contributeTarget.id, amt, contributeWalletId);
              setContributeTarget(null);
            }}
            className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 space-y-4"
          >
            <h3 className="text-base font-bold text-slate-900">
              Setor ke {contributeTarget.name}
            </h3>
            <div>
              <label className="text-xs font-semibold text-slate-600 block mb-1">Dari Dompet</label>
              <select
                value={contributeWalletId}
                onChange={(e) => setContributeWalletId(Number(e.target.value))}
                className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              >
                {wallets.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name} ({formatRupiah(w.balanceIdr)})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="text-xs font-semibold text-slate-600 block mb-1">Nominal Setoran</label>
              <RupiahInput
                value={contributeAmount}
                onChange={setContributeAmount}
                ariaLabel="Nominal setoran target tabungan"
                className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setContributeTarget(null)}
                className="min-h-[42px] px-4 rounded-xl border border-slate-200 text-sm"
              >
                Batal
              </button>
              <button
                type="submit"
                className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
              >
                Simpan Setoran
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
};

// --- 3. Buku Utang & Piutang ---
export const DebtBookSection: React.FC<{
  debts: DebtItem[];
  wallets: Wallet[];
  hideBalances: boolean;
  onAddDebt: (item: Omit<DebtItem, 'id' | 'createdAt' | 'isSettled'>, walletId: number) => void;
  onSettlePayment: (debtId: number, amountIdr: number, feeIdr: number, walletId: number) => void;
  onDeleteDebt: (debtId: number) => void;
}> = ({ debts, wallets, hideBalances, onAddDebt, onSettlePayment, onDeleteDebt }) => {
  const [tab, setTab] = useState<'DEBT' | 'RECEIVABLE'>('DEBT');
  const [showAdd, setShowAdd] = useState(false);
  const [counterparty, setCounterparty] = useState('');
  const [principal, setPrincipal] = useState('');
  const [note, setNote] = useState('');
  const [walletId, setWalletId] = useState(wallets[0]?.id ?? 1);

  const [payTarget, setPayTarget] = useState<DebtItem | null>(null);
  const [payAmount, setPayAmount] = useState('');
  const [payFee, setPayFee] = useState('');
  const [payWalletId, setPayWalletId] = useState(wallets[0]?.id ?? 1);

  const list = useMemo(() => debts.filter((d) => d.direction === tab), [debts, tab]);
  const totalOutstanding = useMemo(
    () => list.filter((d) => !d.isSettled).reduce((s, d) => s + d.remainingPrincipalIdr, 0),
    [list]
  );

  return (
    <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-lg font-bold text-slate-900">Buku Utang &amp; Piutang</h1>
          <p className="text-xs text-slate-500">
            Total sisa {tab === 'DEBT' ? 'utang' : 'piutang'}:{' '}
            <span
              className={`font-bold font-mono-num ${
                tab === 'DEBT' ? 'text-[#DC2626]' : 'text-[#16A34A]'
              }`}
            >
              {hideBalances
                ? 'Rp••••••'
                : formatRupiah(tab === 'DEBT' ? -totalOutstanding : totalOutstanding, tab === 'RECEIVABLE' && totalOutstanding > 0)}
            </span>
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd((p) => !p)}
          className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5"
        >
          <AddIcon size={15} />
          <span>Catat {tab === 'DEBT' ? 'Utang' : 'Piutang'}</span>
        </button>
      </div>

      <div className="grid grid-cols-2 gap-1.5 bg-slate-100 p-1 rounded-xl max-w-sm">
        <button
          type="button"
          onClick={() => setTab('DEBT')}
          className={`min-h-[38px] rounded-lg text-xs font-semibold ${
            tab === 'DEBT' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600'
          }`}
        >
          Utang Saya
        </button>
        <button
          type="button"
          onClick={() => setTab('RECEIVABLE')}
          className={`min-h-[38px] rounded-lg text-xs font-semibold ${
            tab === 'RECEIVABLE' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600'
          }`}
        >
          Piutang (Dipinjam Orang)
        </button>
      </div>

      {showAdd && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            const amt = Number(principal.replace(/\D/g, '') || 0);
            if (!counterparty.trim() || amt <= 0) return;
            onAddDebt(
              {
                direction: tab,
                counterpartyName: counterparty.trim(),
                principalIdr: amt,
                remainingPrincipalIdr: amt,
                note: note.trim(),
              },
              walletId
            );
            setCounterparty('');
            setPrincipal('');
            setNote('');
            setShowAdd(false);
          }}
          className="bg-slate-50 border border-slate-200 rounded-xl p-4 space-y-3"
        >
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <input
              type="text"
              value={counterparty}
              onChange={(e) => setCounterparty(e.target.value)}
              placeholder={tab === 'DEBT' ? 'Nama pemberi pinjaman' : 'Nama peminjam'}
              className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              required
            />
            <RupiahInput
              value={principal}
              onChange={setPrincipal}
              ariaLabel="Nominal pokok"
              placeholder="Nominal Rp..."
              className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num bg-white"
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <select
              value={walletId}
              onChange={(e) => setWalletId(Number(e.target.value))}
              className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
            >
              {wallets.map((w) => (
                <option key={w.id} value={w.id}>
                  Dompet: {w.name}
                </option>
              ))}
            </select>
            <input
              type="text"
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="Keterangan (opsional)"
              className="min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowAdd(false)}
              className="min-h-[38px] px-3 rounded-lg border border-slate-200 bg-white text-xs font-semibold"
            >
              Batal
            </button>
            <button
              type="submit"
              className="min-h-[38px] px-4 rounded-lg bg-emerald-700 text-white text-xs font-semibold"
            >
              Simpan
            </button>
          </div>
        </form>
      )}

      {list.length === 0 ? (
        <p className="text-sm text-slate-500 py-4">
          Belum ada catatan {tab === 'DEBT' ? 'utang' : 'piutang'}.
        </p>
      ) : (
        <div className="divide-y divide-slate-100">
          {list.map((item) => {
            const nom = presentTransactionNominal(
              tab === 'DEBT' ? 'EXPENSE' : 'INCOME',
              item.remainingPrincipalIdr,
              0,
              hideBalances
            );
            return (
              <div key={item.id} className="py-3.5 flex flex-wrap items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-sm font-bold text-slate-900">
                    {item.counterpartyName}{' '}
                    {item.isSettled && (
                      <span className="text-xs font-semibold text-[#16A34A]">· Lunas</span>
                    )}
                  </p>
                  <p className="text-xs text-slate-500">
                    Pokok {hideBalances ? 'Rp••••••' : formatRupiah(item.principalIdr)} ·{' '}
                    {formatDateId(item.createdAt)}
                    {item.note ? ` · ${item.note}` : ''}
                  </p>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <span className={`text-sm font-bold font-mono-num ${nom.colorClass}`}>
                    {item.isSettled ? 'Rp0' : nom.formatted}
                  </span>
                  {!item.isSettled && (
                    <button
                      type="button"
                      onClick={() => {
                        setPayTarget(item);
                        setPayAmount(String(item.remainingPrincipalIdr));
                        setPayFee('');
                      }}
                      className="min-h-[36px] px-3 rounded-lg bg-emerald-50 hover:bg-emerald-100 text-emerald-800 text-xs font-semibold"
                    >
                      {tab === 'DEBT' ? 'Bayar' : 'Terima'}
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => onDeleteDebt(item.id)}
                    aria-label="Hapus catatan"
                    className="min-h-[36px] min-w-[36px] rounded-lg text-slate-400 hover:text-rose-700 flex items-center justify-center"
                  >
                    <DeleteOutlineIcon />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {payTarget && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              const amt = Number(payAmount.replace(/\D/g, '') || 0);
              const fee = Number(payFee.replace(/\D/g, '') || 0);
              if (amt <= 0) return;
              onSettlePayment(payTarget.id, Math.min(amt, payTarget.remainingPrincipalIdr), fee, payWalletId);
              setPayTarget(null);
            }}
            className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 space-y-4"
          >
            <h3 className="text-base font-bold text-slate-900">
              {payTarget.direction === 'DEBT' ? 'Bayar Cicilan Utang' : 'Terima Pelunasan Piutang'} —{' '}
              {payTarget.counterpartyName}
            </h3>
            <div>
              <label className="text-xs font-semibold text-slate-600 block mb-1">Dompet</label>
              <select
                value={payWalletId}
                onChange={(e) => setPayWalletId(Number(e.target.value))}
                className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
              >
                {wallets.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.name} ({formatRupiah(w.balanceIdr)})
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="text-xs font-semibold text-slate-600 block mb-1">Nominal Pokok</label>
              <RupiahInput
                value={payAmount}
                onChange={setPayAmount}
                ariaLabel="Nominal pembayaran"
                className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
              />
            </div>
            {payTarget.direction === 'DEBT' && (
              <div>
                <label className="text-xs font-semibold text-slate-600 block mb-1">
                  Bunga / Biaya Admin (opsional)
                </label>
                <RupiahInput
                  value={payFee}
                  onChange={setPayFee}
                  ariaLabel="Bunga atau biaya admin"
                  className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm font-mono-num"
                />
              </div>
            )}
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPayTarget(null)}
                className="min-h-[42px] px-4 rounded-xl border border-slate-200 text-sm"
              >
                Batal
              </button>
              <button
                type="submit"
                className="min-h-[42px] px-4 rounded-xl bg-emerald-700 text-white text-sm font-semibold"
              >
                Konfirmasi
              </button>
            </div>
          </form>
        </div>
      )}
    </section>
  );
};

// --- 4. Katalog Barcode Produk ---
export const ProductCatalogSection: React.FC<{
  items: ProductCatalogItem[];
  onAddProduct: (item: Omit<ProductCatalogItem, 'id'>) => void;
  onDeleteProduct: (id: number) => void;
}> = ({ items, onAddProduct, onDeleteProduct }) => {
  const [query, setQuery] = useState('');
  const [barcode, setBarcode] = useState('');
  const [name, setName] = useState('');
  const [price, setPrice] = useState('');
  const [unit, setUnit] = useState('pcs');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return items;
    return items.filter(
      (i) => i.productName.toLowerCase().includes(q) || i.barcode.toLowerCase().includes(q)
    );
  }, [items, query]);

  return (
    <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-4">
      <div>
        <h1 className="text-lg font-bold text-slate-900">Katalog Barcode Produk</h1>
        <p className="text-xs text-slate-500 mt-0.5">
          Daftar harga barang lokal hasil scan struk untuk mempercepat pencatatan belanja
        </p>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          const p = Number(price.replace(/\D/g, '') || 0);
          if (!barcode.trim() || !name.trim() || p <= 0) return;
          onAddProduct({
            barcode: barcode.trim(),
            productName: name.trim(),
            lastPriceIdr: p,
            unitLabel: unit.trim() || 'pcs',
          });
          setBarcode('');
          setName('');
          setPrice('');
        }}
        className="grid grid-cols-1 sm:grid-cols-12 gap-2.5 bg-slate-50 border border-slate-200 rounded-xl p-3.5"
      >
        <input
          type="text"
          value={barcode}
          onChange={(e) => setBarcode(e.target.value)}
          placeholder="Kode Barcode"
          className="sm:col-span-3 min-h-[42px] px-3 rounded-xl border border-slate-200 text-xs font-mono-num bg-white"
          required
        />
        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="Nama barang"
          className="sm:col-span-4 min-h-[42px] px-3 rounded-xl border border-slate-200 text-xs bg-white"
          required
        />
        <RupiahInput
          value={price}
          onChange={setPrice}
          ariaLabel="Harga barang"
          placeholder="Harga Rp"
          className="sm:col-span-3 min-h-[42px] px-3 rounded-xl border border-slate-200 text-xs font-mono-num bg-white"
        />
        <button
          type="submit"
          className="sm:col-span-2 min-h-[42px] px-3 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
        >
          Tambah
        </button>
      </form>

      <input
        type="text"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="Cari nama barang atau kode barcode..."
        className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm"
      />

      {filtered.length === 0 ? (
        <p className="text-sm text-slate-500 py-3">Belum ada produk dalam katalog.</p>
      ) : (
        <div className="divide-y divide-slate-100">
          {filtered.map((item) => (
            <div key={item.id} className="py-3 flex items-center justify-between gap-3">
              <div className="min-w-0">
                <p className="text-sm font-semibold text-slate-900 truncate">{item.productName}</p>
                <p className="text-xs text-slate-500 font-mono-num">
                  {item.barcode} · per {item.unitLabel}
                </p>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <span className="text-sm font-bold font-mono-num text-slate-900">
                  {formatRupiah(item.lastPriceIdr)}
                </span>
                <button
                  type="button"
                  onClick={() => onDeleteProduct(item.id)}
                  className="min-h-[36px] min-w-[36px] rounded-lg text-slate-400 hover:text-rose-700 flex items-center justify-center"
                  aria-label="Hapus produk"
                >
                  <DeleteOutlineIcon />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </section>
  );
};

// --- 5. Otomatisasi & Parser Notifikasi (Allowlist + Live Regex Tester) ---
export const NotificationParserSection: React.FC<{
  rules: NotificationRuleItem[];
  wallets: Wallet[];
  onToggleRule: (id: number, enabled: boolean) => void;
  onAddRule: (rule: Omit<NotificationRuleItem, 'id'>) => void;
  onDeleteRule: (id: number) => void;
  onCreateDraftFromTest: (amountIdr: number, note: string, walletId: number, direction: 'EXPENSE' | 'INCOME') => void;
}> = ({ rules, wallets, onToggleRule, onAddRule, onDeleteRule, onCreateDraftFromTest }) => {
  const [sampleText, setSampleText] = useState(
    'Pembayaran QRIS sebesar Rp65.000 di Warung Mbak Yanti berhasil dari BCA Mobile.'
  );
  const [testRuleId, setTestRuleId] = useState<number>(rules[0]?.id ?? 0);
  const [ruleName, setRuleName] = useState('');
  const [pkgName, setPkgName] = useState('com.bca');
  const [regexStr, setRegexStr] = useState('Rp\\s*([\\d.,]+)');

  const activeRule = rules.find((r) => r.id === testRuleId) ?? rules[0];

  const parseResult = useMemo(() => {
    if (!activeRule || !sampleText.trim()) return null;
    try {
      const re = new RegExp(activeRule.amountRegex, 'i');
      const m = sampleText.match(re);
      if (!m || !m[1]) return { ok: false as const, message: 'Pola nominal tidak cocok pada teks contoh.' };
      const cleanDigits = m[1].replace(/[.,]\d{2}$/, '').replace(/\D/g, '');
      const amountIdr = Number(cleanDigits || 0);
      if (amountIdr <= 0) return { ok: false as const, message: 'Nominal terbaca Rp0.' };
      return { ok: true as const, amountIdr, matchedText: m[0] };
    } catch {
      return { ok: false as const, message: 'Pola regex tidak valid.' };
    }
  }, [activeRule, sampleText]);

  return (
    <div className="space-y-6">
      <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-4">
        <div>
          <h1 className="text-lg font-bold text-slate-900">Allowlist Parser Notifikasi M-Banking &amp; E-Wallet</h1>
          <p className="text-xs text-slate-500 mt-0.5">
            Hanya notifikasi dari aplikasi yang diaktifkan di bawah ini yang diproses lokal menjadi draft transaksi
          </p>
        </div>

        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!ruleName.trim() || !pkgName.trim()) return;
            onAddRule({
              ruleName: ruleName.trim(),
              packageName: pkgName.trim(),
              mode: 'DRAFT_QUEUE',
              direction: 'EXPENSE',
              amountRegex: regexStr.trim() || 'Rp\\s*([\\d.,]+)',
              merchantRegex: '',
              defaultWalletId: wallets[0]?.id ?? 1,
              isEnabled: true,
            });
            setRuleName('');
          }}
          className="grid grid-cols-1 sm:grid-cols-12 gap-2.5 bg-slate-50 border border-slate-200 rounded-xl p-3.5"
        >
          <input
            type="text"
            value={ruleName}
            onChange={(e) => setRuleName(e.target.value)}
            placeholder="Nama aturan (misal: QRIS Livin)"
            className="sm:col-span-4 min-h-[40px] px-3 rounded-xl border border-slate-200 text-xs bg-white"
            required
          />
          <input
            type="text"
            value={pkgName}
            onChange={(e) => setPkgName(e.target.value)}
            placeholder="Package Android (com.bca)"
            className="sm:col-span-4 min-h-[40px] px-3 rounded-xl border border-slate-200 text-xs font-mono-num bg-white"
            required
          />
          <input
            type="text"
            value={regexStr}
            onChange={(e) => setRegexStr(e.target.value)}
            placeholder="Regex nominal"
            className="sm:col-span-2 min-h-[40px] px-2.5 rounded-xl border border-slate-200 text-xs font-mono-num bg-white"
          />
          <button
            type="submit"
            className="sm:col-span-2 min-h-[40px] px-3 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
          >
            Tambah
          </button>
        </form>

        <div className="divide-y divide-slate-100">
          {rules.map((r) => {
            const w = wallets.find((x) => x.id === r.defaultWalletId);
            return (
              <div key={r.id} className="py-3 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-slate-900">{r.ruleName}</p>
                  <p className="text-xs text-slate-500 font-mono-num truncate">
                    {r.packageName} · {r.mode === 'DRAFT_QUEUE' ? 'Antrean Draft' : 'Catat Langsung'} ·{' '}
                    {w?.name ?? 'Dompet'}
                  </p>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  <input
                    type="checkbox"
                    checked={r.isEnabled}
                    onChange={(e) => onToggleRule(r.id, e.target.checked)}
                    className="h-4 w-4 accent-emerald-700"
                  />
                  <button
                    type="button"
                    onClick={() => onDeleteRule(r.id)}
                    className="min-h-[34px] min-w-[34px] rounded-lg text-slate-400 hover:text-rose-700 flex items-center justify-center"
                    aria-label="Hapus aturan"
                  >
                    <DeleteOutlineIcon />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </section>

      <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-3.5">
        <h2 className="text-base font-bold text-slate-900">Uji Pola Regex Notifikasi</h2>
        {rules.length > 0 && (
          <select
            value={activeRule?.id ?? ''}
            onChange={(e) => setTestRuleId(Number(e.target.value))}
            className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
          >
            {rules.map((r) => (
              <option key={r.id} value={r.id}>
                {r.ruleName} ({r.amountRegex})
              </option>
            ))}
          </select>
        )}
        <textarea
          value={sampleText}
          onChange={(e) => setSampleText(e.target.value)}
          rows={3}
          placeholder="Tempel teks notifikasi m-banking atau e-wallet..."
          className="w-full p-3 rounded-xl border border-slate-200 text-sm focus:outline-none focus:border-emerald-700"
        />
        {parseResult && (
          <div
            className={`rounded-xl px-4 py-3 flex flex-wrap items-center justify-between gap-3 ${
              parseResult.ok ? 'bg-emerald-50 border border-emerald-200' : 'bg-rose-50 border border-rose-200'
            }`}
          >
            <div className="text-xs">
              {parseResult.ok ? (
                <>
                  <p className="font-bold text-emerald-900">
                    Cocok! Nominal terbaca:{' '}
                    <span className="font-mono-num">{formatRupiah(parseResult.amountIdr)}</span>
                  </p>
                  <p className="text-emerald-700 mt-0.5">Potongan teks: {parseResult.matchedText}</p>
                </>
              ) : (
                <p className="font-semibold text-rose-800">{parseResult.message}</p>
              )}
            </div>
            {parseResult.ok && activeRule && (
              <button
                type="button"
                onClick={() =>
                  onCreateDraftFromTest(
                    parseResult.amountIdr,
                    sampleText.trim().slice(0, 72),
                    activeRule.defaultWalletId,
                    activeRule.direction === 'INCOME' ? 'INCOME' : 'EXPENSE'
                  )
                }
                className="min-h-[38px] px-3.5 rounded-xl bg-emerald-700 text-white text-xs font-semibold"
              >
                Kirim ke Antrean Draft
              </button>
            )}
          </div>
        )}
      </section>
    </div>
  );
};

// --- 8. Pengaturan Aplikasi (Siklus Gajian, Keamanan PIN, Privasi & Jadwal Summarize AI) ---
export const AppSettingsSection: React.FC<{
  preferences: AppPreferences;
  wallets: Wallet[];
  onUpdatePreferences: (patch: Partial<AppPreferences>) => void;
  onRefreshAiSummaryNow: () => void;
  onOpenLockPreview: () => void;
}> = ({
  preferences,
  wallets,
  onUpdatePreferences,
  onRefreshAiSummaryNow,
  onOpenLockPreview,
}) => (
  <div className="space-y-6">
    <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-5">
      <div>
        <h1 className="text-lg font-bold text-slate-900">Pengaturan DompetKu</h1>
        <p className="text-xs text-slate-500 mt-0.5">
          Konfigurasi siklus gajian, dompet utama, keamanan lokal, dan jadwal Summarize AI
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div>
          <label className="text-xs font-semibold text-slate-700 block mb-1.5">
            Tanggal Awal Siklus Gajian
          </label>
          <select
            value={preferences.cycleStartDay}
            onChange={(e) => onUpdatePreferences({ cycleStartDay: Number(e.target.value) })}
            className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
          >
            {Array.from({ length: 28 }, (_, i) => i + 1).map((day) => (
              <option key={day} value={day}>
                Tanggal {day} setiap bulan
              </option>
            ))}
          </select>
        </div>

        <div>
          <label className="text-xs font-semibold text-slate-700 block mb-1.5">Mata Uang Utama</label>
          <select
            value={preferences.primaryCurrency}
            onChange={(e) => onUpdatePreferences({ primaryCurrency: e.target.value })}
            className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm bg-white"
          >
            <option value="IDR">IDR — Rupiah Indonesia (Rp)</option>
          </select>
        </div>

        <div className="sm:col-span-2">
          <label className="text-xs font-semibold text-slate-700 block mb-1.5">
            Dompet Default Saat Tambah Transaksi
          </label>
          <div className="flex flex-wrap gap-2">
            {wallets.map((w) => {
              const active = preferences.defaultWalletId === w.id;
              return (
                <button
                  key={w.id}
                  type="button"
                  onClick={() => onUpdatePreferences({ defaultWalletId: w.id })}
                  className={`min-h-[44px] px-3 rounded-xl border flex items-center gap-2 text-xs font-semibold transition-colors ${
                    active
                      ? 'border-emerald-700 bg-emerald-50 text-emerald-900'
                      : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  <WalletBrandBadge name={w.name} type={w.type} iconKey={w.iconKey} size={24} />
                  <span>{w.name}</span>
                </button>
              );
            })}
          </div>
        </div>
      </div>

      <div className="divide-y divide-slate-100 border-t border-slate-100 pt-2">
        <label className="py-3 flex items-center justify-between gap-4 cursor-pointer">
          <div>
            <span className="text-sm font-semibold text-slate-900 block">Mode Privasi Saldo</span>
            <span className="text-xs text-slate-500">
              Sembunyikan seluruh nominal saldo dan transaksi sebagai Rp••••••
            </span>
          </div>
          <input
            type="checkbox"
            checked={preferences.hideBalances}
            onChange={(e) => onUpdatePreferences({ hideBalances: e.target.checked })}
            className="h-5 w-5 accent-emerald-700"
          />
        </label>

        <div className="py-3 flex items-center justify-between gap-4">
          <div>
            <span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5">
              <LockIcon />
              <span>Kunci Aplikasi (PIN &amp; Biometrik)</span>
            </span>
            <span className="text-xs text-slate-500 block mt-0.5">
              Aktifkan layar kunci PIN saat membuka DompetKu
            </span>
          </div>
          <div className="flex items-center gap-2">
            {preferences.appLockEnabled && (
              <button
                type="button"
                onClick={onOpenLockPreview}
                className="min-h-[34px] px-2.5 rounded-lg border border-slate-200 text-xs font-semibold text-slate-700"
              >
                Uji Kunci
              </button>
            )}
            <input
              type="checkbox"
              checked={preferences.appLockEnabled}
              onChange={(e) => onUpdatePreferences({ appLockEnabled: e.target.checked })}
              className="h-5 w-5 accent-emerald-700"
            />
          </div>
        </div>

        <div className="py-3 flex items-center justify-between gap-4">
          <div>
            <span className="text-sm font-semibold text-slate-900 flex items-center gap-1.5">
              <SparklesIcon />
              <span>Summarize AI Otomatis Setiap Hari (00:00)</span>
            </span>
            <span className="text-xs text-slate-500 block mt-0.5">
              Menyegarkan ringkasan harian secara lokal dengan cache otomatis agar tidak berulang di hari yang sama
            </span>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onRefreshAiSummaryNow}
              className="min-h-[34px] px-3 rounded-lg bg-emerald-50 text-emerald-800 text-xs font-semibold hover:bg-emerald-100"
            >
              Segarkan
            </button>
            <input
              type="checkbox"
              checked={preferences.aiAutoDailyEnabled ?? true}
              onChange={(e) => onUpdatePreferences({ aiAutoDailyEnabled: e.target.checked })}
              className="h-5 w-5 accent-emerald-700"
            />
          </div>
        </div>
      </div>
    </section>
  </div>
);
