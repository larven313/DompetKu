import React, { useMemo, useState } from 'react';
import {
  AddIcon,
  CATEGORY_COLOR_PALETTE,
  CATEGORY_ICON_OPTIONS,
  CategorySvgIcon,
  CheckIcon,
  DeleteOutlineIcon,
  EditOutlineIcon,
  fileToCustomIconDataUrl,
} from './Icons';
import {
  BulkDeleteConfirmModal,
  BulkSelectionBar,
  SelectableContainer,
  SelectionCheckIndicator,
  useMultiSelect,
} from './BulkSelectionBar';
import { Category } from '../types/finance';

type CategoryKind = Category['kind'];

interface CategoryFormModalProps {
  kind: CategoryKind;
  parentCategory?: Category;
  initialCategory?: Category | null;
  onDismiss: () => void;
  onSave: (data: {
    id?: number;
    name: string;
    parentId: number | null;
    kind: CategoryKind;
    iconKey: string;
    colorHex: string;
    isDefault: boolean;
  }) => void;
}

export const CategoryFormModal: React.FC<CategoryFormModalProps> = ({
  kind,
  parentCategory,
  initialCategory,
  onDismiss,
  onSave,
}) => {
  const isEditing = Boolean(initialCategory);
  const initialIsCustom = Boolean(initialCategory?.iconKey.startsWith('data:image/'));

  const [name, setName] = useState(initialCategory?.name ?? '');
  const [iconMode, setIconMode] = useState<'PRESET' | 'CUSTOM'>(initialIsCustom ? 'CUSTOM' : 'PRESET');
  const [presetIcon, setPresetIcon] = useState<string>(() => {
    if (initialCategory && !initialIsCustom) return initialCategory.iconKey;
    if (parentCategory && !parentCategory.iconKey.startsWith('data:image/')) {
      return parentCategory.iconKey;
    }
    return kind === 'INCOME' ? 'salary' : 'category';
  });
  const [customIconDataUrl, setCustomIconDataUrl] = useState<string>(
    initialIsCustom && initialCategory ? initialCategory.iconKey : ''
  );
  const [iconError, setIconError] = useState<string | null>(null);
  const [colorHex, setColorHex] = useState<string>(
    initialCategory?.colorHex ?? parentCategory?.colorHex ?? CATEGORY_COLOR_PALETTE[1]
  );

  const canSave = name.trim().length > 0 && (iconMode === 'PRESET' || Boolean(customIconDataUrl));

  return (
    <div className="fixed inset-0 z-[60] bg-black/50 flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl max-w-md w-full p-5 space-y-4 max-h-[90vh] overflow-y-auto">
        <h3 className="text-base font-bold text-slate-900">
          {isEditing
            ? initialCategory?.parentId != null
              ? 'Ubah Sub-Kategori'
              : 'Ubah Kategori'
            : parentCategory == null
            ? 'Buat Kategori Custom'
            : `Tambah Sub-Kategori di ${parentCategory.name}`}
        </h3>

        <input
          type="text"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder={
            (initialCategory?.parentId ?? parentCategory?.id) == null
              ? 'Nama kategori (misal: Pendidikan)'
              : 'Nama sub-kategori (misal: Listrik, Sewa)'
          }
          className="w-full min-h-[44px] px-3 rounded-xl border border-slate-200 text-sm focus:outline-none focus:border-emerald-700"
        />

        <div className="space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs font-medium text-slate-600">Ikon Kategori</p>
            <div className="grid grid-cols-2 gap-1 bg-slate-100 p-0.5 rounded-lg">
              <button
                type="button"
                onClick={() => {
                  setIconMode('PRESET');
                  setIconError(null);
                }}
                className={`min-h-[28px] px-2.5 rounded-md text-[11px] font-semibold transition-colors ${
                  iconMode === 'PRESET'
                    ? 'bg-white text-slate-900 shadow-xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Dari Koleksi
              </button>
              <button
                type="button"
                onClick={() => {
                  setIconMode('CUSTOM');
                  setIconError(null);
                }}
                className={`min-h-[28px] px-2.5 rounded-md text-[11px] font-semibold transition-colors ${
                  iconMode === 'CUSTOM'
                    ? 'bg-white text-slate-900 shadow-xs'
                    : 'text-slate-600 hover:text-slate-900'
                }`}
              >
                Impor Ikon Sendiri
              </button>
            </div>
          </div>

          {iconMode === 'PRESET' ? (
            <div className="grid grid-cols-8 gap-1.5">
              {CATEGORY_ICON_OPTIONS.map((opt) => {
                const active = presetIcon === opt.key;
                return (
                  <button
                    key={opt.key}
                    type="button"
                    onClick={() => setPresetIcon(opt.key)}
                    title={opt.label}
                    style={{
                      backgroundColor: active ? `${colorHex}22` : undefined,
                      color: active ? colorHex : undefined,
                      borderColor: active ? colorHex : undefined,
                    }}
                    className={`h-10 w-10 rounded-full border flex items-center justify-center ${
                      active ? '' : 'border-slate-200 text-slate-600'
                    }`}
                  >
                    <CategorySvgIcon iconKey={opt.key} size={17} />
                  </button>
                );
              })}
            </div>
          ) : (
            <div className="bg-slate-50 border border-slate-200 rounded-xl p-3.5 space-y-3">
              <div className="flex items-center gap-3">
                <span
                  style={{
                    backgroundColor: `${colorHex}20`,
                    color: colorHex,
                    borderColor: colorHex,
                  }}
                  className="h-12 w-12 rounded-full border flex items-center justify-center shrink-0 overflow-hidden"
                >
                  <CategorySvgIcon
                    iconKey={customIconDataUrl || presetIcon}
                    size={customIconDataUrl ? 42 : 22}
                  />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="text-xs font-semibold text-slate-800">
                    {customIconDataUrl ? 'Ikon custom siap dipakai' : 'Unggah / impor ikon dari file'}
                  </p>
                  <p className="text-[11px] text-slate-500 mt-0.5">
                    Mendukung file PNG, JPG, WebP, atau SVG hasil ekspor.
                  </p>
                </div>
              </div>
              <label className="w-full min-h-[42px] px-3 rounded-xl border border-emerald-200 bg-emerald-50 hover:bg-emerald-100 text-emerald-800 text-xs font-semibold flex items-center justify-center cursor-pointer transition-colors">
                <span>{customIconDataUrl ? 'Ganti File Ikon' : 'Pilih File Ikon (PNG / SVG / JPG)'}</span>
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/webp,image/svg+xml,image/*"
                  className="hidden"
                  onChange={async (e) => {
                    const file = e.target.files?.[0];
                    e.target.value = '';
                    if (!file) return;
                    try {
                      setIconError(null);
                      const dataUrl = await fileToCustomIconDataUrl(file);
                      setCustomIconDataUrl(dataUrl);
                    } catch (err) {
                      setIconError(
                        err instanceof Error ? err.message : 'Gagal memproses file ikon'
                      );
                    }
                  }}
                />
              </label>
              {iconError && <p className="text-xs text-rose-700">{iconError}</p>}
            </div>
          )}
        </div>

        <div>
          <p className="text-xs font-medium text-slate-600 mb-2">Pilih Warna</p>
          <div className="flex flex-wrap gap-2">
            {CATEGORY_COLOR_PALETTE.map((hex) => {
              const active = colorHex === hex;
              return (
                <button
                  key={hex}
                  type="button"
                  onClick={() => setColorHex(hex)}
                  style={{ backgroundColor: hex }}
                  className={`h-8 w-8 rounded-full flex items-center justify-center text-white ${
                    active ? 'ring-2 ring-offset-2 ring-slate-900' : ''
                  }`}
                >
                  {active && <CheckIcon />}
                </button>
              );
            })}
          </div>
        </div>

        <div className="flex justify-end gap-2 pt-1">
          <button
            type="button"
            onClick={onDismiss}
            className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm"
          >
            Batal
          </button>
          <button
            type="button"
            disabled={!canSave}
            onClick={() => {
              const finalIconKey =
                iconMode === 'CUSTOM' && customIconDataUrl ? customIconDataUrl : presetIcon;
              onSave({
                id: initialCategory?.id,
                name: name.trim(),
                parentId: initialCategory ? (initialCategory.parentId ?? null) : (parentCategory?.id ?? null),
                kind: initialCategory?.kind ?? parentCategory?.kind ?? kind,
                iconKey: finalIconKey,
                colorHex,
                isDefault: initialCategory?.isDefault ?? false,
              });
            }}
            className="min-h-[44px] px-4 rounded-xl bg-emerald-700 disabled:bg-slate-300 text-white text-sm font-semibold"
          >
            {isEditing ? 'Simpan Perubahan' : 'Simpan'}
          </button>
        </div>
      </div>
    </div>
  );
};

interface CategoryDeleteConfirmModalProps {
  category: Category;
  subCategoryCount: number;
  onCancel: () => void;
  onConfirm: () => void;
}

export const CategoryDeleteConfirmModal: React.FC<CategoryDeleteConfirmModalProps> = ({
  category,
  subCategoryCount,
  onCancel,
  onConfirm,
}) => (
  <div className="fixed inset-0 z-[70] bg-black/50 flex items-center justify-center p-4">
    <div className="bg-white rounded-2xl max-w-md w-full p-5 space-y-4">
      <h3 className="text-base font-bold text-slate-900">
        Hapus {category.parentId == null ? 'Kategori' : 'Sub-Kategori'}?
      </h3>
      <p className="text-sm text-slate-600 leading-relaxed">
        {subCategoryCount > 0
          ? `Kategori "${category.name}" beserta ${subCategoryCount} sub-kategori di dalamnya akan dihapus. Seluruh transaksi lama tetap tersimpan aman.`
          : `Kategori "${category.name}" akan dihapus dari daftar pilihan. Seluruh transaksi lama tetap tersimpan aman.`}
      </p>
      <div className="flex justify-end gap-2">
        <button
          type="button"
          onClick={onCancel}
          className="min-h-[44px] px-4 rounded-xl border border-slate-200 text-sm font-medium text-slate-700"
        >
          Batal
        </button>
        <button
          type="button"
          onClick={onConfirm}
          className="min-h-[44px] px-4 rounded-xl bg-rose-700 hover:bg-rose-800 text-white text-sm font-semibold"
        >
          Ya, Hapus
        </button>
      </div>
    </div>
  </div>
);

interface CategoryManagerSectionProps {
  categories: Category[];
  onCreateCategory: (cat: Omit<Category, 'id'>) => Category;
  onUpdateCategory: (cat: Category) => void;
  onDeleteCategory: (categoryId: number) => void;
  onDeleteCategories?: (categoryIds: number[]) => void;
}

export const CategoryManagerSection: React.FC<CategoryManagerSectionProps> = ({
  categories,
  onCreateCategory,
  onUpdateCategory,
  onDeleteCategory,
  onDeleteCategories,
}) => {
  const [activeKind, setActiveKind] = useState<'EXPENSE' | 'INCOME'>('EXPENSE');
  const [formState, setFormState] = useState<{
    open: boolean;
    editing?: Category | null;
    parent?: Category;
  }>({ open: false });
  const [deleteTarget, setDeleteTarget] = useState<Category | null>(null);
  const [confirmBulkDelete, setConfirmBulkDelete] = useState(false);

  const parentCategories = useMemo(
    () => categories.filter((c) => c.parentId == null && c.kind === activeKind),
    [categories, activeKind]
  );

  const visibleCategoryIds = useMemo(() => {
    const parentIds = new Set(parentCategories.map((p) => p.id));
    const childIds = categories.filter((c) => c.parentId != null && parentIds.has(c.parentId)).map((c) => c.id);
    return [...parentCategories.map((p) => p.id), ...childIds];
  }, [categories, parentCategories]);

  const selection = useMultiSelect(visibleCategoryIds);

  return (
    <section className="bg-white border border-slate-200 rounded-2xl p-6 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-slate-900">Kelola Kategori &amp; Sub-Kategori</h2>
          <p className="text-sm text-slate-600 mt-0.5">
            Tap &amp; tahan kategori atau sub-kategori untuk memilih banyak sekaligus.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {visibleCategoryIds.length > 0 && (
            <button
              type="button"
              onClick={selection.toggleManualMode}
              className={`min-h-[44px] px-3.5 rounded-xl border text-xs sm:text-sm font-semibold transition-colors ${
                selection.isSelectionMode
                  ? 'bg-emerald-50 border-emerald-300 text-emerald-800'
                  : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50'
              }`}
            >
              {selection.isSelectionMode ? 'Selesai Pilih' : 'Pilih Banyak'}
            </button>
          )}
          <button
            type="button"
            onClick={() => setFormState({ open: true, editing: null, parent: undefined })}
            className="min-h-[44px] px-4 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white text-xs sm:text-sm font-semibold flex items-center gap-1.5"
          >
            <AddIcon size={15} />
            <span>Kategori Baru</span>
          </button>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-1.5 bg-slate-100 p-1 rounded-xl max-w-sm">
        <button
          type="button"
          onClick={() => setActiveKind('EXPENSE')}
          className={`min-h-[40px] rounded-lg text-xs sm:text-sm font-semibold transition-colors ${
            activeKind === 'EXPENSE'
              ? 'bg-rose-700 text-white shadow-xs'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          Pengeluaran ({categories.filter((c) => c.parentId == null && c.kind === 'EXPENSE').length})
        </button>
        <button
          type="button"
          onClick={() => setActiveKind('INCOME')}
          className={`min-h-[40px] rounded-lg text-xs sm:text-sm font-semibold transition-colors ${
            activeKind === 'INCOME'
              ? 'bg-emerald-700 text-white shadow-xs'
              : 'text-slate-600 hover:text-slate-900'
          }`}
        >
          Pemasukan ({categories.filter((c) => c.parentId == null && c.kind === 'INCOME').length})
        </button>
      </div>

      {selection.isSelectionMode && (
        <BulkSelectionBar
          selectedCount={selection.activeSelectedIds.length}
          allSelected={selection.allSelected}
          totalCount={visibleCategoryIds.length}
          itemLabel="kategori"
          onClear={selection.clearSelection}
          onToggleSelectAll={selection.toggleSelectAll}
          onDelete={() => setConfirmBulkDelete(true)}
        />
      )}

      {parentCategories.length === 0 ? (
        <p className="text-sm text-slate-500 py-4">
          Belum ada kategori {activeKind === 'EXPENSE' ? 'pengeluaran' : 'pemasukan'}.
        </p>
      ) : (
        <div className="space-y-2.5">
          {parentCategories.map((parent) => {
            const subs = categories.filter((c) => c.parentId === parent.id);
            const isParentSelected = selection.activeSelectedIds.includes(parent.id);
            return (
              <div
                key={parent.id}
                className={`border rounded-xl p-3.5 space-y-2.5 transition-colors ${
                  isParentSelected
                    ? 'border-emerald-500 bg-emerald-50/70 ring-1 ring-emerald-500/30'
                    : 'border-slate-200 bg-slate-50/50'
                }`}
              >
                <SelectableContainer
                  isSelectionMode={selection.isSelectionMode}
                  isSelected={isParentSelected}
                  onLongPress={() => selection.enterAndToggle(parent.id)}
                  onToggleSelect={() => selection.toggleItem(parent.id)}
                  className={`flex items-center justify-between gap-2 rounded-lg select-none ${
                    selection.isSelectionMode ? 'cursor-pointer p-1 -m-1' : ''
                  }`}
                >
                  <div className="flex items-center gap-2.5 min-w-0">
                    <span
                      style={{ backgroundColor: `${parent.colorHex}20`, color: parent.colorHex }}
                      className="h-9 w-9 rounded-full flex items-center justify-center shrink-0"
                    >
                      <CategorySvgIcon iconKey={parent.iconKey} size={17} />
                    </span>
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-slate-900 truncate">{parent.name}</p>
                      <p className="text-xs text-slate-500">
                        {subs.length > 0 ? `${subs.length} sub-kategori` : 'Tanpa sub-kategori'}
                      </p>
                    </div>
                  </div>
                  {selection.isSelectionMode ? (
                    <SelectionCheckIndicator isSelected={isParentSelected} />
                  ) : (
                    <div className="flex items-center gap-1 shrink-0">
                      <button
                        type="button"
                        onClick={() => setFormState({ open: true, editing: null, parent })}
                        className="min-h-[36px] px-2.5 rounded-lg border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-emerald-700 flex items-center gap-1"
                      >
                        <AddIcon size={12} />
                        <span>Sub</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => setFormState({ open: true, editing: parent, parent: undefined })}
                        aria-label={`Ubah kategori ${parent.name}`}
                        className="min-h-[36px] min-w-[36px] rounded-lg border border-slate-200 bg-white hover:bg-slate-50 text-slate-600 hover:text-emerald-700 flex items-center justify-center"
                      >
                        <EditOutlineIcon />
                      </button>
                      <button
                        type="button"
                        onClick={() => setDeleteTarget(parent)}
                        aria-label={`Hapus kategori ${parent.name}`}
                        className="min-h-[36px] min-w-[36px] rounded-lg border border-slate-200 bg-white hover:bg-rose-50 text-slate-500 hover:text-rose-700 flex items-center justify-center"
                      >
                        <DeleteOutlineIcon />
                      </button>
                    </div>
                  )}
                </SelectableContainer>

                {subs.length > 0 && (
                  <div className="pl-6 space-y-1.5 pt-1 border-t border-slate-200/70">
                    {subs.map((sub) => {
                      const isSubSelected = selection.activeSelectedIds.includes(sub.id);
                      return (
                        <SelectableContainer
                          key={sub.id}
                          isSelectionMode={selection.isSelectionMode}
                          isSelected={isSubSelected}
                          onLongPress={() => selection.enterAndToggle(sub.id)}
                          onToggleSelect={() => selection.toggleItem(sub.id)}
                          className={`flex items-center justify-between gap-2 border rounded-lg px-2.5 py-1.5 select-none transition-colors ${
                            isSubSelected
                              ? 'bg-emerald-50 border-emerald-500 ring-1 ring-emerald-500/30 cursor-pointer'
                              : selection.isSelectionMode
                              ? 'bg-white border-slate-200 hover:border-emerald-300 cursor-pointer'
                              : 'bg-white border-slate-200/80'
                          }`}
                        >
                          <div className="flex items-center gap-2 min-w-0">
                            <span
                              style={{ backgroundColor: `${sub.colorHex}20`, color: sub.colorHex }}
                              className="h-6 w-6 rounded-full flex items-center justify-center shrink-0"
                            >
                              <CategorySvgIcon iconKey={sub.iconKey} size={13} />
                            </span>
                            <span className="text-xs sm:text-sm font-medium text-slate-800 truncate">
                              {sub.name}
                            </span>
                          </div>
                          {selection.isSelectionMode ? (
                            <SelectionCheckIndicator isSelected={isSubSelected} />
                          ) : (
                            <div className="flex items-center gap-1 shrink-0">
                              <button
                                type="button"
                                onClick={() =>
                                  setFormState({ open: true, editing: sub, parent })
                                }
                                aria-label={`Ubah sub-kategori ${sub.name}`}
                                className="min-h-[32px] min-w-[32px] rounded-md text-slate-500 hover:text-emerald-700 hover:bg-slate-100 flex items-center justify-center"
                              >
                                <EditOutlineIcon />
                              </button>
                              <button
                                type="button"
                                onClick={() => setDeleteTarget(sub)}
                                aria-label={`Hapus sub-kategori ${sub.name}`}
                                className="min-h-[32px] min-w-[32px] rounded-md text-slate-400 hover:text-rose-700 hover:bg-rose-50 flex items-center justify-center"
                              >
                                <DeleteOutlineIcon />
                              </button>
                            </div>
                          )}
                        </SelectableContainer>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      {formState.open && (
        <CategoryFormModal
          kind={activeKind}
          parentCategory={formState.parent}
          initialCategory={formState.editing}
          onDismiss={() => setFormState({ open: false })}
          onSave={(data) => {
            if (data.id != null) {
              onUpdateCategory({
                id: data.id,
                name: data.name,
                parentId: data.parentId,
                kind: data.kind,
                iconKey: data.iconKey,
                colorHex: data.colorHex,
                isDefault: data.isDefault,
              });
            } else {
              onCreateCategory({
                name: data.name,
                parentId: data.parentId,
                kind: data.kind,
                iconKey: data.iconKey,
                colorHex: data.colorHex,
                isDefault: false,
              });
            }
            setFormState({ open: false });
          }}
        />
      )}

      {deleteTarget && (
        <CategoryDeleteConfirmModal
          category={deleteTarget}
          subCategoryCount={categories.filter((c) => c.parentId === deleteTarget.id).length}
          onCancel={() => setDeleteTarget(null)}
          onConfirm={() => {
            onDeleteCategory(deleteTarget.id);
            setDeleteTarget(null);
          }}
        />
      )}

      <BulkDeleteConfirmModal
        open={confirmBulkDelete && selection.activeSelectedIds.length > 0}
        title={`Hapus ${selection.activeSelectedIds.length} Kategori?`}
        message="Kategori yang dipilih (beserta sub-kategori di dalamnya) akan dihapus permanen. Catatan transaksi lama tetap aman."
        count={selection.activeSelectedIds.length}
        onCancel={() => setConfirmBulkDelete(false)}
        onConfirm={() => {
          if (onDeleteCategories) {
            onDeleteCategories(selection.activeSelectedIds);
          } else {
            selection.activeSelectedIds.forEach((id) => onDeleteCategory(id));
          }
          selection.clearSelection();
          setConfirmBulkDelete(false);
        }}
      />
    </section>
  );
};
