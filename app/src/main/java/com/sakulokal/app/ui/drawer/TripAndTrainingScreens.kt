package com.sakulokal.app.ui.drawer

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.formatter.NominalPolarity
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.TripPlan
import com.sakulokal.app.service.ReceiptScannerHelper
import com.sakulokal.app.ui.components.BulkDeleteConfirmDialog
import com.sakulokal.app.ui.components.BulkSelectionActionBar
import com.sakulokal.app.ui.theme.RupiahVisualTransformation
import com.sakulokal.app.ui.theme.nominalColorForPolarity
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import com.sakulokal.app.ui.components.DompetKuPullToRefreshBox
import java.time.ZoneId

@Composable
fun ReceiptTrainingSectionCard(
    profiles: List<ReceiptTrainingProfile>,
    onSaveProfile: (ReceiptTrainingProfile) -> Unit,
    onDeleteProfiles: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    var showTrainerDialog by remember { mutableStateOf(false) }
    var merchantInput by remember { mutableStateOf("") }
    var correctAmountText by remember { mutableStateOf("") }
    var rawTextInput by remember { mutableStateOf("") }
    var isReadingImage by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isReadingImage = true
        statusNote = "Membaca teks struk contoh..."
        scope.launch {
            ReceiptScannerHelper.extractRawTextFromUri(context, uri)
                .onSuccess { text ->
                    rawTextInput = text
                    val draft = ReceiptScannerHelper.parseReceiptText(text, profiles)
                    if (merchantInput.isBlank() && draft.merchantName.isNotBlank()) {
                        merchantInput = draft.merchantName
                    }
                    if (correctAmountText.isBlank() && draft.amountIdr > 0L) {
                        correctAmountText = draft.amountIdr.toString()
                    }
                    statusNote = if (text.isNotBlank()) {
                        "Teks struk berhasil dibaca (${text.lines().size} baris). Pastikan nama toko & total benar, lalu klik Latih Scanner."
                    } else {
                        "Tidak ada teks terbaca dari gambar. Pastikan foto struk terang dan tajam."
                    }
                }
                .onFailure {
                    statusNote = "Gagal membaca gambar struk."
                }
            isReadingImage = false
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Data Latih Scan Struk (Offline)", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Unggah contoh struk (mis. Alfamart/Indomaret) beserta total belanjanya agar deteksi scan berikutnya belajar otomatis dan semakin akurat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    statusNote = null
                    showTrainerDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tambah Contoh Struk untuk Latih Scanner")
            }

            if (profiles.isEmpty()) {
                Text(
                    text = "Belum ada data latih tersimpan. Kamu juga bisa menyimpan koreksi langsung saat memindai struk.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                HorizontalDivider()
                profiles.forEach { profile ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.merchantKeyword,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val hintText = buildList {
                                if (profile.totalLabelHint.isNotBlank()) add("Label: \"${profile.totalLabelHint}\"")
                                if (profile.useNextLine) add("nominal di baris bawah")
                                add("${profile.sampleCount} contoh")
                            }.joinToString(" · ")
                            Text(
                                text = hintText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteProfiles(listOf(profile.id)) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus data latih")
                        }
                    }
                }
            }
        }
    }

    if (showTrainerDialog) {
        AlertDialog(
            onDismissRequest = { showTrainerDialog = false },
            title = { Text("Latih Scanner Struk") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { imagePicker.launch("image/*") },
                        enabled = !isReadingImage,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isReadingImage) "Membaca foto..." else "Pilih Foto Struk Contoh")
                    }
                    if (!statusNote.isNullOrBlank()) {
                        Text(
                            text = statusNote.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = merchantInput,
                        onValueChange = { merchantInput = it },
                        label = { Text("Nama Toko (mis. Alfamart)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = correctAmountText,
                        onValueChange = { correctAmountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Total Belanja yang Benar") },
                        visualTransformation = rupiahTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rawTextInput,
                        onValueChange = { rawTextInput = it },
                        label = { Text("Teks Struk (otomatis dari foto / tempel manual)") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val amt = correctAmountText.toLongOrNull() ?: 0L
                Button(
                    enabled = merchantInput.isNotBlank() && amt > 0L && rawTextInput.isNotBlank(),
                    onClick = {
                        val learned = ReceiptScannerHelper.learnProfileFromExample(
                            merchantName = merchantInput.trim(),
                            rawText = rawTextInput,
                            correctTotalIdr = amt
                        )
                        onSaveProfile(learned)
                        merchantInput = ""
                        correctAmountText = ""
                        rawTextInput = ""
                        statusNote = null
                        showTrainerDialog = false
                    }
                ) {
                    Text("Latih Scanner")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTrainerDialog = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerTripsScreen(
    trips: List<TripPlan>,
    tripLinks: Map<Long, Long>,
    transactions: List<TransactionWithDetails>,
    hideBalances: Boolean,
    onSaveTrip: (TripPlan) -> Unit,
    onDeleteTrips: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showEditor by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<TripPlan?>(null) }
    var expandedTripId by remember { mutableStateOf<Long?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val visibleIds = remember(trips) { trips.map { it.id }.toSet() }
    val activeSelectedIds = selectedIds.intersect(visibleIds)
    val isSelectionMode = activeSelectedIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) { selectedIds = emptySet() }

    fun mask(amount: Long): String =
        if (hideBalances) "Rp••••••" else IndonesianFormatters.formatRupiah(amount)

    val now = System.currentTimeMillis()
    val expenseColor = nominalColorForPolarity(NominalPolarity.NEGATIVE)

    DompetKuPullToRefreshBox(modifier = modifier) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isSelectionMode) {
            item(key = "trip_selection_bar") {
                BulkSelectionActionBar(
                    selectedCount = activeSelectedIds.size,
                    totalCount = visibleIds.size,
                    onClearSelection = { selectedIds = emptySet() },
                    onToggleSelectAll = {
                        selectedIds = if (activeSelectedIds.size == visibleIds.size) emptySet() else visibleIds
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
                            Icon(
                                Icons.Outlined.FlightTakeoff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text("Pengeluaran Liburan", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Atur jadwal liburan lengkap dengan tanggal dan jam. Semua pengeluaran di rentang waktu tersebut otomatis terhitung di sini dan tetap tercatat di menu Transaksi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                editingTrip = null
                                showEditor = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Jadwal Liburan")
                        }
                    }
                }
            }
        }

        if (trips.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Belum ada jadwal liburan", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Tambahkan rencana liburan untuk melacak tiket, hotel, dan belanja selama perjalanan secara otomatis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(trips, key = { "trip_${it.id}" }) { trip ->
                val matchedTx = remember(transactions, trip, tripLinks) {
                    transactions.filter { twd ->
                        val tx = twd.transaction
                        tx.type == TransactionType.EXPENSE &&
                            (tx.occurredAt in trip.startAtMillis..trip.endAtMillis || tripLinks[tx.id] == trip.id)
                    }.sortedByDescending { it.transaction.occurredAt }
                }
                val totalSpent = remember(matchedTx) {
                    matchedTx.sumOf { it.transaction.amountIdr + it.transaction.interestOrFeeIdr }
                }
                val statusLabel = when {
                    now < trip.startAtMillis -> "Akan Datang"
                    now in trip.startAtMillis..trip.endAtMillis -> "Sedang Berlangsung"
                    else -> "Selesai"
                }
                val isSelected = trip.id in activeSelectedIds
                val isExpanded = expandedTripId == trip.id
                val toggleSelect = {
                    selectedIds = if (isSelected) selectedIds - trip.id else selectedIds + trip.id
                }

                Card(
                    colors = if (isSelected) {
                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f))
                    } else {
                        CardDefaults.cardColors()
                    },
                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (isSelectionMode) toggleSelect()
                                else expandedTripId = if (isExpanded) null else trip.id
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                toggleSelect()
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = trip.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (statusLabel == "Sedang Berlangsung") {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${IndonesianFormatters.formatDateTime(trip.startAtMillis)} — ${IndonesianFormatters.formatDateTime(trip.endAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelectionMode) {
                                Checkbox(checked = isSelected, onCheckedChange = null)
                            } else {
                                Row {
                                    IconButton(onClick = {
                                        editingTrip = trip
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Ubah jadwal")
                                    }
                                    IconButton(onClick = { onDeleteTrips(listOf(trip.id)) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus jadwal")
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Terpakai (${matchedTx.size} transaksi)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = mask(totalSpent),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = expenseColor
                            )
                        }

                        if (trip.budgetIdr > 0L) {
                            val ratio = (totalSpent.toFloat() / trip.budgetIdr.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                color = if (totalSpent > trip.budgetIdr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Anggaran ${mask(trip.budgetIdr)} · Sisa ${mask((trip.budgetIdr - totalSpent).coerceAtLeast(0L))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isExpanded) {
                            HorizontalDivider()
                            if (matchedTx.isEmpty()) {
                                Text(
                                    text = "Belum ada pengeluaran yang masuk ke jadwal liburan ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                matchedTx.forEach { twd ->
                                    val tx = twd.transaction
                                    val isAuto = tx.occurredAt in trip.startAtMillis..trip.endAtMillis
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = twd.category?.name ?: tx.note.ifBlank { "Pengeluaran" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${IndonesianFormatters.formatDateTime(tx.occurredAt)} · ${if (isAuto) "Otomatis (Tanggal)" else "Ditautkan Manual"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = mask(tx.amountIdr + tx.interestOrFeeIdr),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = expenseColor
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
    }

    if (showEditor) {
        TripEditorDialog(
            initialTrip = editingTrip,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveTrip(it)
                showEditor = false
            }
        )
    }

    if (showBulkDeleteConfirm && activeSelectedIds.isNotEmpty()) {
        BulkDeleteConfirmDialog(
            title = "Hapus ${activeSelectedIds.size} Jadwal Liburan?",
            message = "Jadwal liburan yang dipilih akan dihapus. Transaksi di riwayat utama tetap aman.",
            onDismiss = { showBulkDeleteConfirm = false },
            onConfirm = {
                onDeleteTrips(activeSelectedIds.toList())
                selectedIds = emptySet()
                showBulkDeleteConfirm = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripEditorDialog(
    initialTrip: TripPlan?,
    onDismiss: () -> Unit,
    onSave: (TripPlan) -> Unit
) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val rupiahTransformation = remember { RupiahVisualTransformation() }

    val initStart = remember(initialTrip) {
        Instant.ofEpochMilli(initialTrip?.startAtMillis ?: System.currentTimeMillis()).atZone(zone)
    }
    val initEnd = remember(initialTrip) {
        Instant.ofEpochMilli(initialTrip?.endAtMillis ?: (System.currentTimeMillis() + 3L * 86_400_000L)).atZone(zone)
    }

    var name by remember { mutableStateOf(initialTrip?.name.orEmpty()) }
    var budgetText by remember { mutableStateOf(initialTrip?.budgetIdr?.takeIf { it > 0L }?.toString().orEmpty()) }
    var note by remember { mutableStateOf(initialTrip?.note.orEmpty()) }

    var startDateMillis by remember { mutableLongStateOf(initStart.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()) }
    var startHour by remember { mutableIntStateOf(initStart.hour) }
    var startMinute by remember { mutableIntStateOf(initStart.minute) }

    var endDateMillis by remember { mutableLongStateOf(initEnd.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()) }
    var endHour by remember { mutableIntStateOf(if (initialTrip == null) 23 else initEnd.hour) }
    var endMinute by remember { mutableIntStateOf(if (initialTrip == null) 59 else initEnd.minute) }

    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    fun combineDateAndTime(dateMillis: Long, hour: Int, minute: Int): Long {
        val date: LocalDate = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
        return date.atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))).atZone(zone).toInstant().toEpochMilli()
    }

    val startCombined = combineDateAndTime(startDateMillis, startHour, startMinute)
    val endCombined = combineDateAndTime(endDateMillis, endHour, endMinute)
    val isRangeValid = endCombined >= startCombined

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTrip == null) "Tambah Jadwal Liburan" else "Ubah Jadwal Liburan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Liburan (mis. Bali Akhir Tahun)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Mulai Berangkat", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pickingStartDate = true },
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(IndonesianFormatters.formatDate(startDateMillis), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m -> startHour = h; startMinute = m }, startHour, startMinute, true).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("%02d:%02d".format(startHour, startMinute))
                    }
                }
                Text("Selesai / Pulang", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pickingEndDate = true },
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(IndonesianFormatters.formatDate(endDateMillis), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m -> endHour = h; endMinute = m }, endHour, endMinute, true).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("%02d:%02d".format(endHour, endMinute))
                    }
                }
                if (!isRangeValid) {
                    Text(
                        text = "Waktu selesai harus sama atau setelah waktu mulai.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Anggaran Liburan (opsional)") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && isRangeValid,
                onClick = {
                    onSave(
                        TripPlan(
                            id = initialTrip?.id ?: 0L,
                            name = name.trim(),
                            startAtMillis = startCombined,
                            endAtMillis = endCombined,
                            budgetIdr = budgetText.toLongOrNull() ?: 0L,
                            note = note.trim(),
                            createdAt = initialTrip?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (pickingStartDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDateMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { startDateMillis = it }
                    pickingStartDate = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endDateMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let { endDateMillis = it }
                    pickingEndDate = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }
}
