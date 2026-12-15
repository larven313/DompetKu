package com.sakulokal.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.sakulokal.app.BuildConfig
import com.sakulokal.app.domain.update.AppUpdateVersionComparator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class ReleaseUpdateInfo(
    val versionTag: String,
    val releaseName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val info: ReleaseUpdateInfo) : UpdateCheckResult
}

@Singleton
class GitHubAppUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("sakulokal_updater", Context.MODE_PRIVATE)

    fun getConfiguredRepository(): String {
        val saved = prefs.getString("github_repo", null)?.trim()
        return if (!saved.isNullOrBlank()) saved else BuildConfig.GITHUB_REPOSITORY
    }

    fun saveConfiguredRepository(ownerRepo: String) {
        prefs.edit().putString("github_repo", ownerRepo.trim()).apply()
    }

    suspend fun checkLatestRelease(ownerRepo: String): Result<UpdateCheckResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanedRepo = ownerRepo.trim()
                require(AppUpdateVersionComparator.isValidOwnerRepo(cleanedRepo)) {
                    "Format repository harus 'username/nama-repo'"
                }

                val apiUrl = URL("https://api.github.com/repos/$cleanedRepo/releases/latest")
                val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "SakuLokal/${BuildConfig.VERSION_NAME}")
                }

                try {
                    val code = conn.responseCode
                    if (code == 404) {
                        throw IllegalStateException(
                            "Rilis tidak ditemukan (pastikan repo Public dan sudah memiliki GitHub Release)"
                        )
                    }
                    if (code !in 200..299) {
                        throw IllegalStateException("Gagal memeriksa pembaruan (HTTP $code)")
                    }

                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name", "").trim()
                    val releaseName = json.optString("name", tagName)
                    val notes = json.optString("body", "")
                    val assets = json.optJSONArray("assets")

                    var apkUrl = ""
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url", "")
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    if (tagName.isBlank() || apkUrl.isBlank()) {
                        throw IllegalStateException("File APK belum tersedia di rilis terbaru")
                    }
                    if (!apkUrl.startsWith("https://")) {
                        throw IllegalStateException("Tautan unduhan wajib menggunakan HTTPS")
                    }

                    if (AppUpdateVersionComparator.isNewerVersion(tagName, BuildConfig.VERSION_NAME)) {
                        UpdateCheckResult.UpdateAvailable(
                            ReleaseUpdateInfo(
                                versionTag = tagName,
                                releaseName = releaseName,
                                releaseNotes = notes,
                                apkDownloadUrl = apkUrl,
                                apkSizeBytes = apkSize
                            )
                        )
                    } else {
                        UpdateCheckResult.UpToDate
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(downloadUrl.startsWith("https://")) { "URL unduhan harus HTTPS" }

            val updatesDir = File(context.cacheDir, "updates").apply {
                if (exists()) listFiles()?.forEach { it.delete() }
                mkdirs()
            }
            val targetFile = File(updatesDir, "SakuLokal-update.apk")

            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "SakuLokal/${BuildConfig.VERSION_NAME}")
            }

            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Gagal mengunduh APK (HTTP ${conn.responseCode})")
                }
                val totalBytes = conn.contentLengthLong
                var downloadedBytes = 0L
                val buffer = ByteArray(16 * 1024)

                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0L) {
                                onProgress((downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                onProgress(1f)
                targetFile
            } finally {
                conn.disconnect()
            }
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallUnknownSourcesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
