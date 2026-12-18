package com.autoflow.moneymanager.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.SlidingTabUnderline

private val CATEGORY_COLOR_SWATCHES = listOf(
    0xFFFF6B6BL,
    0xFFFF9F43L,
    0xFFFDCB47L,
    0xFF63D95BL,
    0xFF47C7E8L,
    0xFF54A0FFL,
    0xFF7B74FFL,
    0xFFB474FFL,
    0xFFF36BE0L,
    0xFF7F8C8DL
)

/**
 * Shared category manager body used both in Settings -> Category Setting and inside
 * TransactionEntryScreen when tapping Edit directly on the category grid.
 * Supports adding, editing, deleting, drilling into subcategories, and drag-to-reorder.
 */
@Composable
fun CategoryManagerContent(
    categories: List<CategoryEntity>,
    initialType: TransactionType = TransactionType.EXPENSE,
    initialParentCategory: CategoryEntity? = null,
    onAddCategory: (name: String, icon: String, type: TransactionType, parentId: Long?, colorHex: Long) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onReorderCategories: (List<CategoryEntity>) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onBack: () -> Unit,
    showStatusBarPadding: Boolean = true
) {
    val colors = LocalMoneyColors.current
    var typeTab by remember(initialType) {
        mutableStateOf(if (initialType == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE)
    }
    var activeParentId by remember(initialParentCategory?.id) { mutableStateOf(initialParentCategory?.id) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var addDialogParentId by remember { mutableStateOf<Long?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var confirmDeleteCat by remember { mutableStateOf<CategoryEntity?>(null) }

    val activeParent = remember(categories, activeParentId) {
        activeParentId?.let { pid -> categories.firstOrNull { it.id == pid } }
    }

    val mainCats = remember(categories, typeTab) {
        categories.filter { it.type == typeTab && it.parentId == null }
    }

    val displayedCats = remember(categories, typeTab, activeParentId) {
        val pid = activeParentId
        if (pid != null) {
            categories.filter { it.parentId == pid }
        } else {
            mainCats
        }
    }

    // Local snapshot list enables smooth live drag-reordering before persisting orderSeq on drop.
    val localItems = remember { mutableStateListOf<CategoryEntity>() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragStartSnapshot by remember { mutableStateOf<List<CategoryEntity>?>(null) }
    var pendingOrderIds by remember { mutableStateOf<List<Long>?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeightsPx = remember { mutableStateMapOf<Long, Float>() }

    BackHandler(enabled = activeParent != null && initialParentCategory == null) {
        activeParentId = null
    }

    LaunchedEffect(displayedCats, draggingId, pendingOrderIds) {
        if (draggingId != null) return@LaunchedEffect
        val pending = pendingOrderIds
        if (pending != null) {
            // Keep the dropped visual order until Room emits the matching order (prevents snap-back flicker)
            if (displayedCats.map { it.id } == pending || displayedCats.map { it.id }.toSet() != pending.toSet()) {
                pendingOrderIds = null
                localItems.clear()
                localItems.addAll(displayedCats)
            }
        } else {
            localItems.clear()
            localItems.addAll(displayedCats)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.canvasBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.headerBg)
                .then(if (showStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .height(44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (activeParent != null && initialParentCategory == null) {
                        activeParentId = null
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text(
                text = if (activeParent != null) {
                    "${activeParent.name} — Subcategories"
                } else {
                    "Category Setting"
                },
                fontSize = 16.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    addDialogParentId = activeParent?.id
                    showAddDialog = true
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add Category", tint = colors.textPrimary)
            }
        }

        if (activeParent == null) {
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
        } else {
            // Direct quick-add bar when scoped to a parent's subcategories
            var quickSubName by remember(activeParent.id) { mutableStateOf("") }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = quickSubName,
                    onValueChange = { quickSubName = it },
                    placeholder = { Text("Add subcategory in ${activeParent.name}", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    enabled = quickSubName.isNotBlank(),
                    onClick = {
                        onAddCategory(quickSubName.trim(), "", activeParent.type, activeParent.id, activeParent.colorHex)
                        quickSubName = ""
                    }
                ) {
                    Text("Add", color = if (quickSubName.isNotBlank()) colors.accent else colors.textLight, fontWeight = FontWeight.Medium)
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.borderMain)

        Text(
            text = if (activeParent == null) {
                "Hold & drag ≡ handle to rearrange categories • Tap row for subcategories"
            } else {
                "Hold & drag ≡ handle to rearrange subcategories in ${activeParent.name}"
            },
            fontSize = 11.sp,
            color = colors.textLight,
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.canvasBg)
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (localItems.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (activeParent == null) "No categories yet. Tap + to add." else "No subcategories in ${activeParent.name} yet.",
                    fontSize = 13.sp,
                    color = colors.textLight
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(localItems, key = { it.id }) { cat ->
                    val isDragging = draggingId == cat.id
                    val subs = if (cat.parentId == null) categories.filter { it.parentId == cat.id } else emptyList()
                    val subPreview = remember(subs) { subs.joinToString(" • ") { it.name } }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.015f
                                    scaleY = 1.015f
                                }
                            }
                            .onGloballyPositioned { coords ->
                                if (!isDragging && coords.size.height > 0) {
                                    rowHeightsPx[cat.id] = coords.size.height.toFloat()
                                }
                            }
                            .animateItem()
                            .background(if (isDragging) colors.accent.copy(alpha = 0.08f) else colors.surfaceBg)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(enabled = activeParent == null) {
                                    activeParentId = cat.id
                                }
                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Drag handle on left for instant rearrangement without scroll interference
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .pointerInput(cat.id) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                dragStartSnapshot = localItems.toList()
                                                draggingId = cat.id
                                                dragOffsetY = 0f
                                            },
                                            onDragEnd = {
                                                val snapshot = localItems.toList()
                                                pendingOrderIds = snapshot.map { it.id }
                                                dragStartSnapshot = null
                                                draggingId = null
                                                dragOffsetY = 0f
                                                onReorderCategories(snapshot)
                                            },
                                            onDragCancel = {
                                                dragStartSnapshot?.let { original ->
                                                    localItems.clear()
                                                    localItems.addAll(original)
                                                }
                                                dragStartSnapshot = null
                                                draggingId = null
                                                dragOffsetY = 0f
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount
                                                val curIdx = localItems.indexOfFirst { it.id == draggingId }
                                                if (curIdx >= 0) {
                                                    if (dragOffsetY > 0f && curIdx < localItems.lastIndex) {
                                                        val targetId = localItems[curIdx + 1].id
                                                        val stride = (rowHeightsPx[targetId] ?: 160f).coerceAtLeast(80f)
                                                        if (dragOffsetY > stride * 0.55f) {
                                                            val moved = localItems.removeAt(curIdx)
                                                            localItems.add(curIdx + 1, moved)
                                                            dragOffsetY -= stride
                                                        }
                                                    } else if (dragOffsetY < 0f && curIdx > 0) {
                                                        val targetId = localItems[curIdx - 1].id
                                                        val stride = (rowHeightsPx[targetId] ?: 160f).coerceAtLeast(80f)
                                                        if (dragOffsetY < -stride * 0.55f) {
                                                            val moved = localItems.removeAt(curIdx)
                                                            localItems.add(curIdx - 1, moved)
                                                            dragOffsetY += stride
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DragHandle,
                                    contentDescription = "Reorder",
                                    tint = if (isDragging) colors.accent else colors.textLight,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (activeParent == null) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                Text(
                                    text = listOf(cat.icon, cat.name).filter { it.isNotBlank() }.joinToString(" "),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (activeParent == null && subs.isNotEmpty()) {
                                    Text(
                                        text = "${subs.size} sub: $subPreview",
                                        fontSize = 11.sp,
                                        color = colors.textLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (activeParent == null) {
                                Text(
                                    text = "+ Sub",
                                    fontSize = 12.sp,
                                    color = colors.incomeColor,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { activeParentId = cat.id }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }

                            IconButton(
                                onClick = { editingCategory = cat },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = colors.textMedium, modifier = Modifier.size(17.dp))
                            }

                            val canDelete = activeParent != null || mainCats.size > 1
                            if (canDelete) {
                                IconButton(
                                    onClick = { confirmDeleteCat = cat },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = colors.textLight, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val parentForAdd = addDialogParentId?.let { pid -> categories.firstOrNull { it.id == pid } }
        CategoryEditDialog(
            title = if (parentForAdd == null) {
                "New ${if (typeTab == TransactionType.INCOME) "Income" else "Expense"} Category"
            } else {
                "New Subcategory in ${parentForAdd.name}"
            },
            initialName = "",
            initialIcon = "",
            initialColorHex = parentForAdd?.colorHex ?: CATEGORY_COLOR_SWATCHES.first(),
            showColorPicker = parentForAdd == null,
            onDismiss = { showAddDialog = false },
            onConfirm = { newName, newIcon, newColor ->
                onAddCategory(
                    newName,
                    newIcon,
                    parentForAdd?.type ?: typeTab,
                    parentForAdd?.id,
                    newColor
                )
                showAddDialog = false
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditDialog(
            title = if (cat.parentId == null) "Edit Category" else "Edit Subcategory",
            initialName = cat.name,
            initialIcon = cat.icon,
            initialColorHex = cat.colorHex,
            showColorPicker = cat.parentId == null,
            onDismiss = { editingCategory = null },
            onConfirm = { newName, newIcon, newColor ->
                onUpdateCategory(cat.copy(name = newName, icon = newIcon, colorHex = newColor))
                editingCategory = null
            }
        )
    }

    confirmDeleteCat?.let { cat ->
        AlertDialog(
            onDismissRequest = { confirmDeleteCat = null },
            containerColor = colors.surfaceBg,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textMedium,
            title = { Text("Delete \"${cat.name}\"?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (cat.parentId == null) {
                        "Any existing transactions in this category will be moved cleanly to \"Other\"."
                    } else {
                        "Remove this subcategory? Existing transactions keep their main category."
                    },
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCategory(cat)
                    confirmDeleteCat = null
                }) {
                    Text("Delete", color = colors.expenseColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCat = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Full-screen dialog wrapper for editing/reordering categories or subcategories right during an entry.
 */
@Composable
fun InEntryCategoryManagerDialog(
    categories: List<CategoryEntity>,
    initialType: TransactionType,
    scopedParentCategory: CategoryEntity? = null,
    onAddCategory: (name: String, icon: String, type: TransactionType, parentId: Long?, colorHex: Long) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onReorderCategories: (List<CategoryEntity>) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            CategoryManagerContent(
                categories = categories,
                initialType = initialType,
                initialParentCategory = scopedParentCategory,
                onAddCategory = onAddCategory,
                onUpdateCategory = onUpdateCategory,
                onReorderCategories = onReorderCategories,
                onDeleteCategory = onDeleteCategory,
                onBack = onDismiss,
                showStatusBarPadding = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditDialog(
    title: String,
    initialName: String,
    initialIcon: String,
    initialColorHex: Long,
    showColorPicker: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, icon: String, colorHex: Long) -> Unit
) {
    val colors = LocalMoneyColors.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    var icon by remember(initialIcon) { mutableStateOf(initialIcon) }
    var selectedColor by remember(initialColorHex) { mutableLongStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBg,
        titleContentColor = colors.textPrimary,
        title = { Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = takeGraphemes(it, 2) },
                    label = { Text("Emoji / Icon (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showColorPicker) {
                    Text("Color", fontSize = 12.sp, color = colors.textMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CATEGORY_COLOR_SWATCHES.forEach { swatch ->
                            val isSelected = selectedColor == swatch
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(swatch))
                                    .then(
                                        if (isSelected) Modifier.border(2.5.dp, colors.textPrimary, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedColor = swatch }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onConfirm(name.trim(), icon.trim(), selectedColor) }
            ) {
                Text("Save", color = if (name.isNotBlank()) colors.accent else colors.textLight, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** Takes at most [maxGraphemes] user-perceived characters so multi-code-point emojis are never sliced mid-sequence. */
internal fun takeGraphemes(input: String, maxGraphemes: Int): String {
    if (input.isEmpty() || maxGraphemes <= 0) return ""
    var i = 0
    var count = 0
    while (i < input.length && count < maxGraphemes) {
        val cp = input.codePointAt(i)
        i += Character.charCount(cp)
        // Pair two regional indicator symbols (e.g. country flags like 🇮🇳) into one grapheme.
        if (cp in 0x1F1E6..0x1F1FF && i < input.length) {
            val next = input.codePointAt(i)
            if (next in 0x1F1E6..0x1F1FF) i += Character.charCount(next)
        }
        // Attach ZWJ sequences, variation selectors, skin-tone modifiers, tags, and combining marks.
        while (i < input.length) {
            val next = input.codePointAt(i)
            when {
                next == 0x200D -> {
                    i += Character.charCount(next)
                    if (i < input.length) i += Character.charCount(input.codePointAt(i))
                }
                next == 0xFE0E || next == 0xFE0F || next == 0x20E3 ||
                    next in 0x1F3FB..0x1F3FF || next in 0xE0020..0xE007F ||
                    Character.getType(next) in setOf(
                        Character.NON_SPACING_MARK.toInt(),
                        Character.ENCLOSING_MARK.toInt(),
                        Character.COMBINING_SPACING_MARK.toInt()
                    ) -> i += Character.charCount(next)
                else -> break
            }
        }
        count++
    }
    return input.substring(0, i)
}
