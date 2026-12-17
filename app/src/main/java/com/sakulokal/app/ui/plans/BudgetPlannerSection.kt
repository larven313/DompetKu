package com.sakulokal.app.ui.plans

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.calculator.BudgetCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalPolarity
import com.sakulokal.app.domain.model.BudgetAllocation
import com.sakulokal.app.domain.model.BudgetAllocationStatus
import com.sakulokal.app.domain.model.BudgetSettings
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.BudgetTargetKind
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.ui.theme.CategoryIconCatalog
import com.sakulokal.app.ui.theme.NominalNegativeLight
import com.sakulokal.app.ui.theme.NominalPositiveLight
import com.sakulokal.app.ui.theme.RupiahVisualTransformation
import com.sakulokal.app.ui.theme.nominalColorForPolarity
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private fun kindLabel(kind: BudgetTargetKind): String = when (kind) {
    BudgetTargetKind.EXPENSE_CATEGORY -> "Pengeluaran"
    BudgetTargetKind.SAVINGS -> "Tabungan"
    BudgetTargetKind.INVESTMENT -> "Investasi"
}

@Composable
fun HomeBudgetPreviewCard(
    budgetSummary: BudgetSummary,
    hideBalances: Boolean,
    onOpenBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun mask(v: Long): String = if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(v)
    val overallRatio = if (budgetSummary.totalAllocatedIdr > 0L) {
        (budgetSummary.totalUsedIdr.toFloat() / budgetSummary.totalAllocatedIdr.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenBudget),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Anggaran Gaji · Reset Saat Gajian",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            budgetSummary.lastSalaryTx != null ->
                                "Periode Gaji ${IndonesianFormatters.formatDate(budgetSummary.lastSalaryTx.occurredAt)}"
                            budgetSummary.periodStartAt != null ->
                                "Periode Mulai ${IndonesianFormatters.formatDate(budgetSummary.periodStartAt)}"
                            else -> "Menunggu Pemasukan Gaji"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Atur Pos →",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = if (budgetSummary.isUsingManualBasis) "Estimasi Basis Gaji" else "Gaji Diterima",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = mask(budgetSummary.salaryBasisIdr),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Terpakai & Tersimpan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${mask(budgetSummary.totalUsedIdr)} (${budgetSummary.totalAllocatedPercent}%)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            LinearProgressIndicator(
                progress = { overallRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            budgetSummary.items.take(3).forEach { item ->
                val barColor = when (item.status) {
                    BudgetAllocationStatus.MELEBIHI -> nominalColorForPolarity(NominalPolarity.NEGATIVE)
                    BudgetAllocationStatus.HAMPIR_HABIS -> Color(0xFFD97706)
                    else -> nominalColorForPolarity(NominalPolarity.POSITIVE)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.allocation.name} (${item.allocation.percentage}%)",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${mask(item.usedIdr)} / ${mask(item.allocatedIdr)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { item.progressRatio.coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun BudgetSummaryHeaderCard(
    budgetSummary: BudgetSummary,
    hideBalances: Boolean,
    onRecordSalary: () -> Unit,
    onOpenBasisSettings: () -> Unit,
    onResetManualNow: () -> Unit
) {
    fun mask(v: Long): String = if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(v)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF064E3B)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Anggaran Persentase · Reset Otomatis Saat Gaji Masuk",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFA7F3D0)
            )
            Text(
                text = mask(budgetSummary.salaryBasisIdr),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = when {
                    budgetSummary.lastSalaryTx != null ->
                        "Basis gaji terakhir pada ${IndonesianFormatters.formatDate(budgetSummary.lastSalaryTx.occurredAt)}"
                    budgetSummary.periodStartAt != null ->
                        "Direset manual sejak ${IndonesianFormatters.formatDate(budgetSummary.periodStartAt)}"
                    else -> "Belum ada pemasukan gaji · memakai estimasi basis"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD1FAE5)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRecordSalary,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF064E3B)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Catat Gaji", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenBasisSettings,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color(0xFF34D399))
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Basis")
                }
                OutlinedButton(
                    onClick = onResetManualNow,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD1FAE5)),
                    border = BorderStroke(1.dp, Color(0xFF047857))
                ) {
                    Icon(Icons.Outlined.Repeat, contentDescription = "Reset periode", modifier = Modifier.size(16.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF1F2),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Pengeluaran", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9F1239))
                        Text(
                            text = if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(-budgetSummary.totalExpenseUsedIdr),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NominalNegativeLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFECFDF5),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Tabungan & Invest", style = MaterialTheme.typography.labelSmall, color = Color(0xFF065F46))
                        Text(
                            text = if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(budgetSummary.totalSavedAndInvestedIdr, showPlusSign = true),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NominalPositiveLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BudgetDistributionCard(
    budgetSummary: BudgetSummary,
    hideBalances: Boolean,
    onAddAllocation: () -> Unit
) {
    fun mask(v: Long): String = if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(v)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Distribusi Gaji", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val remainingIdr = ((budgetSummary.salaryBasisIdr.toDouble() * budgetSummary.remainingPercent) / 100.0).roundToLong()
                    Text(
                        text = when {
                            budgetSummary.totalAllocatedPercent == 100 -> "Pas 100% gaji sudah teralokasi."
                            budgetSummary.totalAllocatedPercent < 100 ->
                                "Sisa ${budgetSummary.remainingPercent}% (${mask(remainingIdr)}) belum dialokasikan."
                            else -> "Melebihi 100% sebesar ${abs(budgetSummary.remainingPercent)}%."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        budgetSummary.totalAllocatedPercent == 100 -> Color(0xFFECFDF5)
                        budgetSummary.totalAllocatedPercent < 100 -> Color(0xFFFFFBEB)
                        else -> Color(0xFFFFF1F2)
                    }
                ) {
                    Text(
                        text = "${budgetSummary.totalAllocatedPercent}% / 100%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            budgetSummary.totalAllocatedPercent == 100 -> Color(0xFF047857)
                            budgetSummary.totalAllocatedPercent < 100 -> Color(0xFFB45309)
                            else -> Color(0xFFBE123C)
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (budgetSummary.items.isNotEmpty()) {
                val denom = maxOf(100, budgetSummary.totalAllocatedPercent).toFloat()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    budgetSummary.items.forEach { item ->
                        val weight = (item.allocation.percentage / denom).coerceAtLeast(0f)
                        if (weight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .background(CategoryIconCatalog.colorFromHex(item.allocation.colorHex))
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onAddAllocation,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tambah Pos Anggaran")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BudgetAllocationCard(
    item: com.sakulokal.app.domain.model.BudgetAllocationProgress,
    categories: List<Category>,
    wallets: List<Wallet>,
    hideBalances: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onQuickTransfer: (Long?) -> Unit,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onToggleSelect: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    fun mask(v: Long): String = if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(v)
    val alloc = item.allocation
    val color = CategoryIconCatalog.colorFromHex(alloc.colorHex)
    val isGoal = alloc.targetKind != BudgetTargetKind.EXPENSE_CATEGORY

    val linkedCat = alloc.categoryId?.let { id -> categories.firstOrNull { it.id == id } }
    val linkedWallet = alloc.walletId?.let { id -> wallets.firstOrNull { it.id == id } }

    val targetDesc = when (alloc.targetKind) {
        BudgetTargetKind.EXPENSE_CATEGORY -> linkedCat?.let { "Kategori: ${it.name}" } ?: "Belum tertaut kategori"
        BudgetTargetKind.SAVINGS -> linkedWallet?.let { "Transfer ke ${it.name}" } ?: "Transfer ke dompet Tabungan"
        BudgetTargetKind.INVESTMENT -> linkedWallet?.let { "Transfer ke ${it.name}" } ?: "Transfer ke dompet Investasi"
    }

    val barColor = when (item.status) {
        BudgetAllocationStatus.MELEBIHI -> nominalColorForPolarity(NominalPolarity.NEGATIVE)
        BudgetAllocationStatus.HAMPIR_HABIS -> Color(0xFFD97706)
        BudgetAllocationStatus.TERCAPAI -> nominalColorForPolarity(NominalPolarity.POSITIVE)
        BudgetAllocationStatus.AMAN -> color
    }

    val statusLabel = when (item.status) {
        BudgetAllocationStatus.MELEBIHI -> "Melebihi"
        BudgetAllocationStatus.HAMPIR_HABIS -> "Hampir Habis"
        BudgetAllocationStatus.TERCAPAI -> "Tercapai"
        BudgetAllocationStatus.AMAN -> if (isGoal) "Proses" else "Aman"
    }

    val cardModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .let { base ->
            if (onLongPress != null || onToggleSelect != null) {
                base.combinedClickable(
                    onClick = {
                        if (isSelectionMode) {
                            onToggleSelect?.invoke()
                        }
                    },
                    onLongClick = {
                        if (onLongPress != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    }
                )
            } else {
                base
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
        modifier = cardModifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.14f))
                    ) {
                        CategoryIconCatalog.CategoryIconGlyph(
                            iconKey = alloc.iconKey,
                            tint = color,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${alloc.name} (${alloc.percentage}%)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${kindLabel(alloc.targetKind)} · $targetDesc",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = barColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = barColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (isSelectionMode) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = null
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${if (isGoal) "Terkumpul" else "Terpakai"}: ${mask(item.usedIdr)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pagu: ${mask(item.allocatedIdr)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { item.progressRatio.coerceIn(0f, 1f) },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isGoal && item.remainingIdr <= 0L -> "Target terpenuhi!"
                        isGoal -> "Kurang ${mask(item.remainingIdr)}"
                        item.remainingIdr >= 0L -> "Sisa ${mask(item.remainingIdr)}"
                        else -> "Lewat ${mask(abs(item.remainingIdr))}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.remainingIdr < 0L) nominalColorForPolarity(NominalPolarity.NEGATIVE) else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${(item.progressRatio * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isSelectionMode) {
                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isGoal) {
                        TextButton(onClick = { onQuickTransfer(alloc.walletId) }) {
                            Text("+ Transfer ${kindLabel(alloc.targetKind)}")
                        }
                    } else {
                        Text(
                            text = "Otomatis dari transaksi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Ubah pos", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus pos", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetAllocationDialog(
    initialAllocation: BudgetAllocation?,
    categories: List<Category>,
    wallets: List<Wallet>,
    salaryBasisIdr: Long,
    currentTotalPercent: Int,
    onDismiss: () -> Unit,
    onSave: (BudgetAllocation) -> Unit
) {
    val expenseCategories = remember(categories) { categories.filter { it.kind == CategoryKind.EXPENSE } }
    val parentExpense = remember(expenseCategories) { expenseCategories.filter { it.parentId == null } }

    var targetKind by remember { mutableStateOf(initialAllocation?.targetKind ?: BudgetTargetKind.EXPENSE_CATEGORY) }
    var selectedCategoryId by remember {
        mutableStateOf(initialAllocation?.categoryId ?: parentExpense.firstOrNull()?.id)
    }
    var selectedWalletId by remember { mutableStateOf(initialAllocation?.walletId) }
    var name by remember {
        mutableStateOf(initialAllocation?.name ?: parentExpense.firstOrNull()?.name ?: "Makan & Minuman")
    }
    var percentageText by remember { mutableStateOf((initialAllocation?.percentage ?: 10).toString()) }
    var iconKey by remember {
        mutableStateOf(initialAllocation?.iconKey ?: parentExpense.firstOrNull()?.iconKey ?: "food")
    }
    var colorHex by remember {
        mutableStateOf(initialAllocation?.colorHex ?: parentExpense.firstOrNull()?.colorHex ?: CategoryIconCatalog.colorPalette.first())
    }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showWalletMenu by remember { mutableStateOf(false) }

    val otherPercent = currentTotalPercent - (initialAllocation?.percentage ?: 0)
    val remainingAvail = (100 - otherPercent).coerceAtLeast(0)
    val numericPct = (percentageText.filter { it.isDigit() }.toIntOrNull() ?: 0).coerceIn(0, 100)
    val previewIdr = ((salaryBasisIdr.toDouble() * numericPct) / 100.0).roundToLong()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialAllocation == null) "Tambah Pos Anggaran" else "Ubah Pos Anggaran") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Jenis Pos", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BudgetTargetKind.entries.forEach { kind ->
                        FilterChip(
                            selected = targetKind == kind,
                            onClick = {
                                targetKind = kind
                                if (initialAllocation == null) {
                                    when (kind) {
                                        BudgetTargetKind.EXPENSE_CATEGORY -> {
                                            val first = parentExpense.firstOrNull()
                                            selectedCategoryId = first?.id
                                            name = first?.name ?: "Pengeluaran"
                                            iconKey = first?.iconKey ?: "food"
                                            colorHex = first?.colorHex ?: 0xFFEA580CL
                                        }
                                        BudgetTargetKind.SAVINGS -> {
                                            name = "Tabungan"
                                            iconKey = "wallet"
                                            colorHex = 0xFF047857L
                                        }
                                        BudgetTargetKind.INVESTMENT -> {
                                            name = "Investasi"
                                            iconKey = "invest"
                                            colorHex = 0xFF7C3AEDL
                                        }
                                    }
                                }
                            },
                            label = { Text(kindLabel(kind), maxLines = 1) }
                        )
                    }
                }

                if (targetKind == BudgetTargetKind.EXPENSE_CATEGORY) {
                    val selectedCat = expenseCategories.firstOrNull { it.id == selectedCategoryId }
                    Box {
                        OutlinedButton(
                            onClick = { showCategoryMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedCat?.name ?: "Pilih Kategori Pengeluaran",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false }
                        ) {
                            parentExpense.forEach { parent ->
                                DropdownMenuItem(
                                    text = { Text(parent.name, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        selectedCategoryId = parent.id
                                        if (initialAllocation == null) {
                                            name = parent.name
                                            iconKey = parent.iconKey
                                            colorHex = parent.colorHex
                                        }
                                        showCategoryMenu = false
                                    }
                                )
                                expenseCategories.filter { it.parentId == parent.id }.forEach { sub ->
                                    DropdownMenuItem(
                                        text = { Text("  ↳ ${sub.name}") },
                                        onClick = {
                                            selectedCategoryId = sub.id
                                            if (initialAllocation == null) {
                                                name = sub.name
                                                iconKey = sub.iconKey
                                                colorHex = sub.colorHex
                                            }
                                            showCategoryMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val selectedWallet = wallets.firstOrNull { it.id == selectedWalletId }
                    Box {
                        OutlinedButton(
                            onClick = { showWalletMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedWallet?.name
                                    ?: "Otomatis (semua dompet ${if (targetKind == BudgetTargetKind.SAVINGS) "Tabungan" else "Investasi"})",
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showWalletMenu,
                            onDismissRequest = { showWalletMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Otomatis sesuai tipe dompet") },
                                onClick = {
                                    selectedWalletId = null
                                    showWalletMenu = false
                                }
                            )
                            wallets.forEach { w ->
                                DropdownMenuItem(
                                    text = { Text(w.name) },
                                    onClick = {
                                        selectedWalletId = w.id
                                        showWalletMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Pos Anggaran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Persentase Gaji (%)", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "= ${IndonesianFormatters.formatRupiah(previewIdr)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = percentageText,
                        onValueChange = { percentageText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("%") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(100.dp)
                    )
                    if (remainingAvail > 0) {
                        TextButton(onClick = { percentageText = remainingAvail.toString() }) {
                            Text("Pakai Sisa ($remainingAvail%)")
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(5, 10, 15, 20, 25, 30).forEach { preset ->
                        FilterChip(
                            selected = numericPct == preset,
                            onClick = { percentageText = preset.toString() },
                            label = { Text("$preset%") }
                        )
                    }
                }

                Text("Warna Pos", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconCatalog.colorPalette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(CategoryIconCatalog.colorFromHex(hex))
                                .border(
                                    width = if (colorHex == hex) 2.dp else 0.dp,
                                    color = if (colorHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = numericPct > 0,
                onClick = {
                    onSave(
                        BudgetAllocation(
                            id = initialAllocation?.id ?: 0L,
                            name = name.trim().ifBlank { kindLabel(targetKind) },
                            targetKind = targetKind,
                            percentage = numericPct,
                            categoryId = if (targetKind == BudgetTargetKind.EXPENSE_CATEGORY) selectedCategoryId else null,
                            walletId = if (targetKind != BudgetTargetKind.EXPENSE_CATEGORY) selectedWalletId else null,
                            iconKey = iconKey,
                            colorHex = colorHex
                        )
                    )
                }
            ) {
                Text("Simpan Pos")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun BudgetBasisSettingsDialog(
    settings: BudgetSettings,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (BudgetSettings) -> Unit
) {
    val incomeParents = remember(categories) {
        categories.filter { it.parentId == null && it.kind == CategoryKind.INCOME }
    }
    var selectedSalaryCatId by remember {
        mutableStateOf(BudgetCalculator.resolveSalaryCategoryId(categories, settings.salaryCategoryId))
    }
    var manualBaseText by remember {
        mutableStateOf(settings.manualBaseSalaryIdr.takeIf { it > 0L }?.toString() ?: "")
    }
    var showCatMenu by remember { mutableStateOf(false) }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Basis & Pemicu Reset Gaji") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Setiap kali Pemasukan pada kategori ini dicatat, anggaran otomatis kereset ke periode gaji baru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box {
                    val selectedCat = incomeParents.firstOrNull { it.id == selectedSalaryCatId }
                    OutlinedButton(
                        onClick = { showCatMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = selectedCat?.name ?: "Pilih Kategori Gaji",
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = showCatMenu,
                        onDismissRequest = { showCatMenu = false }
                    ) {
                        incomeParents.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedSalaryCatId = cat.id
                                    showCatMenu = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = manualBaseText,
                    onValueChange = { manualBaseText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Estimasi Basis Gaji (Opsional)") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = manualBaseText.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    onSave(
                        settings.copy(
                            salaryCategoryId = selectedSalaryCatId,
                            manualBaseSalaryIdr = base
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
