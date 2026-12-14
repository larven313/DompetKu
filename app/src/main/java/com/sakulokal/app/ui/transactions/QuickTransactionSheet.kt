package com.sakulokal.app.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.calculator.MiniCalculator
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionSplit
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet

private data class DraftSplitRow(
    val categoryId: Long,
    val amountText: String,
    val note: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickTransactionSheet(
    wallets: List<Wallet>,
    categories: List<Category>,
    defaultWalletId: Long?,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountExpression by remember { mutableStateOf("") }
    var sourceWalletId by remember {
        mutableStateOf(defaultWalletId ?: wallets.firstOrNull()?.id ?: 0L)
    }
    var destinationWalletId by remember {
        mutableStateOf(wallets.firstOrNull { it.id != sourceWalletId }?.id)
    }
    var selectedCategoryId by remember {
        mutableStateOf(categories.firstOrNull { it.kind == CategoryKind.EXPENSE }?.id)
    }
    var merchantName by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var tagsInput by remember { mutableStateOf("") }
    var receiptCode by remember { mutableStateOf("") }
    var isSplitEnabled by remember { mutableStateOf(false) }
    val splitRows = remember { mutableStateListOf<DraftSplitRow>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val evaluatedAmount = remember(amountExpression) {
        MiniCalculator.evaluateToLong(amountExpression)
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
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Catat Transaksi Cepat", style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TransactionType.EXPENSE to "Keluar",
                    TransactionType.INCOME to "Masuk",
                    TransactionType.TRANSFER to "Transfer"
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            if (type != TransactionType.EXPENSE) isSplitEnabled = false
                            val targetKind = if (type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                            selectedCategoryId = categories.firstOrNull { it.kind == targetKind }?.id
                        },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = amountExpression,
                onValueChange = {
                    amountExpression = it
                    errorMessage = null
                },
                label = { Text("Nominal atau rumus (contoh: 25000*2+5000)") },
                prefix = { Text("Rp") },
                supportingText = {
                    val preview = evaluatedAmount.getOrNull()
                    if (preview != null) {
                        Text("Hasil: ${IndonesianFormatters.formatRupiah(preview)}")
                    } else if (amountExpression.isNotBlank()) {
                        Text("Masukkan angka atau ekspresi +, -, *, /")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth()
            )

            // Tombol cepat kalkulator mini langsung di bawah kolom nominal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("+", "-", "*", "/", "000").forEach { op ->
                    OutlinedButton(
                        onClick = { amountExpression += op },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(op)
                    }
                }
            }

            Text("Dompet Sumber", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                wallets.forEach { wallet ->
                    FilterChip(
                        selected = sourceWalletId == wallet.id,
                        onClick = {
                            sourceWalletId = wallet.id
                            if (destinationWalletId == wallet.id) {
                                destinationWalletId = wallets.firstOrNull { it.id != wallet.id }?.id
                            }
                        },
                        label = { Text(wallet.name) }
                    )
                }
            }

            if (selectedType == TransactionType.TRANSFER) {
                Text("Dompet Tujuan", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.filter { it.id != sourceWalletId }.forEach { wallet ->
                        FilterChip(
                            selected = destinationWalletId == wallet.id,
                            onClick = { destinationWalletId = wallet.id },
                            label = { Text(wallet.name) }
                        )
                    }
                }
            }

            if (selectedType != TransactionType.TRANSFER) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pecah Kategori (Split Transaksi)", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = isSplitEnabled,
                        onCheckedChange = { enabled ->
                            isSplitEnabled = enabled
                            if (enabled && splitRows.isEmpty()) {
                                val firstCatId = categories.firstOrNull()?.id ?: 1L
                                splitRows.add(DraftSplitRow(firstCatId, "", ""))
                                splitRows.add(DraftSplitRow(firstCatId, "", ""))
                            }
                        }
                    )
                }

                if (!isSplitEnabled) {
                    Text("Kategori", style = MaterialTheme.typography.labelMedium)
                    val filteredCats = categories.filter {
                        if (selectedType == TransactionType.INCOME) it.kind == CategoryKind.INCOME
                        else it.kind == CategoryKind.EXPENSE
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredCats.take(5).forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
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
                                prefix = { Text("Rp") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val available = categories.filter { it.kind == CategoryKind.EXPENSE }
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
                            val firstCatId = categories.firstOrNull()?.id ?: 1L
                            splitRows.add(DraftSplitRow(firstCatId, "", ""))
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Tambah Pecahan")
                    }
                }
            }

            OutlinedTextField(
                value = merchantName,
                onValueChange = { merchantName = it },
                label = { Text("Merchant / Judul (opsional)") },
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = { Text("Tag (pisahkan koma)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = receiptCode,
                    onValueChange = { receiptCode = it },
                    label = { Text("Kode Struk") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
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
                    val splits = if (isSplitEnabled) {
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

                    onSave(
                        Transaction(
                            type = selectedType,
                            amountIdr = amount,
                            sourceWalletId = sourceWalletId,
                            destinationWalletId = if (selectedType == TransactionType.TRANSFER) destinationWalletId else null,
                            categoryId = if (!isSplitEnabled && selectedType != TransactionType.TRANSFER) selectedCategoryId else null,
                            occurredAt = System.currentTimeMillis(),
                            merchantName = merchantName.trim(),
                            note = note.trim(),
                            tags = tagsInput.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            receiptCode = receiptCode.trim().ifBlank { null },
                            inputSource = InputSource.MANUAL,
                            splits = splits
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Simpan Transaksi")
            }
        }
    }
}
