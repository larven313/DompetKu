package com.sakulokal.app.service

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.room.withTransaction
import com.sakulokal.app.data.local.SakuLokalDatabase
import com.sakulokal.app.data.local.entity.NotificationLogEntity
import com.sakulokal.app.data.local.entity.TransactionEntity
import com.sakulokal.app.data.local.entity.WalletEntity
import com.sakulokal.app.data.mapper.toDomain
import com.sakulokal.app.domain.calculator.AccountingRules
import com.sakulokal.app.domain.model.InputSource
import com.sakulokal.app.domain.model.NotificationMode
import com.sakulokal.app.domain.model.NotificationRuleItem
import com.sakulokal.app.domain.model.TransactionType
import com.sakulokal.app.domain.model.WalletBrandIconResolver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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

enum class NotificationSkipReason {
    PACKAGE_MISMATCH,
    EMAIL_PROMO_FILTERED,
    EMAIL_BRAND_MISMATCH,
    REGEX_OR_KEYWORD_MISMATCH
}

sealed class IncomingRuleMatchResult {
    data class Matched(val preview: NotificationParsePreview) : IncomingRuleMatchResult()
    data class Skipped(val reason: NotificationSkipReason) : IncomingRuleMatchResult()
}

object NotificationRegexEvaluator {
    private val EMAIL_PACKAGES = setOf(
        "com.google.android.gm",
        "com.microsoft.office.outlook",
        "com.android.email",
        "com.samsung.android.email.provider",
        "com.yahoo.mobile.client.android.mail"
    )

    private val NON_TRANSACTION_KEYWORDS = listOf(
        "gagal",
        "dibatalkan",
        "kadaluarsa",
        "kadaluwarsa",
        "expired",
        "kode otp",
        "kode verifikasi",
        "jangan bagikan kode"
    )

    private val CONFIRMED_TX_KEYWORDS = listOf(
        "berhasil",
        "sukses",
        "transaksi pembayaran",
        "pembayaran qris",
        "qris mpm",
        "nominal transaksi",
        "transfer berhasil",
        "top up berhasil",
        "pembayaran berhasil",
        "dana masuk",
        "telah diterima",
        "mutasi rekening"
    )

    private val PROMO_EMAIL_KEYWORDS = listOf(
        "promo",
        "diskon",
        "voucher",
        "gratis ongkir",
        "flash sale",
        "checkout sekarang",
        "keranjangmu",
        "berpotensi untung",
        "klaim sekarang",
        "kode promo",
        "cashback hingga",
        "serbu",
        "penawaran spesial"
    )

    private val GENERIC_RULE_WORDS = setOf(
        "keluar", "masuk", "transaksi", "pembayaran", "notifikasi", "notif",
        "qris", "transfer", "mobile", "app", "by", "dan", "the", "of"
    )

    private val DIAGNOSTIC_FINANCE_KEYWORDS = listOf(
        "byond", "bsi", "shopeepay", "shopee", "gopay", "gojek",
        "mybca", "bca", "mandiri", "livin", "jago", "dana", "ovo",
        "brimo", "bri", "bni", "wondr", "seabank", "cimb", "octo",
        "qris", "nominal transaksi", "transfer berhasil", "pembayaran berhasil"
    )

    fun isEmailPackage(packageName: String): Boolean =
        packageName.trim().lowercase() in EMAIL_PACKAGES

