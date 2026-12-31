import {
  AiAgentMessage,
  AiAgentTransactionProposal,
  BudgetSettings,
  Category,
  RecurringRule,
  Transaction,
  Wallet,
} from '../types/finance';
import { formatRupiah } from './accounting';

const CATEGORY_HINTS: Array<[string, string[]]> = [
  [
    'Makanan',
    [
      'mie', 'mi ', 'ayam', 'bakso', 'soto', 'nasi', 'goreng', 'kopi', 'coffee',
      'es teh', 'teh', 'minum', 'makan', 'sate', 'martabak', 'roti', 'snack',
      'jajan', 'kafe', 'cafe', 'resto', 'warteg', 'padang', 'geprek', 'seblak',
      'pizza', 'burger', 'susu', 'boba', 'matcha', 'sarapan', 'hangout',
    ],
  ],
  [
    'Transportasi',
    [
      'gojek', 'goride', 'gocar', 'grab', 'maxim', 'ojol', 'ojek', 'taxi', 'taksi',
      'bluebird', 'bensin', 'pertamax', 'pertalite', 'solar', 'spbu', 'parkir',
      'tol', 'etoll', 'e-toll', 'kereta', 'krl', 'mrt', 'lrt', 'tj', 'transjakarta',
      'bus', 'angkot', 'pesawat', 'tiket',
    ],
  ],
  [
    'Belanja',
    [
      'alfamart', 'alfa', 'indomaret', 'supermarket', 'shopee', 'tokopedia', 'lazada',
      'tiktok', 'baju', 'celana', 'sepatu', 'sabun', 'shampoo', 'odol', 'beras',
      'telur', 'sayur', 'buah', 'groceries', 'belanja', 'pasar', 'minimarket',
    ],
  ],
  [
    'Tagihan',
    [
      'listrik', 'pln', 'token', 'air', 'pdam', 'wifi', 'internet', 'indihome',
      'biznet', 'pulsa', 'paket data', 'kuota', 'telkomsel', 'xl', 'indosat',
      'sewa', 'kos', 'kontrakan', 'cicilan', 'bpjs', 'asuransi', 'pajak', 'netflix',
      'spotify', 'youtube',
    ],
  ],
  [
    'Kesehatan',
    ['obat', 'apotek', 'kimia farma', 'dokter', 'rumah sakit', 'klinik', 'vitamin', 'skincare', 'medis'],
  ],
  [
    'Hiburan',
    ['nonton', 'bioskop', 'xxi', 'cgv', 'game', 'steam', 'karaoke', 'konser', 'liburan', 'hotel', 'wisata'],
  ],
  ['Pendidikan', ['buku', 'kursus', 'kuliah', 'sekolah', 'spp', 'alat tulis', 'print', 'fotokopi']],
  ['Gaji', ['gaji', 'gajian', 'payroll', 'honor', 'upah']],
  ['Bonus', ['bonus', 'thr', 'insentif', 'komisi', 'hadiah', 'angpao', 'cashback']],
  ['Investasi', ['dividen', 'kupon', 'return', 'reksa dana', 'saham', 'bibit', 'bareksa']],
];

const INCOME_KEYWORDS = [
  'gaji', 'gajian', 'bonus', 'thr', 'dapat uang', 'dapat ', 'terima ', 'pemasukan',
  'masuk ', 'dividen', 'komisi', 'freelance', 'bayaran', 'jual ', 'penjualan', 'refund', 'cashback',
];

const TRANSFER_KEYWORDS = ['transfer ', 'tf ', 'pindah ', 'kirim ke '];

const QUESTION_HINTS = [
  '?', 'berapa', 'apa ', 'apa?', 'siapa', 'mana', 'sisa', 'total', 'ringkas',
  'rangkum', 'analisis', 'evaluasi', 'paling', 'terbesar', 'hemat', 'boros',
  'anggaran', 'budget', 'saldo', 'dompet', 'tagihan', 'rekomen', 'saran', 'tips', 'cek ',
];

