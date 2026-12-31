package com.sakulokal.app

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ImportExport
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.service.FinanceNotificationListenerService
import com.sakulokal.app.ui.ai.AiAgentScreen
import com.sakulokal.app.ui.ai.AiAgentViewModel
import com.sakulokal.app.ui.analytics.AnalyticsViewModel
import com.sakulokal.app.ui.analytics.ExpenseAnalyticsScreen
import com.sakulokal.app.ui.drawer.DrawerCategoriesScreen
import com.sakulokal.app.ui.drawer.DrawerDebtsScreen
import com.sakulokal.app.ui.drawer.DrawerImportExportScreen
import com.sakulokal.app.ui.drawer.DrawerNotificationAutomationScreen
import androidx.compose.material.icons.outlined.FlightTakeoff
import com.sakulokal.app.ui.drawer.DrawerProductCatalogScreen
import com.sakulokal.app.ui.drawer.DrawerRecurringAndGoalsScreen
import com.sakulokal.app.ui.drawer.DrawerTripsScreen
import com.sakulokal.app.ui.drawer.DrawerSettingsScreen
import com.sakulokal.app.ui.drawer.DrawerViewModel
import com.sakulokal.app.ui.drawer.PinSecurityHelper
import com.sakulokal.app.ui.home.HomeEvent
import com.sakulokal.app.ui.home.HomeScreen
import com.sakulokal.app.ui.home.HomeViewModel
import com.sakulokal.app.ui.onboarding.OnboardingScreen
import com.sakulokal.app.ui.plans.PlansOverviewScreen
import com.sakulokal.app.ui.plans.SettingsViewModel
import com.sakulokal.app.ui.theme.DompetKuTheme
import com.sakulokal.app.ui.transactions.QuickTransactionSheet
import com.sakulokal.app.ui.transactions.TransactionsScreen
import com.sakulokal.app.ui.transactions.TransactionsViewModel
import com.sakulokal.app.ui.wallets.WalletsEvent
import com.sakulokal.app.ui.wallets.WalletsScreen
import com.sakulokal.app.ui.wallets.WalletsViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Outlined.Home),
    TRANSACTIONS("Transaksi", Icons.AutoMirrored.Outlined.ReceiptLong),
    WALLETS("Dompet", Icons.Outlined.AccountBalanceWallet),
    PLANS("Rencana", Icons.Outlined.TrackChanges)
}

