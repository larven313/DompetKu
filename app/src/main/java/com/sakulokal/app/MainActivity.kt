package com.sakulokal.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.ui.analytics.ExpenseAnalyticsScreen
import com.sakulokal.app.ui.home.HomeEvent
import com.sakulokal.app.ui.home.HomeScreen
import com.sakulokal.app.ui.home.HomeViewModel
import com.sakulokal.app.ui.onboarding.OnboardingScreen
import com.sakulokal.app.ui.plans.InsightAndSettingsScreen
import com.sakulokal.app.ui.plans.PlansOverviewScreen
import com.sakulokal.app.ui.plans.SettingsViewModel
import com.sakulokal.app.ui.theme.SakuLokalTheme
import com.sakulokal.app.ui.transactions.QuickTransactionSheet
import com.sakulokal.app.ui.transactions.TransactionsScreen
import com.sakulokal.app.ui.transactions.TransactionsViewModel
import com.sakulokal.app.ui.wallets.WalletsScreen
import com.sakulokal.app.ui.wallets.WalletsViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Default.Home),
    TRANSACTIONS("Transaksi", Icons.AutoMirrored.Filled.ReceiptLong),
    WALLETS("Dompet", Icons.Default.AccountBalanceWallet),
    PLANS("Rencana", Icons.Default.TrackChanges)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openQuickAddOnLaunch = intent?.action == "com.sakulokal.app.ACTION_QUICK_ADD"
        setContent {
            SakuLokalTheme {
                SakuLokalRoot(openQuickAddOnLaunch = openQuickAddOnLaunch)
            }
        }
    }
}

