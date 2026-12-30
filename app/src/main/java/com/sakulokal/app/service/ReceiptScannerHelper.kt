package com.sakulokal.app.service

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume

data class ScannedReceiptDraft(
    val merchantName: String,
    val amountIdr: Long,
    val receiptCode: String?,
    val occurredAtMillis: Long?,
    val rawText: String,
    val matchedProfileName: String? = null,
    val confidenceNote: String = ""
)

/**
 * Pembaca struk pembayaran 100% offline menggunakan ML Kit TextRecognition + profil latihan lokal.
 * Mendukung koreksi pengguna (mis. struk Alfamart/Indomaret) agar ekstraksi berikutnya jauh lebih akurat.
 */
object ReceiptScannerHelper {

    private const val PREFS_NAME = "sakulokal_receipt_training_prefs"
    private const val KEY_PROFILES = "receipt_training_profiles_json"

    private val IGNORE_LINE_KEYWORDS = listOf(
        "KEMBALI", "KEMBALIAN", "CHANGE", "TUNAI", "CASH", "DEBIT CARD", "CREDIT CARD",
        "BAYAR TUNAI", "UANG BAYAR", "DISKON", "DISC", "POTONGAN", "HEMAT", "ANDA HEMAT",
        "VOUCHER", "POIN", "POINT", "MEMBER", "PPN", "TAX", "DPP", "PAJAK",
        "NPWP", "TELP", "TLP", "PHONE", "HP", "FAX", "CALL CENTER", "WHATSAPP", "WWW.",
        "TERIMA KASIH", "THANK YOU", "KRITIK", "SARAN", "LAYANAN", "QTY", "PCS", "ITEM"
    )

    private val STRONG_TOTAL_KEYWORDS = listOf(
        "TOTAL BELANJA", "TOTAL BAYAR", "GRAND TOTAL", "TOTAL HARGA",
        "JUMLAH BAYAR", "TOTAL TAGIHAN", "TOTAL NETT", "TOTAL AKHIR",
        "BAYAR QRIS", "TOTAL QRIS", "TOTAL TRANSAKSI", "NET TOTAL", "AMOUNT DUE"
    )

    private val WEAK_TOTAL_KEYWORDS = listOf(
        "TOTAL", "TAGIHAN", "JUMLAH"
    )

