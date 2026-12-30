package com.sakulokal.app.ui.drawer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.data.ai.AiConfigState
import com.sakulokal.app.data.ai.AiConfigStorage
import com.sakulokal.app.domain.model.AppPreferences
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.DebtDirection
import com.sakulokal.app.domain.model.DebtItem
import com.sakulokal.app.domain.model.NotificationLogItem
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.ProductCatalogItem
import com.sakulokal.app.domain.model.ReceiptTrainingProfile
import com.sakulokal.app.domain.model.RecurringRule
import com.sakulokal.app.domain.model.SavingsGoalItem
import com.sakulokal.app.domain.model.TripPlan
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject

object PinSecurityHelper {
    fun generateSalt(): String {
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String?, expectedHash: String?): Boolean {
        if (salt.isNullOrBlank() || expectedHash.isNullOrBlank()) return false
        return hashPin(pin, salt) == expectedHash
    }
}

data class DrawerUiState(
    val preferences: AppPreferences = AppPreferences(),
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val savingsGoals: List<SavingsGoalItem> = emptyList(),
    val debts: List<DebtItem> = emptyList(),
    val productCatalog: List<ProductCatalogItem> = emptyList(),
    val notificationRules: List<NotificationRuleItem> = emptyList(),
    val notificationLogs: List<NotificationLogItem> = emptyList(),
    val trips: List<TripPlan> = emptyList(),
    val tripLinks: Map<Long, Long> = emptyMap(),
    val receiptTrainingProfiles: List<ReceiptTrainingProfile> = emptyList(),
    val aiConfig: AiConfigState = AiConfigState(),
    val statusMessage: String? = null
)

private data class DrawerBaseBundle(
    val preferences: AppPreferences,
    val wallets: List<Wallet>,
    val categories: List<Category>,
    val recurringRules: List<RecurringRule>,
    val savingsGoals: List<SavingsGoalItem>
)

private data class DrawerExtraBundle(
    val debts: List<DebtItem>,
    val productCatalog: List<ProductCatalogItem>,
    val notificationRules: List<NotificationRuleItem>,
    val notificationLogs: List<NotificationLogItem>,
    val trips: List<TripPlan>,
    val tripLinks: Map<Long, Long>,
    val receiptTrainingProfiles: List<ReceiptTrainingProfile>,
    val aiConfig: AiConfigState,
    val statusMessage: String?
)

