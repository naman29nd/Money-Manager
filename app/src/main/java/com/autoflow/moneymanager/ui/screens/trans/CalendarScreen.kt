package com.autoflow.moneymanager.ui.screens.trans

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.model.CalendarDayCell
import com.autoflow.moneymanager.ui.screens.daily.TransactionListRow
import com.autoflow.moneymanager.ui.theme.CalendarSatBlue
import com.autoflow.moneymanager.ui.theme.CalendarSunRed
import com.autoflow.moneymanager.ui.theme.CalendarTodayNavy
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun CalendarScreen(
    cells: List<CalendarDayCell>,
    settings: AppSettings,
    onDayClick: (CalendarDayCell) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    val dayHeaders = if (settings.weekStartDay == Calendar.MONDAY) {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    } else {
        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(colors.surfaceBg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dayHeaders.forEach { title ->
                val textColor = when (title) {
                    "Sun" -> CalendarSunRed
                    "Sat" -> CalendarSatBlue
                    else -> colors.textMedium
                }
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

        // 6-week flex grid filling full viewport cleanly
        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            for (weekIdx in 0 until 6) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    for (colIdx in 0 until 7) {
                        val cellIndex = weekIdx * 7 + colIdx
                        val cell = cells.getOrNull(cellIndex)
                        if (cell != null) {
                            CalendarDayBox(
                                cell = cell,
                                settings = settings,
                                onClick = { onDayClick(cell) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        if (colIdx < 6) {
                            Box(
                                modifier = Modifier
                                    .width(0.5.dp)
                                    .fillMaxHeight()
                                    .background(colors.borderSub)
                            )
                        }
                    }
                }
                if (weekIdx < 5) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }
            }
        }
    }
}

@Composable
private fun CalendarDayBox(
    cell: CalendarDayCell,
    settings: AppSettings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    val dayLabel = if (cell.isFirstOfMonth) "${cell.monthIndex + 1}.1" else cell.dayOfMonth.toString()

    val dayTextColor = when {
        cell.isToday -> Color.White
        !cell.isCurrentMonth -> if (colors.isDark) Color(0xFF5D6270) else Color(0xFFBDBDC2)
        cell.dayOfWeek == Calendar.SUNDAY -> CalendarSunRed
        cell.dayOfWeek == Calendar.SATURDAY -> CalendarSatBlue
        else -> colors.textPrimary
    }

    val bgColor = if (!cell.isCurrentMonth && !colors.isDark) Color(0xFFFAFAFC) else colors.surfaceBg

    Column(
        modifier = modifier
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (cell.isToday) CalendarTodayNavy else Color.Transparent)
                .padding(horizontal = 3.dp, vertical = 1.dp)
        ) {
            Text(
                text = dayLabel,
                fontSize = 11.sp,
                color = dayTextColor,
                fontWeight = if (cell.isToday) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (cell.income > 0.0) {
                Text(
                    text = MainViewModel.formatPlainAmount(cell.income, settings.decimalPlaces),
                    fontSize = 9.sp,
                    color = colors.incomeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
            if (cell.expense > 0.0) {
                Text(
                    text = MainViewModel.formatPlainAmount(cell.expense, settings.decimalPlaces),
                    fontSize = 9.sp,
                    color = colors.expenseColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
            if (cell.income > 0.0 && cell.expense > 0.0) {
                Text(
                    text = MainViewModel.formatPlainAmount(cell.income - cell.expense, settings.decimalPlaces),
                    fontSize = 9.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
fun CalendarDayDetailDialog(
    cell: CalendarDayCell,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onAddTransactionForDay: (Long) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit
) {
    val colors = LocalMoneyColors.current
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, cell.year)
        set(Calendar.MONTH, cell.monthIndex)
        set(Calendar.DAY_OF_MONTH, cell.dayOfMonth)
    }
    val dowStr = SimpleDateFormat("EEE", Locale.ENGLISH).format(cal.time)
    val badgeColor = when (cell.dayOfWeek) {
        Calendar.SUNDAY -> CalendarSunRed
        Calendar.SATURDAY -> CalendarSatBlue
        else -> Color(0xFF7B7B7B)
    }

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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(Locale.ENGLISH, "%02d", cell.dayOfMonth),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(badgeColor)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(text = dowStr, fontSize = 10.sp, color = Color.White)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = String.format(Locale.ENGLISH, "%02d.%d", cell.monthIndex + 1, cell.year),
                        fontSize = 11.sp,
                        color = colors.textMedium
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            onDismiss()
                            onAddTransactionForDay(cal.timeInMillis)
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add", tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.textMedium, modifier = Modifier.size(18.dp))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = MainViewModel.formatMoney(cell.income, settings),
                        fontSize = 12.sp,
                        color = colors.incomeColor,
                        modifier = Modifier.padding(end = 14.dp)
                    )
                    Text(
                        text = MainViewModel.formatMoney(cell.expense, settings),
                        fontSize = 12.sp,
                        color = colors.expenseColor
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

                if (cell.transactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "No data available.", fontSize = 13.sp, color = colors.textLight)
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(cell.transactions, key = { it.transaction.id }) { item ->
                            TransactionListRow(
                                item = item,
                                settings = settings,
                                isSelected = false,
                                onClick = {
                                    onDismiss()
                                    onEditTransaction(item)
                                },
                                onLongClick = {}
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        }
                    }
                }
            }
        }
    }
}
