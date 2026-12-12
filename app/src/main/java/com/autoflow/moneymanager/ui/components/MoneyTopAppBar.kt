package com.autoflow.moneymanager.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.ui.model.BottomNavTab
import com.autoflow.moneymanager.ui.model.PeriodSummary
import com.autoflow.moneymanager.ui.model.TransSubTab
import com.autoflow.moneymanager.ui.theme.HeaderSelectionPurple
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.SlidingTabUnderline
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel

@Composable
fun MoneyBottomNavBar(
    selectedTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.navBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val tint by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.iconMuted,
                    animationSpec = MoneyMotion.TweenColor220,
                    label = "BottomNavTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.12f else 1.0f,
                    animationSpec = MoneyMotion.SnapFloat,
                    label = "BottomNavScale"
                )
                val icon: ImageVector = when (tab) {
                    BottomNavTab.TRANS -> Icons.Outlined.Book
                    BottomNavTab.STATS -> Icons.Outlined.BarChart
                    BottomNavTab.ACCOUNTS -> Icons.Outlined.Layers
                    BottomNavTab.MORE -> Icons.Outlined.MoreHoriz
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectTab(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun TransTopBar(
    periodTitle: String,
    isFilterActive: Boolean,
    multiSelectCount: Int,
    isAllSelected: Boolean = false,
    showSelectAllAction: Boolean = false,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onTitleClick: () -> Unit,
    onBookmarksClick: () -> Unit,
    onSearchClick: () -> Unit,
    onFilterClick: () -> Unit,
    onSelectAll: () -> Unit = {},
    onClearMultiSelect: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val colors = LocalMoneyColors.current
    AnimatedContent(
        targetState = multiSelectCount > 0,
        transitionSpec = {
            (fadeIn(MoneyMotion.Tween180) + slideInVertically(MoneyMotion.SnapInt) { -it / 4 })
                .togetherWith(fadeOut(MoneyMotion.Tween140))
        },
        label = "TransTopBarMode"
    ) { isMultiSelect ->
        if (isMultiSelect) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HeaderSelectionPurple)
                    .statusBarsPadding()
                    .height(44.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClearMultiSelect, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Text(
                    text = "Selected ($multiSelectCount)",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(onClick = onSelectAll)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DoneAll,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isAllSelected) "Deselect all" else "Select all",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDeleteSelected, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.headerBg)
                    .statusBarsPadding()
                    .height(44.dp)
                    .padding(start = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevPeriod, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                AnimatedContent(
                    targetState = periodTitle,
                    transitionSpec = {
                        fadeIn(MoneyMotion.Tween180).togetherWith(fadeOut(MoneyMotion.Tween140))
                    },
                    label = "TransPeriodTitle"
                ) { title ->
                    Text(
                        text = title,
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier
                            .clickable(onClick = onTitleClick)
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
                IconButton(onClick = onNextPeriod, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (showSelectAllAction) {
                    IconButton(onClick = onSelectAll, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.SelectAll,
                            contentDescription = "Select all",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                IconButton(onClick = onBookmarksClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.StarBorder,
                        contentDescription = "Bookmarks",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onSearchClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box {
                    IconButton(onClick = onFilterClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Filter",
                            tint = if (isFilterActive) colors.accent else colors.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    if (isFilterActive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TransSubTabBar(
    selectedTab: TransSubTab,
    onSelectTab: (TransSubTab) -> Unit
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.headerBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(37.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransSubTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colors.textPrimary else colors.textLight,
                    animationSpec = MoneyMotion.TweenColor220,
                    label = "TransSubTabTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        SlidingTabUnderline(
            tabCount = TransSubTab.entries.size,
            selectedIndex = selectedTab.ordinal,
            indicatorColor = colors.accent,
            indicatorHeight = 2.5.dp
        )
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
    }
}

@Composable
fun PeriodSummaryBar(
    summary: PeriodSummary,
    settings: AppSettings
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
                .height(46.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryStatCell(
                label = "Income",
                amountText = MainViewModel.formatPlainAmount(summary.income, settings.decimalPlaces),
                valueColor = colors.incomeColor,
                modifier = Modifier.weight(1f)
            )
            SummaryStatCell(
                label = "Expenses",
                amountText = MainViewModel.formatPlainAmount(summary.expense, settings.decimalPlaces),
                valueColor = colors.expenseColor,
                modifier = Modifier.weight(1f)
            )
            SummaryStatCell(
                label = "Total",
                amountText = MainViewModel.formatPlainAmount(summary.total, settings.decimalPlaces),
                valueColor = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
    }
}

@Composable
fun SummaryStatCell(
    label: String,
    amountText: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.textStrong,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(1.dp))
        AnimatedContent(
            targetState = amountText,
            transitionSpec = {
                (fadeIn(MoneyMotion.Tween180) + slideInVertically(MoneyMotion.SnapInt) { it / 6 })
                    .togetherWith(fadeOut(MoneyMotion.Tween140))
            },
            label = "SummaryStatValue"
        ) { txt ->
            Text(
                text = txt,
                fontSize = 13.sp,
                color = valueColor,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun EmptyDataPlaceholder(
    message: String = "No data available.",
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.canvasBg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(bottom = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ReceiptLong,
                contentDescription = null,
                tint = colors.borderMain,
                modifier = Modifier.size(52.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                fontSize = 14.sp,
                color = Color(0xFFB5B5BC)
            )
        }
    }
}

@Composable
fun OutlinedPillBadge(
    text: String,
    borderColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .border(0.8.dp, borderColor, RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
