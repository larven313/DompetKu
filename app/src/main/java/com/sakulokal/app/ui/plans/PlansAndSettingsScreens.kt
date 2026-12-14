package com.sakulokal.app.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: FinanceRepository
) : ViewModel() {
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
                    Text("Data Contoh & Privasi Lokal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Seluruh data disimpan terenkripsi lokal (Room + SQLCipher). Izin INTERNET tidak dideklarasikan di aplikasi.",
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
