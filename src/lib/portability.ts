import * as XLSX from 'xlsx';
import { jsPDF } from 'jspdf';
import { Category, Transaction, TransactionType, Wallet } from '../types/finance';
import { formatDateId, formatRupiah, toDateInputValue } from './accounting';

export interface ImportedEntry {
  occurredAt: number;
  type: TransactionType;
  amountIdr: number;
  feeIdr: number;
  sourceWalletName: string;
  destinationWalletName?: string;
  categoryName?: string;
  subCategoryName?: string;
  merchantName: string;
  note: string;
  receiptCode?: string;
}

const HEADERS = [
  'Tanggal',
  'Tipe',
  'Nominal',
  'Biaya Admin',
  'Dompet Sumber',
  'Dompet Tujuan',
  'Kategori',
  'Sub Kategori',
  'Judul',
  'Catatan',
  'Kode Struk',
];

function typeToIndonesian(type: TransactionType): string {
  switch (type) {
    case 'INCOME':
      return 'Pemasukan';
    case 'EXPENSE':
      return 'Pengeluaran';
    case 'TRANSFER':
      return 'Transfer';
    case 'ADJUSTMENT':
      return 'Penyesuaian';
    case 'DEBT_BORROW':
      return 'Pinjam Utang';
    case 'DEBT_REPAY':
      return 'Bayar Utang';
    case 'RECEIVABLE_LEND':
      return 'Beri Piutang';
    case 'RECEIVABLE_COLLECT':
      return 'Terima Piutang';
    default:
      return type;
  }
}

function escapeCsvCell(val: string): string {
  if (/[,"\n;]/.test(val)) {
    return `"${val.replace(/"/g, '""')}"`;
  }
  return val;
}

function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

export type ExportDatePreset = 'TODAY' | 'THIS_WEEK' | 'THIS_MONTH' | 'ALL_TIME' | 'CUSTOM';

export interface ExportDateRange {
  preset: ExportDatePreset;
  label: string;
  fileSuffix: string;
  startMillis: number | null;
  endMillis: number | null;
}

const MONTHS_SHORT_ID = ['Jan', 'Feb', 'Mar', 'Apr', 'Mei', 'Jun', 'Jul', 'Agu', 'Sep', 'Okt', 'Nov', 'Des'];

function parseLocalDateBounds(dateStr: string): { start: number; end: number } | null {
  const match = dateStr.trim().match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/);
  if (!match) return null;
  const y = Number(match[1]);
  const m = Number(match[2]) - 1;
  const d = Number(match[3]);
  return {
    start: new Date(y, m, d, 0, 0, 0, 0).getTime(),
    end: new Date(y, m, d, 23, 59, 59, 999).getTime(),
  };
}

