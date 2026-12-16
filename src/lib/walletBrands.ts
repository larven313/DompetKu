import { WalletType } from '../types/finance';

export type BrandCategory = 'EWALLET' | 'BANK' | 'INVESTMENT';

export interface WalletBrandDef {
  key: string;
  label: string;
  monogram: string;
  bgHex: string;
  fgHex: string;
  category: BrandCategory;
  defaultWalletType: WalletType;
  aliases: string[];
}

export const WALLET_BRANDS: WalletBrandDef[] = [
  // E-Wallet
  {
    key: 'brand_shopeepay',
    label: 'ShopeePay',
    monogram: 'SP',
    bgHex: '#EE4D2D',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['shopeepay', 'shopee pay', 'spay', 'shopee'],
  },
  {
    key: 'brand_gopay',
    label: 'GoPay',
    monogram: 'GP',
    bgHex: '#00AED6',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['gopay', 'go-pay', 'gojek'],
  },
  {
    key: 'brand_ovo',
    label: 'OVO',
    monogram: 'OVO',
    bgHex: '#4C3494',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['ovo'],
  },
  {
    key: 'brand_dana',
    label: 'DANA',
    monogram: 'DA',
    bgHex: '#118EEA',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['dana'],
  },
  {
    key: 'brand_linkaja',
    label: 'LinkAja',
    monogram: 'LA',
    bgHex: '#E82529',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['linkaja', 'link aja'],
  },
  {
    key: 'brand_astrapay',
    label: 'AstraPay',
    monogram: 'AP',
    bgHex: '#0055A5',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['astrapay', 'astra pay'],
  },
  {
    key: 'brand_isaku',
    label: 'i.saku',
    monogram: 'iS',
    bgHex: '#0F62FE',
    fgHex: '#FFFFFF',
    category: 'EWALLET',
    defaultWalletType: 'EWALLET',
    aliases: ['i.saku', 'isaku', 'i saku'],
  },

  // Bank & Bank Digital
  {
    key: 'brand_bca',
    label: 'BCA',
    monogram: 'BCA',
    bgHex: '#005BAC',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['bca', 'bank bca', 'mybca', 'bca mobile'],
  },
  {
    key: 'brand_mandiri',
    label: 'Mandiri',
    monogram: 'MDR',
    bgHex: '#003D79',
    fgHex: '#FDB913',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['mandiri', 'bank mandiri', 'livin'],
  },
  {
    key: 'brand_bri',
    label: 'BRI',
    monogram: 'BRI',
    bgHex: '#00529C',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['bri', 'bank bri', 'brimo'],
  },
  {
    key: 'brand_bni',
    label: 'BNI',
    monogram: 'BNI',
    bgHex: '#F15A22',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['bni', 'bank bni', 'wondr', 'bni mobile'],
  },
  {
    key: 'brand_bsi',
    label: 'BSI',
    monogram: 'BSI',
    bgHex: '#00A39D',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['bsi', 'bank bsi', 'bank syariah indonesia'],
  },
  {
    key: 'brand_cimb',
    label: 'CIMB Niaga',
    monogram: 'CN',
    bgHex: '#7B0000',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['cimb', 'cimb niaga', 'octo'],
  },
  {
    key: 'brand_danamon',
    label: 'Danamon',
    monogram: 'DMN',
    bgHex: '#F37021',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['danamon', 'bank danamon', 'd-bank'],
  },
  {
    key: 'brand_permata',
    label: 'Permata',
    monogram: 'PMT',
    bgHex: '#007C59',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['permata', 'bank permata', 'permatabank'],
  },
  {
    key: 'brand_seabank',
    label: 'SeaBank',
    monogram: 'SEA',
    bgHex: '#FF6A00',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['seabank', 'sea bank'],
  },
  {
    key: 'brand_jago',
    label: 'Bank Jago',
    monogram: 'JG',
    bgHex: '#FFB400',
    fgHex: '#1E1B18',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['bank jago', 'jago'],
  },
  {
    key: 'brand_jenius',
    label: 'Jenius',
    monogram: 'JN',
    bgHex: '#00A9E0',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['jenius', 'btpn'],
  },
  {
    key: 'brand_blu',
    label: 'Blu by BCA Digital',
    monogram: 'blu',
    bgHex: '#0066F5',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['blu', 'bca digital', 'blu bca'],
  },
  {
    key: 'brand_allo',
    label: 'Allo Bank',
    monogram: 'AL',
    bgHex: '#2C2363',
    fgHex: '#FFFFFF',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['allo', 'allo bank', 'allobank'],
  },
  {
    key: 'brand_neobank',
    label: 'Neobank',
    monogram: 'NEO',
    bgHex: '#FFCC00',
    fgHex: '#18181B',
    category: 'BANK',
    defaultWalletType: 'BANK',
    aliases: ['neobank', 'neo bank', 'bank neo', 'bnc'],
  },

  // Investasi & Tabungan
  {
    key: 'brand_bibit',
    label: 'Bibit',
    monogram: 'BB',
    bgHex: '#00AB6B',
    fgHex: '#FFFFFF',
    category: 'INVESTMENT',
    defaultWalletType: 'INVESTMENT',
    aliases: ['bibit', 'reksa dana bibit'],
  },
  {
    key: 'brand_stockbit',
    label: 'Stockbit',
    monogram: 'SB',
    bgHex: '#00B37E',
    fgHex: '#FFFFFF',
    category: 'INVESTMENT',
    defaultWalletType: 'INVESTMENT',
    aliases: ['stockbit'],
  },
  {
    key: 'brand_bareksa',
    label: 'Bareksa',
    monogram: 'BR',
    bgHex: '#1F7A4C',
    fgHex: '#FFFFFF',
    category: 'INVESTMENT',
    defaultWalletType: 'INVESTMENT',
    aliases: ['bareksa'],
  },
  {
    key: 'brand_pluang',
    label: 'Pluang',
    monogram: 'PL',
    bgHex: '#0E4DFF',
    fgHex: '#FFFFFF',
    category: 'INVESTMENT',
    defaultWalletType: 'INVESTMENT',
    aliases: ['pluang'],
  },
  {
    key: 'brand_pegadaian',
    label: 'Pegadaian / Emas',
    monogram: 'EM',
    bgHex: '#007D4F',
    fgHex: '#FACC15',
    category: 'INVESTMENT',
    defaultWalletType: 'INVESTMENT',
    aliases: ['pegadaian', 'emas', 'antam', 'tabungan emas'],
  },
  {
    key: 'brand_deposito',
    label: 'Deposito',
    monogram: 'DP',
    bgHex: '#0F766E',
    fgHex: '#FFFFFF',
    category: 'INVESTMENT',
    defaultWalletType: 'SAVINGS_DEPOSIT',
    aliases: ['deposito', 'deposit'],
  },
];

