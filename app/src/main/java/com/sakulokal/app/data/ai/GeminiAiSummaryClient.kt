package com.sakulokal.app.data.ai

import com.sakulokal.app.domain.ai.AiAggregatePayload
import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.model.AiAgentMessage
import com.sakulokal.app.domain.model.AiAgentProposalStatus
import com.sakulokal.app.domain.model.AiAgentRole
import com.sakulokal.app.domain.model.AiAgentTransactionProposal
import com.sakulokal.app.domain.model.AiSummaryRecord
import com.sakulokal.app.domain.model.BudgetSummary
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Klien REST ringan untuk Google Gemini (gemini-2.5-flash) tanpa menyimpan data di cloud.
 * Hanya mengirim statistik agregat (tanpa nomor rekening, PIN, maupun teks notifikasi mentah).
 */
@Singleton
class GeminiAiSummaryClient @Inject constructor() {

    suspend fun generateStructuredSummary(
        apiKey: String,
        payload: AiAggregatePayload,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AiSummaryRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = """
                Anda adalah analis keuangan pribadi untuk aplikasi offline DompetKu.
                Analisis data agregat pengeluaran & pemasukan berikut dalam Bahasa Indonesia yang ringkas, empatik, praktis, dan jelas:
                ${payload.toAnonymizedPromptJson()}

                Berikan respons JSON valid dengan tepat 5 key string berikut:
                1. "overviewSummary": 2-4 kalimat ringkas kondisi pengeluaran periode ini dan perbandingannya.
                2. "mostExtravagantPoint": 1-2 kalimat tentang pos/kategori paling boros.
                3. "mostFrugalPoint": 1-2 kalimat tentang pos/kebiasaan paling hemat.
                4. "whatToKeepPoint": 1-2 kalimat tentang hal positif yang harus dipertahankan.
                5. "whatToChangePoint": 1-2 kalimat tentang langkah konkret yang harus diubah.
            """.trimIndent()

            val responseText = callGeminiGenerateContent(
                apiKey = apiKey,
                prompt = prompt,
                expectJson = true
            )
            val parsed = parseStructuredJson(responseText)
            val cacheKey = AiSummarySchedulerPolicy.cacheKeyFor(
                periodType = payload.periodType,
                customStartMillis = payload.rangeStartMillis,
                customEndMillis = payload.rangeEndMillis
            )
            AiSummaryRecord(
                cacheKey = cacheKey,
                periodType = payload.periodType,
                rangeStartMillis = payload.rangeStartMillis,
                rangeEndMillis = payload.rangeEndMillis,
                overviewSummary = parsed.optString("overviewSummary").ifBlank { "Ringkasan AI berhasil dibuat." },
                mostExtravagantPoint = parsed.optString("mostExtravagantPoint").ifBlank { "-" },
                mostFrugalPoint = parsed.optString("mostFrugalPoint").ifBlank { "-" },
                whatToKeepPoint = parsed.optString("whatToKeepPoint").ifBlank { "-" },
                whatToChangePoint = parsed.optString("whatToChangePoint").ifBlank { "-" },
                isAiGenerated = true,
                updatedAtMillis = nowMillis,
                updatedDateKey = AiSummarySchedulerPolicy.dateKeyFor(nowMillis)
            )
        }
    }

    suspend fun askFinancialQuestion(
        apiKey: String,
        question: String,
        payload: AiAggregatePayload
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = """
                Anda adalah asisten analis keuangan pribadi DompetKu. Jawab pertanyaan pengguna dalam Bahasa Indonesia yang singkat, padat (maksimal 5 kalimat), berbasis angka aktual di bawah:
                Data Agregat: ${payload.toAnonymizedPromptJson()}
                Pertanyaan Pengguna: "${question.trim().take(300)}"
            """.trimIndent()
            callGeminiGenerateContent(
                apiKey = apiKey,
                prompt = prompt,
                expectJson = false
            ).trim()
        }
    }

    suspend fun runAiAgentPrompt(
        apiKey: String,
        userText: String,
        wallets: List<Wallet>,
        categories: List<Category>,
        budgetSummary: BudgetSummary,
        monthIncomeIdr: Long,
        monthExpenseIdr: Long,
        defaultWalletId: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AiAgentMessage> = withContext(Dispatchers.IO) {
        runCatching {
            val today = LocalDate.now()
            val walletsJson = JSONArray().apply {
                wallets.forEach { w ->
                    put(
                        JSONObject().apply {
                            put("id", w.id)
                            put("name", w.name)
                            put("type", w.type.name)
                            put("balanceIdr", w.balanceIdr)
                        }
                    )
                }
            }
            val categoriesJson = JSONArray().apply {
                categories.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("kind", c.kind.name)
                        }
                    )
                }
            }
            val budgetJson = JSONArray().apply {
                budgetSummary.items.forEach { a ->
                    put(
                        JSONObject().apply {
                            put("name", a.allocation.name)
                            put("targetIdr", a.allocatedIdr)
                            put("spentIdr", a.usedIdr)
                            put("remainingIdr", a.remainingIdr)
                        }
                    )
                }
            }

            val prompt = """
                Anda adalah Asisten AI Keuangan pribadi DompetKu (Bahasa Indonesia, santai tapi jelas & rapi).
                Tanggal hari ini: $today
                Dompet tersedia (tanpa nomor rekening): $walletsJson
                Kategori tersedia: $categoriesJson
                Ringkasan bulan ini: pemasukan=$monthIncomeIdr, pengeluaran=$monthExpenseIdr
                Alokasi anggaran: $budgetJson
                Default walletId jika tidak disebut: ${defaultWalletId ?: wallets.firstOrNull()?.id ?: 0}

                Pesan pengguna: "${userText.trim().take(500)}"

                Tugas:
                - Jika pengguna menyebut 1 atau lebih transaksi (bahkan singkat seperti "mie ayam 25k, es teh 5k, gojek 8k semua pake blu"), pecah menjadi daftar proposals.
                - Pahami singkatan nominal Indonesia: k/rb/ribu = x1000, jt/juta = x1000000.
                - Jika pengguna bertanya soal saldo, anggaran, pengeluaran, atau tips keuangan, jawab akurat di "reply" berdasarkan angka di atas dan biarkan "proposals" kosong [].
                - Kembalikan HANYA JSON valid dengan struktur persis:
                {
                  "reply": "string singkat & ramah",
                  "proposals": [
                    {
                      "type": "EXPENSE" | "INCOME" | "TRANSFER",
                      "merchantName": "nama singkat item/toko",
                      "amountIdr": 25000,
                      "walletId": 1,
                      "destinationWalletId": null,
                      "categoryId": 1,
                      "dateYmd": "$today",
                      "guessedFields": ["kategori", "dompet"]
                    }
                  ]
                }
            """.trimIndent()

            val responseText = callGeminiGenerateContent(
                apiKey = apiKey,
                prompt = prompt,
                expectJson = true
            )
            val parsed = parseStructuredJson(responseText)
            val replyText = parsed.optString("reply").ifBlank {
                "Siap, ini hasil analisis dari catatanmu."
            }
            val arr = parsed.optJSONArray("proposals") ?: JSONArray()
            val validWalletIds = wallets.map { it.id }.toSet()
            val fallbackWalletId = defaultWalletId?.takeIf { it in validWalletIds }
                ?: wallets.firstOrNull()?.id ?: 0L
            val validCategoryIds = categories.map { it.id }.toSet()
            val zone = ZoneId.systemDefault()

            val proposals = mutableListOf<AiAgentTransactionProposal>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val amt = obj.optLong("amountIdr", 0L)
                if (amt <= 0L) continue
                val type = when (obj.optString("type").uppercase()) {
                    "INCOME" -> TransactionType.INCOME
                    "TRANSFER" -> TransactionType.TRANSFER
                    else -> TransactionType.EXPENSE
                }
                val rawWalletId = obj.optLong("walletId", fallbackWalletId)
                val walletId = if (rawWalletId in validWalletIds) rawWalletId else fallbackWalletId
                val destWalletId = if (type == TransactionType.TRANSFER && !obj.isNull("destinationWalletId")) {
                    obj.optLong("destinationWalletId", -1L).takeIf { it in validWalletIds && it != walletId }
                } else {
                    null
                }
                val catId = if (type != TransactionType.TRANSFER && !obj.isNull("categoryId")) {
                    obj.optLong("categoryId", -1L).takeIf { it in validCategoryIds }
                } else {
                    null
                }
                val dateYmd = obj.optString("dateYmd").trim()
                val occurredAt = runCatching {
                    LocalDate.parse(dateYmd).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                }.getOrDefault(nowMillis)
                val guessed = mutableListOf<String>()
                val gArr = obj.optJSONArray("guessedFields")
                if (gArr != null) {
                    for (g in 0 until gArr.length()) {
                        val txt = gArr.optString(g).trim()
                        if (txt.isNotEmpty()) guessed.add(txt)
                    }
                }
                proposals.add(
                    AiAgentTransactionProposal(
                        id = UUID.randomUUID().toString(),
                        type = type,
                        amountIdr = amt,
                        merchantName = obj.optString("merchantName").trim().ifBlank { "Transaksi" }.take(48),
                        note = obj.optString("merchantName").trim().take(120),
                        walletId = walletId,
                        destinationWalletId = destWalletId,
                        categoryId = catId,
                        occurredAtMillis = occurredAt,
                        guessedFields = guessed,
                        status = AiAgentProposalStatus.PENDING
                    )
                )
            }

            AiAgentMessage(
                id = UUID.randomUUID().toString(),
                role = AiAgentRole.ASSISTANT,
                text = replyText,
                proposals = proposals,
                isAiGenerated = true,
                createdAtMillis = nowMillis
            )
        }
    }

    private fun callGeminiGenerateContent(
        apiKey: String,
        prompt: String,
        expectJson: Boolean
    ): String {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
        val body = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.35)
                    if (expectJson) {
                        put("responseMimeType", "application/json")
                    }
                }
            )
        }

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        try {
            conn.outputStream.use { os ->
                os.write(body.toString().toByteArray(StandardCharsets.UTF_8))
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Gemini API HTTP $code")
            }

            val root = JSONObject(rawResponse)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Respons Gemini kosong")
            val first = candidates.optJSONObject(0)
                ?: throw IllegalStateException("Kandidat Gemini tidak ditemukan")
            val content = first.optJSONObject("content")
                ?: throw IllegalStateException("Konten Gemini kosong")
            val parts = content.optJSONArray("parts")
                ?: throw IllegalStateException("Parts Gemini kosong")
            return buildString {
                for (i in 0 until parts.length()) {
                    append(parts.optJSONObject(i)?.optString("text").orEmpty())
                }
            }.trim()
        } finally {
            conn.disconnect()
        }
    }

    private fun parseStructuredJson(raw: String): JSONObject {
        val cleaned = raw
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return JSONObject(cleaned)
    }
}
