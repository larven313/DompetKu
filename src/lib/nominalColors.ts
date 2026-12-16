import { TransactionType } from '../types/finance';
import { formatRupiah } from './accounting';

export interface NominalPresentation {
  formatted: string;
  colorClass: string;
  tone: 'POSITIVE' | 'NEGATIVE' | 'NEUTRAL';
}

/**
 * Aturan pewarnaan nominal konsisten DompetKu:
 * - Positif (+Rp...): Hijau kontras (#16A34A light / #4ADE80 dark)
 * - Negatif (-Rp...): Merah (#DC2626 light / #F87171 dark)
 * - Transfer Antardompet (tanpa +/-): Netral
 */
export function presentTransactionNominal(
  type: TransactionType,
  amountIdr: number,
  interestOrFeeIdr = 0,
  hideBalance = false
): NominalPresentation {
  if (hideBalance) {
    const tone: NominalPresentation['tone'] =
      type === 'TRANSFER'
        ? 'NEUTRAL'
        : type === 'INCOME' || type === 'DEBT_BORROW' || type === 'RECEIVABLE_COLLECT'
        ? 'POSITIVE'
        : type === 'ADJUSTMENT'
        ? amountIdr > 0
          ? 'POSITIVE'
          : amountIdr < 0
          ? 'NEGATIVE'
          : 'NEUTRAL'
        : 'NEGATIVE';

    const prefix = tone === 'POSITIVE' ? '+Rp••••••' : tone === 'NEGATIVE' ? '-Rp••••••' : 'Rp••••••';
    return {
      formatted: prefix,
      colorClass:
        tone === 'POSITIVE'
          ? 'text-[#16A34A] dark:text-[#4ADE80]'
          : tone === 'NEGATIVE'
          ? 'text-[#DC2626] dark:text-[#F87171]'
          : 'text-slate-600 dark:text-slate-300',
      tone,
    };
  }

  switch (type) {
    case 'INCOME':
    case 'DEBT_BORROW':
    case 'RECEIVABLE_COLLECT':
      return {
        formatted: formatRupiah(Math.abs(amountIdr), true),
        colorClass: 'text-[#16A34A] dark:text-[#4ADE80]',
        tone: 'POSITIVE',
      };
    case 'EXPENSE':
    case 'DEBT_REPAY':
    case 'RECEIVABLE_LEND': {
      const totalOut = Math.abs(amountIdr) + Math.max(0, interestOrFeeIdr);
      return {
        formatted: formatRupiah(-totalOut),
        colorClass: 'text-[#DC2626] dark:text-[#F87171]',
        tone: 'NEGATIVE',
      };
    }
    case 'TRANSFER':
      return {
        formatted: formatRupiah(Math.abs(amountIdr), false),
        colorClass: 'text-slate-600 dark:text-slate-300',
        tone: 'NEUTRAL',
      };
    case 'ADJUSTMENT':
      if (amountIdr > 0) {
        return {
          formatted: formatRupiah(amountIdr, true),
          colorClass: 'text-[#16A34A] dark:text-[#4ADE80]',
          tone: 'POSITIVE',
        };
      }
      if (amountIdr < 0) {
        return {
          formatted: formatRupiah(amountIdr),
          colorClass: 'text-[#DC2626] dark:text-[#F87171]',
          tone: 'NEGATIVE',
        };
      }
      return {
        formatted: formatRupiah(0),
        colorClass: 'text-slate-600 dark:text-slate-300',
        tone: 'NEUTRAL',
      };
  }
}
