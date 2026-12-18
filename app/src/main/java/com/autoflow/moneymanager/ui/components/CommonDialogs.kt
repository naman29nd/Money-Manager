package com.autoflow.moneymanager.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.model.TransactionFilter
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonthYearPickerDialog(
    initialYear: Int,
    initialMonth: Int,
    onDismiss: () -> Unit,
    onSelect: (year: Int, monthZeroBased: Int) -> Unit
) {
    val colors = LocalMoneyColors.current
    var pickerYear by remember { mutableIntStateOf(initialYear) }
    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { pickerYear -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev Year", tint = colors.textPrimary)
                    }
                    Text(
                        text = pickerYear.toString(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    IconButton(onClick = { pickerYear += 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Year", tint = colors.textPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                for (rowIdx in 0 until 3) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (colIdx in 0 until 4) {
                            val mIdx = rowIdx * 4 + colIdx
                            val isSelected = pickerYear == initialYear && mIdx == initialMonth
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 4.dp)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) colors.accent else colors.canvasBg)
                                    .clickable {
                                        onSelect(pickerYear, mIdx)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = monthNames[mIdx],
                                    color = if (isSelected) Color.White else colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterDialog(
    currentFilter: TransactionFilter,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onApply: (TransactionFilter) -> Unit
) {
    val colors = LocalMoneyColors.current
    var selectedAccounts by remember { mutableStateOf(currentFilter.accountIds) }
    var selectedCategories by remember { mutableStateOf(currentFilter.categoryIds) }
    var selectedType by remember { mutableStateOf(currentFilter.type) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Accounts, 1=Category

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
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Filter", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                    Text(
                        text = "Reset",
                        fontSize = 13.sp,
                        color = colors.accent,
                        modifier = Modifier.clickable {
                            selectedAccounts = emptySet()
                            selectedCategories = emptySet()
                            selectedType = null
                        }
                    )
                }

                // Type filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val typeOptions = listOf(null to "All", TransactionType.INCOME to "Income", TransactionType.EXPENSE to "Expenses")
                    typeOptions.forEach { (typeVal, label) ->
                        val active = selectedType == typeVal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, if (active) colors.accent else colors.borderMain, RoundedCornerShape(6.dp))
                                .background(if (active) colors.accent.copy(alpha = 0.08f) else colors.surfaceBg)
                                .clickable { selectedType = typeVal },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = label, fontSize = 12.sp, color = if (active) colors.accent else colors.textMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Accounts", "Category").forEachIndexed { idx, title ->
                        val sel = activeTab == idx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { activeTab = idx },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (sel) FontWeight.Medium else FontWeight.Normal,
                                color = if (sel) colors.textPrimary else colors.textLight,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(if (sel) colors.accent else colors.borderSub)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .background(colors.canvasBg)
                ) {
                    if (activeTab == 0) {
                        items(accounts, key = { it.id }) { acc ->
                            val checked = acc.id in selectedAccounts
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surfaceBg)
                                    .clickable {
                                        selectedAccounts = if (checked) selectedAccounts - acc.id else selectedAccounts + acc.id
                                    }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (checked) colors.accent else colors.iconMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = "${acc.groupName} • ${acc.name}", fontSize = 14.sp, color = colors.textPrimary)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        }
                    } else {
                        val mainCats = categories.filter { it.parentId == null }
                        items(mainCats, key = { it.id }) { cat ->
                            val checked = cat.id in selectedCategories
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surfaceBg)
                                    .clickable {
                                        selectedCategories = if (checked) selectedCategories - cat.id else selectedCategories + cat.id
                                    }
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (checked) colors.accent else colors.iconMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = listOf(cat.icon, cat.name).filter { it.isNotBlank() }.joinToString(" "),
                                    fontSize = 14.sp,
                                    color = colors.textPrimary
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "Cancel", fontSize = 15.sp, color = colors.textStrong)
                    }
                    Box(
                        modifier = Modifier
                            .width(0.5.dp)
                            .height(22.dp)
                            .background(colors.borderMain)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable {
                                onApply(
                                    TransactionFilter(
                                        accountIds = selectedAccounts,
                                        categoryIds = selectedCategories,
                                        type = selectedType
                                    )
                                )
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "OK", fontSize = 15.sp, color = colors.accent, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
fun BookmarksDialog(
    bookmarked: List<TransactionWithDetails>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onUseTemplate: (TransactionWithDetails) -> Unit,
    onEditTransaction: (TransactionWithDetails) -> Unit
) {
    val colors = LocalMoneyColors.current
    val dateFmt = remember { SimpleDateFormat("EEE, dd/MM/yy", Locale.ENGLISH) }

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
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Star, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bookmark", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.textMedium, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

                if (bookmarked.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No bookmarked transactions.\nTap the star icon when adding an entry to save a template.",
                            fontSize = 13.sp,
                            color = colors.textLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(bookmarked, key = { it.transaction.id }) { item ->
                            val tx = item.transaction
                            val amtColor = when (tx.type) {
                                TransactionType.INCOME -> colors.incomeColor
                                TransactionType.EXPENSE -> colors.expenseColor
                                TransactionType.TRANSFER -> colors.textPrimary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onUseTemplate(item)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.note.ifBlank { item.category?.name ?: "Transaction" },
                                        fontSize = 14.sp,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "${item.category?.name ?: ""} • ${item.account?.name ?: ""} • ${dateFmt.format(Date(tx.timestamp))}",
                                        fontSize = 11.sp,
                                        color = colors.textLight
                                    )
                                }
                                Text(
                                    text = MainViewModel.formatMoney(tx.amount, settings),
                                    fontSize = 14.sp,
                                    color = amtColor,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        onEditTransaction(item)
                                        onDismiss()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit",
                                        tint = colors.textMedium,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        }
                    }
                }
            }
        }
    }
}

