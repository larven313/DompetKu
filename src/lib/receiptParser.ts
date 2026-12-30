export interface ParsedReceiptResult {
  merchantName: string;
  amountIdr: number;
  receiptCode?: string;
  confidenceNote: string;
}

const IGNORE_KEYWORDS = [
  'KEMBALI',
  'KEMBALIAN',
  'CHANGE',
  'TUNAI',
  'CASH',
  'DISKON',
  'DISC',
  'POTONGAN',
  'HEMAT',
  'VOUCHER',
  'POIN',
  'POINT',
  'PPN',
  'TAX',
  'NPWP',
  'TELP',
  'PHONE',
  'TERIMA KASIH',
  'QTY',
  'PCS',
];

const STRONG_TOTAL_KEYWORDS = [
  'TOTAL BELANJA',
  'TOTAL BAYAR',
  'GRAND TOTAL',
  'TOTAL HARGA',
  'JUMLAH BAYAR',
  'TOTAL TAGIHAN',
  'TOTAL NETT',
  'TOTAL AKHIR',
  'BAYAR QRIS',
  'TOTAL QRIS',
];

const WEAK_TOTAL_KEYWORDS = ['TOTAL', 'TAGIHAN', 'JUMLAH'];

function isIgnoredLine(line: string): boolean {
  const upper = line.toUpperCase();
  if (STRONG_TOTAL_KEYWORDS.some((k) => upper.includes(k))) return false;
  return IGNORE_KEYWORDS.some((k) => upper.includes(k));
}

export function extractRupiahCandidatesFromLine(line: string): number[] {
  const sanitized = line
    .replace(/\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b/g, ' ')
    .replace(/\b\d{1,2}:\d{2}(?::\d{2})?\b/g, ' ');
  const regex = /(?:rp\.?\s*)?([0-9][0-9OoIl|.,]{2,15})/gi;
  const results: number[] = [];
  let match: RegExpExecArray | null;
  while ((match = regex.exec(sanitized)) !== null) {
    const raw = match[1];
    const hasSep = raw.includes('.') || raw.includes(',');
    if (!hasSep && raw.length > 9) continue;
    const fixed = raw
      .replace(/[Oo]/g, '0')
      .replace(/[lI|]/g, '1')
      .replace(/S/g, '5')
      .replace(/[.,]+$/, '');
    const withoutDecimals = fixed.replace(/[.,]\d{2}$/, '');
    const digits = withoutDecimals.replace(/\D/g, '');
    if (digits.length < 3 || digits.length > 9) continue;
    const value = Number(digits);
    if (!hasSep && !/rp/i.test(match[0]) && value >= 1990 && value <= 2040) continue;
    if (value >= 100 && value <= 100_000_000) results.push(value);
  }
  return results;
}

function extractLabelPrefix(line: string): string {
  return line
    .replace(/(?:Rp\.?|IDR)\s*[0-9OoIl|SB.,\s-]+/gi, '')
    .replace(/\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2})?/g, '')
    .replace(/[:=]+$/g, '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 36);
}

export function learnReceiptProfileFromExample(
  merchantName: string,
  rawText: string,
  correctTotalIdr: number
) {
  const lines = rawText
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean);
  let totalLabelHint = '';
  let useNextLine = false;

  for (let i = lines.length - 1; i >= 0; i--) {
    const amounts = extractRupiahCandidatesFromLine(lines[i]);
    if (amounts.includes(correctTotalIdr)) {
      const label = extractLabelPrefix(lines[i]);
      if (label.length >= 3) {
        totalLabelHint = label;
        useNextLine = false;
        break;
      }
      if (i > 0) {
        const prevLabel = extractLabelPrefix(lines[i - 1]);
        if (prevLabel.length >= 3 && !isIgnoredLine(prevLabel)) {
          totalLabelHint = prevLabel;
          useNextLine = true;
          break;
        }
      }
    }
  }

  return {
    merchantKeyword: merchantName.trim() || 'Toko',
    totalLabelHint,
    useNextLine,
    sampleText: rawText.slice(0, 2000),
    correctedAmountIdr: Math.max(0, Math.round(correctTotalIdr)),
  };
}

