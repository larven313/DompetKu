package com.sakulokal.app.ui.drawer

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sakulokal.app.data.portability.ExportDateFilter
import com.sakulokal.app.data.portability.PortabilityParsers
import com.sakulokal.app.data.update.ReleaseUpdateInfo
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalColorFormatter
import com.sakulokal.app.domain.formatter.NominalPolarity
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.ui.plans.ExportDateRangeSelector
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.DebtDirection
import com.sakulokal.app.domain.model.DebtItem
import com.sakulokal.app.domain.model.KnownNotificationApps
import com.sakulokal.app.domain.model.NotificationLogItem
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.ProductCatalogItem
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.SavingsGoalItem
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.service.FinanceNotificationListenerService
import com.sakulokal.app.service.NotificationParsePreview
import com.sakulokal.app.service.NotificationRegexEvaluator
import kotlinx.coroutines.launch
import com.sakulokal.app.ui.components.BulkDeleteConfirmDialog
import com.sakulokal.app.ui.components.BulkSelectionActionBar
import com.sakulokal.app.ui.components.CategoryManagementCard
import com.sakulokal.app.ui.components.WalletBrandBadge
import com.sakulokal.app.ui.plans.SettingsUpdateUiState
import com.sakulokal.app.ui.plans.UpdatePhase
import com.sakulokal.app.ui.theme.RupiahVisualTransformation
import com.sakulokal.app.ui.theme.nominalColorForPolarity
import java.io.File
import java.util.UUID
import com.sakulokal.app.ui.components.DompetKuPullToRefreshBox
import kotlin.math.roundToInt

// 1. Kelola Kategori & Subkategori
@Composable
fun DrawerCategoriesScreen(
    categories: List<Category>,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteCategories: (List<Long>) -> Unit = { ids ->
        ids.forEach { id ->
            val name = categories.firstOrNull { it.id == id }?.name ?: ""
            onDeleteCategory(id, name)
        }
    }
) {
    DompetKuPullToRefreshBox(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CategoryManagementCard(
                    categories = categories,
                    onSaveCategory = onSaveCategory,
                    onDeleteCategory = onDeleteCategory,
                    onDeleteCategories = onDeleteCategories
                )
            }
        }
    }
}

