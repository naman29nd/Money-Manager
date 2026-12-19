package com.autoflow.moneymanager.ui.screens.entry

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.PopupProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.autoflow.moneymanager.data.repository.ExpenseSplitSpec
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.CurrencyOption
import com.autoflow.moneymanager.data.local.SUPPORTED_CURRENCIES
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TagEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.components.CommaAmountVisualTransformation
import com.autoflow.moneymanager.ui.components.InEntryCategoryManagerDialog
import com.autoflow.moneymanager.ui.components.SmsIgnoreOptionsDialog
import com.autoflow.moneymanager.util.AmountFormatter
import com.autoflow.moneymanager.ui.theme.KeypadHeaderBlack
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.TextReversal
import com.autoflow.moneymanager.ui.theme.pressBounce
import com.autoflow.moneymanager.ui.theme.rememberActiveSnapshot
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.floor

private enum class EntryFieldFocus {
    NONE, AMOUNT, FEE, CATEGORY, ACCOUNT, FROM_ACCOUNT, TO_ACCOUNT, NOTE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionEntryScreen(
    existing: TransactionWithDetails?,
    initialType: TransactionType,
    initialTimestamp: Long?,
    initialAccountId: Long?,
    initialToAccountId: Long?,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    tags: List<TagEntity>,
    recentNotes: List<String>,
    settings: AppSettings,
    onSelectCurrency: (CurrencyOption) -> Unit,
    onAddCategory: (name: String, icon: String, type: TransactionType, parentId: Long?, colorHex: Long) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit = {},
    onReorderCategories: (List<CategoryEntity>) -> Unit = {},
    onDeleteCategory: (CategoryEntity) -> Unit = {},
    onAddTag: (String) -> Unit,
    onSave: (
        existingTx: TransactionEntity?,
        type: TransactionType,
        amount: Double,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long,
        subcategoryName: String?,
        feeAmount: Double,
        note: String,
        description: String,
        tags: String,
        photoUri: String?,
        repeatType: String,
        installmentMonths: Int,
        isBookmarked: Boolean,
        timestamp: Long,
        splitSpec: ExpenseSplitSpec?
    ) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    onDuplicate: (TransactionWithDetails) -> Unit,
    onDismiss: () -> Unit,
    isSmsReview: Boolean = false,
    smsMerchant: String? = null,
    smsCategoryPreselected: Boolean = true,
    smsSuffixToLink: String? = null,
    smsIsCard: Boolean = false,
    onLinkSuffixToAccount: ((accountId: Long, suffix: String) -> Unit)? = null,
    onIgnore: (() -> Unit)? = null,
    onIgnoreOnce: (() -> Unit)? = null,
    onIgnoreAccountSuffix: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val colors = LocalMoneyColors.current

    val isEditExisting = existing != null && existing.transaction.id != 0L && !isSmsReview

    var txType by remember { mutableStateOf(existing?.transaction?.type ?: initialType) }
    var timestampMs by remember {
        mutableLongStateOf(existing?.transaction?.timestamp ?: initialTimestamp ?: System.currentTimeMillis())
    }
    var amountExpr by remember {
        mutableStateOf(
            existing?.transaction?.amount?.let { formatEditableDecimal(it) } ?: ""
        )
    }
    var feeExpr by remember {
        mutableStateOf(
            existing?.transaction?.feeAmount?.takeIf { it > 0.0 }?.let { formatEditableDecimal(it) } ?: ""
        )
    }
    var selectedCategoryId by remember {
        mutableStateOf(
            if (isSmsReview && !smsCategoryPreselected) null
            else existing?.transaction?.categoryId
        )
    }
    var selectedSubcategory by remember {
        mutableStateOf(existing?.transaction?.subcategoryName)
    }
    var selectedAccountId by remember {
        mutableStateOf(
            existing?.transaction?.accountId
                ?: initialAccountId
                ?: accounts.firstOrNull { it.isDefault }?.id
                ?: accounts.firstOrNull()?.id
        )
    }
    var selectedToAccountId by remember {
        mutableStateOf(
            existing?.transaction?.toAccountId
                ?: initialToAccountId
                ?: accounts.firstOrNull { !it.isHidden && it.id != selectedAccountId }?.id
        )
    }
    var note by remember { mutableStateOf(existing?.transaction?.note ?: "") }
    var description by remember { mutableStateOf(existing?.transaction?.description ?: "") }
    var selectedTags by remember {
        mutableStateOf(
            existing?.transaction?.tags
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet()
        )
    }
    var photoUri by remember { mutableStateOf(existing?.transaction?.photoUri) }
    var repeatType by remember { mutableStateOf(existing?.transaction?.repeatType ?: "NONE") }
    var installmentMonths by remember { mutableIntStateOf(existing?.transaction?.installmentMonths ?: 1) }
    var isBookmarked by remember { mutableStateOf(existing?.transaction?.isBookmarked ?: false) }

    // Docked panel focus state: SMS reviews start on Category; new entries start on Amount keypad!
    var activeField by remember {
        mutableStateOf(
            when {
                isSmsReview && selectedCategoryId == null -> EntryFieldFocus.CATEGORY
                isSmsReview -> EntryFieldFocus.NONE
                isEditExisting -> EntryFieldFocus.NONE
                else -> EntryFieldFocus.AMOUNT
            }
        )
    }
    var linkSuffixChecked by remember { mutableStateOf(true) }
    var isCalculatorMode by remember { mutableStateOf(false) }
    var activeParentForSubId by remember { mutableStateOf<Long?>(null) }
    val activeParentForSub = remember(categories, activeParentForSubId) {
        activeParentForSubId?.let { pid -> categories.firstOrNull { it.id == pid } }
    }

    // Expense Split state: personal share in main category + remaining spent on Friends / Family / Others
    var splitEnabled by remember { mutableStateOf(false) }
    var splitPeopleCount by remember { mutableIntStateOf(2) }
    var splitAutoSync by remember { mutableStateOf(true) }
    var splitMyAmountExpr by remember { mutableStateOf("") }
    var splitOthersCategoryId by remember { mutableStateOf<Long?>(null) }
    var splitOthersSubcategory by remember { mutableStateOf<String?>(null) }
    var splitOthersNote by remember { mutableStateOf("") }
    var showOthersCategoryPicker by remember { mutableStateOf(false) }

    var showRepeatDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showCategoryManagerDialog by remember { mutableStateOf(false) }
    var showSmsIgnoreDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            photoUri = uri.toString()
        }
    }

    val typeAccent = when (txType) {
        TransactionType.INCOME -> colors.incomeColor
        TransactionType.EXPENSE -> colors.expenseColor
        TransactionType.TRANSFER -> colors.textPrimary
    }

    val typeButtonBg = when (txType) {
        TransactionType.INCOME -> colors.incomeColor
        TransactionType.EXPENSE -> colors.expenseColor
        TransactionType.TRANSFER -> if (colors.isDark) Color(0xFF454C63) else TextReversal
    }

    val titleText = when (txType) {
        TransactionType.INCOME -> "Income"
        TransactionType.EXPENSE -> "Expense"
        TransactionType.TRANSFER -> "Transfer"
    }

    val dateTimeText = remember(timestampMs) {
        SimpleDateFormat("EEE, dd/MM/yy  h:mm a", Locale.ENGLISH).format(Date(timestampMs))
    }

    val mainCategories = remember(categories, txType) {
        val filterType = if (txType == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
        categories.filter { it.type == filterType && it.parentId == null }
    }

    val currentCategory = categories.firstOrNull { it.id == selectedCategoryId }
    val currentAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val currentToAccount = accounts.firstOrNull { it.id == selectedToAccountId }

    val expenseCategories = remember(categories) {
        categories.filter { it.type == TransactionType.EXPENSE && it.parentId == null }
    }

    LaunchedEffect(splitEnabled, splitPeopleCount, amountExpr, splitAutoSync, txType) {
        if (splitEnabled && txType == TransactionType.EXPENSE && splitAutoSync) {
            val total = evaluateMathExpression(amountExpr) ?: 0.0
            if (total > 0.0) {
                val (mine, _) = MainViewModel.computeEqualSplit(total, splitPeopleCount)
                splitMyAmountExpr = formatCalcResult(mine)
            } else {
                splitMyAmountExpr = ""
            }
        }
    }

    LaunchedEffect(mainCategories, selectedCategoryId, txType) {
        if (txType != TransactionType.TRANSFER && selectedCategoryId != null && mainCategories.isNotEmpty()) {
            if (mainCategories.none { it.id == selectedCategoryId }) {
                selectedCategoryId = null
                selectedSubcategory = null
            }
        }
    }

    LaunchedEffect(splitEnabled, expenseCategories, selectedCategoryId, splitOthersCategoryId) {
        if (splitEnabled && expenseCategories.isNotEmpty()) {
            val currentInvalid = splitOthersCategoryId == null || expenseCategories.none { it.id == splitOthersCategoryId }
            if (currentInvalid) {
                val preferred = expenseCategories.firstOrNull { cat ->
                    val lower = cat.name.lowercase()
                    cat.id != selectedCategoryId && (
                        "friend" in lower || "family" in lower || "given" in lower || "gift" in lower || "social" in lower
                    )
                } ?: expenseCategories.firstOrNull { it.id != selectedCategoryId }
                    ?: expenseCategories.first()
                splitOthersCategoryId = preferred.id
                splitOthersSubcategory = null
            }
        }
    }

    fun triggerSave(keepAdding: Boolean) {
        val evaluatedAmount = evaluateMathExpression(amountExpr)
        if (amountExpr.isNotBlank() && evaluatedAmount == null) {
            errorMessage = "Invalid amount expression. Please check your syntax."
            activeField = EntryFieldFocus.AMOUNT
            return
        }
        val parsedAmount = evaluatedAmount ?: 0.0
        val evaluatedFee = if (txType == TransactionType.TRANSFER && feeExpr.isNotBlank()) {
            val feeVal = evaluateMathExpression(feeExpr)
            if (feeVal == null) {
                errorMessage = "Invalid fee expression. Please check your syntax."
                activeField = EntryFieldFocus.FEE
                return
            }
            feeVal
        } else 0.0
        val parsedFee = evaluatedFee
        if (parsedAmount <= 0.0) {
            errorMessage = "Please enter an amount greater than 0."
            activeField = EntryFieldFocus.AMOUNT
            return
        }
        val accId = selectedAccountId ?: accounts.firstOrNull()?.id
        if (accId == null) {
            errorMessage = "Please create an account first."
            return
        }
        val catId = if (txType == TransactionType.TRANSFER) {
            categories.firstOrNull { it.name.equals("Other", true) }?.id ?: categories.firstOrNull()?.id ?: 1L
        } else {
            val validSelected = selectedCategoryId?.takeIf { id -> mainCategories.any { it.id == id } }
            if (validSelected == null && (isSmsReview || !smsCategoryPreselected)) {
                errorMessage = "Please select a category before saving."
                activeField = EntryFieldFocus.CATEGORY
                return
            }
            validSelected ?: mainCategories.firstOrNull()?.id ?: categories.firstOrNull()?.id ?: 1L
        }
        val toId = if (txType == TransactionType.TRANSFER) {
            selectedToAccountId ?: accounts.firstOrNull { !it.isHidden && it.id != accId }?.id ?: accId
        } else null

        if (txType == TransactionType.TRANSFER && accId == toId) {
            errorMessage = "Please choose two different accounts for Transfer."
            return
        }

        val resolvedSplit: ExpenseSplitSpec? = if (splitEnabled && txType == TransactionType.EXPENSE) {
            val myAmt = splitMyAmountExpr.replace(",", "").toDoubleOrNull() ?: 0.0
            val othersAmt = Math.round((parsedAmount - myAmt) * 100.0) / 100.0
            if (myAmt <= 0.0 || othersAmt <= 0.0) {
                errorMessage = "Split amounts must each be greater than 0 and sum to ${AmountFormatter.formatMoney(parsedAmount, settings)}."
                return
            }
            val validOthersCat = splitOthersCategoryId?.takeIf { id -> expenseCategories.any { it.id == id } }
            val othersCat = validOthersCat ?: expenseCategories.firstOrNull { it.id != catId }?.id ?: catId
            ExpenseSplitSpec(
                myAmount = myAmt,
                othersAmount = othersAmt,
                othersCategoryId = othersCat,
                othersSubcategoryName = splitOthersSubcategory,
                othersNote = splitOthersNote
            )
        } else null

        if (isSmsReview && !smsSuffixToLink.isNullOrBlank() && linkSuffixChecked) {
            onLinkSuffixToAccount?.invoke(accId, smsSuffixToLink)
        }

        onSave(
            existing?.transaction?.takeIf { it.id != 0L },
            txType,
            parsedAmount,
            accId,
            toId,
            catId,
            selectedSubcategory,
            parsedFee,
            note,
            description,
            selectedTags.joinToString(", "),
            photoUri,
            repeatType,
            installmentMonths,
            isBookmarked,
            timestampMs,
            resolvedSplit
        )

        if (keepAdding) {
            errorMessage = null
            amountExpr = ""
            feeExpr = ""
            note = ""
            description = ""
            selectedTags = emptySet()
            photoUri = null
            isBookmarked = false
            repeatType = "NONE"
            installmentMonths = 1
            splitEnabled = false
            splitPeopleCount = 2
            splitAutoSync = true
            splitMyAmountExpr = ""
            splitOthersCategoryId = null
            splitOthersSubcategory = null
            splitOthersNote = ""
            activeField = EntryFieldFocus.AMOUNT
        } else {
            onDismiss()
        }
    }

    Surface(
        color = colors.canvasBg,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // 44dp White Top Bar matching APKM
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerBg)
                    .statusBarsPadding()
                    .height(44.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Text(
                    text = titleText,
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                if (onIgnore != null || onIgnoreOnce != null) {
                    TextButton(onClick = { showSmsIgnoreDialog = true }) {
                        Text("Ignore", color = colors.expenseColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (isEditExisting && existing != null) {
                    IconButton(onClick = { onDuplicate(existing) }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = colors.textMedium, modifier = Modifier.size(19.dp))
                    }
                    IconButton(
                        onClick = {
                            onDelete(existing.transaction)
                            onDismiss()
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = colors.expenseColor, modifier = Modifier.size(20.dp))
                    }
                }
                val bookmarkScale = remember { Animatable(1f) }
                var bookmarkFirstRender by remember { mutableStateOf(true) }
                LaunchedEffect(isBookmarked) {
                    if (bookmarkFirstRender) {
                        bookmarkFirstRender = false
                    } else {
                        bookmarkScale.animateTo(1.25f, MoneyMotion.SnapFloat)
                        bookmarkScale.animateTo(1.0f, MoneyMotion.SnapFloat)
                    }
                }
                IconButton(onClick = { isBookmarked = !isBookmarked }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Bookmark",
                        tint = if (isBookmarked) colors.accent else colors.textMedium,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = bookmarkScale.value
                                scaleY = bookmarkScale.value
                            }
                    )
                }
            }

            // Scrollable Form Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (isSmsReview && !smsMerchant.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.accent.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "SMS Detected: $smsMerchant",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (note.isBlank()) {
                                Text(
                                    text = "Use as Note",
                                    fontSize = 12.sp,
                                    color = colors.accent,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { note = smsMerchant }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (!smsSuffixToLink.isNullOrBlank() && currentAccount != null && currentAccount.accountNumberSuffix.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { linkSuffixChecked = !linkSuffixChecked }
                            ) {
                                Text(
                                    text = "${if (linkSuffixChecked) "☑" else "☐"} Link XX$smsSuffixToLink to ${currentAccount.name}",
                                    fontSize = 12.sp,
                                    color = colors.textMedium
                                )
                            }
                        }
                    }
                }
                // 3 Type Toggles: Income | Expense | Transfer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TransactionType.INCOME to "Income",
                        TransactionType.EXPENSE to "Expense",
                        TransactionType.TRANSFER to "Transfer"
                    ).forEach { (typeOption, label) ->
                        val active = txType == typeOption
                        val activeOutline = when (typeOption) {
                            TransactionType.INCOME -> colors.incomeColor
                            TransactionType.EXPENSE -> colors.expenseColor
                            TransactionType.TRANSFER -> colors.textPrimary
                        }
                        val animatedBorderColor by animateColorAsState(
                            targetValue = if (active) activeOutline else colors.borderMain,
                            animationSpec = MoneyMotion.TweenColor220,
                            label = "EntryTypeBorder"
                        )
                        val animatedLabelColor by animateColorAsState(
                            targetValue = if (active) activeOutline else colors.textMedium,
                            animationSpec = MoneyMotion.TweenColor220,
                            label = "EntryTypeLabel"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(33.dp)
                                .pressBounce(0.96f)
                                .clip(RoundedCornerShape(4.dp))
                                .border(
                                    width = if (active) 1.3.dp else 0.8.dp,
                                    color = animatedBorderColor,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .background(colors.surfaceBg)
                                .clickable {
                                    txType = typeOption
                                    if (typeOption != TransactionType.EXPENSE) {
                                        splitEnabled = false
                                        installmentMonths = 1
                                    }
                                    if (typeOption != TransactionType.TRANSFER) {
                                        val validCats = categories.filter { it.type == typeOption && it.parentId == null }
                                        if (validCats.none { it.id == selectedCategoryId }) {
                                            selectedCategoryId = null
                                            selectedSubcategory = null
                                        }
                                    } else if (activeField == EntryFieldFocus.CATEGORY) {
                                        activeField = EntryFieldFocus.AMOUNT
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                color = animatedLabelColor,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                            )
                        }
                    }
                }

                // Upper Form Fields Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBg)
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                ) {
                    // 1. Date + Rep/Inst.
                    EntryFormRow(
                        label = "Date",
                        isFocused = false,
                        accentColor = typeAccent,
                        onClick = {
                            focusManager.clearFocus()
                            activeField = EntryFieldFocus.NONE
                            val c = Calendar.getInstance().apply { timeInMillis = timestampMs }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val updated = Calendar.getInstance().apply {
                                        timeInMillis = timestampMs
                                        set(Calendar.DAY_OF_MONTH, 1)
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                    }
                                    TimePickerDialog(
                                        context,
                                        { _, hr, min ->
                                            updated.set(Calendar.HOUR_OF_DAY, hr)
                                            updated.set(Calendar.MINUTE, min)
                                            timestampMs = updated.timeInMillis
                                        },
                                        updated.get(Calendar.HOUR_OF_DAY),
                                        updated.get(Calendar.MINUTE),
                                        false
                                    ).show()
                                },
                                c.get(Calendar.YEAR),
                                c.get(Calendar.MONTH),
                                c.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        trailingContent = {
                            Row(
                                modifier = Modifier
                                    .clickable { showRepeatDialog = true }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Repeat,
                                    contentDescription = "Repeat",
                                    tint = if (repeatType != "NONE" || installmentMonths > 1) colors.accent else colors.textLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (installmentMonths > 1) "${installmentMonths}mo" else "Rep/Inst.",
                                    fontSize = 11.sp,
                                    color = if (repeatType != "NONE" || installmentMonths > 1) colors.accent else colors.textLight
                                )
                            }
                        }
                    ) {
                        Text(
                            text = dateTimeText,
                            fontSize = 14.sp,
                            color = colors.textPrimary
                        )
                    }

                    // 2. Amount
                    val formattedExpr = remember(amountExpr, settings.currencyIso) {
                        AmountFormatter.formatExpressionWithCommas(amountExpr, settings.currencyIso)
                    }
                    val displayAmt = if (amountExpr.isEmpty()) "" else {
                        if (settings.currencyPositionLeft || settings.currencySymbol.isBlank()) {
                            listOf(settings.currencySymbol, formattedExpr).filter { it.isNotBlank() }.joinToString(" ")
                        } else {
                            "$formattedExpr ${settings.currencySymbol}"
                        }
                    }
                    EntryFormRow(
                        label = "Amount",
                        isFocused = activeField == EntryFieldFocus.AMOUNT,
                        accentColor = typeAccent,
                        onClick = {
                            focusManager.clearFocus()
                            activeField = EntryFieldFocus.AMOUNT
                        },
                        trailingContent = if (txType == TransactionType.EXPENSE) {
                            {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (splitEnabled) typeAccent.copy(alpha = 0.12f) else Color.Transparent)
                                        .clickable {
                                            focusManager.clearFocus()
                                            splitEnabled = !splitEnabled
                                            if (splitEnabled) {
                                                activeField = EntryFieldFocus.NONE
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.CallSplit,
                                        contentDescription = "Split Expense",
                                        tint = if (splitEnabled) typeAccent else colors.textLight,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = if (splitEnabled) "Split ($splitPeopleCount)" else "Split",
                                        fontSize = 11.sp,
                                        fontWeight = if (splitEnabled) FontWeight.Medium else FontWeight.Normal,
                                        color = if (splitEnabled) typeAccent else colors.textLight
                                    )
                                }
                            }
                        } else null
                    ) {
                        Text(
                            text = displayAmt.ifBlank { "${settings.currencySymbol} 0.00" },
                            fontSize = 15.sp,
                            color = if (amountExpr.isEmpty()) colors.textLight else colors.textPrimary,
                            fontWeight = if (amountExpr.isEmpty()) FontWeight.Normal else FontWeight.Medium
                        )
                    }

                    if (txType == TransactionType.TRANSFER) {
                        var swapRotTarget by remember { mutableFloatStateOf(0f) }
                        val swapRotation by animateFloatAsState(
                            targetValue = swapRotTarget,
                            animationSpec = MoneyMotion.SnapFloat,
                            label = "TransferSwapRotation"
                        )
                        // From Account + Swap + To Account + Fees
                        EntryFormRow(
                            label = "From",
                            isFocused = activeField == EntryFieldFocus.FROM_ACCOUNT,
                            accentColor = typeAccent,
                            onClick = {
                                focusManager.clearFocus()
                                activeField = EntryFieldFocus.FROM_ACCOUNT
                            },
                            trailingContent = {
                                IconButton(
                                    onClick = {
                                        swapRotTarget += 180f
                                        val tmp = selectedAccountId
                                        selectedAccountId = selectedToAccountId
                                        selectedToAccountId = tmp
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.SwapVert,
                                        contentDescription = "Swap",
                                        tint = colors.textMedium,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .graphicsLayer { rotationZ = swapRotation }
                                    )
                                }
                            }
                        ) {
                            Text(
                                text = currentAccount?.name ?: "Select account",
                                fontSize = 14.sp,
                                color = if (currentAccount == null) colors.textLight else colors.textPrimary
                            )
                        }

                        EntryFormRow(
                            label = "To",
                            isFocused = activeField == EntryFieldFocus.TO_ACCOUNT,
                            accentColor = typeAccent,
                            onClick = {
                                focusManager.clearFocus()
                                activeField = EntryFieldFocus.TO_ACCOUNT
                            }
                        ) {
                            Text(
                                text = currentToAccount?.name ?: "Select account",
                                fontSize = 14.sp,
                                color = if (currentToAccount == null) colors.textLight else colors.textPrimary
                            )
                        }

                        EntryFormRow(
                            label = "Fees",
                            isFocused = activeField == EntryFieldFocus.FEE,
                            accentColor = typeAccent,
                            onClick = {
                                focusManager.clearFocus()
                                activeField = EntryFieldFocus.FEE
                            }
                        ) {
                            val formattedFee = remember(feeExpr, settings.currencyIso) {
                                AmountFormatter.formatExpressionWithCommas(feeExpr, settings.currencyIso)
                            }
                            Text(
                                text = if (feeExpr.isEmpty()) "${settings.currencySymbol} 0.00 (Optional)" else "${settings.currencySymbol} $formattedFee",
                                fontSize = 14.sp,
                                color = if (feeExpr.isEmpty()) colors.textLight else colors.textPrimary
                            )
                        }
                    } else {
                        // 3. Category
                        val catText = if (currentCategory != null) {
                            val base = listOf(currentCategory.icon, currentCategory.name).filter { it.isNotBlank() }.joinToString(" ")
                            if (!selectedSubcategory.isNullOrBlank()) "$base / $selectedSubcategory" else base
                        } else ""
                        EntryFormRow(
                            label = "Category",
                            isFocused = activeField == EntryFieldFocus.CATEGORY,
                            accentColor = typeAccent,
                            onClick = {
                                focusManager.clearFocus()
                                activeParentForSubId = null
                                activeField = EntryFieldFocus.CATEGORY
                            }
                        ) {
                            Text(
                                text = catText,
                                fontSize = 14.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // 4. Account
                        EntryFormRow(
                            label = "Account",
                            isFocused = activeField == EntryFieldFocus.ACCOUNT,
                            accentColor = typeAccent,
                            onClick = {
                                focusManager.clearFocus()
                                activeField = EntryFieldFocus.ACCOUNT
                            }
                        ) {
                            Text(
                                text = currentAccount?.name ?: "",
                                fontSize = 14.sp,
                                color = colors.textPrimary
                            )
                        }
                    }

                    // 5. Note with non-intrusive floating autocomplete dropdown
                    val noteSuggestions = remember(note, recentNotes) {
                        val trimmed = note.trim()
                        if (trimmed.isEmpty()) emptyList()
                        else recentNotes
                            .filter { it.contains(trimmed, ignoreCase = true) && !it.equals(trimmed, ignoreCase = false) }
                            .take(6)
                    }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        EntryFormRow(
                            label = "Note",
                            isFocused = activeField == EntryFieldFocus.NOTE,
                            accentColor = typeAccent,
                            onClick = { activeField = EntryFieldFocus.NOTE }
                        ) {
                            BasicTextField(
                                value = note,
                                onValueChange = {
                                    note = it
                                    activeField = EntryFieldFocus.NOTE
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = colors.textPrimary),
                                cursorBrush = SolidColor(typeAccent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        DropdownMenu(
                            expanded = activeField == EntryFieldFocus.NOTE && noteSuggestions.isNotEmpty(),
                            onDismissRequest = {
                                if (activeField == EntryFieldFocus.NOTE) activeField = EntryFieldFocus.NONE
                            },
                            properties = PopupProperties(focusable = false),
                            modifier = Modifier
                                .width(230.dp)
                                .background(colors.surfaceBg)
                        ) {
                            noteSuggestions.forEachIndexed { idx, suggestion ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = suggestion,
                                            fontSize = 13.5.sp,
                                            color = colors.expenseColor.takeIf { idx == 0 } ?: colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        note = suggestion
                                        activeField = EntryFieldFocus.NONE
                                        focusManager.clearFocus()
                                    }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = splitEnabled && txType == TransactionType.EXPENSE) {
                    val parsedTotal = evaluateMathExpression(amountExpr) ?: 0.0
                    val myAmt = splitMyAmountExpr.toDoubleOrNull() ?: 0.0
                    val othersAmt = (parsedTotal - myAmt).coerceAtLeast(0.0)
                    val othersCategory = categories.firstOrNull { it.id == splitOthersCategoryId }
                        ?: expenseCategories.firstOrNull { it.id != selectedCategoryId }
                        ?: expenseCategories.firstOrNull()

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ExpenseSplitCard(
                            totalAmount = parsedTotal,
                            peopleCount = splitPeopleCount,
                            myAmountExpr = splitMyAmountExpr,
                            othersAmount = othersAmt,
                            myCategoryLabel = currentCategory?.name ?: "My Category",
                            othersCategory = othersCategory,
                            othersSubcategory = splitOthersSubcategory,
                            othersNote = splitOthersNote,
                            settings = settings,
                            accentColor = typeAccent,
                            hasRepeatOrInstallment = (repeatType != "NONE" || installmentMonths > 1),
                            onSelectPeopleCount = { n ->
                                splitPeopleCount = n.coerceIn(2, 50)
                                splitAutoSync = true
                            },
                            onMyAmountChange = { next ->
                                val clean = next.filter { it.isDigit() || it == '.' }
                                if (clean.count { it == '.' } <= 1) {
                                    splitAutoSync = false
                                    splitMyAmountExpr = clean
                                }
                            },
                            onOpenOthersCategory = { showOthersCategoryPicker = true },
                            onOthersNoteChange = { splitOthersNote = it },
                            onDisableSplit = { splitEnabled = false }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Lower Form Card: + Tag, Description + Camera, Save + Continue
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBg)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.canvasBg)
                                .border(0.6.dp, colors.borderSub, RoundedCornerShape(16.dp))
                                .clickable { showTagDialog = true }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.textMedium, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(text = "Tag", fontSize = 12.sp, color = colors.textMedium)
                        }
                        selectedTags.forEach { tag ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(typeAccent.copy(alpha = 0.1f))
                                    .clickable { selectedTags = selectedTags - tag }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "#$tag", fontSize = 12.sp, color = typeAccent)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(Icons.Outlined.Close, contentDescription = null, tint = typeAccent, modifier = Modifier.size(12.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (description.isEmpty()) {
                                Text(text = "Description", fontSize = 14.sp, color = colors.textLight)
                            }
                            BasicTextField(
                                value = description,
                                onValueChange = { description = it },
                                textStyle = TextStyle(fontSize = 14.sp, color = colors.textPrimary),
                                cursorBrush = SolidColor(typeAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { state ->
                                        if (state.isFocused && activeField == EntryFieldFocus.NOTE) {
                                            activeField = EntryFieldFocus.NONE
                                        }
                                    }
                            )
                        }
                        IconButton(onClick = { imagePickerLauncher.launch(arrayOf("image/*")) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Attach Photo",
                                tint = if (photoUri != null) typeAccent else colors.textLight,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub, modifier = Modifier.padding(top = 6.dp))

                    if (photoUri != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Photo attached",
                                fontSize = 12.sp,
                                color = colors.incomeColor,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Remove",
                                fontSize = 12.sp,
                                color = colors.expenseColor,
                                modifier = Modifier.clickable { photoUri = null }
                            )
                        }
                    }

                    errorMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = msg, fontSize = 12.sp, color = colors.expenseColor)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .pressBounce(0.96f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(typeButtonBg)
                                .clickable { triggerSave(keepAdding = false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Save",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (!isEditExisting && !isSmsReview) {
                            Box(
                                modifier = Modifier
                                    .width(106.dp)
                                    .height(44.dp)
                                    .pressBounce(0.96f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(0.8.dp, colors.borderMain, RoundedCornerShape(6.dp))
                                    .background(colors.surfaceBg)
                                    .clickable { triggerSave(keepAdding = true) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Continue",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // Docked Bottom Picker Panels (matching APKM black-header panels)
            val isPanelOpen = activeField != EntryFieldFocus.NONE && activeField != EntryFieldFocus.NOTE
            val snapField = rememberActiveSnapshot(isPanelOpen, activeField)
            AnimatedVisibility(
                visible = isPanelOpen,
                enter = slideInVertically(MoneyMotion.GlideInt) { it / 3 } + fadeIn(MoneyMotion.Tween140),
                exit = slideOutVertically(MoneyMotion.GlideInt) { it / 4 } + fadeOut(tween(100))
            ) {
                AnimatedContent(
                    targetState = snapField,
                    transitionSpec = {
                        fadeIn(MoneyMotion.Tween180).togetherWith(fadeOut(tween(110)))
                    },
                    modifier = Modifier.animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing)),
                    label = "DockedPanelMode"
                ) { panelField ->
                    when (panelField) {
                        EntryFieldFocus.AMOUNT, EntryFieldFocus.FEE -> {
                            val isFee = panelField == EntryFieldFocus.FEE
                            DockedAmountKeypad(
                                headerLabel = if (isFee) "Fees" else "Amount",
                                accentColor = typeButtonBg,
                                isCalculatorMode = isCalculatorMode,
                                onToggleCalculator = { isCalculatorMode = !isCalculatorMode },
                                onOpenCurrency = { showCurrencyDialog = true },
                                onClose = {
                                    val evaluated = evaluateMathExpression(if (isFee) feeExpr else amountExpr)
                                    if (evaluated != null) {
                                        val fmt = formatCalcResult(evaluated)
                                        if (isFee) feeExpr = fmt else amountExpr = fmt
                                    }
                                    activeField = EntryFieldFocus.NONE
                                },
                                onKeyPress = { key ->
                                    val current = if (isFee) feeExpr else amountExpr
                                    val next = when (key) {
                                        "BACK" -> if (current.isNotEmpty()) current.dropLast(1) else ""
                                        "CLEAR" -> ""
                                        "DONE" -> {
                                            val evaluated = evaluateMathExpression(current)
                                            val clean = if (evaluated != null) formatCalcResult(evaluated) else current
                                            if (isFee) feeExpr = clean else amountExpr = clean
                                            // Smooth APKM auto-advance on new entry!
                                            if (!isFee && selectedCategoryId == null && txType != TransactionType.TRANSFER) {
                                                activeField = EntryFieldFocus.CATEGORY
                                            } else {
                                                activeField = EntryFieldFocus.NONE
                                            }
                                            return@DockedAmountKeypad
                                        }
                                        "=" -> {
                                            val evaluated = evaluateMathExpression(current)
                                            if (evaluated != null) formatCalcResult(evaluated) else current
                                        }
                                        else -> current + key
                                    }
                                    if (isFee) feeExpr = next else amountExpr = next
                                }
                            )
                        }

                        EntryFieldFocus.CATEGORY -> {
                            DockedCategoryGrid(
                                categories = mainCategories,
                                allCategories = categories,
                                selectedCategoryId = selectedCategoryId,
                                selectedSubcategory = selectedSubcategory,
                                subcategoriesEnabled = settings.subcategoriesEnabled,
                                activeParentForSub = activeParentForSub,
                                onSelectMainCategory = { cat ->
                                    val subs = if (settings.subcategoriesEnabled) {
                                        categories.filter { it.parentId == cat.id }
                                    } else emptyList()
                                    selectedCategoryId = cat.id
                                    if (subs.isNotEmpty()) {
                                        activeParentForSubId = cat.id
                                        selectedSubcategory = null
                                    } else {
                                        selectedSubcategory = null
                                        activeParentForSubId = null
                                        activeField = if (!isEditExisting) EntryFieldFocus.ACCOUNT else EntryFieldFocus.NONE
                                    }
                                },
                                onSelectSubcategory = { subName ->
                                    selectedSubcategory = subName
                                    activeParentForSubId = null
                                    activeField = if (!isEditExisting) EntryFieldFocus.ACCOUNT else EntryFieldFocus.NONE
                                },
                                onBackFromSub = { activeParentForSubId = null },
                                onQuickAddClick = { showCategoryManagerDialog = true },
                                onClose = { activeField = EntryFieldFocus.NONE }
                            )
                        }

                        EntryFieldFocus.ACCOUNT, EntryFieldFocus.FROM_ACCOUNT, EntryFieldFocus.TO_ACCOUNT -> {
                            val isTo = panelField == EntryFieldFocus.TO_ACCOUNT
                            val panelTitle = when (panelField) {
                                EntryFieldFocus.FROM_ACCOUNT -> "From"
                                EntryFieldFocus.TO_ACCOUNT -> "To"
                                else -> "Accounts"
                            }
                            DockedAccountGrid(
                                title = panelTitle,
                                accounts = accounts.filter { !it.isHidden },
                                selectedId = if (isTo) selectedToAccountId else selectedAccountId,
                                onSelectAccount = { acc ->
                                    if (isTo) {
                                        selectedToAccountId = acc.id
                                        if (selectedAccountId == acc.id) {
                                            selectedAccountId = accounts.firstOrNull { !it.isHidden && it.id != acc.id }?.id
                                        }
                                    } else {
                                        selectedAccountId = acc.id
                                        if (txType == TransactionType.TRANSFER && selectedToAccountId == acc.id) {
                                            selectedToAccountId = accounts.firstOrNull { !it.isHidden && it.id != acc.id }?.id
                                        }
                                    }
                                    activeField = EntryFieldFocus.NONE
                                },
                                onClose = { activeField = EntryFieldFocus.NONE }
                            )
                        }

                        EntryFieldFocus.NONE, EntryFieldFocus.NOTE -> Unit
                    }
                }
            }
        }
    }

    if (showRepeatDialog) {
        RepeatInstallmentDialog(
            txType = txType,
            currentRepeat = repeatType,
            currentInstallments = installmentMonths,
            onDismiss = { showRepeatDialog = false },
            onApply = { rep, inst ->
                repeatType = rep
                installmentMonths = inst
                showRepeatDialog = false
            }
        )
    }

    if (showTagDialog) {
        TagPickerDialog(
            existingTags = tags,
            selectedTags = selectedTags,
            onToggleTag = { name ->
                selectedTags = if (name in selectedTags) selectedTags - name else selectedTags + name
            },
            onCreateTag = { name ->
                onAddTag(name)
                selectedTags = selectedTags + name.trim()
            },
            onDismiss = { showTagDialog = false }
        )
    }

    if (showCurrencyDialog) {
        QuickCurrencyDialog(
            currentIso = settings.currencyIso,
            onSelect = { opt ->
                onSelectCurrency(opt)
                showCurrencyDialog = false
            },
            onDismiss = { showCurrencyDialog = false }
        )
    }

    if (showCategoryManagerDialog) {
        InEntryCategoryManagerDialog(
            categories = categories,
            initialType = if (txType == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE,
            scopedParentCategory = activeParentForSub,
            onAddCategory = onAddCategory,
            onUpdateCategory = onUpdateCategory,
            onReorderCategories = onReorderCategories,
            onDeleteCategory = onDeleteCategory,
            onDismiss = { showCategoryManagerDialog = false }
        )
    }

    if (showOthersCategoryPicker) {
        OthersCategoryPickerDialog(
            expenseCategories = expenseCategories,
            allCategories = categories,
            selectedCategoryId = splitOthersCategoryId,
            selectedSubcategory = splitOthersSubcategory,
            onSelect = { catId, subName ->
                splitOthersCategoryId = catId
                splitOthersSubcategory = subName
                showOthersCategoryPicker = false
            },
            onManageCategories = {
                showOthersCategoryPicker = false
                activeParentForSubId = null
                showCategoryManagerDialog = true
            },
            onDismiss = { showOthersCategoryPicker = false }
        )
    }

    if (showSmsIgnoreDialog) {
        SmsIgnoreOptionsDialog(
            merchantLabel = smsMerchant.orEmpty(),
            accountSuffix = smsSuffixToLink,
            isCard = smsIsCard,
            onDismiss = { showSmsIgnoreDialog = false },
            onIgnoreOnce = {
                showSmsIgnoreDialog = false
                (onIgnoreOnce ?: onIgnore)?.invoke()
            },
            onIgnoreMerchantAlways = {
                showSmsIgnoreDialog = false
                onIgnore?.invoke()
            },
            onIgnoreAccountAlways = onIgnoreAccountSuffix?.let { cb ->
                { suffix ->
                    showSmsIgnoreDialog = false
                    cb(suffix)
                }
            }
        )
    }
}

@Composable
private fun EntryFormRow(
    label: String,
    isFocused: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    trailingContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = LocalMoneyColors.current
    val lineColor by animateColorAsState(
        targetValue = if (isFocused) accentColor else colors.borderSub,
        animationSpec = MoneyMotion.TweenColor220,
        label = "EntryLineColor"
    )
    val lineHeight by animateDpAsState(
        targetValue = if (isFocused) 1.5.dp else 0.5.dp,
        animationSpec = MoneyMotion.SnapDp,
        label = "EntryLineHeight"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(45.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = colors.textMedium,
            modifier = Modifier.width(66.dp)
        )
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    content()
                }
                if (trailingContent != null) trailingContent()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineHeight)
                    .background(lineColor)
            )
        }
    }
}

@Composable
private fun DockedAmountKeypad(
    headerLabel: String,
    accentColor: Color,
    isCalculatorMode: Boolean,
    onToggleCalculator: () -> Unit,
    onOpenCurrency: () -> Unit,
    onClose: () -> Unit,
    onKeyPress: (String) -> Unit
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(KeypadHeaderBlack)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = headerLabel,
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenCurrency, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Language, contentDescription = "Currency", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            if (isCalculatorMode) {
                IconButton(onClick = onToggleCalculator, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Calculate,
                        contentDescription = "Keypad",
                        tint = if (accentColor == TextReversal) Color.White else accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        Crossfade(
            targetState = isCalculatorMode,
            animationSpec = MoneyMotion.Tween220,
            label = "KeypadCalcSwitch"
        ) { calcMode ->
            if (!calcMode) {
                val rows = listOf(
                    listOf("1", "2", "3", "BACK"),
                    listOf("4", "5", "6", "-"),
                    listOf("7", "8", "9", "CALC"),
                    listOf("", "0", ".", "DONE")
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    rows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            rowKeys.forEachIndexed { idx, key ->
                                val isDone = key == "DONE"
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .pressBounce(0.94f, enabled = key.isNotEmpty())
                                        .background(
                                            when {
                                                isDone -> accentColor
                                                key.isEmpty() -> colors.canvasBg
                                                else -> colors.surfaceBg
                                            }
                                        )
                                        .border(0.3.dp, colors.borderSub)
                                        .clickable(enabled = key.isNotEmpty()) {
                                            if (key == "CALC") onToggleCalculator() else onKeyPress(key)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when (key) {
                                        "BACK" -> Icon(
                                            Icons.AutoMirrored.Outlined.Backspace,
                                            contentDescription = "Backspace",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        "CALC" -> Icon(
                                            Icons.Outlined.Calculate,
                                            contentDescription = "Calculator",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        "DONE" -> Text(
                                            text = "Done",
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        else -> Text(
                                            text = key,
                                            color = colors.textPrimary,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val calcRows = listOf(
                    listOf("CLEAR", "÷", "×", "BACK"),
                    listOf("7", "8", "9", "-"),
                    listOf("4", "5", "6", "+"),
                    listOf("1", "2", "3", "="),
                    listOf(".", "0", "PARENS", "DONE")
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    calcRows.forEach { rowKeys ->
                        Row(modifier = Modifier.fillMaxWidth().height(46.dp)) {
                            rowKeys.forEach { key ->
                                if (key == "PARENS") {
                                    Row(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        listOf("(", ")").forEach { paren ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .pressBounce(0.94f)
                                                    .background(colors.surfaceBg)
                                                    .border(0.3.dp, colors.borderSub)
                                                    .clickable { onKeyPress(paren) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(paren, color = colors.textPrimary, fontSize = 18.sp)
                                            }
                                        }
                                    }
                                } else {
                                    val isDone = key == "DONE"
                                    val isOp = key in listOf("÷", "×", "-", "+", "=", "CLEAR")
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .pressBounce(0.94f)
                                            .background(if (isDone) accentColor else if (isOp) colors.canvasBg else colors.surfaceBg)
                                            .border(0.3.dp, colors.borderSub)
                                            .clickable {
                                                val mapped = when (key) {
                                                    "÷" -> "/"
                                                    "×" -> "*"
                                                    else -> key
                                                }
                                                onKeyPress(mapped)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (key) {
                                            "BACK" -> Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Backspace", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                            "CLEAR" -> Text("AC", color = colors.expenseColor, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                            "DONE" -> Text("Done", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                            else -> Text(key, color = colors.textPrimary, fontSize = 18.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockedCategoryGrid(
    categories: List<CategoryEntity>,
    allCategories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    selectedSubcategory: String?,
    subcategoriesEnabled: Boolean,
    activeParentForSub: CategoryEntity?,
    onSelectMainCategory: (CategoryEntity) -> Unit,
    onSelectSubcategory: (String?) -> Unit,
    onBackFromSub: () -> Unit,
    onQuickAddClick: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .background(colors.surfaceBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(KeypadHeaderBlack)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeParentForSub != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = onBackFromSub)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = activeParentForSub?.name ?: "Category",
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onQuickAddClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Edit, contentDescription = "Add Category", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        AnimatedContent(
            targetState = activeParentForSub,
            contentKey = { it?.id },
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(MoneyMotion.GlideInt) { it / 2 } + fadeIn(MoneyMotion.Tween180))
                        .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeOut(MoneyMotion.Tween140))
                } else {
                    (slideInHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeIn(MoneyMotion.Tween180))
                        .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { it / 2 } + fadeOut(MoneyMotion.Tween140))
                }
            },
            label = "CategorySubDrill"
        ) { parentForSub ->
            if (parentForSub != null) {
                val subs = allCategories.filter { it.parentId == parentForSub.id }
                val chunked = (listOf<String?>(null) + subs.map { it.name }).chunked(3)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(chunked) { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                            for (i in 0 until 3) {
                                val sub = rowItems.getOrNull(i)
                                if (i < rowItems.size) {
                                    val label = sub ?: parentForSub.name
                                    val isSel = (sub == selectedSubcategory) && (selectedCategoryId == parentForSub.id)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .pressBounce(0.95f)
                                            .background(if (isSel) colors.accent.copy(alpha = 0.08f) else colors.surfaceBg)
                                            .border(0.3.dp, colors.borderSub)
                                            .clickable { onSelectSubcategory(sub) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 13.sp,
                                            color = if (isSel) colors.accent else colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).fillMaxHeight().border(0.3.dp, colors.borderSub))
                                }
                            }
                        }
                    }
                }
            } else {
                val rows = categories.chunked(3)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(rows) { rowCats ->
                        Row(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            for (i in 0 until 3) {
                                val cat = rowCats.getOrNull(i)
                                if (cat != null) {
                                    val isSel = cat.id == selectedCategoryId
                                    val hasSubs = subcategoriesEnabled && allCategories.any { it.parentId == cat.id }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .pressBounce(0.95f)
                                            .background(if (isSel) colors.accent.copy(alpha = 0.08f) else colors.surfaceBg)
                                            .border(0.3.dp, colors.borderSub)
                                            .clickable { onSelectMainCategory(cat) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = buildString {
                                                if (cat.icon.isNotBlank()) append("${cat.icon} ")
                                                append(cat.name)
                                                if (hasSubs) append(" ▸")
                                            },
                                            fontSize = 13.sp,
                                            color = if (isSel) colors.accent else colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).fillMaxHeight().border(0.3.dp, colors.borderSub))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockedAccountGrid(
    title: String,
    accounts: List<AccountEntity>,
    selectedId: Long?,
    onSelectAccount: (AccountEntity) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .background(colors.surfaceBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(KeypadHeaderBlack)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        val rows = accounts.chunked(3)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(rows) { rowAccs ->
                Row(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    for (i in 0 until 3) {
                        val acc = rowAccs.getOrNull(i)
                        if (acc != null) {
                            val isSel = acc.id == selectedId
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pressBounce(0.95f)
                                    .background(if (isSel) colors.accent.copy(alpha = 0.08f) else colors.surfaceBg)
                                    .border(0.3.dp, colors.borderSub)
                                    .clickable { onSelectAccount(acc) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = acc.name,
                                    fontSize = 14.sp,
                                    color = if (isSel) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f).fillMaxHeight().border(0.3.dp, colors.borderSub))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepeatInstallmentDialog(
    txType: TransactionType,
    currentRepeat: String,
    currentInstallments: Int,
    onDismiss: () -> Unit,
    onApply: (repeatType: String, installments: Int) -> Unit
) {
    val colors = LocalMoneyColors.current
    var rep by remember { mutableStateOf(currentRepeat) }
    var inst by remember { mutableIntStateOf(currentInstallments) }
    val repeatOptions = listOf("NONE" to "None", "DAILY" to "Everyday", "WEEKLY" to "Every Week", "MONTHLY" to "Every Month", "YEARLY" to "Every Year")

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(8.dp), color = colors.surfaceBg, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Repeat / Installment", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Text("Repeat", fontSize = 12.sp, color = colors.textMedium)
                Spacer(modifier = Modifier.height(6.dp))
                repeatOptions.forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { rep = key }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 14.sp, color = if (rep == key) colors.accent else colors.textPrimary, modifier = Modifier.weight(1f))
                        if (rep == key) Text("✓", color = colors.accent, fontWeight = FontWeight.Bold)
                    }
                }
                if (txType == TransactionType.EXPENSE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Installments (Months): $inst", fontSize = 12.sp, color = colors.textMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 3, 6, 12).forEach { m ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(0.8.dp, if (inst == m) colors.accent else colors.borderMain, RoundedCornerShape(4.dp))
                                    .clickable { inst = m },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (m == 1) "Full" else "${m}m", fontSize = 12.sp, color = if (inst == m) colors.accent else colors.textPrimary)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = { onApply(rep, inst) }) { Text("OK", color = colors.accent) }
                }
            }
        }
    }
}

@Composable
private fun TagPickerDialog(
    existingTags: List<TagEntity>,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    onCreateTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMoneyColors.current
    var newTag by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tags", fontSize = 16.sp) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        label = { Text("New tag") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = {
                        if (newTag.isNotBlank()) {
                            onCreateTag(newTag)
                            newTag = ""
                        }
                    }) {
                        Text("Add", color = colors.accent)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                    items(existingTags, key = { it.id }) { tag ->
                        val active = tag.name in selectedTags
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleTag(tag.name) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#${tag.name}", fontSize = 14.sp, color = if (active) colors.accent else colors.textPrimary, modifier = Modifier.weight(1f))
                            if (active) Text("✓", color = colors.accent)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = colors.accent) }
        }
    )
}

@Composable
private fun QuickCurrencyDialog(
    currentIso: String,
    onSelect: (CurrencyOption) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMoneyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Main Currency", fontSize = 16.sp) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(SUPPORTED_CURRENCIES, key = { it.iso }) { opt ->
                    val sel = opt.iso == currentIso
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(opt) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${opt.iso} (${opt.symbol})", fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) colors.accent else colors.textPrimary, modifier = Modifier.width(100.dp))
                        Text(opt.name, fontSize = 13.sp, color = colors.textMedium, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseSplitCard(
    totalAmount: Double,
    peopleCount: Int,
    myAmountExpr: String,
    othersAmount: Double,
    myCategoryLabel: String,
    othersCategory: CategoryEntity?,
    othersSubcategory: String?,
    othersNote: String,
    settings: AppSettings,
    accentColor: Color,
    hasRepeatOrInstallment: Boolean = false,
    onSelectPeopleCount: (Int) -> Unit,
    onMyAmountChange: (String) -> Unit,
    onOpenOthersCategory: () -> Unit,
    onOthersNoteChange: (String) -> Unit,
    onDisableSplit: () -> Unit
) {
    val colors = LocalMoneyColors.current
    val myAmtNum = myAmountExpr.toDoubleOrNull() ?: 0.0
    val othersCatLabel = if (othersCategory != null) {
        val base = listOf(othersCategory.icon, othersCategory.name).filter { it.isNotBlank() }.joinToString(" ")
        if (!othersSubcategory.isNullOrBlank()) "$base / $othersSubcategory" else base
    } else "Select category"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.CallSplit,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Split Expense (My Share vs Others)",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Off",
                fontSize = 12.sp,
                color = colors.expenseColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onDisableSplit)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Quick Equal Split by People Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("People:", fontSize = 12.sp, color = colors.textMedium)
            listOf(2, 3, 4, 5).forEach { count ->
                val selected = peopleCount == count
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(
                            width = if (selected) 1.2.dp else 0.7.dp,
                            color = if (selected) accentColor else colors.borderMain,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .background(if (selected) accentColor.copy(alpha = 0.1f) else colors.canvasBg)
                        .clickable { onSelectPeopleCount(count) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$count",
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) accentColor else colors.textPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(0.7.dp, colors.borderMain, RoundedCornerShape(4.dp))
                        .clickable(enabled = peopleCount > 2) { onSelectPeopleCount(peopleCount - 1) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-", fontSize = 14.sp, color = if (peopleCount > 2) colors.textPrimary else colors.textLight)
                }
                Text(
                    text = "$peopleCount",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(0.7.dp, colors.borderMain, RoundedCornerShape(4.dp))
                        .clickable { onSelectPeopleCount(peopleCount + 1) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", fontSize = 14.sp, color = colors.textPrimary)
                }
            }
        }

        // My Share (editable) + Others Share (computed)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = myAmountExpr,
                onValueChange = onMyAmountChange,
                label = { Text("My Share ($myCategoryLabel)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                prefix = {
                    if (settings.currencySymbol.isNotBlank()) {
                        Text("${settings.currencySymbol} ", fontSize = 13.sp)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                visualTransformation = CommaAmountVisualTransformation(settings.currencyIso),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.canvasBg)
                    .border(0.6.dp, colors.borderSub, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Text("Paid on Others", fontSize = 11.sp, color = colors.textLight)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = AmountFormatter.formatMoney(othersAmtFormatted(othersAmount, totalAmount, myAmtNum), settings),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Category picker for Others share (e.g., Friends / Family)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(colors.canvasBg)
                .border(0.6.dp, colors.borderSub, RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenOthersCategory)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Others Category (Friends / Family)", fontSize = 11.sp, color = colors.textLight)
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (othersCategory != null) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(othersCategory.colorHex))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = othersCatLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text("Change", fontSize = 12.sp, color = accentColor, fontWeight = FontWeight.Medium)
        }

        OutlinedTextField(
            value = othersNote,
            onValueChange = onOthersNoteChange,
            label = { Text("Note for Others entry (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (totalAmount > 0.0) {
            Text(
                text = "Saves 2 entries: ${AmountFormatter.formatMoney(myAmtNum, settings)} in $myCategoryLabel + " +
                    "${AmountFormatter.formatMoney(othersAmount, settings)} in ${othersCategory?.name ?: "Others"}",
                fontSize = 11.5.sp,
                color = colors.textMedium
            )
        }
        if (hasRepeatOrInstallment) {
            Text(
                text = "Note: Repeat and Installments are disabled when Split is enabled.",
                fontSize = 11.sp,
                color = colors.expenseColor
            )
        }
    }
}

private fun othersAmtFormatted(othersAmount: Double, totalAmount: Double, myAmt: Double): Double =
    if (totalAmount > 0.0) Math.round((totalAmount - myAmt).coerceAtLeast(0.0) * 100.0) / 100.0
    else othersAmount.coerceAtLeast(0.0)

@Composable
private fun OthersCategoryPickerDialog(
    expenseCategories: List<CategoryEntity>,
    allCategories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    selectedSubcategory: String?,
    onSelect: (categoryId: Long, subcategoryName: String?) -> Unit,
    onManageCategories: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMoneyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBg,
        titleContentColor = colors.textPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Category for Others", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onManageCategories) {
                    Text("+ New / Edit", color = colors.accent, fontSize = 12.sp)
                }
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                items(expenseCategories, key = { it.id }) { cat ->
                    val subs = allCategories.filter { it.parentId == cat.id }
                    val isMainSel = cat.id == selectedCategoryId && selectedSubcategory == null
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(cat.id, null) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = listOf(cat.icon, cat.name).filter { it.isNotBlank() }.joinToString(" "),
                                fontSize = 14.sp,
                                fontWeight = if (isMainSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isMainSel) colors.accent else colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (isMainSel) Text("✓", color = colors.accent, fontWeight = FontWeight.Bold)
                        }
                        subs.forEach { sub ->
                            val isSubSel = cat.id == selectedCategoryId && selectedSubcategory == sub.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(cat.id, sub.name) }
                                    .padding(start = 24.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "↳ ${sub.name}",
                                    fontSize = 13.sp,
                                    color = if (isSubSel) colors.accent else colors.textMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSubSel) Text("✓", color = colors.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

internal fun formatEditableDecimal(value: Double): String {
    if (!value.isFinite()) return ""
    if (value == 0.0) return "0"
    return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

internal fun formatCalcResult(value: Double): String {
    if (!value.isFinite()) return ""
    if (value == 0.0) return "0"
    val bd = BigDecimal.valueOf(value)
    return (if (value == floor(value)) bd else bd.setScale(2, RoundingMode.HALF_UP))
        .stripTrailingZeros()
        .toPlainString()
}

fun evaluateMathExpression(expr: String): Double? {
    val clean = expr.replace(" ", "").trim()
    if (clean.isEmpty()) return null
    val direct = clean.toDoubleOrNull()
    if (direct != null && direct.isFinite()) return direct
    return runCatching {
        var pos = -1
        var ch = 0

        fun nextChar() {
            pos++
            ch = if (pos < clean.length) clean[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        lateinit var parseExpression: () -> Double
        lateinit var parseTerm: () -> Double
        lateinit var parseFactor: () -> Double

        parseFactor = {
            when {
                eat('+'.code) -> parseFactor()
                eat('-'.code) -> -parseFactor()
                else -> {
                    val startPos = pos
                    val x: Double
                    if (eat('('.code)) {
                        x = parseExpression()
                        eat(')'.code)
                    } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                        while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                        x = clean.substring(startPos, pos).toDouble()
                    } else {
                        throw IllegalArgumentException("Unexpected char")
                    }
                    x
                }
            }
        }

        parseTerm = {
            var x = parseFactor()
            while (true) {
                if (eat('*'.code)) x *= parseFactor()
                else if (eat('/'.code)) {
                    val d = parseFactor()
                    if (d == 0.0) throw ArithmeticException("Division by zero")
                    x /= d
                } else break
            }
            x
        }

        parseExpression = {
            var x = parseTerm()
            while (true) {
                if (eat('+'.code)) x += parseTerm()
                else if (eat('-'.code)) x -= parseTerm()
                else break
            }
            x
        }

        nextChar()
        val result = parseExpression()
        if (pos < clean.length) throw IllegalArgumentException("Unexpected trailing token")
        if (result.isNaN() || result.isInfinite()) throw ArithmeticException("Invalid result")
        result
    }.getOrNull()
}
