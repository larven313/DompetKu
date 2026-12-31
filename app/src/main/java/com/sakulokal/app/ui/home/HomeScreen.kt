package com.sakulokal.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.sakulokal.app.service.FinanceNotificationListenerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalColorFormatter
import com.sakulokal.app.domain.formatter.NominalPolarity
import com.sakulokal.app.domain.model.HomeUiState
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.WalletBrandIconResolver
import com.sakulokal.app.ui.analytics.HomeExpenseChartPreviewCard
import com.sakulokal.app.ui.components.WalletBrandBadge
import com.sakulokal.app.ui.plans.HomeBudgetPreviewCard
import com.sakulokal.app.ui.theme.CategoryIconCatalog
import com.sakulokal.app.ui.theme.NominalNegativeLight
import com.sakulokal.app.ui.theme.NominalPositiveLight
import com.sakulokal.app.ui.theme.nominalColorForPolarity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onToggleHideBalances: () -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenScanReceipt: () -> Unit,
    onOpenDraftQueue: () -> Unit,
    onOpenTransactionsTab: () -> Unit,
    onOpenExpenseAnalytics: () -> Unit,
    onOpenBudgetPlanner: () -> Unit,
    onOpenAiAgent: () -> Unit = {},
    onEditTransaction: (TransactionWithDetails) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onDeleteTransactions: (List<Long>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val refreshScope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    val hidden = state.preferences.hideBalances
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    val visibleRecentIds = remember(state.recentTransactions) {
        state.recentTransactions.map { it.transaction.id }.toSet()
    }
    val activeSelectedIds = selectedIds.intersect(visibleRecentIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    fun maskableRupiah(amount: Long, showPlus: Boolean = false): String =
        if (hidden) "Rp••••••" else IndonesianFormatters.formatRupiah(amount, showPlus)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            refreshScope.launch {
                isRefreshing = true
                if (FinanceNotificationListenerService.isNotificationAccessGranted(context)) {
                    runCatching {
                        FinanceNotificationListenerService.scanActiveNotificationsNow(context)
                    }
                }
                delay(450)
                isRefreshing = false
            }
        },
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .animateContentSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF064E3B)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kekayaan Bersih",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFA7F3D0)
                        )
                        IconButton(onClick = onToggleHideBalances) {
                            Icon(
                                imageVector = if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (hidden) "Tampilkan saldo" else "Sembunyikan saldo",
                                tint = Color.White
                            )
                        }
                    }
                    Text(
                        text = maskableRupiah(state.summary.netWorthIdr),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFECFDF5),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = "Pemasukan Siklus",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF065F46)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = maskableRupiah(state.summary.totalIncomeIdr, showPlus = true),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NominalPositiveLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFFF1F2),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = "Pengeluaran Siklus",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF9F1239)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = maskableRupiah(-state.summary.totalExpenseIdr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NominalNegativeLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Catat Transaksi")
                    }
                    FilledTonalButton(
                        onClick = onOpenScanReceipt,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan Struk")
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAiAgent)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Asisten AI Catat Cepat",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tulis singkat banyak transaksi sekaligus atau tanya saldo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Buka",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Paket Grafik Pengeluaran + Overview Summarize AI (1-5 kalimat + stempel pembaruan)
        item {
            HomeExpenseChartPreviewCard(
                transactions = state.allPostedTransactions,
                categories = state.categories,
                cycleStartMillis = state.summary.cycleStartMillis,
                cycleEndMillis = state.summary.cycleEndMillis,
                hideBalances = hidden,
                aiSummary = state.homeAiSummary,
                onClickOpenFullAnalytics = onOpenExpenseAnalytics
            )
        }

        // Preview Anggaran Gaji di Beranda (kereset otomatis tiap dapat gaji)
        item {
            HomeBudgetPreviewCard(
                budgetSummary = state.budgetSummary,
                hideBalances = hidden,
                onOpenBudget = onOpenBudgetPlanner
            )
        }

        item {
            AnimatedVisibility(visible = state.draftCount > 0) {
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
                        Column(modifier = Modifier.weight(1f)) {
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
                        val visual = WalletBrandIconResolver.resolve(wallet.name, wallet.type, wallet.iconKey)
                        val formattedBalance = NominalColorFormatter.formatSignedNominal(
                            signedAmountIdr = wallet.balanceIdr,
                            showPlusForPositive = false,
                            hideBalance = hidden
                        )
                        val balanceColor = when {
                            wallet.balanceIdr < 0L -> nominalColorForPolarity(NominalPolarity.NEGATIVE)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Card(modifier = Modifier.width(184.dp)) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    WalletBrandBadge(wallet = wallet, size = 34.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = wallet.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = visual.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = formattedBalance.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = balanceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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

        if (isSelectionMode) {
            item(key = "home_bulk_selection_bar") {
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
                        val allSelected = activeSelectedIds.size == visibleRecentIds.size && visibleRecentIds.isNotEmpty()
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else visibleRecentIds
                            }
                        ) {
                            Text(if (allSelected) "Kosongkan" else "Pilih Semua")
                        }
                        Button(
                            onClick = { showBulkDeleteDialog = true },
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
                            text = "Ketuk tombol + di bawah atau Catat Transaksi untuk mencatat pemasukan, pengeluaran, atau transfer pertama Anda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.recentTransactions, key = { it.transaction.id }) { item ->
                val txId = item.transaction.id
                val isSelected = txId in activeSelectedIds
                TransactionRowItem(
                    item = item,
                    hideBalance = hidden,
                    isSelectionMode = isSelectionMode,
                    isSelected = isSelected,
                    onClick = {
                        if (isSelectionMode) {
                            selectedIds = if (isSelected) selectedIds - txId else selectedIds + txId
                        } else {
                            onEditTransaction(item)
                        }
                    },
                    onLongClick = {
                        selectedIds = if (isSelected) selectedIds - txId else selectedIds + txId
                    },
                    onDelete = { onDeleteTransaction(txId) }
                )
                HorizontalDivider()
            }
        }
        }
    }

    if (showBulkDeleteDialog && activeSelectedIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            title = { Text("Hapus ${activeSelectedIds.size} transaksi?") },
            text = {
                Text("Transaksi yang dipilih akan dihapus dan saldo dompet terkait akan disesuaikan otomatis.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = activeSelectedIds.toList()
                        showBulkDeleteDialog = false
                        selectedIds = emptySet()
                        onDeleteTransactions(idsToDelete)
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
                TextButton(onClick = { showBulkDeleteDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRowItem(
    item: TransactionWithDetails,
    hideBalance: Boolean,
    onDelete: () -> Unit,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val tx = item.transaction
    val haptic = LocalHapticFeedback.current
    val displayCategory = item.subCategory ?: item.category
    val iconColor: Color = when {
        displayCategory != null -> CategoryIconCatalog.colorFromHex(displayCategory.colorHex)
        tx.type == TransactionType.TRANSFER -> Color(0xFF0284C7L)
        tx.type == TransactionType.INCOME -> NominalPositiveLight
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rowIcon = when {
        displayCategory != null -> CategoryIconCatalog.iconForKey(displayCategory.iconKey)
        tx.type == TransactionType.TRANSFER -> Icons.Outlined.SwapHoriz
        else -> Icons.Outlined.Tune
    }

    val title = tx.merchantName.ifBlank {
        item.subCategory?.name
            ?: item.category?.name
            ?: when (tx.type) {
                TransactionType.TRANSFER -> "Transfer ${item.sourceWallet.name} -> ${item.destinationWallet?.name.orEmpty()}"
                TransactionType.ADJUSTMENT -> "Penyesuaian Saldo"
                else -> tx.type.name
            }
    }
    val formattedNominal = NominalColorFormatter.formatTransactionNominal(
        type = tx.type,
        amountIdr = tx.amountIdr,
        interestOrFeeIdr = tx.interestOrFeeIdr,
        hideBalance = hideBalance
    )

    val rowModifier = modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(
            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else Color.Transparent
        )
        .then(
            if (onClick != null || onLongClick != null) {
                Modifier.combinedClickable(
                    onClick = { onClick?.invoke() },
                    onLongClick = onLongClick?.let { longAction ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            longAction()
                        }
                    }
                )
            } else {
                Modifier
            }
        )
        .padding(horizontal = if (isSelectionMode) 8.dp else 0.dp, vertical = 10.dp)

    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.14f))
        ) {
            if (displayCategory != null) {
                CategoryIconCatalog.CategoryIconGlyph(
                    iconKey = displayCategory.iconKey,
                    tint = iconColor,
                    modifier = Modifier.size(
                        if (CategoryIconCatalog.isCustomIcon(displayCategory.iconKey)) 34.dp else 20.dp
                    )
                )
            } else {
                Icon(
                    imageVector = rowIcon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitleParts = buildList {
                add(IndonesianFormatters.formatDate(tx.occurredAt))
                if (tx.type == TransactionType.TRANSFER && item.destinationWallet != null) {
                    add("${item.sourceWallet.name} → ${item.destinationWallet.name}")
                    if (tx.interestOrFeeIdr > 0L) {
                        add("Admin ${IndonesianFormatters.formatRupiah(tx.interestOrFeeIdr)}")
                    }
                } else {
                    add(item.sourceWallet.name)
                }
                if (item.splitDetails.isNotEmpty()) {
                    add("${item.splitDetails.size} split")
                } else if (item.category != null) {
                    val catText = if (item.subCategory != null) "${item.category.name} · ${item.subCategory.name}" else item.category.name
                    add(catText)
                }
            }
            Text(
                text = subtitleParts.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tx.note.isNotBlank()) {
                Text(
                    text = tx.note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formattedNominal.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = nominalColorForPolarity(formattedNominal.polarity)
            )
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = null
                )
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Hapus transaksi"
                    )
                }
            }
        }
    }
}
