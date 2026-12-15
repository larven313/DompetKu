import React, { useEffect, useRef, useState } from 'react';
import { Category } from '../types/finance';
import { CategorySvgIcon, CheckIcon, DeleteOutlineIcon, EditOutlineIcon } from './Icons';

interface CategoryDropdownProps {
  label: string;
  placeholder: string;
  options: Category[];
  selectedId: number | undefined;
  allowEmptyOptionLabel?: string;
  disabled?: boolean;
  onChange: (id: number | undefined) => void;
  actionButton?: React.ReactNode;
  onEditItem?: (category: Category) => void;
  onDeleteItem?: (category: Category) => void;
}

export const CategoryDropdown: React.FC<CategoryDropdownProps> = ({
  label,
  placeholder,
  options,
  selectedId,
  allowEmptyOptionLabel,
  disabled = false,
  onChange,
  actionButton,
  onEditItem,
  onDeleteItem,
}) => {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const handleOutside = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, [open]);

  const selected = selectedId != null ? options.find((c) => c.id === selectedId) : undefined;

  return (
    <div ref={containerRef} className="relative space-y-1.5">
      <div className="flex items-center justify-between gap-2">
        <span className="text-xs font-semibold text-slate-700">{label}</span>
        {actionButton}
      </div>

      <button
        type="button"
        disabled={disabled}
        onClick={() => setOpen((p) => !p)}
        className={`w-full min-h-[46px] px-3 py-2 rounded-xl border text-left flex items-center justify-between gap-2.5 transition-colors ${
          disabled
            ? 'bg-slate-100 border-slate-200 text-slate-400 cursor-not-allowed'
            : open
            ? 'bg-white border-emerald-700 ring-2 ring-emerald-700/15'
            : 'bg-white border-slate-200 hover:border-slate-300'
        }`}
      >
        <span className="flex items-center gap-2.5 min-w-0">
          {selected ? (
            <>
              <span
                style={{ backgroundColor: `${selected.colorHex}20`, color: selected.colorHex }}
                className="h-7 w-7 rounded-full flex items-center justify-center shrink-0"
              >
                <CategorySvgIcon iconKey={selected.iconKey} size={15} />
              </span>
              <span className="text-sm font-semibold text-slate-900 truncate">{selected.name}</span>
            </>
          ) : (
            <span className="text-sm text-slate-600 truncate">
              {allowEmptyOptionLabel ?? placeholder}
            </span>
          )}
        </span>
        <svg
          width="16"
          height="16"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2.2"
          strokeLinecap="round"
          strokeLinejoin="round"
          className={`shrink-0 text-slate-400 transition-transform ${open ? 'rotate-180' : ''}`}
        >
          <path d="m6 9 6 6 6-6" />
        </svg>
      </button>

      {open && !disabled && (
        <div className="absolute left-0 right-0 z-30 mt-1 bg-white border border-slate-200 rounded-xl shadow-lg max-h-60 overflow-y-auto py-1 divide-y divide-slate-50">
          {allowEmptyOptionLabel && (
            <button
              type="button"
              onClick={() => {
                onChange(undefined);
                setOpen(false);
              }}
              className={`w-full min-h-[42px] px-3 py-2 text-left text-xs sm:text-sm flex items-center justify-between gap-2 transition-colors ${
                selectedId == null
                  ? 'bg-emerald-50 text-emerald-900 font-semibold'
                  : 'text-slate-600 hover:bg-slate-50'
              }`}
            >
              <span className="truncate">{allowEmptyOptionLabel}</span>
              {selectedId == null && (
                <span className="text-emerald-700 shrink-0">
                  <CheckIcon />
                </span>
              )}
            </button>
          )}

          {options.length === 0 ? (
            <p className="px-3 py-3 text-xs text-slate-400 text-center">Belum ada opsi tersedia</p>
          ) : (
            options.map((item) => {
              const active = selectedId === item.id;
              return (
                <div
                  key={item.id}
                  className={`w-full min-h-[44px] px-2 flex items-center justify-between gap-1 transition-colors ${
                    active ? 'bg-slate-100 text-slate-900 font-semibold' : 'text-slate-800 hover:bg-slate-50'
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => {
                      onChange(item.id);
                      setOpen(false);
                    }}
                    className="flex-1 min-w-0 min-h-[42px] px-1 py-1.5 text-left flex items-center gap-2.5"
                  >
                    <span
                      style={{ backgroundColor: `${item.colorHex}20`, color: item.colorHex }}
                      className="h-7 w-7 rounded-full flex items-center justify-center shrink-0"
                    >
                      <CategorySvgIcon iconKey={item.iconKey} size={15} />
                    </span>
                    <span className="text-sm truncate">{item.name}</span>
                  </button>

                  <div className="flex items-center gap-0.5 shrink-0">
                    {active && (
                      <span style={{ color: item.colorHex }} className="px-1 shrink-0">
                        <CheckIcon />
                      </span>
                    )}
                    {onEditItem && (
                      <button
                        type="button"
                        onClick={() => {
                          setOpen(false);
                          onEditItem(item);
                        }}
                        aria-label={`Ubah ${item.name}`}
                        title={`Ubah ${item.name}`}
                        className="min-h-[34px] min-w-[34px] rounded-lg text-slate-400 hover:text-emerald-700 hover:bg-emerald-50 flex items-center justify-center transition-colors"
                      >
                        <EditOutlineIcon />
                      </button>
                    )}
                    {onDeleteItem && (
                      <button
                        type="button"
                        onClick={() => {
                          setOpen(false);
                          onDeleteItem(item);
                        }}
                        aria-label={`Hapus ${item.name}`}
                        title={`Hapus ${item.name}`}
                        className="min-h-[34px] min-w-[34px] rounded-lg text-slate-400 hover:text-rose-700 hover:bg-rose-50 flex items-center justify-center transition-colors"
                      >
                        <DeleteOutlineIcon />
                      </button>
                    )}
                  </div>
                </div>
              );
            })
          )}
        </div>
      )}
    </div>
  );
};
