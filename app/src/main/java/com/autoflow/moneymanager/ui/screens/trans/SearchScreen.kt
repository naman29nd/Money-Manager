package com.autoflow.moneymanager.ui.screens.trans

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.components.EmptyDataPlaceholder
import com.autoflow.moneymanager.ui.components.FilterDialog
import com.autoflow.moneymanager.ui.components.PeriodSummaryBar
import com.autoflow.moneymanager.ui.model.PeriodSummary
import com.autoflow.moneymanager.ui.model.TransactionFilter
import com.autoflow.moneymanager.ui.screens.daily.TransactionListRow
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors

@Composable
fun SearchScreen(
    allTransactions: List<TransactionWithDetails>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    settings: AppSettings,
    onClose: () -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit
) {
    val colors = LocalMoneyColors.current
    var query by remember { mutableStateOf("") }
    var searchFilter by remember { mutableStateOf(TransactionFilter()) }
    var showFilter by remember { mutableStateOf(false) }

    val results = remember(allTransactions, query, searchFilter) {
        val q = query.trim().lowercase()
        allTransactions.filter { item ->
            val tx = item.transaction
            if (!tx.isConfirmed) return@filter false
            val matchQ = q.isEmpty() ||
                tx.note.lowercase().contains(q) ||
                tx.description.lowercase().contains(q) ||
                tx.payee.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q) ||
                (item.category?.name?.lowercase()?.contains(q) == true) ||
                (tx.subcategoryName?.lowercase()?.contains(q) == true) ||
                (item.account?.name?.lowercase()?.contains(q) == true) ||
                (item.toAccount?.name?.lowercase()?.contains(q) == true)
            val matchAcc = searchFilter.accountIds.isEmpty() || tx.accountId in searchFilter.accountIds ||
                (tx.toAccountId != null && tx.toAccountId in searchFilter.accountIds)
            val matchCat = searchFilter.categoryIds.isEmpty() || tx.categoryId in searchFilter.categoryIds
            val matchType = searchFilter.type == null || tx.type == searchFilter.type
            matchQ && matchAcc && matchCat && matchType
        }
    }

    val income = results.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
    val expense = results.sumOf { item ->
        val tx = item.transaction
        when (tx.type) {
            TransactionType.EXPENSE -> tx.amount
            TransactionType.TRANSFER -> if (settings.transferAsExpense) tx.amount + tx.feeAmount else tx.feeAmount
            TransactionType.INCOME -> 0.0
        }
    }

    Surface(
        color = colors.canvasBg,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerBg)
                    .statusBarsPadding()
                    .height(44.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                }
                Text(
                    text = "Search",
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showFilter = true }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Filter",
                        tint = if (searchFilter.isActive) colors.accent else colors.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.8.dp, colors.borderMain, RoundedCornerShape(8.dp))
                        .background(colors.canvasBg.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.textMedium, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("Search note, category, account, or tag", fontSize = 14.sp, color = colors.textLight)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 14.sp, color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = colors.textLight,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" }
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

            PeriodSummaryBar(
                summary = PeriodSummary(income = income, expense = expense, total = income - expense),
                settings = settings
            )

            if (results.isEmpty()) {
                EmptyDataPlaceholder(message = "No data available.", modifier = Modifier.weight(1f))
            } else {
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(results, key = { it.transaction.id }) { item ->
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

    if (showFilter) {
        FilterDialog(
            currentFilter = searchFilter,
            accounts = accounts,
            categories = categories,
            onDismiss = { showFilter = false },
            onApply = { searchFilter = it }
        )
    }
}
