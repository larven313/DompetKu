import React, { useMemo, useState } from 'react';
import {
  AiPeriodType,
  AiSummaryRecord,
  Category,
  Transaction,
} from '../types/finance';
import { CategorySvgIcon, SparklesIcon } from './Icons';
import {
  BudgetSummary,
  formatDateId,
  formatRupiah,
  fromDateInputValue,
  toDateInputValue,
} from '../lib/accounting';
import {
  answerLocalAiQuestion,
  formatAiUpdatedLabel,
  generateLocalAiSummary,
  resolveAiPeriodWindow,
} from '../lib/aiSummary';

export type AnalyticsPeriod = 'TODAY' | 'WEEK' | 'MONTH' | 'CYCLE' | 'ALL' | 'CUSTOM';
export type BarSeriesMode = 'BOTH' | 'EXPENSE' | 'INCOME';

export interface CategoryExpenseSlice {
  categoryId: number | null;
  name: string;
  iconKey: string;
  colorHex: string;
  amountIdr: number;
  percentage: number;
  transactionCount: number;
}

export interface DailyExpensePoint {
  dateKey: string;
  shortLabel: string;
  fullDateLabel: string;
  amountIdr: number;
  incomeIdr: number;
}

export interface ExpenseAnalyticsSummary {
  totalExpenseIdr: number;
  totalIncomeIdr: number;
  averageDailyExpenseIdr: number;
  averageDailyIncomeIdr: number;
  categorySlices: CategoryExpenseSlice[];
  dailyPoints: DailyExpensePoint[];
  topTransactions: Array<{ tx: Transaction; amountIdr: number }>;
}

const PERIOD_LABELS: Array<{ key: AnalyticsPeriod; label: string }> = [
  { key: 'TODAY', label: 'Hari Ini' },
  { key: 'WEEK', label: 'Minggu Ini' },
  { key: 'MONTH', label: 'Bulan Ini' },
  { key: 'CYCLE', label: 'Siklus' },
  { key: 'ALL', label: 'Semua' },
  { key: 'CUSTOM', label: 'Kustom' },
];

const BAR_SERIES_LABELS: Array<{ key: BarSeriesMode; label: string }> = [
  { key: 'BOTH', label: 'Keduanya' },
  { key: 'EXPENSE', label: 'Pengeluaran' },
  { key: 'INCOME', label: 'Pemasukan' },
];

