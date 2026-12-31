import React, { useEffect, useRef, useState } from 'react';
import {
  AiAgentMessage,
  AiAgentTransactionProposal,
  Category,
  Wallet,
} from '../types/finance';
import { formatRupiah, fromDateInputValue, toDateInputValue } from '../lib/accounting';
import { CheckIcon, CloseIcon, DeleteOutlineIcon, SparklesIcon } from './Icons';

const SUGGESTIONS = [
  'mie ayam 25k, es teh 5k, gojek 8k semua pake blu',
  'Sisa anggaran bulan ini?',
  'Pengeluaran terbesar bulan ini?',
  'Total saldo semua dompet?',
];

export const AiAgentSection: React.FC<{
  messages: AiAgentMessage[];
  wallets: Wallet[];
  categories: Category[];
  onSendMessage: (text: string) => void;
  onUpdateProposal: (
    messageId: string,
    proposalId: string,
    updater: (prev: AiAgentTransactionProposal) => AiAgentTransactionProposal
  ) => void;
  onApproveProposal: (messageId: string, proposalId: string) => void;
  onApproveAllPending: (messageId: string) => void;
  onDiscardProposal: (messageId: string, proposalId: string) => void;
  onClearHistory: () => void;
}> = ({
  messages,
  wallets,
  categories,
  onSendMessage,
  onUpdateProposal,
  onApproveProposal,
  onApproveAllPending,
  onDiscardProposal,
  onClearHistory,
}) => {
  const [inputText, setInputText] = useState('');
  const bottomRef = useRef<HTMLDivElement>(null);
  const activeWallets = wallets.filter((w) => !w.isArchived);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length]);

  const handleSubmit = (e?: React.FormEvent) => {
    e?.preventDefault();
    const text = inputText.trim();
    if (!text) return;
    setInputText('');
    onSendMessage(text);
  };

  return (
    <div className="flex flex-col h-[calc(100vh-148px)] min-h-[520px] bg-white border border-slate-200 rounded-2xl overflow-hidden">
      {/* Header info */}
      <div className="px-4 py-3 border-b border-slate-100 bg-slate-50/70 flex items-center justify-between gap-3">
        <div className="flex items-center gap-2.5 min-w-0">
          <div className="w-8 h-8 rounded-lg bg-emerald-100 text-emerald-700 flex items-center justify-center shrink-0">
            <SparklesIcon />
          </div>
          <div className="min-w-0">
            <p className="text-sm font-bold text-slate-900 truncate">Asisten AI DompetKu</p>
            <p className="text-[11px] text-slate-500 truncate">
              Mode Lokal (Pratinjau Web) · Aplikasi Android memakai konfigurasi Gemini yang sama dengan Rangkuman AI
            </p>
          </div>
        </div>
        {messages.length > 0 && (
          <button
            type="button"
            onClick={onClearHistory}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-semibold text-slate-600 hover:bg-slate-50"
          >
            <DeleteOutlineIcon />
            Bersihkan
          </button>
        )}
      </div>

      {/* Chat history */}
      <div className="flex-1 overflow-y-auto px-4 py-4 space-y-4">
        <p className="text-[11px] text-center text-slate-400">
          Saran AI hanya untuk informasi. Selalu cek nominal sebelum menyetujui transaksi.
        </p>

        {/* Greeting bubble */}
        <div className="flex items-start gap-2.5 max-w-[92%]">
          <div className="w-8 h-8 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-700 flex items-center justify-center shrink-0">
            <SparklesIcon />
          </div>
          <div className="rounded-2xl rounded-tl-sm bg-slate-100 px-3.5 py-2.5 text-sm text-slate-800">
            Halo! Aku Asisten AI DompetKu. Kamu bisa ketik banyak transaksi sekaligus secara singkat, atau tanya soal saldo &amp; anggaranmu.
          </div>
        </div>

        {messages.length === 0 && (
          <div className="flex flex-wrap gap-2 pl-10">
            {SUGGESTIONS.map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => onSendMessage(s)}
                className="rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:border-emerald-300 hover:bg-emerald-50/50 text-left transition-colors"
              >
                {s}
              </button>
            ))}
          </div>
        )}

        {messages.map((msg) => {
          if (msg.role === 'USER') {
            return (
              <div key={msg.id} className="flex justify-end">
                <div className="max-w-[85%] rounded-2xl rounded-tr-sm bg-emerald-700 text-white px-3.5 py-2.5 text-sm whitespace-pre-wrap">
                  {msg.text}
                </div>
              </div>
            );
          }

          const pendingCount = msg.proposals.filter((p) => p.status === 'PENDING').length;

          return (
            <div key={msg.id} className="space-y-3">
              <div className="flex items-start gap-2.5 max-w-[92%]">
                <div className="w-8 h-8 rounded-lg bg-emerald-50 border border-emerald-200 text-emerald-700 flex items-center justify-center shrink-0">
                  <SparklesIcon />
                </div>
                <div className="rounded-2xl rounded-tl-sm bg-slate-100 px-3.5 py-2.5 text-sm text-slate-800 whitespace-pre-wrap">
                  {msg.text}
                  <p className="mt-1 text-[10px] font-medium text-slate-400">
                    {msg.isAiGenerated ? 'Gemini AI' : 'Analisis Lokal'}
                  </p>
                </div>
              </div>

              {pendingCount >= 2 && (
                <div className="pl-10">
                  <button
                    type="button"
                    onClick={() => onApproveAllPending(msg.id)}
                    className="w-full sm:w-auto inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-700 hover:bg-emerald-800 text-white px-4 py-2 text-xs font-semibold transition-colors"
                  >
                    <CheckIcon />
                    Setujui Semua ({pendingCount} Transaksi)
                  </button>
                </div>
              )}

              {msg.proposals.length > 0 && (
                <div className="pl-0 sm:pl-10 space-y-3 max-w-md">
                  {msg.proposals.map((prop) => (
                    <ProposalCard
                      key={prop.id}
                      proposal={prop}
                      wallets={activeWallets}
                      categories={categories}
                      onUpdate={(fn) => onUpdateProposal(msg.id, prop.id, fn)}
                      onApprove={() => onApproveProposal(msg.id, prop.id)}
                      onDiscard={() => onDiscardProposal(msg.id, prop.id)}
                    />
                  ))}
                </div>
              )}
            </div>
          );
        })}

        <div ref={bottomRef} />
      </div>

      {/* Bottom composer */}
      <form
        onSubmit={handleSubmit}
        className="p-3 border-t border-slate-200 bg-white flex items-end gap-2"
      >
        <input
          type="text"
          value={inputText}
          onChange={(e) => setInputText(e.target.value)}
          placeholder="Contoh: mie ayam 25k, es teh 5k, gojek 8k semua pake blu..."
          className="flex-1 min-h-[44px] rounded-xl border border-slate-300 px-3.5 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-emerald-600/30 focus:border-emerald-600"
        />
        <button
          type="submit"
          disabled={!inputText.trim()}
          className="min-h-[44px] rounded-xl bg-emerald-700 disabled:bg-slate-200 disabled:text-slate-400 text-white px-4 text-sm font-semibold hover:bg-emerald-800 transition-colors shrink-0"
        >
          Kirim
        </button>
      </form>
    </div>
  );
};