@HiltViewModel
class DrawerViewModel @Inject constructor(
    private val repository: FinanceRepository,
    private val aiConfigStorage: AiConfigStorage
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    private val baseFlow = combine(
        repository.observePreferences(),
        repository.observeWallets(),
        repository.observeCategories(),
        repository.observeRecurringRules(),
        repository.observeSavingsGoals()
    ) { prefs, wallets, categories, recurring, goals ->
        DrawerBaseBundle(prefs, wallets, categories, recurring, goals)
    }

    private val tripAndTrainingFlow = combine(
        repository.observeTrips(),
        repository.observeTripLinks(),
        repository.observeReceiptTrainingProfiles()
    ) { trips, links, profiles ->
        Triple(trips, links, profiles)
    }

    private val extraFlow = combine(
        combine(
            repository.observeDebts(),
            repository.observeProductCatalog(),
            repository.observeNotificationRules(),
            repository.observeNotificationLogs()
        ) { debts, catalog, rules, logs ->
            Triple(debts, catalog, rules to logs)
        },
        tripAndTrainingFlow,
        aiConfigStorage.configState,
        statusMessage
    ) { firstPart, tripBundle, aiConfig, msg ->
        DrawerExtraBundle(
            debts = firstPart.first,
            productCatalog = firstPart.second,
            notificationRules = firstPart.third.first,
            notificationLogs = firstPart.third.second,
            trips = tripBundle.first,
            tripLinks = tripBundle.second,
            receiptTrainingProfiles = tripBundle.third,
            aiConfig = aiConfig,
            statusMessage = msg
        )
    }

    val uiState: StateFlow<DrawerUiState> = combine(baseFlow, extraFlow) { base, extra ->
        DrawerUiState(
            preferences = base.preferences,
            wallets = base.wallets,
            categories = base.categories,
            recurringRules = base.recurringRules,
            savingsGoals = base.savingsGoals,
            debts = extra.debts,
            productCatalog = extra.productCatalog,
            notificationRules = extra.notificationRules,
            notificationLogs = extra.notificationLogs,
            trips = extra.trips,
            tripLinks = extra.tripLinks,
            receiptTrainingProfiles = extra.receiptTrainingProfiles,
            aiConfig = extra.aiConfig,
            statusMessage = extra.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DrawerUiState(aiConfig = aiConfigStorage.configState.value)
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultNotificationRulesSeeded()
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    // Target Tabungan
    fun saveSavingsGoal(goal: SavingsGoalItem) {
        viewModelScope.launch {
            repository.saveSavingsGoal(goal)
            statusMessage.value = "Target tabungan '${goal.name}' disimpan"
        }
    }

    fun contributeToSavingsGoal(goalId: Long, amountIdr: Long, sourceWalletId: Long) {
        viewModelScope.launch {
            repository.contributeToSavingsGoal(goalId, amountIdr, sourceWalletId)
            statusMessage.value = "Setoran target tabungan berhasil dicatat"
        }
    }

    fun deleteSavingsGoal(goalId: Long) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goalId)
            statusMessage.value = "Target tabungan dihapus"
        }
    }

    fun deleteSavingsGoals(goalIds: List<Long>) {
        if (goalIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteSavingsGoals(goalIds)
            if (count > 0) {
                statusMessage.value = "$count target tabungan dihapus"
            }
        }
    }

    // Buku Utang & Piutang
    fun createDebt(
        direction: DebtDirection,
        counterpartyName: String,
        principalIdr: Long,
        walletId: Long,
        dueDateMillis: Long?,
        note: String
    ) {
        viewModelScope.launch {
            repository.createDebt(direction, counterpartyName, principalIdr, walletId, dueDateMillis, note)
            val label = if (direction == DebtDirection.PAYABLE) "Utang" else "Piutang"
            statusMessage.value = "$label dengan $counterpartyName dicatat"
        }
    }

    fun recordDebtPayment(
        debtId: Long,
        principalPaidIdr: Long,
        interestOrFeeIdr: Long,
        walletId: Long
    ) {
        viewModelScope.launch {
            repository.recordDebtPayment(debtId, principalPaidIdr, interestOrFeeIdr, walletId)
            statusMessage.value = "Pembayaran cicilan/pelunasan tercatat"
        }
    }

    fun deleteDebt(debtId: Long) {
        viewModelScope.launch {
            repository.deleteDebt(debtId)
            statusMessage.value = "Catatan utang/piutang dihapus"
        }
    }

    fun deleteDebts(debtIds: List<Long>) {
        if (debtIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteDebts(debtIds)
            if (count > 0) {
                statusMessage.value = "$count catatan utang/piutang dihapus"
            }
        }
    }

    // Katalog Barcode Produk
    fun saveProductCatalogItem(item: ProductCatalogItem) {
        viewModelScope.launch {
            repository.saveProductCatalogItem(item)
            statusMessage.value = "Produk '${item.productName}' disimpan ke katalog"
        }
    }

    fun deleteProductCatalogItem(id: Long) {
        viewModelScope.launch {
            repository.deleteProductCatalogItem(id)
            statusMessage.value = "Produk dihapus dari katalog"
        }
    }

    fun deleteProductCatalogItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteProductCatalogItems(ids)
            if (count > 0) {
                statusMessage.value = "$count produk dihapus dari katalog"
            }
        }
    }

    // Parser Notifikasi
    fun saveNotificationRule(rule: NotificationRuleItem) {
        viewModelScope.launch {
            repository.saveNotificationRule(rule)
            statusMessage.value = "Aturan notifikasi '${rule.ruleName}' disimpan"
        }
    }

    fun deleteNotificationRule(ruleId: Long) {
        viewModelScope.launch {
            repository.deleteNotificationRule(ruleId)
            statusMessage.value = "Aturan notifikasi dihapus"
        }
    }

    fun deleteNotificationRules(ruleIds: List<Long>) {
        if (ruleIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteNotificationRules(ruleIds)
            if (count > 0) {
                statusMessage.value = "$count aturan notifikasi dihapus"
            }
        }
    }

    fun clearNotificationLogs() {
        viewModelScope.launch {
            repository.clearNotificationLogs()
            statusMessage.value = "Riwayat deteksi notifikasi dibersihkan"
        }
    }

    // Pengeluaran Liburan
    fun saveTrip(trip: TripPlan) {
        viewModelScope.launch {
            repository.saveTrip(trip)
            statusMessage.value = "Jadwal liburan '${trip.name}' disimpan"
        }
    }

    fun deleteTrips(tripIds: List<Long>) {
        if (tripIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteTrips(tripIds)
            if (count > 0) statusMessage.value = "$count jadwal liburan dihapus"
        }
    }

    fun linkTransactionToTrip(transactionId: Long, tripId: Long?) {
        viewModelScope.launch {
            repository.linkTransactionToTrip(transactionId, tripId)
        }
    }

    // Data Latih Scan Struk
    fun saveReceiptTrainingProfile(profile: ReceiptTrainingProfile) {
        viewModelScope.launch {
            repository.saveReceiptTrainingProfile(profile)
            statusMessage.value = "Data latih struk '${profile.merchantKeyword}' tersimpan"
        }
    }

    fun deleteReceiptTrainingProfiles(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteReceiptTrainingProfiles(ids)
            if (count > 0) statusMessage.value = "$count profil latih struk dihapus"
        }
    }

    // Pengaturan Aplikasi & Keamanan
    fun updateCycleStartDay(day: Int) {
        viewModelScope.launch {
            repository.updateAppPreferences(cycleStartDay = day)
            statusMessage.value = "Tanggal siklus gajian diubah ke Tgl $day"
        }
    }

    fun updatePrimaryCurrency(currency: String) {
        viewModelScope.launch {
            repository.updateAppPreferences(primaryCurrency = currency)
            statusMessage.value = "Mata uang utama diatur ke $currency"
        }
    }

    fun saveAppPin(pin: String, enableBiometric: Boolean) {
        val clean = pin.filter { it.isDigit() }
        if (clean.length < 4) {
            statusMessage.value = "PIN minimal 4 digit angka"
            return
        }
        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashPin(clean, salt)
        viewModelScope.launch {
            repository.updateAppPreferences(
                appLockEnabled = true,
                biometricEnabled = enableBiometric,
                pinHash = hash,
                pinSalt = salt
            )
            statusMessage.value = "PIN keamanan DompetKu diaktifkan"
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            repository.updateAppPreferences(
                appLockEnabled = false,
                biometricEnabled = false
            )
            statusMessage.value = "Kunci PIN dinonaktifkan"
        }
    }

    fun toggleBiometric(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAppPreferences(biometricEnabled = enabled)
            statusMessage.value = if (enabled) "Biometrik diaktifkan" else "Biometrik dimatikan"
        }
    }

    // Summarize AI & Gemini API Key
    fun saveGeminiApiKey(rawKey: String) {
        aiConfigStorage.saveGeminiApiKey(rawKey)
        statusMessage.value = if (rawKey.isBlank()) {
            "Gemini API Key dihapus (mode Analisis Lokal aktif)"
        } else {
            "Gemini API Key disimpan terenkripsi di Keystore"
        }
    }

    fun clearGeminiApiKey() {
        aiConfigStorage.clearGeminiApiKey()
        statusMessage.value = "Gemini API Key dihapus"
    }

    fun setDailyAutoSummaryEnabled(enabled: Boolean) {
        aiConfigStorage.setDailyAutoSummaryEnabled(enabled)
        statusMessage.value = if (enabled) {
            "Summarize AI harian pukul 00:00 diaktifkan"
        } else {
            "Summarize AI otomatis harian dimatikan"
        }
    }
}
