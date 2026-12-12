package com.autoflow.moneymanager.ui.screens.more

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.autoflow.moneymanager.engine.SmsPipelineProcessor
import com.autoflow.moneymanager.engine.update.AppUpdater
import com.autoflow.moneymanager.engine.update.GitHubReleaseInfo
import com.autoflow.moneymanager.engine.update.UpdateCheckResult
import com.autoflow.moneymanager.ui.components.hasNotificationPermission
import com.autoflow.moneymanager.ui.components.hasOverlayPermission
import com.autoflow.moneymanager.ui.components.hasSmsPermissions
import com.autoflow.moneymanager.ui.components.openOverlaySettings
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.CurrencyOption
import com.autoflow.moneymanager.data.local.SUPPORTED_CURRENCIES
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.ui.screens.entry.evaluateMathExpression
import com.autoflow.moneymanager.ui.screens.trans.BudgetSettingDialog
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.SlidingTabUnderline
import com.autoflow.moneymanager.ui.theme.accentForName
import com.autoflow.moneymanager.ui.theme.pressBounce
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.Locale

private enum class MoreSubPage {
    NONE, CONFIGURATION, CATEGORY_MANAGER, BACKUP, CALC_BOX, SMS_RULES, UPDATE, HELP
}

@Composable
fun MoreScreen(
    settings: AppSettings,
    settingsManager: SettingsManager,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    budgets: List<BudgetEntity>,
    merchantRules: List<MerchantRuleEntity>,
    onToggleAccountIgnoreSms: (AccountEntity, Boolean) -> Unit,
    onGoToAccounts: () -> Unit,
    onAddCategory: (name: String, icon: String, type: TransactionType, parentId: Long?) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onSaveBudget: (categoryId: Long?, amount: Double) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onSetPasscode: (String?) -> Unit,
    onExportExcel: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: (Uri) -> Unit,
    onImportMmbakBackup: (Uri) -> Unit,
    onResetAllData: () -> Unit,
    modifier: Modifier = Modifier,
    pendingSmsCount: Int = 0,
    onOpenPendingReviews: () -> Unit = {}
) {
    val colors = LocalMoneyColors.current
    var activeSubPage by remember { mutableStateOf(MoreSubPage.NONE) }
    var showPasscodeDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    fun subPageDepth(p: MoreSubPage): Int = when (p) {
        MoreSubPage.NONE -> 0
        MoreSubPage.CATEGORY_MANAGER -> 2
        else -> 1
    }

    BackHandler(enabled = activeSubPage != MoreSubPage.NONE) {
        activeSubPage = if (activeSubPage == MoreSubPage.CATEGORY_MANAGER) MoreSubPage.CONFIGURATION else MoreSubPage.NONE
    }

    AnimatedContent(
        targetState = activeSubPage,
        transitionSpec = {
            if (subPageDepth(targetState) >= subPageDepth(initialState)) {
                (slideInHorizontally(MoneyMotion.GlideInt) { it / 2 } + fadeIn(MoneyMotion.Tween220))
                    .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeOut(MoneyMotion.Tween140))
            } else {
                (slideInHorizontally(MoneyMotion.GlideInt) { -it / 4 } + fadeIn(MoneyMotion.Tween220))
                    .togetherWith(slideOutHorizontally(MoneyMotion.GlideInt) { it / 2 } + fadeOut(MoneyMotion.Tween140))
            }
        },
        modifier = modifier,
        label = "MoreSubPageNav"
    ) { subPage ->
        when (subPage) {
            MoreSubPage.CONFIGURATION -> {
                ConfigurationSubPage(
                    settings = settings,
                    settingsManager = settingsManager,
                    onBack = { activeSubPage = MoreSubPage.NONE },
                    onOpenCategoryManager = { activeSubPage = MoreSubPage.CATEGORY_MANAGER },
                    onSaveBudget = onSaveBudget,
                    categories = categories,
                    budgets = budgets
                )
            }
            MoreSubPage.CATEGORY_MANAGER -> {
                CategoryManagerSubPage(
                    categories = categories,
                    onAddCategory = onAddCategory,
                    onDeleteCategory = onDeleteCategory,
                    onBack = { activeSubPage = MoreSubPage.CONFIGURATION }
                )
            }
            MoreSubPage.BACKUP -> {
                BackupRestoreSubPage(
                    onExportExcel = onExportExcel,
                    onExportJsonBackup = onExportJsonBackup,
                    onImportJsonBackup = onImportJsonBackup,
                    onImportMmbakBackup = onImportMmbakBackup,
                    onResetAllData = onResetAllData,
                    onBack = { activeSubPage = MoreSubPage.NONE }
                )
            }
            MoreSubPage.CALC_BOX -> {
                CalcBoxSubPage(onBack = { activeSubPage = MoreSubPage.NONE })
            }
            MoreSubPage.SMS_RULES -> {
                SmsRulesSubPage(
                    rules = merchantRules,
                    accounts = accounts,
                    categories = categories,
                    settings = settings,
                    pendingSmsCount = pendingSmsCount,
                    onToggleAutoSms = { enabled -> settingsManager.update { it.copy(autoSmsAlertsEnabled = enabled) } },
                    onToggleAccountIgnoreSms = onToggleAccountIgnoreSms,
                    onAddIgnoredSmsSource = settingsManager::addIgnoredSmsSource,
                    onRemoveIgnoredSmsSource = settingsManager::removeIgnoredSmsSource,
                    onOpenPendingReviews = onOpenPendingReviews,
                    onDeleteRule = onDeleteRule,
                    onBack = { activeSubPage = MoreSubPage.NONE }
                )
            }
            MoreSubPage.UPDATE -> {
                AppUpdateSubPage(onBack = { activeSubPage = MoreSubPage.NONE })
            }
            MoreSubPage.HELP -> {
                HelpSubPage(onBack = { activeSubPage = MoreSubPage.NONE })
            }
            MoreSubPage.NONE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surfaceBg)
                ) {
                    val context = LocalContext.current
                    val installedVer = remember { AppUpdater.getCurrentVersionName(context) }

                    // 44dp Top Bar matching apkm_08_more.png
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.headerBg)
                            .statusBarsPadding()
                            .height(44.dp)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Settings",
                            fontSize = 18.sp,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "v$installedVer",
                            fontSize = 13.sp,
                            color = colors.textLight
                        )
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)

                    Spacer(modifier = Modifier.height(24.dp))

                    // Clean 3-column Icon Grid
                    val gridRows: List<List<Triple<String, ImageVector, () -> Unit>?>> = listOf(
                        listOf(
                            Triple("Configuration", Icons.Outlined.Settings) { activeSubPage = MoreSubPage.CONFIGURATION },
                            Triple("Accounts", Icons.Outlined.Layers) { onGoToAccounts() },
                            Triple("Passcode", Icons.Outlined.LockOpen) { showPasscodeDialog = true }
                        ),
                        listOf(
                            Triple("CalcBox", Icons.Outlined.Calculate) { activeSubPage = MoreSubPage.CALC_BOX },
                            Triple("SMS Auto", Icons.Outlined.AutoAwesome) { activeSubPage = MoreSubPage.SMS_RULES },
                            Triple("Backup", Icons.Outlined.Replay) { activeSubPage = MoreSubPage.BACKUP }
                        ),
                        listOf(
                            Triple("Export Excel", Icons.Outlined.TableChart) { onExportExcel() },
                            Triple("Help", Icons.Outlined.HelpOutline) { activeSubPage = MoreSubPage.HELP },
                            Triple("About", Icons.Outlined.Info) { showAboutDialog = true }
                        ),
                        listOf(
                            Triple("App Update", Icons.Outlined.SystemUpdate) { activeSubPage = MoreSubPage.UPDATE },
                            null,
                            null
                        )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        gridRows.forEach { rowItems ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                rowItems.forEach { cell ->
                                    if (cell != null) {
                                        val (label, icon, action) = cell
                                        MoreGridCell(
                                            label = label,
                                            icon = icon,
                                            onClick = action,
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasscodeDialog) {
        PasscodeSetupDialog(
            hasPasscode = !settings.passcodePin.isNullOrEmpty(),
            onDismiss = { showPasscodeDialog = false },
            onSavePin = { pin ->
                onSetPasscode(pin)
                showPasscodeDialog = false
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Money Manager", fontSize = 17.sp) },
            text = {
                Text(
                    "Personal finance tracker with offline SMS detection & home-screen widgets.\n\n• 100% ad-free & offline (only checks GitHub when you tap App Update)\n• Zero dummy data\n• Double-entry Accounts, Stats, Budgets, Notes & .mmbak/Excel/JSON backup.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("OK", color = colors.accent)
                }
            }
        )
    }
}

@Composable
private fun MoreGridCell(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = modifier
            .pressBounce(0.94f)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.textStrong,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            color = colors.textStrong,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun ConfigurationSubPage(
    settings: AppSettings,
    settingsManager: SettingsManager,
    categories: List<CategoryEntity>,
    budgets: List<BudgetEntity>,
    onBack: () -> Unit,
    onOpenCategoryManager: () -> Unit,
    onSaveBudget: (Long?, Double) -> Unit
) {
    val colors = LocalMoneyColors.current
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showStartDayPicker by remember { mutableStateOf(false) }
    var showTabPicker by remember { mutableStateOf(false) }
    var showStylePicker by remember { mutableStateOf(false) }
    var showBudgetSetting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
    ) {
        SubPageTopBar(title = "Configuration", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            SectionTitle("Category / Repeat")
            SettingRow("Income / Expense Category Manager", "", onClick = onOpenCategoryManager)
            SettingToggleRow(
                title = "Subcategory",
                checked = settings.subcategoriesEnabled,
                onCheckedChange = { v -> settingsManager.update { it.copy(subcategoriesEnabled = v) } }
            )
            SettingRow("Budget Setting", "", onClick = { showBudgetSetting = true })

            SectionTitle("Configuration")
            SettingRow(
                title = "Main Currency Setting",
                value = "${settings.currencyIso} (${settings.currencySymbol})",
                onClick = { showCurrencyPicker = true }
            )
            SettingRow(
                title = "Monthly Start Date",
                value = "Every Month ${settings.monthStartDay}",
                onClick = { showStartDayPicker = true }
            )
            SettingRow(
                title = "Start of the Week",
                value = if (settings.weekStartDay == Calendar.MONDAY) "Monday" else "Sunday",
                onClick = {
                    val next = if (settings.weekStartDay == Calendar.SUNDAY) Calendar.MONDAY else Calendar.SUNDAY
                    settingsManager.update { it.copy(weekStartDay = next) }
                }
            )
            val tabNames = listOf("Daily", "Calendar", "Monthly", "Total", "Note")
            SettingRow(
                title = "Start Screen",
                value = tabNames.getOrElse(settings.defaultTransTab) { "Daily" },
                onClick = { showTabPicker = true }
            )
            SettingRow(
                title = "Style",
                value = settings.themeColor,
                onClick = { showStylePicker = true }
            )
            SettingToggleRow(
                title = "Dark Mode",
                checked = settings.darkMode,
                onCheckedChange = { v -> settingsManager.update { it.copy(darkMode = v) } }
            )
            SettingToggleRow(
                title = "Color Setting (Swap Blue / Red)",
                checked = settings.invertColors,
                onCheckedChange = { v -> settingsManager.update { it.copy(invertColors = v) } }
            )
            SettingToggleRow(
                title = "Show Time in List",
                checked = settings.showTimeInList,
                onCheckedChange = { v -> settingsManager.update { it.copy(showTimeInList = v) } }
            )
            SettingToggleRow(
                title = "Transfer-Expense Setting",
                checked = settings.transferAsExpense,
                onCheckedChange = { v -> settingsManager.update { it.copy(transferAsExpense = v) } }
            )
        }
    }

    if (showCurrencyPicker) {
        AlertDialog(
            onDismissRequest = { showCurrencyPicker = false },
            title = { Text("Main Currency Setting", fontSize = 16.sp) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                    items(SUPPORTED_CURRENCIES, key = { it.iso }) { opt: CurrencyOption ->
                        val sel = opt.iso == settings.currencyIso
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    settingsManager.setCurrency(opt)
                                    showCurrencyPicker = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${opt.iso} (${opt.symbol})", fontSize = 14.sp, color = if (sel) colors.accent else colors.textPrimary, modifier = Modifier.width(110.dp))
                            Text(opt.name, fontSize = 13.sp, color = colors.textMedium)
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCurrencyPicker = false }) { Text("Close") } }
        )
    }

    if (showStartDayPicker) {
        AlertDialog(
            onDismissRequest = { showStartDayPicker = false },
            title = { Text("Monthly Start Date", fontSize = 16.sp) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items((1..28).toList()) { day ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    settingsManager.update { it.copy(monthStartDay = day) }
                                    showStartDayPicker = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(
                                text = "Day $day",
                                fontSize = 14.sp,
                                color = if (day == settings.monthStartDay) colors.accent else colors.textPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStartDayPicker = false }) { Text("Close") } }
        )
    }

    if (showTabPicker) {
        val tabNames = listOf("Daily", "Calendar", "Monthly", "Total", "Note")
        AlertDialog(
            onDismissRequest = { showTabPicker = false },
            title = { Text("Start Screen", fontSize = 16.sp) },
            text = {
                Column {
                    tabNames.forEachIndexed { idx, name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    settingsManager.update { it.copy(defaultTransTab = idx) }
                                    showTabPicker = false
                                }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(name, fontSize = 14.sp, color = if (idx == settings.defaultTransTab) colors.accent else colors.textPrimary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTabPicker = false }) { Text("Close") } }
        )
    }

    if (showStylePicker) {
        val styleNames = listOf("RED", "BLUE", "BLACK", "GREEN", "PINK")
        AlertDialog(
            onDismissRequest = { showStylePicker = false },
            title = { Text("Style", fontSize = 16.sp) },
            text = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    styleNames.forEach { sName ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentForName(sName))
                                .border(
                                    width = if (settings.themeColor == sName) 3.dp else 0.dp,
                                    color = if (settings.themeColor == sName) colors.textPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    settingsManager.update { it.copy(themeColor = sName) }
                                    showStylePicker = false
                                }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStylePicker = false }) { Text("Close") } }
        )
    }

    if (showBudgetSetting) {
        BudgetSettingDialog(
            categories = categories.filter { it.type == TransactionType.EXPENSE && it.parentId == null },
            budgets = budgets,
            settings = settings,
            onDismiss = { showBudgetSetting = false },
            onSaveBudget = onSaveBudget
        )
    }
}

