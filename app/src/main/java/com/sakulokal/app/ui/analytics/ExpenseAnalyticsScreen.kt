package com.sakulokal.app.ui.analytics

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.calculator.AnalyticsPeriod
import com.sakulokal.app.domain.calculator.BarChartSeriesFilter
import com.sakulokal.app.domain.calculator.CategoryExpenseSlice
import com.sakulokal.app.domain.calculator.DailyExpensePoint
import com.sakulokal.app.domain.calculator.ExpenseAnalyticsCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.ui.theme.CategoryIconCatalog
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun HomeExpenseChartPreviewCard(
    transactions: List<TransactionWithDetails>,
    categories: List<Category>,
    cycleStartMillis: Long,
    cycleEndMillis: Long,
    hideBalances: Boolean,
    onClickOpenFullAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val analytics = remember(transactions, categories, cycleStartMillis, cycleEndMillis) {
        ExpenseAnalyticsCalculator.compute(
            transactions = transactions,
            categories = categories,
            period = AnalyticsPeriod.CYCLE,
            cycleStartMillis = cycleStartMillis,
            cycleEndMillis = cycleEndMillis
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClickOpenFullAnalytics)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Default.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Column {
                        Text("Grafik Keuangan Siklus", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Ketuk untuk melihat grafik lengkap",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Buka grafik lengkap",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (analytics.categorySlices.isEmpty()) {
                Text(
                    text = "Belum ada data pengeluaran pada siklus ini. Ketuk untuk membuka halaman grafik pemasukan & pengeluaran.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpenseDonutChart(
                        slices = analytics.categorySlices.take(5),
                        totalAmountIdr = analytics.totalExpenseIdr,
                        hideBalances = hideBalances,
                        selectedCategoryIndex = null,
                        minLabelSweepDegrees = 28f,
                        onSelectSlice = null,
                        modifier = Modifier.size(124.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        analytics.categorySlices.take(4).forEach { slice ->
                            val sliceColor = CategoryIconCatalog.colorFromHex(slice.colorHex)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(sliceColor)
                                        )
                                        Text(
                                            text = slice.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (hideBalances) "••%" else String.format(Locale("id", "ID"), "%.0f%%", slice.percentage),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((slice.percentage / 100f).coerceIn(0.04f, 1f))
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(sliceColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseAnalyticsScreen(
    transactions: List<TransactionWithDetails>,
    categories: List<Category>,
    cycleStartMillis: Long,
    cycleEndMillis: Long,
    hideBalances: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPeriod by remember { mutableStateOf(AnalyticsPeriod.CYCLE) }
    var selectedSliceIndex by remember { mutableStateOf<Int?>(null) }

    val analytics = remember(transactions, categories, selectedPeriod, cycleStartMillis, cycleEndMillis) {
        ExpenseAnalyticsCalculator.compute(
            transactions = transactions,
            categories = categories,
            period = selectedPeriod,
            cycleStartMillis = cycleStartMillis,
            cycleEndMillis = cycleEndMillis
        )
    }

    fun formatMoney(amount: Long): String =
        if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(amount)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column {
                    Text("Grafik Keuangan", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Proporsi pengeluaran & perbandingan arus kas harian",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AnalyticsPeriod.entries) { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = {
                            selectedPeriod = period
                            selectedSliceIndex = null
                        },
                        label = { Text(period.label) }
                    )
                }
            }
        }

        // KPI Ringkas (Pemasukan Hijau + Pengeluaran Merah + Rata-rata Keluar)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFECFDF5),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Total Pemasukan",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF065F46)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatMoney(analytics.totalIncomeIdr),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF047857),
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
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Total Pengeluaran",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF9F1239)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatMoney(analytics.totalExpenseIdr),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFBE123C),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rata-rata Pengeluaran / Hari",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatMoney(analytics.averageDailyExpenseIdr),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (analytics.categorySlices.isEmpty() && analytics.totalIncomeIdr == 0L) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Belum ada data pada periode ini", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Catat pemasukan atau pengeluaran pertama Anda, atau pilih rentang waktu lain.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Chart 1: Proporsi Kategori Pengeluaran (Donut interaktif dengan % di setiap slice)
            if (analytics.categorySlices.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Proporsi Pengeluaran", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Ketuk bagian donat",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                ExpenseDonutChart(
                                    slices = analytics.categorySlices,
                                    totalAmountIdr = analytics.totalExpenseIdr,
                                    hideBalances = hideBalances,
                                    selectedCategoryIndex = selectedSliceIndex,
                                    minLabelSweepDegrees = 16f,
                                    onSelectSlice = { selectedSliceIndex = it },
                                    modifier = Modifier.size(216.dp)
                                )
                            }

                            HorizontalDivider()

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                analytics.categorySlices.forEachIndexed { idx, slice ->
                                    val sliceColor = CategoryIconCatalog.colorFromHex(slice.colorHex)
                                    val isHighlighted = selectedSliceIndex == idx
                                    Surface(
                                        onClick = {
                                            selectedSliceIndex = if (isHighlighted) null else idx
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isHighlighted) sliceColor.copy(alpha = 0.12f) else Color.Transparent
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(sliceColor.copy(alpha = 0.16f))
                                                    ) {
                                                        CategoryIconCatalog.CategoryIconGlyph(
                                                            iconKey = slice.iconKey,
                                                            tint = sliceColor,
                                                            modifier = Modifier.size(
                                                                if (CategoryIconCatalog.isCustomIcon(slice.iconKey)) 24.dp else 16.dp
                                                            )
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            text = slice.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${slice.transactionCount} transaksi",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = formatMoney(slice.amountIdr),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                    Text(
                                                        text = if (hideBalances) "••%" else String.format(Locale("id", "ID"), "%.1f%%", slice.percentage),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth((slice.percentage / 100f).coerceIn(0.03f, 1f))
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(sliceColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Chart 2: Grafik Batang Harian (Pemasukan, Pengeluaran, atau Keduanya)
            item {
                DailyTrendBarChartCard(
                    points = analytics.dailyPoints,
                    averageDailyExpenseIdr = analytics.averageDailyExpenseIdr,
                    averageDailyIncomeIdr = analytics.averageDailyIncomeIdr,
                    hideBalances = hideBalances
                )
            }

            // Daftar Pengeluaran Terbesar
            if (analytics.topTransactions.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Pengeluaran Terbesar", style = MaterialTheme.typography.titleMedium)
                            analytics.topTransactions.take(5).forEachIndexed { idx, item ->
                                val tx = item.transaction
                                val amt = if (tx.type == TransactionType.EXPENSE) tx.amountIdr + tx.interestOrFeeIdr
                                else tx.interestOrFeeIdr
                                if (idx > 0) HorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.merchantName.ifBlank { item.subCategory?.name ?: item.category?.name ?: "Pengeluaran" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${IndonesianFormatters.formatDate(tx.occurredAt)} · ${item.sourceWallet.name}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatMoney(amt),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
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
}

@Composable
private fun ExpenseDonutChart(
    slices: List<CategoryExpenseSlice>,
    totalAmountIdr: Long,
    hideBalances: Boolean,
    selectedCategoryIndex: Int?,
    minLabelSweepDegrees: Float = 16f,
    onSelectSlice: ((Int?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeSlice = selectedCategoryIndex?.let { slices.getOrNull(it) }
    val centerTitle = activeSlice?.name ?: "Total"
    val centerAmount = activeSlice?.amountIdr ?: totalAmountIdr
    val ringTrackColor = MaterialTheme.colorScheme.surfaceVariant

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1.5f, android.graphics.Color.argb(170, 15, 23, 42))
        }
    }

    val tapModifier = if (onSelectSlice != null) {
        Modifier.pointerInput(slices, totalAmountIdr, selectedCategoryIndex) {
            detectTapGestures { offset ->
                if (totalAmountIdr <= 0L || slices.isEmpty()) return@detectTapGestures
                val minDim = size.width.coerceAtMost(size.height).toFloat()
                val strokePx = minDim * 0.22f
                val outerR = minDim / 2f
                val innerR = outerR - strokePx * 1.08f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val dx = offset.x - cx
                val dy = offset.y - cy
                val dist = hypot(dx, dy)

                if (dist < innerR - 4.dp.toPx()) {
                    onSelectSlice(null)
                    return@detectTapGestures
                }
                if (dist > outerR + 12.dp.toPx()) return@detectTapGestures

                var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                if (angleDeg < 0f) angleDeg += 360f

                var acc = 0f
                slices.forEachIndexed { idx, slice ->
                    val sweep = (slice.amountIdr.toFloat() / totalAmountIdr.toFloat()) * 360f
                    if (angleDeg >= acc && angleDeg <= acc + sweep) {
                        onSelectSlice(if (selectedCategoryIndex == idx) null else idx)
                        return@detectTapGestures
                    }
                    acc += sweep
                }
            }
        }
    } else {
        Modifier
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier.then(tapModifier)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val strokePx = minDim * 0.22f
            val inset = strokePx * 0.56f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val ringCenterRadius = (minDim - inset * 2f) / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f

            if (totalAmountIdr <= 0L || slices.isEmpty()) {
                drawArc(
                    color = ringTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )
            } else {
                var startAngle = -90f
                val gapDegrees = if (slices.size > 1) 2.2f else 0f
                slices.forEachIndexed { idx, slice ->
                    val rawSweep = (slice.amountIdr.toFloat() / totalAmountIdr.toFloat()) * 360f
                    val sweep = (rawSweep - gapDegrees).coerceAtLeast(2f)
                    val color = CategoryIconCatalog.colorFromHex(slice.colorHex)
                    val isSelected = selectedCategoryIndex == idx
                    val isDimmed = selectedCategoryIndex != null && !isSelected
                    drawArc(
                        color = if (isDimmed) color.copy(alpha = 0.28f) else color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) strokePx * 1.08f else strokePx,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += rawSweep
                }

                // Gambar teks persen langsung pada setiap bagian donat
                if (!hideBalances) {
                    labelPaint.textSize = (minDim * 0.062f).coerceIn(9.dp.toPx(), 13.dp.toPx())
                    var labelStart = -90f
                    slices.forEachIndexed { idx, slice ->
                        val rawSweep = (slice.amountIdr.toFloat() / totalAmountIdr.toFloat()) * 360f
                        val isDimmed = selectedCategoryIndex != null && selectedCategoryIndex != idx
                        if (rawSweep >= minLabelSweepDegrees) {
                            val midAngleRad = ((labelStart + rawSweep / 2f) * PI / 180.0)
                            val lx = cx + (ringCenterRadius * cos(midAngleRad)).toFloat()
                            val ly = cy + (ringCenterRadius * sin(midAngleRad)).toFloat()
                            val pctText = String.format(Locale("id", "ID"), "%.0f%%", slice.percentage)
                            labelPaint.alpha = if (isDimmed) 115 else 255
                            val yOffset = (labelPaint.descent() + labelPaint.ascent()) / 2f
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawText(pctText, lx, ly - yOffset, labelPaint)
                            }
                        }
                        labelStart += rawSweep
                    }
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hideBalances) "Rp•••" else compactRupiah(centerAmount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (activeSlice != null && !hideBalances) {
                Text(
                    text = String.format(Locale("id", "ID"), "%.1f%%", activeSlice.percentage),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CategoryIconCatalog.colorFromHex(activeSlice.colorHex)
                )
            }
        }
    }
}

@Composable
private fun DailyTrendBarChartCard(
    points: List<DailyExpensePoint>,
    averageDailyExpenseIdr: Long,
    averageDailyIncomeIdr: Long,
    hideBalances: Boolean
) {
    var seriesFilter by remember { mutableStateOf(BarChartSeriesFilter.BOTH) }
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }

    val showIncome = seriesFilter == BarChartSeriesFilter.BOTH || seriesFilter == BarChartSeriesFilter.INCOME
    val showExpense = seriesFilter == BarChartSeriesFilter.BOTH || seriesFilter == BarChartSeriesFilter.EXPENSE

    val maxVal = remember(points, seriesFilter, averageDailyExpenseIdr, averageDailyIncomeIdr) {
        val maxInc = if (showIncome) (points.maxOfOrNull { it.incomeIdr } ?: 0L).coerceAtLeast(averageDailyIncomeIdr) else 0L
        val maxExp = if (showExpense) (points.maxOfOrNull { it.amountIdr } ?: 0L).coerceAtLeast(averageDailyExpenseIdr) else 0L
        maxInc.coerceAtLeast(maxExp).coerceAtLeast(1L)
    }

    val incomeColor = Color(0xFF047857)
    val mutedIncomeColor = Color(0xFFA7F3D0)
    val expenseColor = Color(0xFFBE123C)
    val mutedExpenseColor = Color(0xFFFDA4AF)
    val gridColor = MaterialTheme.colorScheme.outline

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Grafik Batang Harian", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Pilih data pemasukan, pengeluaran, atau keduanya · Ketuk batang untuk detail",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pemilih seri grafik batang: Keduanya / Pengeluaran / Pemasukan
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BarChartSeriesFilter.entries) { mode ->
                    FilterChip(
                        selected = seriesFilter == mode,
                        onClick = { seriesFilter = mode },
                        label = { Text(mode.label) }
                    )
                }
            }

            // Legenda warna
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showIncome) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(incomeColor)
                        )
                        Text("Pemasukan", style = MaterialTheme.typography.labelMedium, color = incomeColor)
                    }
                }
                if (showExpense) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(expenseColor)
                        )
                        Text("Pengeluaran", style = MaterialTheme.typography.labelMedium, color = expenseColor)
                    }
                }
            }

            if (selectedIdx in points.indices) {
                val pt = points[selectedIdx]
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = pt.fullDateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (showIncome) {
                                Text(
                                    text = "Masuk: ${if (hideBalances) "Rp••••" else IndonesianFormatters.formatRupiah(pt.incomeIdr, showPlusSign = true)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = incomeColor
                                )
                            }
                            if (showExpense) {
                                Text(
                                    text = "Keluar: ${if (hideBalances) "Rp••••" else IndonesianFormatters.formatRupiah(-pt.amountIdr)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = expenseColor
                                )
                            }
                        }
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty()) {
                                val slotW = size.width.toFloat() / points.size.toFloat()
                                val tapped = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                                selectedIdx = if (selectedIdx == tapped) -1 else tapped
                            }
                        }
                    }
            ) {
                if (points.isEmpty()) return@Canvas
                val chartH = size.height
                val slotW = size.width / points.size.toFloat()

                drawLine(
                    color = gridColor,
                    start = Offset(0f, chartH),
                    end = Offset(size.width, chartH),
                    strokeWidth = 1.dp.toPx()
                )

                points.forEachIndexed { idx, pt ->
                    val active = selectedIdx == -1 || selectedIdx == idx
                    if (seriesFilter == BarChartSeriesFilter.BOTH) {
                        val gap = 2.dp.toPx()
                        val subBarW = ((slotW * 0.72f - gap) / 2f).coerceIn(4.dp.toPx(), 14.dp.toPx())
                        val totalPairW = subBarW * 2f + gap
                        val pairLeft = idx * slotW + (slotW - totalPairW) / 2f

                        val incH = if (pt.incomeIdr > 0L) {
                            (chartH * (pt.incomeIdr.toFloat() / maxVal.toFloat())).coerceAtLeast(4.dp.toPx())
                        } else 2.dp.toPx()
                        drawRoundRect(
                            color = if (active) incomeColor else mutedIncomeColor,
                            topLeft = Offset(pairLeft, chartH - incH),
                            size = Size(subBarW, incH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )

                        val expH = if (pt.amountIdr > 0L) {
                            (chartH * (pt.amountIdr.toFloat() / maxVal.toFloat())).coerceAtLeast(4.dp.toPx())
                        } else 2.dp.toPx()
                        drawRoundRect(
                            color = if (active) expenseColor else mutedExpenseColor,
                            topLeft = Offset(pairLeft + subBarW + gap, chartH - expH),
                            size = Size(subBarW, expH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    } else {
                        val value = if (seriesFilter == BarChartSeriesFilter.INCOME) pt.incomeIdr else pt.amountIdr
                        val barW = (slotW * 0.56f).coerceIn(8.dp.toPx(), 26.dp.toPx())
                        val barH = if (value > 0L) {
                            (chartH * (value.toFloat() / maxVal.toFloat())).coerceAtLeast(4.dp.toPx())
                        } else 2.dp.toPx()
                        val left = idx * slotW + (slotW - barW) / 2f
                        val barFill = when (seriesFilter) {
                            BarChartSeriesFilter.INCOME -> if (active) incomeColor else mutedIncomeColor
                            else -> if (active) expenseColor else mutedExpenseColor
                        }
                        drawRoundRect(
                            color = barFill,
                            topLeft = Offset(left, chartH - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }

                // Garis rata-rata harian putus-putus
                if (showExpense && averageDailyExpenseIdr > 0L) {
                    val avgY = chartH - (chartH * (averageDailyExpenseIdr.toFloat() / maxVal.toFloat()))
                    drawLine(
                        color = expenseColor.copy(alpha = 0.7f),
                        start = Offset(0f, avgY),
                        end = Offset(size.width, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                }
                if (showIncome && averageDailyIncomeIdr > 0L) {
                    val avgY = chartH - (chartH * (averageDailyIncomeIdr.toFloat() / maxVal.toFloat()))
                    drawLine(
                        color = incomeColor.copy(alpha = 0.7f),
                        start = Offset(0f, avgY),
                        end = Offset(size.width, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }
            }

            if (points.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = points.first().shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val avgSummary = when (seriesFilter) {
                        BarChartSeriesFilter.INCOME ->
                            "Rata-rata masuk: ${if (hideBalances) "Rp•••" else IndonesianFormatters.formatRupiah(averageDailyIncomeIdr)}"
                        BarChartSeriesFilter.EXPENSE ->
                            "Rata-rata keluar: ${if (hideBalances) "Rp•••" else IndonesianFormatters.formatRupiah(averageDailyExpenseIdr)}"
                        BarChartSeriesFilter.BOTH ->
                            "Garis putus-putus = rata-rata harian"
                    }
                    Text(
                        text = avgSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (seriesFilter == BarChartSeriesFilter.EXPENSE) expenseColor else incomeColor
                    )
                    Text(
                        text = points.last().shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun compactRupiah(amountIdr: Long): String {
    return when {
        amountIdr >= 1_000_000_000L -> String.format(Locale("id", "ID"), "Rp%.1fM", amountIdr / 1_000_000_000f)
        amountIdr >= 1_000_000L -> String.format(Locale("id", "ID"), "Rp%.1fjt", amountIdr / 1_000_000f)
        amountIdr >= 1_000L -> String.format(Locale("id", "ID"), "Rp%.0frb", amountIdr / 1_000f)
        else -> "Rp$amountIdr"
    }
}
