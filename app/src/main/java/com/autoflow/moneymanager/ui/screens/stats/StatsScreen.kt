package com.autoflow.moneymanager.ui.screens.stats

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.components.EmptyDataPlaceholder
import com.autoflow.moneymanager.ui.model.CategoryBreakdown
import com.autoflow.moneymanager.ui.model.DayTransactionGroup
import com.autoflow.moneymanager.ui.model.StatsPeriodMode
import com.autoflow.moneymanager.ui.screens.daily.DayGroupSection
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.PeriodSlideContainer
import com.autoflow.moneymanager.ui.theme.PeriodSlideKey
import com.autoflow.moneymanager.ui.theme.SlidingTabUnderline
import com.autoflow.moneymanager.ui.theme.pressBounce
import com.autoflow.moneymanager.ui.theme.rememberActiveSnapshot
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val STATS_PIE_PALETTE = listOf(
    Color(0xFFFF6B6B), // Coral Red
    Color(0xFFFF9F43), // Warm Orange
    Color(0xFFFDCB47), // Amber Gold
    Color(0xFFF2DE24), // Bright Yellow
    Color(0xFFB5E628), // Lime
    Color(0xFF63D95B), // Fresh Green
    Color(0xFF56E0B8), // Aqua Mint
    Color(0xFF47C7E8), // Cyan
    Color(0xFF54A0FF), // Sky Blue
    Color(0xFF7B74FF), // Indigo
    Color(0xFFB474FF), // Lavender
    Color(0xFFF36BE0)  // Pink
)

private fun sliceColorForRank(index: Int): Color =
    STATS_PIE_PALETTE[index % STATS_PIE_PALETTE.size]