const newId = () => `ai_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;

const escapeRegex = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

function extractShorthandAmount(text: string): number | null {
  const jt = /(?:rp\.?\s*)?(\d+(?:[.,]\d+)?)\s*(jt|juta)\b/i.exec(text);
  if (jt) {
    const v = parseFloat(jt[1].replace(',', '.'));
    if (Number.isFinite(v) && v > 0) return Math.round(v * 1_000_000);
  }
  const rb = /(?:rp\.?\s*)?(\d+(?:[.,]\d+)?)\s*(k|rb|ribu)\b/i.exec(text);
  if (rb) {
    const v = parseFloat(rb[1].replace(',', '.'));
    if (Number.isFinite(v) && v > 0) return Math.round(v * 1_000);
  }
  const full = /(?:rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,12})(?:[.,]00)?\b/i.exec(text);
  if (full) {
    const digits = full[1].replace(/\D/g, '');
    const v = parseInt(digits, 10);
    if (Number.isFinite(v) && v > 0) return v;
  }
  return null;
}

function detectRelativeDateMillis(text: string, fallbackMillis: number): number {
  const lower = text.toLowerCase();
  const base = new Date(fallbackMillis);
  const daysAgo = /(\d+)\s*hari\s*lalu/.exec(lower);
  if (daysAgo) {
    const n = parseInt(daysAgo[1], 10) || 0;
    const d = new Date(base.getFullYear(), base.getMonth(), base.getDate() - n, 12, 0, 0);
    return d.getTime();
  }
  if (lower.includes('kemarin')) {
    const d = new Date(base.getFullYear(), base.getMonth(), base.getDate() - 1, 12, 0, 0);
    return d.getTime();
  }
  return fallbackMillis;
}

function findBestWalletMatch(textLower: string, wallets: Wallet[]): Wallet | null {
  for (const w of wallets) {
    const wn = w.name.toLowerCase();
    if (wn && textLower.includes(wn)) return w;
    const tokens = wn.split(/[^a-z0-9]+/).filter((t) => t.length >= 3 && t !== 'bank' && t !== 'uang');
    if (tokens.some((tok) => new RegExp(`\\b${escapeRegex(tok)}\\b`).test(textLower))) {
      return w;
    }
  }
  if (textLower.includes('tunai') || textLower.includes('cash')) {
    return wallets.find((w) => /cash|tunai/i.test(w.name)) ?? null;
  }
  return null;
}

function findWalletsInOrder(textLower: string, wallets: Wallet[]): Wallet[] {
  const hits: Array<{ idx: number; wallet: Wallet }> = [];
  for (const w of wallets) {
    const tokens = w.name
      .toLowerCase()
      .split(/[^a-z0-9]+/)
      .filter((t) => t.length >= 3 && t !== 'bank' && t !== 'uang');
    let bestIdx = -1;
    for (const tok of tokens) {
      const m = new RegExp(`\\b${escapeRegex(tok)}\\b`).exec(textLower);
      if (m && (bestIdx === -1 || m.index < bestIdx)) bestIdx = m.index;
    }
    if (bestIdx >= 0) hits.push({ idx: bestIdx, wallet: w });
  }
  hits.sort((a, b) => a.idx - b.idx);
  const seen = new Set<number>();
  return hits.filter((h) => (seen.has(h.wallet.id) ? false : (seen.add(h.wallet.id), true))).map((h) => h.wallet);
}

function detectSharedWallet(input: string, wallets: Wallet[]): Wallet | null {
  const trimmed = input.trim();
  const shared = /\b(?:semua|semuanya|all)\s+(?:pake|pakai|via|dari|lewat|menggunakan|ke)\s+([a-zA-Z0-9\s._-]+)$/i.exec(trimmed);
  if (shared) return findBestWalletMatch(shared[1].trim().toLowerCase(), wallets);
  const tail = /\b(?:pake|pakai|via|menggunakan)\s+([a-zA-Z0-9._-]+)$/i.exec(trimmed);
  if (tail) return findBestWalletMatch(tail[1].trim().toLowerCase(), wallets);
  return null;
}

function guessCategory(textLower: string, type: 'EXPENSE' | 'INCOME', categories: Category[]): Category | null {
  const pool = categories.filter((c) => c.kind === type);
  if (pool.length === 0) return null;
  for (const [groupKey, keywords] of CATEGORY_HINTS) {
    if (keywords.some((kw) => textLower.includes(kw))) {
      const matched = pool.find((c) => c.name.toLowerCase().includes(groupKey.toLowerCase()));
      if (matched) return matched;
    }
  }
  const direct = pool.find((c) =>
    c.name
      .toLowerCase()
      .split(/[^a-z0-9]+/)
      .filter((w) => w.length >= 3)
      .some((w) => textLower.includes(w))
  );
  if (direct) return direct;
  return pool.find((c) => !c.parentId) ?? pool[0] ?? null;
}

function cleanMerchantLabel(segment: string, wallets: Wallet[]): string {
  let cleaned = segment
    .replace(/(?:rp\.?\s*)?\d+(?:[.,]\d+)*\s*(?:jt|juta|k|rb|ribu)?\b/gi, ' ')
    .replace(/\b(?:pake|pakai|via|dari|lewat|menggunakan|sebesar|senilai|transfer|tf|buat|beli)\b/gi, ' ');
  for (const w of wallets) {
    w.name
      .split(/[^a-zA-Z0-9]+/)
      .filter((t) => t.length >= 3 && !/^bank$|^uang$/i.test(t))
      .forEach((tok) => {
        cleaned = cleaned.replace(new RegExp(`\\b${escapeRegex(tok)}\\b`, 'gi'), ' ');
      });
  }
  cleaned = cleaned
    .replace(/\b(?:ke|di|dan|cash|tunai)\s*$/i, ' ')
    .replace(/\s+/g, ' ')
    .replace(/^[ ,.\-:]+|[ ,.\-:]+$/g, '')
    .slice(0, 40);
  if (!cleaned) return '';
  return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
}

export function parseMultiTransactions(
  input: string,
  wallets: Wallet[],
  categories: Category[],
  defaultWalletId: number | null,
  nowMillis: number = Date.now()
): AiAgentTransactionProposal[] {
  const activeWallets = wallets.filter((w) => !w.isArchived);
  const trimmed = input.trim();
  if (!trimmed || activeWallets.length === 0 || !/\d/.test(trimmed)) return [];

  const globalDateMillis = detectRelativeDateMillis(trimmed, nowMillis);
  const globalWallet = detectSharedWallet(trimmed, activeWallets);
  const cleanedInput = trimmed
    .replace(/\b(?:semua|semuanya|all)\s+(?:pake|pakai|via|dari|lewat|menggunakan|ke)\s+[a-zA-Z0-9\s._-]+$/i, '')
    .replace(/\b(?:kemarin|hari ini|tadi|\d+\s*hari\s*lalu)\b/gi, '')
    .trim();

  const segments = cleanedInput
    .split(/[,;\n]+|\s+(?:dan|sama|trus|terus)\s+/i)
    .map((s) => s.trim())
    .filter(Boolean);

  const fallbackWalletId =
    activeWallets.find((w) => w.id === defaultWalletId)?.id ?? activeWallets[0].id;

  const proposals: AiAgentTransactionProposal[] = [];

  for (const seg of segments) {
    const segLower = seg.toLowerCase();
    const amount = extractShorthandAmount(seg);
    if (!amount || amount <= 0) continue;

    const isTransfer =
      TRANSFER_KEYWORDS.some((kw) => segLower.startsWith(kw) || segLower.includes(` ${kw}`)) &&
      segLower.includes(' ke ');
    const isIncome = !isTransfer && INCOME_KEYWORDS.some((kw) => segLower.includes(kw));
    const type: 'EXPENSE' | 'INCOME' | 'TRANSFER' = isTransfer
      ? 'TRANSFER'
      : isIncome
      ? 'INCOME'
      : 'EXPENSE';

    const guessed = new Set<string>();
    let walletId: number | null = globalWallet?.id ?? null;
    let destinationWalletId: number | null = null;

    if (isTransfer) {
      const matched = findWalletsInOrder(segLower, activeWallets);
      if (matched.length >= 2) {
        walletId = matched[0].id;
        destinationWalletId = matched[1].id;
      } else if (matched.length === 1) {
        walletId = globalWallet?.id ?? fallbackWalletId;
        destinationWalletId = matched[0].id;
        guessed.add('dompet asal');
      } else {
        walletId = fallbackWalletId;
        destinationWalletId = activeWallets.find((w) => w.id !== fallbackWalletId)?.id ?? null;
        guessed.add('dompet');
      }
    } else {
      const segWallet = findBestWalletMatch(segLower, activeWallets);
      if (segWallet) {
        walletId = segWallet.id;
      } else if (walletId === null) {
        walletId = fallbackWalletId;
        guessed.add('dompet');
      } else {
        guessed.add('dompet');
      }
    }

    let categoryId: number | null = null;
    if (type !== 'TRANSFER') {
      const cat = guessCategory(segLower, type, categories);
      if (cat) {
        categoryId = cat.id;
        guessed.add('kategori');
      }
    }

    const merchantName =
      cleanMerchantLabel(seg, activeWallets) ||
      (type === 'TRANSFER' ? 'Transfer Saldo' : type === 'INCOME' ? 'Pemasukan' : 'Pengeluaran');

    proposals.push({
      id: newId(),
      type,
      amountIdr: amount,
      merchantName,
      note: seg.slice(0, 120),
      walletId: walletId ?? fallbackWalletId,
      destinationWalletId,
      categoryId,
      occurredAtMillis: detectRelativeDateMillis(seg, globalDateMillis),
      guessedFields: Array.from(guessed),
      status: 'PENDING',
    });
  }

  return proposals;
}

export function processAiAgentMessage(params: {
  userText: string;
  wallets: Wallet[];
  categories: Category[];
  transactions: Transaction[];
  budgetSettings: BudgetSettings;
  recurringRules: RecurringRule[];
  defaultWalletId: number | null;
}): AiAgentMessage {
  const { userText, wallets, categories, transactions, budgetSettings, recurringRules, defaultWalletId } =
    params;
  const nowMillis = Date.now();
  const trimmed = userText.trim();
  const lower = trimmed.toLowerCase();

  const proposals = parseMultiTransactions(trimmed, wallets, categories, defaultWalletId, nowMillis);
  if (proposals.length > 0) {
    return {
      id: newId(),
      role: 'ASSISTANT',
      text:
        proposals.length === 1
          ? 'Siap! Aku sudah buatin 1 draf transaksi buat kamu. Cek lagi lalu klik Setujui ya.'
          : `Siap! Aku sudah buatin ${proposals.length} draf transaksi dari catatan singkatmu. Cek lagi lalu klik Setujui.`,
      proposals,
      isAiGenerated: false,
      createdAtMillis: nowMillis,
    };
  }

  const activeWallets = wallets.filter((w) => !w.isArchived);
  const totalBalance = activeWallets.reduce((acc, w) => acc + w.balanceIdr, 0);
  const nowDate = new Date(nowMillis);
  const startOfMonth = new Date(nowDate.getFullYear(), nowDate.getMonth(), 1).getTime();
  const postedMonth = transactions.filter(
    (t) => !t.deletedAt && !t.isDraft && t.occurredAt >= startOfMonth
  );
  const monthExpense = postedMonth
    .filter((t) => t.type === 'EXPENSE')
    .reduce((acc, t) => acc + t.amountIdr + (t.interestOrFeeIdr || 0), 0);
  const monthIncome = postedMonth
    .filter((t) => t.type === 'INCOME')
    .reduce((acc, t) => acc + t.amountIdr, 0);

  let answer = '';
  if (lower.includes('saldo') || lower.includes('dompet') || lower.includes('uangku')) {
    const lines = [...activeWallets]
      .sort((a, b) => b.balanceIdr - a.balanceIdr)
      .slice(0, 6)
      .map((w) => `• ${w.name}: ${formatRupiah(w.balanceIdr)}`)
      .join('\n');
    answer = `Total saldo di ${activeWallets.length} dompet aktifmu saat ini ${formatRupiah(totalBalance)}:\n${lines}`;
  } else if (lower.includes('anggaran') || lower.includes('budget') || lower.includes('sisa')) {
    const basis = budgetSettings.manualBaseSalaryIdr || monthIncome;
    if (budgetSettings.allocations.length === 0) {
      answer = 'Kamu belum mengatur pos anggaran gaji. Buka tab Rencana untuk mulai membagi persen gaji.';
    } else {
      const lines = budgetSettings.allocations
        .slice(0, 6)
        .map((a) => {
          const target = Math.round((basis * a.percentage) / 100);
          const used = postedMonth
            .filter((t) =>
              a.targetKind === 'EXPENSE_CATEGORY'
                ? t.type === 'EXPENSE' && t.categoryId === a.categoryId
                : t.type === 'TRANSFER' && t.destinationWalletId === a.walletId
            )
            .reduce((acc, t) => acc + t.amountIdr + (t.interestOrFeeIdr || 0), 0);
          return `• ${a.name}: sisa ${formatRupiah(target - used)} dari ${formatRupiah(target)}`;
        })
        .join('\n');
      answer = `Ringkasan sisa anggaran bulan ini (basis ${formatRupiah(basis)}):\n${lines}`;
    }
  } else if (lower.includes('terbesar') || lower.includes('boros') || lower.includes('pengeluaran')) {
    const byCat = new Map<string, number>();
    for (const tx of postedMonth) {
      if (tx.type !== 'EXPENSE') continue;
      const catName = categories.find((c) => c.id === tx.categoryId)?.name ?? 'Tanpa Kategori';
      byCat.set(catName, (byCat.get(catName) ?? 0) + tx.amountIdr + (tx.interestOrFeeIdr || 0));
    }
    const sorted = Array.from(byCat.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5);
    if (sorted.length === 0) {
      answer = 'Belum ada pengeluaran tercatat di bulan ini.';
    } else {
      const lines = sorted.map(([k, v]) => `• ${k}: ${formatRupiah(v)}`).join('\n');
      answer = `Total pengeluaran bulan ini ${formatRupiah(monthExpense)} (pemasukan ${formatRupiah(monthIncome)}).\nKategori terbesar:\n${lines}`;
    }
  } else if (lower.includes('berulang') || lower.includes('tagihan') || lower.includes('rutin')) {
    const active = recurringRules.filter((r) => r.isActive);
    if (active.length === 0) {
      answer = 'Belum ada jadwal tagihan/pemasukan berulang yang aktif.';
    } else {
      const lines = active
        .slice(0, 6)
        .map((r) => `• ${r.title}: ${r.amountIdr > 0 ? formatRupiah(r.amountIdr) : 'Belum diisi nominal'}`)
        .join('\n');
      answer = `Ada ${active.length} jadwal berulang aktif:\n${lines}`;
    }
  } else if (QUESTION_HINTS.some((q) => lower.includes(q))) {
    answer =
      `Ringkasan singkat bulan ini:\n` +
      `• Total saldo dompet: ${formatRupiah(totalBalance)}\n` +
      `• Pemasukan bulan ini: ${formatRupiah(monthIncome)}\n` +
      `• Pengeluaran bulan ini: ${formatRupiah(monthExpense)}\n\n` +
      `Untuk mencatat banyak transaksi sekaligus, tulis contoh: "mie ayam 25k, es teh 5k, gojek 8k semua pake blu".`;
  } else {
    answer =
      `Aku belum menemukan nominal transaksi dari pesanmu. Coba tulis singkat seperti:\n` +
      `"mie ayam 25k, es teh 5k, gojek 8k semua pake bca"\n` +
      `atau tanyakan "Sisa anggaran bulan ini?" / "Saldo semua dompet?".`;
  }

  return {
    id: newId(),
    role: 'ASSISTANT',
    text: answer,
    proposals: [],
    isAiGenerated: false,
    createdAtMillis: nowMillis,
  };
}
