package com.autoflow.moneymanager.engine

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.IgnoredSmsSource
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository
import com.autoflow.moneymanager.engine.notification.NotificationEngine
import com.autoflow.moneymanager.engine.sms.ParsedSms
import com.autoflow.moneymanager.engine.sms.SmsParser
import com.autoflow.moneymanager.ui.screens.sms.SmsPopupActivity
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Unified single pipeline for all incoming/simulated financial SMS alerts:
 * - Respects [SettingsManager.settings.autoSmsAlertsEnabled]
 * - Deduplicates repeated bank/UPI alerts within 2 minutes
 * - Skips ignored merchants
 * - Case C (Known merchant): immediately saves confirmed blank-description tx and pops minimal editor
 * - Case B (Brand-new merchant): stores pending tx (isConfirmed = false) and pops full entry screen
 */
object SmsPipelineProcessor {

    data class AccountResolution(
        val account: AccountEntity,
        val matchedExplicitly: Boolean
    )

    private val processMutex = Mutex()

    private data class PopupRequest(
        val txId: Long,
        val isKnownRepeat: Boolean,
        val parsed: ParsedSms,
        val account: AccountEntity,
        val category: CategoryEntity,
        val defaultNote: String,
        val currencySymbol: String,
        val currencyIso: String
    )

