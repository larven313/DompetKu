package com.sakulokal.app.domain.model

/**
 * Spesifikasi merek dompet/bank/e-wallet/investasi lokal offline untuk badge ikon & pemilih manual.
 */
data class WalletBrandSpec(
    val id: String,
    val displayName: String,
    val shortMonogram: String,
    val primaryColorHex: Long,
    val contentColorHex: Long,
    val suggestedType: WalletType,
    val keywords: List<String>
)

data class ResolvedWalletVisual(
    val brand: WalletBrandSpec?,
    val fallbackType: WalletType,
    val iconKey: String,
    val badgeColorHex: Long,
    val badgeContentColorHex: Long,
    val badgeMonogram: String,
    val label: String
)

object WalletBrandCatalog {

    val brands: List<WalletBrandSpec> = listOf(
        // === E-Wallet ===
        WalletBrandSpec("shopeepay", "ShopeePay", "SP", 0xFFEE4D2DL, 0xFFFFFFFFL, WalletType.EWALLET, listOf("shopeepay", "shopee pay", "spay", "shopee")),
        WalletBrandSpec("gopay", "GoPay", "GP", 0xFF00AED6L, 0xFFFFFFFFL, WalletType.EWALLET, listOf("gopay", "go-pay", "go pay", "gojek")),
        WalletBrandSpec("ovo", "OVO", "OVO", 0xFF4C3494L, 0xFFFFFFFFL, WalletType.EWALLET, listOf("ovo")),
        WalletBrandSpec("dana", "DANA", "DANA", 0xFF118EEAL, 0xFFFFFFFFL, WalletType.EWALLET, listOf("dana")),
        WalletBrandSpec("linkaja", "LinkAja", "LA", 0xFFE82529L, 0xFFFFFFFFL, WalletType.EWALLET, listOf("linkaja", "link aja")),
        WalletBrandSpec("astrapay", "AstraPay", "AP", 0xFF005BAAAL, 0xFFFFFFFFL, WalletType.EWALLET, listOf("astrapay", "astra pay")),
        WalletBrandSpec("isaku", "i.saku", "i.s", 0xFF0066B3L, 0xFFFFFFFFL, WalletType.EWALLET, listOf("i.saku", "isaku", "i saku")),

        // === Bank Digital & Konvensional === (pastikan yang lebih spesifik muncul lebih dulu)
        WalletBrandSpec("blu", "Blu by BCA Digital", "blu", 0xFF00B2B9L, 0xFFFFFFFFL, WalletType.BANK, listOf("blu", "bca digital")),
        WalletBrandSpec("seabank", "SeaBank", "SEA", 0xFFFF5722L, 0xFFFFFFFFL, WalletType.BANK, listOf("seabank", "sea bank")),
        WalletBrandSpec("jago", "Bank Jago", "JAGO", 0xFFFFB703L, 0xFF1E293BL, WalletType.BANK, listOf("bank jago", "jago")),
        WalletBrandSpec("jenius", "Jenius", "JN", 0xFF00A8E8L, 0xFFFFFFFFL, WalletType.BANK, listOf("jenius", "btpn")),
        WalletBrandSpec("allobank", "Allo Bank", "ALLO", 0xFF7B2CBFL, 0xFFFFFFFFL, WalletType.BANK, listOf("allo bank", "allobank", "allo")),
        WalletBrandSpec("neobank", "Neobank", "NEO", 0xFFFFC300L, 0xFF1E293BL, WalletType.BANK, listOf("neobank", "neo bank", "bnc", "neo commerce")),
        WalletBrandSpec("cimb", "CIMB Niaga", "CIMB", 0xFF790008L, 0xFFFFFFFFL, WalletType.BANK, listOf("cimb", "niaga", "octo")),
        WalletBrandSpec("bca", "BCA", "BCA", 0xFF005CAAAL, 0xFFFFFFFFL, WalletType.BANK, listOf("bca", "mybca", "bca mobile")),
        WalletBrandSpec("mandiri", "Mandiri", "MDR", 0xFF003D79L, 0xFFFFD100L, WalletType.BANK, listOf("mandiri", "livin")),
        WalletBrandSpec("bri", "BRI", "BRI", 0xFF00529CL, 0xFFFFFFFFL, WalletType.BANK, listOf("bri", "brimo")),
        WalletBrandSpec("bni", "BNI", "BNI", 0xFFF15A23L, 0xFFFFFFFFL, WalletType.BANK, listOf("bni", "wondr")),
        WalletBrandSpec("bsi", "BSI", "BSI", 0xFF00A39DL, 0xFFFFFFFFL, WalletType.BANK, listOf("bsi", "byond", "syariah indonesia")),
        WalletBrandSpec("danamon", "Danamon", "DMN", 0xFFF26522L, 0xFFFFFFFFL, WalletType.BANK, listOf("danamon")),
        WalletBrandSpec("permata", "Permata", "PMT", 0xFF5C881AL, 0xFFFFFFFFL, WalletType.BANK, listOf("permata")),

        // === Investasi & Tabungan ===
        WalletBrandSpec("bibit", "Bibit", "BBT", 0xFF00AA5BL, 0xFFFFFFFFL, WalletType.INVESTMENT, listOf("bibit")),
        WalletBrandSpec("stockbit", "Stockbit", "SB", 0xFF10B981L, 0xFFFFFFFFL, WalletType.INVESTMENT, listOf("stockbit")),
        WalletBrandSpec("bareksa", "Bareksa", "BRK", 0xFF047857L, 0xFFFFFFFFL, WalletType.INVESTMENT, listOf("bareksa")),
        WalletBrandSpec("pluang", "Pluang", "PLG", 0xFF1D4ED8L, 0xFFFFFFFFL, WalletType.INVESTMENT, listOf("pluang")),
        WalletBrandSpec("pegadaian", "Pegadaian / Emas", "EMAS", 0xFF00843DL, 0xFFFACC15L, WalletType.INVESTMENT, listOf("pegadaian", "emas", "gold", "logam mulia")),
        WalletBrandSpec("deposito", "Deposito", "DEP", 0xFF0F766EL, 0xFFFFFFFFL, WalletType.SAVINGS_DEPOSIT, listOf("deposito", "tabungan berjangka"))
    )

