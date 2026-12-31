package com.sakulokal.app.ui.ai

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakulokal.app.data.ai.AiConfigStorage
import com.sakulokal.app.data.ai.GeminiAiSummaryClient
import com.sakulokal.app.domain.ai.AiAgentEngine
import com.sakulokal.app.domain.model.AiAgentMessage
import com.sakulokal.app.domain.model.AiAgentProposalStatus
import com.sakulokal.app.domain.model.AiAgentRole
import com.sakulokal.app.domain.model.AiAgentTransactionProposal
import com.sakulokal.app.domain.model.Category
import com.sakulokal.app.domain.model.HomeUiState
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.Transaction
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.Wallet
import com.sakulokal.app.domain.repository.FinanceRepository
import com.sakulokal.app.domain.usecase.ObserveHomeSummaryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

data class AiAgentUiState(
    val messages: List<AiAgentMessage> = emptyList(),
    val isThinking: Boolean = false,
    val hasGeminiApiKey: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val statusBanner: String? = null
)

@HiltViewModel
class AiAgentViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: FinanceRepository,
    private val observeHomeSummary: ObserveHomeSummaryUseCase,
    private val aiConfigStorage: AiConfigStorage,
    private val geminiClient: GeminiAiSummaryClient
) : ViewModel() {

    private val prefs = context.getSharedPreferences("dompetku_ai_agent", Context.MODE_PRIVATE)
    private val messagesFlow = MutableStateFlow(loadSavedMessages())
    private val isThinkingFlow = MutableStateFlow(false)
    private val statusBannerFlow = MutableStateFlow<String?>(null)

    private val homeFlow: StateFlow<HomeUiState> = observeHomeSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    val uiState: StateFlow<AiAgentUiState> = combine(
        messagesFlow,
        isThinkingFlow,
        statusBannerFlow,
        homeFlow
    ) { messages, thinking, banner, home ->
        AiAgentUiState(
            messages = messages,
            isThinking = thinking,
            hasGeminiApiKey = aiConfigStorage.configState.value.hasGeminiApiKey,
            wallets = home.wallets,
            categories = home.categories,
            statusBanner = banner
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiAgentUiState())

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || isThinkingFlow.value) return

        val userMsg = AiAgentMessage(
            id = UUID.randomUUID().toString(),
            role = AiAgentRole.USER,
            text = text,
            createdAtMillis = System.currentTimeMillis()
        )
        appendAndSave(userMsg)
        statusBannerFlow.value = null

        viewModelScope.launch {
            isThinkingFlow.value = true
            val home = runCatching { observeHomeSummary().first() }.getOrDefault(homeFlow.value)
            val apiKey = aiConfigStorage.getGeminiApiKey()?.takeIf { it.isNotBlank() }

            val startOfMonth = LocalDate.now().withDayOfMonth(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val monthTxs = home.allPostedTransactions.filter { it.transaction.occurredAt >= startOfMonth }
            val monthIncome = monthTxs
                .filter { it.transaction.type == TransactionType.INCOME }
                .sumOf { it.transaction.amountIdr }
            val monthExpense = monthTxs
                .filter { it.transaction.type == TransactionType.EXPENSE }
                .sumOf { it.transaction.amountIdr + it.transaction.interestOrFeeIdr }

            val replyMsg: AiAgentMessage = if (apiKey != null) {
                geminiClient.runAiAgentPrompt(
                    apiKey = apiKey,
                    userText = text,
                    wallets = home.wallets,
                    categories = home.categories,
                    budgetSummary = home.budgetSummary,
                    monthIncomeIdr = monthIncome,
                    monthExpenseIdr = monthExpense,
                    defaultWalletId = home.preferences.defaultWalletId
                ).getOrElse {
                    statusBannerFlow.value = "Koneksi Gemini terkendala, beralih ke mode Lokal otomatis."
                    AiAgentEngine.processLocally(
                        userText = text,
                        wallets = home.wallets,
                        categories = home.categories,
                        postedTransactions = home.allPostedTransactions,
                        budgetSummary = home.budgetSummary,
                        recurringRules = home.recurringRules,
                        defaultWalletId = home.preferences.defaultWalletId
                    )
                }
            } else {
                AiAgentEngine.processLocally(
                    userText = text,
                    wallets = home.wallets,
                    categories = home.categories,
                    postedTransactions = home.allPostedTransactions,
                    budgetSummary = home.budgetSummary,
                    recurringRules = home.recurringRules,
                    defaultWalletId = home.preferences.defaultWalletId
                )
            }

            appendAndSave(replyMsg)
            isThinkingFlow.value = false
        }
    }

    fun updateProposal(
        messageId: String,
        proposalId: String,
        updater: (AiAgentTransactionProposal) -> AiAgentTransactionProposal
    ) {
        val next = messagesFlow.value.map { msg ->
            if (msg.id != messageId) msg
            else msg.copy(
                proposals = msg.proposals.map { p ->
                    if (p.id == proposalId && p.status == AiAgentProposalStatus.PENDING) updater(p) else p
                }
            )
        }
        messagesFlow.value = next
        persistMessages(next)
    }

    fun approveProposal(messageId: String, proposalId: String) {
        val msg = messagesFlow.value.firstOrNull { it.id == messageId } ?: return
        val proposal = msg.proposals.firstOrNull { it.id == proposalId } ?: return
        if (proposal.status != AiAgentProposalStatus.PENDING || proposal.amountIdr <= 0L) return

        viewModelScope.launch {
            val saved = saveProposalToLedger(proposal)
            if (saved) {
                setProposalStatus(messageId, proposalId, AiAgentProposalStatus.APPROVED)
                statusBannerFlow.value = "Transaksi \"${proposal.merchantName}\" berhasil dicatat."
            } else {
                statusBannerFlow.value = "Gagal menyimpan transaksi. Periksa dompet yang dipilih."
            }
        }
    }

    fun approveAllPending(messageId: String) {
        val msg = messagesFlow.value.firstOrNull { it.id == messageId } ?: return
        val pending = msg.proposals.filter { it.status == AiAgentProposalStatus.PENDING && it.amountIdr > 0L }
        if (pending.isEmpty()) return

        viewModelScope.launch {
            var count = 0
            pending.forEach { prop ->
                if (saveProposalToLedger(prop)) {
                    setProposalStatus(messageId, prop.id, AiAgentProposalStatus.APPROVED)
                    count += 1
                }
            }
            statusBannerFlow.value = "$count transaksi berhasil disetujui & dicatat."
        }
    }

    fun discardProposal(messageId: String, proposalId: String) {
        setProposalStatus(messageId, proposalId, AiAgentProposalStatus.DISCARDED)
    }

    fun clearHistory() {
        val empty = emptyList<AiAgentMessage>()
        messagesFlow.value = empty
        persistMessages(empty)
        statusBannerFlow.value = "Riwayat percakapan dibersihkan."
    }

    fun dismissBanner() {
        statusBannerFlow.value = null
    }

    private suspend fun saveProposalToLedger(proposal: AiAgentTransactionProposal): Boolean {
        val wallets = homeFlow.value.wallets
        val validWalletId = proposal.walletId.takeIf { id -> wallets.any { it.id == id } }
            ?: wallets.firstOrNull()?.id
            ?: return false
        val destWalletId = if (proposal.type == TransactionType.TRANSFER) {
            proposal.destinationWalletId?.takeIf { id -> wallets.any { it.id == id && it.id != validWalletId } }
                ?: wallets.firstOrNull { it.id != validWalletId }?.id
                ?: return false
        } else {
            null
        }
        return runCatching {
            val tx = Transaction(
                id = 0L,
                type = proposal.type,
                amountIdr = proposal.amountIdr,
                interestOrFeeIdr = 0L,
                sourceWalletId = validWalletId,
                destinationWalletId = destWalletId,
                categoryId = if (proposal.type == TransactionType.TRANSFER) null else proposal.categoryId,
                subCategoryId = null,
                occurredAt = proposal.occurredAtMillis,
                merchantName = proposal.merchantName.trim().ifBlank { "Transaksi AI" },
                note = proposal.note.ifBlank { "Dicatat lewat Asisten AI" },
                tags = listOf("ai-agent"),
                inputSource = InputSource.MANUAL,
                isDraft = false,
                isVerified = true
            )
            repository.recordTransaction(tx)
            true
        }.getOrDefault(false)
    }

    private fun setProposalStatus(messageId: String, proposalId: String, status: AiAgentProposalStatus) {
        val next = messagesFlow.value.map { msg ->
            if (msg.id != messageId) msg
            else msg.copy(
                proposals = msg.proposals.map { p ->
                    if (p.id == proposalId) p.copy(status = status) else p
                }
            )
        }
        messagesFlow.value = next
        persistMessages(next)
    }

    private fun appendAndSave(msg: AiAgentMessage) {
        val next = (messagesFlow.value + msg).takeLast(50)
        messagesFlow.value = next
        persistMessages(next)
    }

    private fun persistMessages(list: List<AiAgentMessage>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("role", m.role.name)
                        put("text", m.text)
                        put("isAiGenerated", m.isAiGenerated)
                        put("createdAtMillis", m.createdAtMillis)
                        val pArr = JSONArray()
                        m.proposals.forEach { p ->
                            pArr.put(
                                JSONObject().apply {
                                    put("id", p.id)
                                    put("type", p.type.name)
                                    put("amountIdr", p.amountIdr)
                                    put("merchantName", p.merchantName)
                                    put("note", p.note)
                                    put("walletId", p.walletId)
                                    put("destinationWalletId", p.destinationWalletId ?: JSONObject.NULL)
                                    put("categoryId", p.categoryId ?: JSONObject.NULL)
                                    put("occurredAtMillis", p.occurredAtMillis)
                                    put("status", p.status.name)
                                    put("guessedFields", JSONArray(p.guessedFields))
                                }
                            )
                        }
                        put("proposals", pArr)
                    }
                )
            }
            prefs.edit().putString("history_json", arr.toString()).apply()
        }
    }

    private fun loadSavedMessages(): List<AiAgentMessage> {
        val raw = prefs.getString("history_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val role = runCatching { AiAgentRole.valueOf(obj.optString("role")) }
                        .getOrDefault(AiAgentRole.USER)
                    val pArr = obj.optJSONArray("proposals") ?: JSONArray()
                    val proposals = buildList {
                        for (j in 0 until pArr.length()) {
                            val po = pArr.optJSONObject(j) ?: continue
                            val type = runCatching { TransactionType.valueOf(po.optString("type")) }
                                .getOrDefault(TransactionType.EXPENSE)
                            val status = runCatching { AiAgentProposalStatus.valueOf(po.optString("status")) }
                                .getOrDefault(AiAgentProposalStatus.PENDING)
                            val gArr = po.optJSONArray("guessedFields") ?: JSONArray()
                            val guessed = buildList {
                                for (g in 0 until gArr.length()) {
                                    gArr.optString(g).takeIf { it.isNotBlank() }?.let(::add)
                                }
                            }
                            add(
                                AiAgentTransactionProposal(
                                    id = po.optString("id", UUID.randomUUID().toString()),
                                    type = type,
                                    amountIdr = po.optLong("amountIdr", 0L),
                                    merchantName = po.optString("merchantName"),
                                    note = po.optString("note"),
                                    walletId = po.optLong("walletId", 0L),
                                    destinationWalletId = if (po.isNull("destinationWalletId")) null else po.optLong("destinationWalletId"),
                                    categoryId = if (po.isNull("categoryId")) null else po.optLong("categoryId"),
                                    occurredAtMillis = po.optLong("occurredAtMillis", System.currentTimeMillis()),
                                    guessedFields = guessed,
                                    status = status
                                )
                            )
                        }
                    }
                    add(
                        AiAgentMessage(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            role = role,
                            text = obj.optString("text"),
                            proposals = proposals,
                            isAiGenerated = obj.optBoolean("isAiGenerated", false),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
