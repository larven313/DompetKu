package com.sakulokal.app.domain.ai

import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.AiAgentMessage
import com.sakulokal.app.domain.model.AiAgentProposalStatus
import com.sakulokal.app.domain.model.AiAgentRole
import com.sakulokal.app.domain.model.AiAgentTransactionProposal
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.CategoryKind
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import com.sakulokal.app.domain.model.Wallet
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

object AiAgentEngine {

    private val CATEGORY_HINTS: Map<String, List<String>> = mapOf(
        "Makanan" to listOf(
            "mie", "mi ", "ayam", "bakso", "soto", "nasi", "goreng", "kopi", "coffee",
            "es teh", "teh", "minum", "makan", "sate", "martabak", "roti", "snack",
            "jajan", "kafe", "cafe", "resto", "warteg", "padang", "geprek", "seblak",
            "pizza", "burger", "susu", "boba", "matcha", "sarapan", "makan siang", "makan malam"
        ),
        "Transportasi" to listOf(
            "gojek", "goride", "gocar", "grab", "maxim", "ojol", "ojek", "taxi", "taksi",
            "bluebird", "bensin", "pertamax", "pertalite", "solar", "spbu", "parkir",
            "tol", "etoll", "e-toll", "kereta", "krl", "mrt", "lrt", "tj", "transjakarta",
            "bus", "angkot", "pesawat", "tiket"
        ),
        "Belanja" to listOf(
            "alfamart", "alfa", "indomaret", "supermarket", "shopee", "tokopedia", "lazada",
            "tiktok", "baju", "celana", "sepatu", "sabun", "shampoo", "odol", "beras",
            "telur", "sayur", "buah", "groceries", "belanja", "pasar", "minimarket"
        ),
        "Tagihan" to listOf(
            "listrik", "pln", "token", "air", "pdam", "wifi", "internet", "indihome",
            "biznet", "pulsa", "paket data", "kuota", "telkomsel", "xl", "indosat",
            "sewa", "kos", "kontrakan", "cicilan", "bpjs", "asuransi", "pajak", "netflix",
            "spotify", "youtube"
        ),
        "Kesehatan" to listOf(
            "obat", "apotek", "kimia farma", "dokter", "rumah sakit", "klinik", "vitamin",
            "skincare", "medis", "halodoc"
        ),
        "Hiburan" to listOf(
            "nonton", "bioskop", "xxi", "cgv", "game", "steam", "topup game", "karaoke",
            "konser", "liburan", "hotel", "wisata", "hangout", "main"
        ),
        "Pendidikan" to listOf(
            "buku", "kursus", "kuliah", "sekolah", "spp", "alat tulis", "print", "fotokopi"
        ),
        "Gaji" to listOf("gaji", "gajian", "payroll", "honor", "upah"),
        "Bonus" to listOf("bonus", "thr", "insentif", "komisi", "hadiah", "angpao", "cashback"),
        "Investasi" to listOf("dividen", "kupon", "return", "reksa dana", "saham", "bibit", "bareksa")
    )

    private val INCOME_KEYWORDS = listOf(
        "gaji", "gajian", "bonus", "thr", "dapat uang", "dapat ", "terima ", "pemasukan",
        "masuk ", "dividen", "komisi", "freelance", "bayaran", "jual ", "penjualan", "refund", "cashback"
    )

    private val TRANSFER_KEYWORDS = listOf("transfer ", "tf ", "pindah ", "kirim ke ")

    private val QUESTION_HINTS = listOf(
        "?", "berapa", "apa ", "apa?", "siapa", "mana", "sisa", "total", "ringkas",
        "rangkum", "analisis", "evaluasi", "paling", "terbesar", "hemat", "boros",
        "anggaran", "budget", "saldo", "dompet", "tagihan", "rekomen", "saran", "tips", "cek "
    )