    suspend fun processIncomingSms(
        context: Context,
        smsBody: String,
        sender: String,
        timestamp: Long,
        bypassEnabledToggle: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val app = context.applicationContext as? MoneyManagerApp
        val settingsManager = app?.settingsManager ?: SettingsManager(context.applicationContext)
        val settings = settingsManager.settings.value

        if (!bypassEnabledToggle && !settings.autoSmsAlertsEnabled) {
            return@withContext
        }

        val parsed = SmsParser.parse(smsBody, sender, timestamp) ?: return@withContext
        val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context.applicationContext))
        val learningEngine = app?.merchantLearningEngine ?: MerchantLearningEngine.getInstance(context.applicationContext)

        val popupRequest = processMutex.withLock {
            if (repo.isDuplicateAutoTransaction(
                    amount = parsed.amount,
                    type = parsed.type,
                    timestamp = parsed.timestamp,
                    merchant = parsed.merchant,
                    rawSms = smsBody
                )
            ) {
                return@withLock null
            }

            val resolution = resolveAccount(repo, parsed)
            if (shouldIgnoreSmsSource(parsed, settings.ignoredSmsSources, resolution)) {
                return@withLock null
            }

            val matchedRule = learningEngine.findMatchingRule(parsed.merchant, recordHit = false)

            if (matchedRule?.isIgnored == true) {
                return@withLock null
            }

            var categories = repo.getAllCategoriesList()
            if (categories.isEmpty()) {
                repo.ensureSeededData()
                categories = repo.getAllCategoriesList()
            }

            if (matchedRule != null) {
                // Case C: Repeat merchant -> auto-save immediately with blank description
                val typeMatchedCategory = categories.firstOrNull { it.id == matchedRule.categoryId && it.type == parsed.type }
                val category = typeMatchedCategory ?: pickFallbackCategory(categories, parsed.type)
                    ?: return@withLock null

                val preferredAccount = if (resolution.matchedExplicitly) {
                    resolution.account
                } else {
                    matchedRule.defaultAccountId
                        ?.let { repo.getAccountById(it) }
                        ?.takeIf { !it.isHidden && !it.ignoreAutoSms }
                        ?: resolution.account
                }

                val autoNote = if (typeMatchedCategory != null) {
                    matchedRule.defaultNote.ifBlank { parsed.merchant }
                } else {
                    parsed.merchant
                }
                val autoSubcat = if (typeMatchedCategory != null) matchedRule.subcategoryName else null
                val autoTx = TransactionEntity(
                    type = parsed.type,
                    amount = parsed.amount,
                    accountId = preferredAccount.id,
                    categoryId = category.id,
                    subcategoryName = autoSubcat,
                    payee = parsed.merchant,
                    note = autoNote,
                    description = "",
                    timestamp = parsed.timestamp,
                    smsRaw = smsBody,
                    smsSender = sender,
                    isAutoDetected = true,
                    isConfirmed = typeMatchedCategory != null,
                    currencySymbol = settings.currencySymbol
                )
                val savedId = repo.saveTransaction(autoTx)
                // Only reinforce the merchant rule when transaction type matches the rule's category type
                if (typeMatchedCategory != null) {
                    learningEngine.learnRule(
                        merchant = parsed.merchant,
                        categoryId = category.id,
                        accountId = preferredAccount.id,
                        defaultNote = autoNote,
                        subcategoryName = autoSubcat,
                        lastAmount = parsed.amount
                    )
                }

                PopupRequest(
                    txId = savedId,
                    isKnownRepeat = typeMatchedCategory != null,
                    parsed = parsed,
                    account = preferredAccount,
                    category = category,
                    defaultNote = autoNote,
                    currencySymbol = settings.currencySymbol,
                    currencyIso = settings.currencyIso
                )
            } else {
                // Case B: Brand-new merchant -> launch full entry popup
                val fallbackCat = pickFallbackCategory(categories, parsed.type) ?: return@withLock null
                val pendingTx = TransactionEntity(
                    type = parsed.type,
                    amount = parsed.amount,
                    accountId = resolution.account.id,
                    categoryId = fallbackCat.id,
                    payee = parsed.merchant,
                    note = "",
                    description = "",
                    timestamp = parsed.timestamp,
                    smsRaw = smsBody,
                    smsSender = sender,
                    isAutoDetected = true,
                    isConfirmed = false,
                    currencySymbol = settings.currencySymbol
                )
                val pendingId = repo.saveTransaction(pendingTx)

                PopupRequest(
                    txId = pendingId,
                    isKnownRepeat = false,
                    parsed = parsed,
                    account = resolution.account,
                    category = fallbackCat,
                    defaultNote = "",
                    currencySymbol = settings.currencySymbol,
                    currencyIso = settings.currencyIso
                )
            }
        } ?: return@withContext

        launchPopupOrNotification(
            context = context,
            txId = popupRequest.txId,
            isKnownRepeat = popupRequest.isKnownRepeat,
            parsed = popupRequest.parsed,
            account = popupRequest.account,
            category = popupRequest.category,
            defaultNote = popupRequest.defaultNote,
            currencySymbol = popupRequest.currencySymbol,
            currencyIso = popupRequest.currencyIso
        )
    }

    suspend fun resolveAccount(repo: MoneyRepository, parsed: ParsedSms): AccountResolution {
        return resolveAccountFromList(repo.getAllAccountsList(), parsed)
    }

    /** Matches two account/card digit strings (supporting 3–5 digit bank/card masks). */
    fun suffixesMatch(a: String?, b: String?): Boolean {
        val da = a?.filter { it.isDigit() }.orEmpty()
        val db = b?.filter { it.isDigit() }.orEmpty()
        if (da.length < 3 || db.length < 3) return false
        return da == db || da.endsWith(db) || db.endsWith(da)
    }

    fun shouldIgnoreSmsSource(
        parsed: ParsedSms,
        ignoredSources: List<IgnoredSmsSource>,
        resolution: AccountResolution
    ): Boolean {
        val smsSuffix = parsed.accountSuffix
        if (!smsSuffix.isNullOrBlank() && ignoredSources.any { suffixesMatch(it.suffix, smsSuffix) }) {
            return true
        }
        return resolution.matchedExplicitly && resolution.account.ignoreAutoSms
    }

    fun resolveAccountFromList(allAccounts: List<AccountEntity>, parsed: ParsedSms): AccountResolution {
        if (allAccounts.isEmpty()) {
            return AccountResolution(
                account = AccountEntity(name = parsed.accountName ?: "Bank", type = if (parsed.isCard) AccountType.CARD else AccountType.BANK),
                matchedExplicitly = false
            )
        }

        // 1. Exact/tail suffix match (e.g. XX1234, XXXXX12345) — checks all accounts incl. ignored/hidden
        val suffixDigits = parsed.accountSuffix?.filter { it.isDigit() }
        if (!suffixDigits.isNullOrBlank()) {
            val bySuffix = allAccounts.firstOrNull { acc ->
                suffixesMatch(acc.accountNumberSuffix, suffixDigits)
            }
            if (bySuffix != null) {
                return AccountResolution(bySuffix, matchedExplicitly = true)
            }
        }

        fun matchesWithoutConflictingSuffix(acc: AccountEntity): Boolean {
            val accDigits = acc.accountNumberSuffix?.filter { it.isDigit() }.orEmpty()
            return accDigits.isBlank() || suffixDigits.isNullOrBlank() || suffixesMatch(accDigits, suffixDigits)
        }

        // 2. Card vs Bank keyword + bank name match (skip accounts linked to a different suffix)
        val bankWord = parsed.accountName?.trim().orEmpty()
        if (parsed.isCard) {
            val cardMatch = if (bankWord.isNotBlank()) {
                allAccounts
                    .sortedBy { it.ignoreAutoSms }
                    .firstOrNull {
                        !it.isHidden &&
                            it.type == AccountType.CARD &&
                            it.name.contains(bankWord, ignoreCase = true) &&
                            matchesWithoutConflictingSuffix(it)
                    }
            } else null
            if (cardMatch != null) {
                return AccountResolution(cardMatch, matchedExplicitly = true)
            }
            val fallbackCard = allAccounts.firstOrNull {
                !it.isHidden && !it.ignoreAutoSms && it.type == AccountType.CARD && matchesWithoutConflictingSuffix(it)
            }
            if (fallbackCard != null) {
                return AccountResolution(fallbackCard, matchedExplicitly = false)
            }
        }

        if (bankWord.isNotBlank()) {
            val bankByName = allAccounts
                .sortedBy { it.ignoreAutoSms }
                .firstOrNull {
                    !it.isHidden &&
                        it.type != AccountType.CASH &&
                        it.name.contains(bankWord, ignoreCase = true) &&
                        matchesWithoutConflictingSuffix(it)
                }
            if (bankByName != null) {
                return AccountResolution(bankByName, matchedExplicitly = true)
            }
        }

        // 3. Always default SMS bank transactions to an active Bank account (never Cash unless no Bank/Card exists)
        val bankDefault = allAccounts.firstOrNull { !it.isHidden && !it.ignoreAutoSms && it.type == AccountType.BANK }
            ?: allAccounts.firstOrNull { !it.isHidden && !it.ignoreAutoSms && it.type != AccountType.CASH }
            ?: allAccounts.firstOrNull { !it.isHidden && it.type == AccountType.BANK }
            ?: allAccounts.first()
        return AccountResolution(bankDefault, matchedExplicitly = false)
    }

    private fun pickFallbackCategory(categories: List<CategoryEntity>, type: TransactionType): CategoryEntity? {
        val ofType = categories.filter { it.type == type && it.parentId == null }
        return ofType.firstOrNull { it.name.equals("Other", ignoreCase = true) }
            ?: ofType.firstOrNull()
            ?: categories.firstOrNull()
    }

    private suspend fun launchPopupOrNotification(
        context: Context,
        txId: Long,
        isKnownRepeat: Boolean,
        parsed: ParsedSms,
        account: AccountEntity,
        category: CategoryEntity,
        defaultNote: String,
        currencySymbol: String,
        currencyIso: String
    ) {
        com.autoflow.moneymanager.ui.widget.MoneyWidgetUpdater.refreshAllSuspend(context)
        val popupIntent = SmsPopupActivity.buildIntent(
            context = context,
            txId = txId,
            isKnownRepeat = isKnownRepeat,
            merchant = parsed.merchant,
            amount = parsed.amount,
            type = parsed.type,
            accountId = account.id,
            categoryId = category.id,
            defaultNote = defaultNote,
            accountSuffix = parsed.accountSuffix,
            isCard = parsed.isCard,
            timestamp = parsed.timestamp
        )

        val powerMgr = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardMgr = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isScreenUnlocked = (powerMgr?.isInteractive != false) && (keyguardMgr?.isKeyguardLocked != true)
        val hasOverlayPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else true

        if (hasOverlayPerm && isScreenUnlocked) {
            runCatching {
                context.startActivity(popupIntent)
                return
            }
        }

        // Graceful fallback: high-priority notification with full-screen/tap launch into SmsPopupActivity
        NotificationEngine.createNotificationChannel(context)
        val notifId = 100_000 + (txId % 900_000L).toInt()
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            popupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedAmt = MainViewModel.formatPlainAmount(parsed.amount, 2, currencyIso)
        val verb = if (parsed.type == TransactionType.INCOME) "Received" else "Paid"
        val title = if (isKnownRepeat) {
            "Auto-Saved $currencySymbol$formattedAmt • ${parsed.merchant}"
        } else {
            "$verb $currencySymbol$formattedAmt at ${parsed.merchant}"
        }
        val text = if (isKnownRepeat) {
            "${category.name} • ${account.name} — Tap to add description"
        } else {
            "${account.name} — Tap to choose category & note"
        }

        val builder = NotificationCompat.Builder(context, NotificationEngine.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (hasOverlayPerm || !isScreenUnlocked) {
            builder.setFullScreenIntent(pendingIntent, true)
        }

        try {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (_: SecurityException) {
            // Notification permission not granted yet
        }
    }
}