export function resolveExportDateRange(
  preset: ExportDatePreset,
  customStartDate?: string,
  customEndDate?: string,
  nowMs: number = Date.now()
): ExportDateRange {
  const now = new Date(nowMs);
  const y = now.getFullYear();
  const m = now.getMonth();
  const d = now.getDate();

  if (preset === 'TODAY') {
    const start = new Date(y, m, d, 0, 0, 0, 0).getTime();
    const end = new Date(y, m, d, 23, 59, 59, 999).getTime();
    return {
      preset,
      label: `Hari Ini (${formatDateId(start)})`,
      fileSuffix: `hari_ini_${toDateInputValue(start)}`,
      startMillis: start,
      endMillis: end,
    };
  }

  if (preset === 'THIS_WEEK') {
    const daysSinceMonday = (now.getDay() + 6) % 7;
    const monday = new Date(y, m, d - daysSinceMonday, 0, 0, 0, 0);
    const sunday = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + 6, 23, 59, 59, 999);
    const start = monday.getTime();
    const end = sunday.getTime();
    return {
      preset,
      label: `Minggu Ini (${formatDateId(start)} – ${formatDateId(end)})`,
      fileSuffix: `minggu_ini_${toDateInputValue(start)}`,
      startMillis: start,
      endMillis: end,
    };
  }

  if (preset === 'THIS_MONTH') {
    const start = new Date(y, m, 1, 0, 0, 0, 0).getTime();
    const end = new Date(y, m + 1, 0, 23, 59, 59, 999).getTime();
    return {
      preset,
      label: `Bulan Ini (${MONTHS_SHORT_ID[m]} ${y})`,
      fileSuffix: `bulan_ini_${y}_${String(m + 1).padStart(2, '0')}`,
      startMillis: start,
      endMillis: end,
    };
  }

  if (preset === 'CUSTOM') {
    const todayFallback = {
      start: new Date(y, m, d, 0, 0, 0, 0).getTime(),
      end: new Date(y, m, d, 23, 59, 59, 999).getTime(),
    };
    const parsedStart = customStartDate ? parseLocalDateBounds(customStartDate) : null;
    const parsedEnd = customEndDate ? parseLocalDateBounds(customEndDate) : null;
    const sBounds = parsedStart ?? parsedEnd ?? todayFallback;
    const eBounds = parsedEnd ?? parsedStart ?? todayFallback;
    const start = Math.min(sBounds.start, eBounds.start);
    const end = Math.max(sBounds.end, eBounds.end);
    return {
      preset,
      label: `Custom (${formatDateId(start)} – ${formatDateId(end)})`,
      fileSuffix: `${toDateInputValue(start)}_sd_${toDateInputValue(end)}`,
      startMillis: start,
      endMillis: end,
    };
  }

  return {
    preset: 'ALL_TIME',
    label: 'Sepanjang Masa',
    fileSuffix: 'sepanjang_masa',
    startMillis: null,
    endMillis: null,
  };
}

export function filterTransactionsForExport(
  transactions: Transaction[],
  range?: ExportDateRange
): Transaction[] {
  return transactions.filter((t) => {
    if (t.deletedAt || t.isDraft) return false;
    if (range?.startMillis != null && t.occurredAt < range.startMillis) return false;
    if (range?.endMillis != null && t.occurredAt > range.endMillis) return false;
    return true;
  });
}

export function calculateExportRangeSummary(
  transactions: Transaction[],
  netWorth: number,
  range?: ExportDateRange
): { netWorth: number; totalIncome: number; totalExpense: number } {
  const filtered = filterTransactionsForExport(transactions, range);
  let totalIncome = 0;
  let totalExpense = 0;
  for (const tx of filtered) {
    if (tx.type === 'INCOME') totalIncome += tx.amountIdr;
    if (tx.type === 'EXPENSE') totalExpense += tx.amountIdr;
    if (tx.type === 'DEBT_REPAY' || tx.type === 'TRANSFER') totalExpense += tx.interestOrFeeIdr;
  }
  return { netWorth, totalIncome, totalExpense };
}

function buildExportRows(
  transactions: Transaction[],
  wallets: Wallet[],
  categories: Category[],
  range?: ExportDateRange
): Array<Array<string | number>> {
  const walletMap = new Map(wallets.map((w) => [w.id, w.name]));
  const catMap = new Map(categories.map((c) => [c.id, c.name]));

  return filterTransactionsForExport(transactions, range).map((tx) => [
    toDateInputValue(tx.occurredAt),
    typeToIndonesian(tx.type),
    tx.amountIdr,
    tx.interestOrFeeIdr,
    walletMap.get(tx.sourceWalletId) ?? 'Dompet',
    tx.destinationWalletId ? walletMap.get(tx.destinationWalletId) ?? '' : '',
    tx.categoryId ? catMap.get(tx.categoryId) ?? '' : '',
    tx.subCategoryId ? catMap.get(tx.subCategoryId) ?? '' : '',
    tx.merchantName,
    tx.note,
    tx.receiptCode ?? '',
  ]);
}

export function exportTransactionsCsv(
  transactions: Transaction[],
  wallets: Wallet[],
  categories: Category[],
  range?: ExportDateRange
) {
  const resolvedRange = range ?? resolveExportDateRange('ALL_TIME');
  const rows = buildExportRows(transactions, wallets, categories, resolvedRange);
  const lines = [
    HEADERS.map(escapeCsvCell).join(','),
    ...rows.map((r) => r.map((c) => escapeCsvCell(String(c))).join(',')),
  ];
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' });
  downloadBlob(blob, `dompetku_transaksi_${resolvedRange.fileSuffix}.csv`);
}

