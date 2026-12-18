package com.autoflow.moneymanager.ui.screens.trans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.autoflow.moneymanager.data.local.entity.NoteEntity
import com.autoflow.moneymanager.ui.components.EmptyDataPlaceholder
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.pressBounce
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NoteScreen(
    notes: List<NoteEntity>,
    onNoteClick: (NoteEntity) -> Unit,
    onDeleteNote: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMoneyColors.current
    val fmt = remember { SimpleDateFormat("EEE, dd/MM/yy hh:mm a", Locale.ENGLISH) }
    var confirmDeleteNote by remember { mutableStateOf<NoteEntity?>(null) }

    if (notes.isEmpty()) {
        EmptyDataPlaceholder(
            message = "No data available.",
            modifier = modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 84.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(notes, key = { it.id }) { note ->
            val cardBg = if (colors.isDark) {
                if (note.colorHex == 0xFFFFFFFFL) colors.surfaceBg
                else lerp(colors.surfaceBg, Color(note.colorHex), 0.18f)
            } else {
                Color(note.colorHex)
            }
            Column(
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .pressBounce(0.98f)
                    .clip(RoundedCornerShape(6.dp))
                    .border(0.6.dp, colors.borderMain, RoundedCornerShape(6.dp))
                    .background(cardBg)
                    .clickable { onNoteClick(note) }
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.isPinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "Pinned",
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = note.title.ifBlank { "Note" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { confirmDeleteNote = note },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete",
                            tint = colors.textLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (note.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note.content,
                        fontSize = 13.sp,
                        color = colors.textStrong,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = fmt.format(Date(note.updatedAt)),
                    fontSize = 11.sp,
                    color = colors.textLight
                )
            }
        }
    }

    confirmDeleteNote?.let { note ->
        AlertDialog(
            onDismissRequest = { confirmDeleteNote = null },
            containerColor = colors.surfaceBg,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textMedium,
            title = { Text("Delete Note?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = "Are you sure you want to delete \"${note.title.ifBlank { "Note" }}\"?",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteNote(note.id)
                        confirmDeleteNote = null
                    }
                ) {
                    Text("Delete", color = colors.expenseColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteNote = null }) {
                    Text("Cancel", color = colors.textStrong)
                }
            }
        )
    }
}

@Composable
fun NoteEditorDialog(
    existingNote: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (NoteEntity) -> Unit
) {
    val colors = LocalMoneyColors.current
    var title by remember { mutableStateOf(existingNote?.title ?: "") }
    var content by remember { mutableStateOf(existingNote?.content ?: "") }
    var isPinned by remember { mutableStateOf(existingNote?.isPinned ?: false) }
    var colorHex by remember { mutableLongStateOf(existingNote?.colorHex ?: 0xFFFFFFFF) }

    val colorChoices = listOf(0xFFFFFFFFL, 0xFFFFF9C4L, 0xFFFFEBEE, 0xFFE8F5E9L, 0xFFE3F2FDL)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = colors.surfaceBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingNote == null) "New Note" else "Edit Note",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "Pin",
                            tint = if (isPinned) colors.accent else colors.iconMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Memo content") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorChoices.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (colorHex == hex) 2.dp else 1.dp,
                                    color = if (colorHex == hex) colors.accent else colors.borderMain,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 0.5.dp, color = colors.borderSub)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = colors.textMedium)
                    }
                    TextButton(onClick = {
                        if (title.isNotBlank() || content.isNotBlank()) {
                            onSave(
                                (existingNote ?: NoteEntity()).copy(
                                    title = title.trim(),
                                    content = content.trim(),
                                    colorHex = colorHex,
                                    isPinned = isPinned
                                )
                            )
                        }
                        onDismiss()
                    }) {
                        Text("Save", color = colors.accent, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
