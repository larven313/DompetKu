import {
  AiPeriodType,
  AiSummaryRecord,
  Category,
  Transaction,
} from '../types/finance';
import { BudgetSummary, formatDateId, formatRupiah } from './accounting';

export interface PeriodWindow {
  periodKey: string;
  periodType: AiPeriodType;
  label: string;
  startMillis: number;
  endMillis: number;
  previousStartMillis: number;
  previousEndMillis: number;
}

export function resolveAiPeriodWindow(
  periodType: AiPeriodType,
  customStartMillis?: number,
  customEndMillis?: number
): PeriodWindow {
  const now = new Date();
  const nowMs = now.getTime();
  const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 0, 0, 0, 0).getTime();

  if (periodType === 'TODAY') {
    const prevStart = todayStart - 86_400_000;
    return {
      periodKey: `TODAY_${toYmd(todayStart)}`,
      periodType,
      label: 'Hari Ini',
      startMillis: todayStart,
      endMillis: nowMs,
      previousStartMillis: prevStart,
      previousEndMillis: todayStart - 1,
    };
  }

  if (periodType === 'WEEK') {
    const start = todayStart - 6 * 86_400_000;
    return {
      periodKey: `WEEK_${toYmd(start)}_${toYmd(nowMs)}`,
      periodType,
      label: '7 Hari Terakhir',
      startMillis: start,
      endMillis: nowMs,
      previousStartMillis: start - 7 * 86_400_000,
      previousEndMillis: start - 1,
    };
  }

  if (periodType === 'CUSTOM' && customStartMillis != null && customEndMillis != null) {
    const s = Math.min(customStartMillis, customEndMillis);
    const e = Math.max(customStartMillis, customEndMillis);
    const span = Math.max(86_400_000, e - s);
    return {
      periodKey: `CUSTOM_${toYmd(s)}_${toYmd(e)}`,
      periodType,
      label: `${formatDateId(s)} – ${formatDateId(e)}`,
      startMillis: s,
      endMillis: e,
      previousStartMillis: s - span,
      previousEndMillis: s - 1,
    };
  }

  const monthStart = new Date(now.getFullYear(), now.getMonth(), 1, 0, 0, 0, 0).getTime();
  const prevMonthStart = new Date(now.getFullYear(), now.getMonth() - 1, 1, 0, 0, 0, 0).getTime();
  return {
    periodKey: `MONTH_${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`,
    periodType: 'MONTH',
    label: 'Bulan Ini',
    startMillis: monthStart,
    endMillis: nowMs,
    previousStartMillis: prevMonthStart,
    previousEndMillis: monthStart - 1,
  };
}

