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

        if (repo.isDuplicateAutoTransaction(parsed.amount, parsed.type, parsed.timestamp)) {
            return@withContext
        }

        val resolution = resolveAccount(repo, parsed)
        val matchedRule = learningEngine.findMatchingRule(parsed.merchant)

        if (matchedRule?.isIgnored == true) {
            return@withContext
        }

        val categories = repo.getAllCategoriesList()
        val capturedUpiNote = if (settings.upiNoteCaptureEnabled) {
            com.autoflow.moneymanager.engine.upi.UpiNoteBuffer.consumeMatch(parsed.amount)?.note.orEmpty()
        } else ""

        if (matchedRule != null) {
            // Case C: Repeat merchant -> auto-save immediately; put captured UPI note in Description (Option B)
            val category = categories.firstOrNull { it.id == matchedRule.categoryId && it.type == parsed.type }
                ?: categories.firstOrNull { it.id == matchedRule.categoryId }
                ?: pickFallbackCategory(categories, parsed.type)

            val preferredAccount = if (resolution.matchedExplicitly) {
                resolution.account
            } else {
                matchedRule.defaultAccountId?.let { repo.getAccountById(it) } ?: resolution.account
            }

            val autoNote = matchedRule.defaultNote.ifBlank { parsed.merchant }
            val autoTx = TransactionEntity(
                type = parsed.type,
                amount = parsed.amount,
                accountId = preferredAccount.id,
                categoryId = category.id,
                subcategoryName = matchedRule.subcategoryName,
                payee = parsed.merchant,
                note = autoNote,
                description = capturedUpiNote,
                timestamp = parsed.timestamp,
                smsRaw = smsBody,
                smsSender = sender,
                isAutoDetected = true,
                isConfirmed = true,
                currencySymbol = settings.currencySymbol
            )
            val savedId = repo.saveTransaction(autoTx)
            learningEngine.learnRule(
                merchant = parsed.merchant,
                categoryId = category.id,
                accountId = preferredAccount.id,
                defaultNote = autoNote,
                subcategoryName = matchedRule.subcategoryName,
                lastAmount = parsed.amount
            )

            launchPopupOrNotification(
                context = context,
                txId = savedId,
                isKnownRepeat = true,
                parsed = parsed,
                account = preferredAccount,
                category = category,
                defaultNote = autoNote,
                defaultDescription = capturedUpiNote,
                currencySymbol = settings.currencySymbol
            )
        } else {
            // Case B: Brand-new merchant -> put captured UPI note in Note (Option B) & launch full entry popup
            val fallbackCat = pickFallbackCategory(categories, parsed.type)
            val pendingTx = TransactionEntity(
                type = parsed.type,
                amount = parsed.amount,
                accountId = resolution.account.id,
                categoryId = fallbackCat.id,
                payee = parsed.merchant,
                note = capturedUpiNote,
                description = "",
                timestamp = parsed.timestamp,
                smsRaw = smsBody,
                smsSender = sender,
                isAutoDetected = true,
                isConfirmed = false,
                currencySymbol = settings.currencySymbol
            )
            val pendingId = repo.saveTransaction(pendingTx)

            launchPopupOrNotification(
                context = context,
                txId = pendingId,
                isKnownRepeat = false,
                parsed = parsed,
                account = resolution.account,
                category = fallbackCat,
                defaultNote = capturedUpiNote,
                defaultDescription = "",
                currencySymbol = settings.currencySymbol
            )
        }
    }

    suspend fun resolveAccount(repo: MoneyRepository, parsed: ParsedSms): AccountResolution {
        val allAccounts = repo.getAllAccountsList()
        if (allAccounts.isEmpty()) {
            return AccountResolution(
                account = AccountEntity(name = parsed.accountName ?: "Bank", type = if (parsed.isCard) AccountType.CARD else AccountType.BANK),
                matchedExplicitly = false
            )
        }

        // 1. Exact suffix match (e.g. XX1234)
        val suffixDigits = parsed.accountSuffix?.replace(Regex("[^0-9]"), "")
        if (!suffixDigits.isNullOrBlank()) {
            val bySuffix = allAccounts.firstOrNull { acc ->
                val accDigits = acc.accountNumberSuffix?.replace(Regex("[^0-9]"), "")
                !accDigits.isNullOrBlank() && accDigits == suffixDigits
            }
            if (bySuffix != null) {
                return AccountResolution(bySuffix, matchedExplicitly = true)
            }
        }

        // 2. Card vs Bank keyword + bank name match
        val bankWord = parsed.accountName?.trim().orEmpty()
        if (parsed.isCard) {
            val cardMatch = if (bankWord.isNotBlank()) {
                allAccounts.firstOrNull {
                    it.type == AccountType.CARD && it.name.contains(bankWord, ignoreCase = true)
                }
            } else null
            val anyCard = cardMatch ?: allAccounts.firstOrNull { !it.isHidden && it.type == AccountType.CARD }
                ?: allAccounts.firstOrNull { it.type == AccountType.CARD }
            if (anyCard != null) {
                return AccountResolution(anyCard, matchedExplicitly = true)
            }
        }

        if (bankWord.isNotBlank()) {
            val bankByName = allAccounts.firstOrNull {
                !it.isHidden && it.type != AccountType.CASH && it.name.contains(bankWord, ignoreCase = true)
            }
            if (bankByName != null) {
                return AccountResolution(bankByName, matchedExplicitly = true)
            }
        }

        // 3. Always default SMS bank transactions to a Bank account (never Cash unless no Bank/Card exists!)
        val bankDefault = allAccounts.firstOrNull { !it.isHidden && it.type == AccountType.BANK }
            ?: allAccounts.firstOrNull { !it.isHidden && it.type != AccountType.CASH }
            ?: allAccounts.first()
        return AccountResolution(bankDefault, matchedExplicitly = false)
    }

    private fun pickFallbackCategory(categories: List<CategoryEntity>, type: TransactionType): CategoryEntity {
        val ofType = categories.filter { it.type == type && it.parentId == null }
        return ofType.firstOrNull { it.name.equals("Other", ignoreCase = true) }
            ?: ofType.firstOrNull()
            ?: categories.first()
    }

    private fun launchPopupOrNotification(
        context: Context,
        txId: Long,
        isKnownRepeat: Boolean,
        parsed: ParsedSms,
        account: AccountEntity,
        category: CategoryEntity,
        defaultNote: String,
        defaultDescription: String,
        currencySymbol: String
    ) {
        com.autoflow.moneymanager.ui.widget.MoneyWidgetUpdater.refreshAll(context)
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
            defaultDescription = defaultDescription,
            accountSuffix = parsed.accountSuffix,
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
        val notifId = (txId % 90000L).toInt() + 5000
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            popupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedAmt = MainViewModel.formatPlainAmount(parsed.amount, 2)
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
