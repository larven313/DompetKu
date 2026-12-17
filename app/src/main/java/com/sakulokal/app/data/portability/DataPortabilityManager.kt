package com.sakulokal.app.data.portability

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.sakulokal.app.domain.formatter.IndonesianFormatters
import com.sakulokal.app.domain.model.CashflowSummary
import com.sakulokal.app.domain.model.ImportedTransactionEntry
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.TransactionWithDetails
import kotlinx.coroutines.suspendCancellableCoroutine
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume

enum class ExportDateRangePreset(val label: String, val fileSuffix: String) {
    TODAY("Hari Ini", "hari_ini"),
    THIS_WEEK("Minggu Ini", "minggu_ini"),
    THIS_MONTH("Bulan Ini", "bulan_ini"),
    ALL_TIME("Sepanjang Masa", "sepanjang_masa"),
    CUSTOM("Custom", "custom")
}

data class ExportDateFilter(
    val preset: ExportDateRangePreset = ExportDateRangePreset.ALL_TIME,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null
)

/**
 * Parser murni Kotlin/JVM untuk CSV, Excel tabel, dan teks baris PDF sehingga mudah diuji unit test.
 */
object PortabilityParsers {

    val exportHeaders = listOf(
        "Tanggal",
        "Tipe",
        "Nominal",
        "Biaya Admin",
        "Dompet Sumber",
        "Dompet Tujuan",
        "Kategori",
        "Sub Kategori",
        "Judul",
        "Catatan",
        "Kode Struk"
    )

