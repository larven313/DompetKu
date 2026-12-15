package com.sakulokal.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakulokal.app.R
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.model.WalletBrandCatalog
import com.sakulokal.app.domain.model.WalletBrandIconResolver
import com.sakulokal.app.domain.model.WalletBrandSpec
import com.sakulokal.app.domain.model.WalletType

@DrawableRes
fun walletTypeDrawableRes(type: WalletType): Int = when (type) {
    WalletType.CASH -> R.drawable.ic_wallet_type_cash
    WalletType.BANK -> R.drawable.ic_wallet_type_bank
    WalletType.EWALLET -> R.drawable.ic_wallet_type_ewallet
    WalletType.CREDIT_CARD -> R.drawable.ic_wallet_type_credit_card
    WalletType.SAVINGS_DEPOSIT -> R.drawable.ic_wallet_type_savings
    WalletType.INVESTMENT -> R.drawable.ic_wallet_type_investment
}

@Composable
fun WalletBrandBadge(
    walletName: String,
    walletType: WalletType,
    iconKey: String? = null,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val resolved = remember(walletName, walletType, iconKey) {
        WalletBrandIconResolver.resolve(
            walletName = walletName,
            walletType = walletType,
            explicitIconKey = iconKey
        )
    }
    val baseColor = Color(resolved.badgeColorHex)
    val contentColor = Color(resolved.badgeContentColorHex)
    val corner = (size.value * 0.28f).dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    colors = listOf(baseColor, baseColor.copy(alpha = 0.84f))
                )
            )
            .border(
                width = 1.dp,
                color = contentColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(corner)
            )
    ) {
        if (resolved.brand != null) {
            val fontSize = when {
                resolved.badgeMonogram.length <= 2 -> (size.value * 0.36f).sp
                resolved.badgeMonogram.length == 3 -> (size.value * 0.30f).sp
                else -> (size.value * 0.23f).sp
            }
            Text(
                text = resolved.badgeMonogram,
                color = contentColor,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        } else {
            Icon(
                painter = painterResource(id = walletTypeDrawableRes(resolved.fallbackType)),
                contentDescription = resolved.label,
                tint = contentColor,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

@Composable
fun WalletBrandBadge(
    wallet: Wallet,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    WalletBrandBadge(
        walletName = wallet.name,
        walletType = wallet.type,
        iconKey = wallet.iconKey,
        size = size,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletBrandPickerDialog(
    selectedIconKey: String?,
    fallbackType: WalletType,
    onDismiss: () -> Unit,
    onSelectBrand: (brand: WalletBrandSpec?) -> Unit
) {
    val eWallets = remember { WalletBrandCatalog.brands.filter { it.suggestedType == WalletType.EWALLET } }
    val banks = remember { WalletBrandCatalog.brands.filter { it.suggestedType == WalletType.BANK } }
    val investments = remember {
        WalletBrandCatalog.brands.filter {
            it.suggestedType == WalletType.INVESTMENT || it.suggestedType == WalletType.SAVINGS_DEPOSIT
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Ikon / Brand Dompet") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = { onSelectBrand(null) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedIconKey.isNullOrBlank() || !selectedIconKey.startsWith("brand:")) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WalletBrandBadge(
                            walletName = "",
                            walletType = fallbackType,
                            iconKey = fallbackType.name.lowercase(),
                            size = 34.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Otomatis / Ikon Tipe Dompet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Deteksi brand otomatis dari nama dompet",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                BrandSection("E-Wallet Populer", eWallets, selectedIconKey, onSelectBrand)
                BrandSection("Bank & Bank Digital", banks, selectedIconKey, onSelectBrand)
                BrandSection("Investasi & Tabungan", investments, selectedIconKey, onSelectBrand)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrandSection(
    title: String,
    brands: List<WalletBrandSpec>,
    selectedIconKey: String?,
    onSelectBrand: (WalletBrandSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            brands.forEach { brand ->
                val isSelected = selectedIconKey == "brand:${brand.id}"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.clickable { onSelectBrand(brand) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WalletBrandBadge(
                            walletName = brand.displayName,
                            walletType = brand.suggestedType,
                            iconKey = "brand:${brand.id}",
                            size = 24.dp
                        )
                        Text(
                            text = brand.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
