import React, { useState } from 'react';

const PACKAGE_STRUCTURE = `com.sakulokal.app/
├── DompetKuApp.kt
├── MainActivity.kt              (TopAppBar rata kiri + ModalNavigationDrawer)
├── di/
│   └── AppModules.kt
├── data/
│   ├── local/
│   │   ├── SakuLokalDatabase.kt (14 Entity + Room v4 + MIGRATION_3_4)
│   │   ├── RoomConverters.kt
│   │   ├── entity/
│   │   │   ├── CoreEntities.kt
│   │   │   └── AutomationAndPlanningEntities.kt
│   │   └── dao/
│   │       ├── CoreDaos.kt
│   │       ├── TransactionDao.kt
│   │       ├── AutomationDao.kt
│   │       └── AiSummaryCacheDao.kt
│   ├── mapper/
│   │   └── EntityMappers.kt
│   └── repository/
│       └── RoomFinanceRepository.kt  (withTransaction atomik)
├── domain/
│   ├── model/
│   │   ├── Enums.kt             (DateFilterPreset.ALL_TIME, WalletBrandCatalog)
│   │   └── Models.kt
│   ├── formatter/
│   │   ├── IndonesianFormatters.kt
│   │   └── NominalColorFormatter.kt  (+ Hijau, - Merah, Transfer Netral)
│   ├── calculator/
│   │   ├── MiniCalculator.kt
│   │   └── AccountingRules.kt
│   └── ai/
│       ├── AiSummaryEngine.kt   (Gemini Flash + Fallback Lokal)
│       └── DailyAiSummaryWorker.kt (WorkManager 00:00 + Cache)
└── ui/
    ├── theme/Theme.kt
    ├── components/WalletBrandBadge.kt
    ├── home/HomeScreen.kt
    ├── analytics/ExpenseAnalyticsScreen.kt
    ├── transactions/TransactionsScreen.kt
    ├── wallets/WalletsScreen.kt
    └── plans/DrawerSecondaryScreens.kt`;

const ROOM_TABLES = [
  { name: 'app_preferences', cols: 'id (PK), primaryCurrency, cycleStartDay, appLockEnabled, pinHash, pinSalt, hideBalances, defaultWalletId', idx: 'Single row id=1' },
  { name: 'wallets', cols: 'id (PK), name, type, iconKey, balanceIdr (Long), initialBalanceIdr, creditLimitIdr, billingCycleDay, dueDay, isArchived', idx: 'type, (isArchived, sortOrder)' },
  { name: 'categories', cols: 'id (PK), name, parentId (FK->categories), kind, budgetBucket, isDefault', idx: 'parentId, kind' },
  { name: 'transactions', cols: 'id (PK), type, amountIdr (Long), interestOrFeeIdr, sourceWalletId (FK), destinationWalletId (FK), categoryId (FK), occurredAt, receiptCode, inputSource, isDraft, deletedAt', idx: 'occurredAt, sourceWalletId, destinationWalletId, (type, isDraft, deletedAt)' },
  { name: 'transaction_splits', cols: 'id (PK), transactionId (FK CASCADE), categoryId (FK RESTRICT), subCategoryId, amountIdr (Long), note', idx: 'transactionId, categoryId' },
  { name: 'product_catalog_items', cols: 'id (PK), barcode (UNIQUE), productName, lastPriceIdr, unitLabel, defaultCategoryId (FK), merchantHint', idx: 'UNIQUE(barcode), productName' },
  { name: 'notification_rules', cols: 'id (PK), ruleName, packageName, mode (AUTO_RECORD/DRAFT_QUEUE), direction, amountRegex, merchantRegex, defaultWalletId', idx: '(packageName, isEnabled)' },
  { name: 'ai_summary_cache', cols: 'periodKey (PK), periodType, overview, mostWasteful, mostFrugal, keepDoing, mustChange, source, updatedAt', idx: 'periodType, updatedAt' },
  { name: 'recurring_bills & savings_goals', cols: 'title, frequency, nextDueAt | name, targetAmountIdr, currentAmountIdr, targetDateMillis', idx: '(nextDueAt, isActive), linkedWalletId' },
  { name: 'debts & debt_payments', cols: 'direction, counterpartyName, principalIdr, remainingPrincipalIdr | debtId, transactionId, principalPaidIdr', idx: '(direction, isSettled), debtId' },
];

export const ArchitectureView: React.FC = () => {
  const [section, setSection] = useState<'packages' | 'schema'>('packages');

  return (
    <div className="bg-white border border-slate-200 rounded-2xl p-6 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h3 className="text-lg font-semibold text-slate-900">Arsitektur Android DompetKu</h3>
          <p className="text-sm text-slate-500">
            Kode sumber Kotlin, Compose, Room v4, WorkManager Summarize AI, dan unit test tersedia di folder{' '}
            <span className="font-mono-num text-slate-700">app/</span>.
          </p>
        </div>
        <div className="flex items-center gap-1 p-1 bg-slate-100 rounded-lg">
          <button
            type="button"
            onClick={() => setSection('packages')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap ${
              section === 'packages' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Struktur Paket Kotlin
          </button>
          <button
            type="button"
            onClick={() => setSection('schema')}
            className={`px-3 py-1.5 text-xs font-medium rounded-md transition-colors whitespace-nowrap ${
              section === 'schema' ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'
            }`}
          >
            Skema Tabel Room
          </button>
        </div>
      </div>

      {section === 'packages' ? (
        <pre className="bg-slate-950 text-slate-100 rounded-xl p-4 text-xs font-mono-num overflow-x-auto leading-relaxed">
          {PACKAGE_STRUCTURE}
        </pre>
      ) : (
        <div className="divide-y divide-slate-200 border border-slate-200 rounded-xl overflow-hidden">
          {ROOM_TABLES.map((tbl) => (
            <div key={tbl.name} className="p-3.5 bg-white">
              <div className="flex flex-wrap items-baseline justify-between gap-2">
                <span className="text-sm font-semibold font-mono-num text-emerald-800">{tbl.name}</span>
                <span className="text-xs text-slate-500 font-mono-num">Indeks: {tbl.idx}</span>
              </div>
              <p className="text-xs text-slate-600 mt-1 font-mono-num">{tbl.cols}</p>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