    fun loadTrainingProfiles(context: Context): List<ReceiptTrainingProfile> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return decodeProfilesJson(raw)
    }

    fun saveTrainingProfile(context: Context, profile: ReceiptTrainingProfile): List<ReceiptTrainingProfile> {
        val existing = loadTrainingProfiles(context).toMutableList()
        val key = profile.merchantKeyword.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return existing

        val idx = existing.indexOfFirst { it.merchantKeyword.trim().lowercase(Locale.ROOT) == key }
        val now = System.currentTimeMillis()
        if (idx >= 0) {
            val prev = existing[idx]
            existing[idx] = prev.copy(
                totalLabelHint = profile.totalLabelHint.ifBlank { prev.totalLabelHint },
                useNextLine = profile.useNextLine,
                sampleText = profile.sampleText.ifBlank { prev.sampleText },
                correctedAmountIdr = if (profile.correctedAmountIdr > 0L) profile.correctedAmountIdr else prev.correctedAmountIdr,
                sampleCount = prev.sampleCount + 1,
                updatedAt = now
            )
        } else {
            val nextId = (existing.maxOfOrNull { it.id } ?: 0L) + 1L
            existing.add(
                0,
                profile.copy(
                    id = if (profile.id == 0L) nextId else profile.id,
                    merchantKeyword = profile.merchantKeyword.trim(),
                    updatedAt = now
                )
            )
        }
        persistProfiles(context, existing)
        return existing
    }

    fun deleteTrainingProfiles(context: Context, ids: Collection<Long>): List<ReceiptTrainingProfile> {
        val idSet = ids.toSet()
        val updated = loadTrainingProfiles(context).filterNot { it.id in idSet }
        persistProfiles(context, updated)
        return updated
    }

    private fun persistProfiles(context: Context, profiles: List<ReceiptTrainingProfile>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PROFILES, encodeProfilesJson(profiles)).apply()
    }

    fun encodeProfilesJson(profiles: List<ReceiptTrainingProfile>): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("merchantKeyword", p.merchantKeyword)
                    put("totalLabelHint", p.totalLabelHint)
                    put("useNextLine", p.useNextLine)
                    put("sampleText", p.sampleText.take(2000))
                    put("correctedAmountIdr", p.correctedAmountIdr)
                    put("sampleCount", p.sampleCount)
                    put("updatedAt", p.updatedAt)
                }
            )
        }
        return arr.toString()
    }

    fun decodeProfilesJson(raw: String): List<ReceiptTrainingProfile> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    ReceiptTrainingProfile(
                        id = obj.optLong("id", (i + 1).toLong()),
                        merchantKeyword = obj.optString("merchantKeyword", ""),
                        totalLabelHint = obj.optString("totalLabelHint", ""),
                        useNextLine = obj.optBoolean("useNextLine", false),
                        sampleText = obj.optString("sampleText", ""),
                        correctedAmountIdr = obj.optLong("correctedAmountIdr", 0L),
                        sampleCount = obj.optInt("sampleCount", 1),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }.filter { it.merchantKeyword.isNotBlank() }
    }.getOrDefault(emptyList())

    suspend fun extractRawTextFromUri(context: Context, imageUri: Uri): Result<String> = runCatching {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        cont.resume(visionText.text)
                    }
                    .addOnFailureListener {
                        cont.resume("")
                    }
            }
        } finally {
            recognizer.close()
        }
    }

    suspend fun parseReceiptFromUri(
        context: Context,
        imageUri: Uri,
        profiles: List<ReceiptTrainingProfile>? = null
    ): Result<ScannedReceiptDraft> = runCatching {
        val rawText = extractRawTextFromUri(context, imageUri).getOrThrow()
        val training = profiles ?: loadTrainingProfiles(context)
        parseReceiptText(rawText, training)
    }

    /**
     * Mempelajari label & posisi nominal total dari teks struk contoh + total benar yang diberikan user.
     */
    fun learnProfileFromExample(
        merchantName: String,
        rawText: String,
        correctTotalIdr: Long
    ): ReceiptTrainingProfile {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var learnedLabel = ""
        var useNextLine = false

        if (correctTotalIdr > 0L && lines.isNotEmpty()) {
            for (i in lines.indices.reversed()) {
                val amounts = extractRupiahCandidates(lines[i])
                if (correctTotalIdr in amounts) {
                    val labelPart = extractLabelPrefix(lines[i])
                    if (labelPart.length >= 3) {
                        learnedLabel = labelPart
                        useNextLine = false
                        break
                    } else if (i > 0) {
                        val prevLabel = extractLabelPrefix(lines[i - 1])
                        if (prevLabel.length >= 3 && !isIgnoredLine(prevLabel)) {
                            learnedLabel = prevLabel
                            useNextLine = true
                            break
                        }
                    }
                }
            }
        }

        val fallbackKeyword = merchantName.trim().ifBlank {
            detectMerchant(lines)
        }.ifBlank { "Toko" }

        return ReceiptTrainingProfile(
            merchantKeyword = fallbackKeyword,
            totalLabelHint = learnedLabel,
            useNextLine = useNextLine,
            sampleText = rawText.take(2000),
            correctedAmountIdr = correctTotalIdr.coerceAtLeast(0L)
        )
    }

    fun parseReceiptText(
        rawText: String,
        trainingProfiles: List<ReceiptTrainingProfile> = emptyList()
    ): ScannedReceiptDraft {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val lowerAll = rawText.lowercase(Locale.ROOT)

        // 1. Cek apakah cocok dengan data latih user terlebih dahulu
        val matchedProfile = trainingProfiles
            .filter { it.merchantKeyword.isNotBlank() }
            .sortedByDescending { it.updatedAt }
            .firstOrNull { lowerAll.contains(it.merchantKeyword.trim().lowercase(Locale.ROOT)) }

        val merchant = matchedProfile?.merchantKeyword?.takeIf { it.isNotBlank() }
            ?: detectMerchant(lines)

        var detectedAmount = 0L
        var confidenceNote = ""

        // 2. Prioritas #1: Gunakan label hasil training user
        if (matchedProfile != null && matchedProfile.totalLabelHint.isNotBlank()) {
            val hint = matchedProfile.totalLabelHint.trim().lowercase(Locale.ROOT)
            for (i in lines.indices.reversed()) {
                val lineLower = lines[i].lowercase(Locale.ROOT)
                if (lineLower.contains(hint) && !isIgnoredLine(lines[i])) {
                    val candidate = if (matchedProfile.useNextLine && i + 1 < lines.size) {
                        extractBestAmountFromLine(lines[i + 1])
                            .takeIf { it > 0L } ?: extractBestAmountFromLine(lines[i])
                    } else {
                        extractBestAmountFromLine(lines[i])
                            .takeIf { it > 0L }
                            ?: if (i + 1 < lines.size) extractBestAmountFromLine(lines[i + 1]) else 0L
                    }
                    if (candidate in 100L..100_000_000L) {
                        detectedAmount = candidate
                        confidenceNote = "Menggunakan data latih ${matchedProfile.merchantKeyword}"
                        break
                    }
                }
            }
        }

        // 3. Prioritas #2: Kata kunci total kuat (satu baris atau baris berikutnya)
        if (detectedAmount == 0L) {
            detectedAmount = findAmountByKeywords(lines, STRONG_TOTAL_KEYWORDS)
            if (detectedAmount > 0L) {
                confidenceNote = "Terdeteksi dari baris Total Bayar"
            }
        }

        // 4. Prioritas #3: Kata kunci total umum (bukan subtotal, bukan kembali/tunai/diskon)
        if (detectedAmount == 0L) {
            detectedAmount = findAmountByKeywords(
                lines = lines,
                keywords = WEAK_TOTAL_KEYWORDS,
                excludeSubstrings = listOf("SUBTOTAL", "SUB TOTAL", "SUB-TOTAL", "ITEM")
            )
            if (detectedAmount > 0L) {
                confidenceNote = "Terdeteksi dari baris Total"
            }
        }

        // 5. Prioritas #4: Subtotal (fallback terakhir berbasis label)
        if (detectedAmount == 0L) {
            detectedAmount = findAmountByKeywords(lines, listOf("SUBTOTAL", "SUB TOTAL", "SUB-TOTAL"))
            if (detectedAmount > 0L) {
                confidenceNote = "Terdeteksi dari Subtotal — mohon periksa kembali"
            }
        }

        // 6. Prioritas #5: Nilai Rupiah masuk akal terbesar dari baris yang bukan kembalian/tunai/diskon
        if (detectedAmount == 0L) {
            detectedAmount = lines
                .filterNot { isIgnoredLine(it) }
                .flatMap { extractRupiahCandidates(it) }
                .filter { it in 500L..50_000_000L }
                .maxOrNull() ?: 0L
            if (detectedAmount > 0L) {
                confidenceNote = "Estimasi otomatis — mohon koreksi bila kurang tepat"
            }
        }

        val receiptRegex = Regex("""(?i)(?:NO\.?|INV|TRX|REF|STRUK|KODE|BON)[:\s#-]*([A-Z0-9-]{5,24})""")
        val receiptCode = lines.firstNotNullOfOrNull { line ->
            receiptRegex.find(line)?.groupValues?.getOrNull(1)
        }

        val detectedDate = extractDateMillis(lines)

        return ScannedReceiptDraft(
            merchantName = merchant,
            amountIdr = detectedAmount,
            receiptCode = receiptCode,
            occurredAtMillis = detectedDate,
            rawText = rawText,
            matchedProfileName = matchedProfile?.merchantKeyword,
            confidenceNote = confidenceNote
        )
    }

    private fun detectMerchant(lines: List<String>): String {
        val knownBrands = listOf(
            "Alfamart", "Alfamidi", "Indomaret", "Super Indo", "Hypermart",
            "Transmart", "Lotte Mart", "Circle K", "FamilyMart", "Lawson",
            "Kopi Kenangan", "Fore Coffee", "Starbucks", "Janji Jiwa",
            "Mixue", "KFC", "McDonald", "Solaria", "HokBen", "Kimia Farma",
            "Century", "Guardian", "Watsons", "Pertamina", "Shell"
        )
        val joined = lines.take(8).joinToString(" ")
        knownBrands.firstOrNull { joined.contains(it, ignoreCase = true) }?.let { return it }

        return lines.firstOrNull { line ->
            line.any { it.isLetter() } &&
                !line.contains("TOTAL", ignoreCase = true) &&
                !line.contains("STRUK", ignoreCase = true) &&
                !line.contains("KASIR", ignoreCase = true) &&
                !line.contains("NPWP", ignoreCase = true) &&
                !line.contains("SELAMAT", ignoreCase = true) &&
                line.length >= 3
        }?.take(42).orEmpty()
    }

    private fun findAmountByKeywords(
        lines: List<String>,
        keywords: List<String>,
        excludeSubstrings: List<String> = emptyList()
    ): Long {
        for (i in lines.indices.reversed()) {
            val line = lines[i]
            val upper = line.uppercase(Locale.ROOT)
            if (isIgnoredLine(line)) continue
            if (excludeSubstrings.any { upper.contains(it) }) continue
            if (keywords.any { upper.contains(it) }) {
                val sameLine = extractBestAmountFromLine(line)
                if (sameLine in 100L..100_000_000L) return sameLine
                if (i + 1 < lines.size && !isIgnoredLine(lines[i + 1])) {
                    val nextLine = extractBestAmountFromLine(lines[i + 1])
                    if (nextLine in 100L..100_000_000L) return nextLine
                }
                if (i > 0 && !isIgnoredLine(lines[i - 1]) && lines[i - 1].count { it.isDigit() } >= 3) {
                    val prevLine = extractBestAmountFromLine(lines[i - 1])
                    if (prevLine in 100L..100_000_000L) return prevLine
                }
            }
        }
        return 0L
    }

    private fun isIgnoredLine(line: String): Boolean {
        val upper = line.uppercase(Locale.ROOT)
        if (IGNORE_LINE_KEYWORDS.any { upper.contains(it) }) {
            // Jangan abaikan jika baris benar-benar bertuliskan TOTAL BAYAR / GRAND TOTAL / TOTAL BELANJA
            if (STRONG_TOTAL_KEYWORDS.any { upper.contains(it) }) return false
            return true
        }
        return false
    }

    private fun extractLabelPrefix(line: String): String {
        val cleaned = line
            .replace(Regex("""(?:Rp\.?|IDR)\s*[0-9OoIl|SB.,\s-]+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2})?"""), "")
            .replace(Regex("""[:=]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.take(36)
    }

    private fun extractBestAmountFromLine(line: String): Long =
        extractRupiahCandidates(line).filter { it in 100L..100_000_000L }.lastOrNull() ?: 0L

    /**
     * Ekstraksi nominal Rupiah yang tahan terhadap:
     * - desimal sen (,00 / .00) sehingga Rp 105.000,00 -> 105000 (bukan 10500000)
     * - typo OCR ringan di dalam token angka (O->0, l/I/|->1, S->5)
     * - pemisah ribuan titik/koma atau spasi
     */
    fun extractRupiahCandidates(line: String): List<Long> {
        // Hindari tanggal (dd/mm/yyyy) dan jam (HH:mm)
        val sanitized = line
            .replace(Regex("""\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b"""), " ")
            .replace(Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b"""), " ")

        val tokenRegex = Regex("""(?i)(?:rp\.?\s*)?([0-9][0-9OoIl|.,]{2,15})""")
        val results = mutableListOf<Long>()
        for (match in tokenRegex.findAll(sanitized)) {
            val rawToken = match.groupValues[1]
            // Lewati kode telepon / barcode sangat panjang tanpa pemisah ribuan
            val hasSep = rawToken.contains('.') || rawToken.contains(',')
            if (!hasSep && rawToken.length > 9) continue

            val fixed = rawToken
                .replace('O', '0')
                .replace('o', '0')
                .replace('l', '1')
                .replace('I', '1')
                .replace('|', '1')
                .replace('S', '5')
                .trimEnd('.', ',')

            // Buang desimal 2 digit di akhir (contoh: 105.000,00 atau 45,500.00 atau 105000,00)
            val withoutDecimals = fixed.replace(Regex("""[.,]\d{2}$"""), "")
            val digitsOnly = withoutDecimals.filter { it.isDigit() }
            if (digitsOnly.length < 3 || digitsOnly.length > 9) continue

            val value = digitsOnly.toLongOrNull() ?: continue
            if (value in 100L..100_000_000L) {
                // Abaikan tahun murni seperti 2024/2025/2026 tanpa prefix Rp atau separator
                if (!hasSep && !match.value.contains("rp", ignoreCase = true) && value in 1990L..2040L) {
                    continue
                }
                results.add(value)
            }
        }
        return results
    }

    private fun extractDateMillis(lines: List<String>): Long? {
        val dateRegex = Regex("""(\d{2})[/-](\d{2})[/-](\d{2,4})""")
        val match = lines.firstNotNullOfOrNull { dateRegex.find(it) } ?: return null
        val (d, m, yRaw) = match.destructured
        val y = if (yRaw.length == 2) "20$yRaw" else yRaw
        return runCatching {
            val fmt = SimpleDateFormat("dd/MM/yyyy", Locale("id", "ID"))
            fmt.parse("$d/$m/$y")?.time
        }.getOrNull()
    }
}