export const WALLET_TYPE_FALLBACKS: Array<{
  key: string;
  type: WalletType;
  label: string;
  bgHex: string;
  fgHex: string;
}> = [
  { key: 'type_cash', type: 'CASH', label: 'Tunai', bgHex: '#15803D', fgHex: '#FFFFFF' },
  { key: 'type_bank', type: 'BANK', label: 'Bank', bgHex: '#1D4ED8', fgHex: '#FFFFFF' },
  { key: 'type_ewallet', type: 'EWALLET', label: 'E-Wallet', bgHex: '#0E7490', fgHex: '#FFFFFF' },
  { key: 'type_credit_card', type: 'CREDIT_CARD', label: 'Kartu Kredit', bgHex: '#334155', fgHex: '#FFFFFF' },
  { key: 'type_savings', type: 'SAVINGS_DEPOSIT', label: 'Tabungan', bgHex: '#0F766E', fgHex: '#FFFFFF' },
  { key: 'type_investment', type: 'INVESTMENT', label: 'Investasi', bgHex: '#6D28D9', fgHex: '#FFFFFF' },
];

export function detectBrandByName(name: string): WalletBrandDef | undefined {
  const lower = name.trim().toLowerCase();
  if (!lower) return undefined;
  return WALLET_BRANDS.find((brand) =>
    brand.aliases.some((alias) => {
      if (lower === alias) return true;
      const escaped = alias.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      return new RegExp(`(^|\\s|\\W)${escaped}($|\\s|\\W)`).test(lower);
    })
  );
}

export function resolveWalletBrandOrFallback(
  name: string,
  type: WalletType,
  explicitIconKey?: string
): { kind: 'BRAND'; brand: WalletBrandDef } | { kind: 'TYPE'; fallback: (typeof WALLET_TYPE_FALLBACKS)[number] } {
  if (explicitIconKey) {
    const foundBrand = WALLET_BRANDS.find((b) => b.key === explicitIconKey);
    if (foundBrand) return { kind: 'BRAND', brand: foundBrand };
    const foundFallback = WALLET_TYPE_FALLBACKS.find((f) => f.key === explicitIconKey);
    if (foundFallback) return { kind: 'TYPE', fallback: foundFallback };
  }
  const detected = detectBrandByName(name);
  if (detected) return { kind: 'BRAND', brand: detected };
  const byType = WALLET_TYPE_FALLBACKS.find((f) => f.type === type) ?? WALLET_TYPE_FALLBACKS[0];
  return { kind: 'TYPE', fallback: byType };
}
