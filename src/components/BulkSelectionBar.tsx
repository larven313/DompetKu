import React, { useEffect, useMemo, useRef, useState } from 'react';
import { CheckIcon, DeleteOutlineIcon } from './Icons';

export function useMultiSelect(visibleIds: number[]) {
  const [selectedIds, setSelectedIds] = useState<number[]>([]);
  const [manualSelectionMode, setManualSelectionMode] = useState(false);

  const visibleSet = useMemo(() => new Set(visibleIds), [visibleIds]);

  const activeSelectedIds = useMemo(
    () => selectedIds.filter((id) => visibleSet.has(id)),
    [selectedIds, visibleSet]
  );

  const isSelectionMode = manualSelectionMode || activeSelectedIds.length > 0;
  const allSelected = visibleIds.length > 0 && activeSelectedIds.length === visibleIds.length;

  const toggleItem = (id: number) => {
    setSelectedIds((prev) => {
      const next = prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id];
      return next;
    });
  };

  const enterAndToggle = (id: number) => {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  };

  const toggleSelectAll = () => {
    setSelectedIds(allSelected ? [] : [...visibleIds]);
  };

  const clearSelection = () => {
    setSelectedIds([]);
    setManualSelectionMode(false);
  };

  const toggleManualMode = () => {
    if (isSelectionMode) {
      clearSelection();
    } else {
      setManualSelectionMode(true);
    }
  };

  return {
    activeSelectedIds,
    isSelectionMode,
    allSelected,
    toggleItem,
    enterAndToggle,
    toggleSelectAll,
    clearSelection,
    toggleManualMode,
  };
}

export const SelectionCheckIndicator: React.FC<{ isSelected: boolean }> = ({ isSelected }) => (
  <span
    aria-hidden="true"
    className="min-h-[34px] min-w-[34px] flex items-center justify-center shrink-0"
  >
    <span
      className={`h-5 w-5 rounded-md border flex items-center justify-center transition-colors ${
        isSelected
          ? 'bg-emerald-700 border-emerald-700 text-white'
          : 'bg-white border-slate-300 text-transparent'
      }`}
    >
      <CheckIcon />
    </span>
  </span>
);

export const BulkSelectionBar: React.FC<{
  selectedCount: number;
  allSelected: boolean;
  totalCount: number;
  itemLabel?: string;
  onClear: () => void;
  onToggleSelectAll: () => void;
  onDelete: () => void;
}> = ({
  selectedCount,
  allSelected,
  totalCount,
  itemLabel = 'item',
  onClear,
  onToggleSelectAll,
  onDelete,
}) => (
  <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 flex flex-wrap items-center justify-between gap-2">
    <div className="flex items-center gap-2">
      <button
        type="button"
        onClick={onClear}
        className="min-h-[38px] px-3 rounded-lg text-xs font-semibold text-slate-700 hover:bg-emerald-100"
      >
        Batal
      </button>
      <span className="text-xs font-semibold text-emerald-950">
        {selectedCount} {itemLabel} dipilih
      </span>
    </div>
    <div className="flex items-center gap-2">
      {totalCount > 0 && (
        <button
          type="button"
          onClick={onToggleSelectAll}
          className="min-h-[38px] px-3 rounded-lg text-xs font-semibold text-emerald-800 hover:bg-emerald-100"
        >
          {allSelected ? 'Kosongkan' : 'Pilih Semua'}
        </button>
      )}
      <button
        type="button"
        disabled={selectedCount === 0}
        onClick={onDelete}
        className="min-h-[38px] px-3.5 rounded-lg bg-[#DC2626] disabled:opacity-40 text-white text-xs font-semibold flex items-center gap-1.5"
      >
        <DeleteOutlineIcon />
        <span>Hapus ({selectedCount})</span>
      </button>
    </div>
  </div>
);

export const SelectableContainer: React.FC<{
  isSelectionMode: boolean;
  isSelected: boolean;
  onLongPress: () => void;
  onToggleSelect: () => void;
  onClick?: () => void;
  className?: string;
  children: React.ReactNode;
}> = ({
  isSelectionMode,
  isSelected,
  onLongPress,
  onToggleSelect,
  onClick,
  className = '',
  children,
}) => {
  const longPressTimerRef = useRef<number | null>(null);
  const longPressTriggeredRef = useRef(false);
  const startPosRef = useRef<{ x: number; y: number } | null>(null);

  const clearLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
    startPosRef.current = null;
  };

  useEffect(() => () => clearLongPress(), []);

  return (
    <div
      role={isSelectionMode ? 'checkbox' : undefined}
      aria-checked={isSelectionMode ? isSelected : undefined}
      tabIndex={isSelectionMode ? 0 : undefined}
      onPointerDown={(e) => {
        if (e.pointerType === 'mouse' && e.button !== 0) return;
        const target = e.target as HTMLElement | null;
        if (!isSelectionMode && target?.closest('button, input, select, textarea, a')) {
          return;
        }
        longPressTriggeredRef.current = false;
        clearLongPress();
        startPosRef.current = { x: e.clientX, y: e.clientY };
        longPressTimerRef.current = window.setTimeout(() => {
          longPressTriggeredRef.current = true;
          longPressTimerRef.current = null;
          onLongPress();
        }, 450);
      }}
      onPointerMove={(e) => {
        if (!startPosRef.current || longPressTimerRef.current === null) return;
        const dx = e.clientX - startPosRef.current.x;
        const dy = e.clientY - startPosRef.current.y;
        if (Math.hypot(dx, dy) > 10) {
          clearLongPress();
        }
      }}
      onPointerUp={clearLongPress}
      onPointerLeave={clearLongPress}
      onPointerCancel={clearLongPress}
      onContextMenu={(e) => {
        if (longPressTriggeredRef.current) {
          e.preventDefault();
        }
      }}
      onKeyDown={(e) => {
        if (!isSelectionMode) return;
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          onToggleSelect();
        }
      }}
      onClick={(e) => {
        if (longPressTriggeredRef.current) {
          longPressTriggeredRef.current = false;
          e.stopPropagation();
          return;
        }
        if (isSelectionMode) {
          e.stopPropagation();
          onToggleSelect();
        } else if (onClick) {
          onClick();
        }
      }}
      className={className}
    >
      {children}
    </div>
  );
};

export const BulkDeleteConfirmModal: React.FC<{
  open: boolean;
  title: string;
  message: string;
  count: number;
  onCancel: () => void;
  onConfirm: () => void;
}> = ({ open, title, message, count, onCancel, onConfirm }) => {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <div className="animate-saku-sheet bg-white rounded-2xl max-w-md w-full p-5 space-y-4">
        <h3 className="text-base font-bold text-slate-900">{title}</h3>
        <p className="text-sm text-slate-600">{message}</p>
        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onCancel}
            className="min-h-[42px] px-4 rounded-xl border border-slate-200 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Batal
          </button>
          <button
            type="button"
            onClick={onConfirm}
            className="min-h-[42px] px-4 rounded-xl bg-[#DC2626] hover:bg-rose-700 text-white text-sm font-semibold"
          >
            Hapus {count} Item
          </button>
        </div>
      </div>
    </div>
  );
};