export function exportTemplateCsv() {
  const sampleRows = [
    ['2026-12-01', 'Pemasukan', '8500000', '0', 'Bank BSI', '', 'Gaji', 'Gaji Pokok', '', 'Gaji Desember', ''],
    ['2026-12-03', 'Pengeluaran', '450000', '0', 'OVO', '', 'Tagihan & Utilitas', 'Listrik', '', 'Token Listrik PLN', ''],
    ['2026-12-04', 'Transfer', '500000', '2500', 'Bank BSI', 'GoPay', '', '', 'Top Up GoPay', 'Transfer antardompet', ''],
  ];
  const lines = [
    HEADERS.map(escapeCsvCell).join(','),
    ...sampleRows.map((r) => r.map((c) => escapeCsvCell(c)).join(',')),
  ];
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8;' });
  downloadBlob(blob, 'template_import_dompetku.csv');
}

export function exportTransactionsXlsx(
  transactions: Transaction[],
  wallets: Wallet[],
  categories: Category[],
  range?: ExportDateRange
) {
  const resolvedRange = range ?? resolveExportDateRange('ALL_TIME');
  const rows = buildExportRows(transactions, wallets, categories, resolvedRange);
  const worksheet = XLSX.utils.aoa_to_sheet([HEADERS, ...rows]);
  const workbook = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(workbook, worksheet, 'Transaksi DompetKu');
  XLSX.writeFile(workbook, `dompetku_transaksi_${resolvedRange.fileSuffix}.xlsx`);
}

export function exportTransactionsPdf(
  transactions: Transaction[],
  wallets: Wallet[],
  categories: Category[],
  summary: { netWorth: number; totalIncome: number; totalExpense: number },
  range?: ExportDateRange
) {
  const resolvedRange = range ?? resolveExportDateRange('ALL_TIME');
  const rangeSummary = range
    ? calculateExportRangeSummary(transactions, summary.netWorth, resolvedRange)
    : summary;
  const doc = new jsPDF({ orientation: 'portrait', unit: 'pt', format: 'a4' });
  const pageWidth = doc.internal.pageSize.getWidth();
  const pageHeight = doc.internal.pageSize.getHeight();
  const margin = 36;

  doc.setFillColor(6, 78, 59);
  doc.rect(0, 0, pageWidth, 84, 'F');
  doc.setTextColor(255, 255, 255);
  doc.setFontSize(18);
  doc.text('Laporan Keuangan DompetKu', margin, 34);
  doc.setFontSize(10);
  doc.setTextColor(167, 243, 208);
  doc.text(`Periode: ${resolvedRange.label}  •  Dicetak offline ${formatDateId(Date.now())}`, margin, 56);

  let y = 108;
  doc.setTextColor(15, 23, 42);
  doc.setFontSize(12);
  doc.text(`Ringkasan Periode (${resolvedRange.label})`, margin, y);
  y += 18;
  doc.setFontSize(10);
  doc.text(`Kekayaan Bersih saat ini : ${formatRupiah(rangeSummary.netWorth)}`, margin, y);
  y += 14;
  doc.setTextColor(22, 163, 74);
  doc.text(`Total Pemasukan Periode  : ${formatRupiah(rangeSummary.totalIncome, true)}`, margin, y);
  y += 14;
  doc.setTextColor(220, 38, 38);
  doc.text(`Total Pengeluaran Periode: ${formatRupiah(-rangeSummary.totalExpense)}`, margin, y);
  y += 14;
  doc.setDrawColor(203, 213, 225);
  doc.line(margin, y, pageWidth - margin, y);
  y += 18;

  const posted = filterTransactionsForExport(transactions, resolvedRange);
  doc.setTextColor(15, 23, 42);
  doc.setFontSize(12);
  doc.text(`Daftar Transaksi (${posted.length})`, margin, y);
  y += 18;

  const walletMap = new Map(wallets.map((w) => [w.id, w.name]));
  const catMap = new Map(categories.map((c) => [c.id, c.name]));

  doc.setFontSize(9.5);
  for (const tx of posted) {
    if (y > pageHeight - 44) {
      doc.addPage();
      y = 42;
    }
    const dateStr = toDateInputValue(tx.occurredAt);
    const typeLabel = typeToIndonesian(tx.type);
    const title = (tx.note || tx.merchantName || (tx.categoryId ? catMap.get(tx.categoryId) : '') || typeLabel).slice(0, 26);
    const catOrWallet = ((tx.categoryId ? catMap.get(tx.categoryId) : walletMap.get(tx.sourceWalletId)) ?? '').slice(0, 16);

    doc.setTextColor(30, 41, 59);
    doc.text(`${dateStr}  |  ${typeLabel}  |  ${title}  |  ${catOrWallet}`, margin, y);

    const isPositive = tx.type === 'INCOME' || tx.type === 'DEBT_BORROW' || tx.type === 'RECEIVABLE_COLLECT' || (tx.type === 'ADJUSTMENT' && tx.amountIdr > 0);
    const isNegative = tx.type === 'EXPENSE' || tx.type === 'DEBT_REPAY' || tx.type === 'RECEIVABLE_LEND' || (tx.type === 'ADJUSTMENT' && tx.amountIdr < 0);
    const signed = isNegative ? -(Math.abs(tx.amountIdr) + tx.interestOrFeeIdr) : tx.amountIdr;

    if (isPositive) doc.setTextColor(22, 163, 74);
    else if (isNegative) doc.setTextColor(220, 38, 38);
    else doc.setTextColor(71, 85, 105);

    const amtStr = formatRupiah(signed, isPositive);
    doc.text(amtStr, pageWidth - margin, y, { align: 'right' });

    y += 6;
    doc.line(margin, y, pageWidth - margin, y);
    y += 13;
  }

  doc.save(`dompetku_laporan_${resolvedRange.fileSuffix}.pdf`);
}

