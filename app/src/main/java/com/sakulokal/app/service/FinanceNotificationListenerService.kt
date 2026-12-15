package com.sakulokal.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.room.withTransaction
import com.sakulokal.app.data.local.SakuLokalDatabase
import com.sakulokal.app.data.local.entity.NotificationLogEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.mapper.toDomain
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.TransactionType
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.security.MessageDigest
import javax.inject.Inject

data class NotificationParsePreview(
    val matchedRuleName: String,
    val amountIdr: Long,
    val feeIdr: Long,
    val merchant: String,
    val direction: TransactionType
)

object NotificationRegexEvaluator {
    fun evaluate(
        rule: NotificationRuleItem,
        title: String,
        content: String
    ): NotificationParsePreview? {
        val combined = "$title\n$content".trim()
        if (combined.isEmpty()) return null
        if (rule.keywordTriggers.isNotEmpty()) {
            val lower = combined.lowercase()
            if (rule.keywordTriggers.none { lower.contains(it.lowercase()) }) {
                return null
            }
        }
        val amtMatch = runCatching { Regex(rule.amountRegex, RegexOption.IGNORE_CASE).find(combined) }.getOrNull()
            ?: return null
        val rawAmt = amtMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: amtMatch.value
        val amountIdr = parseIdrDigits(rawAmt)
        if (amountIdr <= 0L) return null

        val feeIdr = rule.feeRegex?.takeIf { it.isNotBlank() }?.let { pattern ->
            runCatching { Regex(pattern, RegexOption.IGNORE_CASE).find(combined) }
                .getOrNull()
                ?.let { m -> parseIdrDigits(m.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: m.value) }
        } ?: 0L

        val merchant = rule.merchantRegex?.takeIf { it.isNotBlank() }?.let { pattern ->
            runCatching { Regex(pattern, RegexOption.IGNORE_CASE).find(combined) }
                .getOrNull()
                ?.let { m -> (m.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: m.value).trim() }
        }.orEmpty().ifBlank { rule.appDisplayName }

        return NotificationParsePreview(
            matchedRuleName = rule.ruleName,
            amountIdr = amountIdr,
            feeIdr = feeIdr,
            merchant = merchant.take(48),
            direction = rule.direction
        )
    }

    private fun parseIdrDigits(raw: String): Long {
        val withoutDecimals = raw.trim().replace(Regex("""[.,]\d{2}$"""), "")
        return withoutDecimals.filter { it.isDigit() }.toLongOrNull() ?: 0L
    }
}

/**
 * Layanan pendengar notifikasi 100% on-device untuk membaca notifikasi transaksi m-banking / e-wallet
 * berdasarkan allowlist & pola regex yang diaktifkan pengguna.
 */
@AndroidEntryPoint
class FinanceNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var database: SakuLokalDatabase

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val body = text.trim()
        if (title.isBlank() && body.isBlank()) return

        serviceScope.launch {
            runCatching {
                val automationDao = database.automationDao()
                val walletDao = database.walletDao()
                val transactionDao = database.transactionDao()
                val prefDao = database.preferenceDao()

                val rules = automationDao.getEnabledNotificationRules()
                    .filter { it.packageName.equals(pkg, ignoreCase = true) }
                if (rules.isEmpty()) return@runCatching

                val now = System.currentTimeMillis()
                val contentHash = sha256("$pkg|$title|$body")
                if (automationDao.countRecentDuplicateLogs(contentHash, now - 120_000L) > 0) {
                    return@runCatching
                }

                for (rule in rules) {
                    val preview = NotificationRegexEvaluator.evaluate(rule.toDomain(), title, body)
                        ?: continue

                    val walletId = rule.defaultWalletId
                        ?: prefDao.getPreferences()?.defaultWalletId
                        ?: walletDao.getAllWallets().firstOrNull()?.id
                        ?: return@runCatching

                    val isDraft = rule.mode == NotificationMode.DRAFT_QUEUE
                    val txId = database.withTransaction {
                        val txEntity = TransactionEntity(
                            type = preview.direction,
                            amountIdr = preview.amountIdr,
                            interestOrFeeIdr = preview.feeIdr,
                            sourceWalletId = walletId,
                            categoryId = rule.defaultCategoryId,
                            occurredAt = sbn.postTime.takeIf { it > 0L } ?: now,
                            merchantName = preview.merchant,
                            note = body.take(120),
                            inputSource = InputSource.NOTIFICATION,
                            isDraft = isDraft,
                            isVerified = !isDraft,
                            createdAt = now,
                            updatedAt = now
                        )
                        val insertedId = transactionDao.insert(txEntity)
                        if (!isDraft) {
                            AccountingRules.calculateWalletDeltas(txEntity.copy(id = insertedId).toDomain()).forEach { delta ->
                                walletDao.adjustBalance(delta.walletId, delta.deltaIdr, now)
                            }
                        }
                        automationDao.insertNotificationLog(
                            NotificationLogEntity(
                                packageName = pkg,
                                title = title.take(120),
                                content = body.take(240),
                                contentHash = contentHash,
                                parsedAmountIdr = preview.amountIdr,
                                parsedDirection = preview.direction,
                                matchedTransactionId = insertedId,
                                status = if (isDraft) "DRAFT_CREATED" else "AUTO_RECORDED",
                                receivedAt = now
                            )
                        )
                        insertedId
                    }
                    if (txId > 0L) break
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