    fun processLocally(
        userText: String,
        wallets: List<Wallet>,
        categories: List<Category>,
        postedTransactions: List<TransactionWithDetails>,
        budgetSummary: BudgetSummary,
        recurringRules: List<RecurringRule>,
        defaultWalletId: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): AiAgentMessage {
        val trimmed = userText.trim()
        val lower = trimmed.lowercase()

        val proposals = parseMultiTransactions(
            input = trimmed,
            wallets = wallets,
            categories = categories,
            defaultWalletId = defaultWalletId,
            nowMillis = nowMillis
        )

        if (proposals.isNotEmpty()) {
            val reply = if (proposals.size == 1) {
                "Siap! Aku sudah buatin 1 draf transaksi buat kamu. Cek dulu lalu klik Setujui ya."
            } else {
                "Siap! Aku sudah buatin ${proposals.size} draf transaksi dari catatan singkatmu. Cek lagi lalu klik Setujui."
            }
            return AiAgentMessage(
                id = UUID.randomUUID().toString(),
                role = AiAgentRole.ASSISTANT,
                text = reply,
                proposals = proposals,
                isAiGenerated = false,
                createdAtMillis = nowMillis
            )
        }

        val answer = answerLocalQuestion(
            lowerQuestion = lower,
            wallets = wallets,
            categories = categories,
            postedTransactions = postedTransactions,
            budgetSummary = budgetSummary,
            recurringRules = recurringRules,
            nowMillis = nowMillis
        )
        return AiAgentMessage(
            id = UUID.randomUUID().toString(),
            role = AiAgentRole.ASSISTANT,
            text = answer,
            proposals = emptyList(),
            isAiGenerated = false,
            createdAtMillis = nowMillis
        )
    }

