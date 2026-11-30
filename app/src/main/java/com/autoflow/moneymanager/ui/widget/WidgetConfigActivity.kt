package com.autoflow.moneymanager.ui.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.R
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyManagerTheme

class WidgetConfigActivity : ComponentActivity() {

    private enum class WidgetKind {
        QUICK_ADD,
        PULSE_SUMMARY,
        ACCOUNTS,
        RECENT_FEED
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val mgr = AppWidgetManager.getInstance(this)
        val providerClass = mgr?.getAppWidgetInfo(appWidgetId)?.provider?.className.orEmpty()
        val widgetKind = when {
            providerClass.contains("QuickAddWidgetProvider") -> WidgetKind.QUICK_ADD
            providerClass.contains("PulseSummaryWidgetProvider") -> WidgetKind.PULSE_SUMMARY
            providerClass.contains("AccountsWidgetProvider") -> WidgetKind.ACCOUNTS
            else -> WidgetKind.RECENT_FEED
        }

        val app = application as MoneyManagerApp
        val initialConfig = WidgetConfigPrefs.load(this, appWidgetId)

        setContent {
            val settings by app.settingsManager.settings.collectAsState()
            val accounts by app.repository.allAccounts.collectAsState(initial = emptyList())

            MoneyManagerTheme(
                darkTheme = settings.darkMode,
                themeAccentName = settings.themeColor,
                invertColors = settings.invertColors
            ) {
                WidgetConfigScreen(
                    kind = widgetKind,
                    initialConfig = initialConfig,
                    accounts = accounts,
                    appDarkDefault = settings.darkMode,
                    onCancel = { finish() },
                    onSave = { updatedConfig ->
                        WidgetConfigPrefs.save(this, appWidgetId, updatedConfig)
                        if (mgr != null) {
                            when (widgetKind) {
                                WidgetKind.QUICK_ADD -> QuickAddWidgetProvider.updateWidgets(this, mgr, intArrayOf(appWidgetId))
                                WidgetKind.PULSE_SUMMARY -> PulseSummaryWidgetProvider.updateWidgets(this, mgr, intArrayOf(appWidgetId))
                                WidgetKind.ACCOUNTS -> {
                                    AccountsWidgetProvider.updateWidgets(this, mgr, intArrayOf(appWidgetId))
                                    mgr.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list_view)
                                }
                                WidgetKind.RECENT_FEED -> {
                                    RecentFeedWidgetProvider.updateWidgets(this, mgr, intArrayOf(appWidgetId))
                                    mgr.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list_view)
                                }
                            }
                        }
                        setResult(
                            Activity.RESULT_OK,
                            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        )
                        finish()
                    }
                )
            }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun WidgetConfigScreen(
        kind: WidgetKind,
        initialConfig: WidgetConfig,
        accounts: List<AccountEntity>,
        appDarkDefault: Boolean,
        onCancel: () -> Unit,
        onSave: (WidgetConfig) -> Unit
    ) {
        val colors = LocalMoneyColors.current
        var config by remember { mutableStateOf(initialConfig) }

        val previewDark = when (config.themeMode) {
            WidgetThemeMode.FOLLOW_APP -> appDarkDefault
            WidgetThemeMode.LIGHT -> false
            WidgetThemeMode.DARK -> true
        }
        val previewAlpha = config.alphaMode.alphaPercent / 100f
        val previewBg = (if (previewDark) Color(0xFF1B1C23) else Color.White).copy(alpha = previewAlpha)
        val previewFg = if (previewDark) Color(0xFFF1F2F6) else Color(0xFF1F2430)
        val previewSub = if (previewDark) Color(0xFF9EA4B3) else Color(0xFF6B7280)

        val kindTitle = when (kind) {
            WidgetKind.QUICK_ADD -> "Configure Quick Add Widget"
            WidgetKind.PULSE_SUMMARY -> "Configure Monthly Pulse Widget"
            WidgetKind.ACCOUNTS -> "Configure Accounts Snapshot"
            WidgetKind.RECENT_FEED -> "Configure Recent Entries Widget"
        }

        Surface(color = colors.canvasBg, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBg)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = kindTitle,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancel) {
                        Text("Cancel", color = colors.textMedium)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live style preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF3E4A61))
                            .padding(14.dp)
                    ) {
                        Surface(
                            color = previewBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, previewSub.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = when (kind) {
                                        WidgetKind.QUICK_ADD -> "+ Cash   − Expense   + Income"
                                        WidgetKind.PULSE_SUMMARY -> "Monthly & Today Pulse"
                                        WidgetKind.ACCOUNTS -> "Accounts Snapshot"
                                        WidgetKind.RECENT_FEED -> if (config.cashOnlyFeed) "Recent Cash" else "Recent Entries"
                                    },
                                    color = previewFg,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (config.hideBalances) "Amounts hidden (••••)" else "Live amounts visible (₹ 1,250.00)",
                                    color = previewSub,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Theme selection
                    Column {
                        Text("Widget Theme", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = config.themeMode == mode,
                                    onClick = { config = config.copy(themeMode = mode) },
                                    label = { Text(mode.label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.accent.copy(alpha = 0.15f),
                                        selectedLabelColor = colors.accent
                                    )
                                )
                            }
                        }
                    }

                    // Transparency selection
                    Column {
                        Text("Card Transparency", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidgetAlphaMode.entries.forEach { alpha ->
                                FilterChip(
                                    selected = config.alphaMode == alpha,
                                    onClick = { config = config.copy(alphaMode = alpha) },
                                    label = { Text(alpha.label, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.accent.copy(alpha = 0.15f),
                                        selectedLabelColor = colors.accent
                                    )
                                )
                            }
                        }
                    }

                    // Privacy toggle (not needed for pure launcher buttons, optional for others)
                    if (kind != WidgetKind.QUICK_ADD) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceBg)
                                .clickable { config = config.copy(hideBalances = !config.hideBalances) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hide Balances on Home Screen", fontSize = 14.sp, color = colors.textPrimary)
                                Text("Mask rupee amounts as •••• for privacy", fontSize = 11.5.sp, color = colors.textLight)
                            }
                            Switch(
                                checked = config.hideBalances,
                                onCheckedChange = { config = config.copy(hideBalances = it) }
                            )
                        }
                    }

                    // Kind-specific options
                    when (kind) {
                        WidgetKind.QUICK_ADD -> {
                            Column {
                                Text("Button Layout", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAddAction.entries.forEach { action ->
                                        FilterChip(
                                            selected = config.quickAddAction == action,
                                            onClick = { config = config.copy(quickAddAction = action) },
                                            label = { Text(action.label, fontSize = 12.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accent.copy(alpha = 0.15f),
                                                selectedLabelColor = colors.accent
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        WidgetKind.PULSE_SUMMARY -> {
                            Surface(color = colors.surfaceBg, shape = RoundedCornerShape(10.dp)) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { config = config.copy(showTodaySpend = !config.showTodaySpend) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Show Today's Spend chip", fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = config.showTodaySpend,
                                            onCheckedChange = { config = config.copy(showTodaySpend = it) }
                                        )
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { config = config.copy(showPendingSmsBadge = !config.showPendingSmsBadge) }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Show Pending SMS Review badge", fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = config.showPendingSmsBadge,
                                            onCheckedChange = { config = config.copy(showPendingSmsBadge = it) }
                                        )
                                    }
                                }
                            }
                        }

                        WidgetKind.ACCOUNTS -> {
                            Column {
                                Text(
                                    "Accounts to Show (leave all unchecked for default visible accounts)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(color = colors.surfaceBg, shape = RoundedCornerShape(10.dp)) {
                                    Column {
                                        accounts.forEachIndexed { idx, acc ->
                                            val checked = acc.id in config.selectedAccountIds
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        val next = if (checked) config.selectedAccountIds - acc.id else config.selectedAccountIds + acc.id
                                                        config = config.copy(selectedAccountIds = next)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = {
                                                        val next = if (checked) config.selectedAccountIds - acc.id else config.selectedAccountIds + acc.id
                                                        config = config.copy(selectedAccountIds = next)
                                                    }
                                                )
                                                Text("${acc.name} (${acc.type.defaultGroupName})", fontSize = 13.5.sp, color = colors.textPrimary)
                                            }
                                            if (idx < accounts.lastIndex) {
                                                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        WidgetKind.RECENT_FEED -> {
                            Column {
                                Text("Feed Filter", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = config.cashOnlyFeed,
                                        onClick = { config = config.copy(cashOnlyFeed = true) },
                                        label = { Text("Cash Entries Only", fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.accent.copy(alpha = 0.15f),
                                            selectedLabelColor = colors.accent
                                        )
                                    )
                                    FilterChip(
                                        selected = !config.cashOnlyFeed,
                                        onClick = { config = config.copy(cashOnlyFeed = false) },
                                        label = { Text("All Recent Entries", fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.accent.copy(alpha = 0.15f),
                                            selectedLabelColor = colors.accent
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBg)
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = { onSave(config) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Save Widget", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
