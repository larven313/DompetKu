package com.sakulokal.app.service

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume

data class ScannedReceiptDraft(
    val merchantName: String,
    val amountIdr: Long,
    val receiptCode: String?,
    val occurredAtMillis: Long?,
    val rawText: String
)

/**
 * Pembaca struk pembayaran 100% offline menggunakan ML Kit TextRecognition yang sudah dibundel di APK.
 * Hasil ekstraksi selalu ditampilkan ke pengguna untuk diperiksa dan dikonfirmasi sebelum disimpan.
 */
object ReceiptScannerHelper {

    suspend fun parseReceiptFromUri(context: Context, imageUri: Uri): Result<ScannedReceiptDraft> =
        runCatching {
            val image = InputImage.fromFilePath(context, imageUri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val rawText = suspendCancellableCoroutine { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        cont.resume(visionText.text)
                    }
                    .addOnFailureListener { err ->
                        cont.resume("")
                    }
            }
            recognizer.close()
            parseReceiptText(rawText)
        }

    fun parseReceiptText(rawText: String): ScannedReceiptDraft {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val merchant = lines.firstOrNull { line ->
            line.any { it.isLetter() } &&
                !line.contains("TOTAL", ignoreCase = true) &&
                !line.contains("STRUK", ignoreCase = true)
        }?.take(42).orEmpty()

        val totalKeywords = listOf("GRAND TOTAL", "TOTAL BAYAR", "TOTAL", "TAGIHAN", "JUMLAH", "SUBTOTAL")
        var detectedAmount = 0L

        for (line in lines.reversed()) {
            if (totalKeywords.any { line.contains(it, ignoreCase = true) }) {
                val parsed = extractHighestRupiahFromLine(line)
                if (parsed > 0L) {
                    detectedAmount = parsed
                    break
                }
            }
        }
        if (detectedAmount == 0L) {
            detectedAmount = lines.mapNotNull { line ->
                val v = extractHighestRupiahFromLine(line)
                if (v in 500L..100_000_000L) v else null
            }.maxOrNull() ?: 0L
        }

        val receiptRegex = Regex("""(?i)(?:NO\.?|INV|TRX|REF|STRUK|KODE)[:\s#-]*([A-Z0-9-]{5,24})""")
        val receiptCode = lines.firstNotNullOfOrNull { line ->
            receiptRegex.find(line)?.groupValues?.getOrNull(1)
        }

        val detectedDate = extractDateMillis(lines)

        return ScannedReceiptDraft(
            merchantName = merchant,
            amountIdr = detectedAmount,
            receiptCode = receiptCode,
            occurredAtMillis = detectedDate,
            rawText = rawText
        )
    }

    private fun extractHighestRupiahFromLine(line: String): Long {
        val numberRegex = Regex("""(?:Rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,9})""")
        return numberRegex.findAll(line)
            .mapNotNull { match ->
                val digits = match.groupValues[1].replace(".", "").replace(",", "")
                digits.toLongOrNull()
            }
            .maxOrNull() ?: 0L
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