// --- Backup & Restore Terenkripsi AES-256-GCM (.dkbackup) via Web Crypto API ---
function toBase64(bytes: Uint8Array): string {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function fromBase64(str: string): Uint8Array {
  const binary = atob(str);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

async function deriveAesKey(passphrase: string, salt: Uint8Array): Promise<CryptoKey> {
  const enc = new TextEncoder();
  const baseKey = await crypto.subtle.importKey(
    'raw',
    enc.encode(passphrase),
    'PBKDF2',
    false,
    ['deriveKey']
  );
  return crypto.subtle.deriveKey(
    {
      name: 'PBKDF2',
      salt: salt.buffer as ArrayBuffer,
      iterations: 120_000,
      hash: 'SHA-256',
    },
    baseKey,
    { name: 'AES-GCM', length: 256 },
    false,
    ['encrypt', 'decrypt']
  );
}

export async function exportEncryptedBackup(payload: unknown, passphrase: string) {
  if (!passphrase || passphrase.length < 4) {
    throw new Error('Masukkan sandi enkripsi minimal 4 karakter');
  }
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const key = await deriveAesKey(passphrase, salt);
  const encoded = new TextEncoder().encode(JSON.stringify(payload));
  const cipherBuffer = await crypto.subtle.encrypt({ name: 'AES-GCM', iv }, key, encoded);

  const envelope = {
    app: 'DompetKu',
    version: 4,
    cipher: 'AES-256-GCM',
    createdAt: Date.now(),
    salt: toBase64(salt),
    iv: toBase64(iv),
    ciphertext: toBase64(new Uint8Array(cipherBuffer)),
  };

  const blob = new Blob([JSON.stringify(envelope, null, 2)], { type: 'application/json' });
  const stamp = toDateInputValue(Date.now());
  downloadBlob(blob, `dompetku_backup_${stamp}.dkbackup`);
}

export async function importEncryptedBackup<T>(file: File, passphrase: string): Promise<T> {
  if (!passphrase) {
    throw new Error('Sandi dekripsi wajib diisi');
  }
  const text = await file.text();
  let parsed: { app?: string; cipher?: string; salt?: string; iv?: string; ciphertext?: string };
  try {
    parsed = JSON.parse(text);
  } catch {
    throw new Error('Format file arsip .dkbackup tidak valid');
  }
  if (!parsed.salt || !parsed.iv || !parsed.ciphertext) {
    throw new Error('File tidak memiliki header enkripsi AES-256-GCM DompetKu');
  }

  const salt = fromBase64(parsed.salt);
  const iv = fromBase64(parsed.iv);
  const ciphertext = fromBase64(parsed.ciphertext);
  const key = await deriveAesKey(passphrase, salt);

  try {
    const plainBuf = await crypto.subtle.decrypt(
      { name: 'AES-GCM', iv: iv.buffer as ArrayBuffer },
      key,
      ciphertext.buffer as ArrayBuffer
    );
    return JSON.parse(new TextDecoder().decode(plainBuf)) as T;
  } catch {
    throw new Error('Sandi salah atau file arsip rusak');
  }
}

function parseRupiahWithSign(raw: string): { amount: number; negative: boolean } {
  const trimmed = String(raw ?? '').trim();
  if (!trimmed) return { amount: 0, negative: false };
  const negative = trimmed.startsWith('-') || (trimmed.startsWith('(') && trimmed.endsWith(')'));
  const withoutDecimals = trimmed.replace(/[.,]\d{2}$/, '');
  const digits = withoutDecimals.replace(/\D/g, '');
  return { amount: Number(digits || 0), negative };
}

function parseFlexibleDate(raw: unknown): number {
  if (typeof raw === 'number' && raw >= 20000 && raw <= 80000) {
    const base = Date.UTC(1899, 11, 30);
    return base + Math.trunc(raw) * 86_400_000;
  }
  const s = String(raw ?? '').trim();
  if (!s) return Date.now();

  const iso = s.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$/);
  if (iso) {
    return new Date(Number(iso[1]), Number(iso[2]) - 1, Number(iso[3]), 12, 0, 0).getTime();
  }
  const dmy = s.match(/^(\d{1,2})[-/](\d{1,2})[-/](\d{2,4})$/);
  if (dmy) {
    const yr = dmy[3].length === 2 ? Number(`20${dmy[3]}`) : Number(dmy[3]);
    return new Date(yr, Number(dmy[2]) - 1, Number(dmy[1]), 12, 0, 0).getTime();
  }
  const parsed = Date.parse(s);
  return Number.isFinite(parsed) ? parsed : Date.now();
}

function parseCsvMatrix(text: string): string[][] {
  const clean = text.replace(/^\uFEFF/, '').trim();
  if (!clean) return [];
  const firstLine = clean.split(/\r?\n/)[0] ?? '';
  const commas = (firstLine.match(/,/g) ?? []).length;
  const semis = (firstLine.match(/;/g) ?? []).length;
  const tabs = (firstLine.match(/\t/g) ?? []).length;
  const delim = tabs >= commas && tabs >= semis && tabs > 0 ? '\t' : semis > commas ? ';' : ',';

  const rows: string[][] = [];
  let row: string[] = [];
  let cell = '';
  let inQuotes = false;

  for (let i = 0; i < clean.length; i++) {
    const ch = clean[i];
    if (ch === '"') {
      if (inQuotes && clean[i + 1] === '"') {
        cell += '"';
        i++;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === delim && !inQuotes) {
      row.push(cell.trim());
      cell = '';
    } else if ((ch === '\n' || ch === '\r') && !inQuotes) {
      if (ch === '\r' && clean[i + 1] === '\n') i++;
      row.push(cell.trim());
      cell = '';
      if (row.some((c) => c !== '')) rows.push(row);
      row = [];
    } else {
      cell += ch;
    }
  }
  if (cell !== '' || row.length > 0) {
    row.push(cell.trim());
    if (row.some((c) => c !== '')) rows.push(row);
  }
  return rows;
}

function mapMatrixToEntries(matrix: Array<Array<unknown>>): ImportedEntry[] {
  const nonEmpty = matrix.filter((r) => r.some((c) => String(c ?? '').trim() !== ''));
  if (nonEmpty.length === 0) return [];

  const firstRow = nonEmpty[0].map((c) => String(c ?? '').trim().toLowerCase());
  const hasHeader = firstRow.some(
    (c) =>
      c.includes('tanggal') ||
      c.includes('date') ||
      c.includes('tgl') ||
      c.includes('nominal') ||
      c.includes('amount') ||
      c.includes('kategori') ||
      c.includes('dompet')
  );
  const headers = hasHeader ? firstRow : HEADERS.map((h) => h.toLowerCase());
  const dataRows = hasHeader ? nonEmpty.slice(1) : nonEmpty;

  const findCol = (...kws: string[]) => headers.findIndex((h) => kws.some((k) => h === k || h.includes(k)));
  const dateCol = Math.max(0, findCol('tanggal', 'date', 'tgl'));
  const typeCol = findCol('tipe', 'type', 'jenis');
  const amountCol = findCol('nominal', 'amount', 'jumlah', 'total') >= 0 ? findCol('nominal', 'amount', 'jumlah', 'total') : 2;
  const feeCol = findCol('biaya admin', 'admin', 'fee');
  const sourceCol = findCol('dompet sumber', 'sumber', 'dompet', 'wallet', 'rekening');
  const destCol = findCol('dompet tujuan', 'tujuan', 'destination');
  const catCol = findCol('kategori', 'category');
  const subCatCol = findCol('sub kategori', 'subkategori', 'sub');
  const titleCol = findCol('judul', 'merchant', 'toko', 'deskripsi', 'uraian');
  const noteCol = findCol('catatan', 'keterangan', 'note');
  const receiptCol = findCol('kode struk', 'struk', 'receipt');

  const hasSignedAmounts =
    typeCol < 0 &&
    dataRows.some((row) => parseRupiahWithSign(String(row[amountCol] ?? '')).negative);

  const out: ImportedEntry[] = [];
  for (const row of dataRows) {
    const rawAmount = String(row[amountCol] ?? '');
    const { amount, negative } = parseRupiahWithSign(rawAmount);
    if (amount <= 0) continue;

    const rawType = typeCol >= 0 ? String(row[typeCol] ?? '').toLowerCase() : '';
    const destName = destCol >= 0 ? String(row[destCol] ?? '').trim() : '';
    let txType: TransactionType = 'EXPENSE';
    if (rawType.includes('transfer') || rawType.includes('pindah') || (!rawType && destName)) {
      txType = 'TRANSFER';
    } else if (
      rawType.includes('pemasukan') ||
      rawType.includes('income') ||
      rawType.includes('kredit') ||
      rawType === 'cr'
    ) {
      txType = 'INCOME';
    } else if (negative) {
      txType = 'EXPENSE';
    } else if (!rawType && (hasSignedAmounts || rawAmount.trim().startsWith('+'))) {
      txType = 'INCOME';
    }

    const fee = feeCol >= 0 ? parseRupiahWithSign(String(row[feeCol] ?? '')).amount : 0;
    const rawCat = catCol >= 0 ? String(row[catCol] ?? '').trim() : '';
    let cat = rawCat;
    let sub = subCatCol >= 0 ? String(row[subCatCol] ?? '').trim() : '';
    if (!sub && subCatCol < 0 && rawCat.includes(' - ')) {
      const [pCat, pSub] = rawCat.split(' - ', 2);
      cat = pCat.trim();
      sub = pSub.trim();
    }
    const title = titleCol >= 0 ? String(row[titleCol] ?? '').trim() : '';

    out.push({
      occurredAt: parseFlexibleDate(row[dateCol]),
      type: txType,
      amountIdr: amount,
      feeIdr: fee,
      sourceWalletName: (sourceCol >= 0 ? String(row[sourceCol] ?? '').trim() : '') || 'Uang Cash',
      destinationWalletName: destName || undefined,
      categoryName: cat || undefined,
      subCategoryName: sub || undefined,
      merchantName: txType === 'TRANSFER' ? title || 'Transfer' : '',
      note: noteCol >= 0 ? String(row[noteCol] ?? '').trim() || title : title,
      receiptCode: receiptCol >= 0 ? String(row[receiptCol] ?? '').trim() || undefined : undefined,
    });
  }
  return out;
}

function parsePdfTextStrings(rawBytes: Uint8Array): ImportedEntry[] {
  const decoded = new TextDecoder('latin1').decode(rawBytes);
  const literalSegments: string[] = [];
  const tjMatches = decoded.matchAll(/\(([^()\\]*(?:\\.[^()\\]*)*)\)/g);
  for (const m of tjMatches) {
    literalSegments.push(m[1].replace(/\\([()\\])/g, '$1'));
  }
  const combinedText = `${literalSegments.join(' ')}\n${decoded}`;
  const lines = combinedText
    .split(/\r?\n|(?=\d{4}-\d{2}-\d{2})/)
    .map((l) => l.trim())
    .filter(Boolean);

  const dateRe = /(\d{4}[-/]\d{2}[-/]\d{2}|\d{1,2}[-/]\d{1,2}[-/]\d{2,4})/;
  const moneyRe = /([+-]?\s*(?:Rp\.?\s*)?\d{1,3}(?:[.,]\d{3})+|[+-]?\s*Rp\.?\s*\d{4,12})/gi;
  const results: ImportedEntry[] = [];

  for (const line of lines) {
    const dm = line.match(dateRe);
    if (!dm) continue;
    const after = line.slice((dm.index ?? 0) + dm[0].length);
    const monies = Array.from(after.matchAll(moneyRe));
    if (monies.length === 0) continue;

    const chosen = monies[monies.length - 1];
    const { amount, negative } = parseRupiahWithSign(chosen[0]);
    if (amount < 100) continue;

    const lower = line.toLowerCase();
    const type: TransactionType = lower.includes('transfer')
      ? 'TRANSFER'
      : lower.includes('pemasukan') || lower.includes('income') || chosen[0].trim().startsWith('+')
      ? 'INCOME'
      : negative
      ? 'EXPENSE'
      : 'EXPENSE';

    const title = after
      .slice(0, chosen.index ?? after.length)
      .replace(/\|/g, ' ')
      .replace(/\b(pengeluaran|pemasukan|transfer|expense|income)\b/gi, '')
      .trim()
      .slice(0, 48);

    results.push({
      occurredAt: parseFlexibleDate(dm[0]),
      type,
      amountIdr: amount,
      feeIdr: 0,
      sourceWalletName: 'Dompet Impor',
      categoryName: type === 'INCOME' ? 'Gaji' : 'Lainnya',
      merchantName: type === 'TRANSFER' ? title || 'Transfer PDF' : '',
      note: title || 'Diimpor dari PDF',
    });
  }
  return results;
}

export async function parseImportedFile(file: File): Promise<ImportedEntry[]> {
  const lower = file.name.toLowerCase();
  if (lower.endsWith('.xlsx') || lower.endsWith('.xls')) {
    const buffer = await file.arrayBuffer();
    const wb = XLSX.read(buffer, { type: 'array' });
    const firstSheetName = wb.SheetNames[0];
    if (!firstSheetName) return [];
    const matrix = XLSX.utils.sheet_to_json<Array<unknown>>(wb.Sheets[firstSheetName], { header: 1, raw: true });
    return mapMatrixToEntries(matrix);
  }

  if (lower.endsWith('.pdf')) {
    const buffer = new Uint8Array(await file.arrayBuffer());
    const entries = parsePdfTextStrings(buffer);
    if (entries.length === 0) {
      throw new Error(
        'PDF hasil scan gambar hanya dapat dibaca OCR offline di aplikasi Android, atau gunakan file CSV / Excel (.xlsx) di browser.'
      );
    }
    return entries;
  }

  const text = await file.text();
  return mapMatrixToEntries(parseCsvMatrix(text));
}
