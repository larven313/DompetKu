package com.sakulokal.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    TRANSACTIONS("Transaksi", Icons.Default.ReceiptLong),
    WALLETS("Dompet", Icons.Default.AccountBalanceWallet),
    PLANS("Rencana", Icons.Default.TrackChanges),
    SETTINGS("Insight", Icons.Default.Insights)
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
    var txInitialSubTab by remember { mutableIntStateOf(0) }
    var showQuickAddSheet by remember { mutableStateOf(openQuickAddOnLaunch) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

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
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = {
                            if (tab == MainTab.TRANSACTIONS) txInitialSubTab = 0
                            currentTab = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            MainTab.HOME -> HomeScreen(
                state = homeState,
                onToggleHideBalances = homeViewModel::toggleHideBalances,
                onOpenQuickAdd = { showQuickAddSheet = true },
                onOpenScanPlaceholder = {
                    scope.launch {
                        snackbarHostState.showSnackbar("Modul CameraX + QRIS + OCR hadir di Tahap 2")
                    }
                },
                onOpenDraftQueue = {
                    txInitialSubTab = 1
                    currentTab = MainTab.TRANSACTIONS
                },
                onOpenTransactionsTab = {
                    txInitialSubTab = 0
                    currentTab = MainTab.TRANSACTIONS
                },
                onDeleteTransaction = homeViewModel::deleteTransaction,
                modifier = Modifier.padding(innerPadding)
            )

            MainTab.TRANSACTIONS -> TransactionsScreen(
                state = txState,
                initialTab = txInitialSubTab,
                onQueryChange = transactionsViewModel::updateQuery,
                onToggleTypeFilter = transactionsViewModel::toggleTypeFilter,
                onConfirmDraft = transactionsViewModel::confirmDraft,
                onDeleteTransaction = homeViewModel::deleteTransaction,
                modifier = Modifier.padding(innerPadding)
            )

            MainTab.WALLETS -> WalletsScreen(
                state = walletsState,
                onSaveWallet = walletsViewModel::saveWallet,
                onReconcileWallet = walletsViewModel::reconcileWallet,
                onOpenQuickTransfer = { showQuickAddSheet = true },
                modifier = Modifier.padding(innerPadding)
            )

            MainTab.PLANS -> PlansOverviewScreen(
                modifier = Modifier.padding(innerPadding)
            )

            MainTab.SETTINGS -> InsightAndSettingsScreen(
                updateState = settingsUpdateState,
                onRepositorySlugChange = settingsViewModel::updateRepositorySlug,
                onCheckForUpdates = settingsViewModel::checkForUpdates,
                onDownloadAndInstall = settingsViewModel::downloadAndInstall,
                onOpenInstallPermission = settingsViewModel::openInstallPermissionSettings,
                onInstallDownloadedApk = settingsViewModel::installDownloadedApk,
                onLoadSampleData = {
                    settingsViewModel.loadSampleSeedData()
                    scope.launch { snackbarHostState.showSnackbar("Data contoh dimuat") }
                },
                onClearAllData = {
                    settingsViewModel.clearAllData()
                    scope.launch { snackbarHostState.showSnackbar("Semua data direset") }
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    if (showQuickAddSheet) {
        QuickTransactionSheet(
            wallets = homeState.wallets,
            categories = homeState.categories,
            defaultWalletId = homeState.preferences.defaultWalletId,
            onDismiss = { showQuickAddSheet = false },
            onSave = homeViewModel::saveTransaction
        )
    }
}