fun hasSmsPermissions(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
}

fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
}

fun hasOverlayPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Settings.canDrawOverlays(context)
    } else true
}

fun openOverlaySettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

@Composable
fun PendingSmsReviewsDialog(
    pending: List<TransactionWithDetails>,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onReview: (TransactionWithDetails) -> Unit,
    onIgnore: (TransactionWithDetails) -> Unit,
    onIgnoreOnce: (TransactionWithDetails) -> Unit = onIgnore
) {
    val colors = LocalMoneyColors.current
    val dateFmt = remember { SimpleDateFormat("EEE, dd/MM/yy  h:mm a", Locale.ENGLISH) }
    var ignoreTarget by remember { mutableStateOf<TransactionWithDetails?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.surfaceBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pending SMS Reviews (${pending.size})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = colors.textMedium, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

                if (pending.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No pending SMS reviews!", fontSize = 14.sp, color = colors.textLight)
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(pending, key = { it.transaction.id }) { item ->
                            val tx = item.transaction
                            val amtColor = if (tx.type == TransactionType.INCOME) colors.incomeColor else colors.expenseColor
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        onReview(item)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.payee.ifBlank { "SMS Payment" },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${item.account?.name ?: "Bank"} • ${dateFmt.format(Date(tx.timestamp))}",
                                            fontSize = 11.sp,
                                            color = colors.textLight
                                        )
                                    }
                                    Text(
                                        text = MainViewModel.formatMoney(tx.amount, settings),
                                        fontSize = 14.sp,
                                        color = amtColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { ignoreTarget = item }) {
                                        Text("Ignore", color = colors.expenseColor, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TextButton(onClick = {
                                        onDismiss()
                                        onReview(item)
                                    }) {
                                        Text("Review & Save", color = colors.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                        }
                    }
                }
            }
        }
    }

    ignoreTarget?.let { targetItem ->
        val label = targetItem.transaction.payee.ifBlank { targetItem.transaction.note }
        SmsIgnoreOptionsDialog(
            merchantLabel = label.ifBlank { "this merchant" },
            accountSuffix = null,
            isCard = false,
            onDismiss = { ignoreTarget = null },
            onIgnoreOnce = {
                ignoreTarget = null
                onIgnoreOnce(targetItem)
            },
            onIgnoreMerchantAlways = {
                ignoreTarget = null
                onIgnore(targetItem)
            }
        )
    }
}

