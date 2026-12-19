package com.autoflow.moneymanager.ui.screens.accounts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.components.EmptyDataPlaceholder
import com.autoflow.moneymanager.ui.components.SummaryStatCell
import com.autoflow.moneymanager.ui.model.AccountGroupSummary
import com.autoflow.moneymanager.ui.screens.daily.TransactionListRow
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.PeriodSlideContainer
import com.autoflow.moneymanager.ui.theme.PeriodSlideKey
import com.autoflow.moneymanager.ui.theme.SlidingTabUnderline
import com.autoflow.moneymanager.ui.theme.pressBounce
import com.autoflow.moneymanager.ui.theme.rememberActiveSnapshot
import com.autoflow.moneymanager.ui.components.CommaAmountVisualTransformation
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

val APKM_ACCOUNT_GROUPS = listOf(
    "Cash" to AccountType.CASH,
    "Accounts" to AccountType.BANK,
    "Card" to AccountType.CARD,
    "Debit Card" to AccountType.DEBIT,
    "Savings" to AccountType.BANK,
    "Top-Up/Prepaid" to AccountType.WALLET,
    "Investments" to AccountType.BANK,
    "Overdrafts" to AccountType.LIABILITY,
    "Loan" to AccountType.LIABILITY,
    "Insurance" to AccountType.BANK,
    "Others" to AccountType.CASH
)

