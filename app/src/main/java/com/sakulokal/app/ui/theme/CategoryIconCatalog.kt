package com.sakulokal.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import java.io.File
import java.io.FileOutputStream

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object CategoryIconCatalog {
    const val CUSTOM_ICON_PREFIX = "custom_file:"

    val iconOptions: List<CategoryIconOption> = listOf(
        CategoryIconOption("food", "Makanan", Icons.Outlined.Restaurant),
        CategoryIconOption("coffee", "Kopi & Snack", Icons.Outlined.Coffee),
        CategoryIconOption("bills", "Tagihan", Icons.AutoMirrored.Outlined.ReceiptLong),
        CategoryIconOption("bolt", "Listrik", Icons.Outlined.Bolt),
        CategoryIconOption("home", "Rumah / Sewa", Icons.Outlined.Home),
        CategoryIconOption("wifi", "Internet", Icons.Outlined.Wifi),
        CategoryIconOption("transport", "Transportasi", Icons.Outlined.DirectionsCar),
        CategoryIconOption("groceries", "Belanja", Icons.Outlined.ShoppingCart),
        CategoryIconOption("health", "Kesehatan", Icons.Outlined.LocalHospital),
        CategoryIconOption("lifestyle", "Hiburan", Icons.Outlined.Movie),
        CategoryIconOption("edu", "Pendidikan", Icons.Outlined.School),
        CategoryIconOption("travel", "Perjalanan", Icons.Outlined.Flight),
        CategoryIconOption("pet", "Hewan", Icons.Outlined.Pets),
        CategoryIconOption("fee", "Biaya Admin", Icons.Outlined.AccountBalance),
        CategoryIconOption("salary", "Gaji", Icons.Outlined.Payments),
        CategoryIconOption("bonus", "Kerja / Bonus", Icons.Outlined.Work),
        CategoryIconOption("invest", "Investasi", Icons.AutoMirrored.Outlined.TrendingUp),
        CategoryIconOption("wallet", "Tabungan", Icons.Outlined.AccountBalanceWallet),
        CategoryIconOption("gift", "Hadiah", Icons.Outlined.CardGiftcard),
        CategoryIconOption("category", "Umum", Icons.Outlined.Category)
    )

    val colorPalette: List<Long> = listOf(
        0xFF047857L, // Emerald
        0xFFEA580CL, // Orange
        0xFF0284C7L, // Sky Blue
        0xFF7C3AEDL, // Violet
        0xFF0D9488L, // Teal
        0xFFE11D48L, // Rose
        0xFFDB2777L, // Pink
        0xFF2563EBL, // Royal Blue
        0xFFD97706L, // Amber
        0xFF4F46E5L, // Indigo
        0xFF16A34AL, // Green
        0xFF64748BL  // Slate
    )

    fun isCustomIcon(iconKey: String): Boolean = iconKey.startsWith(CUSTOM_ICON_PREFIX)

    fun iconForKey(iconKey: String): ImageVector =
        iconOptions.firstOrNull { it.key == iconKey }?.icon ?: Icons.Outlined.Category

    fun colorFromHex(colorHex: Long): Color = Color(colorHex)

    fun walletIcon(typeKey: String): ImageVector = when (typeKey.lowercase()) {
        "cash" -> Icons.Outlined.Payments
        "bank" -> Icons.Outlined.AccountBalance
        "ewallet" -> Icons.Outlined.AccountBalanceWallet
        else -> Icons.Outlined.AccountBalanceWallet
    }

    fun saveCustomIconFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 256 || bounds.outHeight / sampleSize > 256) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return null

            val targetSize = 128
            val scale = minOf(
                targetSize.toFloat() / decoded.width.coerceAtLeast(1),
                targetSize.toFloat() / decoded.height.coerceAtLeast(1)
            )
            val scaledW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val scaledH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)

            val dir = File(context.filesDir, "category_icons").apply { mkdirs() }
            val outFile = File(dir, "cat_icon_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            "$CUSTOM_ICON_PREFIX${outFile.absolutePath}"
        }.getOrNull()
    }

    @Composable
    fun CategoryIconGlyph(
        iconKey: String,
        tint: Color,
        modifier: Modifier = Modifier
    ) {
        if (isCustomIcon(iconKey)) {
            val filePath = iconKey.removePrefix(CUSTOM_ICON_PREFIX)
            val bitmap = remember(filePath) {
                runCatching { BitmapFactory.decodeFile(filePath)?.asImageBitmap() }.getOrNull()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier.clip(CircleShape)
                )
                return
            }
        }
        Icon(
            imageVector = iconForKey(iconKey),
            contentDescription = null,
            tint = tint,
            modifier = modifier
        )
    }
}
