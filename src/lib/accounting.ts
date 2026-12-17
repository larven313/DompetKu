import {
  BudgetAllocation,
  BudgetSettings,
  Category,
  CustomIntervalUnit,
  RecurrenceFrequency,
  Transaction,
  Wallet,
} from '../types/finance';

const MONTHS_ID = ['Jan', 'Feb', 'Mar', 'Apr', 'Mei', 'Jun', 'Jul', 'Agu', 'Sep', 'Okt', 'Nov', 'Des'];

export function formatRupiah(amountIdr: number, showPlusSign = false): string {
  const abs = Math.abs(Math.trunc(amountIdr));
  const formatted = abs.toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  if (amountIdr < 0) return `-Rp${formatted}`;
  if (amountIdr > 0 && showPlusSign) return `+Rp${formatted}`;
  return `Rp${formatted}`;
}

export function formatDateId(epochMillis: number): string {
  const d = new Date(epochMillis);
  const dd = String(d.getDate()).padStart(2, '0');
  const mmm = MONTHS_ID[d.getMonth()];
  const yyyy = d.getFullYear();
  return `${dd} ${mmm} ${yyyy}`;
}

export function toDateInputValue(epochMillis: number): string {
  const d = new Date(epochMillis);
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

export function fromDateInputValue(dateStr: string): number {
  const [y, m, d] = dateStr.split('-').map(Number);
  if (!y || !m || !d) return Date.now();
  return new Date(y, m - 1, d, 12, 0, 0, 0).getTime();
}

export function formatRupiahWithDotSpace(amountIdr: number): string {
  const abs = Math.abs(Math.trunc(amountIdr));
  const formatted = abs.toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return amountIdr < 0 ? `-Rp. ${formatted}` : `Rp. ${formatted}`;
}

export function formatLiveExpressionDisplay(expression: string): string {
  const cleaned = expression
    .replace(/\./g, '')
    .replace(/,/g, '')
    .replace(/\*/g, '×')
    .replace(/x/gi, '×')
    .replace(/\//g, '÷')
    .replace(/\s+/g, '');

  if (!cleaned) return 'Rp. 0';

  let out = '';
  let numBuf = '';
  let previousOperator: string | null = null;

  const flush = () => {
    if (!numBuf) return;
    const isScalarFactor = previousOperator === '×' || previousOperator === '÷';
    const parsed = Number(numBuf);
    if (isScalarFactor) {
      out += Number.isFinite(parsed)
        ? Math.abs(Math.trunc(parsed)).toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.')
        : numBuf;
    } else if (Number.isFinite(parsed)) {
      out += formatRupiahWithDotSpace(parsed);
    } else {
      out += `Rp. ${numBuf}`;
    }
    numBuf = '';
  };

  for (const ch of cleaned) {
    if (/\d/.test(ch)) {
      numBuf += ch;
    } else if (['+', '-', '×', '÷'].includes(ch)) {
      flush();
      out += ` ${ch} `;
      previousOperator = ch;
    }
  }
  flush();
  return out.trim() || 'Rp. 0';
}

export function evaluateMiniCalculator(
  expression: string
): { ok: true; value: number } | { ok: false; error: string } {
  const cleaned = expression
    .replace(/\./g, '')
    .replace(/,/g, '')
    .replace(/×/g, '*')
    .replace(/x/gi, '*')
    .replace(/÷/g, '/')
    .replace(/\s+/g, '')
    .trim();

  if (!cleaned) return { ok: false, error: 'Ekspresi kosong' };
  if (!/^-?\d+([+\-*/]\d+)*$/.test(cleaned)) {
    return { ok: false, error: 'Gunakan angka dan operator +, -, ×, ÷' };
  }

  const tokens: string[] = [];
  let numBuf = '';
  for (let i = 0; i < cleaned.length; i++) {
    const ch = cleaned[i];
    if (/\d/.test(ch) || (ch === '-' && i === 0)) {
      numBuf += ch;
    } else {
      tokens.push(numBuf);
      tokens.push(ch);
      numBuf = '';
    }
  }
  if (numBuf) tokens.push(numBuf);

  const addSub: (string | number)[] = [];
  let acc = Number(tokens[0]);
  for (let i = 1; i < tokens.length; i += 2) {
    const op = tokens[i];
    const rhs = Number(tokens[i + 1]);
    if (op === '*') {
      acc = acc * rhs;
    } else if (op === '/') {
      if (rhs === 0) return { ok: false, error: 'Tidak dapat membagi dengan nol' };
      acc = Math.trunc(acc / rhs);
    } else {
      addSub.push(acc, op);
      acc = rhs;
    }
  }
  addSub.push(acc);

  let total = Number(addSub[0]);
  for (let i = 1; i < addSub.length; i += 2) {
    const op = addSub[i];
    const rhs = Number(addSub[i + 1]);
    if (op === '+') total += rhs;
    if (op === '-') total -= rhs;
  }

  if (!Number.isSafeInteger(total) || total < 0) {
    return { ok: false, error: 'Nominal hasil harus bilangan bulat positif' };
  }
  return { ok: true, value: total };
}

export function computeNextOccurrence(
  fromEpochMillis: number,
  frequency: RecurrenceFrequency,
  customIntervalValue = 1,
  customIntervalUnit: CustomIntervalUnit = 'MONTHS'
): number {
  const safeVal = Math.max(1, Math.trunc(customIntervalValue));
  const d = new Date(fromEpochMillis);
  switch (frequency) {
    case 'DAILY':
      d.setDate(d.getDate() + 1);
      break;
    case 'WEEKLY':
      d.setDate(d.getDate() + 7);
      break;
    case 'MONTHLY':
      d.setMonth(d.getMonth() + 1);
      break;
    case 'YEARLY':
      d.setFullYear(d.getFullYear() + 1);
      break;
    case 'CUSTOM':
      if (customIntervalUnit === 'DAYS') d.setDate(d.getDate() + safeVal);
      if (customIntervalUnit === 'WEEKS') d.setDate(d.getDate() + safeVal * 7);
      if (customIntervalUnit === 'MONTHS') d.setMonth(d.getMonth() + safeVal);
      if (customIntervalUnit === 'YEARS') d.setFullYear(d.getFullYear() + safeVal);
      break;
  }
  return d.getTime();
}

export function calculateWalletDeltas(tx: Transaction): Array<{ walletId: number; deltaIdr: number }> {
  if (tx.isDraft || tx.deletedAt) return [];
  switch (tx.type) {
    case 'INCOME':
    case 'DEBT_BORROW':
    case 'RECEIVABLE_COLLECT':
      return [{ walletId: tx.sourceWalletId, deltaIdr: tx.amountIdr }];
    case 'EXPENSE':
    case 'RECEIVABLE_LEND':
    case 'DEBT_REPAY':
      return [{ walletId: tx.sourceWalletId, deltaIdr: -(tx.amountIdr + tx.interestOrFeeIdr) }];
    case 'TRANSFER':
      if (!tx.destinationWalletId || tx.destinationWalletId === tx.sourceWalletId) return [];
      return [
        { walletId: tx.sourceWalletId, deltaIdr: -(tx.amountIdr + tx.interestOrFeeIdr) },
        { walletId: tx.destinationWalletId, deltaIdr: tx.amountIdr },
      ];
    case 'ADJUSTMENT':
      return [{ walletId: tx.sourceWalletId, deltaIdr: tx.amountIdr }];
  }
}

export function calculateCycleBounds(cycleStartDay: number): { startMillis: number; endMillis: number } {
  const safeDay = Math.min(28, Math.max(1, cycleStartDay));
  const now = new Date();
  const start =
    now.getDate() >= safeDay
      ? new Date(now.getFullYear(), now.getMonth(), safeDay, 0, 0, 0, 0)
      : new Date(now.getFullYear(), now.getMonth() - 1, safeDay, 0, 0, 0, 0);
  const end = new Date(start.getFullYear(), start.getMonth() + 1, safeDay, 0, 0, 0, 0);
  return { startMillis: start.getTime(), endMillis: end.getTime() - 1 };
}

export function calculateSummary(transactions: Transaction[], wallets: Wallet[], cycleStartDay: number) {
  const { startMillis, endMillis } = calculateCycleBounds(cycleStartDay);
  let totalIncome = 0;
  let totalExpense = 0;

  for (const tx of transactions) {
    if (tx.isDraft || tx.deletedAt) continue;
    if (tx.occurredAt < startMillis || tx.occurredAt > endMillis) continue;
    if (tx.type === 'INCOME') totalIncome += tx.amountIdr;
    if (tx.type === 'EXPENSE') totalExpense += tx.amountIdr;
    if (tx.type === 'DEBT_REPAY' || tx.type === 'TRANSFER') totalExpense += tx.interestOrFeeIdr;
  }

  let liquid = 0;
  let investments = 0;
  let creditLiability = 0;
  for (const w of wallets) {
    if (w.isArchived) continue;
    if (w.type === 'INVESTMENT') investments += w.balanceIdr;
    else if (w.type === 'CREDIT_CARD') {
      if (w.balanceIdr < 0) creditLiability += -w.balanceIdr;
      else liquid += w.balanceIdr;
    } else {
      liquid += w.balanceIdr;
    }
  }

  return {
    startMillis,
    endMillis,
    totalIncome,
    totalExpense,
    netCashflow: totalIncome - totalExpense,
    liquid,
    investments,
    creditLiability,
    netWorth: liquid + investments - creditLiability,
  };
}

export type BudgetAllocationStatus = 'AMAN' | 'HAMPIR_HABIS' | 'MELEBIHI' | 'TERCAPAI';

export interface BudgetAllocationProgress {
  allocation: BudgetAllocation;
  allocatedIdr: number;
  usedIdr: number;
  remainingIdr: number;
  progressRatio: number;
  status: BudgetAllocationStatus;
}

export interface UnbudgetedCategorySummary {
  categoryId: number;
  categoryName: string;
  iconKey: string;
  colorHex: string;
  totalIdr: number;
  txCount: number;
}

export interface BudgetSummary {
  periodStartAt: number | null;
  lastSalaryTx: Transaction | null;
  salaryBasisIdr: number;
  isUsingManualBasis: boolean;
  totalAllocatedPercent: number;
  remainingPercent: number;
  totalAllocatedIdr: number;
  totalExpenseUsedIdr: number;
  totalSavedAndInvestedIdr: number;
  totalUsedIdr: number;
  periodExpenseCount: number;
  totalAllPostedExpenseCount: number;
  unbudgetedExpenseIdr: number;
  unbudgetedCategories: UnbudgetedCategorySummary[];
  items: BudgetAllocationProgress[];
}

function startOfDayMillis(epochMillis: number): number {
  const d = new Date(epochMillis);
  return new Date(d.getFullYear(), d.getMonth(), d.getDate(), 0, 0, 0, 0).getTime();
}

export function resolveSalaryCategoryId(categories: Category[], configuredId: number | null): number | null {
  if (configuredId != null && categories.some((c) => c.id === configuredId)) {
    return configuredId;
  }
  const byName = categories.find(
    (c) => !c.parentId && c.kind === 'INCOME' && c.name.toLowerCase().includes('gaji')
  );
  if (byName) return byName.id;
  const byIcon = categories.find((c) => !c.parentId && c.kind === 'INCOME' && c.iconKey === 'salary');
  return byIcon?.id ?? null;
}

export function isSalaryTransaction(
  tx: Transaction,
  categories: Category[],
  salaryCategoryId: number | null
): boolean {
  if (tx.type !== 'INCOME' || tx.isDraft || tx.deletedAt) return false;
  const targetCatId = resolveSalaryCategoryId(categories, salaryCategoryId);
  if (targetCatId != null) {
    if (tx.categoryId === targetCatId || tx.subCategoryId === targetCatId) return true;
    const subCat = tx.subCategoryId != null ? categories.find((c) => c.id === tx.subCategoryId) : undefined;
    if (subCat?.parentId === targetCatId) return true;
  }
  const txCat = tx.categoryId != null ? categories.find((c) => c.id === tx.categoryId) : undefined;
  const txSub = tx.subCategoryId != null ? categories.find((c) => c.id === tx.subCategoryId) : undefined;
  return (
    txCat?.iconKey === 'salary' ||
    txSub?.iconKey === 'salary' ||
    (txCat?.name.toLowerCase().includes('gaji') ?? false) ||
    (txSub?.name.toLowerCase().includes('gaji') ?? false)
  );
}

export function createDefaultBudgetSettings(categories: Category[]): BudgetSettings {
  const findExpCat = (keyword: string, fallbackIdx: number): Category | undefined =>
    categories.find((c) => !c.parentId && c.kind === 'EXPENSE' && c.name.toLowerCase().includes(keyword)) ??
    categories.filter((c) => !c.parentId && c.kind === 'EXPENSE')[fallbackIdx];

  const foodCat = findExpCat('makan', 0);
  const billsCat = findExpCat('tagihan', 1);
  const groceriesCat = findExpCat('belanja', 3);
  const salaryCatId = resolveSalaryCategoryId(categories, null);

  return {
    salaryCategoryId: salaryCatId,
    manualBaseSalaryIdr: 0,
    lastManualResetAt: null,
    lastManualResetAnchorTxId: null,
    allocations: [
      {
        id: 1,
        name: 'Makan & Minuman',
        targetKind: 'EXPENSE_CATEGORY',
        percentage: 30,
        categoryId: foodCat?.id,
        iconKey: foodCat?.iconKey ?? 'food',
        colorHex: foodCat?.colorHex ?? '#EA580C',
      },
      {
        id: 2,
        name: 'Belanja & Kebutuhan',
        targetKind: 'EXPENSE_CATEGORY',
        percentage: 20,
        categoryId: groceriesCat?.id,
        iconKey: groceriesCat?.iconKey ?? 'groceries',
        colorHex: groceriesCat?.colorHex ?? '#0D9488',
      },
      {
        id: 3,
        name: 'Tagihan & Utilitas',
        targetKind: 'EXPENSE_CATEGORY',
        percentage: 20,
        categoryId: billsCat?.id,
        iconKey: billsCat?.iconKey ?? 'bills',
        colorHex: billsCat?.colorHex ?? '#0284C7',
      },
      {
        id: 4,
        name: 'Tabungan',
        targetKind: 'SAVINGS',
        percentage: 20,
        iconKey: 'wallet',
        colorHex: '#047857',
      },
      {
        id: 5,
        name: 'Investasi',
        targetKind: 'INVESTMENT',
        percentage: 10,
        iconKey: 'invest',
        colorHex: '#7C3AED',
      },
    ],
  };
}

export function calculateBudgetSummary(
  transactions: Transaction[],
  wallets: Wallet[],
  categories: Category[],
  settings: BudgetSettings
): BudgetSummary {
  const posted = transactions.filter((tx) => !tx.isDraft && !tx.deletedAt);
  const salaryCatId = resolveSalaryCategoryId(categories, settings.salaryCategoryId);

  const salaryTxs = posted
    .filter((tx) => isSalaryTransaction(tx, categories, salaryCatId))
    .sort((a, b) => {
      const dayDiff = startOfDayMillis(b.occurredAt) - startOfDayMillis(a.occurredAt);
      if (dayDiff !== 0) return dayDiff;
      if (b.id !== a.id) return b.id - a.id;
      return b.occurredAt - a.occurredAt;
    });

  const latestSalary = salaryTxs[0] ?? null;
  const manualResetAt = settings.lastManualResetAt ?? 0;
  const manualAnchorId = settings.lastManualResetAnchorTxId ?? 0;

  const isManualResetNewer =
    manualResetAt > 0 &&
    (latestSalary == null ||
      startOfDayMillis(manualResetAt) > startOfDayMillis(latestSalary.occurredAt) ||
      (startOfDayMillis(manualResetAt) === startOfDayMillis(latestSalary.occurredAt) &&
        manualAnchorId >= latestSalary.id));

  const activeSalaryTx = isManualResetNewer ? null : latestSalary;
  const periodStartAt = isManualResetNewer
    ? manualResetAt
    : activeSalaryTx != null
    ? activeSalaryTx.occurredAt
    : null;

  const isUsingManualBasis = activeSalaryTx == null;
  const salaryBasisIdr =
    activeSalaryTx != null ? activeSalaryTx.amountIdr : Math.max(0, settings.manualBaseSalaryIdr);

  const periodTxs = posted.filter((tx) => {
    if (isManualResetNewer) {
      const txDay = startOfDayMillis(tx.occurredAt);
      const resetDay = startOfDayMillis(manualResetAt);
      if (txDay < resetDay) return false;
      if (txDay === resetDay && tx.id <= manualAnchorId) return false;
      return true;
    }
    if (activeSalaryTx == null) return true;
    if (tx.id === activeSalaryTx.id) return false;
    const txDay = startOfDayMillis(tx.occurredAt);
    const salaryDay = startOfDayMillis(activeSalaryTx.occurredAt);
    if (txDay < salaryDay) return false;
    if (
      txDay === salaryDay &&
      isSalaryTransaction(tx, categories, salaryCatId) &&
      tx.id < activeSalaryTx.id
    ) {
      return false;
    }
    return true;
  });

  const walletsById = new Map<number, Wallet>();
  for (const w of wallets) walletsById.set(w.id, w);

  const categoriesById = new Map<number, Category>();
  for (const c of categories) categoriesById.set(c.id, c);

  const matchesCategory = (
    alloc: BudgetAllocation,
    txCategoryId: number | undefined,
    txSubCategoryId: number | undefined
  ): boolean => {
    const targetCategoryId = alloc.categoryId;
    const targetCat = targetCategoryId != null ? categoriesById.get(targetCategoryId) : undefined;
    if (targetCat != null) {
      if (targetCat.parentId != null) {
        return txSubCategoryId === targetCategoryId || txCategoryId === targetCategoryId;
      }
      if (txCategoryId === targetCategoryId || txSubCategoryId === targetCategoryId) return true;
      if (txSubCategoryId != null) {
        return categoriesById.get(txSubCategoryId)?.parentId === targetCategoryId;
      }
      return false;
    }
    // Fallback berdasarkan kata kunci nama bila categoryId kosong/terhapus
    const allocNorm = alloc.name.toLowerCase();
    const txCatName = (txCategoryId != null ? categoriesById.get(txCategoryId)?.name : undefined)?.toLowerCase() ?? '';
    const txSubName = (txSubCategoryId != null ? categoriesById.get(txSubCategoryId)?.name : undefined)?.toLowerCase() ?? '';
    if (!txCatName && !txSubName) return false;
    const firstWord = allocNorm.split(/[\s&/]+/)[0];
    if (firstWord.length >= 4 && (txCatName.includes(firstWord) || txSubName.includes(firstWord))) {
      return true;
    }
    return false;
  };

  let totalExpenseUsedIdr = 0;
  let totalSavedAndInvestedIdr = 0;

  const items: BudgetAllocationProgress[] = settings.allocations.map((alloc) => {
    const allocatedIdr = Math.round((salaryBasisIdr * alloc.percentage) / 100);
    let usedIdr = 0;

    if (alloc.targetKind === 'EXPENSE_CATEGORY') {
      for (const tx of periodTxs) {
        if (tx.type !== 'EXPENSE') continue;
        if (tx.splits.length > 0) {
          for (const sp of tx.splits) {
            if (matchesCategory(alloc, sp.categoryId, sp.subCategoryId)) {
              usedIdr += sp.amountIdr;
            }
          }
        } else if (matchesCategory(alloc, tx.categoryId, tx.subCategoryId)) {
          usedIdr += tx.amountIdr;
        }
      }
      totalExpenseUsedIdr += usedIdr;
    } else {
      const isSavings = alloc.targetKind === 'SAVINGS';
      for (const tx of periodTxs) {
        if (tx.type === 'TRANSFER' && tx.destinationWalletId != null) {
          const dest = walletsById.get(tx.destinationWalletId);
          if (!dest) continue;
          const matchesSpecificWallet = alloc.walletId != null && dest.id === alloc.walletId;
          const matchesDefaultType =
            alloc.walletId == null &&
            (isSavings
              ? dest.type === 'SAVINGS_DEPOSIT' ||
                dest.name.toLowerCase().includes('tabung') ||
                dest.name.toLowerCase().includes('deposito')
              : dest.type === 'INVESTMENT' ||
                dest.name.toLowerCase().includes('invest') ||
                dest.name.toLowerCase().includes('reksa') ||
                dest.name.toLowerCase().includes('saham') ||
                dest.name.toLowerCase().includes('bibit') ||
                dest.name.toLowerCase().includes('emas'));
          if (matchesSpecificWallet || matchesDefaultType) {
            usedIdr += tx.amountIdr;
          }
        } else if (tx.type === 'EXPENSE' && alloc.categoryId != null) {
          if (tx.splits.length > 0) {
            for (const sp of tx.splits) {
              if (matchesCategory(alloc, sp.categoryId, sp.subCategoryId)) {
                usedIdr += sp.amountIdr;
              }
            }
          } else if (matchesCategory(alloc, tx.categoryId, tx.subCategoryId)) {
            usedIdr += tx.amountIdr;
          }
        }
      }
      totalSavedAndInvestedIdr += usedIdr;
    }

    const remainingIdr = allocatedIdr - usedIdr;
    const progressRatio = allocatedIdr > 0 ? usedIdr / allocatedIdr : usedIdr > 0 ? 1 : 0;

    let status: BudgetAllocationStatus = 'AMAN';
    if (alloc.targetKind === 'EXPENSE_CATEGORY') {
      if (allocatedIdr > 0 && usedIdr > allocatedIdr) status = 'MELEBIHI';
      else if (allocatedIdr === 0 && usedIdr > 0) status = 'MELEBIHI';
      else if (progressRatio >= 0.8) status = 'HAMPIR_HABIS';
    } else {
      if (allocatedIdr > 0 && usedIdr >= allocatedIdr) status = 'TERCAPAI';
    }

    return {
      allocation: alloc,
      allocatedIdr,
      usedIdr,
      remainingIdr,
      progressRatio,
      status,
    };
  });

  // Hitung pengeluaran periode aktif yang belum tertaut ke pos anggaran mana pun
  const unbudgetedMap = new Map<number, UnbudgetedCategorySummary>();
  let unbudgetedExpenseIdr = 0;

  const isCoveredByAnyAllocation = (catId: number | undefined, subId: number | undefined): boolean =>
    settings.allocations.some(
      (a) =>
        (a.targetKind === 'EXPENSE_CATEGORY' || a.categoryId != null) &&
        matchesCategory(a, catId, subId)
    );

  const trackUnbudgeted = (catId: number | undefined, subId: number | undefined, amount: number) => {
    if (amount <= 0 || isCoveredByAnyAllocation(catId, subId)) return;
    unbudgetedExpenseIdr += amount;
    const resolvedCat =
      (catId != null ? categoriesById.get(catId) : undefined) ??
      (subId != null ? categoriesById.get(subId) : undefined);
    const parentCat =
      resolvedCat?.parentId != null
        ? categoriesById.get(resolvedCat.parentId) ?? resolvedCat
        : resolvedCat;
    if (!parentCat) return;
    const cur = unbudgetedMap.get(parentCat.id);
    if (cur) {
      cur.totalIdr += amount;
      cur.txCount += 1;
    } else {
      unbudgetedMap.set(parentCat.id, {
        categoryId: parentCat.id,
        categoryName: parentCat.name,
        iconKey: parentCat.iconKey,
        colorHex: parentCat.colorHex,
        totalIdr: amount,
        txCount: 1,
      });
    }
  };

  let periodExpenseCount = 0;
  for (const tx of periodTxs) {
    if (tx.type !== 'EXPENSE') continue;
    periodExpenseCount += 1;
    if (tx.splits.length > 0) {
      for (const sp of tx.splits) trackUnbudgeted(sp.categoryId, sp.subCategoryId, sp.amountIdr);
    } else {
      trackUnbudgeted(tx.categoryId, tx.subCategoryId, tx.amountIdr);
    }
  }

  const totalAllPostedExpenseCount = posted.filter((tx) => tx.type === 'EXPENSE').length;
  const unbudgetedCategories = Array.from(unbudgetedMap.values()).sort(
    (a, b) => b.totalIdr - a.totalIdr
  );

  const totalAllocatedPercent = settings.allocations.reduce((sum, a) => sum + a.percentage, 0);
  const totalAllocatedIdr = items.reduce((sum, item) => sum + item.allocatedIdr, 0);

  return {
    periodStartAt,
    lastSalaryTx: activeSalaryTx,
    salaryBasisIdr,
    isUsingManualBasis,
    totalAllocatedPercent,
    remainingPercent: 100 - totalAllocatedPercent,
    totalAllocatedIdr,
    totalExpenseUsedIdr,
    totalSavedAndInvestedIdr,
    totalUsedIdr: totalExpenseUsedIdr + totalSavedAndInvestedIdr,
    periodExpenseCount,
    totalAllPostedExpenseCount,
    unbudgetedExpenseIdr,
    unbudgetedCategories,
    items,
  };
}

