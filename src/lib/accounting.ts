import { Transaction, Wallet } from '../types/finance';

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

export function evaluateMiniCalculator(expression: string): { ok: true; value: number } | { ok: false; error: string } {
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
    return { ok: false, error: 'Gunakan angka dan operator +, -, *, /' };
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