    fun findByBrandId(brandId: String?): WalletBrandSpec? {
        if (brandId.isNullOrBlank()) return null
        val clean = brandId.removePrefix("brand:").trim().lowercase()
        return brands.firstOrNull { it.id == clean }
    }
}

object WalletBrandIconResolver {

    /**
     * Memetakan nama dompet / iconKey eksplisit / tipe dompet ke visual brand lokal offline.
     * Prioritas:
     * 1. iconKey eksplisit berawalan `brand:` (dipilih manual oleh pengguna)
     * 2. Deteksi otomatis nama dompet terhadap katalog brand (frasa panjang/spesifik lebih dulu)
     * 3. Fallback representatif berdasarkan `WalletType`
     */
    fun resolve(
        walletName: String,
        walletType: WalletType,
        explicitIconKey: String? = null
    ): ResolvedWalletVisual {
        val explicitBrand = if (explicitIconKey?.startsWith("brand:") == true) {
            WalletBrandCatalog.findByBrandId(explicitIconKey)
        } else {
            null
        }
        val detectedBrand = explicitBrand ?: detectBrandFromName(walletName)

        if (detectedBrand != null) {
            return ResolvedWalletVisual(
                brand = detectedBrand,
                fallbackType = detectedBrand.suggestedType,
                iconKey = "brand:${detectedBrand.id}",
                badgeColorHex = detectedBrand.primaryColorHex,
                badgeContentColorHex = detectedBrand.contentColorHex,
                badgeMonogram = detectedBrand.shortMonogram,
                label = detectedBrand.displayName
            )
        }

        val (colorHex, contentHex, monogram, label) = when (walletType) {
            WalletType.CASH -> Quad(0xFF15803DL, 0xFFFFFFFFL, "TUNAI", "Uang Tunai")
            WalletType.BANK -> Quad(0xFF1E3A8AL, 0xFFFFFFFFL, "BANK", "Rekening Bank")
            WalletType.EWALLET -> Quad(0xFF0369A1L, 0xFFFFFFFFL, "EWALLET", "E-Wallet")
            WalletType.CREDIT_CARD -> Quad(0xFF334155L, 0xFFFFFFFFL, "KARTU", "Kartu Kredit")
            WalletType.SAVINGS_DEPOSIT -> Quad(0xFF0F766EL, 0xFFFFFFFFL, "TABUNG", "Tabungan & Deposito")
            WalletType.INVESTMENT -> Quad(0xFF6D28D9L, 0xFFFFFFFFL, "INVEST", "Investasi")
        }

        return ResolvedWalletVisual(
            brand = null,
            fallbackType = walletType,
            iconKey = walletType.name.lowercase(),
            badgeColorHex = colorHex,
            badgeContentColorHex = contentHex,
            badgeMonogram = monogram,
            label = label
        )
    }

    fun detectBrandFromName(walletName: String): WalletBrandSpec? {
        val normalized = walletName.trim().lowercase()
        if (normalized.isEmpty()) return null

        // Cari kecocokan dengan keyword terpanjang terlebih dahulu agar "blu by bca" tidak kalah dari "bca"
        val matches = mutableListOf<Pair<Int, WalletBrandSpec>>()
        for (brand in WalletBrandCatalog.brands) {
            for (kw in brand.keywords) {
                val pattern = Regex("(^|\\b|\\s)${Regex.escape(kw)}(\\b|\\s|$)")
                if (pattern.containsMatchIn(normalized) || normalized == kw) {
                    matches.add(kw.length to brand)
                }
            }
        }
        return matches.maxByOrNull { it.first }?.second
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