function toYmd(ms: number): string {
  const d = new Date(ms);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function shouldRefreshDailyCache(record: AiSummaryRecord | undefined, now = Date.now()): boolean {
  if (!record) return true;
  const d = new Date(now);
  const midnightToday = new Date(d.getFullYear(), d.getMonth(), d.getDate(), 0, 0, 0, 0).getTime();
  return record.updatedAt < midnightToday;
}

export function formatAiUpdatedLabel(updatedAt: number, now = Date.now()): string {
  const d = new Date(updatedAt);
  const n = new Date(now);
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  const sameDay =
    d.getFullYear() === n.getFullYear() &&
    d.getMonth() === n.getMonth() &&
    d.getDate() === n.getDate();
  if (sameDay) {
    return `Diperbarui hari ini, ${hh}:${mm}`;
  }
  return `Diperbarui ${formatDateId(updatedAt)}, ${hh}:${mm}`;
}

interface CatBucket {
  categoryId: number | null;
  name: string;
  amountIdr: number;
  count: number;
  prevAmountIdr: number;
}

function collectCategoryBuckets(
  transactions: Transaction[],
  categories: Category[],
  window: PeriodWindow
): {
  totalExpense: number;
  totalIncome: number;
  prevExpense: number;
  buckets: CatBucket[];
  smallLeaksCount: number;
  smallLeaksTotal: number;
  savingTransferTotal: number;
} {
  const catMap = new Map(categories.map((c) => [c.id, c]));
  const posted = transactions.filter((t) => !t.deletedAt && !t.isDraft);
  const currentMap = new Map<number | null, { amount: number; count: number }>();
  const prevMap = new Map<number | null, number>();

  let totalExpense = 0;
  let totalIncome = 0;
  let prevExpense = 0;
  let smallLeaksCount = 0;
  let smallLeaksTotal = 0;
  let savingTransferTotal = 0;

  for (const tx of posted) {
    const inCurrent = tx.occurredAt >= window.startMillis && tx.occurredAt <= window.endMillis;
    const inPrev = tx.occurredAt >= window.previousStartMillis && tx.occurredAt <= window.previousEndMillis;
    if (!inCurrent && !inPrev) continue;

    if (inCurrent && tx.type === 'INCOME') {
      totalIncome += tx.amountIdr;
    }

    if (inCurrent && tx.type === 'TRANSFER') {
      const noteLow = `${tx.merchantName} ${tx.note}`.toLowerCase();
      if (
        noteLow.includes('tabung') ||
        noteLow.includes('invest') ||
        noteLow.includes('bibit') ||
        noteLow.includes('emas') ||
        noteLow.includes('deposito')
      ) {
        savingTransferTotal += tx.amountIdr;
      }
    }

    if (tx.type === 'EXPENSE') {
      const amt = tx.amountIdr + tx.interestOrFeeIdr;
      if (inCurrent) {
        totalExpense += amt;
        if (amt > 0 && amt <= 50_000) {
          smallLeaksCount += 1;
          smallLeaksTotal += amt;
        }
        if (tx.splits.length > 0) {
          const seen = new Set<number | null>();
          for (const sp of tx.splits) {
            const pId = catMap.get(sp.categoryId)?.parentId ?? sp.categoryId;
            const prev = currentMap.get(pId) ?? { amount: 0, count: 0 };
            currentMap.set(pId, {
              amount: prev.amount + sp.amountIdr,
              count: prev.count + (seen.has(pId) ? 0 : 1),
            });
            seen.add(pId);
          }
        } else {
          const pId = tx.categoryId != null ? (catMap.get(tx.categoryId)?.parentId ?? tx.categoryId) : null;
          const prev = currentMap.get(pId) ?? { amount: 0, count: 0 };
          currentMap.set(pId, { amount: prev.amount + amt, count: prev.count + 1 });
        }
      } else if (inPrev) {
        prevExpense += amt;
        if (tx.splits.length > 0) {
          for (const sp of tx.splits) {
            const pId = catMap.get(sp.categoryId)?.parentId ?? sp.categoryId;
            prevMap.set(pId, (prevMap.get(pId) ?? 0) + sp.amountIdr);
          }
        } else {
          const pId = tx.categoryId != null ? (catMap.get(tx.categoryId)?.parentId ?? tx.categoryId) : null;
          prevMap.set(pId, (prevMap.get(pId) ?? 0) + amt);
        }
      }
    } else if ((tx.type === 'TRANSFER' || tx.type === 'DEBT_REPAY') && tx.interestOrFeeIdr > 0) {
      if (inCurrent) {
        totalExpense += tx.interestOrFeeIdr;
        const feeCatId = categories.find((c) => c.kind === 'DEBT_FEE')?.id ?? -1;
        const prev = currentMap.get(feeCatId) ?? { amount: 0, count: 0 };
        currentMap.set(feeCatId, {
          amount: prev.amount + tx.interestOrFeeIdr,
          count: prev.count + 1,
        });
      } else if (inPrev) {
        prevExpense += tx.interestOrFeeIdr;
      }
    }
  }

  const buckets: CatBucket[] = Array.from(currentMap.entries())
    .map(([catId, info]) => {
      const cat = catId != null ? catMap.get(catId) : undefined;
      return {
        categoryId: catId,
        name: cat?.name ?? (catId === -1 ? 'Biaya Admin' : 'Lainnya'),
        amountIdr: info.amount,
        count: info.count,
        prevAmountIdr: prevMap.get(catId) ?? 0,
      };
    })
    .sort((a, b) => b.amountIdr - a.amountIdr);

  return {
    totalExpense,
    totalIncome,
    prevExpense,
    buckets,
    smallLeaksCount,
    smallLeaksTotal,
    savingTransferTotal,
  };
}

export function generateLocalAiSummary(
  transactions: Transaction[],
  categories: Category[],
  budgetSummary: BudgetSummary,
  window: PeriodWindow,
  now = Date.now()
): AiSummaryRecord {
  const stats = collectCategoryBuckets(transactions, categories, window);
  const { totalExpense, totalIncome, prevExpense, buckets, smallLeaksCount, smallLeaksTotal } = stats;

  if (totalExpense === 0 && totalIncome === 0) {
    return {
      periodKey: window.periodKey,
      periodType: window.periodType,
      overview: `Belum ada transaksi pada periode ${window.label.toLowerCase()}. Catat pengeluaran atau pemasukan pertama agar Summarize AI dapat mengevaluasi pola keuangan Anda secara otomatis.`,
      mostWasteful: 'Belum ada data pengeluaran yang cukup untuk mendeteksi pos paling boros.',
      mostFrugal: 'Pengeluaran masih Rp0 — kondisi kas tetap utuh sepenuhnya.',
      keepDoing: 'Terus biasakan mencatat setiap transaksi segera setelah berbelanja.',
      mustChange: 'Tambahkan pemasukan gaji dan alokasi anggaran persentase agar batas pengeluaran lebih terukur.',
      source: 'LOCAL',
      updatedAt: now,
    };
  }

  const days = Math.max(1, Math.ceil((window.endMillis - window.startMillis) / 86_400_000));
  const avgDaily = Math.trunc(totalExpense / days);
  const top = buckets[0];
  const topPct = totalExpense > 0 && top ? Math.round((top.amountIdr / totalExpense) * 100) : 0;

  let trendSentence = '';
  if (prevExpense > 0) {
    const diffPct = Math.round(((totalExpense - prevExpense) / prevExpense) * 100);
    if (diffPct > 8) {
      trendSentence = ` Angka ini naik ${diffPct}% dibanding periode sebelumnya (${formatRupiah(prevExpense)}).`;
    } else if (diffPct < -8) {
      trendSentence = ` Pengeluaran lebih hemat ${Math.abs(diffPct)}% dibanding periode sebelumnya (${formatRupiah(prevExpense)}).`;
    } else {
      trendSentence = ` Polanya relatif stabil dibanding periode sebelumnya (${formatRupiah(prevExpense)}).`;
    }
  }

  const cashflowSentence =
    totalIncome > 0
      ? totalIncome >= totalExpense
        ? ` Arus kas tetap surplus ${formatRupiah(totalIncome - totalExpense)} terhadap pemasukan ${formatRupiah(totalIncome)}.`
        : ` Pengeluaran melampaui pemasukan sebesar ${formatRupiah(totalExpense - totalIncome)} sehingga perlu pengetatan.`
      : ` Rata-rata pengeluaran harian berada di ${formatRupiah(avgDaily)}/hari.`;

  const overview = top
    ? `Total pengeluaran pada ${window.label.toLowerCase()} mencapai ${formatRupiah(totalExpense)} dengan pos terbesar pada ${top.name} (${formatRupiah(top.amountIdr)} atau ${topPct}%).${trendSentence}${cashflowSentence}`
    : `Pemasukan pada ${window.label.toLowerCase()} tercatat ${formatRupiah(totalIncome)} tanpa pengeluaran tercatat.`;

  // 1. Paling Boros
  const overBudget = budgetSummary.items.find(
    (item) => item.allocation.targetKind === 'EXPENSE_CATEGORY' && item.status === 'MELEBIHI'
  );
  let mostWasteful: string;
  if (overBudget) {
    mostWasteful = `${overBudget.allocation.name} sudah melewati pagu anggaran (${formatRupiah(overBudget.usedIdr)} dari pagu ${formatRupiah(overBudget.allocatedIdr)}).`;
  } else if (top) {
    const prevJump =
      top.prevAmountIdr > 0
        ? ` (${top.amountIdr > top.prevAmountIdr ? 'naik' : 'turun'} ${Math.abs(
            Math.round(((top.amountIdr - top.prevAmountIdr) / top.prevAmountIdr) * 100)
          )}% vs periode lalu)`
        : '';
    mostWasteful = `${top.name} mendominasi ${topPct}% pengeluaran (${formatRupiah(top.amountIdr)} dalam ${top.count} transaksi)${prevJump}.`;
  } else {
    mostWasteful = 'Belum ada kategori pengeluaran menonjol pada periode ini.';
  }

  // 2. Paling Hemat
  const frugalBudget = budgetSummary.items
    .filter((i) => i.allocation.targetKind === 'EXPENSE_CATEGORY' && i.allocatedIdr > 0 && i.status === 'AMAN')
    .sort((a, b) => a.progressRatio - b.progressRatio)[0];
  const smallestBucket = buckets.length > 1 ? buckets[buckets.length - 1] : buckets[0];
  let mostFrugal: string;
  if (frugalBudget) {
    mostFrugal = `Pos ${frugalBudget.allocation.name} baru terpakai ${Math.round(
      frugalBudget.progressRatio * 100
    )}% (${formatRupiah(frugalBudget.usedIdr)} dari ${formatRupiah(frugalBudget.allocatedIdr)}).`;
  } else if (smallestBucket) {
    mostFrugal = `${smallestBucket.name} paling terkendali dengan total ${formatRupiah(
      smallestBucket.amountIdr
    )} (${smallestBucket.count} transaksi).`;
  } else {
    mostFrugal = 'Semua kategori pengeluaran masih dalam batas aman.';
  }

  // 3. Yang Harus Dipertahankan
  let keepDoing: string;
  if (budgetSummary.totalSavedAndInvestedIdr > 0) {
    keepDoing = `Alokasi tabungan & investasi berjalan baik (${formatRupiah(
      budgetSummary.totalSavedAndInvestedIdr
    )} tersisih). Pertahankan transfer ke kantong tujuan segera setelah gajian.`;
  } else if (totalIncome > totalExpense && totalIncome > 0) {
    const saveRate = Math.round(((totalIncome - totalExpense) / totalIncome) * 100);
    keepDoing = `Rasio surplus kas mencapai ${saveRate}% dari pemasukan. Disiplin pencatatan harian menjaga arus kas tetap positif.`;
  } else {
    keepDoing = `Rata-rata transaksi tetap terpantau rapi (${formatRupiah(avgDaily)}/hari). Pertahankan pencatatan rutin agar pengeluaran tidak luput.`;
  }

  // 4. Yang Harus Diubah
  let mustChange: string;
  if (smallLeaksCount >= 3) {
    const targetSave = Math.round((smallLeaksTotal * 0.25) / 1000) * 1000;
    mustChange = `Ada ${smallLeaksCount} transaksi kecil (≤Rp50rb) senilai ${formatRupiah(
      smallLeaksTotal
    )}. Mengurangi kebocoran kecil 25% dapat menghemat sekitar ${formatRupiah(targetSave)}.`;
  } else if (overBudget) {
    mustChange = `Batasi pengeluaran ${overBudget.allocation.name} hingga akhir periode dan alihkan transaksi non-esensial ke periode gajian berikutnya.`;
  } else if (top && topPct >= 45) {
    mustChange = `Karena ${top.name} menyerap ${topPct}% dana keluar, tetapkan batas harian sekitar ${formatRupiah(
      Math.trunc((top.amountIdr * 0.85) / days)
    )}/hari pada periode berikutnya.`;
  } else {
    mustChange = 'Sisihkan minimal 10–20% ke pos Tabungan atau Investasi di awal periode agar dana mengendap tidak terpakai untuk konsumsi.';
  }

  return {
    periodKey: window.periodKey,
    periodType: window.periodType,
    overview,
    mostWasteful,
    mostFrugal,
    keepDoing,
    mustChange,
    source: 'LOCAL',
    updatedAt: now,
  };
}

export function answerLocalAiQuestion(
  question: string,
  transactions: Transaction[],
  categories: Category[],
  budgetSummary: BudgetSummary,
  window: PeriodWindow
): string {
  const q = question.trim().toLowerCase();
  if (!q) return 'Tuliskan pertanyaan singkat seputar pengeluaran atau anggaran Anda.';

  const stats = collectCategoryBuckets(transactions, categories, window);
  const postedInWindow = transactions.filter(
    (t) =>
      !t.deletedAt &&
      !t.isDraft &&
      t.occurredAt >= window.startMillis &&
      t.occurredAt <= window.endMillis
  );

  // Cari kecocokan nama kategori atau kata kunci dalam catatan transaksi
  const matchedCat = categories.find((c) => q.includes(c.name.toLowerCase()));
  const keywords = q
    .split(/\s+/)
    .map((w) => w.replace(/[^a-z0-9]/gi, ''))
    .filter((w) => w.length >= 3 && !['apakah', 'berapa', 'bagaimana', 'buat', 'untuk', 'minggu', 'bulan', 'hari', 'masih', 'wajar', 'saya', 'yang', 'saran'].includes(w));

  const keywordMatches = postedInWindow.filter((t) => {
    if (t.type !== 'EXPENSE') return false;
    const catName = categories.find((c) => c.id === t.categoryId)?.name.toLowerCase() ?? '';
    const subName = categories.find((c) => c.id === t.subCategoryId)?.name.toLowerCase() ?? '';
    const hay = `${t.note} ${t.merchantName} ${catName} ${subName}`.toLowerCase();
    if (matchedCat && (t.categoryId === matchedCat.id || t.subCategoryId === matchedCat.id)) {
      return true;
    }
    return keywords.some((kw) => hay.includes(kw));
  });

  if (keywordMatches.length > 0) {
    const sum = keywordMatches.reduce((acc, t) => acc + t.amountIdr + t.interestOrFeeIdr, 0);
    const sharePct = stats.totalExpense > 0 ? Math.round((sum / stats.totalExpense) * 100) : 0;
    const label = matchedCat?.name ?? keywords[0] ?? 'pos tersebut';
    const verdict =
      sharePct >= 35
        ? 'porsinya tergolong besar dan perlu dibatasi'
        : sharePct >= 15
        ? 'masih wajar tetapi patut dipantau batas mingguannya'
        : 'masih sangat wajar dan terkendali';
    return `Pada ${window.label.toLowerCase()}, tercatat ${keywordMatches.length} transaksi terkait "${label}" dengan total ${formatRupiah(
      sum
    )} (${sharePct}% dari total pengeluaran). Secara proporsi, ${verdict}.`;
  }

  if (q.includes('hemat') || q.includes('saran') || q.includes('kurangi')) {
    const top = stats.buckets[0];
    const cutTarget = top ? Math.round((top.amountIdr * 0.15) / 1000) * 1000 : 0;
    return top
      ? `Fokus penghematan paling berdampak ada di pos ${top.name} (${formatRupiah(
          top.amountIdr
        )}). Menahan 15% pengeluaran di kategori ini saja dapat menghemat sekitar ${formatRupiah(
          cutTarget
        )}, ditambah mengurangi ${stats.smallLeaksCount} transaksi kecil di bawah Rp50rb.`
      : 'Belum ada pengeluaran tercatat di periode ini. Pertahankan dengan menyisihkan tabungan di awal periode.';
  }

  if (q.includes('boros') || q.includes('terbesar') || q.includes('banyak')) {
    const top = stats.buckets[0];
    return top
      ? `Pengeluaran terbesar pada ${window.label.toLowerCase()} adalah ${top.name} sebesar ${formatRupiah(
          top.amountIdr
        )} (${top.count} transaksi).`
      : 'Belum ada pengeluaran pada periode ini.';
  }

  if (q.includes('tabung') || q.includes('invest') || q.includes('gaji') || q.includes('sisa')) {
    return `Dari basis gaji ${formatRupiah(budgetSummary.salaryBasisIdr)}, total terpakai & tersimpan saat ini ${formatRupiah(
      budgetSummary.totalUsedIdr
    )} (${budgetSummary.totalAllocatedPercent}% teralokasi). Dana tabungan & investasi periode berjalan tercatat ${formatRupiah(
      budgetSummary.totalSavedAndInvestedIdr
    )}.`;
  }

  const days = Math.max(1, Math.ceil((window.endMillis - window.startMillis) / 86_400_000));
  return `Ringkasan ${window.label.toLowerCase()}: total keluar ${formatRupiah(
    stats.totalExpense
  )} (rata-rata ${formatRupiah(Math.trunc(stats.totalExpense / days))}/hari) vs masuk ${formatRupiah(
    stats.totalIncome
  )}. Pos terbesar adalah ${stats.buckets[0]?.name ?? 'belum ada'}. Anda dapat menyebut nama kategori spesifik (misal "makan", "kopi", atau "belanja") untuk analisis lebih detail.`;
}
