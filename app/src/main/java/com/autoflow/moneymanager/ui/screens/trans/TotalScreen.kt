package com.autoflow.moneymanager.ui.screens.trans

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.autoflow.moneymanager.ui.components.CommaAmountVisualTransformation
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.ui.model.BudgetProgressItem
import com.autoflow.moneymanager.ui.model.TotalOverviewData
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.pressBounce
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.math.BigDecimal
import kotlin.math.roundToInt

@Composable
fun TotalScreen(
    data: TotalOverviewData,
    settings: AppSettings,
    categories: List<CategoryEntity>,
    budgets: List<BudgetEntity>,
    onSaveBudget: (categoryId: Long?, amount: Double) -> Unit,
    onExportExcelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    var showBudgetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 84.dp)
    ) {
        // Section 1: Budget
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceBg)
                .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Budget",
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .pressBounce(0.96f)
                        .clip(RoundedCornerShape(6.dp))
                        .border(0.8.dp, colors.borderSub, RoundedCornerShape(6.dp))
                        .background(colors.canvasBg.copy(alpha = 0.6f))
                        .clickable { showBudgetDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Budget Setting",
                        fontSize = 13.sp,
                        color = colors.textMedium
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textMedium,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (data.overallBudget != null || data.categoryBudgets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                data.overallBudget?.let { overall ->
                    BudgetProgressRow(item = overall, settings = settings)
                    Spacer(modifier = Modifier.height(10.dp))
                }
                data.categoryBudgets.forEach { item ->
                    BudgetProgressRow(item = item, settings = settings)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)

        // Section 2: Accounts & Period Summary + Excel Export
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceBg)
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Accounts",
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = data.periodRangeLabel,
                    fontSize = 13.sp,
                    color = colors.textMedium
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(0.8.dp, colors.borderSub, RoundedCornerShape(8.dp))
                    .background(colors.surfaceBg)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TotalSummaryLine(
                    label = "Compared Expenses (Last month)",
                    value = "${data.prevMonthExpensePct}%"
                )
                TotalSummaryLine(
                    label = "Expenses (Cash, Accounts)",
                    value = MainViewModel.formatMoney(data.cashAccountsExpense, settings)
                )
                TotalSummaryLine(
                    label = "Expenses (Card)",
                    value = MainViewModel.formatMoney(data.cardExpense, settings)
                )
                TotalSummaryLine(
                    label = "Transfer (Cash, Accounts → )",
                    value = MainViewModel.formatMoney(data.transferCashAccounts, settings)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .pressBounce(0.97f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(0.8.dp, colors.borderMain, RoundedCornerShape(8.dp))
                    .background(colors.surfaceBg)
                    .clickable(onClick = onExportExcelClick),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = null,
                    tint = Color(0xFF1D6F42),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Export data to Excel",
                    fontSize = 14.sp,
                    color = colors.textPrimary
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
    }

    if (showBudgetDialog) {
        BudgetSettingDialog(
            categories = categories.filter { it.type == TransactionType.EXPENSE && it.parentId == null },
            budgets = budgets,
            settings = settings,
            onDismiss = { showBudgetDialog = false },
            onSaveBudget = onSaveBudget
        )
    }
}

@Composable
private fun TotalSummaryLine(label: String, value: String) {
    val colors = LocalMoneyColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = colors.textMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            fontSize = 14.sp,
            color = colors.textPrimary,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
private fun BudgetProgressRow(item: BudgetProgressItem, settings: AppSettings) {
    val colors = LocalMoneyColors.current
    val pct = if (item.budget.amount > 0) ((item.spent / item.budget.amount) * 100.0).roundToInt() else 0
    val over = item.remaining < 0
    val targetFraction = item.progressFraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "BudgetBarFraction"
    )
    val animatedBarColor by animateColorAsState(
        targetValue = if (over) colors.expenseColor else colors.incomeColor,
        animationSpec = MoneyMotion.TweenColor220,
        label = "BudgetBarColor"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.label,
                fontSize = 13.sp,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${MainViewModel.formatMoney(item.spent, settings)} / ${MainViewModel.formatMoney(item.budget.amount, settings)} ($pct%)",
                fontSize = 12.sp,
                color = if (over) colors.expenseColor else colors.textMedium
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.borderSub)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(animatedBarColor)
            )
        }
    }
}

@Composable
fun BudgetSettingDialog(
    categories: List<CategoryEntity>,
    budgets: List<BudgetEntity>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSaveBudget: (categoryId: Long?, amount: Double) -> Unit
) {
    val colors = LocalMoneyColors.current
    var editingTarget by remember { mutableStateOf<Pair<Long?, String>?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Budget Setting",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = colors.accent)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

                val totalBudget = budgets.firstOrNull { it.categoryId == null }?.amount ?: 0.0
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingTarget = null to "Total Monthly Budget" }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Monthly Budget",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (totalBudget > 0) MainViewModel.formatMoney(totalBudget, settings) else "Not set",
                                fontSize = 14.sp,
                                color = if (totalBudget > 0) colors.accent else colors.textLight
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                    }

                    items(categories, key = { it.id }) { cat ->
                        val amt = budgets.firstOrNull { it.categoryId == cat.id }?.amount ?: 0.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingTarget = cat.id to cat.name }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = listOf(cat.icon, cat.name).filter { it.isNotBlank() }.joinToString(" "),
                                fontSize = 14.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (amt > 0) MainViewModel.formatMoney(amt, settings) else "Set",
                                fontSize = 13.sp,
                                color = if (amt > 0) colors.textPrimary else colors.textLight
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                    }
                }
            }
        }
    }

    editingTarget?.let { (catId, label) ->
        val existingAmt = budgets.firstOrNull { it.categoryId == catId }?.amount ?: 0.0
        var input by remember(catId) {
            mutableStateOf(
                if (existingAmt > 0) BigDecimal.valueOf(existingAmt).stripTrailingZeros().toPlainString() else ""
            )
        }
        var inputError by remember(catId) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { editingTarget = null },
            title = { Text(label, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it.replace(",", "")
                        inputError = null
                    },
                    label = { Text("Monthly Amount (${settings.currencySymbol})") },
                    isError = inputError != null,
                    supportingText = inputError?.let { msg ->
                        { Text(msg, color = colors.expenseColor, fontSize = 12.sp) }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = CommaAmountVisualTransformation(settings.currencyIso),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = input.replace(",", "").trim()
                    if (trimmed.isEmpty()) {
                        onSaveBudget(catId, 0.0)
                        editingTarget = null
                    } else {
                        val v = trimmed.toDoubleOrNull()
                        if (v == null || !v.isFinite() || v < 0.0) {
                            inputError = "Enter a valid non-negative amount."
                        } else {
                            onSaveBudget(catId, v)
                            editingTarget = null
                        }
                    }
                }) {
                    Text("Save", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSaveBudget(catId, 0.0)
                    editingTarget = null
                }) {
                    Text("Clear")
                }
            }
        )
    }
}