// 2. Tagihan Berulang & Target Tabungan
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerRecurringAndGoalsScreen(
    recurringRules: List<RecurringRule>,
    savingsGoals: List<SavingsGoalItem>,
    wallets: List<Wallet>,
    hideBalances: Boolean,
    onOpenNewTransaction: () -> Unit,
    onToggleRuleActive: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onRunDueNow: () -> Unit,
    onSaveGoal: (SavingsGoalItem) -> Unit,
    onContributeGoal: (Long, Long, Long) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteRules: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteRule) },
    onDeleteGoals: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteGoal) }
) {
    val haptic = LocalHapticFeedback.current
    var activeTab by remember { mutableIntStateOf(1) }
    var editingGoal by remember { mutableStateOf<SavingsGoalItem?>(null) }
    var showGoalEditor by remember { mutableStateOf(false) }
    var contributingGoal by remember { mutableStateOf<SavingsGoalItem?>(null) }
    val walletMap = remember(wallets) { wallets.associateBy { it.id } }

    var selectedGoalIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteGoalsConfirm by remember { mutableStateOf(false) }
    var selectedRuleIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteRulesConfirm by remember { mutableStateOf(false) }

    val visibleGoalIds = remember(savingsGoals) { savingsGoals.map { it.id }.toSet() }
    val activeSelectedGoalIds = selectedGoalIds.intersect(visibleGoalIds)
    val isGoalSelectionMode = activeTab == 0 && activeSelectedGoalIds.isNotEmpty()

    val visibleRuleIds = remember(recurringRules) { recurringRules.map { it.id }.toSet() }
    val activeSelectedRuleIds = selectedRuleIds.intersect(visibleRuleIds)
    val isRuleSelectionMode = activeTab == 1 && activeSelectedRuleIds.isNotEmpty()

    BackHandler(enabled = isGoalSelectionMode || isRuleSelectionMode) {
        if (activeTab == 0) selectedGoalIds = emptySet()
        else selectedRuleIds = emptySet()
    }

    fun mask(amount: Long, showPlus: Boolean = false): String =
        if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(amount, showPlus)

    DompetKuPullToRefreshBox(modifier = modifier) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Tagihan Berulang (${recurringRules.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Target Tabungan (${savingsGoals.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (activeTab == 0) {
            if (isGoalSelectionMode) {
                item(key = "goal_selection_bar") {
                    BulkSelectionActionBar(
                        selectedCount = activeSelectedGoalIds.size,
                        totalCount = visibleGoalIds.size,
                        onClearSelection = { selectedGoalIds = emptySet() },
                        onToggleSelectAll = {
                            val allSelected = activeSelectedGoalIds.size == visibleGoalIds.size
                            selectedGoalIds = if (allSelected) emptySet() else visibleGoalIds
                        },
                        onDeleteSelected = { showBulkDeleteGoalsConfirm = true }
                    )
                }
            } else {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Target Tabungan & Dana Impian", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Tetapkan target dana darurat, liburan, atau pembelian barang dan setor langsung dari dompet aktif.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    editingGoal = null
                                    showGoalEditor = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tambah Target Tabungan")
                            }
                        }
                    }
                }
            }

            if (savingsGoals.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Belum ada target tabungan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Buat target tabungan pertama Anda untuk melacak progres secara offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(savingsGoals, key = { "goal_${it.id}" }) { goal ->
                    val ratio = if (goal.targetAmountIdr > 0L) {
                        (goal.currentAmountIdr.toFloat() / goal.targetAmountIdr.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val pct = (ratio * 100f).roundToInt()
                    val positiveColor = nominalColorForPolarity(NominalPolarity.POSITIVE)
                    val isSelected = goal.id in activeSelectedGoalIds
                    val toggleGoal = {
                        selectedGoalIds = if (goal.id in selectedGoalIds) {
                            selectedGoalIds - goal.id
                        } else {
                            selectedGoalIds + goal.id
                        }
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
                                    if (isGoalSelectionMode) toggleGoal()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleGoal()
                                }
                            )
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val linkedName = goal.linkedWalletId?.let { walletMap[it]?.name } ?: "Dompet umum"
                                    Text(
                                        text = "Target: ${IndonesianFormatters.formatDate(goal.targetDateMillis)} · $linkedName",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (goal.isCompleted) positiveColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = if (goal.isCompleted) "Tercapai" else "$pct%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (goal.isCompleted) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (isGoalSelectionMode) {
                                        Checkbox(checked = isSelected, onCheckedChange = null)
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { ratio },
                                color = if (goal.isCompleted) positiveColor else MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Terkumpul: ${mask(goal.currentAmountIdr, showPlus = goal.currentAmountIdr > 0L)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (goal.currentAmountIdr > 0L) positiveColor else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Target: ${mask(goal.targetAmountIdr)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!isGoalSelectionMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { contributingGoal = goal },
                                        enabled = wallets.isNotEmpty()
                                    ) {
                                        Text("+ Setor Dana")
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingGoal = goal
                                            showGoalEditor = true
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Ubah target")
                                        }
                                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus target")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (isRuleSelectionMode) {
                item(key = "drawer_rule_selection_bar") {
                    BulkSelectionActionBar(
                        selectedCount = activeSelectedRuleIds.size,
                        totalCount = visibleRuleIds.size,
                        onClearSelection = { selectedRuleIds = emptySet() },
                        onToggleSelectAll = {
                            val allSelected = activeSelectedRuleIds.size == visibleRuleIds.size
                            selectedRuleIds = if (allSelected) emptySet() else visibleRuleIds
                        },
                        onDeleteSelected = { showBulkDeleteRulesConfirm = true }
                    )
                }
            } else {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Jadwal Tagihan & Transaksi Berulang", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Gaji bulanan, tagihan listrik, sewa, atau langganan diproses otomatis sesuai jadwal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(onClick = onOpenNewTransaction, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Buat Jadwal")
                                }
                                OutlinedButton(onClick = onRunDueNow, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Proses Jatuh Tempo")
                                }
                            }
                        }
                    }
                }
            }

            if (recurringRules.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Belum ada jadwal transaksi berulang", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            } else {
                items(recurringRules, key = { "rec_${it.id}" }) { rule ->
                    val formatted = NominalColorFormatter.formatTransactionNominal(
                        type = rule.type,
                        amountIdr = rule.amountIdr,
                        interestOrFeeIdr = rule.interestOrFeeIdr,
                        hideBalance = hideBalances
                    )
                    val freqText = when (rule.frequency) {
                        RecurrenceFrequency.DAILY -> "Per Hari"
                        RecurrenceFrequency.WEEKLY -> "Per Minggu"
                        RecurrenceFrequency.MONTHLY -> "Per Bulan"
                        RecurrenceFrequency.YEARLY -> "Per Tahun"
                        RecurrenceFrequency.CUSTOM -> {
                            val unitLabel = when (rule.customIntervalUnit) {
                                CustomIntervalUnit.DAYS -> "Hari"
                                CustomIntervalUnit.WEEKS -> "Minggu"
                                CustomIntervalUnit.MONTHS -> "Bulan"
                                CustomIntervalUnit.YEARS -> "Tahun"
                            }
                            "Setiap ${rule.customIntervalValue} $unitLabel"
                        }
                    }
                    val isSelected = rule.id in activeSelectedRuleIds
                    val toggleRule = {
                        selectedRuleIds = if (rule.id in selectedRuleIds) {
                            selectedRuleIds - rule.id
                        } else {
                            selectedRuleIds + rule.id
                        }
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
                                    if (isRuleSelectionMode) toggleRule()
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleRule()
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val isAutoSalary = rule.note.contains("[AUTO_GAJI]") || rule.title.equals("Gaji Bulanan", ignoreCase = true)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(rule.title, style = MaterialTheme.typography.titleMedium)
                                    if (isAutoSalary) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "Otomatis Gajian",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "$freqText · ${walletMap[rule.walletId]?.name ?: "Dompet"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Berikutnya: ${IndonesianFormatters.formatDate(rule.nextDueAt)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (rule.amountIdr <= 0L) {
                                    Text(
                                        text = "Nominal belum diatur (isi di Menu Rencana / Anggaran)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = formatted.text,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = nominalColorForPolarity(formatted.polarity)
                                    )
                                }
                            }
                            if (isRuleSelectionMode) {
                                Checkbox(checked = isSelected, onCheckedChange = null)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = rule.isActive,
                                        onCheckedChange = { onToggleRuleActive(rule.id, it) }
                                    )
                                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus jadwal")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showGoalEditor) {
        SavingsGoalEditorDialog(
            initialGoal = editingGoal,
            wallets = wallets,
            onDismiss = { showGoalEditor = false },
            onSave = {
                onSaveGoal(it)
                showGoalEditor = false
            }
        )
    }

    contributingGoal?.let { goal ->
        ContributeGoalDialog(
            goal = goal,
            wallets = wallets,
            onDismiss = { contributingGoal = null },
            onContribute = { amountIdr, walletId ->
                onContributeGoal(goal.id, amountIdr, walletId)
                contributingGoal = null
            }
        )
    }

    if (showBulkDeleteGoalsConfirm && activeSelectedGoalIds.isNotEmpty()) {
        val count = activeSelectedGoalIds.size
        BulkDeleteConfirmDialog(
            title = "Hapus $count Target Tabungan?",
            message = "Target tabungan yang dipilih akan dihapus. Saldo dompet dan transaksi lama Anda tidak ikut berubah.",
            onDismiss = { showBulkDeleteGoalsConfirm = false },
            onConfirm = {
                onDeleteGoals(activeSelectedGoalIds.toList())
                selectedGoalIds = emptySet()
                showBulkDeleteGoalsConfirm = false
            }
        )
    }

    if (showBulkDeleteRulesConfirm && activeSelectedRuleIds.isNotEmpty()) {
        val count = activeSelectedRuleIds.size
        BulkDeleteConfirmDialog(
            title = "Hapus $count Jadwal Berulang?",
            message = "Jadwal transaksi berulang yang dipilih akan dihapus permanen.",
            onDismiss = { showBulkDeleteRulesConfirm = false },
            onConfirm = {
                onDeleteRules(activeSelectedRuleIds.toList())
                selectedRuleIds = emptySet()
                showBulkDeleteRulesConfirm = false
            }
        )
    }
}

