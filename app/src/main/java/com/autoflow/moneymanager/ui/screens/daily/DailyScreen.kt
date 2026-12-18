package com.autoflow.moneymanager.ui.screens.daily

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.components.EmptyDataPlaceholder
import com.autoflow.moneymanager.ui.model.DayTransactionGroup
import com.autoflow.moneymanager.ui.theme.CalendarSatBlue
import com.autoflow.moneymanager.ui.theme.CalendarSunRed
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DailyScreen(
    dailyGroups: List<DayTransactionGroup>,
    settings: AppSettings,
    multiSelectIds: Set<Long>,
    onTransactionClick: (TransactionWithDetails) -> Unit,
    onTransactionLongClick: (TransactionWithDetails) -> Unit,
    onDateHeaderClick: (DayTransactionGroup) -> Unit = {},
    onDateHeaderLongClick: (DayTransactionGroup) -> Unit = {},
    modifier: Modifier = Modifier,
    pendingSmsCount: Int = 0,
    onOpenPendingReviews: () -> Unit = {}
) {
    val colors = LocalMoneyColors.current
    Column(modifier = modifier.fillMaxSize().background(colors.canvasBg)) {
        AnimatedVisibility(visible = pendingSmsCount > 0) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.accent.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenPendingReviews)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$pendingSmsCount Pending SMS Review${if (pendingSmsCount > 1) "s" else ""} — Tap to categorize",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
            }
        }

        if (dailyGroups.isEmpty()) {
            EmptyDataPlaceholder(
                message = "No data available.",
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.canvasBg),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(dailyGroups, key = { it.dayKey }) { group ->
                    Column(modifier = Modifier.animateItem()) {
                        DayGroupSection(
                            group = group,
                            settings = settings,
                            multiSelectIds = multiSelectIds,
                            onTransactionClick = onTransactionClick,
                            onTransactionLongClick = onTransactionLongClick,
                            onDateHeaderClick = onDateHeaderClick,
                            onDateHeaderLongClick = onDateHeaderLongClick
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayGroupSection(
    group: DayTransactionGroup,
    settings: AppSettings,
    multiSelectIds: Set<Long>,
    onTransactionClick: (TransactionWithDetails) -> Unit,
    onTransactionLongClick: (TransactionWithDetails) -> Unit,
    onDateHeaderClick: ((DayTransactionGroup) -> Unit)? = null,
    onDateHeaderLongClick: ((DayTransactionGroup) -> Unit)? = null
) {
    val colors = LocalMoneyColors.current
    val badgeColor = when (group.dayOfWeekInt) {
        Calendar.SUNDAY -> Color(0xFFEF6C62)
        Calendar.SATURDAY -> Color(0xFF4BA2E8)
        else -> Color(0xFF7B7B7B)
    }
    val isDateAllSelected = onDateHeaderLongClick != null &&
        group.transactions.isNotEmpty() &&
        group.transactions.all { it.transaction.id in multiSelectIds }
    val headerBg by animateColorAsState(
        targetValue = if (isDateAllSelected) {
            if (colors.isDark) Color(0xFF2B314E) else Color(0xFFEAEAF5)
        } else {
            colors.surfaceBg
        },
        animationSpec = MoneyMotion.TweenColor220,
        label = "DayHeaderSelectBg"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceBg)
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .then(
                    if (onDateHeaderClick != null || onDateHeaderLongClick != null) {
                        Modifier.combinedClickable(
                            onClick = { onDateHeaderClick?.invoke(group) },
                            onLongClick = { onDateHeaderLongClick?.invoke(group) }
                        )
                    } else Modifier
                )
                .height(31.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = group.dayNumber,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(badgeColor)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = group.dayOfWeekShort,
                    fontSize = 9.5.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 11.sp
                )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = group.yearMonthText,
                fontSize = 10.sp,
                color = colors.textLight
            )

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = MainViewModel.formatMoney(group.totalIncome, settings),
                fontSize = 11.5.sp,
                color = colors.incomeColor,
                modifier = Modifier.padding(end = 14.dp)
            )
            Text(
                text = MainViewModel.formatMoney(group.totalExpense, settings),
                fontSize = 11.5.sp,
                color = colors.expenseColor
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)

        group.transactions.forEachIndexed { idx, item ->
            TransactionListRow(
                item = item,
                settings = settings,
                isSelected = item.transaction.id in multiSelectIds,
                onClick = { onTransactionClick(item) },
                onLongClick = { onTransactionLongClick(item) }
            )
            if (idx < group.transactions.lastIndex) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionListRow(
    item: TransactionWithDetails,
    settings: AppSettings,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    showFullDate: Boolean = false
) {
    val colors = LocalMoneyColors.current
    val tx = item.transaction
    val timeFmt = SimpleDateFormat(if (showFullDate) "EEE, dd/MM/yy hh:mm a" else "hh:mm a", Locale.ENGLISH)

    val amountColor = when (tx.type) {
        TransactionType.INCOME -> colors.incomeColor
        TransactionType.EXPENSE -> colors.expenseColor
        TransactionType.TRANSFER -> colors.textMedium
    }

    val categoryTitle = when (tx.type) {
        TransactionType.TRANSFER -> "Transfer"
        else -> {
            val cat = item.category
            if (cat != null) {
                listOf(cat.icon, cat.name).filter { it.isNotBlank() }.joinToString(" ")
            } else "Other"
        }
    }

    val accountLine = when (tx.type) {
        TransactionType.TRANSFER -> "${item.account?.name ?: ""} → ${item.toAccount?.name ?: ""}"
        else -> item.account?.name ?: ""
    }

    val primaryText = when {
        tx.note.isNotBlank() -> tx.note
        !tx.subcategoryName.isNullOrBlank() -> tx.subcategoryName
        tx.description.isNotBlank() -> tx.description
        else -> item.category?.name ?: "Transaction"
    }

    val metaParts = buildList {
        if (accountLine.isNotBlank()) add(accountLine)
        if (settings.showTimeInList) add(timeFmt.format(Date(tx.timestamp)))
        if (tx.tags.isNotBlank()) {
            val firstTag = tx.tags.split(",").map { it.trim() }.firstOrNull { it.isNotEmpty() }
            if (firstTag != null) add("#$firstTag")
        }
    }

    val rowBg by animateColorAsState(
        targetValue = if (isSelected) {
            if (colors.isDark) Color(0xFF2B314E) else Color(0xFFEAEAF5)
        } else {
            colors.surfaceBg
        },
        animationSpec = MoneyMotion.TweenColor220,
        label = "TxRowSelectBg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.width(98.dp).padding(end = 6.dp)) {
            Text(
                text = categoryTitle,
                fontSize = 12.sp,
                color = colors.textMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!tx.subcategoryName.isNullOrBlank()) {
                Text(
                    text = tx.subcategoryName,
                    fontSize = 11.sp,
                    color = colors.textLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = primaryText,
                    fontSize = 14.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (tx.isBookmarked) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (!tx.photoUri.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        tint = colors.textLight,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString("  •  "),
                    fontSize = 11.sp,
                    color = colors.textLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = MainViewModel.formatMoney(tx.amount, settings),
                fontSize = 14.sp,
                color = amountColor,
                fontWeight = FontWeight.Normal,
                maxLines = 1
            )
            if (tx.type == TransactionType.TRANSFER && tx.feeAmount > 0.0) {
                Text(
                    text = "Fee ${MainViewModel.formatMoney(tx.feeAmount, settings)}",
                    fontSize = 10.sp,
                    color = colors.expenseColor,
                    maxLines = 1
                )
            }
        }
    }
}
