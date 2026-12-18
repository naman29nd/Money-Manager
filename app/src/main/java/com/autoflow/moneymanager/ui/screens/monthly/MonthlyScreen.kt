package com.autoflow.moneymanager.ui.screens.monthly

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.ui.components.EmptyDataPlaceholder
import com.autoflow.moneymanager.ui.model.MonthlyBreakdownRow
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.util.Calendar

@Composable
fun MonthlyScreen(
    months: List<MonthlyBreakdownRow>,
    settings: AppSettings,
    onJumpToDailyMonth: (year: Int, monthZeroBased: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    val activeMonths = months.filter { it.income > 0.0 || it.expense > 0.0 }
    if (activeMonths.isEmpty()) {
        EmptyDataPlaceholder(
            message = "No data available.",
            modifier = modifier.fillMaxSize()
        )
        return
    }

    val todayCal = Calendar.getInstance()
    val currentYear = todayCal.get(Calendar.YEAR)
    val currentMonthIdx = todayCal.get(Calendar.MONTH)
    var expandedMonthKey by remember { mutableStateOf<String?>("${currentYear}_${currentMonthIdx}") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        items(months, key = { "${it.year}_${it.monthIndex}" }) { monthRow ->
            if (monthRow.income == 0.0 && monthRow.expense == 0.0) return@items
            val rowKey = "${monthRow.year}_${monthRow.monthIndex}"
            val isExpanded = expandedMonthKey == rowKey
            val isCurrent = monthRow.year == currentYear && monthRow.monthIndex == currentMonthIdx

            Column(
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .background(colors.surfaceBg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            expandedMonthKey = if (isExpanded) null else rowKey
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.width(110.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isCurrent) colors.accent else Color(0xFF7B7B7B))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = monthRow.monthLabel,
                                fontSize = 12.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = monthRow.dateRangeLabel,
                            fontSize = 11.sp,
                            color = colors.textLight
                        )
                    }

                    Text(
                        text = MainViewModel.formatMoney(monthRow.income, settings),
                        fontSize = 13.sp,
                        color = colors.incomeColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = MainViewModel.formatMoney(monthRow.expense, settings),
                            fontSize = 13.sp,
                            color = colors.expenseColor
                        )
                        Text(
                            text = MainViewModel.formatMoney(monthRow.income - monthRow.expense, settings),
                            fontSize = 11.sp,
                            color = colors.textMedium
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically(animationSpec = MoneyMotion.GlideIntSize) + fadeIn(MoneyMotion.Tween220),
                    exit = shrinkVertically(animationSpec = tween(200, easing = FastOutSlowInEasing)) + fadeOut(MoneyMotion.Tween140)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        monthRow.weeks.filter { it.income > 0.0 || it.expense > 0.0 }.forEach { week ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.canvasBg.copy(alpha = 0.7f))
                                    .clickable { onJumpToDailyMonth(monthRow.year, monthRow.monthIndex) }
                                    .padding(horizontal = 18.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = week.label,
                                    fontSize = 12.sp,
                                    color = colors.textMedium,
                                    modifier = Modifier.width(110.dp)
                                )
                                Text(
                                    text = MainViewModel.formatMoney(week.income, settings),
                                    fontSize = 12.sp,
                                    color = colors.incomeColor,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = MainViewModel.formatMoney(week.expense, settings),
                                    fontSize = 12.sp,
                                    color = colors.expenseColor,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