const ProposalCard: React.FC<{
  proposal: AiAgentTransactionProposal;
  wallets: Wallet[];
  categories: Category[];
  onUpdate: (fn: (prev: AiAgentTransactionProposal) => AiAgentTransactionProposal) => void;
  onApprove: () => void;
  onDiscard: () => void;
}> = ({ proposal, wallets, categories, onUpdate, onApprove, onDiscard }) => {
  const isPending = proposal.status === 'PENDING';
  const statusLabel =
    proposal.status === 'APPROVED'
      ? 'Disetujui'
      : proposal.status === 'DISCARDED'
      ? 'Dibuang'
      : 'Menunggu';

  const catOptions = categories.filter((c) =>
    proposal.type === 'INCOME' ? c.kind === 'INCOME' : c.kind === 'EXPENSE'
  );

  return (
    <div
      className={`rounded-2xl border overflow-hidden transition-colors ${
        proposal.status === 'APPROVED'
          ? 'border-emerald-300 bg-emerald-50/40'
          : proposal.status === 'DISCARDED'
          ? 'border-slate-200 bg-slate-50/70 opacity-75'
          : 'border-slate-200 bg-white shadow-sm'
      }`}
    >
      <div className="px-4 py-2.5 bg-slate-100/80 border-b border-slate-200/70 flex items-center justify-between">
        <div className="flex items-center gap-2 text-sm font-bold text-slate-900">
          {proposal.status === 'DISCARDED' ? (
            <CloseIcon />
          ) : (
            <span className="w-5 h-5 rounded-md bg-emerald-700 text-white inline-flex items-center justify-center">
              <CheckIcon />
            </span>
          )}
          <span>Tambah Transaksi?</span>
        </div>
        <span
          className={`text-xs font-semibold ${
            proposal.status === 'APPROVED'
              ? 'text-emerald-700'
              : proposal.status === 'DISCARDED'
              ? 'text-rose-600'
              : 'text-slate-600'
          }`}
        >
          {statusLabel}
        </span>
      </div>

      <div className="p-4 space-y-3">
        {isPending ? (
          <>
            <input
              type="text"
              value={proposal.merchantName}
              onChange={(e) => onUpdate((p) => ({ ...p, merchantName: e.target.value }))}
              className="w-full text-sm font-medium text-slate-900 border-b border-dashed border-slate-300 pb-1 focus:outline-none focus:border-emerald-600 bg-transparent"
              placeholder="Keterangan / item"
            />
            <div className="flex items-baseline gap-1.5 border-b border-dashed border-slate-300 pb-1">
              <span className="text-lg font-bold text-slate-500">Rp</span>
              <input
                type="number"
                min={0}
                value={proposal.amountIdr || ''}
                onChange={(e) =>
                  onUpdate((p) => ({
                    ...p,
                    amountIdr: Math.max(0, parseInt(e.target.value || '0', 10) || 0),
                  }))
                }
                className="w-full text-2xl font-bold text-slate-900 focus:outline-none bg-transparent tabular-nums"
              />
            </div>
          </>
        ) : (
          <div>
            <p className="text-sm font-semibold text-slate-800">{proposal.merchantName}</p>
            <p className="text-xl font-bold text-slate-900 tabular-nums">
              {formatRupiah(proposal.amountIdr)}
            </p>
          </div>
        )}

        <div className="space-y-2 text-xs">
          <div className="flex items-center justify-between gap-3">
            <span className="text-slate-500">Tipe</span>
            <select
              disabled={!isPending}
              value={proposal.type}
              onChange={(e) =>
                onUpdate((p) => ({
                  ...p,
                  type: e.target.value as 'EXPENSE' | 'INCOME' | 'TRANSFER',
                }))
              }
              className="w-44 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 font-medium text-slate-800 disabled:opacity-70"
            >
              <option value="EXPENSE">Pengeluaran</option>
              <option value="INCOME">Pemasukan</option>
              <option value="TRANSFER">Transfer</option>
            </select>
          </div>

          <div className="flex items-center justify-between gap-3">
            <span className="text-slate-500">
              {proposal.type === 'TRANSFER' ? 'Dari Dompet' : 'Dompet'}
            </span>
            <select
              disabled={!isPending}
              value={proposal.walletId}
              onChange={(e) =>
                onUpdate((p) => ({ ...p, walletId: Number(e.target.value) }))
              }
              className="w-44 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 font-medium text-slate-800 disabled:opacity-70"
            >
              {wallets.map((w) => (
                <option key={w.id} value={w.id}>
                  {w.name}
                </option>
              ))}
            </select>
          </div>

          {proposal.type === 'TRANSFER' ? (
            <div className="flex items-center justify-between gap-3">
              <span className="text-slate-500">Ke Dompet</span>
              <select
                disabled={!isPending}
                value={proposal.destinationWalletId ?? ''}
                onChange={(e) =>
                  onUpdate((p) => ({ ...p, destinationWalletId: Number(e.target.value) || null }))
                }
                className="w-44 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 font-medium text-slate-800 disabled:opacity-70"
              >
                {wallets
                  .filter((w) => w.id !== proposal.walletId)
                  .map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.name}
                    </option>
                  ))}
              </select>
            </div>
          ) : (
            <div className="flex items-center justify-between gap-3">
              <span className="text-slate-500">Kategori</span>
              <select
                disabled={!isPending}
                value={proposal.categoryId ?? ''}
                onChange={(e) =>
                  onUpdate((p) => ({
                    ...p,
                    categoryId: e.target.value ? Number(e.target.value) : null,
                  }))
                }
                className="w-44 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 font-medium text-slate-800 disabled:opacity-70"
              >
                <option value="">Tanpa Kategori</option>
                {catOptions.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          )}

          <div className="flex items-center justify-between gap-3">
            <span className="text-slate-500">Tanggal</span>
            <input
              type="date"
              disabled={!isPending}
              value={toDateInputValue(proposal.occurredAtMillis)}
              onChange={(e) => {
                if (!e.target.value) return;
                onUpdate((p) => ({ ...p, occurredAtMillis: fromDateInputValue(e.target.value) }));
              }}
              className="w-44 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1.5 font-medium text-slate-800 disabled:opacity-70"
            />
          </div>
        </div>

        {proposal.guessedFields.length > 0 && isPending && (
          <p className="text-[11px] text-slate-500">
            Ditebak: {proposal.guessedFields.join(', ')}. Cek lagi.
          </p>
        )}

        {isPending ? (
          <div className="flex items-center gap-2 pt-1">
            <button
              type="button"
              disabled={proposal.amountIdr <= 0}
              onClick={onApprove}
              className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-lg bg-emerald-700 hover:bg-emerald-800 disabled:bg-slate-200 text-white py-2 text-xs font-semibold transition-colors"
            >
              <CheckIcon />
              Setujui
            </button>
            <button
              type="button"
              onClick={onDiscard}
              className="flex-1 inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 py-2 text-xs font-semibold transition-colors"
            >
              <CloseIcon />
              Buang
            </button>
          </div>
        ) : proposal.status === 'APPROVED' ? (
          <p className="text-[11px] font-medium text-emerald-700">Tersimpan ke Riwayat Transaksi.</p>
        ) : null}
      </div>
    </div>
  );
};