private enum class DrawerRoute(val title: String, val icon: ImageVector) {
    AI_AGENT("Asisten AI", Icons.Outlined.AutoAwesome),
    CATEGORIES("Kelola Kategori & Subkategori", Icons.Outlined.Category),
    RECURRING_AND_GOALS("Tagihan Berulang & Target Tabungan", Icons.Outlined.Repeat),
    TRIPS("Pengeluaran Liburan", Icons.Outlined.FlightTakeoff),
    DEBTS("Buku Utang & Piutang", Icons.Outlined.RequestQuote),
    BARCODE_CATALOG("Katalog Barcode & Latih Struk", Icons.Outlined.QrCode2),
    NOTIFICATIONS("Otomatisasi & Parser Notifikasi", Icons.Outlined.NotificationsActive),
    IMPORT_EXPORT("Import & Export Data", Icons.Outlined.ImportExport),
    SETTINGS("Pengaturan", Icons.Outlined.Settings)
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val openQuickAddOnLaunch = intent?.action == "com.sakulokal.app.ACTION_QUICK_ADD"
        setContent {
            DompetKuTheme {
                DompetKuRoot(openQuickAddOnLaunch = openQuickAddOnLaunch)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DompetKuRoot(openQuickAddOnLaunch: Boolean) {
    val homeViewModel: HomeViewModel = hiltViewModel()
    val transactionsViewModel: TransactionsViewModel = hiltViewModel()
    val walletsViewModel: WalletsViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val analyticsViewModel: AnalyticsViewModel = hiltViewModel()
    val drawerViewModel: DrawerViewModel = hiltViewModel()
    val aiAgentViewModel: AiAgentViewModel = hiltViewModel()

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val txState by transactionsViewModel.uiState.collectAsStateWithLifecycle()
    val walletsState by walletsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsUpdateState by settingsViewModel.updateState.collectAsStateWithLifecycle()
    val analyticsState by analyticsViewModel.uiState.collectAsStateWithLifecycle()
    val aiConfigState by analyticsViewModel.aiConfigState.collectAsStateWithLifecycle()
    val drawerStateUi by drawerViewModel.uiState.collectAsStateWithLifecycle()
    val aiAgentState by aiAgentViewModel.uiState.collectAsStateWithLifecycle()

    if (!homeState.preferences.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { cycleStartDay, enableLock, loadSample ->
                homeViewModel.completeOnboarding(cycleStartDay, enableLock, loadSample)
            }
        )
        return
    }

    var isUnlocked by remember(homeState.preferences.appLockEnabled, homeState.preferences.pinHash) {
        mutableStateOf(
            !homeState.preferences.appLockEnabled || homeState.preferences.pinHash.isNullOrBlank()
        )
    }

    if (!isUnlocked) {
        PinUnlockGate(
            expectedPinHash = homeState.preferences.pinHash,
            pinSalt = homeState.preferences.pinSalt,
            biometricEnabled = homeState.preferences.biometricEnabled,
            onUnlocked = { isUnlocked = true }
        )
        return
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var activeDrawerRoute by remember { mutableStateOf<DrawerRoute?>(null) }
    var showExpenseAnalytics by remember { mutableStateOf(false) }
    var txInitialSubTab by remember { mutableIntStateOf(0) }
    var plansInitialSubTab by remember { mutableIntStateOf(0) }

    var showSampleConfirmDialog by remember { mutableStateOf(false) }
    var showClearSampleConfirmStep by remember { mutableIntStateOf(0) }

    var showTransactionSheet by remember { mutableStateOf(openQuickAddOnLaunch) }
    var editingTransaction by remember { mutableStateOf<TransactionWithDetails?>(null) }
    var sheetInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var sheetInitialCategoryId by remember { mutableStateOf<Long?>(null) }
    var sheetInitialDestWalletId by remember { mutableStateOf<Long?>(null) }
    var sheetInitialIsRecurring by remember { mutableStateOf(false) }
    var sheetOpenScanOnStart by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun openNewTransactionSheet(
        type: TransactionType = TransactionType.EXPENSE,
        openScan: Boolean = false,
        categoryId: Long? = null,
        destWalletId: Long? = null,
        isRecurring: Boolean = false
    ) {
        editingTransaction = null
        sheetInitialType = type
        sheetInitialCategoryId = categoryId
        sheetInitialDestWalletId = destWalletId
        sheetInitialIsRecurring = isRecurring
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

    BackHandler(enabled = drawerState.isOpen || activeDrawerRoute != null || showExpenseAnalytics || currentTab != MainTab.HOME) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            showExpenseAnalytics -> showExpenseAnalytics = false
            activeDrawerRoute != null -> activeDrawerRoute = null
            currentTab != MainTab.HOME -> currentTab = MainTab.HOME
        }
    }

    val appContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    if (FinanceNotificationListenerService.isNotificationAccessGranted(appContext)) {
                        runCatching {
                            FinanceNotificationListenerService.scanActiveNotificationsNow(appContext)
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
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
                is HomeEvent.ShowUndoBulkDelete -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Urungkan",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        homeViewModel.undoBulkDelete(event.transactionIds)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        walletsViewModel.events.collect { event ->
            when (event) {
                is WalletsEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is WalletsEvent.ShowUndoArchive -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Urungkan",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        walletsViewModel.undoDeleteWallets(event.walletIds)
                    }
                }
            }
        }
    }

