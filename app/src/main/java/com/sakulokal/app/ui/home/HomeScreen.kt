package com.sakulokal.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.HomeUiState
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails

@Composable
fun HomeScreen(
    state: HomeUiState,
    onToggleHideBalances: () -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenScanPlaceholder: () -> Unit,
    onOpenDraftQueue: () -> Unit,
    onOpenTransactionsTab: () -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val hidden = state.preferences.hideBalances
    fun maskableRupiah(amount: Long, showPlus: Boolean = false): String =
        if (hidden) "Rp••••••" else IndonesianFormatters.formatRupiah(amount, showPlus)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kekayaan Bersih",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        IconButton(onClick = onToggleHideBalances) {
                            Icon(
                                imageVector = if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (hidden) "Tampilkan saldo" else "Sembunyikan saldo",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Text(
                        text = maskableRupiah(state.summary.netWorthIdr),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Pemasukan Siklus",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = maskableRupiah(state.summary.totalIncomeIdr, showPlus = true),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Pengeluaran Siklus",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = maskableRupiah(-state.summary.totalExpenseIdr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onOpenQuickAdd,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Catat Cepat")
                }
                FilledTonalButton(
                    onClick = onOpenScanPlaceholder,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Struk")
                }
            }
        }

        if (state.draftCount > 0) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDraftQueue)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${state.draftCount} Transaksi di Antrean Draft",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Ketuk untuk konfirmasi agar saldo dompet diperbarui",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onOpenDraftQueue) {
                            Text("Tinjau")
                        }
                    }
                }
            }
        }

        if (state.wallets.isNotEmpty()) {
            item {
                Text("Dompet Aktif", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.wallets, key = { it.id }) { wallet ->
                        Card(modifier = Modifier.width(176.dp)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = wallet.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                                Text(
                                    text = wallet.type.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = maskableRupiah(wallet.balanceIdr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transaksi Terbaru", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onOpenTransactionsTab) {
                    Text("Lihat Semua")
                }
            }
        }

        if (state.recentTransactions.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Belum ada transaksi tercatat", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Ketuk Catat Cepat untuk mencatat pemasukan, pengeluaran, atau transfer pertama Anda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.recentTransactions, key = { it.transaction.id }) { item ->
                TransactionRowItem(
                    item = item,
                    hideBalance = hidden,
                    onDelete = { onDeleteTransaction(item.transaction.id) }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun TransactionRowItem(
    item: TransactionWithDetails,
    hideBalance: Boolean,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tx = item.transaction
    val title = tx.merchantName.ifBlank {
        item.category?.name ?: when (tx.type) {
            TransactionType.TRANSFER -> "Transfer ${item.sourceWallet.name} -> ${item.destinationWallet?.name.orEmpty()}"
            TransactionType.ADJUSTMENT -> "Penyesuaian Saldo"
            else -> tx.type.name
        }
    }
    val signedAmount = when (tx.type) {
        TransactionType.INCOME, TransactionType.DEBT_BORROW, TransactionType.RECEIVABLE_COLLECT -> tx.amountIdr
        TransactionType.EXPENSE, TransactionType.DEBT_REPAY, TransactionType.RECEIVABLE_LEND -> -tx.amountIdr
        TransactionType.TRANSFER -> tx.amountIdr
        TransactionType.ADJUSTMENT -> tx.amountIdr
    }
    val amountText = if (hideBalance) {
        "Rp••••••"
    } else {
        IndonesianFormatters.formatRupiah(
            amountIdr = signedAmount,
            showPlusSign = tx.type == TransactionType.INCOME || tx.type == TransactionType.ADJUSTMENT
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            val subtitleParts = buildList {
                add(IndonesianFormatters.formatDate(tx.occurredAt))
                add(item.sourceWallet.name)
                if (item.splitDetails.isNotEmpty()) {
                    add("${item.splitDetails.size} split")
                } else if (item.category != null) {
                    add(item.category.name)
                }
            }
            Text(
                text = subtitleParts.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium,
                color = when (tx.type) {
                    TransactionType.INCOME -> MaterialTheme.colorScheme.primary
                    TransactionType.EXPENSE -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Hapus transaksi"
                )
            }
        }
    }
}
