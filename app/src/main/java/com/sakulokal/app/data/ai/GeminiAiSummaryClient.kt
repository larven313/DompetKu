package com.sakulokal.app.data.ai

import com.sakulokal.app.domain.ai.AiAggregatePayload
import com.sakulokal.app.domain.ai.AiSummarySchedulerPolicy
import com.sakulokal.app.domain.model.AiSummaryRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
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
