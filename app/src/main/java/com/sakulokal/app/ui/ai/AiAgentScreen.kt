package com.sakulokal.app.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.AiAgentMessage
import com.sakulokal.app.domain.model.AiAgentProposalStatus
import com.sakulokal.app.domain.model.AiAgentRole
import com.sakulokal.app.domain.model.AiAgentTransactionProposal
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAgentScreen(
    state: AiAgentUiState,
    onSendMessage: (String) -> Unit,
    onUpdateProposal: (String, String, (AiAgentTransactionProposal) -> AiAgentTransactionProposal) -> Unit,
    onApproveProposal: (String, String) -> Unit,
    onApproveAllPending: (String) -> Unit,
    onDiscardProposal: (String, String) -> Unit,
    onClearHistory: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size, state.isThinking) {
        val targetIdx = state.messages.size + if (state.isThinking) 1 else 0
        if (targetIdx > 0) {
            runCatching { listState.animateScrollToItem(targetIdx) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Info Bar Mode AI + Tombol Bersihkan Riwayat
        Surface(
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (state.hasGeminiApiKey) "Gemini AI Aktif" else "Mode Lokal (Offline)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (state.messages.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bersihkan")
                    }
                }
            }
        }

        if (!state.statusBanner.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissBanner, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Saran AI hanya untuk informasi. Selalu cek nominal sebelum menyetujui transaksi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AssistantBubble(
                        text = "Halo! Aku Asisten AI DompetKu. Kamu bisa ketik banyak transaksi sekaligus secara singkat, atau tanya soal saldo & anggaranmu.",
                        isAiGenerated = state.hasGeminiApiKey
                    )
                    if (state.messages.isEmpty()) {
                        val suggestions = listOf(
                            "mie ayam 25k, es teh 5k, gojek 8k semua pake cash",
                            "Sisa anggaran bulan ini?",
                            "Pengeluaran terbesar bulan ini?",
                            "Total saldo semua dompet?"
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suggestions.forEach { sample ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.clickable { onSendMessage(sample) }
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(state.messages, key = { it.id }) { msg ->
                if (msg.role == AiAgentRole.USER) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AssistantBubble(
                            text = msg.text,
                            isAiGenerated = msg.isAiGenerated
                        )
                        val pendingCount = msg.proposals.count { it.status == AiAgentProposalStatus.PENDING }
                        if (pendingCount >= 2) {
                            Button(
                                onClick = { onApproveAllPending(msg.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Setujui Semua ($pendingCount Transaksi)")
                            }
                        }
                        msg.proposals.forEach { proposal ->
                            AiProposalCard(
                                proposal = proposal,
                                wallets = state.wallets,
                                categories = state.categories,
                                onUpdate = { updater -> onUpdateProposal(msg.id, proposal.id, updater) },
                                onApprove = { onApproveProposal(msg.id, proposal.id) },
                                onDiscard = { onDiscardProposal(msg.id, proposal.id) }
                            )
                        }
                    }
                }
            }

            if (state.isThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Asisten AI sedang memproses...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bottom Composer
        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Contoh: kopi 18k, parkir 2k pake cash...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (inputText.isNotBlank() && !state.isThinking) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .size(50.dp)
                        .clickable(enabled = inputText.isNotBlank() && !state.isThinking) {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Kirim",
                            tint = if (inputText.isNotBlank() && !state.isThinking) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantBubble(
    text: String,
    isAiGenerated: Boolean
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isAiGenerated) "Gemini AI" else "Analisis Lokal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiProposalCard(
    proposal: AiAgentTransactionProposal,
    wallets: List<Wallet>,
    categories: List<Category>,
    onUpdate: ((AiAgentTransactionProposal) -> AiAgentTransactionProposal) -> Unit,
    onApprove: () -> Unit,
    onDiscard: () -> Unit
) {
    val isPending = proposal.status == AiAgentProposalStatus.PENDING
    val statusLabel = when (proposal.status) {
        AiAgentProposalStatus.PENDING -> "Menunggu"
        AiAgentProposalStatus.APPROVED -> "Disetujui"
        AiAgentProposalStatus.DISCARDED -> "Dibuang"
    }
    var showTypeMenu by remember { mutableStateOf(false) }
    var showWalletMenu by remember { mutableStateOf(false) }
    var showDestWalletMenu by remember { mutableStateOf(false) }
    var showCatMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedWallet = wallets.firstOrNull { it.id == proposal.walletId } ?: wallets.firstOrNull()
    val selectedDestWallet = wallets.firstOrNull { it.id == proposal.destinationWalletId }
        ?: wallets.firstOrNull { it.id != selectedWallet?.id }
    val matchingCategories = remember(categories, proposal.type) {
        val kind = if (proposal.type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        categories.filter { it.kind == kind }
    }
    val selectedCategory = matchingCategories.firstOrNull { it.id == proposal.categoryId }

    val typeLabel = when (proposal.type) {
        TransactionType.INCOME -> "Pemasukan"
        TransactionType.TRANSFER -> "Transfer"
        else -> "Pengeluaran"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            when (proposal.status) {
                AiAgentProposalStatus.APPROVED -> MaterialTheme.colorScheme.primary
                AiAgentProposalStatus.DISCARDED -> MaterialTheme.colorScheme.outlineVariant
                AiAgentProposalStatus.PENDING -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = when (proposal.status) {
                AiAgentProposalStatus.APPROVED -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                AiAgentProposalStatus.DISCARDED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                AiAgentProposalStatus.PENDING -> MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        imageVector = if (proposal.status == AiAgentProposalStatus.DISCARDED) Icons.Outlined.Close else Icons.Outlined.Check,
                        contentDescription = null,
                        tint = if (proposal.status == AiAgentProposalStatus.DISCARDED) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tambah Transaksi?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when (proposal.status) {
                        AiAgentProposalStatus.APPROVED -> MaterialTheme.colorScheme.primary
                        AiAgentProposalStatus.DISCARDED -> MaterialTheme.colorScheme.error
                        AiAgentProposalStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (isPending) {
                OutlinedTextField(
                    value = proposal.merchantName,
                    onValueChange = { txt -> onUpdate { it.copy(merchantName = txt) } },
                    label = { Text("Keterangan / Item") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = if (proposal.amountIdr > 0L) proposal.amountIdr.toString() else "",
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                        onUpdate { it.copy(amountIdr = digits) }
                    },
                    label = { Text("Nominal (Rp)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = proposal.merchantName.ifBlank { "Transaksi" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = IndonesianFormatters.formatRupiah(proposal.amountIdr),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Tipe
            ProposalSelectorRow(
                label = "Tipe",
                value = typeLabel,
                enabled = isPending,
                onClick = { showTypeMenu = true },
                menuContent = {
                    DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                        listOf(
                            TransactionType.EXPENSE to "Pengeluaran",
                            TransactionType.INCOME to "Pemasukan",
                            TransactionType.TRANSFER to "Transfer"
                        ).forEach { (t, lbl) ->
                            DropdownMenuItem(
                                text = { Text(lbl) },
                                onClick = {
                                    onUpdate { it.copy(type = t) }
                                    showTypeMenu = false
                                }
                            )
                        }
                    }
                }
            )

            // Dompet
            ProposalSelectorRow(
                label = if (proposal.type == TransactionType.TRANSFER) "Dari Dompet" else "Dompet",
                value = selectedWallet?.name ?: "Pilih Dompet",
                enabled = isPending,
                onClick = { showWalletMenu = true },
                menuContent = {
                    DropdownMenu(expanded = showWalletMenu, onDismissRequest = { showWalletMenu = false }) {
                        wallets.forEach { w ->
                            DropdownMenuItem(
                                text = { Text(w.name) },
                                onClick = {
                                    onUpdate { it.copy(walletId = w.id) }
                                    showWalletMenu = false
                                }
                            )
                        }
                    }
                }
            )

            if (proposal.type == TransactionType.TRANSFER) {
                ProposalSelectorRow(
                    label = "Ke Dompet",
                    value = selectedDestWallet?.name ?: "Pilih Dompet",
                    enabled = isPending,
                    onClick = { showDestWalletMenu = true },
                    menuContent = {
                        DropdownMenu(expanded = showDestWalletMenu, onDismissRequest = { showDestWalletMenu = false }) {
                            wallets.filter { it.id != selectedWallet?.id }.forEach { w ->
                                DropdownMenuItem(
                                    text = { Text(w.name) },
                                    onClick = {
                                        onUpdate { it.copy(destinationWalletId = w.id) }
                                        showDestWalletMenu = false
                                    }
                                )
                            }
                        }
                    }
                )
            } else {
                ProposalSelectorRow(
                    label = "Kategori",
                    value = selectedCategory?.name ?: "Pilih Kategori",
                    enabled = isPending,
                    onClick = { showCatMenu = true },
                    menuContent = {
                        DropdownMenu(expanded = showCatMenu, onDismissRequest = { showCatMenu = false }) {
                            matchingCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        onUpdate { it.copy(categoryId = cat.id) }
                                        showCatMenu = false
                                    }
                                )
                            }
                        }
                    }
                )
            }

            // Tanggal
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tanggal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.clickable(enabled = isPending) { showDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = IndonesianFormatters.formatDate(proposal.occurredAtMillis),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (proposal.guessedFields.isNotEmpty() && isPending) {
                Text(
                    text = "Ditebak: ${proposal.guessedFields.joinToString(", ")}. Cek lagi sebelum setujui.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = proposal.amountIdr > 0L,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Setujui")
                    }
                    OutlinedButton(
                        onClick = onDiscard,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buang")
                    }
                }
            } else if (proposal.status == AiAgentProposalStatus.APPROVED) {
                Text(
                    text = "Tersimpan ke Riwayat Transaksi.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = proposal.occurredAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { chosen ->
                            onUpdate { it.copy(occurredAtMillis = chosen) }
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ProposalSelectorRow(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .widthIn(min = 150.dp, max = 210.dp)
                    .clickable(enabled = enabled, onClick = onClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (enabled) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            menuContent()
        }
    }
}
