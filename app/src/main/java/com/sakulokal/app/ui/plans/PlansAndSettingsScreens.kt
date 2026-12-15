package com.sakulokal.app.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.BuildConfig
import com.sakulokal.app.data.update.GitHubAppUpdater
import com.sakulokal.app.data.update.ReleaseUpdateInfo
import com.sakulokal.app.data.update.UpdateCheckResult
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.UnknownHostException
import javax.inject.Inject

sealed interface UpdatePhase {
    data object Idle : UpdatePhase
    data object Checking : UpdatePhase
    data object UpToDate : UpdatePhase
    data class Available(val info: ReleaseUpdateInfo) : UpdatePhase
    data class Downloading(val progress: Float) : UpdatePhase
    data class ReadyToInstall(val apkFile: File, val needsPermission: Boolean) : UpdatePhase
    data class Error(val message: String) : UpdatePhase
}

data class SettingsUpdateUiState(
    val currentVersionText: String = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
    val repositorySlug: String = "",
    val phase: UpdatePhase = UpdatePhase.Idle
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val updater: GitHubAppUpdater
) : ViewModel() {

    private val _updateState = MutableStateFlow(
        SettingsUpdateUiState(repositorySlug = updater.getConfiguredRepository())
    )
    val updateState: StateFlow<SettingsUpdateUiState> = _updateState.asStateFlow()

    fun updateRepositorySlug(slug: String) {
        _updateState.update { it.copy(repositorySlug = slug) }
    }

    fun checkForUpdates() {
        val slug = _updateState.value.repositorySlug.trim()
        updater.saveConfiguredRepository(slug)
        viewModelScope.launch {
            _updateState.update { it.copy(phase = UpdatePhase.Checking) }
            updater.checkLatestRelease(slug)
                .onSuccess { result ->
                    val nextPhase = when (result) {
                        UpdateCheckResult.UpToDate -> UpdatePhase.UpToDate
                        is UpdateCheckResult.UpdateAvailable -> UpdatePhase.Available(result.info)
                    }
                    _updateState.update { it.copy(phase = nextPhase) }
                }
                .onFailure { err ->
                    val msg = if (err is UnknownHostException) {
                        "Tidak ada koneksi internet. Catatan keuangan tetap berjalan normal secara offline."
                    } else {
                        err.message ?: "Gagal memeriksa pembaruan"
                    }
                    _updateState.update { it.copy(phase = UpdatePhase.Error(msg)) }
                }
        }
    }

    fun downloadAndInstall(info: ReleaseUpdateInfo) {
        viewModelScope.launch {
            _updateState.update { it.copy(phase = UpdatePhase.Downloading(0f)) }
            updater.downloadApk(info.apkDownloadUrl) { progress ->
                _updateState.update { it.copy(phase = UpdatePhase.Downloading(progress)) }
            }.onSuccess { apkFile ->
                val canInstall = updater.canRequestPackageInstalls()
                _updateState.update {
                    it.copy(phase = UpdatePhase.ReadyToInstall(apkFile, needsPermission = !canInstall))
                }
                if (canInstall) {
                    updater.launchApkInstaller(apkFile)
                }
            }.onFailure { err ->
                _updateState.update {
                    it.copy(phase = UpdatePhase.Error(err.message ?: "Gagal mengunduh APK pembaruan"))
                }
            }
        }
    }

    fun openInstallPermissionSettings() {
        updater.openInstallUnknownSourcesSettings()
    }

    fun installDownloadedApk(apkFile: File) {
        if (updater.canRequestPackageInstalls()) {
            updater.launchApkInstaller(apkFile)
        } else {
            updater.openInstallUnknownSourcesSettings()
        }
    }

    fun loadSampleSeedData() {
        viewModelScope.launch { repository.loadSampleSeedData() }
    }

    fun clearAllData() {
        viewModelScope.launch { repository.clearAllData() }
    }
}

