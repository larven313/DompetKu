package com.sakulokal.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.ui.theme.CategoryIconCatalog

private data class ManagerEditorRequest(
    val parentCategory: Category? = null,
    val initialCategory: Category? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    kind: CategoryKind,
    parentCategory: Category? = null,
    initialCategory: Category? = null,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit
) {
    val context = LocalContext.current
    val initialIsCustom = initialCategory != null && CategoryIconCatalog.isCustomIcon(initialCategory.iconKey)
    val defaultFallbackIcon = if ((initialCategory?.kind ?: kind) == CategoryKind.INCOME) "salary" else "category"

    var name by remember(initialCategory?.id, parentCategory?.id) {
        mutableStateOf(initialCategory?.name ?: "")
    }
    var useCustomImport by remember(initialCategory?.id, parentCategory?.id) {
        mutableStateOf(initialIsCustom)
    }
    var selectedIconKey by remember(initialCategory?.id, parentCategory?.id) {
        val candidate = when {
            initialCategory != null && !initialIsCustom -> initialCategory.iconKey
            parentCategory != null && !CategoryIconCatalog.isCustomIcon(parentCategory.iconKey) -> parentCategory.iconKey
            else -> defaultFallbackIcon
        }
        mutableStateOf(candidate)
    }
    var customImportedIconKey by remember(initialCategory?.id, parentCategory?.id) {
        mutableStateOf(if (initialIsCustom) initialCategory?.iconKey else null)
    }
    var iconImportError by remember(initialCategory?.id, parentCategory?.id) {
        mutableStateOf<String?>(null)
    }
    var selectedColorHex by remember(initialCategory?.id, parentCategory?.id) {
        mutableLongStateOf(
            initialCategory?.colorHex
                ?: parentCategory?.colorHex
                ?: CategoryIconCatalog.colorPalette.first()
        )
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
    val isEditing = initialCategory != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    isEditing && initialCategory?.parentId != null -> "Ubah Sub-Kategori"
                    isEditing -> "Ubah Kategori"
                    parentCategory != null -> "Tambah Sub-Kategori di ${parentCategory.name}"
                    else -> "Tambah Kategori Custom"
                }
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
                            if (initialCategory?.parentId != null || parentCategory != null) {
                                "Nama Sub-Kategori (misal: Listrik, Sewa)"
                            } else {
                                "Nama Kategori (misal: Pendidikan)"
                            }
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
                    val trimmedName = name.trim()
                    if (trimmedName.isNotEmpty()) {
                        val payload = if (initialCategory != null) {
                            initialCategory.copy(
                                name = trimmedName,
                                iconKey = finalKey,
                                colorHex = selectedColorHex
                            )
                        } else {
                            Category(
                                name = trimmedName,
                                parentId = parentCategory?.id,
                                kind = parentCategory?.kind ?: kind,
                                iconKey = finalKey,
                                colorHex = selectedColorHex,
                                isDefault = false
                            )
                        }
                        onSave(payload)
                    }
                },
                enabled = canSave
            ) {
                Text(if (isEditing) "Simpan Perubahan" else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun CategoryDeleteConfirmDialog(
    category: Category,
    subCategoryCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val label = if (category.parentId != null) "Sub-Kategori" else "Kategori"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus $label?") },
        text = {
            Text(
                buildString {
                    append("$label \"${category.name}\"")
                    if (subCategoryCount > 0) {
                        append(" beserta $subCategoryCount sub-kategori di dalamnya")
                    }
                    append(" akan dihapus permanen. Catatan transaksi lama tetap aman dan jumlahnya tidak berubah.")
                }
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Hapus")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun CategoryManagementCard(
    categories: List<Category>,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeKind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var editorRequest by remember { mutableStateOf<ManagerEditorRequest?>(null) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }

    val parentCategories = remember(categories, activeKind) {
        categories.filter { it.parentId == null && it.kind == activeKind }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kelola Kategori & Sub-Kategori",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Ubah nama, ikon, warna, atau hapus kategori dan sub-kategori.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { editorRequest = ManagerEditorRequest() },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kategori", style = MaterialTheme.typography.labelMedium)
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeKind == CategoryKind.EXPENSE,
                    onClick = { activeKind = CategoryKind.EXPENSE },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Pengeluaran")
                }
                SegmentedButton(
                    selected = activeKind == CategoryKind.INCOME,
                    onClick = { activeKind = CategoryKind.INCOME },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Pemasukan")
                }
            }

            if (parentCategories.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada kategori untuk jenis ini. Ketuk + Kategori untuk menambahkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    parentCategories.forEach { parent ->
                        val children = remember(categories, parent.id) {
                            categories.filter { it.parentId == parent.id }
                        }
                        val parentColor = CategoryIconCatalog.colorFromHex(parent.colorHex)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(parentColor.copy(alpha = 0.16f))
                                    ) {
                                        CategoryIconCatalog.CategoryIconGlyph(
                                            iconKey = parent.iconKey,
                                            tint = parentColor,
                                            modifier = Modifier.size(
                                                if (CategoryIconCatalog.isCustomIcon(parent.iconKey)) 28.dp else 18.dp
                                            )
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = parent.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (children.isEmpty()) "Tanpa sub-kategori" else "${children.size} sub-kategori",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    TextButton(
                                        onClick = { editorRequest = ManagerEditorRequest(parentCategory = parent) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text("Sub", style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(
                                        onClick = { editorRequest = ManagerEditorRequest(initialCategory = parent) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Ubah ${parent.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingCategory = parent },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Hapus ${parent.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (children.isNotEmpty()) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        children.forEach { child ->
                                            val childColor = CategoryIconCatalog.colorFromHex(child.colorHex)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(childColor.copy(alpha = 0.16f))
                                                ) {
                                                    CategoryIconCatalog.CategoryIconGlyph(
                                                        iconKey = child.iconKey,
                                                        tint = childColor,
                                                        modifier = Modifier.size(
                                                            if (CategoryIconCatalog.isCustomIcon(child.iconKey)) 22.dp else 14.dp
                                                        )
                                                    )
                                                }
                                                Text(
                                                    text = child.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        editorRequest = ManagerEditorRequest(
                                                            parentCategory = parent,
                                                            initialCategory = child
                                                        )
                                                    },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = "Ubah ${child.name}",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { deletingCategory = child },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "Hapus ${child.name}",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(16.dp)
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
        }
    }

    editorRequest?.let { req ->
        CategoryEditorDialog(
            kind = req.initialCategory?.kind ?: activeKind,
            parentCategory = req.parentCategory,
            initialCategory = req.initialCategory,
            onDismiss = { editorRequest = null },
            onSave = { saved ->
                onSaveCategory(saved)
                editorRequest = null
            }
        )
    }

    deletingCategory?.let { target ->
        val subCount = if (target.parentId == null) {
            categories.count { it.parentId == target.id }
        } else {
            0
        }
        CategoryDeleteConfirmDialog(
            category = target,
            subCategoryCount = subCount,
            onDismiss = { deletingCategory = null },
            onConfirm = {
                onDeleteCategory(target.id, target.name)
                deletingCategory = null
            }
        )
    }
}
