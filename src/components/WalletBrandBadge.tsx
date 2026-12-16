import React, { useMemo, useState } from 'react';
import { WalletType } from '../types/finance';
import {
  BrandCategory,
  resolveWalletBrandOrFallback,
  WALLET_BRANDS,
  WALLET_TYPE_FALLBACKS,
} from '../lib/walletBrands';

const WalletTypeVectorGlyph: React.FC<{ type: WalletType; size?: number }> = ({ type, size = 18 }) => {
  const props = {
    width: size,
    height: size,
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    strokeWidth: 2,
    strokeLinecap: 'round' as const,
    strokeLinejoin: 'round' as const,
  };

  switch (type) {
    case 'CASH':
      return (
        <svg {...props}>
          <rect x="2" y="6" width="20" height="12" rx="2" />
          <circle cx="12" cy="12" r="2.5" />
          <path d="M6 12h.01M18 12h.01" />
        </svg>
      );
    case 'BANK':
      return (
        <svg {...props}>
          <path d="M3 10h18M5 10v7M9 10v7M15 10v7M19 10v7M2 20h20M12 3l9 5H3l9-5Z" />
        </svg>
      );
    case 'EWALLET':
      return (
        <svg {...props}>
          <rect x="6" y="2" width="12" height="20" rx="2.5" />
          <path d="M10 18h4M9 8h6M9 12h4" />
        </svg>
      );
    case 'CREDIT_CARD':
      return (
        <svg {...props}>
          <rect x="2" y="5" width="20" height="14" rx="2" />
          <path d="M2 10h20M6 14h4" />
        </svg>
      );
    case 'SAVINGS_DEPOSIT':
      return (
        <svg {...props}>
          <rect x="4" y="4" width="16" height="16" rx="3" />
          <circle cx="12" cy="12" r="3" />
          <path d="M12 9v6M9 12h6" />
        </svg>
      );
    case 'INVESTMENT':
      return (
        <svg {...props}>
          <path d="M3 3v18h18M7 15l4-4 3 3 5-6" />
          <path d="M15 8h4v4" />
        </svg>
      );
  }
};

export const WalletBrandBadge: React.FC<{
  name: string;
  type: WalletType;
  iconKey?: string;
  size?: number;
}> = ({ name, type, iconKey, size = 40 }) => {
  const resolved = resolveWalletBrandOrFallback(name, type, iconKey);
  const roundedClass = size >= 44 ? 'rounded-2xl' : 'rounded-xl';

  if (resolved.kind === 'BRAND') {
    const { brand } = resolved;
    const monoLen = brand.monogram.length;
    const fontSize =
      monoLen >= 3 ? Math.max(9, Math.round(size * 0.28)) : Math.max(11, Math.round(size * 0.36));

    return (
      <span
        style={{
          width: size,
          height: size,
          backgroundColor: brand.bgHex,
          color: brand.fgHex,
        }}
        title={brand.label}
        className={`${roundedClass} inline-flex items-center justify-center font-bold tracking-tight shrink-0 select-none shadow-xs`}
      >
        <span style={{ fontSize, lineHeight: 1 }}>{brand.monogram}</span>
      </span>
    );
  }

  const { fallback } = resolved;
  return (
    <span
      style={{
        width: size,
        height: size,
        backgroundColor: fallback.bgHex,
        color: fallback.fgHex,
      }}
      title={fallback.label}
      className={`${roundedClass} inline-flex items-center justify-center shrink-0 select-none shadow-xs`}
    >
      <WalletTypeVectorGlyph type={fallback.type} size={Math.round(size * 0.5)} />
    </span>
  );
};