@Composable
private fun CategoryManagerSubPage(
    categories: List<CategoryEntity>,
    onAddCategory: (String, String, TransactionType, Long?) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalMoneyColors.current
    var typeTab by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showAddDialog by remember { mutableStateOf<Long?>(null) } // null hidden, -1L = main, >0L = sub for parent
    var showAddModal by remember { mutableStateOf(false) }

    val mainCats = remember(categories, typeTab) {
        categories.filter { it.type == typeTab && it.parentId == null }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("Category Setting", fontSize = 16.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                showAddDialog = null
                showAddModal = true
            }) {
                Icon(Icons.Outlined.Add, contentDescription = "Add", tint = colors.textPrimary)
            }
        }
        Column(modifier = Modifier.fillMaxWidth().background(colors.headerBg)) {
            Row(modifier = Modifier.fillMaxWidth().height(37.5.dp)) {
                listOf(TransactionType.INCOME to "Income", TransactionType.EXPENSE to "Expenses").forEach { (t, lbl) ->
                    val sel = typeTab == t
                    val tabColor by animateColorAsState(
                        targetValue = if (sel) colors.textPrimary else colors.textLight,
                        animationSpec = MoneyMotion.TweenColor220,
                        label = "CatMgrTabColor"
                    )
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight().clickable { typeTab = t },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, fontSize = 14.sp, color = tabColor)
                    }
                }
            }
            SlidingTabUnderline(
                tabCount = 2,
                selectedIndex = if (typeTab == TransactionType.INCOME) 0 else 1,
                indicatorColor = colors.accent,
                indicatorHeight = 2.5.dp
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(mainCats, key = { it.id }) { cat ->
                val subs = categories.filter { it.parentId == cat.id }
                Column(modifier = Modifier.fillMaxWidth().background(colors.surfaceBg)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = listOf(cat.icon, cat.name).filter { it.isNotBlank() }.joinToString(" "),
                            fontSize = 14.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "+ Sub",
                            fontSize = 12.sp,
                            color = colors.incomeColor,
                            modifier = Modifier
                                .clickable {
                                    showAddDialog = cat.id
                                    showAddModal = true
                                }
                                .padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { onDeleteCategory(cat) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = colors.textLight, modifier = Modifier.size(17.dp))
                        }
                    }
                    subs.forEach { sub ->
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.canvasBg.copy(alpha = 0.5f))
                                .padding(start = 36.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sub.name, fontSize = 13.sp, color = colors.textMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteCategory(sub) }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete Sub", tint = colors.textLight, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                }
            }
        }
    }

    if (showAddModal) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddModal = false },
            title = { Text(if (showAddDialog == null) "Add Category" else "Add Subcategory", fontSize = 16.sp) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onAddCategory(name, "", typeTab, showAddDialog)
                    }
                    showAddModal = false
                }) { Text("Save", color = colors.accent) }
            },
            dismissButton = { TextButton(onClick = { showAddModal = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BackupRestoreSubPage(
    onExportExcel: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: (Uri) -> Unit,
    onImportMmbakBackup: (Uri) -> Unit,
    onResetAllData: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalMoneyColors.current
    val context = LocalContext.current
    var showResetConfirm1 by remember { mutableStateOf(false) }
    var showResetConfirm2 by remember { mutableStateOf(false) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportJsonBackup(uri)
    }

    val openMmbakLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportMmbakBackup(uri)
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        SubPageTopBar(title = "Backup", onBack = onBack)
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            SettingRow(
                "Restore Realbyte Backup (.mmbak)",
                "Import accounts, categories & transactions from official Money Manager",
                onClick = { openMmbakLauncher.launch(arrayOf("*/*")) }
            )
            SettingRow("Export backup file (.json)", "Saves to Downloads & shares", onClick = onExportJsonBackup)
            SettingRow("Restore backup file (.json)", "Import JSON from device storage", onClick = {
                openBackupLauncher.launch(arrayOf("application/json", "*/*"))
            })
            SettingRow("Export data to Excel (.csv)", "Opens Share / saves to Downloads", onClick = onExportExcel)
            Spacer(modifier = Modifier.height(14.dp))
            SettingRow(
                title = "Reset",
                value = "Clear all transactions & start fresh",
                titleColor = colors.expenseColor,
                onClick = { showResetConfirm1 = true }
            )
        }
    }

    if (showResetConfirm1) {
        AlertDialog(
            onDismissRequest = { showResetConfirm1 = false },
            title = { Text("Reset Data", fontSize = 16.sp) },
            text = { Text("Delete all transactions, budgets, notes, and custom accounts?", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm1 = false
                    showResetConfirm2 = true
                }) { Text("Continue", color = colors.expenseColor) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm1 = false }) { Text("Cancel") } }
        )
    }

    if (showResetConfirm2) {
        AlertDialog(
            onDismissRequest = { showResetConfirm2 = false },
            title = { Text("Confirm Reset", fontSize = 16.sp) },
            text = { Text("This action cannot be undone. Everything will reset to 0.00.", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm2 = false
                    onResetAllData()
                    Toast.makeText(context, "All data reset to fresh state.", Toast.LENGTH_SHORT).show()
                }) { Text("Reset All", color = colors.expenseColor, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm2 = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CalcBoxSubPage(onBack: () -> Unit) {
    val colors = LocalMoneyColors.current
    var expr by remember { mutableStateOf("") }
    val evalResult = remember(expr) { evaluateMathExpression(expr) }

    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        SubPageTopBar(title = "CalcBox", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(colors.surfaceBg)
                .padding(20.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = expr.ifEmpty { "0" },
                fontSize = 32.sp,
                color = colors.textPrimary,
                textAlign = TextAlign.End
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = evalResult?.let { "= ${String.format(Locale.US, "%.2f", it)}" } ?: "",
                fontSize = 20.sp,
                color = colors.accent
            )
        }
        val rows = listOf(
            listOf("AC", "(", ")", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "⌫", "=")
        )
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                row.forEach { key ->
                    val isEq = key == "="
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .background(if (isEq) colors.accent else colors.surfaceBg)
                            .border(0.4.dp, colors.borderSub)
                            .clickable {
                                expr = when (key) {
                                    "AC" -> ""
                                    "⌫" -> if (expr.isNotEmpty()) expr.dropLast(1) else ""
                                    "=" -> evalResult?.let {
                                        if (it == it.toLong().toDouble()) it.toLong().toString()
                                        else String.format(Locale.US, "%.2f", it)
                                    } ?: expr
                                    "÷" -> "$expr/"
                                    "×" -> "$expr*"
                                    else -> expr + key
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, fontSize = 20.sp, color = if (isEq) Color.White else colors.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsRulesSubPage(
    rules: List<MerchantRuleEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    settings: AppSettings,
    pendingSmsCount: Int,
    onToggleAutoSms: (Boolean) -> Unit,
    onToggleAccountIgnoreSms: (AccountEntity, Boolean) -> Unit,
    onAddIgnoredSmsSource: (suffix: String, label: String, isCard: Boolean) -> Unit,
    onRemoveIgnoredSmsSource: (suffix: String) -> Unit,
    onOpenPendingReviews: () -> Unit,
    onDeleteRule: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val colors = LocalMoneyColors.current
    val catMap = remember(categories) { categories.associateBy { it.id } }

    var smsGranted by remember { mutableStateOf(hasSmsPermissions(context)) }
    var notifGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var overlayGranted by remember { mutableStateOf(hasOverlayPermission(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                smsGranted = hasSmsPermissions(context)
                notifGranted = hasNotificationPermission(context)
                overlayGranted = hasOverlayPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        smsGranted = hasSmsPermissions(context)
        notifGranted = hasNotificationPermission(context)
    }

    var showTestDialog by remember { mutableStateOf(false) }
    var showAddIgnoredSourceDialog by remember { mutableStateOf(false) }

    val learnedRules = remember(rules) { rules.filter { !it.isIgnored } }
    val ignoredRules = remember(rules) { rules.filter { it.isIgnored } }
    val ignoredAccounts = remember(accounts) { accounts.filter { it.ignoreAutoSms } }
    val totalIgnoredSources = ignoredAccounts.size + settings.ignoredSmsSources.size

    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        SubPageTopBar(title = "SMS Auto & Merchant Rules", onBack = onBack)
        SettingToggleRow(
            title = "Auto-detect Bank SMS Pop-ups",
            checked = settings.autoSmsAlertsEnabled,
            onCheckedChange = onToggleAutoSms
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (pendingSmsCount > 0) {
                item {
                    SectionTitle("Pending Reviews")
                    SettingRow(
                        title = "Review Uncategorized SMS ($pendingSmsCount)",
                        value = "Open",
                        titleColor = colors.accent,
                        onClick = onOpenPendingReviews
                    )
                }
            }

            item {
                SectionTitle("Permissions & Calibration")
                SettingRow(
                    title = "SMS Permission",
                    value = if (smsGranted) "Granted" else "Tap to Grant",
                    titleColor = if (smsGranted) colors.textPrimary else colors.expenseColor,
                    onClick = {
                        permLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS))
                    }
                )
                SettingRow(
                    title = "Notifications",
                    value = if (notifGranted) "Granted" else "Tap to Grant",
                    titleColor = if (notifGranted) colors.textPrimary else colors.expenseColor,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                        }
                    }
                )
                SettingRow(
                    title = "Pop-up Over Other Apps",
                    value = if (overlayGranted) "Enabled" else "Tap to Enable",
                    titleColor = if (overlayGranted) colors.textPrimary else colors.expenseColor,
                    onClick = { openOverlaySettings(context) }
                )
                SettingRow(
                    title = "Test SMS Parser & Pop-up",
                    value = "Simulate",
                    titleColor = colors.accent,
                    onClick = { showTestDialog = true }
                )
            }

            item {
                SectionTitle("Ignored Accounts & Cards ($totalIgnoredSources)")
                SettingRow(
                    title = "+ Ignore Bank Account or Card",
                    value = "Add",
                    titleColor = colors.accent,
                    onClick = { showAddIgnoredSourceDialog = true }
                )
            }
            if (totalIgnoredSources == 0) {
                item {
                    Text(
                        "No ignored accounts or cards yet. Mute work bank accounts or cards by selecting an account or entering its last 4–5 digits.",
                        fontSize = 12.5.sp,
                        color = colors.textLight,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            } else {
                items(ignoredAccounts, key = { "ign_acc_${it.id}" }) { acc ->
                    val kind = if (acc.type == AccountType.CARD) "Card" else "Account"
                    val digitsTag = acc.accountNumberSuffix?.takeIf { it.isNotBlank() }?.let { " • XX$it" } ?: ""
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceBg)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.name, fontSize = 14.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            Text("In-app $kind$digitsTag", fontSize = 11.5.sp, color = colors.textMedium)
                        }
                        TextButton(onClick = { onToggleAccountIgnoreSms(acc, false) }) {
                            Text("Unblock", color = colors.accent, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }
                items(settings.ignoredSmsSources, key = { "ign_src_${it.suffix}" }) { src ->
                    val kind = if (src.isCard) "Card" else "Bank Account"
                    val title = src.label.ifBlank { "$kind XX${src.suffix}" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceBg)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, fontSize = 14.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            Text("Standalone $kind • Ending ${src.suffix}", fontSize = 11.5.sp, color = colors.textMedium)
                        }
                        TextButton(onClick = { onRemoveIgnoredSmsSource(src.suffix) }) {
                            Text("Unblock", color = colors.accent, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }
            }

            item {
                SectionTitle("Auto-Fill Merchant Rules (${learnedRules.size})")
            }
            if (learnedRules.isEmpty()) {
                item {
                    Text(
                        "No auto-fill rules yet. Saving an SMS entry automatically learns the merchant, category, note & bank/card.",
                        fontSize = 12.5.sp,
                        color = colors.textLight,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(learnedRules, key = { "learn_${it.id}" }) { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceBg)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.merchantPattern, fontSize = 14.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            val catName = catMap[rule.categoryId]?.name ?: "Category"
                            val noteSuffix = if (rule.defaultNote.isNotBlank()) " • Note: ${rule.defaultNote}" else ""
                            Text("→ $catName$noteSuffix (${rule.hitCount} hits)", fontSize = 12.sp, color = colors.textMedium)
                        }
                        IconButton(onClick = { onDeleteRule(rule.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = colors.textLight, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }
            }

            item {
                SectionTitle("Ignored Merchants (${ignoredRules.size})")
            }
            if (ignoredRules.isEmpty()) {
                item {
                    Text(
                        "No ignored merchants. Tap 'Ignore' on any unwanted SMS popup to mute it permanently.",
                        fontSize = 12.5.sp,
                        color = colors.textLight,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(ignoredRules, key = { "ign_${it.id}" }) { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceBg)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(rule.merchantPattern, fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onDeleteRule(rule.id) }) {
                            Text("Unblock", color = colors.accent, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                }
            }
        }
    }

    if (showTestDialog) {
        var smsInput by remember {
            mutableStateOf("Rs. 250.00 debited from A/c XX1234 on 28-Nov-26 to VPA chai_point@okhdfcbank ref 987654.")
        }
        AlertDialog(
            onDismissRequest = { showTestDialog = false },
            title = { Text("Simulate Incoming SMS", fontSize = 16.sp) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            smsInput = "Rs. 450.00 debited from A/c XX1234 on 28-Nov-26 by UPI to Swiggy UPI Ref 123456."
                        }) { Text("Bank UPI", fontSize = 11.sp) }
                        TextButton(onClick = {
                            smsInput = "Your IDFC FIRST Credit Card XX4001 has been used for INR 1,299.00 at ZOMATO."
                        }) { Text("Credit Card", fontSize = 11.sp) }
                        TextButton(onClick = {
                            smsInput = "Paid Rs. 85.00 to Ravi Tea Stall using PhonePe on 28 Nov."
                        }) { Text("New QR", fontSize = 11.sp) }
                    }
                    OutlinedTextField(
                        value = smsInput,
                        onValueChange = { smsInput = it },
                        label = { Text("SMS text") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val body = smsInput.trim()
                    showTestDialog = false
                    if (body.isNotEmpty()) {
                        scope.launch {
                            SmsPipelineProcessor.processIncomingSms(
                                context = context,
                                smsBody = body,
                                sender = "VM-BANK",
                                timestamp = System.currentTimeMillis(),
                                bypassEnabledToggle = true
                            )
                        }
                    }
                }) { Text("Run Test", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showTestDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddIgnoredSourceDialog) {
        AddIgnoredAccountOrCardDialog(
            accounts = accounts.filter { it.type != AccountType.CASH && !it.ignoreAutoSms },
            onDismiss = { showAddIgnoredSourceDialog = false },
            onIgnoreExistingAccount = { acc ->
                onToggleAccountIgnoreSms(acc, true)
                showAddIgnoredSourceDialog = false
            },
            onAddDigitsRule = { suffix, label, isCard ->
                onAddIgnoredSmsSource(suffix, label, isCard)
                showAddIgnoredSourceDialog = false
            }
        )
    }
}

@Composable
private fun AddIgnoredAccountOrCardDialog(
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onIgnoreExistingAccount: (AccountEntity) -> Unit,
    onAddDigitsRule: (suffix: String, label: String, isCard: Boolean) -> Unit
) {
    val colors = LocalMoneyColors.current
    var suffixDigits by remember { mutableStateOf("") }
    var customLabel by remember { mutableStateOf("") }
    var isCard by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBg,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textMedium,
        title = { Text("Ignore Bank Account or Card", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Enter last 4–5 digits (e.g. from a work bank account or corporate card) to silence all its SMS pop-ups without adding it to Accounts:",
                    fontSize = 12.sp,
                    color = colors.textMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { isCard = false },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "Bank Account",
                            fontSize = 12.sp,
                            color = if (!isCard) colors.accent else colors.textMedium,
                            fontWeight = if (!isCard) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                    OutlinedButton(
                        onClick = { isCard = true },
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            "Card",
                            fontSize = 12.sp,
                            color = if (isCard) colors.accent else colors.textMedium,
                            fontWeight = if (isCard) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                OutlinedTextField(
                    value = suffixDigits,
                    onValueChange = { v ->
                        val digits = v.filter { it.isDigit() }
                        if (digits.length <= 5) suffixDigits = digits
                    },
                    label = { Text("Last 4–5 digits *") },
                    placeholder = { Text("e.g. 4589 or 12345") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text("Label (Optional)") },
                    placeholder = { Text(if (isCard) "e.g. Corporate Card" else "e.g. Work HDFC") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (accounts.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                    Text(
                        "Or mute an existing account:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    accounts.forEach { acc ->
                        val sfx = acc.accountNumberSuffix?.takeIf { it.isNotBlank() }?.let { " (XX$it)" } ?: ""
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onIgnoreExistingAccount(acc) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${acc.name}$sfx", fontSize = 13.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            Text("Ignore", fontSize = 12.sp, color = colors.expenseColor, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (suffixDigits.length >= 3) {
                        onAddDigitsRule(suffixDigits, customLabel.trim(), isCard)
                    }
                },
                enabled = suffixDigits.length >= 3
            ) {
                Text("Ignore Always", color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textStrong)
            }
        }
    )
}

@Composable
private fun HelpSubPage(onBack: () -> Unit) {
    val colors = LocalMoneyColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        SubPageTopBar(title = "Help", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HelpCard("Daily / Calendar / Monthly / Total", "Switch across views anytime. Tap '+' to add Income, Expense, or Transfer. Long-press rows to multi-select and delete.")
            HelpCard("Accounts & Credit Cards", "Manage Cash, Bank Accounts, Cards, Loans, and Savings. Editing an account balance lets you record any difference automatically as Income/Expense.")
            HelpCard("Budgets & Stats", "View category pie charts in Stats and tap any category to inspect subcategories and transactions. Configure monthly budgets in Total -> Budget Setting.")
            HelpCard("Backup & Excel", "Use More -> Backup or Total -> Export data to Excel to create CSV spreadsheets or JSON backups.")
        }
    }
}

@Composable
private fun HelpCard(title: String, body: String) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceBg)
            .border(0.6.dp, colors.borderSub, RoundedCornerShape(8.dp))
            .padding(14.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(body, fontSize = 13.sp, color = colors.textMedium, lineHeight = 18.sp)
    }
}

@Composable
private fun PasscodeSetupDialog(
    hasPasscode: Boolean,
    onDismiss: () -> Unit,
    onSavePin: (String?) -> Unit
) {
    val colors = LocalMoneyColors.current
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Passcode Lock", fontSize = 16.sp) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4-digit PIN") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pin.length == 4) onSavePin(pin)
            }) { Text("Enable", color = colors.accent) }
        },
        dismissButton = {
            Row {
                if (hasPasscode) {
                    TextButton(onClick = { onSavePin(null) }) { Text("Disable", color = colors.expenseColor) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun PasscodeLockOverlay(
    onUnlockAttempt: (String) -> Boolean
) {
    val colors = LocalMoneyColors.current
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    Surface(color = colors.surfaceBg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Enter Passcode", fontSize = 18.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (i < entered.length) colors.accent else colors.borderMain)
                    )
                }
            }
            if (wrong) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Incorrect passcode", fontSize = 12.sp, color = colors.expenseColor)
            }
            Spacer(modifier = Modifier.height(32.dp))
            val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    row.forEach { k ->
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(if (k.isEmpty()) Color.Transparent else colors.canvasBg)
                                .clickable(enabled = k.isNotEmpty()) {
                                    wrong = false
                                    if (k == "⌫") {
                                        if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                    } else {
                                        entered += k
                                        if (entered.length == 4) {
                                            if (!onUnlockAttempt(entered)) {
                                                wrong = true
                                                entered = ""
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(k, fontSize = 22.sp, color = colors.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdateSubPage(onBack: () -> Unit) {
    val colors = LocalMoneyColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember { AppUpdater.getCurrentVersionName(context) }

    var isChecking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableStateOf(0L) }
    var totalBytes by remember { mutableStateOf(0L) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var completeLogRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        SubPageTopBar(title = "App Update", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = colors.surfaceBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, colors.borderSub, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Installed Version",
                            fontSize = 12.sp,
                            color = colors.textLight,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.canvasBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Offline-first", fontSize = 11.sp, color = colors.textMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                    Text("v$currentVersion", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        "Connects to GitHub (${AppUpdater.GITHUB_OWNER}/${AppUpdater.GITHUB_REPO}) only when you tap Check for Updates.",
                        fontSize = 12.sp,
                        color = colors.textMedium,
                        lineHeight = 17.sp
                    )
                }
            }

            Button(
                onClick = {
                    if (isChecking || isDownloading) return@Button
                    isChecking = true
                    statusError = null
                    downloadedFile = null
                    scope.launch {
                        checkResult = AppUpdater.checkForUpdate(currentVersion)
                        isChecking = false
                    }
                },
                enabled = !isChecking && !isDownloading,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking GitHub...", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                } else {
                    Text("Check for Updates", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            when (val res = checkResult) {
                is UpdateCheckResult.UpToDate -> {
                    Surface(
                        color = colors.surfaceBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, colors.incomeColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.incomeColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "You are up to date",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.incomeColor,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("v${res.currentVersion}", fontSize = 12.sp, color = colors.textLight)
                            }
                            res.release?.let { latest ->
                                if (latest.releaseNotes.isNotBlank()) {
                                    HorizontalDivider(thickness = 0.6.dp, color = colors.borderSub)
                                    ReleaseHighlightsSection(
                                        rawNotes = latest.releaseNotes,
                                        onSeeCompleteLog = { completeLogRelease = latest }
                                    )
                                }
                            }
                        }
                    }
                }

                is UpdateCheckResult.Error -> {
                    Surface(
                        color = colors.surfaceBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, colors.expenseColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = "Check failed: ${res.message}",
                            fontSize = 13.sp,
                            color = colors.expenseColor,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    val release: GitHubReleaseInfo = res.release
                    val sizeLabel = AppUpdater.formatBytes(release.apkSizeBytes)
                    Surface(
                        color = colors.surfaceBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.accent.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("NEW", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.accent)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Update Available",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = listOfNotNull(release.tagName, sizeLabel.takeIf { it.isNotBlank() }).joinToString(" • "),
                                    fontSize = 12.sp,
                                    color = colors.textMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (release.releaseNotes.isNotBlank()) {
                                HorizontalDivider(thickness = 0.6.dp, color = colors.borderSub)
                                ReleaseHighlightsSection(
                                    rawNotes = release.releaseNotes,
                                    onSeeCompleteLog = { completeLogRelease = release }
                                )
                            }

                            if (isDownloading) {
                                if (totalBytes > 0L) {
                                    val fraction = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        color = colors.accent,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        color = colors.accent,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                val dlMb = AppUpdater.formatBytes(downloadedBytes)
                                val totMb = AppUpdater.formatBytes(totalBytes)
                                Text(
                                    text = if (totMb.isNotBlank()) "Downloading $dlMb / $totMb" else "Downloading update...",
                                    fontSize = 12.sp,
                                    color = colors.textMedium
                                )
                            }

                            if (!statusError.isNullOrBlank()) {
                                Text(statusError!!, fontSize = 12.sp, color = colors.expenseColor)
                            }

                            val readyFile = downloadedFile
                            if (readyFile != null && readyFile.exists()) {
                                Button(
                                    onClick = {
                                        val started = AppUpdater.installApk(context, readyFile)
                                        if (!started) {
                                            Toast.makeText(
                                                context,
                                                "Allow 'Install unknown apps' for Money Manager, then tap Install again.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.incomeColor, contentColor = Color.White),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) {
                                    Text("Install ${release.tagName}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            } else if (!release.apkUrl.isNullOrBlank()) {
                                Button(
                                    onClick = {
                                        if (isDownloading) return@Button
                                        isDownloading = true
                                        statusError = null
                                        downloadedBytes = 0L
                                        totalBytes = release.apkSizeBytes
                                        scope.launch {
                                            val dl = AppUpdater.downloadApk(
                                                context = context,
                                                downloadUrl = release.apkUrl,
                                                fileName = release.apkFileName ?: "MoneyManager-${release.versionName}.apk",
                                                onProgress = { dlBytes, tot ->
                                                    downloadedBytes = dlBytes
                                                    if (tot > 0L) totalBytes = tot
                                                }
                                            )
                                            isDownloading = false
                                            dl.onSuccess { file ->
                                                downloadedFile = file
                                                val started = AppUpdater.installApk(context, file)
                                                if (!started) {
                                                    Toast.makeText(
                                                        context,
                                                        "Enable 'Install unknown apps', then tap Install.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }.onFailure { err ->
                                                statusError = err.message ?: "Download failed"
                                            }
                                        }
                                    },
                                    enabled = !isDownloading,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) {
                                    Text("Download & Install", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        Toast.makeText(context, "No APK asset found in this GitHub release yet.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("APK missing from release", color = colors.textMedium)
                                }
                            }
                        }
                    }
                }

                null -> Unit
            }
        }
    }

    completeLogRelease?.let { release ->
        val parsed = remember(release.releaseNotes) {
            AppUpdater.parseReleaseNotesDisplay(release.releaseNotes)
        }
        AlertDialog(
            onDismissRequest = { completeLogRelease = null },
            containerColor = colors.surfaceBg,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textMedium,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Complete Update Log",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = release.tagName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.accent
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (parsed.completeLogLines.isEmpty()) {
                        Text(release.releaseNotes, fontSize = 12.5.sp, color = colors.textMedium)
                    } else {
                        parsed.completeLogLines.forEach { (line, isHeading) ->
                            Text(
                                text = line,
                                fontSize = if (isHeading) 13.sp else 12.5.sp,
                                fontWeight = if (isHeading) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isHeading) colors.textPrimary else colors.textMedium,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { completeLogRelease = null }) {
                    Text("Close", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun ReleaseHighlightsSection(
    rawNotes: String,
    onSeeCompleteLog: () -> Unit
) {
    val colors = LocalMoneyColors.current
    val parsed = remember(rawNotes) { AppUpdater.parseReleaseNotesDisplay(rawNotes) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "What's New",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textLight
        )
        parsed.highlights.forEach { point ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = point,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.canvasBg)
                .clickable(onClick = onSeeCompleteLog)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "See complete update log",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = colors.accent,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SubPageTopBar(title: String, onBack: () -> Unit) {
    val colors = LocalMoneyColors.current
    Column(modifier = Modifier.fillMaxWidth().background(colors.headerBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Text(title, fontSize = 16.sp, color = colors.textPrimary)
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
    }
}

@Composable
private fun SectionTitle(title: String) {
    val colors = LocalMoneyColors.current
    Text(
        text = title,
        fontSize = 12.sp,
        color = colors.accent,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    titleColor: Color? = null,
    onClick: () -> Unit
) {
    val colors = LocalMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = titleColor ?: colors.textPrimary)
            if (value.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(value, fontSize = 12.sp, color = colors.textLight)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.iconMuted, modifier = Modifier.size(18.dp))
    }
    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceBg)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
}