@Composable
fun FirstLaunchOnboardingOverlay(
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMoneyColors.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var smsGranted by remember { mutableStateOf(hasSmsPermissions(context)) }
    var notifGranted by remember { mutableStateOf(hasNotificationPermission(context)) }
    var overlayGranted by remember { mutableStateOf(hasOverlayPermission(context)) }
    var waitingOverlayReturn by remember { mutableStateOf(false) }

    fun refreshPermissions() {
        smsGranted = hasSmsPermissions(context)
        notifGranted = hasNotificationPermission(context)
        overlayGranted = hasOverlayPermission(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissions()
        if (!hasOverlayPermission(context)) {
            waitingOverlayReturn = true
        } else {
            onComplete()
        }
    }

    Surface(
        color = colors.canvasBg,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Welcome to Money Manager",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Terms & Permissions",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceBg)
                        .border(0.8.dp, colors.borderMain, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Terms & Privacy Notice",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• All financial records and SMS parsing run 100% locally on your device — zero ads, zero servers, zero data uploads.\n• Incoming bank/UPI alerts automatically pre-fill entries and remember your merchant choices.\n• Daily reminders at 9:00 PM (if pending SMS reviews exist) and 9:30 PM (cash entry check) help keep your ledger complete.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = colors.textMedium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Permissions Needed",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                OnboardingPermissionRow(
                    title = "SMS Access (Read & Receive)",
                    subtitle = "Detects bank & UPI payment alerts automatically",
                    granted = smsGranted
                )
                Spacer(modifier = Modifier.height(8.dp))
                OnboardingPermissionRow(
                    title = "Notifications",
                    subtitle = "9:00 PM pending SMS check, 9:30 PM cash check & fallback alerts",
                    granted = notifGranted
                )
                Spacer(modifier = Modifier.height(8.dp))
                OnboardingPermissionRow(
                    title = "Display Over Other Apps",
                    subtitle = "Opens the instant entry pop-up automatically right after a payment",
                    granted = overlayGranted,
                    onClick = { openOverlaySettings(context) }
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                if (waitingOverlayReturn && !overlayGranted) {
                    OutlinedButton(
                        onClick = { openOverlaySettings(context) },
                        border = BorderStroke(1.dp, colors.accent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Allow 'Display over other apps'", color = colors.accent, fontWeight = FontWeight.Medium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onComplete,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Continue to App", fontWeight = FontWeight.Medium)
                    }
                } else {
                    Button(
                        onClick = {
                            val toRequest = buildList {
                                add(Manifest.permission.RECEIVE_SMS)
                                add(Manifest.permission.READ_SMS)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }.filter {
                                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                            }

                            if (toRequest.isNotEmpty()) {
                                runtimeLauncher.launch(toRequest.toTypedArray())
                            } else if (!overlayGranted) {
                                waitingOverlayReturn = true
                                openOverlaySettings(context)
                            } else {
                                onComplete()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Agree & OK", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onComplete,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Continue without permissions", fontSize = 12.sp, color = colors.textLight)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: (() -> Unit)? = null
) {
    val colors = LocalMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceBg)
            .border(0.6.dp, colors.borderSub, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Outlined.CheckCircle else Icons.Outlined.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (granted) colors.incomeColor else colors.textLight,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textMedium)
        }
    }
}

@Composable
fun SmsIgnoreOptionsDialog(
    merchantLabel: String,
    accountSuffix: String?,
    isCard: Boolean,
    onDismiss: () -> Unit,
    onIgnoreOnce: () -> Unit,
    onIgnoreMerchantAlways: () -> Unit,
    onIgnoreAccountAlways: ((String) -> Unit)? = null
) {
    val colors = LocalMoneyColors.current
    val displayMerchant = merchantLabel.ifBlank { "this merchant" }
    val cleanSuffix = accountSuffix?.filter { it.isDigit() }?.takeIf { it.length >= 3 }
    val kindLabel = if (isCard) "Card" else "A/c"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBg,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textMedium,
        title = { Text("Ignore SMS Entry", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IgnoreChoiceCard(
                    title = "Ignore once",
                    subtitle = "Delete just this entry. Future SMS from $displayMerchant will still alert.",
                    titleColor = colors.textPrimary,
                    onClick = onIgnoreOnce
                )
                IgnoreChoiceCard(
                    title = "Ignore merchant always",
                    subtitle = "Delete this entry and mute future SMS from $displayMerchant.",
                    titleColor = colors.expenseColor,
                    onClick = onIgnoreMerchantAlways
                )
                if (cleanSuffix != null && onIgnoreAccountAlways != null) {
                    IgnoreChoiceCard(
                        title = "Ignore $kindLabel XX$cleanSuffix always",
                        subtitle = "Mute all future SMS alerts for ${kindLabel.lowercase()} ending $cleanSuffix.",
                        titleColor = colors.expenseColor,
                        onClick = { onIgnoreAccountAlways(cleanSuffix) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textStrong)
            }
        }
    )
}

@Composable
private fun IgnoreChoiceCard(
    title: String,
    subtitle: String,
    titleColor: Color,
    onClick: () -> Unit
) {
    val colors = LocalMoneyColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.canvasBg)
            .border(0.6.dp, colors.borderMain, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
        Spacer(modifier = Modifier.height(2.dp))
        Text(subtitle, fontSize = 11.5.sp, color = colors.textMedium, lineHeight = 16.sp)
    }
}
