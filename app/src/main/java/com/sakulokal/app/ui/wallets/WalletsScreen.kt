package com.sakulokal.app.ui.wallets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalColorFormatter
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletBrandIconResolver
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.ReconcileWalletUseCase
import com.sakulokal.app.ui.components.WalletBrandBadge
import com.sakulokal.app.ui.components.WalletBrandPickerDialog
import com.sakulokal.app.ui.theme.RupiahVisualTransformation
import com.sakulokal.app.ui.theme.nominalColorForPolarity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.sakulokal.app.ui.components.DompetKuPullToRefreshBox
import javax.inject.Inject

sealed interface WalletsEvent {
    data class ShowUndoArchive(val walletIds: List<Long>, val message: String) : WalletsEvent
    data class ShowMessage(val message: String) : WalletsEvent
}

data class WalletsUiState(
    val wallets: List<Wallet> = emptyList(),
    val investmentCashByWallet: Map<Long, Long> = emptyMap(),
    val hideBalances: Boolean = false
)

@HiltViewModel
class WalletsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val reconcileWalletUseCase: ReconcileWalletUseCase
) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = combine(
        repository.observeWallets(),
        repository.observeInvestmentCashByWallet(),
        repository.observePreferences()
    ) { wallets, cashMap, prefs ->
        WalletsUiState(
            wallets = wallets,
            investmentCashByWallet = cashMap,
            hideBalances = prefs.hideBalances
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletsUiState()
    )

    private val _events = MutableSharedFlow<WalletsEvent>()
    val events = _events.asSharedFlow()

    fun saveWallet(wallet: Wallet) {
        viewModelScope.launch { repository.saveWallet(wallet) }
    }

    fun setInvestmentCash(walletId: Long, cashIdr: Long) {
        viewModelScope.launch {
            repository.setInvestmentCash(walletId, cashIdr)
            _events.emit(WalletsEvent.ShowMessage("Saldo Kas/RDN investasi diperbarui"))
        }
    }

    fun reconcileWallet(walletId: Long, actualBalanceIdr: Long, note: String) {
        viewModelScope.launch {
            reconcileWalletUseCase(walletId, actualBalanceIdr, note)
        }
    }

    fun deleteWallets(walletIds: List<Long>) {
        if (walletIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.archiveWallets(walletIds)
            if (count > 0) {
                _events.emit(
                    WalletsEvent.ShowUndoArchive(
                        walletIds = walletIds.distinct(),
                        message = "$count dompet dihapus"
                    )
                )
            }
        }
    }

    fun undoDeleteWallets(walletIds: List<Long>) {
        if (walletIds.isEmpty()) return
        viewModelScope.launch {
            val restored = repository.restoreArchivedWallets(walletIds)
            if (restored > 0) {
                _events.emit(WalletsEvent.ShowMessage("$restored dompet dipulihkan"))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalletsScreen(
    state: WalletsUiState,
    onSaveWallet: (Wallet) -> Unit,
    onReconcileWallet: (Long, Long, String) -> Unit,
    onOpenQuickTransfer: () -> Unit,
    onDeleteWallets: (List<Long>) -> Unit = {},
    onSetInvestmentCash: (Long, Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showWalletEditor by remember { mutableStateOf(false) }
    var reconcileTarget by remember { mutableStateOf<Wallet?>(null) }
    var cashEditTarget by remember { mutableStateOf<Wallet?>(null) }
    var showInvestSyncGuide by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val investmentWallets = remember(state.wallets) {
        state.wallets.filter { it.type == WalletType.INVESTMENT }
    }
    val totalInvestAsset = remember(investmentWallets) {
        investmentWallets.sumOf { it.balanceIdr }
    }
    val totalInvestCash = remember(investmentWallets, state.investmentCashByWallet) {
        investmentWallets.sumOf { state.investmentCashByWallet[it.id] ?: 0L }
    }

    val haptic = LocalHapticFeedback.current
    val visibleWalletIds = remember(state.wallets) { state.wallets.map { it.id }.toSet() }
    val activeSelectedIds = selectedIds.intersect(visibleWalletIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    val grouped = remember(state.wallets) {
        state.wallets.groupBy { it.type }
    }

    DompetKuPullToRefreshBox(modifier = modifier) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isSelectionMode) {
            item(key = "wallet_selection_bar") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = { selectedIds = emptySet() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Batal pilih")
                        }
                        Text(
                            text = "${activeSelectedIds.size} dipilih",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        val allSelected = activeSelectedIds.size == visibleWalletIds.size && visibleWalletIds.isNotEmpty()
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else visibleWalletIds
                            }
                        ) {
                            Text(if (allSelected) "Kosongkan" else "Pilih Semua")
                        }
                        Button(
                            onClick = { showBulkDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus (${activeSelectedIds.size})")
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            editingWallet = null
                            showWalletEditor = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tambah Dompet",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenQuickTransfer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Transfer",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!isSelectionMode && investmentWallets.isNotEmpty()) {
            item(key = "investment_summary_card") {
                val mask: (Long) -> String = { v ->
                    if (state.hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(v)
                }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.TrendingUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text("Investasi & Kas (RDN)", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = { showInvestSyncGuide = true }) {
                                Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Hubungkan Bibit/Bareksa")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Nilai Aset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(mask(totalInvestAsset), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Kas / RDN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(mask(totalInvestCash), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Total Portofolio", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    mask(totalInvestAsset + totalInvestCash),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(
                            text = "Ketuk \"Atur Kas\" pada kartu investasi untuk mencatat saldo kas/RDN yang belum dibelikan produk.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        grouped.forEach { (type, walletsInGroup) ->
            item(key = "group_${type.name}") {
                Text(
                    text = walletGroupLabel(type),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(walletsInGroup, key = { it.id }) { wallet ->
                val isSelected = wallet.id in activeSelectedIds
                val balanceNominal = NominalColorFormatter.formatSignedNominal(
                    signedAmountIdr = wallet.balanceIdr,
                    showPlusForPositive = false,
                    hideBalance = state.hideBalances
                )
                val balanceColor = when {
                    wallet.balanceIdr < 0L -> nominalColorForPolarity(balanceNominal.polarity)
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Card(
                    colors = if (isSelected) {
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                        )
                    } else {
                        CardDefaults.cardColors()
                    },
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (isSelected) selectedIds - wallet.id else selectedIds + wallet.id
                                } else {
                                    editingWallet = wallet
                                    showWalletEditor = true
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selectedIds = if (isSelected) selectedIds - wallet.id else selectedIds + wallet.id
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WalletBrandBadge(wallet = wallet, size = 44.dp)

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val resolvedVisual = WalletBrandIconResolver.resolve(wallet.name, wallet.type, wallet.iconKey)
                            val meta = buildList {
                                add(resolvedVisual.label)
                                wallet.accountLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
                                if (wallet.type == WalletType.CREDIT_CARD && wallet.creditLimitIdr != null) {
                                    add("Limit ${IndonesianFormatters.formatRupiah(wallet.creditLimitIdr)}")
                                }
                                if (wallet.dueDay != null) {
                                    add("Jatuh tempo tgl ${wallet.dueDay}")
                                }
                            }.joinToString(" · ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = balanceNominal.text,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = balanceColor
                            )
                            if (wallet.type == WalletType.INVESTMENT) {
                                val rdnCash = state.investmentCashByWallet[wallet.id] ?: 0L
                                Text(
                                    text = "Kas / RDN: ${if (state.hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(rdnCash)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (isSelectionMode) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = null
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (wallet.type == WalletType.INVESTMENT) {
                                    TextButton(onClick = { cashEditTarget = wallet }) {
                                        Text("Atur Kas")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingWallet = wallet
                                        showWalletEditor = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit dompet"
                                    )
                                }
                                TextButton(onClick = { reconcileTarget = wallet }) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sesuaikan")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showBulkDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Hapus ${activeSelectedIds.size} dompet?") },
            text = {
                Text("Dompet yang dipilih akan dihapus dari daftar dompet aktif dan ringkasan saldo. Riwayat transaksi lama tetap tersimpan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = activeSelectedIds.toList()
                        showBulkDeleteConfirm = false
                        selectedIds = emptySet()
                        onDeleteWallets(idsToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showWalletEditor) {
        WalletEditorDialog(
            initialWallet = editingWallet,
            onDismiss = {
                showWalletEditor = false
                editingWallet = null
            },
            onSave = {
                onSaveWallet(it)
                showWalletEditor = false
                editingWallet = null
            }
        )
    }

    reconcileTarget?.let { target ->
        ReconcileWalletDialog(
            wallet = target,
            onDismiss = { reconcileTarget = null },
            onConfirm = { actual, note ->
                onReconcileWallet(target.id, actual, note)
                reconcileTarget = null
            }
        )
    }

    cashEditTarget?.let { target ->
        val rupiahTransform = remember { RupiahVisualTransformation() }
        var cashInput by remember(target.id) {
            mutableStateOf((state.investmentCashByWallet[target.id] ?: 0L).takeIf { it > 0L }?.toString().orEmpty())
        }
        AlertDialog(
            onDismissRequest = { cashEditTarget = null },
            title = { Text("Atur Kas / RDN — ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Catat saldo kas atau RDN mengendap di ${target.name} yang belum dibelikan reksa dana / saham / emas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = cashInput,
                        onValueChange = { cashInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Saldo Kas / RDN") },
                        visualTransformation = rupiahTransform,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetInvestmentCash(target.id, cashInput.toLongOrNull() ?: 0L)
                    cashEditTarget = null
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { cashEditTarget = null }) { Text("Batal") }
            }
        )
    }

    if (showInvestSyncGuide) {
        AlertDialog(
            onDismissRequest = { showInvestSyncGuide = false },
            title = { Text("Skema Integrasi Bibit & Bareksa") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Saat ini Bibit dan Bareksa belum menyediakan API publik pribadi untuk aplikasi pihak ketiga.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "3 opsi realistis yang aman di DompetKu:\n\n1. Parser Notifikasi / Gmail (Otomatis): Aktifkan centang Bibit, Bareksa & Gmail di menu Otomatisasi & Parser Notifikasi agar konfirmasi pembelian/top up otomatis masuk antrean draft.\n\n2. Catat Nilai Aset + Kas/RDN Terpisah: Gunakan tombol \"Sesuaikan\" untuk update NAB/nilai portofolio & \"Atur Kas\" untuk saldo RDN.\n\n3. Import E-Statement (CSV/XLSX): Rekap mutasi bulanan dari e-statement email Bibit/Bareksa lalu impor lewat menu Import & Export Data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showInvestSyncGuide = false }) { Text("Mengerti") }
            }
        )
    }
}

private fun walletGroupLabel(type: WalletType): String = when (type) {
    WalletType.CASH -> "Uang Tunai"
    WalletType.BANK -> "Rekening Bank"
    WalletType.EWALLET -> "E-Wallet"
    WalletType.CREDIT_CARD -> "Kartu Kredit"
    WalletType.SAVINGS_DEPOSIT -> "Tabungan & Deposito"
    WalletType.INVESTMENT -> "Aset Investasi"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletEditorDialog(
    initialWallet: Wallet?,
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit
) {
    val isEditing = initialWallet != null
    var name by remember(initialWallet?.id) { mutableStateOf(initialWallet?.name.orEmpty()) }
    var selectedType by remember(initialWallet?.id) { mutableStateOf(initialWallet?.type ?: WalletType.EWALLET) }
    var manualBrandIconKey by remember(initialWallet?.id) {
        mutableStateOf(
            initialWallet?.iconKey?.takeIf { it.startsWith("brand:") }
        )
    }
    var accountLabel by remember(initialWallet?.id) { mutableStateOf(initialWallet?.accountLabel.orEmpty()) }
    var balanceText by remember(initialWallet?.id) { mutableStateOf(initialWallet?.balanceIdr?.toString() ?: "") }
    var creditLimitText by remember(initialWallet?.id) { mutableStateOf(initialWallet?.creditLimitIdr?.toString() ?: "") }
    var showBrandPicker by remember { mutableStateOf(false) }

    val rupiahTransformation = remember { RupiahVisualTransformation() }
    val liveVisual = remember(name, selectedType, manualBrandIconKey) {
        WalletBrandIconResolver.resolve(name, selectedType, manualBrandIconKey)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Dompet" else "Tambah Dompet Baru") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { showBrandPicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WalletBrandBadge(
                            walletName = name,
                            walletType = selectedType,
                            iconKey = manualBrandIconKey,
                            size = 44.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = liveVisual.label,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (manualBrandIconKey != null) "Brand dipilih manual · Ketuk untuk ubah"
                                else "Deteksi brand otomatis · Ketuk untuk pilih manual",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { next ->
                        name = next
                        if (manualBrandIconKey == null && !isEditing) {
                            WalletBrandIconResolver.detectBrandFromName(next)?.let { detected ->
                                selectedType = detected.suggestedType
                            }
                        }
                    },
                    label = { Text("Nama Dompet (mis: ShopeePay, GoPay, BCA, Bibit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Jenis Dompet", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WalletType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(walletGroupLabel(type)) }
                        )
                    }
                }

                if (!isEditing) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { next ->
                            balanceText = next.filterIndexed { idx, ch -> ch.isDigit() || (ch == '-' && idx == 0) }
                        },
                        label = { Text("Saldo Awal") },
                        visualTransformation = rupiahTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    label = { Text("Label Rekening (opsional, mis: •••• 1234)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType == WalletType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitText,
                        onValueChange = { creditLimitText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Limit Kartu Kredit") },
                        visualTransformation = rupiahTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim().ifBlank { "Dompet Baru" }
                    val resolved = WalletBrandIconResolver.resolve(cleanName, selectedType, manualBrandIconKey)
                    val initialBal = balanceText.toLongOrNull() ?: 0L
                    val nextWallet = if (initialWallet != null) {
                        initialWallet.copy(
                            name = cleanName,
                            type = selectedType,
                            accountLabel = accountLabel.trim().ifBlank { null },
                            iconKey = resolved.iconKey,
                            creditLimitIdr = creditLimitText.toLongOrNull()
                        )
                    } else {
                        Wallet(
                            name = cleanName,
                            type = selectedType,
                            balanceIdr = initialBal,
                            initialBalanceIdr = initialBal,
                            accountLabel = accountLabel.trim().ifBlank { null },
                            iconKey = resolved.iconKey,
                            creditLimitIdr = creditLimitText.toLongOrNull()
                        )
                    }
                    onSave(nextWallet)
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showBrandPicker) {
        WalletBrandPickerDialog(
            selectedIconKey = manualBrandIconKey,
            fallbackType = selectedType,
            onDismiss = { showBrandPicker = false },
            onSelectBrand = { brand ->
                if (brand == null) {
                    manualBrandIconKey = null
                } else {
                    manualBrandIconKey = "brand:${brand.id}"
                    selectedType = brand.suggestedType
                    if (name.isBlank()) {
                        name = brand.displayName
                    }
                }
                showBrandPicker = false
            }
        )
    }
}

@Composable
private fun ReconcileWalletDialog(
    wallet: Wallet,
    onDismiss: () -> Unit,
    onConfirm: (actualBalanceIdr: Long, note: String) -> Unit
) {
    var actualText by remember { mutableStateOf(wallet.balanceIdr.toString()) }
    var note by remember { mutableStateOf("Penyesuaian saldo riil") }
    val rupiahTransformation = remember { RupiahVisualTransformation() }
    val actual = actualText.toLongOrNull() ?: wallet.balanceIdr
    val delta = AccountingRules.calculateReconciliationDelta(wallet.balanceIdr, actual)
    val deltaFormatted = NominalColorFormatter.formatSignedNominal(delta, showPlusForPositive = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rekonsiliasi ${wallet.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Saldo tercatat: ${IndonesianFormatters.formatRupiah(wallet.balanceIdr)}")
                OutlinedTextField(
                    value = actualText,
                    onValueChange = { next ->
                        actualText = next.filterIndexed { idx, ch -> ch.isDigit() || (ch == '-' && idx == 0) }
                    },
                    label = { Text("Saldo Riil Saat Ini") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Selisih penyesuaian: ${deltaFormatted.text}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = nominalColorForPolarity(deltaFormatted.polarity)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(actual, note) }) {
                Text("Sesuaikan Saldo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