@Composable
fun AccountsScreen(
    allAccounts: List<AccountEntity>,
    groupSummaries: List<AccountGroupSummary>,
    assetsTotal: Double,
    liabilitiesTotal: Double,
    allTransactions: List<TransactionWithDetails>,
    settings: AppSettings,
    onAddAccount: (AccountEntity) -> Unit,
    onUpdateAccount: (AccountEntity, Boolean) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onRecalculateBalances: () -> Unit = {},
    onOpenNewTxForAccount: (accountId: Long, type: TransactionType, toAccountId: Long?) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit,
    deepLinkAccountId: Long? = null,
    onConsumedDeepLinkAccount: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddOrEditDialog by remember { mutableStateOf<AccountEntity?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var showAllStats by remember { mutableStateOf(false) }
    var selectedAccountDetail by remember { mutableStateOf<AccountEntity?>(null) }

    LaunchedEffect(deepLinkAccountId, allAccounts) {
        if (deepLinkAccountId != null && allAccounts.isNotEmpty()) {
            val target = allAccounts.firstOrNull { it.id == deepLinkAccountId }
            if (target != null) {
                selectedAccountDetail = target
            }
            onConsumedDeepLinkAccount()
        }
    }

    val displayedGroups = remember(allAccounts, groupSummaries, showHidden) {
        if (!showHidden) groupSummaries
        else {
            val groupOrder = listOf(
                "Cash", "Accounts", "Card", "Debit Card", "Savings",
                "Top-Up/Prepaid", "Investments", "Overdrafts", "Loan", "Insurance", "Others"
            )
            allAccounts.groupBy { it.groupName.ifBlank { it.type.defaultGroupName } }
                .entries
                .sortedWith(compareBy { entry ->
                    val idx = groupOrder.indexOf(entry.key)
                    if (idx >= 0) idx else 999
                })
                .map { (gName, accs) ->
                    AccountGroupSummary(
                        groupName = gName,
                        netTotal = accs.filter { it.includeInTotals }.sumOf { it.balance },
                        accounts = accs
                    )
                }
        }
    }

    val netWorth = assetsTotal - liabilitiesTotal

    BackHandler(enabled = selectedAccountDetail != null) {
        selectedAccountDetail = null
    }

    AnimatedContent(
        targetState = selectedAccountDetail,
        contentKey = { it?.id },
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(MoneyMotion.GlideInt) { it / 2 } + fadeIn(MoneyMotion.Tween220))
                    .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeOut(MoneyMotion.Tween140))
            } else {
                (slideInHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeIn(MoneyMotion.Tween220))
                    .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { it / 2 } + fadeOut(MoneyMotion.Tween140))
            }
        },
        modifier = modifier,
        label = "AccountDetailNav"
    ) { detailAccount ->
        if (detailAccount != null) {
            val freshAcc = allAccounts.firstOrNull { it.id == detailAccount.id } ?: detailAccount
            AccountDetailView(
                account = freshAcc,
                allAccounts = allAccounts,
                allTransactions = allTransactions,
                settings = settings,
                onBack = { selectedAccountDetail = null },
                onEditAccount = {
                    isCreatingNew = false
                    showAddOrEditDialog = freshAcc
                },
                onAddTx = { type ->
                    onOpenNewTxForAccount(freshAcc.id, type, null)
                },
                onPayCard = {
                    val bank = allAccounts.firstOrNull { it.id != freshAcc.id && it.type == AccountType.BANK }
                        ?: allAccounts.firstOrNull { it.id != freshAcc.id }
                    onOpenNewTxForAccount(bank?.id ?: freshAcc.id, TransactionType.TRANSFER, freshAcc.id)
                },
                onEditTransaction = onEditTransaction
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvasBg)
            ) {
                // 44dp TopBar matching apkm_07_accounts.png
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.headerBg)
                        .statusBarsPadding()
                        .height(44.dp)
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Accounts",
                        fontSize = 18.sp,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showAllStats = true }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.BarChart, contentDescription = "Total Stats", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Menu", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.background(colors.surfaceBg)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Add", color = colors.textPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    isCreatingNew = true
                                    showAddOrEditDialog = AccountEntity(
                                        name = "",
                                        type = AccountType.BANK,
                                        groupName = "Accounts",
                                        currency = settings.currencySymbol,
                                        orderSeq = allAccounts.size + 1
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (showHidden) "Hide Hidden Accounts" else "Show Hidden Accounts", color = colors.textPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    showHidden = !showHidden
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Recalculate Balances", color = colors.textPrimary) },
                                onClick = {
                                    showMoreMenu = false
                                    onRecalculateBalances()
                                }
                            )
                        }
                    }
                }

                // 54dp Summary Bar: Assets | Liabilities | Total
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryStatCell(
                            label = "Assets",
                            amountText = MainViewModel.formatPlainAmount(assetsTotal, settings),
                            valueColor = colors.incomeColor,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatCell(
                            label = "Liabilities",
                            amountText = MainViewModel.formatPlainAmount(liabilitiesTotal, settings),
                            valueColor = colors.expenseColor,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatCell(
                            label = "Total",
                            amountText = MainViewModel.formatPlainAmount(netWorth, settings),
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                }

                if (displayedGroups.isEmpty()) {
                    EmptyDataPlaceholder(message = "No accounts.", modifier = Modifier.weight(1f))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(colors.canvasBg),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        displayedGroups.forEach { group ->
                            item(key = "grp_${group.groupName}") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.canvasBg)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.groupName,
                                        fontSize = 12.sp,
                                        color = colors.textMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = MainViewModel.formatMoney(group.netTotal, settings),
                                        fontSize = 12.sp,
                                        color = when {
                                            group.netTotal < 0 -> colors.expenseColor
                                            group.netTotal > 0 -> colors.incomeColor
                                            else -> colors.textMedium
                                        }
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                            }

                            items(group.accounts, key = { it.id }) { acc ->
                                val valColor = when {
                                    acc.balance < 0 -> colors.expenseColor
                                    acc.balance > 0 -> colors.incomeColor
                                    else -> colors.textPrimary
                                }
                                Column(modifier = Modifier.animateItem()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .pressBounce(0.97f)
                                            .background(colors.surfaceBg)
                                            .clickable { selectedAccountDetail = acc }
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(acc.name)
                                                if (!acc.accountNumberSuffix.isNullOrBlank()) append(" (${acc.accountNumberSuffix})")
                                                if (acc.isHidden) append(" [Hidden]")
                                            },
                                            fontSize = 14.sp,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = MainViewModel.formatMoney(acc.balance, settings),
                                            fontSize = 14.sp,
                                            color = valColor
                                        )
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    showAddOrEditDialog?.let { targetAcc ->
        AccountEditorDialog(
            account = targetAcc,
            isNew = isCreatingNew,
            settings = settings,
            onDismiss = { showAddOrEditDialog = null },
            onSave = { updatedAcc, recordDiff ->
                if (isCreatingNew) onAddAccount(updatedAcc) else onUpdateAccount(updatedAcc, recordDiff)
                showAddOrEditDialog = null
            },
            onDelete = {
                onDeleteAccount(targetAcc)
                showAddOrEditDialog = null
                selectedAccountDetail = null
            }
        )
    }

    if (showAllStats) {
        AccountsAllStatsDialog(
            groups = displayedGroups,
            assetsTotal = assetsTotal,
            liabilitiesTotal = liabilitiesTotal,
            settings = settings,
            onDismiss = { showAllStats = false }
        )
    }
}

@Composable
private fun AccountDetailView(
    account: AccountEntity,
    allAccounts: List<AccountEntity>,
    allTransactions: List<TransactionWithDetails>,
    settings: AppSettings,
    onBack: () -> Unit,
    onEditAccount: () -> Unit,
    onAddTx: (TransactionType) -> Unit,
    onPayCard: () -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit
) {
    val colors = LocalMoneyColors.current
    var monthCal by remember {
        mutableStateOf(Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        })
    }
    var detailTab by remember { mutableIntStateOf(0) } // 0=Daily, 1=Monthly

    val monthLabel = remember(monthCal, detailTab) {
        if (detailTab == 1) monthCal.get(Calendar.YEAR).toString()
        else SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(monthCal.time)
    }

    val (startMs, endMs) = remember(monthCal, detailTab, settings.monthStartDay) {
        if (detailTab == 1) MainViewModel.getYearBounds(monthCal.get(Calendar.YEAR), settings.monthStartDay)
        else MainViewModel.getBillingPeriodBounds(monthCal, settings.monthStartDay)
    }

    val periodTxs = remember(allTransactions, account.id, startMs, endMs) {
        allTransactions.filter { item ->
            val t = item.transaction
            t.isConfirmed &&
                (t.accountId == account.id || t.toAccountId == account.id) &&
                t.timestamp in startMs..endMs
        }
    }

    val deposit = periodTxs.sumOf { item ->
        val t = item.transaction
        when {
            t.type == TransactionType.INCOME && t.accountId == account.id -> t.amount
            t.type == TransactionType.TRANSFER && t.toAccountId == account.id -> t.amount
            else -> 0.0
        }
    }
    val withdrawal = periodTxs.sumOf { item ->
        val t = item.transaction
        when {
            t.type == TransactionType.EXPENSE && t.accountId == account.id -> t.amount
            t.type == TransactionType.TRANSFER && t.accountId == account.id -> t.amount + t.feeAmount
            else -> 0.0
        }
    }

    val rangeFmt = SimpleDateFormat("d.M.yy", Locale.ENGLISH)

    fun stepPeriod(delta: Int) {
        monthCal = (monthCal.clone() as Calendar).apply {
            add(if (detailTab == 1) Calendar.YEAR else Calendar.MONTH, delta)
        }
    }

    val detailPeriodKey = PeriodSlideKey(
        group = detailTab,
        period = if (detailTab == 1) monthCal.get(Calendar.YEAR)
        else monthCal.get(Calendar.YEAR) * 12 + monthCal.get(Calendar.MONTH),
        sub = 0
    )

    Box(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar matching assets_detail.xml
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerBg)
                    .statusBarsPadding()
                    .height(44.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = account.name,
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { stepPeriod(-1) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = colors.textPrimary)
                }
                AnimatedContent(
                    targetState = monthLabel,
                    transitionSpec = {
                        fadeIn(MoneyMotion.Tween180).togetherWith(fadeOut(MoneyMotion.Tween140))
                    },
                    label = "AccountDetailPeriodLabel"
                ) { lbl ->
                    Text(text = lbl, fontSize = 14.sp, color = colors.textPrimary)
                }
                IconButton(
                    onClick = { stepPeriod(1) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = colors.textPrimary)
                }
                IconButton(onClick = onEditAccount, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit Account", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                }
            }

            // Daily | Monthly tabs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerBg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                ) {
                    listOf("Daily", "Monthly").forEachIndexed { idx, label ->
                        val sel = detailTab == idx
                        val tabColor by animateColorAsState(
                            targetValue = if (sel) colors.textPrimary else colors.textLight,
                            animationSpec = MoneyMotion.TweenColor220,
                            label = "AccountDetailTabColor"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { detailTab = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 13.sp, color = tabColor)
                        }
                    }
                }
                SlidingTabUnderline(
                    tabCount = 2,
                    selectedIndex = detailTab,
                    indicatorColor = colors.accent,
                    indicatorHeight = 2.dp
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

            PeriodSlideContainer(
                targetKey = detailPeriodKey,
                onSwipeLeft = { stepPeriod(1) },
                onSwipeRight = { stepPeriod(-1) },
                modifier = Modifier.weight(1f)
            ) { renderedKey ->
                val isActive = renderedKey == detailPeriodKey
                val snapDeposit = rememberActiveSnapshot(isActive, deposit)
                val snapWithdrawal = rememberActiveSnapshot(isActive, withdrawal)
                val snapBalance = rememberActiveSnapshot(isActive, account.balance)
                val snapStartMs = rememberActiveSnapshot(isActive, startMs)
                val snapEndMs = rememberActiveSnapshot(isActive, endMs)
                val snapPeriodTxs = rememberActiveSnapshot(isActive, periodTxs)

                Column(modifier = Modifier.fillMaxSize()) {
                    // 4-column Summary Bar: Deposit | Withdrawal | Total | Balance
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceBg)
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryStatCell("Deposit", MainViewModel.formatPlainAmount(snapDeposit, settings), colors.incomeColor, Modifier.weight(1f))
                        SummaryStatCell("Withdrawal", MainViewModel.formatPlainAmount(snapWithdrawal, settings), colors.expenseColor, Modifier.weight(1f))
                        SummaryStatCell("Total", MainViewModel.formatPlainAmount(snapDeposit - snapWithdrawal, settings), colors.textPrimary, Modifier.weight(1f))
                        SummaryStatCell("Balance", MainViewModel.formatPlainAmount(snapBalance, settings), colors.textMedium, Modifier.weight(1f))
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

                    Text(
                        text = "Period: ${rangeFmt.format(java.util.Date(snapStartMs))} ~ ${rangeFmt.format(java.util.Date(snapEndMs))}",
                        fontSize = 11.sp,
                        color = colors.textLight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.canvasBg)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )

                    if (snapPeriodTxs.isEmpty()) {
                        EmptyDataPlaceholder(message = "No data available.", modifier = Modifier.weight(1f))
                    } else if (renderedKey.group == 1) {
                        val activeYear = renderedKey.period
                        val monthNameFmt = remember { SimpleDateFormat("MMM yyyy", Locale.ENGLISH) }
                        val monthGroups = remember(snapPeriodTxs, activeYear, settings.monthStartDay, account.id) {
                            val bounds = (0..11).map { m ->
                                val mc = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, activeYear)
                                    set(Calendar.MONTH, m)
                                    set(Calendar.DAY_OF_MONTH, 1)
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                Triple(m, monthNameFmt.format(mc.time), MainViewModel.getBillingPeriodBounds(mc, settings.monthStartDay))
                            }
                            bounds.reversed().mapNotNull { (mIdx, label, range) ->
                                val txs = snapPeriodTxs
                                    .filter { it.transaction.timestamp in range.first..range.second }
                                    .sortedByDescending { it.transaction.timestamp }
                                if (txs.isEmpty()) return@mapNotNull null
                                val mIncome = txs.sumOf { item ->
                                    val t = item.transaction
                                    when {
                                        t.type == TransactionType.INCOME && t.accountId == account.id -> t.amount
                                        t.type == TransactionType.TRANSFER && t.toAccountId == account.id -> t.amount
                                        else -> 0.0
                                    }
                                }
                                val mExpense = txs.sumOf { item ->
                                    val t = item.transaction
                                    when {
                                        t.type == TransactionType.EXPENSE && t.accountId == account.id -> t.amount
                                        t.type == TransactionType.TRANSFER && t.accountId == account.id -> t.amount + t.feeAmount
                                        else -> 0.0
                                    }
                                }
                                Triple(mIdx, Triple(label, range, Triple(mIncome, mExpense, mIncome - mExpense)), txs)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            monthGroups.forEach { (mIdx, headerInfo, txs) ->
                                val (mLabel, mRange, sums) = headerInfo
                                val (mIncome, mExpense, mNet) = sums
                                item(key = "acc_month_hdr_$mIdx") {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.canvasBg)
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = mLabel,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    text = "${rangeFmt.format(java.util.Date(mRange.first))} ~ ${rangeFmt.format(java.util.Date(mRange.second))}",
                                                    fontSize = 10.sp,
                                                    color = colors.textLight
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text(
                                                        text = "+${MainViewModel.formatPlainAmount(mIncome, settings)}",
                                                        fontSize = 11.5.sp,
                                                        color = colors.incomeColor
                                                    )
                                                    Text(
                                                        text = "−${MainViewModel.formatPlainAmount(mExpense, settings)}",
                                                        fontSize = 11.5.sp,
                                                        color = colors.expenseColor
                                                    )
                                                }
                                                Text(
                                                    text = "Net ${MainViewModel.formatMoney(mNet, settings)}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colors.textMedium
                                                )
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                                    }
                                }
                                items(txs, key = { it.transaction.id }) { item ->
                                    Column(modifier = Modifier.animateItem()) {
                                        TransactionListRow(
                                            item = item,
                                            settings = settings,
                                            isSelected = false,
                                            onClick = { onEditTransaction(item) },
                                            onLongClick = {},
                                            showFullDate = true
                                        )
                                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(snapPeriodTxs, key = { it.transaction.id }) { item ->
                                Column(modifier = Modifier.animateItem()) {
                                    TransactionListRow(
                                        item = item,
                                        settings = settings,
                                        isSelected = false,
                                        onClick = { onEditTransaction(item) },
                                        onLongClick = {},
                                        showFullDate = true
                                    )
                                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-right FABs (Pay button for Credit Card + '+' button)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (account.type == AccountType.CARD || account.type == AccountType.LIABILITY) {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .pressBounce(0.95f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, colors.accent, RoundedCornerShape(24.dp))
                        .background(colors.surfaceBg)
                        .clickable(onClick = onPayCard)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Pay", fontSize = 14.sp, color = colors.accent, fontWeight = FontWeight.Medium)
                }
            }
            FloatingActionButton(
                onClick = { onAddTx(TransactionType.EXPENSE) },
                shape = CircleShape,
                containerColor = colors.accent,
                contentColor = Color.White,
                modifier = Modifier
                    .size(52.dp)
                    .pressBounce(0.92f)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Transaction", modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
fun AccountEditorDialog(
    account: AccountEntity,
    isNew: Boolean,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (AccountEntity, recordDifference: Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalMoneyColors.current
    var name by remember { mutableStateOf(account.name) }
    var selectedGroup by remember { mutableStateOf(account.groupName.ifBlank { account.type.defaultGroupName }) }
    var selectedType by remember { mutableStateOf(account.type) }
    var amountText by remember {
        mutableStateOf(
            if (account.balance == 0.0 || !account.balance.isFinite()) "0"
            else BigDecimal.valueOf(account.balance).stripTrailingZeros().toPlainString()
        )
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var suffix by remember { mutableStateOf(account.accountNumberSuffix ?: "") }
    var description by remember { mutableStateOf(account.description) }
    var includeInTotals by remember { mutableStateOf(account.includeInTotals) }
    var isHidden by remember { mutableStateOf(account.isHidden) }
    var ignoreAutoSms by remember { mutableStateOf(account.ignoreAutoSms) }
    var settlementDay by remember { mutableStateOf((account.settlementDay ?: 1).toString()) }
    var paymentDay by remember { mutableStateOf((account.paymentDay ?: 10).toString()) }
    var showGroupMenu by remember { mutableStateOf(false) }
    var showDiffPrompt by remember { mutableStateOf<AccountEntity?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isNew) "Add Account" else "Edit Account",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isNew) {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete Account", tint = colors.expenseColor, modifier = Modifier.size(19.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                Box {
                    OutlinedTextField(
                        value = selectedGroup,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Group") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showGroupMenu = true },
                        enabled = false
                    )
                    Box(modifier = Modifier.matchParentSize().clickable { showGroupMenu = true })
                    DropdownMenu(
                        expanded = showGroupMenu,
                        onDismissRequest = { showGroupMenu = false },
                        modifier = Modifier.background(colors.surfaceBg)
                    ) {
                        APKM_ACCOUNT_GROUPS.forEach { (gName, gType) ->
                            DropdownMenuItem(
                                text = { Text(gName, color = colors.textPrimary) },
                                onClick = {
                                    selectedGroup = gName
                                    selectedType = gType
                                    showGroupMenu = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isNegative = amountText.startsWith("-")
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 52.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(
                                width = 1.dp,
                                color = if (isNegative) colors.expenseColor else colors.borderMain,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .background(if (isNegative) colors.expenseColor.copy(alpha = 0.1f) else colors.canvasBg)
                            .clickable {
                                amountText = when {
                                    amountText.startsWith("-") -> amountText.removePrefix("-")
                                    amountText.isBlank() -> "-"
                                    else -> "-$amountText"
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isNegative) "−" else "+",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isNegative) colors.expenseColor else colors.incomeColor
                        )
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it.replace(",", "")
                            amountError = null
                        },
                        label = { Text("Amount (${settings.currencySymbol})") },
                        isError = amountError != null,
                        supportingText = amountError?.let { msg ->
                            { Text(msg, color = colors.expenseColor, fontSize = 12.sp) }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        visualTransformation = CommaAmountVisualTransformation(settings.currencyIso),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = suffix,
                    onValueChange = { nextVal ->
                        val digitsOnly = nextVal.filter { it.isDigit() }
                        if (digitsOnly.length <= 5) suffix = digitsOnly
                    },
                    label = { Text("Last 4–5 Digits for SMS Match (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType == AccountType.CARD) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = settlementDay,
                            onValueChange = { settlementDay = it },
                            label = { Text("Settlement Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = paymentDay,
                            onValueChange = { paymentDay = it },
                            label = { Text("Payment Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { includeInTotals = !includeInTotals },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = includeInTotals, onCheckedChange = { includeInTotals = it })
                    Text("Include in totals", fontSize = 13.sp, color = colors.textPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { isHidden = !isHidden },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = isHidden, onCheckedChange = { isHidden = it })
                    Text("Hide account", fontSize = 13.sp, color = colors.textPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { ignoreAutoSms = !ignoreAutoSms },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = ignoreAutoSms, onCheckedChange = { ignoreAutoSms = it })
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ignore SMS alerts for this account/card", fontSize = 13.sp, color = colors.textPrimary)
                        if (ignoreAutoSms && suffix.length < 3) {
                            Text(
                                "Tip: Enter last 4–5 digits above so SMS matching stays exact",
                                fontSize = 11.sp,
                                color = colors.expenseColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = {
                        if (name.isBlank()) return@TextButton
                        val trimmedAmt = amountText.replace(",", "").trim()
                        val parsedBal = if (trimmedAmt.isEmpty()) {
                            0.0
                        } else {
                            val parsed = trimmedAmt.toDoubleOrNull()
                            if (parsed == null || !parsed.isFinite()) {
                                amountError = "Enter a valid number."
                                return@TextButton
                            }
                            parsed
                        }
                        val updated = account.copy(
                            name = name.trim(),
                            type = selectedType,
                            groupName = selectedGroup,
                            balance = parsedBal,
                            initialAmount = if (isNew) parsedBal else account.initialAmount,
                            accountNumberSuffix = suffix.trim().takeIf { it.isNotEmpty() },
                            description = description.trim(),
                            includeInTotals = includeInTotals,
                            isHidden = isHidden,
                            ignoreAutoSms = ignoreAutoSms,
                            settlementDay = settlementDay.toIntOrNull()?.coerceIn(1, 31),
                            paymentDay = paymentDay.toIntOrNull()?.coerceIn(1, 31)
                        )
                        if (!isNew && abs(parsedBal - account.balance) > 0.001) {
                            showDiffPrompt = updated
                        } else {
                            onSave(updated, false)
                        }
                    }) {
                        Text("Save", color = colors.accent, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?", fontSize = 16.sp) },
            text = {
                Text(
                    "Delete \"${account.name}\" and all transactions linked to it? Transfers involving other accounts will have their balances reversed automatically.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text("Delete", color = colors.expenseColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    showDiffPrompt?.let { pendingAcc ->
        val diff = pendingAcc.balance - account.balance
        val msg = if (diff > 0) {
            "The difference (${MainViewModel.formatMoney(diff, settings)}) is registered on your account details. Record the difference as an income?"
        } else {
            "The difference (${MainViewModel.formatMoney(abs(diff), settings)}) is registered on your account details. Record the difference as an expense?"
        }
        AlertDialog(
            onDismissRequest = { showDiffPrompt = null },
            title = { Text("Modified Bal.", fontSize = 16.sp) },
            text = { Text(msg, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showDiffPrompt = null
                    onSave(pendingAcc, true)
                }) {
                    Text("Yes", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDiffPrompt = null
                    onSave(pendingAcc, false)
                }) {
                    Text("No")
                }
            }
        )
    }
}

@Composable
private fun AccountsAllStatsDialog(
    groups: List<AccountGroupSummary>,
    assetsTotal: Double,
    liabilitiesTotal: Double,
    settings: AppSettings,
    onDismiss: () -> Unit
) {
    val colors = LocalMoneyColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(8.dp), color = colors.surfaceBg, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Total Stats", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Assets", fontSize = 14.sp, color = colors.textMedium)
                    Text(MainViewModel.formatMoney(assetsTotal, settings), fontSize = 14.sp, color = colors.incomeColor, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Liabilities", fontSize = 14.sp, color = colors.textMedium)
                    Text(MainViewModel.formatMoney(liabilitiesTotal, settings), fontSize = 14.sp, color = colors.expenseColor, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Net Worth", fontSize = 14.sp, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(MainViewModel.formatMoney(assetsTotal - liabilitiesTotal, settings), fontSize = 14.sp, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(14.dp))
                groups.forEach { g ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(g.groupName, fontSize = 13.sp, color = colors.textMedium)
                        Text(MainViewModel.formatMoney(g.netTotal, settings), fontSize = 13.sp, color = colors.textPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = colors.accent) }
                }
            }
        }
    }
}