function localDateKey(epochMillis: number): string {
  const d = new Date(epochMillis);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function shortDateLabel(dateKey: string): string {
  const [, m, d] = dateKey.split('-');
  return `${d}/${m}`;
}

export function computeExpenseAnalytics(
  transactions: Transaction[],
  categories: Category[],
  cycleStartMillis: number,
  cycleEndMillis: number,
  period: AnalyticsPeriod,
  customStartMs?: number,
  customEndMs?: number
): ExpenseAnalyticsSummary {
  const now = new Date();
  const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  const nowMs = Date.now();

  let startMs = cycleStartMillis;
  let endMs = Math.min(cycleEndMillis, nowMs);
  if (period === 'TODAY') {
    startMs = todayStart;
    endMs = nowMs;
  } else if (period === 'WEEK') {
    startMs = todayStart - 6 * 86_400_000;
    endMs = nowMs;
  } else if (period === 'MONTH') {
    startMs = new Date(now.getFullYear(), now.getMonth(), 1).getTime();
    endMs = nowMs;
  } else if (period === 'ALL') {
    const validDates = transactions.filter((t) => !t.deletedAt && !t.isDraft).map((t) => t.occurredAt);
    startMs = validDates.length > 0 ? Math.min(...validDates) : todayStart - 6 * 86_400_000;
    endMs = nowMs;
  } else if (period === 'CUSTOM' && customStartMs != null && customEndMs != null) {
    startMs = Math.min(customStartMs, customEndMs);
    endMs = Math.max(customStartMs, customEndMs);
  }

  const catMap = new Map(categories.map((c) => [c.id, c]));
  const posted = transactions.filter(
    (t) => !t.deletedAt && !t.isDraft && t.occurredAt >= startMs && t.occurredAt <= endMs
  );

  const sliceTotals = new Map<number | null, { amount: number; count: number }>();
  const dailyExpenseTotals = new Map<string, number>();
  const dailyIncomeTotals = new Map<string, number>();
  const topCandidates: Array<{ tx: Transaction; amountIdr: number }> = [];
  let totalExpenseIdr = 0;
  let totalIncomeIdr = 0;

  for (const tx of posted) {
    const dk = localDateKey(tx.occurredAt);
    if (tx.type === 'INCOME') {
      totalIncomeIdr += tx.amountIdr;
      dailyIncomeTotals.set(dk, (dailyIncomeTotals.get(dk) ?? 0) + tx.amountIdr);
    } else if (tx.type === 'EXPENSE') {
      const amt = tx.amountIdr + tx.interestOrFeeIdr;
      totalExpenseIdr += amt;
      topCandidates.push({ tx, amountIdr: amt });
      dailyExpenseTotals.set(dk, (dailyExpenseTotals.get(dk) ?? 0) + amt);

      if (tx.splits.length > 0) {
        const seenParents = new Set<number | null>();
        for (const sp of tx.splits) {
          const spCat = catMap.get(sp.categoryId);
          const parentId = spCat?.parentId ?? sp.categoryId;
          const prev = sliceTotals.get(parentId) ?? { amount: 0, count: 0 };
          sliceTotals.set(parentId, {
            amount: prev.amount + sp.amountIdr,
            count: prev.count + (seenParents.has(parentId) ? 0 : 1),
          });
          seenParents.add(parentId);
        }
      } else {
        const parentId = tx.categoryId != null ? (catMap.get(tx.categoryId)?.parentId ?? tx.categoryId) : null;
        const prev = sliceTotals.get(parentId) ?? { amount: 0, count: 0 };
        sliceTotals.set(parentId, { amount: prev.amount + amt, count: prev.count + 1 });
      }
    } else if ((tx.type === 'TRANSFER' || tx.type === 'DEBT_REPAY') && tx.interestOrFeeIdr > 0) {
      totalExpenseIdr += tx.interestOrFeeIdr;
      dailyExpenseTotals.set(dk, (dailyExpenseTotals.get(dk) ?? 0) + tx.interestOrFeeIdr);
      const feeCat = categories.find((c) => c.kind === 'DEBT_FEE');
      const key = feeCat?.id ?? -1;
      const prev = sliceTotals.get(key) ?? { amount: 0, count: 0 };
      sliceTotals.set(key, { amount: prev.amount + tx.interestOrFeeIdr, count: prev.count + 1 });
    }
  }

  const categorySlices: CategoryExpenseSlice[] = Array.from(sliceTotals.entries())
    .map(([catId, info]) => {
      const cat = catId != null ? catMap.get(catId) : undefined;
      return {
        categoryId: catId,
        name: cat?.name ?? (catId === -1 ? 'Biaya Admin' : 'Lainnya'),
        iconKey: cat?.iconKey ?? 'category',
        colorHex: cat?.colorHex ?? '#64748B',
        amountIdr: info.amount,
        percentage: totalExpenseIdr > 0 ? (info.amount / totalExpenseIdr) * 100 : 0,
        transactionCount: info.count,
      };
    })
    .sort((a, b) => b.amountIdr - a.amountIdr);

  const daySpan = Math.max(1, Math.min(31, Math.ceil((endMs - startMs) / 86_400_000) + 1));
  const dailyPoints: DailyExpensePoint[] = [];
  const cursor = new Date(endMs);
  cursor.setHours(12, 0, 0, 0);
  for (let i = daySpan - 1; i >= 0; i--) {
    const d = new Date(cursor.getTime() - i * 86_400_000);
    const dk = localDateKey(d.getTime());
    dailyPoints.push({
      dateKey: dk,
      shortLabel: shortDateLabel(dk),
      fullDateLabel: formatDateId(d.getTime()),
      amountIdr: dailyExpenseTotals.get(dk) ?? 0,
      incomeIdr: dailyIncomeTotals.get(dk) ?? 0,
    });
  }

  const averageDailyExpenseIdr =
    dailyPoints.length > 0 ? Math.trunc(totalExpenseIdr / dailyPoints.length) : totalExpenseIdr;
  const averageDailyIncomeIdr =
    dailyPoints.length > 0 ? Math.trunc(totalIncomeIdr / dailyPoints.length) : totalIncomeIdr;

  const topTransactions = topCandidates.sort((a, b) => b.amountIdr - a.amountIdr).slice(0, 5);

  return {
    totalExpenseIdr,
    totalIncomeIdr,
    averageDailyExpenseIdr,
    averageDailyIncomeIdr,
    categorySlices,
    dailyPoints,
    topTransactions,
  };
}

function compactRp(amountIdr: number): string {
  if (amountIdr >= 1_000_000_000) return `Rp${(amountIdr / 1_000_000_000).toFixed(1)}M`;
  if (amountIdr >= 1_000_000) return `Rp${(amountIdr / 1_000_000).toFixed(1)}jt`;
  if (amountIdr >= 1_000) return `Rp${Math.round(amountIdr / 1_000)}rb`;
  return `Rp${amountIdr}`;
}

function polarToCartesian(cx: number, cy: number, r: number, angleDeg: number) {
  const rad = (angleDeg * Math.PI) / 180;
  return {
    x: cx + r * Math.cos(rad),
    y: cy + r * Math.sin(rad),
  };
}

function describeAnnularSlicePath(
  cx: number,
  cy: number,
  innerR: number,
  outerR: number,
  startDeg: number,
  endDeg: number
): string {
  const p1 = polarToCartesian(cx, cy, outerR, startDeg);
  const p2 = polarToCartesian(cx, cy, outerR, endDeg);
  const p3 = polarToCartesian(cx, cy, innerR, endDeg);
  const p4 = polarToCartesian(cx, cy, innerR, startDeg);
  const largeArc = endDeg - startDeg > 180 ? 1 : 0;

  return [
    `M ${p1.x.toFixed(2)} ${p1.y.toFixed(2)}`,
    `A ${outerR.toFixed(2)} ${outerR.toFixed(2)} 0 ${largeArc} 1 ${p2.x.toFixed(2)} ${p2.y.toFixed(2)}`,
    `L ${p3.x.toFixed(2)} ${p3.y.toFixed(2)}`,
    `A ${innerR.toFixed(2)} ${innerR.toFixed(2)} 0 ${largeArc} 0 ${p4.x.toFixed(2)} ${p4.y.toFixed(2)}`,
    'Z',
  ].join(' ');
}

const SvgDonutChart: React.FC<{
  slices: CategoryExpenseSlice[];
  totalAmountIdr: number;
  hideBalances: boolean;
  selectedIdx: number | null;
  onSelectIdx?: (idx: number | null) => void;
  minLabelDegrees?: number;
  size?: number;
}> = ({
  slices,
  totalAmountIdr,
  hideBalances,
  selectedIdx,
  onSelectIdx,
  minLabelDegrees = 18,
  size = 132,
}) => {
  const cx = size / 2;
  const cy = size / 2;
  const pad = 4;
  const outerR = size / 2 - pad;
  const ringThickness = size * 0.23;
  const innerR = outerR - ringThickness;
  const labelRadius = (outerR + innerR) / 2;
  const activeSlice = selectedIdx != null ? slices[selectedIdx] : undefined;

  let currentAngle = -90;
  const computedSlices = slices.map((slice, idx) => {
    const rawSweep = totalAmountIdr > 0 ? (slice.amountIdr / totalAmountIdr) * 360 : 0;
    const gap = slices.length > 1 ? Math.min(2.2, rawSweep * 0.25) : 0;
    const startDeg = currentAngle + gap / 2;
    const endDeg = currentAngle + Math.max(gap + 1.5, rawSweep) - gap / 2;
    const midDeg = currentAngle + rawSweep / 2;
    currentAngle += rawSweep;
    return { slice, idx, rawSweep, startDeg, endDeg, midDeg };
  });

  return (
    <div className="relative flex items-center justify-center shrink-0" style={{ width: size, height: size }}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`}>
        {totalAmountIdr <= 0 || slices.length === 0 ? (
          <circle
            cx={cx}
            cy={cy}
            r={(outerR + innerR) / 2}
            fill="none"
            stroke="#E2E8F0"
            strokeWidth={ringThickness}
          />
        ) : slices.length === 1 ? (
          <g
            onClick={onSelectIdx ? () => onSelectIdx(selectedIdx === 0 ? null : 0) : undefined}
            className={onSelectIdx ? 'cursor-pointer' : ''}
          >
            <circle
              cx={cx}
              cy={cy}
              r={(outerR + innerR) / 2}
              fill="none"
              stroke={slices[0].colorHex}
              strokeWidth={ringThickness}
            />
            {!hideBalances && (
              <text
                x={cx}
                y={cy - (outerR + innerR) / 2}
                textAnchor="middle"
                dominantBaseline="central"
                fill="#FFFFFF"
                fontSize={Math.max(10, Math.round(size * 0.062))}
                fontWeight="700"
                className="pointer-events-none select-none"
                style={{ textShadow: '0 1px 2px rgba(15,23,42,0.55)' }}
              >
                100%
              </text>
            )}
          </g>
        ) : (
          computedSlices.map(({ slice, idx, rawSweep, startDeg, endDeg, midDeg }) => {
            const isSelected = selectedIdx === idx;
            const isDimmed = selectedIdx != null && !isSelected;
            const sliceOuterR = isSelected ? outerR + 3 : outerR;
            const pathD = describeAnnularSlicePath(cx, cy, innerR, sliceOuterR, startDeg, endDeg);
            const labelPos = polarToCartesian(cx, cy, labelRadius, midDeg);

            return (
              <g
                key={`${slice.name}-${idx}`}
                onClick={
                  onSelectIdx
                    ? (e) => {
                        e.stopPropagation();
                        onSelectIdx(isSelected ? null : idx);
                      }
                    : undefined
                }
                className={onSelectIdx ? 'cursor-pointer transition-opacity duration-150' : ''}
              >
                <title>{`${slice.name}: ${slice.percentage.toFixed(1)}% (${formatRupiah(slice.amountIdr)})`}</title>
                <path
                  d={pathD}
                  fill={slice.colorHex}
                  fillOpacity={isDimmed ? 0.28 : 1}
                  className="transition-all duration-200"
                />
                {!hideBalances && rawSweep >= minLabelDegrees && (
                  <text
                    x={labelPos.x}
                    y={labelPos.y}
                    textAnchor="middle"
                    dominantBaseline="central"
                    fill="#FFFFFF"
                    fillOpacity={isDimmed ? 0.45 : 1}
                    fontSize={Math.max(9, Math.round(size * 0.058))}
                    fontWeight="700"
                    className="pointer-events-none select-none font-mono-num"
                    style={{ textShadow: '0 1px 2px rgba(15,23,42,0.6)' }}
                  >
                    {`${slice.percentage.toFixed(0)}%`}
                  </text>
                )}
              </g>
            );
          })
        )}
      </svg>

      {onSelectIdx ? (
        <button
          type="button"
          onClick={() => onSelectIdx(null)}
          style={{ width: innerR * 1.85, height: innerR * 1.85 }}
          className="absolute rounded-full flex flex-col items-center justify-center px-2 text-center cursor-pointer"
        >
          <span className="text-[11px] font-medium text-slate-500 truncate max-w-full">
            {activeSlice ? activeSlice.name : 'Total'}
          </span>
          <span className="text-xs sm:text-sm font-bold font-mono-num text-slate-900">
            {hideBalances ? 'Rp•••' : compactRp(activeSlice ? activeSlice.amountIdr : totalAmountIdr)}
          </span>
          {activeSlice && !hideBalances && (
            <span
              style={{ color: activeSlice.colorHex }}
              className="text-[11px] font-bold font-mono-num"
            >
              {activeSlice.percentage.toFixed(1)}%
            </span>
          )}
        </button>
      ) : (
        <div
          style={{ width: innerR * 1.85, height: innerR * 1.85 }}
          className="absolute rounded-full flex flex-col items-center justify-center px-2 text-center pointer-events-none"
        >
          <span className="text-[11px] font-medium text-slate-500 truncate max-w-full">
            {activeSlice ? activeSlice.name : 'Total'}
          </span>
          <span className="text-xs sm:text-sm font-bold font-mono-num text-slate-900">
            {hideBalances ? 'Rp•••' : compactRp(activeSlice ? activeSlice.amountIdr : totalAmountIdr)}
          </span>
          {activeSlice && !hideBalances && (
            <span
              style={{ color: activeSlice.colorHex }}
              className="text-[11px] font-bold font-mono-num"
            >
              {activeSlice.percentage.toFixed(1)}%
            </span>
          )}
        </div>
      )}
    </div>
  );
};

export const HomeExpenseChartPreviewCard: React.FC<{
  transactions: Transaction[];
  categories: Category[];
  budgetSummary: BudgetSummary;
  cachedMonthSummary?: AiSummaryRecord;
  cycleStartMillis: number;
  cycleEndMillis: number;
  hideBalances: boolean;
  onOpenAnalytics: () => void;
}> = ({
  transactions,
  categories,
  budgetSummary,
  cachedMonthSummary,
  cycleStartMillis,
  cycleEndMillis,
  hideBalances,
  onOpenAnalytics,
}) => {
  const analytics = useMemo(
    () => computeExpenseAnalytics(transactions, categories, cycleStartMillis, cycleEndMillis, 'MONTH'),
    [transactions, categories, cycleStartMillis, cycleEndMillis]
  );

  const monthAi = useMemo(() => {
    const window = resolveAiPeriodWindow('MONTH');
    if (cachedMonthSummary && cachedMonthSummary.periodKey === window.periodKey) {
      return cachedMonthSummary;
    }
    return generateLocalAiSummary(transactions, categories, budgetSummary, window);
  }, [cachedMonthSummary, transactions, categories, budgetSummary]);

  return (
    <section
      onClick={onOpenAnalytics}
      role="button"
      tabIndex={0}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onOpenAnalytics();
        }
      }}
      className="w-full text-left bg-white border border-slate-200 hover:border-emerald-300 rounded-2xl p-5 space-y-4 cursor-pointer transition-colors"
    >
      <div className="flex items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-semibold text-slate-900">Grafik Pengeluaran &amp; Summarize AI</h2>
          <p className="text-xs text-slate-500 mt-0.5">Ringkasan bulan ini · Analisis lokal perangkat</p>
        </div>
        <span className="text-xs font-semibold text-emerald-700 whitespace-nowrap shrink-0">
          Lihat Detail Grafik &amp; Analisis AI →
        </span>
      </div>

      {analytics.categorySlices.length === 0 ? (
        <p className="text-sm text-slate-500">
          Belum ada pengeluaran pada bulan ini. Ketuk untuk membuka halaman grafik &amp; Summarize AI lengkap.
        </p>
      ) : (
        <div className="flex items-center gap-5">
          <SvgDonutChart
            slices={analytics.categorySlices.slice(0, 5)}
            totalAmountIdr={analytics.totalExpenseIdr}
            hideBalances={hideBalances}
            selectedIdx={null}
            minLabelDegrees={28}
            size={124}
          />
          <div className="flex-1 min-w-0 space-y-2.5">
            {analytics.categorySlices.slice(0, 4).map((slice, idx) => (
              <div key={`${slice.name}-${idx}`} className="space-y-1">
                <div className="flex items-center justify-between gap-2 text-xs">
                  <div className="flex items-center gap-1.5 min-w-0">
                    <span
                      style={{ backgroundColor: slice.colorHex }}
                      className="h-2 w-2 rounded-full shrink-0"
                    />
                    <span className="font-medium text-slate-800 truncate">{slice.name}</span>
                  </div>
                  <span className="font-mono-num font-semibold text-slate-700 shrink-0">
                    {hideBalances ? '••%' : `${slice.percentage.toFixed(0)}%`}
                  </span>
                </div>
                <div className="h-1.5 w-full rounded-full bg-slate-100 overflow-hidden">
                  <div
                    style={{
                      width: `${Math.max(4, slice.percentage)}%`,
                      backgroundColor: slice.colorHex,
                    }}
                    className="h-full rounded-full"
                  />
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Tampilan Ringkas Summarize AI (Overview 1-5 kalimat menyatu dengan kartu grafik) */}
      <div className="pt-3.5 border-t border-slate-100 space-y-1.5">
        <div className="flex items-center justify-between gap-2 text-xs">
          <span className="inline-flex items-center gap-1.5 font-semibold text-emerald-800">
            <SparklesIcon />
            <span>Summarize AI · Bulan Ini</span>
          </span>
          <span className="text-[11px] text-slate-500 font-mono-num">
            {formatAiUpdatedLabel(monthAi.updatedAt)}
          </span>
        </div>
        <p className="text-sm text-slate-700 leading-relaxed">
          {hideBalances
            ? 'Mode privasi aktif. Nonaktifkan mode privasi untuk membaca ringkasan nominal Summarize AI.'
            : monthAi.overview}
        </p>
      </div>
    </section>
  );
};

export const ExpenseAnalyticsView: React.FC<{
  transactions: Transaction[];
  categories: Category[];
  budgetSummary: BudgetSummary;
  aiSummaryCache: Record<string, AiSummaryRecord>;
  onSaveAiSummary: (record: AiSummaryRecord) => void;
  cycleStartMillis: number;
  cycleEndMillis: number;
  hideBalances: boolean;
  onBack: () => void;
}> = ({
  transactions,
  categories,
  budgetSummary,
  aiSummaryCache,
  onSaveAiSummary,
  cycleStartMillis,
  cycleEndMillis,
  hideBalances,
  onBack,
}) => {
  const [period, setPeriod] = useState<AnalyticsPeriod>('MONTH');
  const [customStartDate, setCustomStartDate] = useState(() =>
    toDateInputValue(Date.now() - 14 * 86_400_000)
  );
  const [customEndDate, setCustomEndDate] = useState(() => toDateInputValue(Date.now()));
  const [barSeriesMode, setBarSeriesMode] = useState<BarSeriesMode>('BOTH');
  const [selectedSliceIdx, setSelectedSliceIdx] = useState<number | null>(null);
  const [selectedDayIdx, setSelectedDayIdx] = useState<number | null>(null);

  const [questionText, setQuestionText] = useState('');
  const [qaHistory, setQaHistory] = useState<Array<{ q: string; a: string }>>([]);

  const customStartMs = useMemo(
    () => fromDateInputValue(customStartDate) - 12 * 3_600_000,
    [customStartDate]
  );
  const customEndMs = useMemo(
    () => fromDateInputValue(customEndDate) + 12 * 3_600_000 - 1,
    [customEndDate]
  );

  const analytics = useMemo(
    () =>
      computeExpenseAnalytics(
        transactions,
        categories,
        cycleStartMillis,
        cycleEndMillis,
        period,
        customStartMs,
        customEndMs
      ),
    [transactions, categories, cycleStartMillis, cycleEndMillis, period, customStartMs, customEndMs]
  );

  const aiPeriodType: AiPeriodType =
    period === 'TODAY'
      ? 'TODAY'
      : period === 'WEEK'
      ? 'WEEK'
      : period === 'CUSTOM'
      ? 'CUSTOM'
      : 'MONTH';

  const aiWindow = useMemo(
    () => resolveAiPeriodWindow(aiPeriodType, customStartMs, customEndMs),
    [aiPeriodType, customStartMs, customEndMs]
  );

  const activeAiSummary = useMemo(() => {
    const cached = aiSummaryCache[aiWindow.periodKey];
    if (cached) return cached;
    return generateLocalAiSummary(transactions, categories, budgetSummary, aiWindow);
  }, [aiSummaryCache, aiWindow, transactions, categories, budgetSummary]);

  const handleAnalyzeNow = () => {
    const fresh = generateLocalAiSummary(transactions, categories, budgetSummary, aiWindow, Date.now());
    onSaveAiSummary(fresh);
  };

  const handleAskAi = (promptOverride?: string) => {
    const raw = (promptOverride ?? questionText).trim();
    if (!raw) return;
    const answer = answerLocalAiQuestion(raw, transactions, categories, budgetSummary, aiWindow);
    setQaHistory((prev) => [{ q: raw, a: answer }, ...prev.slice(0, 4)]);
    if (!promptOverride) setQuestionText('');
  };

  const fmt = (amount: number, showPlus = false) =>
    hideBalances ? 'Rp••••••' : formatRupiah(amount, showPlus);

  const showIncome = barSeriesMode === 'BOTH' || barSeriesMode === 'INCOME';
  const showExpense = barSeriesMode === 'BOTH' || barSeriesMode === 'EXPENSE';

  const maxDaily = useMemo(() => {
    const maxInc = showIncome
      ? Math.max(analytics.averageDailyIncomeIdr, ...analytics.dailyPoints.map((p) => p.incomeIdr))
      : 0;
    const maxExp = showExpense
      ? Math.max(analytics.averageDailyExpenseIdr, ...analytics.dailyPoints.map((p) => p.amountIdr))
      : 0;
    return Math.max(1, maxInc, maxExp);
  }, [analytics, showIncome, showExpense]);

  const hasAnyData = analytics.categorySlices.length > 0 || analytics.totalIncomeIdr > 0;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={onBack}
            className="min-h-[44px] px-3.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-sm font-semibold text-slate-700"
          >
            ← Kembali
          </button>
          <div>
            <h1 className="text-xl font-bold text-slate-900">Detail Grafik &amp; Summarize AI</h1>
            <p className="text-xs text-slate-500">
              Proporsi pengeluaran, arus kas harian, dan evaluasi keuangan otomatis
            </p>
          </div>
        </div>

        <div className="flex flex-wrap gap-1 bg-slate-100 p-1 rounded-xl">
          {PERIOD_LABELS.map((item) => (
            <button
              key={item.key}
              type="button"
              onClick={() => {
                setPeriod(item.key);
                setSelectedSliceIdx(null);
                setSelectedDayIdx(null);
              }}
              className={`min-h-[38px] px-3 rounded-lg text-xs font-semibold whitespace-nowrap transition-colors ${
                period === item.key ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>
      </div>

      {period === 'CUSTOM' && (
        <div className="bg-white border border-slate-200 rounded-2xl p-4 flex flex-wrap items-end gap-3">
          <div className="flex-1 min-w-[140px]">
            <label className="text-xs font-medium text-slate-600 block mb-1">Tanggal Mulai</label>
            <input
              type="date"
              value={customStartDate}
              onChange={(e) => setCustomStartDate(e.target.value)}
              className="w-full min-h-[40px] px-3 rounded-xl border border-slate-200 text-xs font-medium"
            />
          </div>
          <div className="flex-1 min-w-[140px]">
            <label className="text-xs font-medium text-slate-600 block mb-1">Tanggal Akhir</label>
            <input
              type="date"
              value={customEndDate}
              onChange={(e) => setCustomEndDate(e.target.value)}
              className="w-full min-h-[40px] px-3 rounded-xl border border-slate-200 text-xs font-medium"
            />
          </div>
        </div>
      )}

      {/* KPI Ringkas Pemasukan (+ Hijau) & Pengeluaran (- Merah) */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-emerald-50 border border-emerald-200 rounded-2xl p-4">
          <p className="text-xs font-semibold text-emerald-900">Total Pemasukan</p>
          <p className="text-xl sm:text-2xl font-bold font-mono-num text-[#16A34A] mt-1">
            {fmt(analytics.totalIncomeIdr, true)}
          </p>
        </div>
        <div className="bg-rose-50 border border-rose-200 rounded-2xl p-4">
          <p className="text-xs font-semibold text-rose-900">Total Pengeluaran</p>
          <p className="text-xl sm:text-2xl font-bold font-mono-num text-[#DC2626] mt-1">
            {fmt(-analytics.totalExpenseIdr)}
          </p>
        </div>
        <div className="bg-white border border-slate-200 rounded-2xl p-4">
          <p className="text-xs font-semibold text-slate-600">Rata-rata Keluar / Hari</p>
          <p className="text-xl sm:text-2xl font-bold font-mono-num text-slate-900 mt-1">
            {fmt(analytics.averageDailyExpenseIdr)}
          </p>
        </div>
      </div>

      {/* Panel Summarize AI Lengkap */}
      <section className="bg-white border border-slate-200 rounded-2xl p-5 sm:p-6 space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="flex items-center gap-2 text-emerald-800">
              <SparklesIcon />
              <h2 className="text-base font-bold text-slate-900">
                Summarize AI · {aiWindow.label}
              </h2>
            </div>
            <p className="text-xs text-slate-500 mt-0.5 font-mono-num">
              {formatAiUpdatedLabel(activeAiSummary.updatedAt)} · Evaluasi agregat lokal (tanpa kirim data mentah ke cloud)
            </p>
          </div>
          <button
            type="button"
            onClick={handleAnalyzeNow}
            className="min-h-[40px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs font-semibold whitespace-nowrap shrink-0 transition-colors"
          >
            Analisis Sekarang
          </button>
        </div>

        <p className="text-sm text-slate-800 leading-relaxed bg-slate-50 rounded-xl px-4 py-3">
          {hideBalances
            ? 'Mode privasi sedang aktif. Matikan ikon mata untuk menampilkan angka evaluasi Summarize AI.'
            : activeAiSummary.overview}
        </p>

        {/* 4 Poin Evaluasi Terstruktur dengan garis pemisah bersih tanpa kartu bersarang */}
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-2 border-t border-slate-100">
          <div className="space-y-1">
            <p className="text-xs font-bold uppercase tracking-wide text-[#DC2626]">
              1. Paling Boros
            </p>
            <p className="text-sm text-slate-700 leading-relaxed">
              {hideBalances ? 'Tersembunyi (Mode Privasi)' : activeAiSummary.mostWasteful}
            </p>
          </div>

          <div className="space-y-1">
            <p className="text-xs font-bold uppercase tracking-wide text-[#16A34A]">
              2. Paling Hemat
            </p>
            <p className="text-sm text-slate-700 leading-relaxed">
              {hideBalances ? 'Tersembunyi (Mode Privasi)' : activeAiSummary.mostFrugal}
            </p>
          </div>

          <div className="space-y-1 pt-2 md:pt-3 border-t border-slate-100">
            <p className="text-xs font-bold uppercase tracking-wide text-emerald-800">
              3. Yang Harus Dipertahankan
            </p>
            <p className="text-sm text-slate-700 leading-relaxed">
              {hideBalances ? 'Tersembunyi (Mode Privasi)' : activeAiSummary.keepDoing}
            </p>
          </div>

          <div className="space-y-1 pt-2 md:pt-3 border-t border-slate-100">
            <p className="text-xs font-bold uppercase tracking-wide text-amber-700">
              4. Yang Harus Diubah
            </p>
            <p className="text-sm text-slate-700 leading-relaxed">
              {hideBalances ? 'Tersembunyi (Mode Privasi)' : activeAiSummary.mustChange}
            </p>
          </div>
        </div>

        {/* Tanya Pendapat AI */}
        <div className="pt-4 border-t border-slate-100 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="text-xs font-semibold text-slate-700">Tanya Pendapat AI</p>
            <div className="flex flex-wrap gap-1.5">
              {[
                'Apakah pengeluaran makan masih wajar?',
                'Saran hemat sisa bulan ini',
              ].map((sample) => (
                <button
                  key={sample}
                  type="button"
                  onClick={() => handleAskAi(sample)}
                  className="min-h-[30px] px-2.5 rounded-lg bg-slate-100 hover:bg-emerald-50 text-[11px] font-medium text-slate-700 hover:text-emerald-800 transition-colors"
                >
                  {sample}
                </button>
              ))}
            </div>
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              handleAskAi();
            }}
            className="flex gap-2"
          >
            <input
              type="text"
              value={questionText}
              onChange={(e) => setQuestionText(e.target.value)}
              placeholder="Contoh: Apakah pengeluaran kopi minggu ini masih wajar?"
              className="flex-1 min-h-[44px] px-3.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:border-emerald-700"
            />
            <button
              type="submit"
              className="min-h-[44px] px-4 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-xs sm:text-sm font-semibold whitespace-nowrap shrink-0"
            >
              Tanya AI
            </button>
          </form>

          {qaHistory.length > 0 && (
            <div className="divide-y divide-slate-100 bg-slate-50 rounded-xl px-4">
              {qaHistory.map((item, i) => (
                <div key={i} className="py-3 space-y-1">
                  <p className="text-xs font-semibold text-slate-600">Anda: {item.q}</p>
                  <p className="text-sm text-slate-800 leading-relaxed">{item.a}</p>
                </div>
              ))}
            </div>
          )}
        </div>
      </section>

      {!hasAnyData ? (
        <div className="bg-white border border-slate-200 rounded-2xl p-8 text-center">
          <p className="text-sm font-semibold text-slate-900">Belum ada data pada periode ini</p>
          <p className="text-xs text-slate-500 mt-1">
            Catat pemasukan atau pengeluaran, atau pilih rentang periode lainnya untuk menampilkan grafik.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Chart 1: Donut Interaktif dengan Persen di Setiap Bagian */}
          {analytics.categorySlices.length > 0 && (
            <section className="lg:col-span-6 bg-white border border-slate-200 rounded-2xl p-5 space-y-5">
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-base font-semibold text-slate-900">Proporsi Pengeluaran</h2>
                <span className="text-xs text-slate-500">Klik bagian donat atau daftar</span>
              </div>
              <div className="flex justify-center">
                <SvgDonutChart
                  slices={analytics.categorySlices}
                  totalAmountIdr={analytics.totalExpenseIdr}
                  hideBalances={hideBalances}
                  selectedIdx={selectedSliceIdx}
                  onSelectIdx={setSelectedSliceIdx}
                  minLabelDegrees={16}
                  size={214}
                />
              </div>
              <div className="border-t border-slate-100 pt-4 space-y-2.5">
                {analytics.categorySlices.map((slice, idx) => {
                  const active = selectedSliceIdx === idx;
                  return (
                    <button
                      key={`${slice.name}-${idx}`}
                      type="button"
                      onClick={() => setSelectedSliceIdx(active ? null : idx)}
                      className={`w-full text-left p-2.5 rounded-xl transition-colors ${
                        active ? 'bg-slate-100 ring-1 ring-slate-300' : 'hover:bg-slate-50'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-3">
                        <div className="flex items-center gap-2.5 min-w-0">
                          <span
                            style={{ backgroundColor: `${slice.colorHex}20`, color: slice.colorHex }}
                            className="h-8 w-8 rounded-full flex items-center justify-center shrink-0"
                          >
                            <CategorySvgIcon iconKey={slice.iconKey} size={16} />
                          </span>
                          <div className="min-w-0">
                            <p className="text-sm font-semibold text-slate-900 truncate">{slice.name}</p>
                            <p className="text-xs text-slate-500">{slice.transactionCount} transaksi</p>
                          </div>
                        </div>
                        <div className="text-right shrink-0">
                          <p className="text-sm font-bold font-mono-num text-[#DC2626]">
                            {fmt(-slice.amountIdr)}
                          </p>
                          <p className="text-xs font-mono-num text-slate-500">
                            {hideBalances ? '••%' : `${slice.percentage.toFixed(1)}%`}
                          </p>
                        </div>
                      </div>
                      <div className="h-2 w-full rounded-full bg-slate-100 overflow-hidden mt-2">
                        <div
                          style={{
                            width: `${Math.max(3, slice.percentage)}%`,
                            backgroundColor: slice.colorHex,
                          }}
                          className="h-full rounded-full"
                        />
                      </div>
                    </button>
                  );
                })}
              </div>
            </section>
          )}

          {/* Chart 2: Grafik Batang Harian (Pemasukan, Pengeluaran, atau Keduanya) */}
          <div className={`${analytics.categorySlices.length > 0 ? 'lg:col-span-6' : 'lg:col-span-12'} space-y-6`}>
            <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-base font-semibold text-slate-900">Grafik Batang Harian</h2>
                  <p className="text-xs text-slate-500">Klik batang untuk melihat detail harian</p>
                </div>

                <div className="flex gap-1 bg-slate-100 p-1 rounded-xl">
                  {BAR_SERIES_LABELS.map((item) => (
                    <button
                      key={item.key}
                      type="button"
                      onClick={() => setBarSeriesMode(item.key)}
                      className={`min-h-[34px] px-2.5 rounded-lg text-xs font-semibold transition-colors ${
                        barSeriesMode === item.key
                          ? 'bg-white text-slate-900 shadow-xs'
                          : 'text-slate-600 hover:text-slate-900'
                      }`}
                    >
                      {item.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-4 text-xs">
                {showIncome && (
                  <span className="inline-flex items-center gap-1.5 font-medium text-[#16A34A]">
                    <span className="h-2.5 w-2.5 rounded-xs bg-[#16A34A]" />
                    Pemasukan
                  </span>
                )}
                {showExpense && (
                  <span className="inline-flex items-center gap-1.5 font-medium text-[#DC2626]">
                    <span className="h-2.5 w-2.5 rounded-xs bg-[#DC2626]" />
                    Pengeluaran
                  </span>
                )}
              </div>

              {selectedDayIdx != null && analytics.dailyPoints[selectedDayIdx] && (
                <div className="bg-slate-50 border border-slate-200 rounded-xl px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
                  <span className="font-semibold text-slate-800">
                    {analytics.dailyPoints[selectedDayIdx].fullDateLabel}
                  </span>
                  <div className="flex items-center gap-3 font-mono-num font-bold">
                    {showIncome && (
                      <span className="text-[#16A34A]">
                        Masuk: {fmt(analytics.dailyPoints[selectedDayIdx].incomeIdr, true)}
                      </span>
                    )}
                    {showExpense && (
                      <span className="text-[#DC2626]">
                        Keluar: {fmt(-analytics.dailyPoints[selectedDayIdx].amountIdr)}
                      </span>
                    )}
                  </div>
                </div>
              )}

              <div className="relative h-48 pt-2 flex items-end gap-1 border-b border-slate-200">
                {showExpense && analytics.averageDailyExpenseIdr > 0 && (
                  <div
                    style={{ bottom: `${Math.min(98, (analytics.averageDailyExpenseIdr / maxDaily) * 100)}%` }}
                    className="absolute left-0 right-0 border-t-2 border-dashed border-rose-400 pointer-events-none z-10"
                  />
                )}
                {showIncome && analytics.averageDailyIncomeIdr > 0 && (
                  <div
                    style={{ bottom: `${Math.min(98, (analytics.averageDailyIncomeIdr / maxDaily) * 100)}%` }}
                    className="absolute left-0 right-0 border-t-2 border-dashed border-emerald-500 pointer-events-none z-10"
                  />
                )}

                {analytics.dailyPoints.map((pt, idx) => {
                  const incPct = (pt.incomeIdr / maxDaily) * 100;
                  const expPct = (pt.amountIdr / maxDaily) * 100;
                  const active = selectedDayIdx == null || selectedDayIdx === idx;
                  const titleText =
                    barSeriesMode === 'BOTH'
                      ? `${pt.fullDateLabel} · Masuk ${fmt(pt.incomeIdr, true)} | Keluar ${fmt(-pt.amountIdr)}`
                      : barSeriesMode === 'INCOME'
                      ? `${pt.fullDateLabel}: ${fmt(pt.incomeIdr, true)}`
                      : `${pt.fullDateLabel}: ${fmt(-pt.amountIdr)}`;

                  return (
                    <button
                      key={pt.dateKey}
                      type="button"
                      onClick={() => setSelectedDayIdx(selectedDayIdx === idx ? null : idx)}
                      title={titleText}
                      className="flex-1 h-full flex items-end justify-center gap-0.5 group"
                    >
                      {showIncome && (
                        <span
                          style={{ height: `${Math.max(pt.incomeIdr > 0 ? 4 : 2, incPct)}%` }}
                          className={`flex-1 ${
                            barSeriesMode === 'BOTH' ? 'max-w-[10px]' : 'max-w-[18px]'
                          } rounded-t-sm transition-colors ${
                            active ? 'bg-[#16A34A] group-hover:bg-emerald-800' : 'bg-emerald-200'
                          }`}
                        />
                      )}
                      {showExpense && (
                        <span
                          style={{ height: `${Math.max(pt.amountIdr > 0 ? 4 : 2, expPct)}%` }}
                          className={`flex-1 ${
                            barSeriesMode === 'BOTH' ? 'max-w-[10px]' : 'max-w-[18px]'
                          } rounded-t-sm transition-colors ${
                            active ? 'bg-[#DC2626] group-hover:bg-rose-800' : 'bg-rose-200'
                          }`}
                        />
                      )}
                    </button>
                  );
                })}
              </div>

              {analytics.dailyPoints.length > 0 && (
                <div className="flex items-center justify-between text-[11px] text-slate-500">
                  <span>{analytics.dailyPoints[0].shortLabel}</span>
                  <span
                    className={`font-medium font-mono-num ${
                      barSeriesMode === 'EXPENSE' ? 'text-[#DC2626]' : 'text-[#16A34A]'
                    }`}
                  >
                    {barSeriesMode === 'INCOME'
                      ? `Rata-rata masuk: ${fmt(analytics.averageDailyIncomeIdr)}`
                      : barSeriesMode === 'EXPENSE'
                      ? `Rata-rata keluar: ${fmt(analytics.averageDailyExpenseIdr)}`
                      : 'Garis putus-putus = rata-rata harian'}
                  </span>
                  <span>{analytics.dailyPoints[analytics.dailyPoints.length - 1].shortLabel}</span>
                </div>
              )}
            </section>

            {analytics.topTransactions.length > 0 && (
              <section className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                <h2 className="text-base font-semibold text-slate-900">Pengeluaran Terbesar</h2>
                <div className="divide-y divide-slate-100">
                  {analytics.topTransactions.map(({ tx, amountIdr }) => {
                    const cat = categories.find((c) => c.id === tx.categoryId);
                    return (
                      <div key={tx.id} className="py-2.5 flex items-center justify-between gap-3">
                        <div className="min-w-0">
                          <p className="text-sm font-semibold text-slate-900 truncate">
                            {tx.note || tx.merchantName || cat?.name || 'Pengeluaran'}
                          </p>
                          <p className="text-xs text-slate-500">
                            {formatDateId(tx.occurredAt)}
                            {cat ? ` · ${cat.name}` : ''}
                          </p>
                        </div>
                        <span className="text-sm font-bold font-mono-num text-[#DC2626] shrink-0">
                          {fmt(-amountIdr)}
                        </span>
                      </div>
                    );
                  })}
                </div>
              </section>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