@Composable
fun SakuLokalRoot(openQuickAddOnLaunch: Boolean) {
    val homeViewModel: HomeViewModel = hiltViewModel()
    val transactionsViewModel: TransactionsViewModel = hiltViewModel()
    val walletsViewModel: WalletsViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val txState by transactionsViewModel.uiState.collectAsStateWithLifecycle()
    val walletsState by walletsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsUpdateState by settingsViewModel.updateState.collectAsStateWithLifecycle()

    if (!homeState.preferences.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { cycleStartDay, enableLock, loadSample ->
                homeViewModel.completeOnboarding(cycleStartDay, enableLock, loadSample)
            }
        )
        return
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var showSettingsPage by remember { mutableStateOf(false) }
    var showExpenseAnalytics by remember { mutableStateOf(false) }
    var txInitialSubTab by remember { mutableIntStateOf(0) }
    var plansInitialSubTab by remember { mutableIntStateOf(0) }

    var showTransactionSheet by remember { mutableStateOf(openQuickAddOnLaunch) }
    var editingTransaction by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var sheetInitialCategoryId by remember { mutableStateOf<Long?>(null) }
    var sheetInitialDestWalletId by remember { mutableStateOf<Long?>(null) }
    var sheetOpenScanOnStart by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun openNewTransactionSheet(
        type: TransactionType = TransactionType.EXPENSE,
        openScan: Boolean = false,
        categoryId: Long? = null,
        destWalletId: Long? = null
    ) {
        editingTransaction = null
        sheetInitialType = type
        sheetInitialCategoryId = categoryId
        sheetInitialDestWalletId = destWalletId
        sheetOpenScanOnStart = openScan
        showTransactionSheet = true
    }

    fun openEditTransactionSheet(item: TransactionWithDetails) {
        editingTransaction = item
        sheetInitialType = item.transaction.type
        sheetInitialCategoryId = null
        sheetInitialDestWalletId = null
        sheetOpenScanOnStart = false
        showTransactionSheet = true
    }

    LaunchedEffect(Unit) {
        homeViewModel.events.collect { event ->
            when (event) {
                is HomeEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is HomeEvent.ShowUndoDelete -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Urungkan",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        homeViewModel.undoDelete(event.transactionId)
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = !showSettingsPage && !showExpenseAnalytics && currentTab == MainTab.HOME,
                    onClick = {
                        showSettingsPage = false
                        showExpenseAnalytics = false
                        currentTab = MainTab.HOME
                    },
                    icon = { Icon(MainTab.HOME.icon, contentDescription = MainTab.HOME.label) },
                    label = { Text(MainTab.HOME.label) }
                )
                NavigationBarItem(
                    selected = !showSettingsPage && !showExpenseAnalytics && currentTab == MainTab.TRANSACTIONS,
                    onClick = {
                        showSettingsPage = false
                        showExpenseAnalytics = false
                        txInitialSubTab = 0
                        currentTab = MainTab.TRANSACTIONS
                    },
                    icon = { Icon(MainTab.TRANSACTIONS.icon, contentDescription = MainTab.TRANSACTIONS.label) },
                    label = { Text(MainTab.TRANSACTIONS.label) }
                )

                // Tombol shortcut + tepat di tengah bottom bar
                NavigationBarItem(
                    selected = false,
                    onClick = { openNewTransactionSheet() },
                    icon = {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Tambah Transaksi"
                                )
                            }
                        }
                    },
                    label = { Text("Tambah") }
                )

                NavigationBarItem(
                    selected = !showSettingsPage && !showExpenseAnalytics && currentTab == MainTab.WALLETS,
                    onClick = {
                        showSettingsPage = false
                        showExpenseAnalytics = false
                        currentTab = MainTab.WALLETS
                    },
                    icon = { Icon(MainTab.WALLETS.icon, contentDescription = MainTab.WALLETS.label) },
                    label = { Text(MainTab.WALLETS.label) }
                )
                NavigationBarItem(
                    selected = !showSettingsPage && !showExpenseAnalytics && currentTab == MainTab.PLANS,
                    onClick = {
                        showSettingsPage = false
                        showExpenseAnalytics = false
                        currentTab = MainTab.PLANS
                    },
                    icon = { Icon(MainTab.PLANS.icon, contentDescription = MainTab.PLANS.label) },
                    label = { Text(MainTab.PLANS.label) }
                )
            }
        }
    ) { innerPadding ->
        val contentKey = when {
            showSettingsPage -> "SETTINGS"
            showExpenseAnalytics -> "ANALYTICS"
            else -> currentTab.name
        }
        AnimatedContent(
            targetState = contentKey,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
            },
            label = "main_tab_transition",
            modifier = Modifier.padding(innerPadding)
        ) { target ->
            when (target) {
                "SETTINGS" -> InsightAndSettingsScreen(
                    updateState = settingsUpdateState,
                    onRepositorySlugChange = settingsViewModel::updateRepositorySlug,
                    onCheckForUpdates = settingsViewModel::checkForUpdates,
                    onDownloadAndInstall = settingsViewModel::downloadAndInstall,
                    onOpenInstallPermission = settingsViewModel::openInstallPermissionSettings,
                    onInstallDownloadedApk = settingsViewModel::installDownloadedApk,
                    onExportCsv = settingsViewModel::exportCsvToUri,
                    onExportCsvTemplate = settingsViewModel::exportCsvTemplateToUri,
                    onExportXlsx = settingsViewModel::exportXlsxToUri,
                    onExportPdf = settingsViewModel::exportPdfToUri,
                    onPreviewImportFile = settingsViewModel::previewImportFromUri,
                    onConfirmImport = settingsViewModel::confirmPendingImport,
                    onDismissImport = settingsViewModel::dismissPendingImport,
                    onLoadSampleData = {
                        settingsViewModel.loadSampleSeedData()
                        scope.launch { snackbarHostState.showSnackbar("Data contoh dimuat") }
                    },
                    onClearAllData = {
                        settingsViewModel.clearAllData()
                        scope.launch { snackbarHostState.showSnackbar("Semua data direset") }
                    },
                    onBack = { showSettingsPage = false }
                )

                "ANALYTICS" -> ExpenseAnalyticsScreen(
                    transactions = homeState.allPostedTransactions,
                    categories = homeState.categories,
                    cycleStartMillis = homeState.summary.cycleStartMillis,
                    cycleEndMillis = homeState.summary.cycleEndMillis,
                    hideBalances = homeState.preferences.hideBalances,
                    onBack = { showExpenseAnalytics = false }
                )

                MainTab.HOME.name -> HomeScreen(
                    state = homeState,
                    onToggleHideBalances = homeViewModel::toggleHideBalances,
                    onOpenQuickAdd = { openNewTransactionSheet() },
                    onOpenScanReceipt = { openNewTransactionSheet(type = TransactionType.EXPENSE, openScan = true) },
                    onOpenDraftQueue = {
                        txInitialSubTab = 1
                        currentTab = MainTab.TRANSACTIONS
                    },
                    onOpenTransactionsTab = {
                        txInitialSubTab = 0
                        currentTab = MainTab.TRANSACTIONS
                    },
                    onOpenExpenseAnalytics = { showExpenseAnalytics = true },
                    onOpenBudgetPlanner = {
                        plansInitialSubTab = 0
                        currentTab = MainTab.PLANS
                    },
                    onOpenSettings = { showSettingsPage = true },
                    onEditTransaction = ::openEditTransactionSheet,
                    onDeleteTransaction = homeViewModel::deleteTransaction
                )

                MainTab.TRANSACTIONS.name -> TransactionsScreen(
                    state = txState,
                    initialTab = txInitialSubTab,
                    onQueryChange = transactionsViewModel::updateQuery,
                    onSetDateFilter = transactionsViewModel::setDateFilter,
                    onSetTypeFilters = transactionsViewModel::setTypeFilters,
                    onSetCategoryFilters = transactionsViewModel::setCategoryFilters,
                    onResetFilters = transactionsViewModel::resetFilters,
                    onConfirmDraft = transactionsViewModel::confirmDraft,
                    onEditTransaction = ::openEditTransactionSheet,
                    onDeleteTransaction = homeViewModel::deleteTransaction
                )

                MainTab.WALLETS.name -> WalletsScreen(
                    state = walletsState,
                    onSaveWallet = walletsViewModel::saveWallet,
                    onReconcileWallet = walletsViewModel::reconcileWallet,
                    onOpenQuickTransfer = { openNewTransactionSheet(type = TransactionType.TRANSFER) }
                )

                else -> PlansOverviewScreen(
                    recurringRules = homeState.recurringRules,
                    wallets = homeState.wallets,
                    categories = homeState.categories,
                    budgetSettings = homeState.budgetSettings,
                    budgetSummary = homeState.budgetSummary,
                    hideBalances = homeState.preferences.hideBalances,
                    initialSubTab = plansInitialSubTab,
                    onSaveBudgetSettings = homeViewModel::saveBudgetSettings,
                    onResetBudgetNow = homeViewModel::resetBudgetPeriodNow,
                    onRecordSalary = { salaryCategoryId ->
                        openNewTransactionSheet(
                            type = TransactionType.INCOME,
                            categoryId = salaryCategoryId
                        )
                    },
                    onRecordGoalTransfer = { walletId ->
                        openNewTransactionSheet(
                            type = TransactionType.TRANSFER,
                            destWalletId = walletId
                        )
                    },
                    onToggleRuleActive = homeViewModel::toggleRecurringRuleActive,
                    onDeleteRule = homeViewModel::deleteRecurringRule,
                    onRunDueNow = homeViewModel::runDueRecurringNow,
                    onOpenNewTransaction = { openNewTransactionSheet() },
                    onOpenSettings = { showSettingsPage = true }
                )
            }
        }
    }

    if (showTransactionSheet) {
        QuickTransactionSheet(
            wallets = homeState.wallets,
            categories = homeState.categories,
            defaultWalletId = homeState.preferences.defaultWalletId,
            initialTransaction = editingTransaction,
            initialType = sheetInitialType,
            initialCategoryId = sheetInitialCategoryId,
            initialDestWalletId = sheetInitialDestWalletId,
            openReceiptScanOnStart = sheetOpenScanOnStart,
            onDismiss = {
                showTransactionSheet = false
                editingTransaction = null
                sheetInitialCategoryId = null
                sheetInitialDestWalletId = null
            },
            onSaveCustomCategory = homeViewModel::saveCustomCategory,
            onSave = homeViewModel::saveTransaction
        )
    }
}