export function parseReceiptTextWithProfiles(
  rawText: string,
  profiles: Array<{
    merchantKeyword: string;
    totalLabelHint: string;
    useNextLine: boolean;
    updatedAt: number;
  }> = []
): ParsedReceiptResult {
  const lines = rawText
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean);
  const lowerAll = rawText.toLowerCase();

  const matchedProfile = [...profiles]
    .sort((a, b) => b.updatedAt - a.updatedAt)
    .find((p) => p.merchantKeyword.trim() && lowerAll.includes(p.merchantKeyword.trim().toLowerCase()));

  const knownBrands = ['Alfamart', 'Alfamidi', 'Indomaret', 'Super Indo', 'Hypermart', 'Kopi Kenangan', 'KFC'];
  const joinedTop = lines.slice(0, 6).join(' ');
  const detectedBrand = knownBrands.find((b) => joinedTop.toLowerCase().includes(b.toLowerCase()));
  const merchantName =
    matchedProfile?.merchantKeyword ||
    detectedBrand ||
    lines.find((l) => /[a-z]/i.test(l) && !/total|struk|kasir|npwp/i.test(l))?.slice(0, 42) ||
    'Struk Belanja';

  let amountIdr = 0;
  let confidenceNote = '';

  if (matchedProfile?.totalLabelHint) {
    const hint = matchedProfile.totalLabelHint.toLowerCase();
    for (let i = lines.length - 1; i >= 0; i--) {
      if (lines[i].toLowerCase().includes(hint) && !isIgnoredLine(lines[i])) {
        const primaryLine = matchedProfile.useNextLine ? lines[i + 1] ?? '' : lines[i];
        const fallbackLine = matchedProfile.useNextLine ? lines[i] : lines[i + 1] ?? '';
        const candidate =
          extractRupiahCandidatesFromLine(primaryLine).slice(-1)[0] ??
          extractRupiahCandidatesFromLine(fallbackLine).slice(-1)[0] ??
          0;
        if (candidate > 0) {
          amountIdr = candidate;
          confidenceNote = `Menggunakan data latih ${matchedProfile.merchantKeyword}`;
          break;
        }
      }
    }
  }

  const searchKeywords = (keywords: string[], exclude: string[] = []) => {
    for (let i = lines.length - 1; i >= 0; i--) {
      const upper = lines[i].toUpperCase();
      if (isIgnoredLine(lines[i])) continue;
      if (exclude.some((ex) => upper.includes(ex))) continue;
      if (keywords.some((kw) => upper.includes(kw))) {
        const same = extractRupiahCandidatesFromLine(lines[i]).slice(-1)[0] ?? 0;
        if (same > 0) return same;
        const next = lines[i + 1] && !isIgnoredLine(lines[i + 1])
          ? extractRupiahCandidatesFromLine(lines[i + 1]).slice(-1)[0] ?? 0
          : 0;
        if (next > 0) return next;
      }
    }
    return 0;
  };

  if (!amountIdr) {
    amountIdr = searchKeywords(STRONG_TOTAL_KEYWORDS);
    if (amountIdr) confidenceNote = 'Terdeteksi dari baris Total Bayar';
  }
  if (!amountIdr) {
    amountIdr = searchKeywords(WEAK_TOTAL_KEYWORDS, ['SUBTOTAL', 'SUB TOTAL']);
    if (amountIdr) confidenceNote = 'Terdeteksi dari baris Total';
  }
  if (!amountIdr) {
    amountIdr = searchKeywords(['SUBTOTAL', 'SUB TOTAL']);
    if (amountIdr) confidenceNote = 'Terdeteksi dari Subtotal — mohon periksa kembali';
  }
  if (!amountIdr) {
    const allNums = lines
      .filter((l) => !isIgnoredLine(l))
      .flatMap((l) => extractRupiahCandidatesFromLine(l));
    amountIdr = allNums.length ? Math.max(...allNums) : 0;
    if (amountIdr) confidenceNote = 'Estimasi otomatis — mohon koreksi bila kurang tepat';
  }

  const receiptMatch = rawText.match(/(?:NO\.?|INV|TRX|REF|STRUK|KODE|BON)[:\s#-]*([A-Z0-9-]{5,24})/i);
  return {
    merchantName,
    amountIdr,
    receiptCode: receiptMatch?.[1],
    confidenceNote,
  };
}

export function computeNextSalaryDueMillis(cycleStartDay: number, now = new Date()): number {
  const safeDay = Math.min(28, Math.max(1, cycleStartDay));
  const candidate = new Date(now.getFullYear(), now.getMonth(), safeDay, 8, 0, 0, 0);
  if (candidate.getTime() < new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()) {
    candidate.setMonth(candidate.getMonth() + 1);
  }
  return candidate.getTime();
}