    fun parseMultiTransactions(
        input: String,
        wallets: List<Wallet>,
        categories: List<Category>,
        defaultWalletId: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AiAgentTransactionProposal> {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || wallets.isEmpty()) return emptyList()

        // Hindari mem-parse pertanyaan murni tanpa nominal
        val hasNumber = Regex("""\d""").containsMatchIn(trimmed)
        if (!hasNumber) return emptyList()

        val globalDateMillis = detectRelativeDateMillis(trimmed, nowMillis)
        val globalWallet = detectSharedWallet(trimmed, wallets)
        val cleanedInput = trimmed
            .replace(
                Regex(
                    """\b(?:semua|semuanya|all)\s+(?:pake|pakai|via|dari|lewat|menggunakan|ke)\s+[a-zA-Z0-9\s._-]+$""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .replace(Regex("""\b(?:kemarin|hari ini|tadi|\d+\s*hari\s*lalu)\b""", RegexOption.IGNORE_CASE), "")
            .trim()

        val segments = cleanedInput
            .split(Regex("""[,;\n]+|\s+(?:dan|sama|trus|terus)\s+""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<AiAgentTransactionProposal>()
        val fallbackWalletId = defaultWalletId?.takeIf { id -> wallets.any { it.id == id } }
            ?: wallets.first().id

        for (seg in segments) {
            val segLower = seg.lowercase()
            val amount = extractShorthandAmount(seg) ?: continue
            if (amount <= 0L) continue

            val isTransfer = TRANSFER_KEYWORDS.any { segLower.startsWith(it) || segLower.contains(" $it") } &&
                segLower.contains(" ke ")
            val isIncome = !isTransfer && INCOME_KEYWORDS.any { segLower.contains(it) }
            val type = when {
                isTransfer -> TransactionType.TRANSFER
                isIncome -> TransactionType.INCOME
                else -> TransactionType.EXPENSE
            }

            val guessed = linkedSetOf<String>()
            var resolvedWalletId = globalWallet?.id
            var resolvedDestWalletId: Long? = null

            if (isTransfer) {
                val matchedWallets = findWalletsInOrder(segLower, wallets)
                if (matchedWallets.size >= 2) {
                    resolvedWalletId = matchedWallets[0].id
                    resolvedDestWalletId = matchedWallets[1].id
                } else if (matchedWallets.size == 1) {
                    resolvedWalletId = globalWallet?.id ?: fallbackWalletId
                    resolvedDestWalletId = matchedWallets[0].id
                    guessed.add("dompet asal")
                } else {
                    resolvedWalletId = fallbackWalletId
                    resolvedDestWalletId = wallets.firstOrNull { it.id != fallbackWalletId }?.id
                    guessed.add("dompet")
                }
            } else {
                val segWallet = findBestWalletMatch(segLower, wallets)
                if (segWallet != null) {
                    resolvedWalletId = segWallet.id
                } else if (resolvedWalletId == null) {
                    resolvedWalletId = fallbackWalletId
                    guessed.add("dompet")
                } else {
                    guessed.add("dompet")
                }
            }

            val categoryId = if (type == TransactionType.TRANSFER) {
                null
            } else {
                val cat = guessCategory(segLower, type, categories)
                if (cat != null) {
                    guessed.add("kategori")
                    cat.id
                } else {
                    null
                }
            }

            val merchant = cleanMerchantLabel(seg, wallets)
                .ifBlank {
                    when (type) {
                        TransactionType.TRANSFER -> "Transfer Saldo"
                        TransactionType.INCOME -> "Pemasukan"
                        else -> "Pengeluaran"
                    }
                }

            val dateMillis = detectRelativeDateMillis(seg, globalDateMillis)
            result.add(
                AiAgentTransactionProposal(
                    id = UUID.randomUUID().toString(),
                    type = type,
                    amountIdr = amount,
                    merchantName = merchant,
                    note = seg.take(120),
                    walletId = resolvedWalletId ?: fallbackWalletId,
                    destinationWalletId = resolvedDestWalletId,
                    categoryId = categoryId,
                    occurredAtMillis = dateMillis,
                    guessedFields = guessed.toList(),
                    status = AiAgentProposalStatus.PENDING
                )
            )
        }

        return result
    }

    private fun extractShorthandAmount(text: String): Long? {
        val patterns = listOf(
            Regex("""(?:rp\.?\s*)?(\d+(?:[.,]\d+)?)\s*(jt|juta)\b""", RegexOption.IGNORE_CASE) to 1_000_000.0,
            Regex("""(?:rp\.?\s*)?(\d+(?:[.,]\d+)?)\s*(k|rb|ribu)\b""", RegexOption.IGNORE_CASE) to 1_000.0
        )
        for ((regex, multiplier) in patterns) {
            val match = regex.find(text) ?: continue
            val normalized = match.groupValues[1].replace(",", ".")
            val value = normalized.toDoubleOrNull() ?: continue
            val total = Math.round(value * multiplier)
            if (total > 0L) return total
        }

        val fullMatch = Regex("""(?:rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,12})(?:[.,]00)?\b""", RegexOption.IGNORE_CASE)
            .find(text)
        if (fullMatch != null) {
            val digits = fullMatch.groupValues[1].filter { it.isDigit() }
            return digits.toLongOrNull()?.takeIf { it > 0L }
        }
        return null
    }

    private fun detectSharedWallet(input: String, wallets: List<Wallet>): Wallet? {
        val sharedRegex = Regex(
            """\b(?:semua|semuanya|all)\s+(?:pake|pakai|via|dari|lewat|menggunakan|ke)\s+([a-zA-Z0-9\s._-]+)$""",
            RegexOption.IGNORE_CASE
        )
        val match = sharedRegex.find(input.trim())
        if (match != null) {
            return findBestWalletMatch(match.groupValues[1].trim().lowercase(), wallets)
        }
        val tailMatch = Regex(
            """\b(?:pake|pakai|via|menggunakan)\s+([a-zA-Z0-9._-]+)$""",
            RegexOption.IGNORE_CASE
        ).find(input.trim())
        if (tailMatch != null) {
            return findBestWalletMatch(tailMatch.groupValues[1].trim().lowercase(), wallets)
        }
        return null
    }

    private fun findBestWalletMatch(textLower: String, wallets: List<Wallet>): Wallet? {
        return wallets.firstOrNull { wallet ->
            val wName = wallet.name.lowercase()
            if (wName.isNotBlank() && textLower.contains(wName)) return@firstOrNull true
            val tokens = wName.split(Regex("""[^a-z0-9]+""")).filter { it.length >= 3 && it != "bank" && it != "uang" }
            tokens.any { token -> Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(textLower) }
        } ?: if (textLower.contains("tunai") || textLower.contains("cash")) {
            wallets.firstOrNull {
                it.name.contains("cash", ignoreCase = true) || it.name.contains("tunai", ignoreCase = true)
            }
        } else {
            null
        }
    }

    private fun findWalletsInOrder(textLower: String, wallets: List<Wallet>): List<Wallet> {
        val hits = mutableListOf<Pair<Int, Wallet>>()
        for (wallet in wallets) {
            val tokens = wallet.name.lowercase()
                .split(Regex("""[^a-z0-9]+"""))
                .filter { it.length >= 3 && it != "bank" && it != "uang" }
            var bestIdx = -1
            for (token in tokens) {
                val m = Regex("""\b${Regex.escape(token)}\b""").find(textLower)
                if (m != null && (bestIdx == -1 || m.range.first < bestIdx)) {
                    bestIdx = m.range.first
                }
            }
            if (bestIdx >= 0) {
                hits.add(bestIdx to wallet)
            }
        }
        return hits.sortedBy { it.first }.map { it.second }.distinctBy { it.id }
    }

    private fun guessCategory(
        textLower: String,
        type: TransactionType,
        categories: List<Category>
    ): Category? {
        val targetKind = if (type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        val pool = categories.filter { it.kind == targetKind }
        if (pool.isEmpty()) return null

        for ((groupKey, keywords) in CATEGORY_HINTS) {
            if (keywords.any { textLower.contains(it) }) {
                pool.firstOrNull { it.name.contains(groupKey, ignoreCase = true) }?.let { return it }
            }
        }

        // Cocokkan langsung dengan nama kategori user
        pool.firstOrNull { cat ->
            val words = cat.name.lowercase().split(Regex("""[^a-z0-9]+""")).filter { it.length >= 3 }
            words.any { textLower.contains(it) }
        }?.let { return it }

        return pool.firstOrNull { it.parentId == null } ?: pool.firstOrNull()
    }

    private fun cleanMerchantLabel(segment: String, wallets: List<Wallet>): String {
        var cleaned = segment
            .replace(Regex("""(?:rp\.?\s*)?\d+(?:[.,]\d+)*\s*(?:jt|juta|k|rb|ribu)?\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\b(?:pake|pakai|via|dari|lewat|menggunakan|sebesar|senilai|transfer|tf|buat|beli)\b""", RegexOption.IGNORE_CASE), " ")
        for (wallet in wallets) {
            wallet.name.split(Regex("""[^a-zA-Z0-9]+"""))
                .filter { it.length >= 3 && !it.equals("bank", true) && !it.equals("uang", true) }
                .forEach { tok ->
                    cleaned = cleaned.replace(Regex("""\b${Regex.escape(tok)}\b""", RegexOption.IGNORE_CASE), " ")
                }
        }
        cleaned = cleaned.replace(Regex("""\b(?:ke|di|dan|cash|tunai)\s*$""", RegexOption.IGNORE_CASE), " ")
        cleaned = cleaned.replace(Regex("""\s+"""), " ").trim(' ', ',', '.', '-', ':')
        return cleaned.take(40).replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    private fun detectRelativeDateMillis(text: String, fallbackMillis: Long): Long {
        val lower = text.lowercase()
        val zone = ZoneId.systemDefault()
        val baseDate = java.time.Instant.ofEpochMilli(fallbackMillis).atZone(zone).toLocalDate()
        val daysAgoMatch = Regex("""(\d+)\s*hari\s*lalu""").find(lower)
        val targetDate: LocalDate = when {
            daysAgoMatch != null -> baseDate.minusDays(daysAgoMatch.groupValues[1].toLongOrNull() ?: 0L)
            lower.contains("kemarin") -> baseDate.minusDays(1)
            else -> baseDate
        }
        return if (targetDate == baseDate) {
            fallbackMillis
        } else {
            targetDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
    }

    private fun answerLocalQuestion(
        lowerQuestion: String,
        wallets: List<Wallet>,
        categories: List<Category>,
        postedTransactions: List<TransactionWithDetails>,
        budgetSummary: BudgetSummary,
        recurringRules: List<RecurringRule>,
        nowMillis: Long
    ): String {
        val fmt = { v: Long -> IndonesianFormatters.formatRupiah(v) }
        val totalBalance = wallets.sumOf { it.balanceIdr }
        val startOfMonth = LocalDate.now().withDayOfMonth(1)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val monthTxs = postedTransactions.filter { it.transaction.occurredAt >= startOfMonth }
        val monthExpense = monthTxs
            .filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amountIdr + it.transaction.interestOrFeeIdr }
        val monthIncome = monthTxs
            .filter { it.transaction.type == TransactionType.INCOME }
            .sumOf { it.transaction.amountIdr }

        return when {
            lowerQuestion.contains("saldo") || lowerQuestion.contains("dompet") || lowerQuestion.contains("uangku") -> {
                val breakdown = wallets.sortedByDescending { it.balanceIdr }
                    .take(6)
                    .joinToString("\n") { "• ${it.name}: ${fmt(it.balanceIdr)}" }
                "Total saldo di ${wallets.size} dompet aktifmu saat ini ${fmt(totalBalance)}:\n$breakdown"
            }

            lowerQuestion.contains("anggaran") || lowerQuestion.contains("budget") || lowerQuestion.contains("sisa") -> {
                if (budgetSummary.items.isEmpty()) {
                    "Kamu belum mengatur pos anggaran gaji. Buka tab Rencana → Anggaran Gaji untuk mulai membagi persen gaji."
                } else {
                    val lines = budgetSummary.items.take(6).joinToString("\n") { a ->
                        "• ${a.allocation.name}: sisa ${fmt(a.remainingIdr)} dari ${fmt(a.allocatedIdr)}"
                    }
                    "Ringkasan sisa anggaran periode ini (basis ${fmt(budgetSummary.salaryBasisIdr)}):\n$lines"
                }
            }

            lowerQuestion.contains("terbesar") || lowerQuestion.contains("boros") || lowerQuestion.contains("pengeluaran") -> {
                val byCat = monthTxs
                    .filter { it.transaction.type == TransactionType.EXPENSE }
                    .groupBy { it.category?.name ?: "Tanpa Kategori" }
                    .mapValues { (_, list) -> list.sumOf { it.transaction.amountIdr + it.transaction.interestOrFeeIdr } }
                    .entries.sortedByDescending { it.value }
                    .take(5)
                if (byCat.isEmpty()) {
                    "Belum ada pengeluaran tercatat di bulan ini."
                } else {
                    val lines = byCat.joinToString("\n") { "• ${it.key}: ${fmt(it.value)}" }
                    "Total pengeluaran bulan ini ${fmt(monthExpense)} (pemasukan ${fmt(monthIncome)}).\nKategori terbesar:\n$lines"
                }
            }

            lowerQuestion.contains("berulang") || lowerQuestion.contains("tagihan") || lowerQuestion.contains("rutin") -> {
                val active = recurringRules.filter { it.isActive }
                if (active.isEmpty()) {
                    "Belum ada jadwal tagihan/pemasukan berulang yang aktif."
                } else {
                    val lines = active.take(6).joinToString("\n") { r ->
                        "• ${r.title}: ${if (r.amountIdr > 0) fmt(r.amountIdr) else "Belum diisi nominal"}"
                    }
                    "Ada ${active.size} jadwal berulang aktif:\n$lines"
                }
            }

            else -> {
                val looksLikeQuestion = QUESTION_HINTS.any { lowerQuestion.contains(it) }
                if (looksLikeQuestion) {
                    "Ringkasan singkat bulan ini:\n" +
                        "• Total saldo dompet: ${fmt(totalBalance)}\n" +
                        "• Pemasukan bulan ini: ${fmt(monthIncome)}\n" +
                        "• Pengeluaran bulan ini: ${fmt(monthExpense)}\n\n" +
                        "Untuk mencatat banyak transaksi sekaligus, tulis contoh: \"mie ayam 25k, es teh 5k, gojek 8k semua pake cash\"."
                } else {
                    "Aku belum menemukan nominal transaksi dari pesanmu. Coba tulis singkat seperti:\n" +
                        "\"mie ayam 25k, es teh 5k, gojek 8k semua pake bca\"\n" +
                        "atau tanyakan \"Sisa anggaran bulan ini?\" / \"Saldo semua dompet?\"."
                }
            }
        }
    }
}
