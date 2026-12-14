package com.sakulokal.app.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletType
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.ReconcileWalletUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WalletsUiState(
    val wallets: List<Wallet> = emptyList(),
    val hideBalances: Boolean = false
)

@HiltViewModel
class WalletsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val reconcileWalletUseCase: ReconcileWalletUseCase
) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = combine(
        repository.observeWallets(),
        repository.observePreferences()
    ) { wallets, prefs ->
        WalletsUiState(wallets = wallets, hideBalances = prefs.hideBalances)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletsUiState()
    )

    fun saveWallet(wallet: Wallet) {
        viewModelScope.launch { repository.saveWallet(wallet) }
    }

    fun reconcileWallet(walletId: Long, actualBalanceIdr: Long, note: String) {
        viewModelScope.launch {
            reconcileWalletUseCase(walletId, actualBalanceIdr, note)
        }
    }
}

@Composable
fun WalletsScreen(
    state: WalletsUiState,
    onSaveWallet: (Wallet) -> Unit,
    onReconcileWallet: (Long, Long, String) -> Unit,
    onOpenQuickTransfer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var reconcileTarget by remember { mutableStateOf<Wallet?>(null) }

    val grouped = remember(state.wallets) {
        state.wallets.groupBy { it.type }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Tambah Dompet")
                }
                OutlinedButton(
                    onClick = onOpenQuickTransfer,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Transfer Cepat")
                }
            }
        }

        grouped.forEach { (type, walletsInGroup) ->
            item(key = "group_${type.name}") {
                Text(
                    text = when (type) {
                        WalletType.CASH -> "Uang Tunai"
                        WalletType.BANK -> "Rekening Bank"
                        WalletType.EWALLET -> "E-Wallet"
                        WalletType.CREDIT_CARD -> "Kartu Kredit"
                        WalletType.SAVINGS_DEPOSIT -> "Tabungan & Deposito"
                        WalletType.INVESTMENT -> "Aset Investasi Manual"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(walletsInGroup, key = { it.id }) { wallet ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wallet.name, style = MaterialTheme.typography.titleMedium)
                            val meta = buildList {
                                wallet.accountLabel?.let { add(it) }
                                if (wallet.type == WalletType.CREDIT_CARD && wallet.creditLimitIdr != null) {
                                    add("Limit ${IndonesianFormatters.formatRupiah(wallet.creditLimitIdr)}")
                                }
                                if (wallet.dueDay != null) {
                                    add("Jatuh tempo tgl ${wallet.dueDay}")
                                }
                            }.joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (state.hideBalances) "Rp••••••"
                                else IndonesianFormatters.formatRupiah(wallet.balanceIdr),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = { reconcileTarget = wallet }) {
                            Icon(Icons.Default.Tune, contentDescription = null)
                            Text("Rekonsiliasi")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddWalletDialog(
            onDismiss = { showAddDialog = false },
            onSave = {
                onSaveWallet(it)
                showAddDialog = false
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
}

@Composable
private fun AddWalletDialog(
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(WalletType.BANK) }
    var balanceText by remember { mutableStateOf("0") }
    var creditLimitText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Dompet Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Dompet") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(WalletType.CASH, WalletType.BANK, WalletType.EWALLET).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.name) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(WalletType.CREDIT_CARD, WalletType.SAVINGS_DEPOSIT, WalletType.INVESTMENT).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("Saldo Awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (selectedType == WalletType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitText,
                        onValueChange = { creditLimitText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Limit Kartu Kredit (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceText.toLongOrNull() ?: 0L
                    onSave(
                        Wallet(
                            name = name.trim().ifBlank { "Dompet Baru" },
                            type = selectedType,
                            balanceIdr = bal,
                            initialBalanceIdr = bal,
                            creditLimitIdr = creditLimitText.toLongOrNull()
                        )
                    )
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ReconcileWalletDialog(
    wallet: Wallet,
    onDismiss: () -> Unit,
    onConfirm: (actualBalanceIdr: Long, note: String) -> Unit
) {
    var actualText by remember { mutableStateOf(wallet.balanceIdr.toString()) }
    var note by remember { mutableStateOf("Penyesuaian saldo riil") }
    val actual = actualText.toLongOrNull() ?: wallet.balanceIdr
    val delta = AccountingRules.calculateReconciliationDelta(wallet.balanceIdr, actual)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rekonsiliasi ${wallet.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Saldo tercatat: ${IndonesianFormatters.formatRupiah(wallet.balanceIdr)}")
                OutlinedTextField(
                    value = actualText,
                    onValueChange = { actualText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("Saldo Riil Saat Ini (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Text(
                    text = "Selisih penyesuaian: ${IndonesianFormatters.formatRupiah(delta, showPlusSign = true)}",
                    style = MaterialTheme.typography.titleMedium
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