    private val isoDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    private val acceptedDateFormatters: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US),
        DateTimeFormatter.ofPattern("d/M/yyyy", Locale.US),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.US),
        DateTimeFormatter.ofPattern("d-M-yyyy", Locale.US),
        DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US),
        DateTimeFormatter.ofPattern("dd/MM/yy", Locale.US),
        DateTimeFormatter.ofPattern("dd-MM-yy", Locale.US),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale("id", "ID")),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd MMM yyyy").toFormatter(Locale("id", "ID")),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd MMM yyyy").toFormatter(Locale.ENGLISH)
    )

    private val idMonthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale("id", "ID"))

    fun resolveExportBounds(
        filter: ExportDateFilter,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<Long?, Long?> {
        return when (filter.preset) {
            ExportDateRangePreset.TODAY -> {
                val start = referenceDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = referenceDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                start to end
            }
            ExportDateRangePreset.THIS_WEEK -> {
                val monday = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val start = monday.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = monday.plusDays(7).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                start to end
            }
            ExportDateRangePreset.THIS_MONTH -> {
                val monthStart = referenceDate.withDayOfMonth(1)
                val start = monthStart.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = monthStart.plusMonths(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                start to end
            }
            ExportDateRangePreset.ALL_TIME -> null to null
            ExportDateRangePreset.CUSTOM -> {
                val rawStart = filter.customStartMillis ?: filter.customEndMillis
                val rawEnd = filter.customEndMillis ?: filter.customStartMillis
                if (rawStart == null || rawEnd == null) {
                    val start = referenceDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val end = referenceDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                    start to end
                } else {
                    val startDate = Instant.ofEpochMilli(minOf(rawStart, rawEnd)).atZone(zoneId).toLocalDate()
                    val endDate = Instant.ofEpochMilli(maxOf(rawStart, rawEnd)).atZone(zoneId).toLocalDate()
                    val start = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                    val end = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                    start to end
                }
            }
        }
    }

    fun filterTransactionsForExport(
        transactions: List<TransactionWithDetails>,
        filter: ExportDateFilter,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<TransactionWithDetails> {
        val (startMillis, endMillis) = resolveExportBounds(filter, referenceDate, zoneId)
        return transactions.filter { item ->
            val tx = item.transaction
            if (tx.deletedAt != null || tx.isDraft) return@filter false
            val matchesStart = startMillis == null || tx.occurredAt >= startMillis
            val matchesEnd = endMillis == null || tx.occurredAt <= endMillis
            matchesStart && matchesEnd
        }
    }

    fun formatExportRangeLabel(
        filter: ExportDateFilter,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val (startMillis, endMillis) = resolveExportBounds(filter, referenceDate, zoneId)
        return when (filter.preset) {
            ExportDateRangePreset.TODAY -> "Hari Ini (${IndonesianFormatters.formatDate(startMillis!!, zoneId)})"
            ExportDateRangePreset.THIS_WEEK ->
                "Minggu Ini (${IndonesianFormatters.formatDate(startMillis!!, zoneId)} – ${IndonesianFormatters.formatDate(endMillis!!, zoneId)})"
            ExportDateRangePreset.THIS_MONTH -> "Bulan Ini (${referenceDate.format(idMonthYearFormatter)})"
            ExportDateRangePreset.ALL_TIME -> "Sepanjang Masa"
            ExportDateRangePreset.CUSTOM ->
                "Custom (${IndonesianFormatters.formatDate(startMillis!!, zoneId)} – ${IndonesianFormatters.formatDate(endMillis!!, zoneId)})"
        }
    }

    fun suggestedExportFileName(
        prefix: String,
        extension: String,
        filter: ExportDateFilter,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val (startMillis, endMillis) = resolveExportBounds(filter, referenceDate, zoneId)
        val suffix = when (filter.preset) {
            ExportDateRangePreset.TODAY -> "hari_ini_${referenceDate.format(isoDateFormatter)}"
            ExportDateRangePreset.THIS_WEEK -> {
                val startStr = Instant.ofEpochMilli(startMillis!!).atZone(zoneId).toLocalDate().format(isoDateFormatter)
                "minggu_ini_$startStr"
            }
            ExportDateRangePreset.THIS_MONTH -> "bulan_ini_${referenceDate.year}_${referenceDate.monthValue.toString().padStart(2, '0')}"
            ExportDateRangePreset.ALL_TIME -> "sepanjang_masa"
            ExportDateRangePreset.CUSTOM -> {
                val s = Instant.ofEpochMilli(startMillis!!).atZone(zoneId).toLocalDate().format(isoDateFormatter)
                val e = Instant.ofEpochMilli(endMillis!!).atZone(zoneId).toLocalDate().format(isoDateFormatter)
                "${s}_sd_$e"
            }
        }
        return "${prefix}_$suffix.$extension"
    }

    fun buildCsvString(transactions: List<TransactionWithDetails>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM agar Excel Windows membuka karakter dengan benar
        sb.appendLine(exportHeaders.joinToString(",") { escapeCsv(it) })
        val zone = ZoneId.systemDefault()
        transactions.forEach { item ->
            val tx = item.transaction
            val dateStr = Instant.ofEpochMilli(tx.occurredAt).atZone(zone).toLocalDate().format(isoDateFormatter)
            val typeStr = typeLabel(tx.type)
            val row = listOf(
                dateStr,
                typeStr,
                tx.amountIdr.toString(),
                tx.interestOrFeeIdr.toString(),
                item.sourceWallet.name,
                item.destinationWallet?.name.orEmpty(),
                item.category?.name.orEmpty(),
                item.subCategory?.name.orEmpty(),
                tx.merchantName,
                tx.note,
                tx.receiptCode.orEmpty()
            )
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun buildTemplateCsvString(): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(exportHeaders.joinToString(",") { escapeCsv(it) })
        val sampleRows = listOf(
            listOf("2026-12-01", "Pemasukan", "8500000", "0", "Bank BSI", "", "Gaji", "Gaji Pokok", "Gaji Desember", "Contoh pemasukan", ""),
            listOf("2026-12-03", "Pengeluaran", "450000", "0", "OVO", "", "Tagihan & Utilitas", "Listrik", "Token Listrik PLN", "Contoh pengeluaran", ""),
            listOf("2026-12-04", "Transfer", "500000", "2500", "Bank BSI", "GoPay", "", "", "Top Up GoPay", "Contoh transfer antardompet", "")
        )
        sampleRows.forEach { r ->
            sb.appendLine(r.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun parseCsvText(rawText: String): List<ImportedTransactionEntry> {
        val cleanText = rawText.removePrefix("\uFEFF").trim()
        if (cleanText.isEmpty()) return emptyList()

        val firstLine = cleanText.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
        val delimiter = detectDelimiter(firstLine)
        val matrix = parseCsvMatrix(cleanText, delimiter)
        return mapRowsToEntries(matrix)
    }

    fun mapRowsToEntries(matrix: List<List<String>>): List<ImportedTransactionEntry> {
        val nonEmpty = matrix.filter { row -> row.any { it.isNotBlank() } }
        if (nonEmpty.isEmpty()) return emptyList()

        val headerCandidate = nonEmpty.first().map { it.trim().lowercase() }
        val hasHeader = headerCandidate.any { col ->
            col.contains("tanggal") || col.contains("date") || col.contains("tgl") ||
                col.contains("nominal") || col.contains("amount") || col.contains("jumlah") ||
                col.contains("kategori") || col.contains("category") || col.contains("dompet") || col.contains("wallet")
        }

        val headers = if (hasHeader) headerCandidate else exportHeaders.map { it.lowercase() }
        val dataRows = if (hasHeader) nonEmpty.drop(1) else nonEmpty

        fun findCol(vararg keywords: String): Int {
            return headers.indexOfFirst { h -> keywords.any { kw -> h == kw || h.contains(kw) } }
        }

        val dateCol = findCol("tanggal", "date", "tgl", "waktu").let { if (it >= 0) it else 0 }
        val typeCol = findCol("tipe", "type", "jenis", "arus")
        val amountCol = findCol("nominal", "amount", "jumlah", "total", "nilai").let { if (it >= 0) it else 2 }
        val feeCol = findCol("biaya admin", "admin", "fee", "biaya")
        val sourceWalletCol = findCol("dompet sumber", "sumber", "dompet", "wallet", "rekening", "akun")
        val destWalletCol = findCol("dompet tujuan", "tujuan", "destination")
        val categoryCol = findCol("kategori", "category")
        val subCategoryCol = findCol("sub kategori", "subkategori", "sub")
        val titleCol = findCol("judul", "merchant", "toko", "deskripsi", "uraian", "title")
        val noteCol = findCol("catatan", "keterangan", "note", "memo")
        val receiptCol = findCol("kode struk", "struk", "receipt", "ref")

        val hasSignedAmounts = typeCol < 0 && dataRows.any { row ->
            parseRupiahStringWithSign(row.getOrNull(amountCol).orEmpty()).second
        }

        val entries = mutableListOf<ImportedTransactionEntry>()
        for (row in dataRows) {
            val rawAmount = row.getOrNull(amountCol).orEmpty()
            val (parsedAbsAmount, isNegativeAmount) = parseRupiahStringWithSign(rawAmount)
            if (parsedAbsAmount <= 0L) continue

            val rawType = if (typeCol >= 0) row.getOrNull(typeCol).orEmpty() else ""
            val resolvedType = parseTransactionType(
                rawType = rawType,
                isNegativeAmount = isNegativeAmount,
                hasPositiveIndicator = hasSignedAmounts || rawAmount.trim().startsWith("+"),
                destWallet = row.getOrNull(destWalletCol)
            )

            val rawDate = row.getOrNull(dateCol).orEmpty()
            val occurredAt = parseDateString(rawDate) ?: System.currentTimeMillis()
            val fee = if (feeCol >= 0) parseRupiahStringWithSign(row.getOrNull(feeCol).orEmpty()).first else 0L

            val sourceWallet = if (sourceWalletCol >= 0) {
                row.getOrNull(sourceWalletCol).orEmpty().trim().ifBlank { "Uang Cash" }
            } else {
                "Uang Cash"
            }
            val destWallet = if (destWalletCol >= 0) row.getOrNull(destWalletCol)?.trim()?.ifBlank { null } else null
            val rawCat = if (categoryCol >= 0) row.getOrNull(categoryCol)?.trim()?.ifBlank { null } else null
            var cat = rawCat
            var subCat = if (subCategoryCol >= 0) row.getOrNull(subCategoryCol)?.trim()?.ifBlank { null } else null
            if (subCat == null && subCategoryCol < 0 && rawCat != null && rawCat.contains(" - ")) {
                val parts = rawCat.split(" - ", limit = 2)
                cat = parts[0].trim().ifBlank { null }
                subCat = parts.getOrNull(1)?.trim()?.ifBlank { null }
            }
            val title = if (titleCol >= 0) row.getOrNull(titleCol).orEmpty().trim() else ""
            val note = if (noteCol >= 0) row.getOrNull(noteCol).orEmpty().trim() else ""
            val receipt = if (receiptCol >= 0) row.getOrNull(receiptCol)?.trim()?.ifBlank { null } else null

            entries.add(
                ImportedTransactionEntry(
                    occurredAt = occurredAt,
                    type = resolvedType,
                    amountIdr = parsedAbsAmount,
                    feeIdr = fee,
                    sourceWalletName = sourceWallet,
                    destinationWalletName = destWallet,
                    categoryName = cat,
                    subCategoryName = subCat,
                    merchantName = if (resolvedType == TransactionType.TRANSFER) title.ifBlank { "Transfer" } else "",
                    note = note.ifBlank { title },
                    receiptCode = receipt
                )
            )
        }
        return entries
    }

    /**
     * Mengekstrak baris-baris transaksi dari teks hasil OCR/ekstraksi PDF laporan keuangan atau mutasi.
     */
    fun parsePdfTextLines(rawText: String): List<ImportedTransactionEntry> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val dateRegex = Regex("""(\d{4}[-/]\d{2}[-/]\d{2}|\d{1,2}[-/]\d{1,2}[-/]\d{2,4}|\d{1,2}\s+(?:Jan|Feb|Mar|Apr|Mei|May|Jun|Jul|Agu|Aug|Sep|Okt|Oct|Nov|Des|Dec)[a-z]*\s+\d{4})""", RegexOption.IGNORE_CASE)
        val moneyRegex = Regex("""([+-]?\s*(?:Rp\.?\s*)?\d{1,3}(?:[.,]\d{3})+|[+-]?\s*Rp\.?\s*\d{4,12})""", RegexOption.IGNORE_CASE)

        val results = mutableListOf<ImportedTransactionEntry>()
        for (line in lines) {
            val dateMatch = dateRegex.find(line) ?: continue
            val afterDate = line.substring(dateMatch.range.last + 1)
            val moneyMatches = moneyRegex.findAll(afterDate).toList()
            if (moneyMatches.isEmpty()) continue

            val chosenMoney = moneyMatches.last()
            val (amount, isNeg) = parseRupiahStringWithSign(chosenMoney.value)
            if (amount < 100L) continue

            val occurredAt = parseDateString(dateMatch.value) ?: System.currentTimeMillis()
            val middleText = afterDate.substring(0, chosenMoney.range.first)
                .replace("|", " ")
                .replace("  ", " ")
                .trim()

            val lowerLine = line.lowercase()
            val txType = when {
                lowerLine.contains("transfer") -> TransactionType.TRANSFER
                lowerLine.contains("pemasukan") || lowerLine.contains("income") ||
                    lowerLine.contains("gaji") || lowerLine.contains("kredit") ||
                    chosenMoney.value.trim().startsWith("+") -> TransactionType.INCOME
                isNeg -> TransactionType.EXPENSE
                else -> TransactionType.EXPENSE
            }

            val cleanTitle = middleText
                .replace(Regex("""(?i)\b(pengeluaran|pemasukan|transfer|expense|income)\b"""), "")
                .trim()
                .ifBlank { "Transaksi PDF" }
                .take(48)

            results.add(
                ImportedTransactionEntry(
                    occurredAt = occurredAt,
                    type = txType,
                    amountIdr = amount,
                    sourceWalletName = "Dompet Impor",
                    categoryName = if (txType == TransactionType.INCOME) "Gaji" else "Lainnya",
                    merchantName = cleanTitle,
                    note = "Diimpor dari dokumen PDF"
                )
            )
        }
        return results
    }

    fun parseRupiahStringWithSign(raw: String): Pair<Long, Boolean> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L to false
        val isNegative = trimmed.startsWith("-") || (trimmed.startsWith("(") && trimmed.endsWith(")"))
        // Hapus pecahan desimal ,00 atau .00 di akhir angka jika ada
        val withoutDecimals = trimmed.replace(Regex("""[.,]\d{2}$"""), "")
        val digitsOnly = withoutDecimals.filter { it.isDigit() }
        val amount = digitsOnly.toLongOrNull() ?: 0L
        return amount to isNegative
    }

    fun parseDateString(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        // Nomor seri tanggal Excel (mis. 45658)
        val serial = trimmed.toDoubleOrNull()
        if (serial != null && serial in 20_000.0..80_000.0) {
            val epochDayDate = LocalDate.of(1899, 12, 30).plusDays(serial.toLong())
            return epochDayDate.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }

        val normalized = trimmed
            .replace("Mei", "Mei", ignoreCase = true)
            .replace("Agu", "Agu", ignoreCase = true)
        for (fmt in acceptedDateFormatters) {
            val parsed = runCatching { LocalDate.parse(normalized, fmt) }.getOrNull()
            if (parsed != null) {
                return parsed.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        return null
    }

    private fun parseTransactionType(
        rawType: String,
        isNegativeAmount: Boolean,
        hasPositiveIndicator: Boolean,
        destWallet: String?
    ): TransactionType {
        val t = rawType.trim().lowercase()
        return when {
            t.contains("transfer") || t.contains("pindah") -> TransactionType.TRANSFER
            t.contains("pemasukan") || t.contains("income") || t.contains("masuk") || t == "cr" || t == "kredit" -> TransactionType.INCOME
            t.contains("pengeluaran") || t.contains("expense") || t.contains("keluar") || t == "db" || t == "debit" -> TransactionType.EXPENSE
            !destWallet.isNullOrBlank() -> TransactionType.TRANSFER
            isNegativeAmount -> TransactionType.EXPENSE
            hasPositiveIndicator -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
    }

    private fun typeLabel(type: TransactionType): String = when (type) {
        TransactionType.INCOME -> "Pemasukan"
        TransactionType.EXPENSE -> "Pengeluaran"
        TransactionType.TRANSFER -> "Transfer"
        TransactionType.ADJUSTMENT -> "Penyesuaian"
        else -> type.name
    }

    private fun detectDelimiter(headerLine: String): Char {
        val commas = headerLine.count { it == ',' }
        val semis = headerLine.count { it == ';' }
        val tabs = headerLine.count { it == '\t' }
        return when {
            tabs >= commas && tabs >= semis && tabs > 0 -> '\t'
            semis > commas -> ';'
            else -> ','
        }
    }

    private fun parseCsvMatrix(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        var currentCell = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        currentCell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(currentCell.toString().trim())
                    currentCell = StringBuilder()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(currentCell.toString().trim())
                    currentCell = StringBuilder()
                    if (currentRow.any { it.isNotEmpty() }) {
                        rows.add(currentRow)
                    }
                    currentRow = mutableListOf()
                }
                else -> currentCell.append(ch)
            }
            i++
        }
        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentCell.toString().trim())
            if (currentRow.any { it.isNotEmpty() }) {
                rows.add(currentRow)
            }
        }
        return rows
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains(';')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}

/**
 * Penanganan Import & Export 100% offline untuk format CSV, Excel (.xlsx), dan PDF.
 */
object DataPortabilityManager {

    fun exportCsv(outputStream: OutputStream, transactions: List<TransactionWithDetails>) {
        outputStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write(PortabilityParsers.buildCsvString(transactions))
        }
    }

    fun exportCsvTemplate(outputStream: OutputStream) {
        outputStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write(PortabilityParsers.buildTemplateCsvString())
        }
    }

    fun exportXlsx(outputStream: OutputStream, transactions: List<TransactionWithDetails>) {
        val zone = ZoneId.systemDefault()
        val isoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

        val rowsXml = buildString {
            // Baris 1: Header
            append("""<row r="1">""")
            PortabilityParsers.exportHeaders.forEachIndexed { colIdx, header ->
                val ref = "${colLetter(colIdx)}1"
                append("""<c r="$ref" s="1" t="inlineStr"><is><t>${xmlEscape(header)}</t></is></c>""")
            }
            append("</row>")

            // Baris data transaksi
            transactions.forEachIndexed { idx, item ->
                val rowNum = idx + 2
                val tx = item.transaction
                val dateStr = Instant.ofEpochMilli(tx.occurredAt).atZone(zone).toLocalDate().format(isoFmt)
                val typeStr = when (tx.type) {
                    TransactionType.INCOME -> "Pemasukan"
                    TransactionType.EXPENSE -> "Pengeluaran"
                    TransactionType.TRANSFER -> "Transfer"
                    TransactionType.ADJUSTMENT -> "Penyesuaian"
                    else -> tx.type.name
                }
                append("""<row r="$rowNum">""")
                val values = listOf(
                    dateStr,
                    typeStr,
                    tx.amountIdr.toString(),
                    tx.interestOrFeeIdr.toString(),
                    item.sourceWallet.name,
                    item.destinationWallet?.name.orEmpty(),
                    item.category?.name.orEmpty(),
                    item.subCategory?.name.orEmpty(),
                    tx.merchantName,
                    tx.note,
                    tx.receiptCode.orEmpty()
                )
                values.forEachIndexed { colIdx, v ->
                    val ref = "${colLetter(colIdx)}$rowNum"
                    if (colIdx == 2 || colIdx == 3) {
                        append("""<c r="$ref" s="2" t="n"><v>${v.toLongOrNull() ?: 0L}</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(v)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
        }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Transaksi DompetKu" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="#,##0"/>
  </numFmts>
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF064E3B"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""

        val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cols>
    <col min="1" max="1" width="14" customWidth="1"/>
    <col min="2" max="2" width="14" customWidth="1"/>
    <col min="3" max="4" width="16" customWidth="1"/>
    <col min="5" max="8" width="20" customWidth="1"/>
    <col min="9" max="10" width="26" customWidth="1"/>
    <col min="11" max="11" width="18" customWidth="1"/>
  </cols>
  <sheetData>$rowsXml</sheetData>
</worksheet>"""

        ZipOutputStream(outputStream).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypesXml)
            writeZipEntry(zos, "_rels/.rels", rootRelsXml)
            writeZipEntry(zos, "xl/workbook.xml", workbookXml)
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml)
            writeZipEntry(zos, "xl/styles.xml", stylesXml)
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    fun exportPdf(
        outputStream: OutputStream,
        transactions: List<TransactionWithDetails>,
        summary: CashflowSummary,
        periodLabel: String = "Siklus Saat Ini"
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val headerBgPaint = Paint().apply { color = Color.parseColor("#064E3B") }
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A7F3D0")
            textSize = 10f
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val incomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#047857")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val expensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BE123C")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas

        // Header banner halaman 1
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 82f, headerBgPaint)
        canvas.drawText("Laporan Keuangan DompetKu", margin, 36f, headerTitlePaint)
        canvas.drawText(
            "Periode: $periodLabel  •  Offline ${IndonesianFormatters.formatDate(System.currentTimeMillis())}",
            margin,
            56f,
            headerSubPaint
        )

        var y = 106f
        canvas.drawText("Ringkasan Periode ($periodLabel)", margin, y, sectionTitlePaint)
        y += 18f
        canvas.drawText("Kekayaan Bersih saat ini : ${IndonesianFormatters.formatRupiah(summary.netWorthIdr)}", margin, y, bodyPaint)
        y += 14f
        canvas.drawText("Total Pemasukan Periode  : ${IndonesianFormatters.formatRupiah(summary.totalIncomeIdr, showPlusSign = true)}", margin, y, incomePaint)
        y += 14f
        canvas.drawText("Total Pengeluaran Periode: ${IndonesianFormatters.formatRupiah(-summary.totalExpenseIdr)}", margin, y, expensePaint)
        y += 14f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 18f

        canvas.drawText("Daftar Transaksi (${transactions.size})", margin, y, sectionTitlePaint)
        y += 16f

        val zone = ZoneId.systemDefault()
        val rowIsoFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

        transactions.forEach { item ->
            if (y > pageHeight - 44f) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 42f
                canvas.drawText("Lanjutan Daftar Transaksi - Halaman $pageNumber", margin, y, mutedPaint)
                y += 18f
            }

            val tx = item.transaction
            val dateStr = Instant.ofEpochMilli(tx.occurredAt).atZone(zone).toLocalDate().format(rowIsoFmt)
            val typeStr = when (tx.type) {
                TransactionType.INCOME -> "Pemasukan"
                TransactionType.EXPENSE -> "Pengeluaran"
                TransactionType.TRANSFER -> "Transfer"
                TransactionType.ADJUSTMENT -> "Penyesuaian"
                else -> tx.type.name
            }
            val title = tx.merchantName.ifBlank { item.subCategory?.name ?: item.category?.name ?: typeStr }.take(24)
            val catStr = (item.subCategory?.name ?: item.category?.name ?: item.sourceWallet.name).take(16)
            val amtPaint = when (tx.type) {
                TransactionType.INCOME -> incomePaint
                TransactionType.EXPENSE, TransactionType.DEBT_REPAY -> expensePaint
                else -> bodyPaint
            }
            val signed = when (tx.type) {
                TransactionType.INCOME -> tx.amountIdr
                TransactionType.EXPENSE, TransactionType.DEBT_REPAY -> -(tx.amountIdr + tx.interestOrFeeIdr)
                else -> tx.amountIdr
            }

            canvas.drawText("$dateStr  |  $typeStr  |  $title  |  $catStr", margin, y, bodyPaint)
            val amtStr = IndonesianFormatters.formatRupiah(signed, tx.type == TransactionType.INCOME)
            val amtWidth = amtPaint.measureText(amtStr)
            canvas.drawText(amtStr, pageWidth - margin - amtWidth, y, amtPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 13f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    suspend fun parseImportFile(
        context: Context,
        uri: Uri,
        explicitName: String? = null
    ): Result<List<ImportedTransactionEntry>> = runCatching {
        val displayName = explicitName ?: resolveDisplayName(context, uri)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val lowerName = displayName.lowercase()

        when {
            lowerName.endsWith(".xlsx") || mime.contains("spreadsheetml") -> {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    parseXlsxStream(stream)
                } ?: throw IllegalStateException("Tidak dapat membuka file Excel")
            }
            lowerName.endsWith(".pdf") || mime.contains("pdf") -> {
                parsePdfFromUri(context, uri)
            }
            else -> {
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes().toString(StandardCharsets.UTF_8)
                } ?: throw IllegalStateException("Tidak dapat membaca file CSV")
                PortabilityParsers.parseCsvText(raw)
            }
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx).orEmpty()
            }
        }
        return uri.lastPathSegment.orEmpty()
    }

    private fun parseXlsxStream(inputStream: InputStream): List<ImportedTransactionEntry> {
        val zipEntries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val out = ByteArrayOutputStream()
                    zis.copyTo(out)
                    zipEntries[entry.name] = out.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = zipEntries["xl/sharedStrings.xml"]?.let(::parseSharedStrings) ?: emptyList()
        val sheetBytes = zipEntries["xl/worksheets/sheet1.xml"]
            ?: zipEntries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return emptyList()

        val matrix = parseSheetXml(sheetBytes, sharedStrings)
        return PortabilityParsers.mapRowsToEntries(matrix)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var inSi = false
        var inText = false
        var buf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            buf = StringBuilder()
                        }
                        "t" -> if (inSi) inText = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inText) buf.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inText = false
                        "si" -> {
                            inSi = false
                            list.add(buf.toString())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

        var currentRow = mutableMapOf<Int, String>()
        var currentColIdx = -1
        var currentType = ""
        var inValue = false
        var inInlineText = false
        var valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableMapOf()
                        "c" -> {
                            val cellRef = parser.getAttributeValue(null, "r").orEmpty()
                            currentColIdx = colIndexFromRef(cellRef)
                            currentType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuf = StringBuilder()
                        }
                        "v" -> inValue = true
                        "t" -> if (currentType == "inlineStr") inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valueBuf.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            if (currentColIdx >= 0) {
                                val raw = valueBuf.toString().trim()
                                val resolved = when (currentType) {
                                    "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                    else -> raw
                                }
                                currentRow[currentColIdx] = resolved
                            }
                            currentColIdx = -1
                        }
                        "row" -> {
                            val maxCol = currentRow.keys.maxOrNull() ?: -1
                            if (maxCol >= 0) {
                                val list = MutableList(maxCol + 1) { idx -> currentRow[idx].orEmpty() }
                                rows.add(list)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private suspend fun parsePdfFromUri(context: Context, uri: Uri): List<ImportedTransactionEntry> {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Tidak dapat membuka dokumen PDF")

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val combinedText = StringBuilder()

        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val pageLimit = renderer.pageCount.coerceAtMost(15)
                for (i in 0 until pageLimit) {
                    renderer.openPage(i).use { page ->
                        val targetWidth = (page.width * 2).coerceIn(720, 1440)
                        val targetHeight = (page.height * (targetWidth.toFloat() / page.width)).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val image = InputImage.fromBitmap(bitmap, 0)
                        val pageText = suspendCancellableCoroutine { cont ->
                            recognizer.process(image)
                                .addOnSuccessListener { visionText -> cont.resume(visionText.text) }
                                .addOnFailureListener { cont.resume("") }
                        }
                        bitmap.recycle()
                        combinedText.appendLine(pageText)
                    }
                }
            }
        }
        recognizer.close()
        return PortabilityParsers.parsePdfTextLines(combinedText.toString())
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun colIndexFromRef(cellRef: String): Int {
        var col = 0
        for (ch in cellRef) {
            if (ch.isLetter()) {
                col = col * 26 + (ch.uppercaseChar().code - 'A'.code + 1)
            } else {
                break
            }
        }
        return col - 1
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