    fun packageMatchesRule(rulePackageSpec: String, incomingPackage: String): Boolean {
        val cleanIncoming = incomingPackage.trim()
        if (cleanIncoming.isEmpty()) return false
        return rulePackageSpec
            .split(',', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .any { token ->
                token == "*" || token.equals("all", ignoreCase = true) || token.equals(cleanIncoming, ignoreCase = true)
            }
    }

    fun isFinanceRelatedEmailOrAlert(title: String, content: String): Boolean {
        val lower = "$title\n$content".lowercase()
        return DIAGNOSTIC_FINANCE_KEYWORDS.any { lower.contains(it) }
    }

    fun isLikelyPromoNotification(title: String, content: String): Boolean {
        val lower = "$title\n$content".lowercase()
        val hasPromo = PROMO_EMAIL_KEYWORDS.any { lower.contains(it) }
        if (!hasPromo) return false
        val hasConfirmed = CONFIRMED_TX_KEYWORDS.any { lower.contains(it) }
        return !hasConfirmed
    }

    fun evaluateIncoming(
        rule: NotificationRuleItem,
        packageName: String,
        title: String,
        content: String
    ): IncomingRuleMatchResult {
        if (!packageMatchesRule(rule.packageName, packageName)) {
            return IncomingRuleMatchResult.Skipped(NotificationSkipReason.PACKAGE_MISMATCH)
        }
        val combined = "$title\n$content".trim()
        if (combined.isEmpty()) {
            return IncomingRuleMatchResult.Skipped(NotificationSkipReason.REGEX_OR_KEYWORD_MISMATCH)
        }

        if (isEmailPackage(packageName)) {
            if (isLikelyPromoNotification(title, content)) {
                return IncomingRuleMatchResult.Skipped(NotificationSkipReason.EMAIL_PROMO_FILTERED)
            }
            val brandTokens = extractRuleBrandTokens(rule)
            val lower = combined.lowercase()
            if (brandTokens.isNotEmpty() && brandTokens.none { lower.contains(it) }) {
                return IncomingRuleMatchResult.Skipped(NotificationSkipReason.EMAIL_BRAND_MISMATCH)
            }
        }

        val preview = evaluate(rule, title, content)
            ?: return IncomingRuleMatchResult.Skipped(NotificationSkipReason.REGEX_OR_KEYWORD_MISMATCH)
        return IncomingRuleMatchResult.Matched(preview)
    }

    fun evaluate(
        rule: NotificationRuleItem,
        title: String,
        content: String
    ): NotificationParsePreview? {
        val combined = "$title\n$content".trim()
        if (combined.isEmpty()) return null
        val lower = combined.lowercase()

        val hasNonTx = NON_TRANSACTION_KEYWORDS.any { lower.contains(it) }
        val hasConfirmed = CONFIRMED_TX_KEYWORDS.any { lower.contains(it) }
        if (hasNonTx && !hasConfirmed) {
            return null
        }

        if (rule.keywordTriggers.isNotEmpty()) {
            if (rule.keywordTriggers.none { lower.contains(it.trim().lowercase()) }) {
                return null
            }
        }

        val amtMatch = runCatching {
            Regex(rule.amountRegex, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).find(combined)
        }.getOrNull() ?: return null

        val rawAmt = amtMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: amtMatch.value
        val amountIdr = parseIdrDigits(rawAmt)
        if (amountIdr <= 0L) return null

        val feeIdr = rule.feeRegex?.takeIf { it.isNotBlank() }?.let { pattern ->
            runCatching { Regex(pattern, RegexOption.IGNORE_CASE).find(combined) }
                .getOrNull()
                ?.let { m -> parseIdrDigits(m.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: m.value) }
        } ?: 0L

        val rawMerchant = rule.merchantRegex?.takeIf { it.isNotBlank() }?.let { pattern ->
            runCatching { Regex(pattern, RegexOption.IGNORE_CASE).find(combined) }
                .getOrNull()
                ?.let { m -> (m.groupValues.drop(1).firstOrNull { it.isNotBlank() } ?: m.value).trim() }
        }.orEmpty()
            .lineSequence()
            .firstOrNull()
            .orEmpty()
            .replace(Regex("""\s+"""), " ")
            .replace(
                Regex(
                    """\s+(?:berhasil|sukses|selesai|telah|sebesar|senilai|pada|tanggal|tgl|dari|via|dengan)\b.*$""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .trim(' ', '.', ',', '-', ':')

        val merchant = rawMerchant.ifBlank {
            when {
                lower.contains("qris mpm") -> "QRIS MPM · ${rule.appDisplayName}"
                lower.contains("qris") -> "QRIS · ${rule.appDisplayName}"
                else -> rule.appDisplayName
            }
        }

        return NotificationParsePreview(
            matchedRuleName = rule.ruleName,
            amountIdr = amountIdr,
            feeIdr = feeIdr,
            merchant = merchant.take(48),
            direction = rule.direction
        )
    }

    fun parseIdrDigits(raw: String): Long {
        val trimmed = raw.trim().trimEnd('.', ',', ';', ':')
        if (trimmed.isEmpty()) return 0L
        val withoutDecimals = trimmed.replace(Regex("""[.,]\d{1,2}$"""), "")
        return withoutDecimals.filter { it.isDigit() }.toLongOrNull() ?: 0L
    }

    private fun extractRuleBrandTokens(rule: NotificationRuleItem): Set<String> {
        val tokens = linkedSetOf<String>()
        val source = "${rule.appDisplayName} ${rule.ruleName}"
        WalletBrandIconResolver.detectBrandFromName(source)?.let { brand ->
            tokens.add(brand.displayName.lowercase())
            brand.keywords.forEach { kw ->
                if (kw.isNotBlank()) tokens.add(kw.lowercase())
            }
        }
        source.lowercase()
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length >= 3 && it !in GENERIC_RULE_WORDS }
            .forEach { tokens.add(it) }
        return tokens
    }
}

/**
 * Layanan pendengar notifikasi 100% on-device untuk membaca notifikasi transaksi m-banking / e-wallet
 * berdasarkan allowlist & pola regex yang diaktifkan pengguna (termasuk email notifikasi bank seperti Gmail).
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
        val (title, body) = extractNotificationText(extras)
        if (title.isBlank() && body.isBlank()) return

        serviceScope.launch {
            runCatching {
                val automationDao = database.automationDao()
                val walletDao = database.walletDao()
                val transactionDao = database.transactionDao()
                val prefDao = database.preferenceDao()

                val allRules = automationDao.observeNotificationRules().first()
                val enabledPackageRules = allRules.filter {
                    it.isEnabled && NotificationRegexEvaluator.packageMatchesRule(it.packageName, pkg)
                }
                val packageInAnyRule = allRules.any { NotificationRegexEvaluator.packageMatchesRule(it.packageName, pkg) }
                if (!packageInAnyRule) return@runCatching

                val now = System.currentTimeMillis()
                val contentHash = sha256("$pkg|$title|$body")
                if (automationDao.countRecentDuplicateLogs(contentHash, now - 120_000L) > 0) {
                    return@runCatching
                }

                val activeWallets = walletDao.getAllWallets().filter { !it.isArchived }
                val defaultPrefWalletId = prefDao.getPreferences()?.defaultWalletId

                var matched = false
                var sawEmailPromoSkip = false

                for (ruleEntity in enabledPackageRules) {
                    val rule = ruleEntity.toDomain()
                    when (val evalResult = NotificationRegexEvaluator.evaluateIncoming(rule, pkg, title, body)) {
                        is IncomingRuleMatchResult.Matched -> {
                            val preview = evalResult.preview
                            val walletId = resolveTargetWalletId(
                                rule = rule,
                                notificationTitle = title,
                                activeWallets = activeWallets,
                                prefDefaultWalletId = defaultPrefWalletId
                            ) ?: return@runCatching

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
                                    note = buildString {
                                        if (title.isNotBlank()) append(title.take(40)).append(": ")
                                        append(body.replace('\n', ' '))
                                    }.take(120),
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
                                automationDao.trimNotificationLogs()
                                insertedId
                            }
                            if (txId > 0L) {
                                matched = true
                                break
                            }
                        }

                        is IncomingRuleMatchResult.Skipped -> {
                            if (evalResult.reason == NotificationSkipReason.EMAIL_PROMO_FILTERED) {
                                sawEmailPromoSkip = true
                            }
                        }
                    }
                }

                if (!matched) {
                    val shouldLogDiagnostic = !NotificationRegexEvaluator.isEmailPackage(pkg) ||
                        NotificationRegexEvaluator.isFinanceRelatedEmailOrAlert(title, body)
                    if (shouldLogDiagnostic) {
                        automationDao.insertNotificationLog(
                            NotificationLogEntity(
                                packageName = pkg,
                                title = title.take(120),
                                content = body.take(240),
                                contentHash = contentHash,
                                parsedAmountIdr = null,
                                parsedDirection = null,
                                matchedTransactionId = null,
                                status = if (sawEmailPromoSkip) "SKIPPED_PROMO" else "SKIPPED_NO_MATCH",
                                receivedAt = now
                            )
                        )
                        automationDao.trimNotificationLogs()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun extractNotificationText(extras: Bundle): Pair<String, String> {
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty().trim()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty().trim()

        val title = when {
            rawTitle.isNotBlank() -> rawTitle
            convTitle.isNotBlank() -> convTitle
            else -> subText
        }

        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString().orEmpty().trim()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        val parts = mutableListOf<String>()
        fun appendIfUnique(candidate: String) {
            if (candidate.isBlank()) return
            val alreadyPresent = parts.any { existing ->
                existing.contains(candidate, ignoreCase = true)
            }
            if (!alreadyPresent) {
                parts.add(candidate)
            }
        }

        appendIfUnique(bigText)
        appendIfUnique(shortText)
        textLines.forEach { appendIfUnique(it) }
        if (subText.isNotBlank() && !subText.equals(title, ignoreCase = true)) {
            appendIfUnique(subText)
        }
        appendIfUnique(infoText)

        return title to parts.joinToString("\n").trim()
    }

    private fun resolveTargetWalletId(
        rule: NotificationRuleItem,
        notificationTitle: String,
        activeWallets: List<WalletEntity>,
        prefDefaultWalletId: Long?
    ): Long? {
        if (activeWallets.isEmpty()) return null
        val activeIds = activeWallets.map { it.id }.toSet()

        rule.defaultWalletId?.takeIf { it in activeIds }?.let { return it }

        val targetBrand = WalletBrandIconResolver.detectBrandFromName(
            "${rule.appDisplayName} ${rule.ruleName} $notificationTitle"
        )
        if (targetBrand != null) {
            activeWallets.firstOrNull { wallet ->
                val walletBrandId = wallet.iconKey.removePrefix("brand:")
                walletBrandId.equals(targetBrand.id, ignoreCase = true) ||
                    WalletBrandIconResolver.detectBrandFromName(wallet.name)?.id == targetBrand.id
            }?.let { return it.id }
        }

        val keywords = "${rule.appDisplayName} ${rule.ruleName}".lowercase()
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length >= 3 }
        if (keywords.isNotEmpty()) {
            activeWallets.firstOrNull { wallet ->
                val lowerWallet = wallet.name.lowercase()
                keywords.any { lowerWallet.contains(it) }
            }?.let { return it.id }
        }

        return prefDefaultWalletId?.takeIf { it in activeIds } ?: activeWallets.firstOrNull()?.id
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
