package com.autoflow.moneymanager.ui.screens.sms

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.repository.ExpenseSplitSpec
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.engine.SmsPipelineProcessor
import com.autoflow.moneymanager.ui.components.SmsIgnoreOptionsDialog
import com.autoflow.moneymanager.ui.screens.entry.TransactionEntryScreen
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyManagerTheme
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.pressBounce
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-screen SMS entry overlay triggered automatically when a transaction SMS arrives:
 * - Known repeat merchant: launches minimal quick description overlay on top of already-saved tx.
 * - Brand-new merchant/QR: launches full TransactionEntryScreen with Ignore option.
 */
class SmsPopupActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_TX_ID = "extra_tx_id"
        private const val EXTRA_IS_KNOWN_REPEAT = "extra_is_known_repeat"
        private const val EXTRA_MERCHANT = "extra_merchant"
        private const val EXTRA_AMOUNT = "extra_amount"
        private const val EXTRA_TYPE = "extra_type"
        private const val EXTRA_ACCOUNT_ID = "extra_account_id"
        private const val EXTRA_CATEGORY_ID = "extra_category_id"
        private const val EXTRA_DEFAULT_NOTE = "extra_default_note"
        private const val EXTRA_ACCOUNT_SUFFIX = "extra_default_suffix"
        private const val EXTRA_IS_CARD = "extra_is_card"
        private const val EXTRA_TIMESTAMP = "extra_timestamp"
        private const val STATE_ACTIVE_INTENT = "state_active_intent"
        private const val STATE_PENDING_INTENTS = "state_pending_intents"

        fun buildIntent(
            context: Context,
            txId: Long,
            isKnownRepeat: Boolean,
            merchant: String,
            amount: Double,
            type: TransactionType,
            accountId: Long,
            categoryId: Long,
            defaultNote: String,
            accountSuffix: String?,
            isCard: Boolean = false,
            timestamp: Long
        ): Intent {
            return Intent(context, SmsPopupActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra(EXTRA_TX_ID, txId)
                putExtra(EXTRA_IS_KNOWN_REPEAT, isKnownRepeat)
                putExtra(EXTRA_MERCHANT, merchant)
                putExtra(EXTRA_AMOUNT, amount)
                putExtra(EXTRA_TYPE, type.name)
                putExtra(EXTRA_ACCOUNT_ID, accountId)
                putExtra(EXTRA_CATEGORY_ID, categoryId)
                putExtra(EXTRA_DEFAULT_NOTE, defaultNote)
                putExtra(EXTRA_ACCOUNT_SUFFIX, accountSuffix)
                putExtra(EXTRA_IS_CARD, isCard)
                putExtra(EXTRA_TIMESTAMP, timestamp)
            }
        }
    }

    private var activeIntentState = mutableStateOf<Intent?>(null)
    private val pendingIntentQueue = ArrayDeque<Intent>()
    private var queuedCountState = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val restoredActive = savedInstanceState?.let { bundle ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                bundle.getParcelable(STATE_ACTIVE_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                bundle.getParcelable(STATE_ACTIVE_INTENT)
            }
        }
        val restoredQueue = savedInstanceState?.let { bundle ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                bundle.getParcelableArrayList(STATE_PENDING_INTENTS, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                bundle.getParcelableArrayList(STATE_PENDING_INTENTS)
            }
        }
        activeIntentState.value = restoredActive ?: intent
        if (!restoredQueue.isNullOrEmpty()) {
            pendingIntentQueue.clear()
            pendingIntentQueue.addAll(restoredQueue)
            queuedCountState.value = pendingIntentQueue.size
        }

        val app = application as MoneyManagerApp
        val repository = app.repository
        val settingsManager = app.settingsManager
        val learningEngine = app.merchantLearningEngine

        setContent {
            val settings by settingsManager.settings.collectAsState()
            val accounts by repository.allAccounts.collectAsState(initial = emptyList())
            val categories by repository.allCategories.collectAsState(initial = emptyList())
            val tags by repository.allTags.collectAsState(initial = emptyList())
            val allTransactions by repository.allTransactions.collectAsState(initial = emptyList())
            val curIntent = activeIntentState.value ?: intent

            val txId = curIntent.getLongExtra(EXTRA_TX_ID, 0L)
            val isKnownRepeat = curIntent.getBooleanExtra(EXTRA_IS_KNOWN_REPEAT, false)
            val merchant = curIntent.getStringExtra(EXTRA_MERCHANT) ?: "Merchant"
            val amount = curIntent.getDoubleExtra(EXTRA_AMOUNT, 0.0)
            val typeStr = curIntent.getStringExtra(EXTRA_TYPE) ?: TransactionType.EXPENSE.name
            val txType = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
            val accountId = curIntent.getLongExtra(EXTRA_ACCOUNT_ID, 1L)
            val categoryId = curIntent.getLongExtra(EXTRA_CATEGORY_ID, 1L)
            val defaultNote = curIntent.getStringExtra(EXTRA_DEFAULT_NOTE) ?: ""
            val accountSuffix = curIntent.getStringExtra(EXTRA_ACCOUNT_SUFFIX)
            val isCardSms = curIntent.getBooleanExtra(EXTRA_IS_CARD, false)
            val timestamp = curIntent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())

            val recentNotes = remember(allTransactions) {
                allTransactions.mapNotNull { it.transaction.note.trim().takeIf { n -> n.isNotEmpty() } }.distinct().take(40)
            }

            MoneyManagerTheme(
                darkTheme = settings.darkMode,
                themeAccentName = settings.themeColor,
                invertColors = settings.invertColors
            ) {
                var loadedTx by remember(txId) { mutableStateOf<TransactionWithDetails?>(null) }
                LaunchedEffect(txId) {
                    if (txId > 0L) {
                        loadedTx = repository.getTransactionById(txId)
                    }
                }

                val fallbackEntity = remember(txId, txType, amount, accountId, categoryId, merchant, defaultNote, timestamp, isKnownRepeat) {
                    TransactionEntity(
                        id = txId,
                        type = txType,
                        amount = amount,
                        accountId = accountId,
                        categoryId = categoryId,
                        payee = merchant,
                        note = defaultNote,
                        description = "",
                        timestamp = timestamp,
                        isAutoDetected = true,
                        isConfirmed = isKnownRepeat,
                        currencySymbol = settings.currencySymbol
                    )
                }

                val effectiveDetails = loadedTx ?: TransactionWithDetails(
                    transaction = fallbackEntity,
                    account = accounts.firstOrNull { it.id == accountId },
                    toAccount = null,
                    category = categories.firstOrNull { it.id == categoryId }
                )

                val scope = rememberCoroutineScope()
                var showFullEditor by remember(txId, isKnownRepeat) { mutableStateOf(!isKnownRepeat) }
                var savingInProgress by remember(txId) { mutableStateOf(false) }
                val queuedCount = queuedCountState.value

                BackHandler {
                    if (!savingInProgress) closePopupAndReturn()
                }

                val displayState = PopupDisplayState(
                    txId = txId,
                    isKnownRepeat = isKnownRepeat,
                    fullMode = showFullEditor,
                    merchant = merchant,
                    amount = amount,
                    txType = txType,
                    accountId = accountId,
                    categoryId = categoryId,
                    defaultNote = defaultNote,
                    accountSuffix = accountSuffix,
                    isCardSms = isCardSms,
                    timestamp = timestamp,
                    effectiveDetails = effectiveDetails,
                    fallbackEntity = fallbackEntity
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = displayState,
                        contentKey = { Triple(it.txId, it.isKnownRepeat, it.fullMode) },
                        transitionSpec = {
                            fadeIn(MoneyMotion.Tween180).togetherWith(fadeOut(MoneyMotion.Tween140))
                        },
                        label = "SmsPopupModeSwitch"
                    ) { state ->
                        if (state.fullMode) {
                            TransactionEntryScreen(
                                existing = state.effectiveDetails,
                                initialType = state.txType,
                                initialTimestamp = state.timestamp,
                                initialAccountId = state.accountId,
                                initialToAccountId = null,
                                accounts = accounts,
                                categories = categories,
                                tags = tags,
                                recentNotes = recentNotes,
                                settings = settings,
                                onSelectCurrency = settingsManager::setCurrency,
                                onAddCategory = { n, icon, t, parent, colorHex ->
                                    scope.launch {
                                        val nextSeq = (categories
                                            .filter { it.type == t && it.parentId == parent }
                                            .maxOfOrNull { it.orderSeq } ?: 0) + 1
                                        repository.addCategory(
                                            CategoryEntity(
                                                name = n.trim(),
                                                icon = icon.trim(),
                                                type = t,
                                                parentId = parent,
                                                orderSeq = nextSeq,
                                                colorHex = colorHex
                                            )
                                        )
                                    }
                                },
                                onUpdateCategory = { updated ->
                                    scope.launch { repository.updateCategory(updated.copy(name = updated.name.trim(), icon = updated.icon.trim())) }
                                },
                                onReorderCategories = { subset ->
                                    scope.launch { repository.reorderCategories(MainViewModel.computeReorderedCategories(subset)) }
                                },
                                onDeleteCategory = { cat ->
                                    scope.launch { repository.deleteCategory(cat) }
                                },
                                onAddTag = { name ->
                                    scope.launch { repository.insertTag(name) }
                                },
                                onSave = { ex, t, amt, accId, toId, catId, sub, fee, n, desc, tgs, photo, rep, inst, bm, ts, splitSpec ->
                                    if (savingInProgress) return@TransactionEntryScreen
                                    savingInProgress = true
                                    scope.launch {
                                        val oldTx = if (state.txId > 0L && loadedTx?.transaction?.id != state.txId) {
                                            repository.getTransactionById(state.txId)?.transaction ?: (ex ?: state.fallbackEntity)
                                        } else {
                                            ex ?: state.fallbackEntity
                                        }
                                        val trimmedNote = n.trim()
                                        if (splitSpec != null && t == TransactionType.EXPENSE && splitSpec.myAmount > 0.0 && splitSpec.othersAmount > 0.0) {
                                            val myTx = oldTx.copy(
                                                type = TransactionType.EXPENSE,
                                                amount = splitSpec.myAmount,
                                                accountId = accId,
                                                toAccountId = null,
                                                categoryId = catId,
                                                subcategoryName = sub,
                                                feeAmount = 0.0,
                                                payee = state.merchant,
                                                note = trimmedNote,
                                                description = desc.trim(),
                                                tags = tgs.trim(),
                                                photoUri = photo,
                                                repeatType = "NONE",
                                                installmentMonths = 1,
                                                isBookmarked = bm,
                                                timestamp = ts,
                                                isConfirmed = true,
                                                isAutoDetected = true,
                                                currencySymbol = settings.currencySymbol
                                            )
                                            val othersNoteResolved = splitSpec.othersNote.trim().ifBlank {
                                                if (trimmedNote.isNotBlank()) "$trimmedNote (Others)" else "Paid for others"
                                            }
                                            val othersTx = TransactionEntity(
                                                id = 0L,
                                                type = TransactionType.EXPENSE,
                                                amount = splitSpec.othersAmount,
                                                accountId = accId,
                                                toAccountId = null,
                                                categoryId = splitSpec.othersCategoryId,
                                                payee = state.merchant,
                                                note = othersNoteResolved,
                                                description = desc.trim(),
                                                tags = tgs.trim(),
                                                timestamp = ts,
                                                isAutoDetected = true,
                                                isConfirmed = true,
                                                subcategoryName = splitSpec.othersSubcategoryName,
                                                currencySymbol = settings.currencySymbol
                                            )
                                            repository.saveSplitTransactions(
                                                oldTx = oldTx.takeIf { it.id != 0L },
                                                myTx = myTx,
                                                othersTx = othersTx
                                            )
                                        } else {
                                            val updatedTx = oldTx.copy(
                                                type = t,
                                                amount = amt,
                                                accountId = accId,
                                                toAccountId = if (t == TransactionType.TRANSFER) toId else null,
                                                categoryId = catId,
                                                subcategoryName = sub,
                                                feeAmount = fee,
                                                payee = state.merchant,
                                                note = trimmedNote,
                                                description = desc.trim(),
                                                tags = tgs.trim(),
                                                photoUri = photo,
                                                repeatType = rep,
                                                installmentMonths = inst,
                                                isBookmarked = bm,
                                                timestamp = ts,
                                                isConfirmed = true,
                                                isAutoDetected = true,
                                                currencySymbol = settings.currencySymbol
                                            )
                                            if (oldTx.id != 0L) {
                                                repository.updateTransaction(oldTx, updatedTx)
                                            } else {
                                                repository.saveTransaction(updatedTx)
                                            }
                                        }
                                        if (t != TransactionType.TRANSFER) {
                                            val categoryTypeMap = categories.associate { it.id to it.type }
                                            learningEngine.learnRule(
                                                merchant = state.merchant,
                                                categoryId = catId,
                                                accountId = accId,
                                                defaultNote = trimmedNote,
                                                subcategoryName = sub,
                                                lastAmount = amt,
                                                clearNote = trimmedNote.isEmpty() && oldTx.note.isNotBlank(),
                                                clearSubcategory = sub == null && oldTx.subcategoryName != null,
                                                transactionType = t,
                                                categoryTypeById = { id -> categoryTypeMap[id] },
                                                incrementHit = !state.isKnownRepeat
                                            )
                                        }
                                        closePopupAndReturn()
                                    }
                                },
                                onDelete = { tx ->
                                    if (savingInProgress) return@TransactionEntryScreen
                                    savingInProgress = true
                                    scope.launch {
                                        if (tx.id != 0L) repository.deleteTransaction(tx)
                                        closePopupAndReturn()
                                    }
                                },
                                onDuplicate = {},
                                onDismiss = {
                                    if (!savingInProgress) closePopupAndReturn()
                                },
                                isSmsReview = true,
                                smsMerchant = state.merchant,
                                smsCategoryPreselected = state.isKnownRepeat,
                                smsSuffixToLink = state.accountSuffix,
                                smsIsCard = state.isCardSms,
                                onLinkSuffixToAccount = { targetAccId, suffix ->
                                    scope.launch {
                                        repository.linkAccountSuffixIfEmpty(targetAccId, suffix)
                                    }
                                },
                                onIgnoreOnce = {
                                    if (savingInProgress) return@TransactionEntryScreen
                                    savingInProgress = true
                                    scope.launch {
                                        val freshTx = if (state.txId > 0L) repository.getTransactionById(state.txId)?.transaction else null
                                        val targetTx = freshTx ?: state.effectiveDetails.transaction
                                        if (targetTx.id != 0L) {
                                            repository.deleteTransaction(targetTx)
                                        }
                                        closePopupAndReturn()
                                    }
                                },
                                onIgnoreAccountSuffix = { suffix ->
                                    if (savingInProgress) return@TransactionEntryScreen
                                    savingInProgress = true
                                    scope.launch {
                                        val freshDetails = if (state.txId > 0L) repository.getTransactionById(state.txId) else null
                                        val targetTx = freshDetails?.transaction ?: state.effectiveDetails.transaction
                                        if (targetTx.id != 0L) {
                                            repository.deleteTransaction(targetTx)
                                        }
                                        val acc = freshDetails?.account ?: state.effectiveDetails.account
                                        val accMatches = acc != null &&
                                            SmsPipelineProcessor.suffixesMatch(acc.accountNumberSuffix, suffix)
                                        if (accMatches && acc != null) {
                                            repository.updateAccount(acc.copy(ignoreAutoSms = true))
                                        } else {
                                            val label = if (state.isCardSms) "Card XX$suffix" else "Bank A/c XX$suffix"
                                            settingsManager.addIgnoredSmsSource(suffix, label = label, isCard = state.isCardSms)
                                        }
                                        closePopupAndReturn()
                                    }
                                },
                                onIgnore = {
                                    if (savingInProgress) return@TransactionEntryScreen
                                    savingInProgress = true
                                    scope.launch {
                                        val freshTx = if (state.txId > 0L) repository.getTransactionById(state.txId)?.transaction else null
                                        val targetTx = freshTx ?: state.effectiveDetails.transaction
                                        if (targetTx.id != 0L) {
                                            repository.deleteTransaction(targetTx)
                                        }
                                        learningEngine.markIgnored(state.merchant)
                                        closePopupAndReturn()
                                    }
                                }
                            )
                        } else {
                            MinimalRepeatSmsPopup(
                                txDetails = state.effectiveDetails,
                                merchant = state.merchant,
                                accountSuffix = state.accountSuffix,
                                isCard = state.isCardSms,
                                settings = settings,
                                isSaving = savingInProgress,
                                pendingQueueCount = queuedCount,
                                onSave = { updatedNote, updatedDesc, linkSuffix ->
                                    if (savingInProgress) return@MinimalRepeatSmsPopup
                                    savingInProgress = true
                                    scope.launch {
                                        val oldTx = if (state.txId > 0L && loadedTx?.transaction?.id != state.txId) {
                                            repository.getTransactionById(state.txId)?.transaction ?: state.effectiveDetails.transaction
                                        } else {
                                            state.effectiveDetails.transaction
                                        }
                                        val trimmedNote = updatedNote.trim()
                                        val newTx = oldTx.copy(
                                            note = trimmedNote,
                                            description = updatedDesc.trim(),
                                            isConfirmed = true
                                        )
                                        if (oldTx.id != 0L) {
                                            repository.updateTransaction(oldTx, newTx)
                                        } else {
                                            repository.saveTransaction(newTx)
                                        }
                                        val categoryTypeMap = categories.associate { it.id to it.type }
                                        learningEngine.learnRule(
                                            merchant = state.merchant,
                                            categoryId = oldTx.categoryId,
                                            accountId = oldTx.accountId,
                                            defaultNote = trimmedNote,
                                            subcategoryName = oldTx.subcategoryName,
                                            lastAmount = oldTx.amount,
                                            clearNote = trimmedNote.isEmpty() && oldTx.note.isNotBlank(),
                                            transactionType = oldTx.type,
                                            categoryTypeById = { id -> categoryTypeMap[id] },
                                            incrementHit = !state.isKnownRepeat
                                        )
                                        if (linkSuffix && !state.accountSuffix.isNullOrBlank()) {
                                            repository.linkAccountSuffixIfEmpty(oldTx.accountId, state.accountSuffix)
                                        }
                                        closePopupAndReturn()
                                    }
                                },
                                onFullEdit = { if (!savingInProgress) showFullEditor = true },
                                onIgnoreOnce = {
                                    if (savingInProgress) return@MinimalRepeatSmsPopup
                                    savingInProgress = true
                                    scope.launch {
                                        val freshTx = if (state.txId > 0L) repository.getTransactionById(state.txId)?.transaction else null
                                        val targetTx = freshTx ?: state.effectiveDetails.transaction
                                        if (targetTx.id != 0L) {
                                            repository.deleteTransaction(targetTx)
                                        }
                                        closePopupAndReturn()
                                    }
                                },
                                onIgnoreFuture = {
                                    if (savingInProgress) return@MinimalRepeatSmsPopup
                                    savingInProgress = true
                                    scope.launch {
                                        val freshTx = if (state.txId > 0L) repository.getTransactionById(state.txId)?.transaction else null
                                        val targetTx = freshTx ?: state.effectiveDetails.transaction
                                        if (targetTx.id != 0L) {
                                            repository.deleteTransaction(targetTx)
                                        }
                                        learningEngine.markIgnored(state.merchant)
                                        closePopupAndReturn()
                                    }
                                },
                                onIgnoreAccountSuffix = { suffix ->
                                    if (savingInProgress) return@MinimalRepeatSmsPopup
                                    savingInProgress = true
                                    scope.launch {
                                        val freshDetails = if (state.txId > 0L) repository.getTransactionById(state.txId) else null
                                        val targetTx = freshDetails?.transaction ?: state.effectiveDetails.transaction
                                        if (targetTx.id != 0L) {
                                            repository.deleteTransaction(targetTx)
                                        }
                                        val acc = freshDetails?.account ?: state.effectiveDetails.account
                                        val accMatches = acc != null &&
                                            SmsPipelineProcessor.suffixesMatch(acc.accountNumberSuffix, suffix)
                                        if (accMatches && acc != null) {
                                            repository.updateAccount(acc.copy(ignoreAutoSms = true))
                                        } else {
                                            val label = if (state.isCardSms) "Card XX$suffix" else "Bank A/c XX$suffix"
                                            settingsManager.addIgnoredSmsSource(suffix, label = label, isCard = state.isCardSms)
                                        }
                                        closePopupAndReturn()
                                    }
                                },
                                onCloseKeepSaved = { if (!savingInProgress) closePopupAndReturn() }
                            )
                        }
                    }

                    if (showFullEditor && queuedCount > 0) {
                        val badgeColors = LocalMoneyColors.current
                        Surface(
                            color = badgeColors.surfaceBg,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.8.dp, badgeColors.borderMain),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 6.dp)
                        ) {
                            Text(
                                text = "+$queuedCount more pending",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = badgeColors.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        activeIntentState.value?.let { outState.putParcelable(STATE_ACTIVE_INTENT, it) }
        if (pendingIntentQueue.isNotEmpty()) {
            outState.putParcelableArrayList(STATE_PENDING_INTENTS, ArrayList(pendingIntentQueue))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val currentTxId = activeIntentState.value?.getLongExtra(EXTRA_TX_ID, -1L) ?: -1L
        val incomingTxId = intent.getLongExtra(EXTRA_TX_ID, -2L)
        if (incomingTxId > 0L && incomingTxId == currentTxId) {
            return
        }
        if (incomingTxId > 0L && pendingIntentQueue.any { it.getLongExtra(EXTRA_TX_ID, -2L) == incomingTxId }) {
            return
        }
        if (currentTxId > 0L && incomingTxId != currentTxId) {
            pendingIntentQueue.addLast(intent)
            queuedCountState.value = pendingIntentQueue.size
            return
        }
        setIntent(intent)
        activeIntentState.value = intent
    }

    private fun closePopupAndReturn() {
        val next = pendingIntentQueue.removeFirstOrNull()
        queuedCountState.value = pendingIntentQueue.size
        if (next != null) {
            setIntent(next)
            activeIntentState.value = next
            return
        }
        // Isolated taskAffinity="" + singleInstance ensures finishing removes only the popup task
        // and returns directly to the previous foreground app (e.g. UPI app).
        finishAndRemoveTask()
    }
}

private data class PopupDisplayState(
    val txId: Long,
    val isKnownRepeat: Boolean,
    val fullMode: Boolean,
    val merchant: String,
    val amount: Double,
    val txType: TransactionType,
    val accountId: Long,
    val categoryId: Long,
    val defaultNote: String,
    val accountSuffix: String?,
    val isCardSms: Boolean,
    val timestamp: Long,
    val effectiveDetails: TransactionWithDetails,
    val fallbackEntity: TransactionEntity
)

@Composable
private fun MinimalRepeatSmsPopup(
    txDetails: TransactionWithDetails,
    merchant: String,
    accountSuffix: String?,
    isCard: Boolean,
    settings: AppSettings,
    isSaving: Boolean,
    pendingQueueCount: Int,
    onSave: (note: String, description: String, linkSuffix: Boolean) -> Unit,
    onFullEdit: () -> Unit,
    onIgnoreOnce: () -> Unit,
    onIgnoreFuture: () -> Unit,
    onIgnoreAccountSuffix: (String) -> Unit,
    onCloseKeepSaved: () -> Unit
) {
    val colors = LocalMoneyColors.current
    val tx = txDetails.transaction
    var noteText by remember(tx.id) { mutableStateOf(tx.note) }
    var editingNote by remember(tx.id) { mutableStateOf(false) }
    var descriptionText by remember(tx.id) { mutableStateOf(tx.description) }
    var linkSuffix by remember(tx.id) { mutableStateOf(true) }
    var showIgnoreDialog by remember(tx.id) { mutableStateOf(false) }
    val descFocus = remember { FocusRequester() }

    LaunchedEffect(tx.id) {
        runCatching { descFocus.requestFocus() }
    }

    val amtColor = when (tx.type) {
        TransactionType.INCOME -> colors.incomeColor
        TransactionType.EXPENSE -> colors.expenseColor
        TransactionType.TRANSFER -> colors.textPrimary
    }
    val dateLabel = remember(tx.timestamp) {
        SimpleDateFormat("EEE, dd/MM/yy  h:mm a", Locale.ENGLISH).format(Date(tx.timestamp))
    }

    Surface(
        color = colors.canvasBg,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = colors.incomeColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Auto-Saved Entry",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.incomeColor,
                        modifier = Modifier.weight(1f)
                    )
                    if (pendingQueueCount > 0) {
                        Box(
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceBg)
                                .border(0.7.dp, colors.borderMain, RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "+$pendingQueueCount more pending",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.accent
                            )
                        }
                    }
                    TextButton(onClick = onFullEdit, enabled = !isSaving) {
                        Text("Full Edit", fontSize = 13.sp, color = colors.accent)
                    }
                    IconButton(onClick = onCloseKeepSaved, enabled = !isSaving, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.textMedium)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Summary Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceBg)
                        .border(0.8.dp, colors.borderMain, RoundedCornerShape(12.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        text = merchant,
                        fontSize = 15.sp,
                        color = colors.textMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = MainViewModel.formatMoney(tx.amount, settings),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = amtColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = dateLabel,
                        fontSize = 12.sp,
                        color = colors.textLight
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val catName = txDetails.category?.let { c ->
                            listOfNotNull(c.name, tx.subcategoryName).joinToString(" / ")
                        } ?: "Category"
                        val accName = txDetails.account?.name ?: "Bank"

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.canvasBg)
                                .border(0.6.dp, colors.borderSub, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(catName, fontSize = 12.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.canvasBg)
                                .border(0.6.dp, colors.borderSub, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(accName, fontSize = 12.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Note (optional inline edit)
                    if (editingNote) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Note") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.canvasBg)
                                .clickable { editingNote = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Note: ${noteText.ifBlank { merchant }}",
                                fontSize = 13.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Change Note",
                                tint = colors.textMedium,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Change", fontSize = 12.sp, color = colors.accent)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { descriptionText = it },
                        label = { Text("Description (optional)") },
                        placeholder = { Text("What was this payment for?") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(descFocus)
                    )

                    val acc = txDetails.account
                    if (!accountSuffix.isNullOrBlank() && acc != null && acc.accountNumberSuffix.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { linkSuffix = !linkSuffix },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = linkSuffix, onCheckedChange = { linkSuffix = it })
                            Text(
                                text = "Link card/a/c ending $accountSuffix to ${acc.name}",
                                fontSize = 12.sp,
                                color = colors.textMedium
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSave(noteText, descriptionText, linkSuffix) },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .pressBounce(0.96f, enabled = !isSaving)
                ) {
                    Text(if (isSaving) "Saving..." else "Save", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showIgnoreDialog = true },
                        enabled = !isSaving,
                        border = BorderStroke(0.8.dp, colors.borderMain),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Ignore...", fontSize = 13.sp, color = colors.expenseColor)
                    }
                    OutlinedButton(
                        onClick = onCloseKeepSaved,
                        enabled = !isSaving,
                        border = BorderStroke(0.8.dp, colors.borderMain),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Keep Saved", fontSize = 13.sp, color = colors.textPrimary)
                    }
                }
            }
        }
    }

    if (showIgnoreDialog) {
        SmsIgnoreOptionsDialog(
            merchantLabel = merchant,
            accountSuffix = accountSuffix,
            isCard = isCard,
            onDismiss = { showIgnoreDialog = false },
            onIgnoreOnce = {
                showIgnoreDialog = false
                onIgnoreOnce()
            },
            onIgnoreMerchantAlways = {
                showIgnoreDialog = false
                onIgnoreFuture()
            },
            onIgnoreAccountAlways = { suffix ->
                showIgnoreDialog = false
                onIgnoreAccountSuffix(suffix)
            }
        )
    }
}