export const WalletBrandPickerModal: React.FC<{
  walletName: string;
  walletType: WalletType;
  selectedIconKey?: string;
  onSelect: (iconKey: string | undefined, suggestedType?: WalletType) => void;
  onClose: () => void;
}> = ({ walletName, walletType, selectedIconKey, onSelect, onClose }) => {
  const [group, setGroup] = useState<'ALL' | BrandCategory>('ALL');
  const [query, setQuery] = useState('');

  const filteredBrands = useMemo(() => {
    const q = query.trim().toLowerCase();
    return WALLET_BRANDS.filter((b) => {
      if (group !== 'ALL' && b.category !== group) return false;
      if (!q) return true;
      return b.label.toLowerCase().includes(q) || b.aliases.some((a) => a.includes(q));
    });
  }, [group, query]);

  return (
    <div className="fixed inset-0 z-[65] bg-black/50 flex items-center justify-center p-4">
      <div className="animate-saku-sheet bg-white rounded-2xl max-w-lg w-full p-5 space-y-4 max-h-[88vh] flex flex-col">
        <div className="flex items-center justify-between gap-2">
          <div>
            <h3 className="text-base font-bold text-slate-900">Pilih Ikon Brand &amp; Tipe Dompet</h3>
            <p className="text-xs text-slate-500">
              Bundel vektor lokal offline — pilih otomatis atau tentukan manual
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="min-h-[36px] px-3 rounded-lg text-xs font-semibold text-slate-600 hover:bg-slate-100"
          >
            Tutup
          </button>
        </div>

        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Cari GoPay, ShopeePay, BCA, SeaBank, Bibit..."
          className="w-full min-h-[42px] px-3 rounded-xl border border-slate-200 text-sm focus:outline-none focus:border-emerald-700"
        />

        <div className="flex flex-wrap gap-1.5">
          {(
            [
              ['ALL', 'Semua Brand'],
              ['EWALLET', 'E-Wallet'],
              ['BANK', 'Bank & Digital'],
              ['INVESTMENT', 'Investasi'],
            ] as Array<['ALL' | BrandCategory, string]>
          ).map(([k, label]) => (
            <button
              key={k}
              type="button"
              onClick={() => setGroup(k)}
              className={`min-h-[34px] px-3 rounded-lg text-xs font-semibold transition-colors ${
                group === k
                  ? 'bg-emerald-700 text-white'
                  : 'bg-slate-100 text-slate-700 hover:bg-slate-200'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="overflow-y-auto space-y-4 pr-1">
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-slate-600">Ikon Brand Populer</span>
              <button
                type="button"
                onClick={() => {
                  onSelect(undefined);
                  onClose();
                }}
                className="text-xs font-semibold text-emerald-700 hover:underline"
              >
                Deteksi Otomatis ({walletName || 'Nama Dompet'})
              </button>
            </div>
            <div className="grid grid-cols-3 sm:grid-cols-4 gap-2">
              {filteredBrands.map((brand) => {
                const active = selectedIconKey === brand.key;
                return (
                  <button
                    key={brand.key}
                    type="button"
                    onClick={() => {
                      onSelect(brand.key, brand.defaultWalletType);
                      onClose();
                    }}
                    className={`p-2.5 rounded-xl border text-left flex flex-col items-center gap-1.5 transition-colors ${
                      active
                        ? 'border-emerald-700 bg-emerald-50 ring-1 ring-emerald-700/20'
                        : 'border-slate-200 hover:bg-slate-50'
                    }`}
                  >
                    <WalletBrandBadge name={brand.label} type={brand.defaultWalletType} iconKey={brand.key} size={36} />
                    <span className="text-[11px] font-semibold text-slate-800 text-center leading-tight line-clamp-2">
                      {brand.label}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="space-y-2 pt-2 border-t border-slate-100">
            <span className="text-xs font-semibold text-slate-600 block">Ikon Umum per Tipe Dompet</span>
            <div className="grid grid-cols-3 gap-2">
              {WALLET_TYPE_FALLBACKS.map((fb) => {
                const active = selectedIconKey === fb.key || (!selectedIconKey && walletType === fb.type);
                return (
                  <button
                    key={fb.key}
                    type="button"
                    onClick={() => {
                      onSelect(fb.key, fb.type);
                      onClose();
                    }}
                    className={`p-2.5 rounded-xl border flex flex-col items-center gap-1.5 transition-colors ${
                      active
                        ? 'border-emerald-700 bg-emerald-50'
                        : 'border-slate-200 hover:bg-slate-50'
                    }`}
                  >
                    <WalletBrandBadge name={fb.label} type={fb.type} iconKey={fb.key} size={36} />
                    <span className="text-[11px] font-semibold text-slate-700">{fb.label}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
