package com.sakulokal.app.ui.transactions

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.sakulokal.app.domain.calculator.MiniCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.CustomIntervalUnit
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.TripPlan
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.usecase.RecurringInputConfig
import com.sakulokal.app.service.ReceiptScannerHelper
import com.sakulokal.app.service.ScannedReceiptDraft
import com.sakulokal.app.ui.components.CategoryDeleteConfirmDialog
import com.sakulokal.app.ui.components.CategoryEditorDialog
import com.sakulokal.app.ui.theme.CategoryIconCatalog
import com.sakulokal.app.ui.theme.RupiahVisualTransformation
import kotlinx.coroutines.launch
import java.io.File

private data class DraftSplitRow(
    val categoryId: Long,
    val amountText: String,
    val note: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickTransactionSheet(
    wallets: List<Wallet>,
    categories: List<Category>,
    defaultWalletId: Long?,
    initialTransaction: TransactionWithDetails? = null,
    initialType: TransactionType = TransactionType.EXPENSE,
    initialCategoryId: Long? = null,
    initialDestWalletId: Long? = null,
    initialIsRecurring: Boolean = false,
    openReceiptScanOnStart: Boolean = false,
    trips: List<TripPlan> = emptyList(),
    initialTripId: Long? = null,
    onDismiss: () -> Unit,
    onSaveCustomCategory: (Category, (Long) -> Unit) -> Unit,
    onDeleteCategory: (Long, String) -> Unit,
    onSaveReceiptTraining: (ReceiptTrainingProfile) -> Unit = {},
    onSave: (Transaction, RecurringInputConfig?, Long?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val rupiahTransformation = remember { RupiahVisualTransformation() }
    val existing = initialTransaction?.transaction
    val isEditing = existing != null

    var selectedType by remember(existing?.id) {
        mutableStateOf(
            when (existing?.type) {
                TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.TRANSFER -> existing.type
                else -> initialType
            }
        )
    }

    var amountExpression by remember(existing?.id) {
        mutableStateOf(existing?.amountIdr?.toString() ?: "")
    }
    var transferFeeText by remember(existing?.id) {
        mutableStateOf(existing?.interestOrFeeIdr?.takeIf { it > 0L }?.toString() ?: "")
    }

    var sourceWalletId by remember(existing?.id) {
        mutableLongStateOf(existing?.sourceWalletId ?: defaultWalletId ?: wallets.firstOrNull()?.id ?: 0L)
    }
    var destinationWalletId by remember(existing?.id) {
        mutableStateOf(
            existing?.destinationWalletId
                ?: initialDestWalletId
                ?: wallets.firstOrNull { it.id != sourceWalletId }?.id
        )
    }

    val parentCategories = remember(categories, selectedType) {
        val targetKind = if (selectedType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        categories.filter { it.parentId == null && it.kind == targetKind }
    }

    var selectedCategoryId by remember(existing?.id) {
        mutableStateOf(
            existing?.categoryId
                ?: initialCategoryId?.let { id ->
                    val target = categories.firstOrNull { it.id == id }
                    target?.parentId ?: target?.id
                }
                ?: parentCategories.firstOrNull()?.id
        )
    }
    var selectedSubCategoryId by remember(existing?.id) {
        mutableStateOf(
            existing?.subCategoryId
                ?: initialCategoryId?.let { id ->
                    categories.firstOrNull { it.id == id && it.parentId != null }?.id
                }
        )
    }

    val activeParent = remember(parentCategories, selectedCategoryId) {
        parentCategories.firstOrNull { it.id == selectedCategoryId } ?: parentCategories.firstOrNull()
    }

    val subCategoriesForSelected = remember(categories, activeParent?.id) {
        if (activeParent == null) emptyList()
        else categories.filter { it.parentId == activeParent.id }
    }

    val activeSubCategoryId = remember(subCategoriesForSelected, selectedSubCategoryId) {
        subCategoriesForSelected.firstOrNull { it.id == selectedSubCategoryId }?.id
    }

    var occurredAtMillis by remember(existing?.id) {
        mutableLongStateOf(existing?.occurredAt ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var isRecurring by remember(existing?.id, initialIsRecurring) {
        mutableStateOf(if (isEditing) false else initialIsRecurring)
    }
    var recurringFrequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var customIntervalValueText by remember { mutableStateOf("2") }
    var customIntervalUnit by remember { mutableStateOf(CustomIntervalUnit.WEEKS) }
    var selectedTripId by remember(existing?.id, initialTripId) {
        mutableStateOf(initialTripId)
    }
    var linkToTripChecked by remember(existing?.id, initialTripId) {
        mutableStateOf(initialTripId != null && initialTripId > 0L)
    }

    var merchantName by remember(existing?.id) {
        mutableStateOf(if (existing?.type == TransactionType.TRANSFER) existing.merchantName else "")
    }
    var note by remember(existing?.id) {
        mutableStateOf(
            if (existing != null) {
                existing.note.ifBlank {
                    if (existing.type != TransactionType.TRANSFER) existing.merchantName else ""
                }
            } else {
                ""
            }
        )
    }
    var receiptCode by remember(existing?.id) { mutableStateOf(existing?.receiptCode ?: "") }
    var inputSource by remember(existing?.id) { mutableStateOf(existing?.inputSource ?: InputSource.MANUAL) }

    var isSplitEnabled by remember(existing?.id) {
        mutableStateOf(existing?.splits?.isNotEmpty() == true)
    }
    val splitRows = remember(existing?.id) {
        mutableStateListOf<DraftSplitRow>().apply {
            if (existing?.splits?.isNotEmpty() == true) {
                existing.splits.forEach {
                    add(DraftSplitRow(it.categoryId, it.amountIdr.toString(), it.note))
                }
            }
        }
    }

    // State Pemindai Struk & Tinjau Manual
    var showScanSourcePicker by remember { mutableStateOf(openReceiptScanOnStart && !isEditing && selectedType == TransactionType.EXPENSE) }
    var pendingScanDraft by remember { mutableStateOf<ScannedReceiptDraft?>(null) }
    var scanMerchantReview by remember { mutableStateOf("") }
    var scanAmountReview by remember { mutableStateOf("") }
    var scanCodeReview by remember { mutableStateOf("") }
    var scanDateReview by remember { mutableStateOf<Long?>(null) }
    var saveAsTrainingSample by remember { mutableStateOf(true) }
    var isScanning by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // State Tambah / Ubah / Hapus Kategori & Sub-Kategori
    var customCategoryParentId by remember { mutableStateOf<Long?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingCategoryTarget by remember { mutableStateOf<Category?>(null) }
    var deletingCategoryTarget by remember { mutableStateOf<Category?>(null) }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun handleScannedImageUri(uri: Uri) {
        isScanning = true
        scope.launch {
            val result = ReceiptScannerHelper.parseReceiptFromUri(context, uri)
            isScanning = false
            result.onSuccess { draft ->
                pendingScanDraft = draft
                scanMerchantReview = draft.merchantName
                scanAmountReview = if (draft.amountIdr > 0L) draft.amountIdr.toString() else ""
                scanCodeReview = draft.receiptCode.orEmpty()
                scanDateReview = draft.occurredAtMillis
            }.onFailure {
                errorMessage = "Gagal membaca gambar struk. Coba foto ulang di tempat terang."
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) handleScannedImageUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            handleScannedImageUri(uri)
        }
    }

    fun launchCameraCapture() {
        val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val photoFile = File(receiptsDir, "struk_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            errorMessage = "Izin kamera ditolak. Anda masih bisa memilih foto struk dari galeri."
        }
    }

    fun requestCameraOrLaunch() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) launchCameraCapture()
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val formattedLiveDisplay = remember(amountExpression) {
        MiniCalculator.formatLiveExpressionDisplay(amountExpression)
    }
    val evaluatedAmount = remember(amountExpression) {
        MiniCalculator.evaluateToLong(amountExpression)
    }
    val hasOperatorInExpression = remember(amountExpression) {
        amountExpression.any { it in charArrayOf('+', '-', '*', '/', '×', '÷') }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isEditing) "Ubah Transaksi" else "Catat Transaksi",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Ikuti langkah mudah dari atas ke bawah",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            // 1. Pilih Tipe Transaksi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val types = listOf(
                    Triple(TransactionType.EXPENSE, "Pengeluaran", Icons.Outlined.ArrowUpward),
                    Triple(TransactionType.INCOME, "Pemasukan", Icons.Outlined.ArrowDownward),
                    Triple(TransactionType.TRANSFER, "Transfer", Icons.Outlined.SwapHoriz)
                )
                types.forEach { (type, label, icon) ->
                    val selected = selectedType == type
                    Surface(
                        onClick = {
                            selectedType = type
                            if (type != TransactionType.EXPENSE) isSplitEnabled = false
                            val nextKind = if (type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                            val firstParent = categories.firstOrNull { it.parentId == null && it.kind == nextKind }
                            selectedCategoryId = firstParent?.id
                            selectedSubCategoryId = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Scan Struk Pembayaran (khusus Pengeluaran)
            AnimatedVisibility(
                visible = selectedType == TransactionType.EXPENSE,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = { showScanSourcePicker = !showScanSourcePicker },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isScanning) "Membaca struk..." else "Scan Struk Pembayaran")
                    }

                    AnimatedVisibility(visible = showScanSourcePicker) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { requestCameraOrLaunch() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kamera")
                            }
                            OutlinedButton(
                                onClick = { galleryLauncher.launch("image/*") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Galeri")
                            }
                        }
                    }

                    // Panel Periksa Manual Hasil Scan Struk
                    pendingScanDraft?.let { scan ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Periksa Hasil Scan Struk",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Text(
                                    text = "Pastikan nama toko dan nominal di bawah ini sudah benar sebelum diterapkan.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = scanMerchantReview,
                                    onValueChange = { scanMerchantReview = it },
                                    label = { Text("Nama Toko / Merchant") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = scanAmountReview,
                                    onValueChange = { scanAmountReview = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Total Struk") },
                                    visualTransformation = rupiahTransformation,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = scanCodeReview,
                                    onValueChange = { scanCodeReview = it },
                                    label = { Text("Kode Struk (opsional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (scan.confidenceNote.isNotBlank()) {
                                    Text(
                                        text = scan.confidenceNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { saveAsTrainingSample = !saveAsTrainingSample },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = saveAsTrainingSample,
                                        onCheckedChange = { saveAsTrainingSample = it }
                                    )
                                    Text(
                                        text = "Simpan sebagai data latih struk toko ini agar scan berikutnya lebih akurat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(
                                        onClick = { pendingScanDraft = null },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Abaikan")
                                    }
                                    Button(
                                        onClick = {
                                            val scannedMerchant = scanMerchantReview.trim()
                                            val correctedAmt = scanAmountReview.toLongOrNull() ?: 0L
                                            if (saveAsTrainingSample && scan.rawText.isNotBlank() && scannedMerchant.isNotBlank() && correctedAmt > 0L) {
                                                val learned = ReceiptScannerHelper.learnProfileFromExample(
                                                    merchantName = scannedMerchant,
                                                    rawText = scan.rawText,
                                                    correctTotalIdr = correctedAmt
                                                )
                                                onSaveReceiptTraining(learned)
                                            }
                                            if (scannedMerchant.isNotBlank()) {
                                                note = if (note.isBlank()) scannedMerchant else "$scannedMerchant · ${note.trim()}"
                                            }
                                            if (scanAmountReview.isNotBlank()) amountExpression = scanAmountReview
                                            if (scanCodeReview.isNotBlank()) receiptCode = scanCodeReview.trim()
                                            scanDateReview?.let { occurredAtMillis = it }
                                            inputSource = InputSource.OCR
                                            pendingScanDraft = null
                                            showScanSourcePicker = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Data Benar, Terapkan")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Tampilan Kalkulator Nominal dengan Rp Langsung di Input Utama
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Nominal Transaksi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formattedLiveDisplay,
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (amountExpression.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (hasOperatorInExpression && evaluatedAmount.isSuccess) {
                                TextButton(
                                    onClick = {
                                        amountExpression = evaluatedAmount.getOrNull()?.toString().orEmpty()
                                    }
                                ) {
                                    Text("= Hitung")
                                }
                            }
                        }
                    }

                    // Papan Tombol Kalkulator yang mudah dibaca & ditekan
                    val keypadRows = listOf(
                        listOf("7", "8", "9", "÷"),
                        listOf("4", "5", "6", "×"),
                        listOf("1", "2", "3", "-"),
                        listOf("0", "000", "⌫", "+")
                    )

                    fun appendKey(key: String) {
                        errorMessage = null
                        when (key) {
                            "C" -> amountExpression = ""
                            "⌫" -> if (amountExpression.isNotEmpty()) {
                                amountExpression = amountExpression.dropLast(1)
                            }
                            "=" -> {
                                evaluatedAmount.getOrNull()?.let { result ->
                                    amountExpression = result.toString()
                                }
                            }
                            "+", "-", "×", "÷" -> {
                                val opChar = when (key) {
                                    "×" -> '*'
                                    "÷" -> '/'
                                    else -> key.first()
                                }
                                if (amountExpression.isNotEmpty()) {
                                    val last = amountExpression.last()
                                    amountExpression = if (last in charArrayOf('+', '-', '*', '/')) {
                                        amountExpression.dropLast(1) + opChar
                                    } else {
                                        amountExpression + opChar
                                    }
                                }
                            }
                            "000" -> {
                                if (amountExpression.isNotEmpty() && amountExpression.last().isDigit()) {
                                    amountExpression += "000"
                                }
                            }
                            else -> {
                                amountExpression = if (amountExpression == "0") key else amountExpression + key
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        keypadRows.forEach { rowKeys ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowKeys.forEach { key ->
                                    val isOperator = key in listOf("+", "-", "×", "÷")
                                    val isBackspace = key == "⌫"
                                    Surface(
                                        onClick = { appendKey(key) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = when {
                                            isOperator -> MaterialTheme.colorScheme.primaryContainer
                                            isBackspace -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                            else -> MaterialTheme.colorScheme.surface
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isBackspace) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                                    contentDescription = "Hapus digit",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            } else {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isOperator) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { appendKey("C") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Hapus (C)")
                            }
                            Button(
                                onClick = { appendKey("=") },
                                enabled = hasOperatorInExpression && evaluatedAmount.isSuccess,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("= Selesai Hitung")
                            }
                        }
                    }
                }
            }

            // 4. Pilihan Dompet (Sumber & Tujuan + Biaya Admin Opsional)
            Text(
                text = if (selectedType == TransactionType.TRANSFER) "Dari Dompet" else "Dompet",
                style = MaterialTheme.typography.titleMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { wallet ->
                    val selected = sourceWalletId == wallet.id
                    FilterChip(
                        selected = selected,
                        onClick = {
                            sourceWalletId = wallet.id
                            if (destinationWalletId == wallet.id) {
                                destinationWalletId = wallets.firstOrNull { it.id != wallet.id }?.id
                            }
                        },
                        leadingIcon = {
                            com.sakulokal.app.ui.components.WalletBrandBadge(
                                wallet = wallet,
                                size = 20.dp
                            )
                        },
                        label = {
                            Text("${wallet.name} (${IndonesianFormatters.formatRupiah(wallet.balanceIdr)})")
                        }
                    )
                }
            }

            if (selectedType == TransactionType.TRANSFER) {
                Text("Ke Dompet Tujuan", style = MaterialTheme.typography.titleMedium)
                val destOptions = wallets.filter { it.id != sourceWalletId }
                if (destOptions.isEmpty()) {
                    Text(
                        text = "Tambahkan minimal 2 dompet di menu Dompet agar dapat melakukan transfer antardompet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        destOptions.forEach { wallet ->
                            FilterChip(
                                selected = destinationWalletId == wallet.id,
                                onClick = { destinationWalletId = wallet.id },
                                leadingIcon = {
                                    com.sakulokal.app.ui.components.WalletBrandBadge(
                                        wallet = wallet,
                                        size = 20.dp
                                    )
                                },
                                label = { Text(wallet.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = transferFeeText,
                    onValueChange = { transferFeeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Biaya Admin Transfer (opsional)") },
                    visualTransformation = rupiahTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 5. Dropdown Kategori & Sub-Kategori (Dipisah Pengeluaran vs Pemasukan)
            if (selectedType != TransactionType.TRANSFER) {
                val isIncomeKind = selectedType == TransactionType.INCOME
                val kindBadgeBg = if (isIncomeKind) Color(0xFFECFDF5) else Color(0xFFFFF1F2)
                val kindBadgeFg = if (isIncomeKind) Color(0xFF047857) else Color(0xFFBE123C)
                val kindLabel = if (isIncomeKind) "Pemasukan" else "Pengeluaran"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Kategori", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = kindBadgeBg
                        ) {
                            Text(
                                text = kindLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = kindBadgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            customCategoryParentId = null
                            showAddCategoryDialog = true
                        }
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kategori Baru")
                    }
                }

                if (selectedType == TransactionType.EXPENSE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pecah ke beberapa kategori (Split)", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = isSplitEnabled,
                            onCheckedChange = { enabled ->
                                isSplitEnabled = enabled
                                if (enabled && splitRows.isEmpty()) {
                                    val firstCatId = parentCategories.firstOrNull()?.id ?: 1L
                                    splitRows.add(DraftSplitRow(firstCatId, "", ""))
                                    splitRows.add(DraftSplitRow(firstCatId, "", ""))
                                }
                            }
                        )
                    }
                }

                if (!isSplitEnabled) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryDropdownField(
                                label = if (isIncomeKind) "Kategori Pemasukan" else "Kategori Pengeluaran",
                                placeholder = "Pilih kategori ${kindLabel.lowercase()}...",
                                options = parentCategories,
                                selectedId = activeParent?.id,
                                onSelect = { nextId ->
                                    selectedCategoryId = nextId
                                    selectedSubCategoryId = null
                                },
                                onEditItem = { cat -> editingCategoryTarget = cat },
                                onDeleteItem = { cat -> deletingCategoryTarget = cat }
                            )

                            CategoryDropdownField(
                                label = if (activeParent != null) {
                                    "Sub-Kategori ${activeParent.name} (Opsional)"
                                } else {
                                    "Sub-Kategori (Opsional)"
                                },
                                placeholder = if (activeParent == null) {
                                    "Pilih kategori utama dahulu"
                                } else {
                                    "Hanya Kategori Utama (Tanpa Sub-Kategori)"
                                },
                                allowEmptyOptionLabel = "Hanya Kategori Utama (Tanpa Sub-Kategori)",
                                options = subCategoriesForSelected,
                                selectedId = activeSubCategoryId,
                                enabled = activeParent != null,
                                trailingActionLabel = if (activeParent != null) "Sub-Kategori" else null,
                                onTrailingActionClick = {
                                    customCategoryParentId = activeParent?.id
                                    showAddCategoryDialog = true
                                },
                                onSelect = { nextSubId ->
                                    selectedSubCategoryId = nextSubId
                                },
                                onEditItem = { sub -> editingCategoryTarget = sub },
                                onDeleteItem = { sub -> deletingCategoryTarget = sub }
                            )
                        }
                    }
                } else {
                    splitRows.forEachIndexed { index, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = row.amountText,
                                onValueChange = { value ->
                                    splitRows[index] = row.copy(amountText = value.filter { it.isDigit() })
                                },
                                label = { Text("Pecahan #${index + 1}") },
                                visualTransformation = rupiahTransformation,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val available = parentCategories.ifEmpty { categories.filter { it.kind == CategoryKind.EXPENSE } }
                                    val currentIdx = available.indexOfFirst { it.id == row.categoryId }
                                    val next = available.getOrNull((currentIdx + 1) % available.size.coerceAtLeast(1))
                                    if (next != null) {
                                        splitRows[index] = row.copy(categoryId = next.id)
                                    }
                                }
                            ) {
                                Text(categories.find { it.id == row.categoryId }?.name ?: "Kategori")
                            }
                            if (splitRows.size > 2) {
                                IconButton(onClick = { splitRows.removeAt(index) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus pecahan")
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            val firstCatId = parentCategories.firstOrNull()?.id ?: 1L
                            splitRows.add(DraftSplitRow(firstCatId, "", ""))
                        }
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Tambah Pecahan")
                    }
                }
            }

            // 6. Pilih Tanggal dari Komponen Kalender
            Surface(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Tanggal Transaksi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = IndonesianFormatters.formatDate(occurredAtMillis),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Pilih Kalender",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // 7. Toggle Checkbox Transaksi Berulang (hanya untuk transaksi baru)
            if (!isEditing) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isRecurring = !isRecurring },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Repeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text("Transaksi Berulang?", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Aktifkan untuk gaji, sewa rumah, atau tagihan rutin",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Checkbox(
                                checked = isRecurring,
                                onCheckedChange = { isRecurring = it }
                            )
                        }

                        AnimatedVisibility(visible = isRecurring) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Ulangi setiap:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        RecurrenceFrequency.DAILY to "Per Hari",
                                        RecurrenceFrequency.WEEKLY to "Per Minggu",
                                        RecurrenceFrequency.MONTHLY to "Per Bulan",
                                        RecurrenceFrequency.YEARLY to "Per Tahun",
                                        RecurrenceFrequency.CUSTOM to "Custom"
                                    ).forEach { (freq, label) ->
                                        FilterChip(
                                            selected = recurringFrequency == freq,
                                            onClick = { recurringFrequency = freq },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = recurringFrequency == RecurrenceFrequency.CUSTOM) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = customIntervalValueText,
                                            onValueChange = {
                                                customIntervalValueText = it.filter { ch -> ch.isDigit() }.take(3)
                                            },
                                            label = { Text("Setiap") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.width(100.dp)
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            listOf(
                                                CustomIntervalUnit.DAYS to "Hari",
                                                CustomIntervalUnit.WEEKS to "Minggu",
                                                CustomIntervalUnit.MONTHS to "Bulan",
                                                CustomIntervalUnit.YEARS to "Tahun"
                                            ).forEach { (unit, label) ->
                                                FilterChip(
                                                    selected = customIntervalUnit == unit,
                                                    onClick = { customIntervalUnit = unit },
                                                    label = { Text(label) }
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

            // 7b. Pengeluaran Liburan (otomatis jika tanggal+jam di dalam jadwal, atau opsi manual jika ada liburan mendatang)
            if (selectedType == TransactionType.EXPENSE && trips.isNotEmpty()) {
                val nowMillis = System.currentTimeMillis()
                val autoMatchedTrip = remember(trips, occurredAtMillis) {
                    trips.firstOrNull { occurredAtMillis in it.startAtMillis..it.endAtMillis }
                }
                val upcomingTrips = remember(trips, nowMillis) {
                    trips.filter { it.endAtMillis >= nowMillis }.sortedBy { it.startAtMillis }
                }

                if (autoMatchedTrip != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.FlightTakeoff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Otomatis masuk ke liburan: ${autoMatchedTrip.name}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Transaksi ini tetap tercatat normal di menu Transaksi.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (upcomingTrips.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = !linkToTripChecked
                                        linkToTripChecked = next
                                        selectedTripId = if (next) selectedTripId ?: upcomingTrips.first().id else null
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Outlined.FlightTakeoff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = "Masuk ke Anggaran Liburan?",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Untuk tiket/hotel yang dibayar di luar tanggal liburan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = linkToTripChecked,
                                    onCheckedChange = { checked ->
                                        linkToTripChecked = checked
                                        selectedTripId = if (checked) selectedTripId ?: upcomingTrips.first().id else null
                                    }
                                )
                            }
                            if (linkToTripChecked && upcomingTrips.size > 1) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    upcomingTrips.forEach { trip ->
                                        FilterChip(
                                            selected = (selectedTripId ?: upcomingTrips.first().id) == trip.id,
                                            onClick = { selectedTripId = trip.id },
                                            label = { Text(trip.name) }
                                        )
                                    }
                                }
                            } else if (linkToTripChecked && upcomingTrips.size == 1) {
                                Text(
                                    text = "Akan dimasukkan ke: ${upcomingTrips.first().name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // 8. Keterangan Opsional (Nama Toko/Judul dihilangkan untuk Pengeluaran & Pemasukan)
            if (selectedType == TransactionType.TRANSFER) {
                OutlinedTextField(
                    value = merchantName,
                    onValueChange = { merchantName = it },
                    label = { Text("Judul Transfer (opsional, misal: Top Up GoPay)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Keterangan (opsional)") },
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = {
                    val amount = evaluatedAmount.getOrElse {
                        errorMessage = it.message ?: "Nominal tidak valid"
                        return@Button
                    }
                    if (amount <= 0L) {
                        errorMessage = "Nominal harus lebih dari Rp0"
                        return@Button
                    }
                    if (selectedType == TransactionType.TRANSFER &&
                        (destinationWalletId == null || destinationWalletId == sourceWalletId)
                    ) {
                        errorMessage = "Pilih dompet tujuan yang berbeda dari dompet asal"
                        return@Button
                    }
                    val splits = if (isSplitEnabled && selectedType == TransactionType.EXPENSE) {
                        val parsed = splitRows.mapNotNull { row ->
                            val value = row.amountText.toLongOrNull() ?: 0L
                            if (value <= 0L) null
                            else TransactionSplit(
                                categoryId = row.categoryId,
                                amountIdr = value,
                                note = row.note
                            )
                        }
                        if (parsed.sumOf { it.amountIdr } != amount) {
                            errorMessage = "Total pecahan split harus sama dengan ${IndonesianFormatters.formatRupiah(amount)}"
                            return@Button
                        }
                        parsed
                    } else {
                        emptyList()
                    }

                    val feeIdr = if (selectedType == TransactionType.TRANSFER) {
                        transferFeeText.toLongOrNull() ?: 0L
                    } else {
                        existing?.interestOrFeeIdr ?: 0L
                    }

                    val cleanMerchantTitle = if (selectedType == TransactionType.TRANSFER) merchantName.trim() else ""
                    val recurringConfig = if (!isEditing && isRecurring) {
                        val fallbackTitle = cleanMerchantTitle.ifBlank {
                            note.trim().ifBlank {
                                categories.find { it.id == activeSubCategoryId }?.name
                                    ?: categories.find { it.id == activeParent?.id }?.name
                                    ?: if (selectedType == TransactionType.TRANSFER) "Transfer Rutin" else "Transaksi Berulang"
                            }
                        }
                        RecurringInputConfig(
                            title = fallbackTitle,
                            frequency = recurringFrequency,
                            customIntervalValue = (customIntervalValueText.toIntOrNull() ?: 1).coerceAtLeast(1),
                            customIntervalUnit = customIntervalUnit
                        )
                    } else {
                        null
                    }

                    val resolvedTripLinkId: Long? = if (selectedType == TransactionType.EXPENSE) {
                        val autoMatched = trips.firstOrNull { occurredAtMillis in it.startAtMillis..it.endAtMillis }
                        val upcoming = trips.filter { it.endAtMillis >= System.currentTimeMillis() }
                        when {
                            autoMatched != null -> null // otomatis dihitung dari rentang tanggal+jam
                            linkToTripChecked && upcoming.isNotEmpty() -> selectedTripId ?: upcoming.first().id
                            else -> null
                        }
                    } else {
                        null
                    }

                    onSave(
                        Transaction(
                            id = existing?.id ?: 0L,
                            type = selectedType,
                            amountIdr = amount,
                            interestOrFeeIdr = feeIdr,
                            sourceWalletId = sourceWalletId,
                            destinationWalletId = if (selectedType == TransactionType.TRANSFER) destinationWalletId else null,
                            categoryId = if (!isSplitEnabled && selectedType != TransactionType.TRANSFER) activeParent?.id else null,
                            subCategoryId = if (!isSplitEnabled && selectedType != TransactionType.TRANSFER) activeSubCategoryId else null,
                            occurredAt = occurredAtMillis,
                            merchantName = cleanMerchantTitle,
                            note = note.trim(),
                            tags = existing?.tags ?: emptyList(),
                            receiptCode = receiptCode.trim().ifBlank { null },
                            inputSource = inputSource,
                            isDraft = existing?.isDraft ?: false,
                            isVerified = existing?.isVerified ?: true,
                            splits = splits,
                            createdAt = existing?.createdAt ?: System.currentTimeMillis()
                        ),
                        recurringConfig,
                        resolvedTripLinkId
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(if (isEditing) "Simpan Perubahan" else "Simpan Transaksi")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selected ->
                            occurredAtMillis = selected
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showAddCategoryDialog || editingCategoryTarget != null) {
        val editTarget = editingCategoryTarget
        val parentCat = if (editTarget != null) {
            editTarget.parentId?.let { pid -> categories.find { it.id == pid } }
        } else {
            categories.find { it.id == customCategoryParentId }
        }
        CategoryEditorDialog(
            kind = editTarget?.kind ?: if (selectedType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE,
            parentCategory = parentCat,
            initialCategory = editTarget,
            onDismiss = {
                showAddCategoryDialog = false
                editingCategoryTarget = null
            },
            onSave = { savedCategory ->
                onSaveCustomCategory(savedCategory) { savedId ->
                    if (editTarget == null) {
                        if (savedCategory.parentId == null) {
                            selectedCategoryId = savedId
                            selectedSubCategoryId = null
                        } else {
                            selectedCategoryId = savedCategory.parentId
                            selectedSubCategoryId = savedId
                        }
                    }
                }
                showAddCategoryDialog = false
                editingCategoryTarget = null
            }
        )
    }

    deletingCategoryTarget?.let { target ->
        val subCount = if (target.parentId == null) {
            categories.count { it.parentId == target.id }
        } else {
            0
        }
        CategoryDeleteConfirmDialog(
            category = target,
            subCategoryCount = subCount,
            onDismiss = { deletingCategoryTarget = null },
            onConfirm = {
                onDeleteCategory(target.id, target.name)
                if (selectedSubCategoryId == target.id) {
                    selectedSubCategoryId = null
                }
                if (selectedCategoryId == target.id) {
                    val remainingParents = parentCategories.filter { it.id != target.id }
                    selectedCategoryId = remainingParents.firstOrNull()?.id
                    selectedSubCategoryId = null
                }
                deletingCategoryTarget = null
            }
        )
    }
}

@Composable
private fun CategoryDropdownField(
    label: String,
    placeholder: String,
    options: List<Category>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    allowEmptyOptionLabel: String? = null,
    enabled: Boolean = true,
    trailingActionLabel: String? = null,
    onTrailingActionClick: (() -> Unit)? = null,
    onEditItem: ((Category) -> Unit)? = null,
    onDeleteItem: ((Category) -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = remember(options, selectedId) {
        options.firstOrNull { it.id == selectedId }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (trailingActionLabel != null && onTrailingActionClick != null) {
                TextButton(
                    onClick = onTrailingActionClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(trailingActionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { if (enabled) expanded = true },
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (expanded) 1.5.dp else 1.dp,
                    color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (selectedOption != null) {
                            val optColor = CategoryIconCatalog.colorFromHex(selectedOption.colorHex)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(optColor.copy(alpha = 0.16f))
                            ) {
                                CategoryIconCatalog.CategoryIconGlyph(
                                    iconKey = selectedOption.iconKey,
                                    tint = optColor,
                                    modifier = Modifier.size(
                                        if (CategoryIconCatalog.isCustomIcon(selectedOption.iconKey)) 26.dp else 16.dp
                                    )
                                )
                            }
                            Text(
                                text = selectedOption.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                if (allowEmptyOptionLabel != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = allowEmptyOptionLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selectedId == null) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selectedId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (selectedId == null) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Terpilih",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        onClick = {
                            onSelect(null)
                            expanded = false
                        }
                    )
                }

                if (options.isEmpty() && allowEmptyOptionLabel == null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Belum ada pilihan",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        enabled = false,
                        onClick = {}
                    )
                }

                options.forEach { cat ->
                    val isSelected = selectedId == cat.id
                    val catColor = CategoryIconCatalog.colorFromHex(cat.colorHex)
                    DropdownMenuItem(
                        leadingIcon = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.16f))
                            ) {
                                CategoryIconCatalog.CategoryIconGlyph(
                                    iconKey = cat.iconKey,
                                    tint = catColor,
                                    modifier = Modifier.size(
                                        if (CategoryIconCatalog.isCustomIcon(cat.iconKey)) 24.dp else 16.dp
                                    )
                                )
                            }
                        },
                        text = {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "Terpilih",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (onEditItem != null) {
                                    IconButton(
                                        onClick = {
                                            expanded = false
                                            onEditItem(cat)
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Ubah ${cat.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (onDeleteItem != null) {
                                    IconButton(
                                        onClick = {
                                            expanded = false
                                            onDeleteItem(cat)
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus ${cat.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        },
                        onClick = {
                            onSelect(cat.id)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