@Composable
fun StatsScreen(
    periodLabel: String,
    periodOrderKey: PeriodSlideKey,
    periodMode: StatsPeriodMode,
    selectedType: TransactionType,
    totalIncome: Double,
    totalExpense: Double,
    breakdown: List<CategoryBreakdown>,
    allTransactions: List<TransactionWithDetails>,
    selectedYear: Int,
    settings: AppSettings,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onTitleClick: () -> Unit,
    onSelectPeriodMode: (StatsPeriodMode) -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    var showModeMenu by remember { mutableStateOf(false) }
    var detailCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var detailColor by remember { mutableStateOf(STATS_PIE_PALETTE.first()) }

    BackHandler(enabled = detailCategory != null) {
        detailCategory = null
    }

    AnimatedContent(
        targetState = detailCategory,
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
        label = "StatsDetailNav"
    ) { activeDetail ->
        if (activeDetail != null) {
            val activeIdx = breakdown.indexOfFirst { it.category.id == activeDetail.id }
            val currentBreakdown = if (activeIdx >= 0) breakdown[activeIdx] else null
            val trendColor = if (activeIdx >= 0) sliceColorForRank(activeIdx) else detailColor

            StatsCategoryDetailScreen(
                category = currentBreakdown?.category ?: activeDetail,
                transactions = currentBreakdown?.transactions ?: emptyList(),
                totalAmount = currentBreakdown?.amount ?: 0.0,
                periodLabel = periodLabel,
                periodOrderKey = periodOrderKey.copy(sub = 0),
                periodMode = periodMode,
                selectedType = selectedType,
                selectedYear = selectedYear,
                allTransactions = allTransactions,
                chartColor = trendColor,
                settings = settings,
                onBack = { detailCategory = null },
                onPrevPeriod = onPrevPeriod,
                onNextPeriod = onNextPeriod,
                onEditTransaction = onEditTransaction
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvasBg)
            ) {
                // 44dp Top Bar matching apkm_06_stats.png
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.headerBg)
                        .statusBarsPadding()
                        .height(44.dp)
                        .padding(start = 6.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevPeriod, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous", tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                    }
                    AnimatedContent(
                        targetState = periodLabel,
                        transitionSpec = {
                            fadeIn(MoneyMotion.Tween180).togetherWith(fadeOut(MoneyMotion.Tween140))
                        },
                        label = "StatsPeriodTitle"
                    ) { lbl ->
                        Text(
                            text = lbl,
                            fontSize = 16.sp,
                            color = colors.textPrimary,
                            modifier = Modifier
                                .clickable(onClick = onTitleClick)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = onNextPeriod, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Box {
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .pressBounce(0.96f)
                                .clip(RoundedCornerShape(6.dp))
                                .border(0.8.dp, colors.textStrong.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .clickable { showModeMenu = true }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = periodMode.label,
                                fontSize = 13.sp,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showModeMenu,
                            onDismissRequest = { showModeMenu = false },
                            modifier = Modifier.background(colors.surfaceBg)
                        ) {
                            StatsPeriodMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label,
                                            color = if (mode == periodMode) colors.accent else colors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        onSelectPeriodMode(mode)
                                        showModeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 2-Tab Bar: Income | Expenses (matching apkm_06_stats.png)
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
                        val hasTotals = totalIncome > 0.0 || totalExpense > 0.0
                        val incLabel = if (hasTotals) "Income ${MainViewModel.formatMoney(totalIncome, settings)}" else "Income"
                        val expLabel = if (hasTotals) "Expenses ${MainViewModel.formatMoney(totalExpense, settings)}" else "Expenses"

                        listOf(
                            TransactionType.INCOME to incLabel,
                            TransactionType.EXPENSE to expLabel
                        ).forEach { (typeOpt, label) ->
                            val isSel = selectedType == typeOpt
                            val textColor by animateColorAsState(
                                targetValue = if (isSel) colors.textPrimary else colors.textLight,
                                animationSpec = MoneyMotion.TweenColor220,
                                label = "StatsTabTextColor"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { onSelectType(typeOpt) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    color = textColor,
                                    fontWeight = if (isSel) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    SlidingTabUnderline(
                        tabCount = 2,
                        selectedIndex = if (selectedType == TransactionType.INCOME) 0 else 1,
                        indicatorColor = colors.accent,
                        indicatorHeight = 2.5.dp
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }

                PeriodSlideContainer(
                    targetKey = periodOrderKey,
                    onSwipeLeft = onNextPeriod,
                    onSwipeRight = onPrevPeriod,
                    modifier = Modifier.weight(1f)
                ) { renderedKey ->
                    val snapBreakdown = rememberActiveSnapshot(renderedKey == periodOrderKey, breakdown)
                    if (snapBreakdown.isEmpty()) {
                        EmptyDataPlaceholder(
                            message = "No data available.",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.canvasBg),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.surfaceBg)
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    StatsPieChart(
                                        items = snapBreakdown,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(276.dp)
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                            }

                            items(snapBreakdown.indices.toList(), key = { snapBreakdown[it].category.id }) { idx ->
                                val row = snapBreakdown[idx]
                                val rowColor = sliceColorForRank(idx)
                                Column(modifier = Modifier.animateItem()) {
                                    StatsCategoryRow(
                                        item = row,
                                        badgeColor = rowColor,
                                        settings = settings,
                                        onClick = {
                                            detailColor = rowColor
                                            detailCategory = row.category
                                        }
                                    )
                                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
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
private fun StatsPieChart(
    items: List<CategoryBreakdown>,
    modifier: Modifier = Modifier
) {
    val total = items.sumOf { it.amount }
    val colors = LocalMoneyColors.current
    val surfaceColor = colors.surfaceBg
    val labelTextColor = colors.textPrimary.toArgb()
    val pctTextColor = colors.textMedium.toArgb()

    val sweepAnim = remember { Animatable(0f) }
    val pieKey = remember(items) { items.map { it.category.id to it.amount } }
    LaunchedEffect(pieKey) {
        sweepAnim.snapTo(0f)
        sweepAnim.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
    }

    val sweepFactor = sweepAnim.value
    val labelAlpha = ((sweepFactor - 0.65f) / 0.35f).coerceIn(0f, 1f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (total <= 0.0) return@Canvas
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = (size.minDimension * 0.27f).coerceAtLeast(44f)
            val diameter = radius * 2f
            val topLeft = Offset(cx - radius, cy - radius)
            val arcSize = Size(diameter, diameter)

            data class LabelAnchor(
                val item: CategoryBreakdown,
                val color: Color,
                val edgeX: Float,
                val edgeY: Float,
                val elbowX: Float,
                val elbowY: Float,
                var labelY: Float,
                val isRight: Boolean
            )

            val rightAnchors = mutableListOf<LabelAnchor>()
            val leftAnchors = mutableListOf<LabelAnchor>()

            val visibleTotalSweep = 360f * sweepFactor
            var startAngle = -90f
            var relStart = 0f
            items.forEachIndexed { idx, item ->
                val sweep = ((item.amount / total) * 360.0).toFloat()
                if (sweep > 0f) {
                    val sliceColor = sliceColorForRank(idx)
                    val drawnSweep = (visibleTotalSweep - relStart).coerceIn(0f, sweep)
                    if (drawnSweep > 0f) {
                        drawArc(
                            color = sliceColor,
                            startAngle = startAngle,
                            sweepAngle = drawnSweep,
                            useCenter = true,
                            topLeft = topLeft,
                            size = arcSize
                        )
                        if (items.size > 1) {
                            drawArc(
                                color = surfaceColor,
                                startAngle = startAngle,
                                sweepAngle = drawnSweep,
                                useCenter = true,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 3.0f)
                            )
                        }
                    }

                    if (item.percentage >= 1.5 && (rightAnchors.size + leftAnchors.size) < 9) {
                        val midRad = Math.toRadians((startAngle + sweep / 2f).toDouble())
                        val cosA = cos(midRad).toFloat()
                        val sinA = sin(midRad).toFloat()
                        val edgeX = cx + radius * cosA
                        val edgeY = cy + radius * sinA
                        val elbowDist = radius + 12.dp.toPx()
                        val elbowX = cx + elbowDist * cosA
                        val elbowY = cy + elbowDist * sinA
                        val isRight = cosA >= 0f
                        val anchor = LabelAnchor(item, sliceColor, edgeX, edgeY, elbowX, elbowY, elbowY, isRight)
                        if (isRight) rightAnchors.add(anchor) else leftAnchors.add(anchor)
                    }
                    startAngle += sweep
                    relStart += sweep
                }
            }

            if (labelAlpha <= 0f) return@Canvas

            fun relaxLabels(anchors: MutableList<LabelAnchor>) {
                val minY = 20.dp.toPx()
                val maxY = size.height - 18.dp.toPx()
                val minGap = 25.dp.toPx()
                if (anchors.isEmpty()) return

                // Drop smallest-percentage items on this side if height cannot accommodate all without overlap
                val maxCapacity = ((maxY - minY) / minGap).toInt().coerceAtLeast(1) + 1
                while (anchors.size > maxCapacity) {
                    val smallestIdx = anchors.indices.minByOrNull { anchors[it].item.percentage } ?: break
                    anchors.removeAt(smallestIdx)
                }
                if (anchors.size <= 1) return

                anchors.sortBy { it.labelY }
                for (i in 1 until anchors.size) {
                    if (anchors[i].labelY - anchors[i - 1].labelY < minGap) {
                        anchors[i].labelY = anchors[i - 1].labelY + minGap
                    }
                }
                if (anchors.last().labelY > maxY) {
                    anchors.last().labelY = maxY
                    for (i in anchors.lastIndex - 1 downTo 0) {
                        if (anchors[i + 1].labelY - anchors[i].labelY < minGap) {
                            anchors[i].labelY = anchors[i + 1].labelY - minGap
                        }
                    }
                }
                if (anchors.first().labelY < minY) {
                    anchors.first().labelY = minY
                    for (i in 1 until anchors.size) {
                        if (anchors[i].labelY - anchors[i - 1].labelY < minGap) {
                            anchors[i].labelY = (anchors[i - 1].labelY + minGap).coerceAtMost(maxY)
                        }
                    }
                }
            }

            relaxLabels(rightAnchors)
            relaxLabels(leftAnchors)

            val alphaInt = (labelAlpha * 255).roundToInt().coerceIn(0, 255)
            val titlePaint = android.text.TextPaint().apply {
                isAntiAlias = true
                textSize = 10.5.sp.toPx()
                color = labelTextColor
                alpha = alphaInt
                isFakeBoldText = true
            }
            val pctPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = 9.5.sp.toPx()
                color = pctTextColor
                alpha = alphaInt
            }

            val edgePadding = 8.dp.toPx()
            val outerRing = radius + 22.dp.toPx()
            (rightAnchors + leftAnchors).forEach { a ->
                // Curve label horizontally around outer ring matching Realbyte Highcharts layout
                val normDy = ((a.labelY - cy) / outerRing).coerceIn(-0.96f, 0.96f)
                val ringOffset = sqrt((1f - normDy * normDy).coerceAtLeast(0.06f)) * outerRing
                val endX = if (a.isRight) {
                    max(a.elbowX + 10.dp.toPx(), cx + ringOffset)
                } else {
                    minOf(a.elbowX - 10.dp.toPx(), cx - ringOffset)
                }

                val path = Path().apply {
                    moveTo(a.edgeX, a.edgeY)
                    quadraticTo(a.elbowX, a.labelY, endX, a.labelY)
                }
                drawPath(
                    path = path,
                    color = a.color.copy(alpha = labelAlpha),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val align = if (a.isRight) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT
                titlePaint.textAlign = align
                pctPaint.textAlign = align
                val textX = if (a.isRight) endX + 4.dp.toPx() else endX - 4.dp.toPx()
                val maxLabelWidth = if (a.isRight) {
                    (size.width - textX - edgePadding).coerceAtLeast(36f)
                } else {
                    (textX - edgePadding).coerceAtLeast(36f)
                }
                val shortName = android.text.TextUtils.ellipsize(
                    a.item.category.name,
                    titlePaint,
                    maxLabelWidth,
                    android.text.TextUtils.TruncateAt.END
                ).toString()
                val pctStr = String.format(Locale.ENGLISH, "%.1f %%", a.item.percentage)

                drawContext.canvas.nativeCanvas.drawText(shortName, textX, a.labelY - 2.dp.toPx(), titlePaint)
                drawContext.canvas.nativeCanvas.drawText(pctStr, textX, a.labelY + 10.dp.toPx(), pctPaint)
            }
        }
    }
}

@Composable
private fun StatsCategoryRow(
    item: CategoryBreakdown,
    badgeColor: Color,
    settings: AppSettings,
    onClick: () -> Unit
) {
    val colors = LocalMoneyColors.current
    val pctText = "${item.percentage.roundToInt()}%"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .pressBounce(0.98f)
            .background(colors.surfaceBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = pctText,
                fontSize = 11.sp,
                color = Color.White,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = listOf(item.category.icon, item.category.name).filter { it.isNotBlank() }.joinToString(" "),
            fontSize = 14.sp,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = MainViewModel.formatMoney(item.amount, settings),
            fontSize = 14.sp,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun StatsCategoryDetailScreen(
    category: CategoryEntity,
    transactions: List<TransactionWithDetails>,
    totalAmount: Double,
    periodLabel: String,
    periodOrderKey: PeriodSlideKey,
    periodMode: StatsPeriodMode,
    selectedType: TransactionType,
    selectedYear: Int,
    allTransactions: List<TransactionWithDetails>,
    chartColor: Color,
    settings: AppSettings,
    onBack: () -> Unit,
    onPrevPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current

    val monthlyTotals = remember(allTransactions, category.id, selectedYear, selectedType, settings.monthStartDay) {
        val buckets = DoubleArray(12)
        val monthBounds = List(12) { m ->
            val mc = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.YEAR, selectedYear)
                set(Calendar.MONTH, m)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            MainViewModel.getBillingPeriodBounds(mc, settings.monthStartDay)
        }
        val prevDecBound = if (settings.monthStartDay > 1) {
            val pc = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.YEAR, selectedYear - 1)
                set(Calendar.MONTH, Calendar.DECEMBER)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            MainViewModel.getBillingPeriodBounds(pc, settings.monthStartDay)
        } else null
        val txCal = Calendar.getInstance()
        allTransactions.forEach { item ->
            val tx = item.transaction
            if (tx.isConfirmed && tx.type == selectedType && tx.categoryId == category.id) {
                val m = monthBounds.indexOfFirst { (s, e) -> tx.timestamp in s..e }
                if (m in 0..11) {
                    buckets[m] += tx.amount
                } else if (prevDecBound != null && tx.timestamp in prevDecBound.first..prevDecBound.second) {
                    txCal.timeInMillis = tx.timestamp
                    if (txCal.get(Calendar.YEAR) == selectedYear) {
                        buckets[0] += tx.amount
                    }
                }
            }
        }
        buckets.toList()
    }

    val dayGroups = remember(transactions) {
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        val dayNumFmt = SimpleDateFormat("dd", Locale.ENGLISH)
        val dowFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val ymFmt = SimpleDateFormat("MM.yyyy", Locale.ENGLISH)
        val cal = Calendar.getInstance()

        transactions
            .sortedByDescending { it.transaction.timestamp }
            .groupBy { dayKeyFmt.format(Date(it.transaction.timestamp)) }
            .entries
            .map { (key, list) ->
                val firstTs = list.first().transaction.timestamp
                cal.timeInMillis = firstTs
                DayTransactionGroup(
                    dayKey = key,
                    dayNumber = dayNumFmt.format(Date(firstTs)),
                    dayOfWeekShort = dowFmt.format(Date(firstTs)),
                    dayOfWeekInt = cal.get(Calendar.DAY_OF_WEEK),
                    yearMonthText = ymFmt.format(Date(firstTs)),
                    dayTimestamp = firstTs,
                    totalIncome = list.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount },
                    totalExpense = list.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount },
                    transactions = list
                )
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
    ) {
        // Top Bar: <- Category   < 2026 >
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
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = listOf(category.icon, category.name).filter { it.isNotBlank() }.joinToString(" "),
                fontSize = 16.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onPrevPeriod, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            AnimatedContent(
                targetState = periodLabel,
                transitionSpec = {
                    fadeIn(MoneyMotion.Tween180).togetherWith(fadeOut(MoneyMotion.Tween140))
                },
                label = "StatsDetailPeriodTitle"
            ) { lbl ->
                Text(
                    text = lbl,
                    fontSize = 14.sp,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            IconButton(onClick = onNextPeriod, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

        PeriodSlideContainer(
            targetKey = periodOrderKey,
            onSwipeLeft = onNextPeriod,
            onSwipeRight = onPrevPeriod,
            modifier = Modifier.weight(1f)
        ) { renderedKey ->
            val isActive = renderedKey == periodOrderKey
            val snapTotal = rememberActiveSnapshot(isActive, totalAmount)
            val snapMonthlyTotals = rememberActiveSnapshot(isActive, monthlyTotals)
            val snapDayGroups = rememberActiveSnapshot(isActive, dayGroups)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvasBg),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceBg)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "${periodMode.label} ${if (selectedType == TransactionType.INCOME) "Income" else "Expenses"}",
                            fontSize = 12.sp,
                            color = colors.textLight
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = MainViewModel.formatMoney(snapTotal, settings),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CategoryMonthlyLineChart(
                            monthlyValues = snapMonthlyTotals,
                            lineColor = chartColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (snapDayGroups.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No transactions in this period.",
                                fontSize = 14.sp,
                                color = colors.textLight
                            )
                        }
                    }
                } else {
                    items(snapDayGroups, key = { it.dayKey }) { group ->
                        Column(modifier = Modifier.animateItem()) {
                            DayGroupSection(
                                group = group,
                                settings = settings,
                                multiSelectIds = emptySet(),
                                onTransactionClick = onEditTransaction,
                                onTransactionLongClick = {}
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryMonthlyLineChart(
    monthlyValues: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    val gridColor = colors.borderSub
    val axisColor = colors.textLight.toArgb()
    val monthLabels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    val drawProgress = remember { Animatable(0f) }
    val pathMeasure = remember { PathMeasure() }
    LaunchedEffect(monthlyValues) {
        drawProgress.snapTo(0f)
        drawProgress.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
    }
    val animProgress = drawProgress.value

    Canvas(modifier = modifier) {
        val leftPad = 34.dp.toPx()
        val rightPad = 10.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = 22.dp.toPx()

        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(40f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(40f)

        val rawMax = monthlyValues.maxOrNull() ?: 0.0
        val step = computeNiceStep(rawMax / 3.0)
        val yMax = (step * 3.0).coerceAtLeast(3.0)

        val axisPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = 9.5.sp.toPx()
            color = axisColor
            textAlign = android.graphics.Paint.Align.RIGHT
        }
        val monthPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = 9.sp.toPx()
            color = axisColor
            textAlign = android.graphics.Paint.Align.CENTER
        }

        // 4 horizontal grid lines: 0, 1*step, 2*step, 3*step
        for (tick in 0..3) {
            val tickVal = tick * step
            val y = topPad + chartH - ((tickVal / yMax).toFloat() * chartH)
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(leftPad + chartW, y),
                strokeWidth = 1f,
                pathEffect = if (tick == 0) null else PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            )
            drawContext.canvas.nativeCanvas.drawText(
                formatCompactAxis(tickVal),
                leftPad - 6.dp.toPx(),
                y + 3.dp.toPx(),
                axisPaint
            )
        }

        val pts = (0 until 12).map { i ->
            val x = leftPad + (chartW * (i / 11f))
            val v = monthlyValues.getOrElse(i) { 0.0 }
            val y = topPad + chartH - ((v / yMax).toFloat().coerceIn(0f, 1f) * chartH)
            Offset(x, y)
        }

        // Progressive trend line draw from Jan -> Dec
        val fullPath = Path().apply {
            pts.forEachIndexed { idx, pt ->
                if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
        }
        pathMeasure.setPath(fullPath, forceClosed = false)
        val segPath = Path()
        val targetLen = pathMeasure.length * animProgress
        if (targetLen > 0f) {
            pathMeasure.getSegment(0f, targetLen, segPath, startWithMoveTo = true)
            drawPath(
                path = segPath,
                color = lineColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Month labels & staggered data point dots
        pts.forEachIndexed { idx, pt ->
            val dotScale = ((animProgress - (idx / 11f) * 0.85f) / 0.15f).coerceIn(0f, 1f)
            if (dotScale > 0f) {
                drawCircle(color = Color.White, radius = 3.8.dp.toPx() * dotScale, center = pt)
                drawCircle(color = lineColor, radius = 2.8.dp.toPx() * dotScale, center = pt)
            }
            drawContext.canvas.nativeCanvas.drawText(
                monthLabels[idx],
                pt.x,
                topPad + chartH + 15.dp.toPx(),
                monthPaint
            )
        }
    }
}

private fun computeNiceStep(rawStep: Double): Double {
    if (rawStep <= 0.0) return 1000.0
    val mag = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(rawStep)))
    val norm = rawStep / mag
    val niceNorm = when {
        norm <= 1.0 -> 1.0
        norm <= 2.0 -> 2.0
        norm <= 5.0 -> 5.0
        else -> 10.0
    }
    return ceil(niceNorm * mag)
}

private fun formatCompactAxis(value: Double): String {
    return when {
        value <= 0.0 -> "0"
        value >= 1_000_000.0 -> {
            val m = value / 1_000_000.0
            if (m % 1.0 == 0.0) "${m.toInt()}M" else String.format(Locale.ENGLISH, "%.1fM", m)
        }
        value >= 1_000.0 -> {
            val k = value / 1_000.0
            if (k % 1.0 == 0.0) "${k.toInt()}k" else String.format(Locale.ENGLISH, "%.1fk", k)
        }
        else -> value.roundToInt().toString()
    }
}