    LaunchedEffect(drawerStateUi.statusMessage) {
        drawerStateUi.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            drawerViewModel.clearStatusMessage()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = activeDrawerRoute == null && !showExpenseAnalytics,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text(
                            text = "DompetKu",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Offline-first · Data Lokal Terenkripsi",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = "Pengelolaan Keuangan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                    listOf(
                        DrawerRoute.AI_AGENT,
                        DrawerRoute.CATEGORIES,
                        DrawerRoute.RECURRING_AND_GOALS,
                        DrawerRoute.TRIPS,
                        DrawerRoute.DEBTS,
                        DrawerRoute.BARCODE_CATALOG
                    ).forEach { route ->
                        NavigationDrawerItem(
                            icon = { Icon(route.icon, contentDescription = null) },
                            label = { Text(route.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = activeDrawerRoute == route && !showExpenseAnalytics,
                            onClick = {
                                showExpenseAnalytics = false
                                activeDrawerRoute = route
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = "Otomatisasi & Backup Data",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                    listOf(
                        DrawerRoute.NOTIFICATIONS,
                        DrawerRoute.IMPORT_EXPORT
                    ).forEach { route ->
                        NavigationDrawerItem(
                            icon = { Icon(route.icon, contentDescription = null) },
                            label = { Text(route.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = activeDrawerRoute == route && !showExpenseAnalytics,
                            onClick = {
                                showExpenseAnalytics = false
                                activeDrawerRoute = route
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }

                    NavigationDrawerItem(
                        icon = { Icon(Icons.Outlined.AutoFixHigh, contentDescription = null) },
                        label = { Text("Muat / Bersihkan Data Contoh", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSampleConfirmDialog = true
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    NavigationDrawerItem(
                        icon = { Icon(DrawerRoute.SETTINGS.icon, contentDescription = null) },
                        label = { Text(DrawerRoute.SETTINGS.title) },
                        selected = activeDrawerRoute == DrawerRoute.SETTINGS && !showExpenseAnalytics,
                        onClick = {
                            showExpenseAnalytics = false
                            activeDrawerRoute = DrawerRoute.SETTINGS
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                    )
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                val isSubScreen = showExpenseAnalytics || activeDrawerRoute != null
                val headerTitle = when {
                    showExpenseAnalytics -> "Detail Grafik & Analisis AI"
                    activeDrawerRoute != null -> activeDrawerRoute!!.title
                    else -> "DompetKu"
                }
                // Material 3 TopAppBar rata kiri tanpa tombol "Catat Cepat" di kanan atas
                TopAppBar(
                    title = {
                        Text(
                            text = headerTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        if (isSubScreen) {
                            IconButton(
                                onClick = {
                                    if (showExpenseAnalytics) {
                                        showExpenseAnalytics = false
                                    } else {
                                        activeDrawerRoute = null
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Kembali"
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Buka Menu Navigasi"
                                )
                            }
                        }
                    },
                    actions = {
                        // Maksimal 1 ikon utilitas kontekstual: Antrean Draft berbadge saat ada draft, atau Mode Privasi
                        if (!isSubScreen) {
                            if (homeState.draftCount > 0) {
                                IconButton(
                                    onClick = {
                                        activeDrawerRoute = null
                                        showExpenseAnalytics = false
                                        txInitialSubTab = 1
                                        currentTab = MainTab.TRANSACTIONS
                                    }
                                ) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text(homeState.draftCount.coerceAtMost(99).toString())
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.NotificationsNone,
                                            contentDescription = "Antrean Draft Transaksi"
                                        )
                                    }
                                }
                            } else {
                                IconButton(onClick = homeViewModel::toggleHideBalances) {
                                    Icon(
                                        imageVector = if (homeState.preferences.hideBalances) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (homeState.preferences.hideBalances) {
                                            "Tampilkan Nominal Saldo"
                                        } else {
                                            "Sembunyikan Nominal Saldo"
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (activeDrawerRoute == null && !showExpenseAnalytics) {
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentTab == MainTab.HOME,
                            onClick = { currentTab = MainTab.HOME },
                            colors = navItemColors,
                            icon = { Icon(MainTab.HOME.icon, contentDescription = MainTab.HOME.label) },
                            label = { Text(MainTab.HOME.label, maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = currentTab == MainTab.TRANSACTIONS,
                            onClick = {
                                txInitialSubTab = 0
                                currentTab = MainTab.TRANSACTIONS
                            },
                            colors = navItemColors,
                            icon = { Icon(MainTab.TRANSACTIONS.icon, contentDescription = MainTab.TRANSACTIONS.label) },
                            label = { Text(MainTab.TRANSACTIONS.label, maxLines = 1) }
                        )

                        // Tombol + terpusat di bottom bar (menggantikan tombol Catat Cepat di header atas)
                        NavigationBarItem(
                            selected = false,
                            onClick = { openNewTransactionSheet() },
                            colors = navItemColors,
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
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = "Tambah Transaksi"
                                        )
                                    }
                                }
                            },
                            label = { Text("Tambah", maxLines = 1) }
                        )

                        NavigationBarItem(
                            selected = currentTab == MainTab.WALLETS,
                            onClick = { currentTab = MainTab.WALLETS },
                            colors = navItemColors,
                            icon = { Icon(MainTab.WALLETS.icon, contentDescription = MainTab.WALLETS.label) },
                            label = { Text(MainTab.WALLETS.label, maxLines = 1) }
                        )
                        NavigationBarItem(
                            selected = currentTab == MainTab.PLANS,
                            onClick = { currentTab = MainTab.PLANS },
                            colors = navItemColors,
                            icon = { Icon(MainTab.PLANS.icon, contentDescription = MainTab.PLANS.label) },
                            label = { Text(MainTab.PLANS.label, maxLines = 1) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            val contentKey = when {
                showExpenseAnalytics -> "ANALYTICS"
                activeDrawerRoute != null -> "DRAWER_${activeDrawerRoute!!.name}"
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
                    "ANALYTICS" -> ExpenseAnalyticsScreen(
                        transactions = homeState.allPostedTransactions,
                        categories = homeState.categories,
                        analyticsState = analyticsState,
                        hasGeminiApiKey = aiConfigState.hasGeminiApiKey,
                        hideBalances = homeState.preferences.hideBalances,
                        onSelectPeriod = analyticsViewModel::selectPeriod,
                        onUpdateCustomRange = analyticsViewModel::updateCustomRange,
                        onAnalyzeNow = analyticsViewModel::analyzeNow,
                        onQuestionChange = analyticsViewModel::updateQuestionInput,
                        onAskQuestion = analyticsViewModel::askAiQuestion,
                        onBack = null
                    )

                    "DRAWER_${DrawerRoute.AI_AGENT.name}" -> AiAgentScreen(
                        state = aiAgentState,
                        onSendMessage = aiAgentViewModel::sendMessage,
                        onUpdateProposal = aiAgentViewModel::updateProposal,
                        onApproveProposal = aiAgentViewModel::approveProposal,
                        onApproveAllPending = aiAgentViewModel::approveAllPending,
                        onDiscardProposal = aiAgentViewModel::discardProposal,
                        onClearHistory = aiAgentViewModel::clearHistory,
                        onDismissBanner = aiAgentViewModel::dismissBanner
                    )

                    "DRAWER_${DrawerRoute.CATEGORIES.name}" -> DrawerCategoriesScreen(
                        categories = homeState.categories,
                        onSaveCategory = { category -> homeViewModel.saveCustomCategory(category) },
                        onDeleteCategory = homeViewModel::deleteCategory,
                        onDeleteCategories = homeViewModel::deleteCategories
                    )

                    "DRAWER_${DrawerRoute.RECURRING_AND_GOALS.name}" -> DrawerRecurringAndGoalsScreen(
                        recurringRules = homeState.recurringRules,
                        savingsGoals = drawerStateUi.savingsGoals,
                        wallets = homeState.wallets,
                        hideBalances = homeState.preferences.hideBalances,
                        onOpenNewTransaction = { openNewTransactionSheet(isRecurring = true) },
                        onToggleRuleActive = homeViewModel::toggleRecurringRuleActive,
                        onDeleteRule = homeViewModel::deleteRecurringRule,
                        onRunDueNow = homeViewModel::runDueRecurringNow,
                        onSaveGoal = drawerViewModel::saveSavingsGoal,
                        onContributeGoal = drawerViewModel::contributeToSavingsGoal,
                        onDeleteGoal = drawerViewModel::deleteSavingsGoal,
                        onDeleteRules = homeViewModel::deleteRecurringRules,
                        onDeleteGoals = drawerViewModel::deleteSavingsGoals
                    )

                    "DRAWER_${DrawerRoute.TRIPS.name}" -> DrawerTripsScreen(
                        trips = drawerStateUi.trips,
                        tripLinks = drawerStateUi.tripLinks,
                        transactions = homeState.allPostedTransactions,
                        hideBalances = homeState.preferences.hideBalances,
                        onSaveTrip = drawerViewModel::saveTrip,
                        onDeleteTrips = drawerViewModel::deleteTrips
                    )

                    "DRAWER_${DrawerRoute.DEBTS.name}" -> DrawerDebtsScreen(
                        debts = drawerStateUi.debts,
                        wallets = homeState.wallets,
                        hideBalances = homeState.preferences.hideBalances,
                        onCreateDebt = drawerViewModel::createDebt,
                        onRecordPayment = drawerViewModel::recordDebtPayment,
                        onDeleteDebt = drawerViewModel::deleteDebt,
                        onDeleteDebts = drawerViewModel::deleteDebts
                    )

                    "DRAWER_${DrawerRoute.BARCODE_CATALOG.name}" -> DrawerProductCatalogScreen(
                        items = drawerStateUi.productCatalog,
                        onSaveItem = drawerViewModel::saveProductCatalogItem,
                        onDeleteItem = drawerViewModel::deleteProductCatalogItem,
                        onDeleteItems = drawerViewModel::deleteProductCatalogItems,
                        trainingProfiles = drawerStateUi.receiptTrainingProfiles,
                        onSaveTrainingProfile = drawerViewModel::saveReceiptTrainingProfile,
                        onDeleteTrainingProfiles = drawerViewModel::deleteReceiptTrainingProfiles
                    )

                    "DRAWER_${DrawerRoute.NOTIFICATIONS.name}" -> DrawerNotificationAutomationScreen(
                        rules = drawerStateUi.notificationRules,
                        onSaveRule = drawerViewModel::saveNotificationRule,
                        onDeleteRule = drawerViewModel::deleteNotificationRule,
                        logs = drawerStateUi.notificationLogs,
                        wallets = homeState.wallets,
                        onClearLogs = drawerViewModel::clearNotificationLogs,
                        onDeleteRules = drawerViewModel::deleteNotificationRules
                    )

                    "DRAWER_${DrawerRoute.IMPORT_EXPORT.name}" -> DrawerImportExportScreen(
                        updateState = settingsUpdateState,
                        onExportEncryptedBackup = settingsViewModel::exportEncryptedBackupToUri,
                        onRestoreEncryptedBackup = settingsViewModel::restoreEncryptedBackupFromUri,
                        onExportCsv = settingsViewModel::exportCsvToUri,
                        onExportCsvTemplate = settingsViewModel::exportCsvTemplateToUri,
                        onExportXlsx = settingsViewModel::exportXlsxToUri,
                        onExportPdf = settingsViewModel::exportPdfToUri,
                        onUpdateExportDateFilter = settingsViewModel::updateExportDateFilter,
                        onPreviewImportFile = settingsViewModel::previewImportFromUri,
                        onConfirmImport = settingsViewModel::confirmPendingImport,
                        onDismissImport = settingsViewModel::dismissPendingImport
                    )

                    "DRAWER_${DrawerRoute.SETTINGS.name}" -> DrawerSettingsScreen(
                        drawerState = drawerStateUi,
                        updateState = settingsUpdateState,
                        onUpdateCycleStartDay = drawerViewModel::updateCycleStartDay,
                        onUpdatePrimaryCurrency = drawerViewModel::updatePrimaryCurrency,
                        onSaveAppPin = drawerViewModel::saveAppPin,
                        onDisableAppLock = drawerViewModel::disableAppLock,
                        onToggleBiometric = drawerViewModel::toggleBiometric,
                        onSaveGeminiApiKey = drawerViewModel::saveGeminiApiKey,
                        onClearGeminiApiKey = drawerViewModel::clearGeminiApiKey,
                        onSetDailyAutoSummary = drawerViewModel::setDailyAutoSummaryEnabled,
                        onRepositorySlugChange = settingsViewModel::updateRepositorySlug,
                        onCheckForUpdates = settingsViewModel::checkForUpdates,
                        onDownloadAndInstall = settingsViewModel::downloadAndInstall,
                        onOpenInstallPermission = settingsViewModel::openInstallPermissionSettings,
                        onInstallDownloadedApk = settingsViewModel::installDownloadedApk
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
                        onOpenExpenseAnalytics = {
                            analyticsViewModel.loadSummaryForCurrentPeriod(forceRefresh = false)
                            showExpenseAnalytics = true
                        },
                        onOpenBudgetPlanner = {
                            plansInitialSubTab = 0
                            currentTab = MainTab.PLANS
                        },
                        onOpenAiAgent = {
                            showExpenseAnalytics = false
                            activeDrawerRoute = DrawerRoute.AI_AGENT
                        },
                        onEditTransaction = ::openEditTransactionSheet,
                        onDeleteTransaction = homeViewModel::deleteTransaction,
                        onDeleteTransactions = homeViewModel::deleteTransactions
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
                        onDeleteTransaction = homeViewModel::deleteTransaction,
                        onDeleteTransactions = homeViewModel::deleteTransactions
                    )

                    MainTab.WALLETS.name -> WalletsScreen(
                        state = walletsState,
                        onSaveWallet = walletsViewModel::saveWallet,
                        onReconcileWallet = walletsViewModel::reconcileWallet,
                        onOpenQuickTransfer = { openNewTransactionSheet(type = TransactionType.TRANSFER) },
                        onDeleteWallets = walletsViewModel::deleteWallets,
                        onSetInvestmentCash = walletsViewModel::setInvestmentCash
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
                        onOpenNewTransaction = { openNewTransactionSheet(isRecurring = true) },
                        onOpenSettings = { activeDrawerRoute = DrawerRoute.SETTINGS },
                        onDeleteRules = homeViewModel::deleteRecurringRules
                    )
                }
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
            initialIsRecurring = sheetInitialIsRecurring,
            openReceiptScanOnStart = sheetOpenScanOnStart,
            trips = drawerStateUi.trips,
            initialTripId = editingTransaction?.transaction?.id?.let { drawerStateUi.tripLinks[it] },
            onDismiss = {
                showTransactionSheet = false
                editingTransaction = null
                sheetInitialCategoryId = null
                sheetInitialDestWalletId = null
                sheetInitialIsRecurring = false
            },
            onSaveCustomCategory = homeViewModel::saveCustomCategory,
            onDeleteCategory = homeViewModel::deleteCategory,
            onSaveReceiptTraining = drawerViewModel::saveReceiptTrainingProfile,
            onSave = homeViewModel::saveTransaction
        )
    }

    if (showSampleConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSampleConfirmDialog = false },
            title = { Text("Data Contoh DompetKu") },
            text = {
                Text(
                    "Pilih tindakan untuk data contoh. Memuat data contoh akan mengganti catatan saat ini dengan skenario demonstrasi, sedangkan Bersihkan Data menghapus seluruh catatan lokal."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsViewModel.loadSampleSeedData()
                        showSampleConfirmDialog = false
                        scope.launch { snackbarHostState.showSnackbar("Data contoh DompetKu dimuat") }
                    }
                ) { Text("Muat Data Contoh") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showSampleConfirmDialog = false }) { Text("Batal") }
                    TextButton(
                        onClick = {
                            showSampleConfirmDialog = false
                            showClearSampleConfirmStep = 1
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Bersihkan Semua") }
                }
            }
        )
    }

    if (showClearSampleConfirmStep == 1) {
        AlertDialog(
            onDismissRequest = { showClearSampleConfirmStep = 0 },
            title = { Text("Hapus Seluruh Data Lokal?") },
            text = { Text("Pastikan Anda sudah membuat backup .dkbackup sebelum menghapus semua transaksi, dompet, dan kategori.") },
            confirmButton = {
                Button(
                    onClick = {
                        settingsViewModel.clearAllData()
                        showClearSampleConfirmStep = 0
                        scope.launch { snackbarHostState.showSnackbar("Seluruh data lokal dibersihkan") }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Ya, Bersihkan") }
            },
            dismissButton = {
                TextButton(onClick = { showClearSampleConfirmStep = 0 }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun PinUnlockGate(
    expectedPinHash: String?,
    pinSalt: String?,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val activity = context as? FragmentActivity
    val canUseBiometric = remember(context, biometricEnabled) {
        biometricEnabled && BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometric() {
        if (activity == null || !canUseBiometric) return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onUnlocked()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Buka Kunci DompetKu")
            .setSubtitle("Verifikasi identitas Anda untuk membuka catatan keuangan")
            .setNegativeButtonText("Pakai PIN")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric) {
            launchBiometric()
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text("DompetKu Terkunci", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Masukkan PIN keamanan Anda untuk melanjutkan",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = pinInput,
                onValueChange = {
                    pinInput = it.filter { ch -> ch.isDigit() }.take(6)
                    errorMessage = null
                },
                label = { Text("PIN DompetKu") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            errorMessage?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (PinSecurityHelper.verifyPin(pinInput, pinSalt, expectedPinHash)) {
                        onUnlocked()
                    } else {
                        errorMessage = "PIN salah. Coba lagi."
                    }
                },
                enabled = pinInput.length >= 4,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Buka DompetKu")
            }
            if (canUseBiometric) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { launchBiometric() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Gunakan Sidik Jari / Biometrik")
                }
            }
        }
    }
}