@Composable
private fun SavingsGoalEditorDialog(
    initialGoal: SavingsGoalItem?,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onSave: (SavingsGoalItem) -> Unit
) {
    var name by remember { mutableStateOf(initialGoal?.name.orEmpty()) }
    var targetAmountText by remember { mutableStateOf(initialGoal?.targetAmountIdr?.toString().orEmpty()) }
    var daysUntilTarget by remember { mutableStateOf("90") }
    var selectedWalletId by remember { mutableStateOf(initialGoal?.linkedWalletId ?: wallets.firstOrNull()?.id) }
    var showWalletMenu by remember { mutableStateOf(false) }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialGoal == null) "Target Tabungan Baru" else "Ubah Target Tabungan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Target (mis. Dana Darurat)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetAmountText,
                    onValueChange = { targetAmountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Target") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialGoal == null) {
                    OutlinedTextField(
                        value = daysUntilTarget,
                        onValueChange = { daysUntilTarget = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Estimasi Durasi (Hari)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (wallets.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { showWalletMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val w = wallets.firstOrNull { it.id == selectedWalletId }
                            Text(w?.name ?: "Pilih Dompet Tujuan", modifier = Modifier.weight(1f))
                        }
                        DropdownMenu(
                            expanded = showWalletMenu,
                            onDismissRequest = { showWalletMenu = false }
                        ) {
                            wallets.forEach { wallet ->
                                DropdownMenuItem(
                                    text = { Text(wallet.name) },
                                    leadingIcon = { WalletBrandBadge(wallet = wallet, size = 24.dp) },
                                    onClick = {
                                        selectedWalletId = wallet.id
                                        showWalletMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val targetAmount = targetAmountText.toLongOrNull() ?: 0L
            Button(
                enabled = name.isNotBlank() && targetAmount > 0L,
                onClick = {
                    val targetDate = initialGoal?.targetDateMillis
                        ?: (System.currentTimeMillis() + (daysUntilTarget.toLongOrNull() ?: 90L) * 86_400_000L)
                    onSave(
                        SavingsGoalItem(
                            id = initialGoal?.id ?: 0L,
                            name = name.trim(),
                            targetAmountIdr = targetAmount,
                            currentAmountIdr = initialGoal?.currentAmountIdr ?: 0L,
                            targetDateMillis = targetDate,
                            linkedWalletId = selectedWalletId,
                            isCompleted = (initialGoal?.currentAmountIdr ?: 0L) >= targetAmount
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoalItem,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onContribute: (Long, Long) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf(goal.linkedWalletId ?: wallets.first().id) }
    var showMenu by remember { mutableStateOf(false) }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Setor ke ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal Setoran") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(onClick = { showMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(wallets.firstOrNull { it.id == selectedWalletId }?.name ?: "Dompet Sumber")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        wallets.forEach { w ->
                            DropdownMenuItem(
                                text = { Text(w.name) },
                                leadingIcon = { WalletBrandBadge(wallet = w, size = 24.dp) },
                                onClick = {
                                    selectedWalletId = w.id
                                    showMenu = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val amount = amountText.toLongOrNull() ?: 0L
            Button(
                enabled = amount > 0L,
                onClick = { onContribute(amount, selectedWalletId) }
            ) { Text("Setor") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

// 3. Buku Utang & Piutang
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerDebtsScreen(
    debts: List<DebtItem>,
    wallets: List<Wallet>,
    hideBalances: Boolean,
    onCreateDebt: (DebtDirection, String, Long, Long, Long?, String) -> Unit,
    onRecordPayment: (Long, Long, Long, Long) -> Unit,
    onDeleteDebt: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteDebts: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteDebt) }
) {
    val haptic = LocalHapticFeedback.current
    var activeDirection by remember { mutableStateOf(DebtDirection.PAYABLE) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var payingDebt by remember { mutableStateOf<DebtItem?>(null) }
    var selectedDebtIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val filteredDebts = remember(debts, activeDirection) {
        debts.filter { it.direction == activeDirection }
    }
    val visibleDebtIds = remember(filteredDebts) { filteredDebts.map { it.id }.toSet() }
    val activeSelectedIds = selectedDebtIds.intersect(visibleDebtIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedDebtIds = emptySet()
    }

    val positiveColor = nominalColorForPolarity(NominalPolarity.POSITIVE)
    val negativeColor = nominalColorForPolarity(NominalPolarity.NEGATIVE)

    DompetKuPullToRefreshBox(modifier = modifier) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeDirection == DebtDirection.PAYABLE,
                    onClick = { activeDirection = DebtDirection.PAYABLE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) { Text("Utang Saya") }
                SegmentedButton(
                    selected = activeDirection == DebtDirection.RECEIVABLE,
                    onClick = { activeDirection = DebtDirection.RECEIVABLE },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) { Text("Piutang Teman") }
            }
        }

        if (isSelectionMode) {
            item(key = "debt_selection_bar") {
                BulkSelectionActionBar(
                    selectedCount = activeSelectedIds.size,
                    totalCount = visibleDebtIds.size,
                    onClearSelection = { selectedDebtIds = emptySet() },
                    onToggleSelectAll = {
                        val allSelected = activeSelectedIds.size == visibleDebtIds.size
                        selectedDebtIds = if (allSelected) emptySet() else visibleDebtIds
                    },
                    onDeleteSelected = { showBulkDeleteConfirm = true }
                )
            }
        } else {
            item {
                val totalRemaining = filteredDebts.filter { !it.isSettled }.sumOf { it.remainingPrincipalIdr }
                val polarity = if (activeDirection == DebtDirection.RECEIVABLE) NominalPolarity.POSITIVE else NominalPolarity.NEGATIVE
                val formattedTotal = NominalColorFormatter.formatSignedNominal(
                    signedAmountIdr = if (polarity == NominalPolarity.NEGATIVE) -totalRemaining else totalRemaining,
                    showPlusForPositive = polarity == NominalPolarity.POSITIVE,
                    hideBalance = hideBalances
                )
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (activeDirection == DebtDirection.PAYABLE) "Total Sisa Utang" else "Total Sisa Piutang",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formattedTotal.text,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = nominalColorForPolarity(formattedTotal.polarity)
                        )
                        Button(
                            onClick = { showCreateDialog = true },
                            enabled = wallets.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (activeDirection == DebtDirection.PAYABLE) "Catat Utang Baru" else "Catat Piutang Baru")
                        }
                    }
                }
            }
        }

        if (filteredDebts.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = if (activeDirection == DebtDirection.PAYABLE) "Tidak ada catatan utang" else "Tidak ada catatan piutang",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        } else {
            items(filteredDebts, key = { "debt_${it.id}" }) { debt ->
                val isReceivable = debt.direction == DebtDirection.RECEIVABLE
                val nominal = NominalColorFormatter.formatSignedNominal(
                    signedAmountIdr = if (isReceivable) debt.remainingPrincipalIdr else -debt.remainingPrincipalIdr,
                    showPlusForPositive = isReceivable,
                    hideBalance = hideBalances
                )
                val isSelected = debt.id in activeSelectedIds
                val toggleDebt = {
                    selectedDebtIds = if (debt.id in selectedDebtIds) {
                        selectedDebtIds - debt.id
                    } else {
                        selectedDebtIds + debt.id
                    }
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
                                if (isSelectionMode) toggleDebt()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                toggleDebt()
                            }
                        )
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(debt.counterpartyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = debt.note.ifBlank { "Dicatat ${IndonesianFormatters.formatDate(debt.createdAt)}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (debt.isSettled) "Lunas" else nominal.text,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (debt.isSettled) positiveColor else nominalColorForPolarity(nominal.polarity)
                                )
                                if (isSelectionMode) {
                                    Checkbox(checked = isSelected, onCheckedChange = null)
                                }
                            }
                        }
                        if (!isSelectionMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!debt.isSettled) {
                                    OutlinedButton(onClick = { payingDebt = debt }) {
                                        Text(if (isReceivable) "Terima Pelunasan" else "Bayar Cicilan")
                                    }
                                } else {
                                    Text("Sudah Lunas", style = MaterialTheme.typography.labelMedium, color = positiveColor)
                                }
                                IconButton(onClick = { onDeleteDebt(debt.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus catatan", tint = negativeColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showCreateDialog && wallets.isNotEmpty()) {
        CreateDebtDialog(
            direction = activeDirection,
            wallets = wallets,
            onDismiss = { showCreateDialog = false },
            onSave = { name, amount, walletId, note ->
                onCreateDebt(activeDirection, name, amount, walletId, null, note)
                showCreateDialog = false
            }
        )
    }

    payingDebt?.let { debt ->
        PayDebtDialog(
            debt = debt,
            wallets = wallets,
            onDismiss = { payingDebt = null },
            onPay = { principal, fee, walletId ->
                onRecordPayment(debt.id, principal, fee, walletId)
                payingDebt = null
            }
        )
    }

    if (showBulkDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        val count = activeSelectedIds.size
        val kindLabel = if (activeDirection == DebtDirection.PAYABLE) "Utang" else "Piutang"
        BulkDeleteConfirmDialog(
            title = "Hapus $count Catatan $kindLabel?",
            message = "Catatan ${kindLabel.lowercase()} yang dipilih akan dihapus. Mutasi transaksi di riwayat tetap aman.",
            onDismiss = { showBulkDeleteConfirm = false },
            onConfirm = {
                onDeleteDebts(activeSelectedIds.toList())
                selectedDebtIds = emptySet()
                showBulkDeleteConfirm = false
            }
        )
    }
}

@Composable
private fun CreateDebtDialog(
    direction: DebtDirection,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, String) -> Unit
) {
    var counterparty by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf(wallets.first().id) }
    var showMenu by remember { mutableStateOf(false) }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (direction == DebtDirection.PAYABLE) "Catat Utang Baru" else "Catat Piutang Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = { Text("Nama Pihak / Teman / Lembaga") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Pokok Pinjaman") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(onClick = { showMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(wallets.firstOrNull { it.id == selectedWalletId }?.name ?: "Pilih Dompet")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        wallets.forEach { w ->
                            DropdownMenuItem(
                                text = { Text(w.name) },
                                leadingIcon = { WalletBrandBadge(wallet = w, size = 24.dp) },
                                onClick = {
                                    selectedWalletId = w.id
                                    showMenu = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Keterangan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = amountText.toLongOrNull() ?: 0L
            Button(
                enabled = counterparty.isNotBlank() && amt > 0L,
                onClick = { onSave(counterparty.trim(), amt, selectedWalletId, note.trim()) }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun PayDebtDialog(
    debt: DebtItem,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onPay: (Long, Long, Long) -> Unit
) {
    var principalText by remember { mutableStateOf(debt.remainingPrincipalIdr.toString()) }
    var feeText by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf(debt.walletId.takeIf { id -> wallets.any { it.id == id } } ?: wallets.first().id) }
    var showMenu by remember { mutableStateOf(false) }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (debt.direction == DebtDirection.RECEIVABLE) "Terima Pelunasan dari ${debt.counterpartyName}"
                else "Bayar Utang ke ${debt.counterpartyName}"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Pokok Dibayar") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Bunga / Biaya Admin (Opsional)") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(onClick = { showMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(wallets.firstOrNull { it.id == selectedWalletId }?.name ?: "Pilih Dompet")
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        wallets.forEach { w ->
                            DropdownMenuItem(
                                text = { Text(w.name) },
                                leadingIcon = { WalletBrandBadge(wallet = w, size = 24.dp) },
                                onClick = {
                                    selectedWalletId = w.id
                                    showMenu = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val principal = principalText.toLongOrNull() ?: 0L
            val fee = feeText.toLongOrNull() ?: 0L
            Button(
                enabled = principal > 0L,
                onClick = { onPay(principal, fee, selectedWalletId) }
            ) { Text("Catat") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

// 4. Katalog Barcode Produk
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerProductCatalogScreen(
    items: List<ProductCatalogItem>,
    onSaveItem: (ProductCatalogItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onDeleteItems: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteItem) },
    trainingProfiles: List<ReceiptTrainingProfile> = emptyList(),
    onSaveTrainingProfile: (ReceiptTrainingProfile) -> Unit = {},
    onDeleteTrainingProfiles: (List<Long>) -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<ProductCatalogItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var selectedProductIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val filtered = remember(items, query) {
        if (query.isBlank()) items else items.filter {
            it.productName.contains(query, ignoreCase = true) ||
                it.barcode.contains(query, ignoreCase = true) ||
                (it.merchantHint?.contains(query, ignoreCase = true) == true)
        }
    }
    val visibleProductIds = remember(filtered) { filtered.map { it.id }.toSet() }
    val activeSelectedIds = selectedProductIds.intersect(visibleProductIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedProductIds = emptySet()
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
            item(key = "catalog_selection_bar") {
                BulkSelectionActionBar(
                    selectedCount = activeSelectedIds.size,
                    totalCount = visibleProductIds.size,
                    onClearSelection = { selectedProductIds = emptySet() },
                    onToggleSelectAll = {
                        val allSelected = activeSelectedIds.size == visibleProductIds.size
                        selectedProductIds = if (allSelected) emptySet() else visibleProductIds
                    },
                    onDeleteSelected = { showBulkDeleteConfirm = true }
                )
            }
        } else {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Katalog Barcode Produk Offline", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Cari nama produk atau kode barcode...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                editingItem = null
                                showEditor = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Produk ke Katalog")
                        }
                    }
                }
            }

            item(key = "receipt_training_card") {
                ReceiptTrainingSectionCard(
                    profiles = trainingProfiles,
                    onSaveProfile = onSaveTrainingProfile,
                    onDeleteProfiles = onDeleteTrainingProfiles
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Katalog masih kosong", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Produk hasil scan struk/barcode atau entri manual tersimpan di sini agar harga otomatis terisi lain kali.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { "cat_prod_${it.id}" }) { prod ->
                val isSelected = prod.id in activeSelectedIds
                val toggleProduct = {
                    selectedProductIds = if (prod.id in selectedProductIds) {
                        selectedProductIds - prod.id
                    } else {
                        selectedProductIds + prod.id
                    }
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
                                if (isSelectionMode) toggleProduct()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                toggleProduct()
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.productName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Barcode: ${prod.barcode} · Satuan: ${prod.unitLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = IndonesianFormatters.formatRupiah(prod.lastPriceIdr),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (isSelectionMode) {
                            Checkbox(checked = isSelected, onCheckedChange = null)
                        } else {
                            Row {
                                IconButton(onClick = {
                                    editingItem = prod
                                    showEditor = true
                                }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Ubah produk")
                                }
                                IconButton(onClick = { onDeleteItem(prod.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus produk")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showEditor) {
        ProductCatalogEditorDialog(
            initialItem = editingItem,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveItem(it)
                showEditor = false
            }
        )
    }

    if (showBulkDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        val count = activeSelectedIds.size
        BulkDeleteConfirmDialog(
            title = "Hapus $count Produk Katalog?",
            message = "Produk yang dipilih akan dihapus dari katalog barcode offline.",
            onDismiss = { showBulkDeleteConfirm = false },
            onConfirm = {
                onDeleteItems(activeSelectedIds.toList())
                selectedProductIds = emptySet()
                showBulkDeleteConfirm = false
            }
        )
    }
}

@Composable
private fun ProductCatalogEditorDialog(
    initialItem: ProductCatalogItem?,
    onDismiss: () -> Unit,
    onSave: (ProductCatalogItem) -> Unit
) {
    var barcode by remember { mutableStateOf(initialItem?.barcode.orEmpty()) }
    var name by remember { mutableStateOf(initialItem?.productName.orEmpty()) }
    var priceText by remember { mutableStateOf(initialItem?.lastPriceIdr?.toString().orEmpty()) }
    var unit by remember { mutableStateOf(initialItem?.unitLabel ?: "pcs") }
    var merchant by remember { mutableStateOf(initialItem?.merchantHint.orEmpty()) }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "Tambah Produk Katalog" else "Ubah Produk") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Kode Barcode") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Produk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Harga Terakhir") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Satuan (pcs/kg/liter)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("Toko Terakhir (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val price = priceText.toLongOrNull() ?: 0L
            Button(
                enabled = barcode.isNotBlank() && name.isNotBlank() && price > 0L,
                onClick = {
                    onSave(
                        ProductCatalogItem(
                            id = initialItem?.id ?: 0L,
                            barcode = barcode.trim(),
                            productName = name.trim(),
                            lastPriceIdr = price,
                            unitLabel = unit.trim().ifBlank { "pcs" },
                            merchantHint = merchant.trim().ifBlank { null },
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

// 5. Otomatisasi & Parser Notifikasi
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DrawerNotificationAutomationScreen(
    rules: List<NotificationRuleItem>,
    onSaveRule: (NotificationRuleItem) -> Unit,
    onDeleteRule: (Long) -> Unit,
    modifier: Modifier = Modifier,
    logs: List<NotificationLogItem> = emptyList(),
    wallets: List<Wallet> = emptyList(),
    onClearLogs: () -> Unit = {},
    onDeleteRules: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteRule) }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var listenerEnabled by remember(context) {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        )
    }
    var serviceConnected by remember {
        mutableStateOf(FinanceNotificationListenerService.isServiceConnected())
    }
    var isScanning by remember { mutableStateOf(false) }
    var lastScanMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = NotificationManagerCompat
                    .getEnabledListenerPackages(context)
                    .contains(context.packageName)
                serviceConnected = FinanceNotificationListenerService.isServiceConnected()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var testTitle by remember { mutableStateOf("BYOND by BSI") }
    var testBody by remember {
        mutableStateOf(
            "Transaksi Pembayaran QRIS MPM Kamu Berhasil\nNominal Transaksi\nRp 105.000,00\nTanggal\n17 Des 2026"
        )
    }
    var testResult by remember { mutableStateOf<NotificationParsePreview?>(null) }
    var hasTested by remember { mutableStateOf(false) }

    var editingRule by remember { mutableStateOf<NotificationRuleItem?>(null) }
    var showRuleEditor by remember { mutableStateOf(false) }
    var selectedRuleIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val visibleRuleIds = remember(rules) { rules.map { it.id }.toSet() }
    val activeSelectedIds = selectedRuleIds.intersect(visibleRuleIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedRuleIds = emptySet()
    }

    DompetKuPullToRefreshBox(
        modifier = modifier,
        onRefresh = {
            if (!isScanning) {
                isScanning = true
                val summary = FinanceNotificationListenerService.scanActiveNotificationsNow(context)
                listenerEnabled = summary.permissionGranted
                serviceConnected = summary.serviceConnected
                lastScanMessage = summary.message
                isScanning = false
            }
        }
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isSelectionMode) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Pendengar Notifikasi m-Banking, E-Wallet & Email",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (listenerEnabled) {
                                    nominalColorForPolarity(NominalPolarity.POSITIVE).copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (listenerEnabled) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = if (listenerEnabled) {
                                            nominalColorForPolarity(NominalPolarity.POSITIVE)
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = when {
                                            !listenerEnabled -> "BELUM AKTIF"
                                            serviceConnected -> "AKTIF"
                                            else -> "TERPUTUS"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (listenerEnabled && serviceConnected) {
                                            nominalColorForPolarity(NominalPolarity.POSITIVE)
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                            }
                        }

                        Text(
                            text = when {
                                !listenerEnabled ->
                                    "Akses Notifikasi (Notification Access) belum aktif. Mengaktifkan 'Tampilkan notifikasi' di Info Aplikasi saja TIDAK cukup — Anda harus mengaktifkan izin 'Akses Notifikasi' untuk DompetKu."
                                !serviceConnected ->
                                    "Izin sudah aktif, namun sistem sedang menidurkan layanan pendengar. Tarik layar ke bawah lalu lepas untuk menghubungkan ulang dan memeriksa notifikasi aktif."
                                else ->
                                    "Akses Notifikasi perangkat sudah AKTIF. Notifikasi transaksi otomatis diproses ke Antrean Draft. Tarik layar ke bawah lalu lepas untuk memindai ulang notifikasi aktif."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isScanning) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Memindai notifikasi aktif...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (!lastScanMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = lastScanMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Panduan HP Xiaomi/HyperOS & Android 13–15:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "1. Tap 'Buka Akses Notifikasi' lalu aktifkan DompetKu.\n" +
                                        "2. Jika tombol DompetKu terkunci/abu-abu: tap 'Buka Info Aplikasi' -> menu ⋮ kanan atas -> pilih 'Izinkan setelan terbatas', lalu ulangi langkah 1.\n" +
                                        "3. Di Info Aplikasi Xiaomi, aktifkan 'Mulai otomatis' dan pilih Baterai 'Tanpa pembatasan' agar pendengar tidak dimatikan sistem.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (listenerEnabled) "Akses Notifikasi" else "Aktifkan Akses Notif")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null)
                                        )
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Info Aplikasi")
                            }
                        }
                    }
                }
            }

            // Penguji Regex Langsung
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Uji Pola Regex Notifikasi", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = testTitle == "BYOND by BSI",
                                onClick = {
                                    testTitle = "BYOND by BSI"
                                    testBody = "Transaksi Pembayaran QRIS MPM Kamu Berhasil\nNominal Transaksi\nRp 105.000,00\nTanggal\n17 Des 2026"
                                    hasTested = false
                                },
                                label = { Text("Contoh BYOND BSI") }
                            )
                            FilterChip(
                                selected = testTitle == "ShopeePay",
                                onClick = {
                                    testTitle = "ShopeePay"
                                    testBody = "Pembayaran ShopeePay Rp 42.500 di Alfamart berhasil."
                                    hasTested = false
                                },
                                label = { Text("Contoh ShopeePay") }
                            )
                            FilterChip(
                                selected = testTitle == "BCA Mobile",
                                onClick = {
                                    testTitle = "BCA Mobile"
                                    testBody = "Pembayaran QRIS berhasil sebesar Rp 45.000 di Kopi Kenangan"
                                    hasTested = false
                                },
                                label = { Text("Contoh BCA") }
                            )
                        }
                        OutlinedTextField(
                            value = testTitle,
                            onValueChange = { testTitle = it },
                            label = { Text("Judul Notifikasi Uji") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = testBody,
                            onValueChange = { testBody = it },
                            label = { Text("Isi Teks Notifikasi Uji") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                hasTested = true
                                testResult = rules
                                    .filter { it.isEnabled }
                                    .firstNotNullOfOrNull { NotificationRegexEvaluator.evaluate(it, testTitle, testBody) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Uji Pencocokan Regex")
                        }
                        if (hasTested) {
                            val preview = testResult
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    if (preview != null) {
                                        Text(
                                            text = "Cocok: ${preview.matchedRuleName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = nominalColorForPolarity(NominalPolarity.POSITIVE),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Nominal: ${IndonesianFormatters.formatRupiah(preview.amountIdr)} · ${if (preview.direction == TransactionType.INCOME) "Pemasukan" else "Pengeluaran"} · ${preview.merchant}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    } else {
                                        Text(
                                            text = "Tidak ada aturan aktif yang cocok dengan contoh notifikasi tersebut.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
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
                Text("Allowlist Aplikasi & Aturan Regex", style = MaterialTheme.typography.titleMedium)
                if (!isSelectionMode) {
                    TextButton(onClick = {
                        editingRule = null
                        showRuleEditor = true
                    }) {
                        Text("+ Tambah Aturan")
                    }
                }
            }
        }

        if (isSelectionMode) {
            item(key = "nrule_selection_bar") {
                BulkSelectionActionBar(
                    selectedCount = activeSelectedIds.size,
                    totalCount = visibleRuleIds.size,
                    onClearSelection = { selectedRuleIds = emptySet() },
                    onToggleSelectAll = {
                        val allSelected = activeSelectedIds.size == visibleRuleIds.size
                        selectedRuleIds = if (allSelected) emptySet() else visibleRuleIds
                    },
                    onDeleteSelected = { showBulkDeleteConfirm = true }
                )
            }
        }

        items(rules, key = { "nrule_${it.id}" }) { rule ->
            val isSelected = rule.id in activeSelectedIds
            val linkedWalletName = wallets.firstOrNull { it.id == rule.defaultWalletId }?.name
            val toggleRule = {
                selectedRuleIds = if (rule.id in selectedRuleIds) {
                    selectedRuleIds - rule.id
                } else {
                    selectedRuleIds + rule.id
                }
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
                            if (isSelectionMode) toggleRule()
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            toggleRule()
                        }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.ruleName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${rule.appDisplayName} (${rule.packageName})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelectionMode) {
                            Checkbox(checked = isSelected, onCheckedChange = null)
                        } else {
                            Switch(
                                checked = rule.isEnabled,
                                onCheckedChange = { enabled -> onSaveRule(rule.copy(isEnabled = enabled)) }
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(if (rule.direction == TransactionType.INCOME) "Pemasukan" else "Pengeluaran")
                            append(" · ")
                            append(if (rule.mode == NotificationMode.DRAFT_QUEUE) "Antrean Draft" else "Catat Otomatis")
                            append(" · Dompet: ")
                            append(linkedWalletName ?: "Deteksi Otomatis")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isSelectionMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(onClick = {
                                editingRule = rule
                                showRuleEditor = true
                            }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Ubah aturan")
                            }
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus aturan")
                            }
                        }
                    }
                }
            }
        }

        if (!isSelectionMode) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Riwayat Deteksi Notifikasi", style = MaterialTheme.typography.titleMedium)
                    }
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Text("Kosongkan")
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Belum ada notifikasi bank/e-wallet/email yang tercatat listener. Pastikan 'Akses Notifikasi' aktif lalu lakukan transaksi uji atau kirim notifikasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(logs, key = { "nlog_${it.id}" }) { log ->
                    val statusLabel = when (log.status) {
                        "AUTO_RECORDED" -> "Tercatat Otomatis"
                        "DRAFT_CREATED" -> "Masuk Antrean Draft"
                        "SKIPPED_PROMO" -> "Dilewati (Promo)"
                        else -> "Tidak Cocok Aturan"
                    }
                    val statusColor = when (log.status) {
                        "AUTO_RECORDED", "DRAFT_CREATED" -> nominalColorForPolarity(NominalPolarity.POSITIVE)
                        "SKIPPED_PROMO" -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.error
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                                Text(
                                    text = IndonesianFormatters.formatDateTime(log.receivedAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${log.title.ifBlank { "(Tanpa Judul)" }} · ${log.packageName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = log.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (log.parsedAmountIdr != null) {
                                Text(
                                    text = "Terbaca: ${IndonesianFormatters.formatRupiah(log.parsedAmountIdr)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (log.status == "SKIPPED_NO_MATCH") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        editingRule = NotificationRuleItem(
                                            ruleName = "Aturan ${log.title.take(24)}".trim(),
                                            packageName = log.packageName,
                                            appDisplayName = log.title.ifBlank { log.packageName },
                                            amountRegex = """(?:Rp|IDR)\s*([0-9.,]+)""",
                                            keywordTriggers = emptyList()
                                        )
                                        showRuleEditor = true
                                    }) {
                                        Text("+ Buat Aturan dari Log Ini")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showRuleEditor) {
        NotificationRuleEditorDialog(
            initialRule = editingRule,
            wallets = wallets,
            onDismiss = { showRuleEditor = false },
            onSave = {
                onSaveRule(it)
                showRuleEditor = false
            }
        )
    }

    if (showBulkDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        val count = activeSelectedIds.size
        BulkDeleteConfirmDialog(
            title = "Hapus $count Aturan Notifikasi?",
            message = "Aturan allowlist yang dipilih tidak akan lagi memproses notifikasi aplikasi terkait.",
            onDismiss = { showBulkDeleteConfirm = false },
            onConfirm = {
                onDeleteRules(activeSelectedIds.toList())
                selectedRuleIds = emptySet()
                showBulkDeleteConfirm = false
            }
        )
    }
}

@Composable
private fun NotificationRuleEditorDialog(
    initialRule: NotificationRuleItem?,
    wallets: List<Wallet> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (NotificationRuleItem) -> Unit
) {
    var ruleName by remember { mutableStateOf(initialRule?.ruleName.orEmpty()) }
    var appDisplayName by remember { mutableStateOf(initialRule?.appDisplayName.orEmpty()) }
    var packageName by remember { mutableStateOf(initialRule?.packageName.orEmpty()) }
    var selectedPackages by remember { mutableStateOf(KnownNotificationApps.parsePackages(initialRule?.packageName.orEmpty())) }
    var showAdvancedManual by remember { mutableStateOf(false) }
    var amountRegex by remember { mutableStateOf(initialRule?.amountRegex ?: """(?:Rp|IDR)\s*([0-9.,]+)""") }
    var merchantRegex by remember { mutableStateOf(initialRule?.merchantRegex.orEmpty()) }
    var keywordsText by remember { mutableStateOf(initialRule?.keywordTriggers?.joinToString(", ").orEmpty()) }
    var mode by remember { mutableStateOf(initialRule?.mode ?: NotificationMode.DRAFT_QUEUE) }
    var direction by remember { mutableStateOf(initialRule?.direction ?: TransactionType.EXPENSE) }
    var selectedWalletId by remember { mutableStateOf(initialRule?.defaultWalletId) }
    var walletMenuExpanded by remember { mutableStateOf(false) }

    val groupedApps = remember { KnownNotificationApps.ALL.groupBy { it.group } }

    fun syncPackageField(nextSet: Set<String>) {
        selectedPackages = nextSet
        packageName = nextSet.joinToString(", ")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialRule == null || initialRule.id == 0L) "Tambah Aturan Notifikasi" else "Ubah Aturan Notifikasi") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ruleName,
                    onValueChange = { ruleName = it },
                    label = { Text("Nama Aturan") },
                    placeholder = { Text("Contoh: BYOND by BSI Keluar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appDisplayName,
                    onValueChange = { appDisplayName = it },
                    label = { Text("Nama Bank / E-Wallet") },
                    placeholder = { Text("Contoh: BYOND by BSI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Pilih Aplikasi (${selectedPackages.size} dicentang)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Centang aplikasi bank, e-wallet, atau email (Gmail) yang mengirim notifikasi transaksi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        groupedApps.forEach { (groupName, apps) ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = groupName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            apps.forEach { option ->
                                val isChecked = selectedPackages.any { it.equals(option.packageName, ignoreCase = true) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 38.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) {
                                                selectedPackages + option.packageName
                                            } else {
                                                selectedPackages.filterNot { it.equals(option.packageName, ignoreCase = true) }.toSet()
                                            }
                                            syncPackageField(next)
                                            if (appDisplayName.isBlank() && checked && option.group != "Email") {
                                                appDisplayName = option.label
                                            }
                                            if (ruleName.isBlank() && checked && option.group != "Email") {
                                                ruleName = option.label
                                            }
                                        }
                                    )
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { showAdvancedManual = !showAdvancedManual },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (showAdvancedManual) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showAdvancedManual) "Sembunyikan Opsi Lanjutan" else "Opsi Lanjutan (Regex & Package Manual)")
                }
                if (showAdvancedManual) {
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { raw ->
                            packageName = raw
                            selectedPackages = KnownNotificationApps.parsePackages(raw)
                        },
                        label = { Text("Package Name Android (pisah koma)") },
                        placeholder = { Text("com.shopee.id, com.google.android.gm") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountRegex,
                        onValueChange = { amountRegex = it },
                        label = { Text("Pola Regex Nominal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = merchantRegex,
                        onValueChange = { merchantRegex = it },
                        label = { Text("Pola Regex Merchant (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = keywordsText,
                        onValueChange = { keywordsText = it },
                        label = { Text("Kata Kunci Pemicu (pisah koma, opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (wallets.isNotEmpty()) {
                    val selectedWalletLabel = wallets.firstOrNull { it.id == selectedWalletId }?.name
                        ?: "Deteksi Otomatis (Sesuai Nama Bank)"
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { walletMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Dompet: $selectedWalletLabel",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DropdownMenu(
                            expanded = walletMenuExpanded,
                            onDismissRequest = { walletMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Deteksi Otomatis (Sesuai Nama Bank)") },
                                onClick = {
                                    selectedWalletId = null
                                    walletMenuExpanded = false
                                }
                            )
                            wallets.forEach { wallet ->
                                DropdownMenuItem(
                                    text = { Text(wallet.name) },
                                    onClick = {
                                        selectedWalletId = wallet.id
                                        walletMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == TransactionType.EXPENSE, onClick = { direction = TransactionType.EXPENSE }, label = { Text("Pengeluaran") })
                    FilterChip(selected = direction == TransactionType.INCOME, onClick = { direction = TransactionType.INCOME }, label = { Text("Pemasukan") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == NotificationMode.DRAFT_QUEUE, onClick = { mode = NotificationMode.DRAFT_QUEUE }, label = { Text("Antrean Draft") })
                    FilterChip(selected = mode == NotificationMode.AUTO_RECORD, onClick = { mode = NotificationMode.AUTO_RECORD }, label = { Text("Otomatis") })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = ruleName.isNotBlank() && packageName.isNotBlank() && amountRegex.isNotBlank(),
                onClick = {
                    val keywords = keywordsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(
                        NotificationRuleItem(
                            id = initialRule?.id ?: 0L,
                            ruleName = ruleName.trim(),
                            packageName = packageName.trim(),
                            appDisplayName = appDisplayName.trim().ifBlank { ruleName.trim() },
                            isEnabled = initialRule?.isEnabled ?: true,
                            mode = mode,
                            direction = direction,
                            amountRegex = amountRegex.trim(),
                            merchantRegex = merchantRegex.trim().ifBlank { null },
                            feeRegex = initialRule?.feeRegex,
                            keywordTriggers = keywords,
                            defaultWalletId = selectedWalletId,
                            defaultCategoryId = initialRule?.defaultCategoryId,
                            priority = initialRule?.priority ?: 10
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

// 6. Import & Export Data (termasuk Arsip Terenkripsi AES-256-GCM)
@Composable
fun DrawerImportExportScreen(
    updateState: SettingsUpdateUiState,
    onExportEncryptedBackup: (Uri, String) -> Unit,
    onRestoreEncryptedBackup: (Uri, String) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onExportCsvTemplate: (Uri) -> Unit,
    onExportXlsx: (Uri) -> Unit,
    onExportPdf: (Uri) -> Unit,
    onUpdateExportDateFilter: (ExportDateFilter) -> Unit = {},
    onPreviewImportFile: (Uri) -> Unit,
    onConfirmImport: () -> Unit,
    onDismissImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var archivePassword by remember { mutableStateOf("") }

    val encryptedBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            archivePassword = ""
            pendingBackupUri = uri
        }
    }

    val encryptedRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            archivePassword = ""
            pendingRestoreUri = uri
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsv(uri) }

    val exportTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsvTemplate(uri) }

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri -> if (uri != null) onExportXlsx(uri) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> if (uri != null) onExportPdf(uri) }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onPreviewImportFile(uri) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (updateState.isPortabilityBusy || updateState.portabilityMessage != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (updateState.isPortabilityBusy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        updateState.portabilityMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Backup & Restore Terenkripsi (AES-256-GCM)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Simpan seluruh dompet, kategori, transaksi, target tabungan, utang/piutang, dan jadwal ke file arsip .dkbackup yang dikunci kata sandi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { encryptedBackupLauncher.launch("dompetku_backup.dkbackup") },
                        enabled = !updateState.isPortabilityBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Backup Terenkripsi (.dkbackup)")
                    }
                    OutlinedButton(
                        onClick = { encryptedRestoreLauncher.launch(arrayOf("*/*")) },
                        enabled = !updateState.isPortabilityBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pulihkan dari Backup Terenkripsi")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Laporan & Impor Dokumen", style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = {
                            importFileLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/pdf"
                                )
                            )
                        },
                        enabled = !updateState.isPortabilityBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Transaksi (CSV / Excel / PDF)")
                    }
                    OutlinedButton(
                        onClick = { exportTemplateLauncher.launch("template_import_dompetku.csv") },
                        enabled = !updateState.isPortabilityBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh Template CSV")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ExportDateRangeSelector(
                        filter = updateState.exportDateFilter,
                        matchingCount = updateState.exportMatchingCount,
                        onFilterChange = onUpdateExportDateFilter
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportCsvLauncher.launch(
                                    PortabilityParsers.suggestedExportFileName(
                                        "dompetku_transaksi",
                                        "csv",
                                        updateState.exportDateFilter
                                    )
                                )
                            },
                            enabled = !updateState.isPortabilityBusy && updateState.exportMatchingCount > 0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Export CSV", maxLines = 1) }
                        OutlinedButton(
                            onClick = {
                                exportXlsxLauncher.launch(
                                    PortabilityParsers.suggestedExportFileName(
                                        "dompetku_transaksi",
                                        "xlsx",
                                        updateState.exportDateFilter
                                    )
                                )
                            },
                            enabled = !updateState.isPortabilityBusy && updateState.exportMatchingCount > 0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Excel", maxLines = 1) }
                        OutlinedButton(
                            onClick = {
                                exportPdfLauncher.launch(
                                    PortabilityParsers.suggestedExportFileName(
                                        "dompetku_laporan",
                                        "pdf",
                                        updateState.exportDateFilter
                                    )
                                )
                            },
                            enabled = !updateState.isPortabilityBusy && updateState.exportMatchingCount > 0,
                            modifier = Modifier.weight(1f)
                        ) { Text("Laporan PDF", maxLines = 1) }
                    }
                }
            }
        }
    }

    pendingBackupUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingBackupUri = null },
            title = { Text("Kata Sandi Arsip Backup") },
            text = {
                OutlinedTextField(
                    value = archivePassword,
                    onValueChange = { archivePassword = it },
                    label = { Text("Minimal 4 karakter") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = archivePassword.length >= 4,
                    onClick = {
                        onExportEncryptedBackup(uri, archivePassword)
                        pendingBackupUri = null
                    }
                ) { Text("Enkripsi & Simpan") }
            },
            dismissButton = { TextButton(onClick = { pendingBackupUri = null }) { Text("Batal") } }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Dekripsi & Pulihkan Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan kata sandi file .dkbackup. Data pada perangkat akan diganti dengan isi backup.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = archivePassword,
                        onValueChange = { archivePassword = it },
                        label = { Text("Kata Sandi Backup") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = archivePassword.length >= 4,
                    onClick = {
                        onRestoreEncryptedBackup(uri, archivePassword)
                        pendingRestoreUri = null
                    }
                ) { Text("Pulihkan") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreUri = null }) { Text("Batal") } }
        )
    }

    if (updateState.pendingImportEntries.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissImport,
            title = { Text("Konfirmasi Import Data") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Ditemukan ${updateState.pendingImportEntries.size} transaksi dari ${updateState.pendingImportFileName}.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(onClick = onConfirmImport) { Text("Import ${updateState.pendingImportEntries.size} Data") }
            },
            dismissButton = { TextButton(onClick = onDismissImport) { Text("Batal") } }
        )
    }
}

// 8. Pengaturan (Siklus Gajian, Mata Uang, PIN/Biometrik, Gemini AI Key, Update APK)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawerSettingsScreen(
    drawerState: DrawerUiState,
    updateState: SettingsUpdateUiState,
    onUpdateCycleStartDay: (Int) -> Unit,
    onUpdatePrimaryCurrency: (String) -> Unit,
    onSaveAppPin: (String, Boolean) -> Unit,
    onDisableAppLock: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit,
    onClearGeminiApiKey: () -> Unit,
    onSetDailyAutoSummary: (Boolean) -> Unit,
    onRepositorySlugChange: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: (ReleaseUpdateInfo) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPinDialog by remember { mutableStateOf(false) }
    var geminiKeyInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Siklus Gajian & Mata Uang
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Siklus Gajian & Mata Uang", style = MaterialTheme.typography.titleMedium)
                    Text("Tanggal awal siklus arus kas bulanan:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1, 5, 10, 15, 20, 25, 28).forEach { day ->
                            FilterChip(
                                selected = drawerState.preferences.cycleStartDay == day,
                                onClick = { onUpdateCycleStartDay(day) },
                                label = { Text("Tgl $day") }
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Mata uang tampilan utama:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("IDR", "USD", "SGD", "MYR").forEach { code ->
                            FilterChip(
                                selected = drawerState.preferences.primaryCurrency == code,
                                onClick = { onUpdatePrimaryCurrency(code) },
                                label = { Text(code) }
                            )
                        }
                    }
                }
            }
        }

        // Keamanan PIN & Biometrik
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Keamanan PIN & Biometrik", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (drawerState.preferences.appLockEnabled) "Kunci aplikasi aktif saat membuka DompetKu."
                        else "Kunci aplikasi belum aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = { showPinDialog = true }, modifier = Modifier.weight(1f)) {
                            Text(if (drawerState.preferences.appLockEnabled) "Ubah PIN" else "Pasang PIN")
                        }
                        if (drawerState.preferences.appLockEnabled) {
                            OutlinedButton(
                                onClick = onDisableAppLock,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Matikan")
                            }
                        }
                    }
                    if (drawerState.preferences.appLockEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Buka kunci dengan Sidik Jari / Wajah", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = drawerState.preferences.biometricEnabled,
                                onCheckedChange = onToggleBiometric
                            )
                        }
                    }
                }
            }
        }

        // Pengaturan Summarize AI & Gemini API Key
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Summarize AI & Gemini API", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (drawerState.aiConfig.hasGeminiApiKey) {
                            "Gemini API Key terpasang (${drawerState.aiConfig.maskedKeyHint}) dan disimpan terenkripsi dengan Android Keystore AES-256-GCM."
                        } else {
                            "Tanpa API Key, DompetKu memakai mesin Analisis Lokal 100% offline. Masukkan Gemini API Key Anda jika ingin ringkasan Gemini AI."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = geminiKeyInput,
                        onValueChange = { geminiKeyInput = it },
                        label = { Text("Gemini API Key (Opsional)") },
                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveGeminiApiKey(geminiKeyInput)
                                geminiKeyInput = ""
                            },
                            enabled = geminiKeyInput.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) { Text("Simpan Key") }
                        if (drawerState.aiConfig.hasGeminiApiKey) {
                            OutlinedButton(
                                onClick = onClearGeminiApiKey,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) { Text("Hapus Key") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Perbarui Ringkasan AI Pukul 00:00", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Sinkronisasi otomatis harian saat internet tersedia",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = drawerState.aiConfig.dailyAutoSummaryEnabled,
                            onCheckedChange = onSetDailyAutoSummary
                        )
                    }
                }
            }
        }

        // Pembaruan APK GitHub
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Pembaruan Aplikasi (Opsional)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Versi terpasang: ${updateState.currentVersionText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = updateState.repositorySlug,
                        onValueChange = onRepositorySlugChange,
                        label = { Text("Repository GitHub (username/repo)") },
                        placeholder = { Text("contoh: larven313/DompetKu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    when (val phase = updateState.phase) {
                        UpdatePhase.Idle -> Unit
                        UpdatePhase.Checking -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text("Memeriksa rilis terbaru...", style = MaterialTheme.typography.bodySmall)
                        }
                        UpdatePhase.UpToDate -> {
                            Text("DompetKu sudah menggunakan versi terbaru.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        is UpdatePhase.Available -> {
                            Text("Tersedia ${phase.info.versionTag}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Button(onClick = { onDownloadAndInstall(phase.info) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Unduh & Pasang ${phase.info.versionTag}")
                            }
                        }
                        is UpdatePhase.Downloading -> {
                            LinearProgressIndicator(progress = { phase.progress }, modifier = Modifier.fillMaxWidth())
                            Text("Mengunduh ${(phase.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        }
                        is UpdatePhase.ReadyToInstall -> {
                            if (phase.needsPermission) {
                                OutlinedButton(onClick = onOpenInstallPermission, modifier = Modifier.fillMaxWidth()) {
                                    Text("Buka Izin Instalasi")
                                }
                            }
                            Button(onClick = { onInstallDownloadedApk(phase.apkFile) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Pasang Sekarang")
                            }
                        }
                        is UpdatePhase.Error -> {
                            Text(phase.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Button(
                        onClick = onCheckForUpdates,
                        enabled = updateState.phase !is UpdatePhase.Checking && updateState.phase !is UpdatePhase.Downloading,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Cek Pembaruan") }
                }
            }
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var confirmInput by remember { mutableStateOf("") }
        var useBiometric by remember { mutableStateOf(drawerState.preferences.biometricEnabled) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Atur PIN Keamanan DompetKu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("PIN Baru (4-6 digit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Ulangi PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Izinkan Biometrik", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = useBiometric, onCheckedChange = { useBiometric = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = pinInput.length >= 4 && pinInput == confirmInput,
                    onClick = {
                        onSaveAppPin(pinInput, useBiometric)
                        showPinDialog = false
                    }
                ) { Text("Simpan PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Batal") } }
        )
    }
}