@Composable
fun PlansOverviewScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Rencana Keuangan", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Modul anggaran persentase 50/30/20, tagihan berulang (WorkManager), target tabungan, dan buku utang/piutang akan diaktifkan penuh pada Tahap 3 di atas skema Room yang sudah tersedia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun InsightAndSettingsScreen(
    updateState: SettingsUpdateUiState,
    onRepositorySlugChange: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstall: (ReleaseUpdateInfo) -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallDownloadedApk: (File) -> Unit,
    onLoadSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmResetStep by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Pembaruan Aplikasi (Online Opsional)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Versi terpasang: ${updateState.currentVersionText}. Aplikasi tetap berjalan 100% offline dan hanya terhubung ke GitHub Releases saat Anda mengetuk tombol Cek Pembaruan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = updateState.repositorySlug,
                        onValueChange = onRepositorySlugChange,
                        label = { Text("Repository GitHub (username/repo)") },
                        placeholder = { Text("contoh: larven313/SakuLokal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (val phase = updateState.phase) {
                        UpdatePhase.Idle -> Unit
                        UpdatePhase.Checking -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text("Memeriksa rilis terbaru di GitHub...", style = MaterialTheme.typography.bodyMedium)
                        }
                        UpdatePhase.UpToDate -> {
                            Text(
                                text = "Aplikasi sudah menggunakan versi terbaru.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is UpdatePhase.Available -> {
                            val sizeMb = if (phase.info.apkSizeBytes > 0L) {
                                String.format("%.1f MB", phase.info.apkSizeBytes / (1024f * 1024f))
                            } else {
                                "Ukuran tidak diketahui"
                            }
                            Text(
                                text = "Tersedia pembaruan ${phase.info.versionTag} ($sizeMb)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (phase.info.releaseNotes.isNotBlank()) {
                                Text(
                                    text = phase.info.releaseNotes.take(240),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onDownloadAndInstall(phase.info) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Unduh & Pasang ${phase.info.versionTag}")
                            }
                        }
                        is UpdatePhase.Downloading -> {
                            LinearProgressIndicator(
                                progress = { phase.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Mengunduh APK... ${(phase.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is UpdatePhase.ReadyToInstall -> {
                            Text(
                                text = if (phase.needsPermission) {
                                    "APK selesai diunduh. Izinkan 'Instal aplikasi tidak dikenal' untuk SakuLokal lalu ketuk Pasang Sekarang."
                                } else {
                                    "APK selesai diunduh dan siap dipasang."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (phase.needsPermission) {
                                OutlinedButton(
                                    onClick = onOpenInstallPermission,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Buka Izin Instalasi")
                                }
                            }
                            Button(
                                onClick = { onInstallDownloadedApk(phase.apkFile) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Pasang Sekarang")
                            }
                        }
                        is UpdatePhase.Error -> {
                            Text(
                                text = phase.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Button(
                        onClick = onCheckForUpdates,
                        enabled = updateState.phase !is UpdatePhase.Checking && updateState.phase !is UpdatePhase.Downloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cek Pembaruan")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Data Contoh & Privasi Lokal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Seluruh data keuangan disimpan terenkripsi lokal (Room + SQLCipher) dan tidak pernah dikirim ke server mana pun.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onLoadSampleData,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Muat Data Contoh")
                    }
                    OutlinedButton(
                        onClick = { confirmResetStep = 1 },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset Total Data")
                    }
                }
            }
        }
    }

    if (confirmResetStep == 1) {
        AlertDialog(
            onDismissRequest = { confirmResetStep = 0 },
            title = { Text("Reset Semua Data?") },
            text = { Text("Langkah 1/2: Seluruh transaksi dan dompet akan dihapus permanen dari penyimpanan lokal.") },
            confirmButton = {
                Button(onClick = { confirmResetStep = 2 }) { Text("Lanjutkan") }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetStep = 0 }) { Text("Batal") }
            }
        )
    } else if (confirmResetStep == 2) {
        AlertDialog(
            onDismissRequest = { confirmResetStep = 0 },
            title = { Text("Konfirmasi Akhir Reset") },
            text = { Text("Langkah 2/2: Tindakan ini tidak dapat dibatalkan.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        confirmResetStep = 0
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ya, Hapus Semua")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetStep = 0 }) { Text("Batal") }
            }
        )
    }
}
