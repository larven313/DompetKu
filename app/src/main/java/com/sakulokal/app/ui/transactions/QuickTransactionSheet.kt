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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.sakulokal.app.domain.model.RecurrenceFrequency
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.usecase.RecurringInputConfig
import com.sakulokal.app.service.ReceiptScannerHelper
import com.sakulokal.app.service.ScannedReceiptDraft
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
    openReceiptScanOnStart: Boolean = false,
    onDismiss: () -> Unit,
    onSaveCustomCategory: (Category, (Long) -> Unit) -> Unit,
    onSave: (Transaction, RecurringInputConfig?) -> Unit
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

    val subCategoriesForSelected = remember(categories, selectedCategoryId) {
        if (selectedCategoryId == null) emptyList()
        else categories.filter { it.parentId == selectedCategoryId }
    }

    var occurredAtMillis by remember(existing?.id) {
        mutableLongStateOf(existing?.occurredAt ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var isRecurring by remember(existing?.id) { mutableStateOf(false) }
    var recurringFrequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var customIntervalValueText by remember { mutableStateOf("2") }
    var customIntervalUnit by remember { mutableStateOf(CustomIntervalUnit.WEEKS) }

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
    var isScanning by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // State Tambah Kategori / Sub-Kategori Custom
    var customCategoryParentId by remember { mutableStateOf<Long?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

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
                    Icon(Icons.Default.Close, contentDescription = "Tutup")
                }
            }

            // 1. Pilih Tipe Transaksi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val types = listOf(
                    Triple(TransactionType.EXPENSE, "Pengeluaran", Icons.Default.ArrowUpward),
                    Triple(TransactionType.INCOME, "Pemasukan", Icons.Default.ArrowDownward),
                    Triple(TransactionType.TRANSFER, "Transfer", Icons.Default.SwapHoriz)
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
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null)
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
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kamera")
                            }
                            OutlinedButton(
                                onClick = { galleryLauncher.launch("image/*") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                        Icons.Default.CheckCircle,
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
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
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
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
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
                    val activeParent = parentCategories.firstOrNull { it.id == selectedCategoryId }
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
                                }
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
                                selectedId = selectedSubCategoryId,
                                enabled = activeParent != null,
                                trailingActionLabel = if (activeParent != null) "Sub-Kategori" else null,
                                onTrailingActionClick = {
                                    customCategoryParentId = activeParent?.id
                                    showAddCategoryDialog = true
                                },
                                onSelect = { nextSubId ->
                                    selectedSubCategoryId = nextSubId
                                }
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
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus pecahan")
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
                        Icon(Icons.Default.Add, contentDescription = null)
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
                            imageVector = Icons.Default.CalendarMonth,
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
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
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
                                    imageVector = Icons.Default.Repeat,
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
                                categories.find { it.id == selectedSubCategoryId }?.name
                                    ?: categories.find { it.id == selectedCategoryId }?.name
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

                    onSave(
                        Transaction(
                            id = existing?.id ?: 0L,
                            type = selectedType,
                            amountIdr = amount,
                            interestOrFeeIdr = feeIdr,
                            sourceWalletId = sourceWalletId,
                            destinationWalletId = if (selectedType == TransactionType.TRANSFER) destinationWalletId else null,
                            categoryId = if (!isSplitEnabled && selectedType != TransactionType.TRANSFER) selectedCategoryId else null,
                            subCategoryId = if (!isSplitEnabled && selectedType != TransactionType.TRANSFER) selectedSubCategoryId else null,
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
                        recurringConfig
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

    if (showAddCategoryDialog) {
        val parentCat = categories.find { it.id == customCategoryParentId }
        CustomCategoryDialog(
            kind = if (selectedType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE,
            parentCategory = parentCat,
            onDismiss = { showAddCategoryDialog = false },
            onSave = { newCategory ->
                onSaveCustomCategory(newCategory) { savedId ->
                    if (newCategory.parentId == null) {
                        selectedCategoryId = savedId
                        selectedSubCategoryId = null
                    } else {
                        selectedCategoryId = newCategory.parentId
                        selectedSubCategoryId = savedId
                    }
                }
                showAddCategoryDialog = false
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
    onTrailingActionClick: (() -> Unit)? = null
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
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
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
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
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
                                    imageVector = Icons.Default.Check,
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
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Terpilih",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomCategoryDialog(
    kind: CategoryKind,
    parentCategory: Category?,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var useCustomImport by remember { mutableStateOf(false) }
    var selectedIconKey by remember {
        val fallback = if (kind == CategoryKind.INCOME) "salary" else "category"
        val parentKey = parentCategory?.iconKey
        mutableStateOf(
            if (parentKey != null && !CategoryIconCatalog.isCustomIcon(parentKey)) parentKey else fallback
        )
    }
    var customImportedIconKey by remember { mutableStateOf<String?>(null) }
    var iconImportError by remember { mutableStateOf<String?>(null) }
    var selectedColorHex by remember {
        mutableLongStateOf(parentCategory?.colorHex ?: CategoryIconCatalog.colorPalette.first())
    }

    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val savedPathKey = CategoryIconCatalog.saveCustomIconFromUri(context, uri)
            if (savedPathKey != null) {
                customImportedIconKey = savedPathKey
                iconImportError = null
            } else {
                iconImportError = "Gagal membaca gambar ikon. Gunakan file PNG, JPG, atau WebP."
            }
        }
    }

    val activeColor = CategoryIconCatalog.colorFromHex(selectedColorHex)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (parentCategory == null) "Tambah Kategori Custom"
                else "Tambah Sub-Kategori di ${parentCategory.name}"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        Text(
                            if (parentCategory == null) "Nama Kategori (misal: Pendidikan)"
                            else "Nama Sub-Kategori (misal: Listrik, Sewa)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Pilih Sumber Ikon", style = MaterialTheme.typography.labelMedium)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = {
                                useCustomImport = false
                                iconImportError = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (!useCustomImport) MaterialTheme.colorScheme.surface else Color.Transparent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Dari Koleksi",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (!useCustomImport) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                useCustomImport = true
                                iconImportError = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (useCustomImport) MaterialTheme.colorScheme.surface else Color.Transparent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Impor Ikon",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (useCustomImport) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!useCustomImport) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryIconCatalog.iconOptions.forEach { option ->
                            val active = selectedIconKey == option.key
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) activeColor.copy(alpha = 0.18f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        width = if (active) 2.dp else 0.dp,
                                        color = if (active) activeColor else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedIconKey = option.key }
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.label,
                                    tint = if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(activeColor.copy(alpha = 0.16f))
                                        .border(1.5.dp, activeColor, CircleShape)
                                ) {
                                    CategoryIconCatalog.CategoryIconGlyph(
                                        iconKey = customImportedIconKey ?: selectedIconKey,
                                        tint = activeColor,
                                        modifier = Modifier.size(
                                            if (customImportedIconKey != null) 42.dp else 22.dp
                                        )
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (customImportedIconKey != null) {
                                            "Ikon custom siap dipakai"
                                        } else {
                                            "Pilih gambar / file ikon"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Ambil file PNG, JPG, atau WebP hasil ekspor dari perangkat.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { iconPickerLauncher.launch("image/*") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (customImportedIconKey != null) "Ganti File Ikon" else "Pilih / Impor File Ikon")
                            }
                            if (iconImportError != null) {
                                Text(
                                    text = iconImportError!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Text("Pilih Warna", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryIconCatalog.colorPalette.forEach { hex ->
                        val active = selectedColorHex == hex
                        val color = CategoryIconCatalog.colorFromHex(hex)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (active) 3.dp else 0.dp,
                                    color = if (active) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorHex = hex }
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Warna terpilih",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val canSave = name.trim().isNotEmpty() && (!useCustomImport || customImportedIconKey != null)
            Button(
                onClick = {
                    val finalKey = if (useCustomImport && customImportedIconKey != null) {
                        customImportedIconKey!!
                    } else {
                        selectedIconKey
                    }
                    if (name.trim().isNotEmpty()) {
                        onSave(
                            Category(
                                name = name.trim(),
                                parentId = parentCategory?.id,
                                kind = parentCategory?.kind ?: kind,
                                iconKey = finalKey,
                                colorHex = selectedColorHex,
                                isDefault = false
                            )
                        )
                    }
                },
                enabled = canSave
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
