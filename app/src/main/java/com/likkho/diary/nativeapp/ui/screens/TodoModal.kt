package com.likkho.diary.nativeapp.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.model.TodoChecklistEntry
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Native Compose To-Do & Checklist Creator / Editor Modal.
 * Supports optional persistent notification pinning (`isPinnedToNotification`),
 * due/reminder alarms (`dueAtMs` / `reminderAtMs`), and task priority pinning (`pinned`).
 */
@Composable
fun TodoModal(
    initialTodo: TodoItem? = null,
    initialIsChecklist: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (TodoItem) -> Unit
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val titleFocusRequester = remember { FocusRequester() }

    var isChecklist by remember(initialTodo?.id, initialIsChecklist) {
        mutableStateOf(initialTodo?.isChecklist ?: initialIsChecklist)
    }
    var pinned by remember(initialTodo?.id) {
        mutableStateOf(initialTodo?.pinned ?: false)
    }
    var isPinnedToNotification by remember(initialTodo?.id) {
        mutableStateOf(initialTodo?.isPinnedToNotification ?: false)
    }
    var dueAtMs by remember(initialTodo?.id) {
        mutableStateOf(initialTodo?.reminderAtMs ?: initialTodo?.dueAtMs)
    }

    var title by remember(initialTodo?.id) { mutableStateOf(initialTodo?.title ?: "") }
    var content by remember(initialTodo?.id) {
        mutableStateOf(
            when {
                !initialTodo?.content.isNullOrBlank() -> initialTodo!!.content
                !initialTodo?.items.isNullOrEmpty() -> initialTodo!!.items.joinToString("\n") { it.text }
                else -> ""
            }
        )
    }
    var items by remember(initialTodo?.id) {
        mutableStateOf(
            if (!initialTodo?.items.isNullOrEmpty()) {
                initialTodo!!.items
            } else {
                listOf(
                    TodoChecklistEntry(
                        id = "todo_step_${System.currentTimeMillis()}_1",
                        text = "",
                        checked = false
                    )
                )
            }
        )
    }
    var newEntryInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        titleFocusRequester.requestFocus()
    }

    fun switchMode(toChecklist: Boolean) {
        if (isChecklist == toChecklist) return
        if (toChecklist) {
            val lines = content
                .split('\n')
                .map { it.trim().removePrefix("[ ] ").removePrefix("[x] ").trim() }
                .filter { it.isNotEmpty() }
            if (lines.isNotEmpty()) {
                items = lines.mapIndexed { idx, text ->
                    TodoChecklistEntry(
                        id = "todo_step_${System.currentTimeMillis()}_$idx",
                        text = text,
                        checked = false
                    )
                }
            }
        } else {
            val joined = items.map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
            if (joined.isNotEmpty()) {
                content = joined
            }
        }
        errorMsg = null
        isChecklist = toChecklist
    }

    fun addChecklistItem() {
        val trimmed = newEntryInput.trim()
        if (trimmed.isEmpty()) return
        items = items + TodoChecklistEntry(
            id = "todo_step_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            text = trimmed,
            checked = false
        )
        newEntryInput = ""
    }

    fun openDueDateTimePicker() {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dueAtMs ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val is24Hour = DateFormat.is24HourFormat(context)
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val picked = Calendar.getInstance().apply {
                            set(Calendar.YEAR, year)
                            set(Calendar.MONTH, month)
                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                            set(Calendar.HOUR_OF_DAY, hourOfDay)
                            set(Calendar.MINUTE, minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        dueAtMs = picked.timeInMillis
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    is24Hour
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun submitTodo() {
        val trimmedTitle = title.trim()
        val finalItems: List<TodoChecklistEntry>
        val finalContent: String

        if (isChecklist) {
            val cleaned = items.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }.toMutableList()
            val pendingLine = newEntryInput.trim()
            if (pendingLine.isNotEmpty()) {
                cleaned.add(
                    TodoChecklistEntry(
                        id = "todo_step_${System.currentTimeMillis()}_last",
                        text = pendingLine,
                        checked = false
                    )
                )
            }
            if (cleaned.isEmpty() && trimmedTitle.isEmpty()) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                errorMsg = "Please enter a to-do title or checklist step."
                return
            }
            finalItems = cleaned
            finalContent = cleaned.joinToString("\n") { if (it.checked) "[x] ${it.text}" else "[ ] ${it.text}" }
        } else {
            finalContent = content.trim()
            if (finalContent.isEmpty() && trimmedTitle.isEmpty()) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                errorMsg = "Please enter a to-do title or task details."
                return
            }
            val lines = if (finalContent.isNotEmpty()) {
                finalContent.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            } else {
                emptyList()
            }
            finalItems = lines.mapIndexed { idx, line ->
                TodoChecklistEntry(id = "line_$idx", text = line, checked = false)
            }
        }

        val now = System.currentTimeMillis()
        val isDone = if (isChecklist && finalItems.isNotEmpty()) {
            finalItems.all { it.checked }
        } else {
            initialTodo?.isCompleted ?: false
        }
        val fallbackTitle = finalItems.firstOrNull()?.text?.take(48)
            ?: "To-Do · ${SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(now))}"

        val saved = TodoItem(
            id = initialTodo?.id ?: "todo_${now}_${UUID.randomUUID().toString().take(4)}",
            title = trimmedTitle.ifEmpty { fallbackTitle },
            content = finalContent,
            isChecklist = isChecklist,
            items = finalItems,
            isCompleted = isDone,
            completedAt = if (isDone) (initialTodo?.completedAt ?: now) else null,
            pinned = pinned,
            isPinnedToNotification = isPinnedToNotification,
            dueAtMs = dueAtMs,
            reminderAtMs = dueAtMs,
            createdAt = initialTodo?.createdAt ?: now,
            updatedAt = now
        )
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onSave(saved)
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = when {
            initialTodo != null -> if (isChecklist) "Edit Checklist To-Do" else "Edit To-Do"
            isChecklist -> "New Checklist To-Do"
            else -> "New To-Do"
        },
        leadingIcon = if (isChecklist) Icons.Outlined.CheckBox else Icons.Outlined.TaskAlt,
        maxWidth = 460.dp,
        maxHeight = 660.dp,
        bodyPadding = 16.dp,
        footer = {
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .background(if (isPinnedToNotification) colors.accent.copy(alpha = 0.10f) else colors.bg)
                    .border(
                        LikkhoHairlineBorder,
                        if (isPinnedToNotification) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { isPinnedToNotification = !isPinnedToNotification }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isPinnedToNotification) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    tint = if (isPinnedToNotification) colors.accent else colors.muted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isPinnedToNotification) "Notif On" else "Notif Off",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = if (isPinnedToNotification) colors.accent else colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save",
                onClick = { submitTodo() },
                leadingIcon = Icons.Outlined.Check
            )
        }
    ) {
        if (!errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg!!,
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = colors.crimson,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.crimson.copy(alpha = 0.08f))
                    .border(LikkhoHairlineBorder, colors.crimson, RectangleShape)
                    .padding(10.dp)
            )
        }

        // Single Task vs Checklist Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(LikkhoHairlineBorder, colors.border, RectangleShape),
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .background(if (!isChecklist) colors.accent.copy(alpha = 0.12f) else colors.surface)
                    .clickable { switchMode(false) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.TaskAlt,
                    contentDescription = null,
                    tint = if (!isChecklist) colors.accent else colors.muted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Task",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = if (!isChecklist) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                    color = if (!isChecklist) colors.accent else colors.muted
                )
            }
            Box(
                modifier = Modifier
                    .width(LikkhoHairlineBorder)
                    .height(36.dp)
                    .background(colors.border)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .background(if (isChecklist) colors.accent.copy(alpha = 0.12f) else colors.surface)
                    .clickable { switchMode(true) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckBox,
                    contentDescription = null,
                    tint = if (isChecklist) colors.accent else colors.muted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Checklist",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = if (isChecklist) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                    color = if (isChecklist) colors.accent else colors.muted
                )
            }
        }

        // Title
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "TASK TITLE",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMsg = null
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = colors.text
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocusRequester),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "What needs to get done?",
                                    fontFamily = LikkhoFontFamilies.Sans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = colors.muted.copy(alpha = 0.62f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
        }

        // Options Row: Pin Priority & Due Reminder
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .background(if (pinned) colors.accent.copy(alpha = 0.10f) else colors.surface)
                    .border(
                        LikkhoHairlineBorder,
                        if (pinned) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { pinned = !pinned }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = null,
                    tint = if (pinned) colors.accent else colors.muted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (pinned) "Pinned" else "Pin",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = if (pinned) colors.accent else colors.text
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .background(if (dueAtMs != null) colors.accent.copy(alpha = 0.10f) else colors.surface)
                    .border(
                        LikkhoHairlineBorder,
                        if (dueAtMs != null) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { openDueDateTimePicker() }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Alarm,
                        contentDescription = null,
                        tint = if (dueAtMs != null) colors.accent else colors.muted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = dueAtMs?.let {
                            SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(it))
                        } ?: "Set Due Alert (Optional)",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (dueAtMs != null) colors.accent else colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (dueAtMs != null) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear due alert",
                        tint = colors.muted,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable { dueAtMs = null }
                    )
                }
            }
        }

        // Task Details or Checklist
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = if (isChecklist) "STEPS" else "DETAILS (OPTIONAL)",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )

            if (!isChecklist) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .padding(12.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    BasicTextField(
                        value = content,
                        onValueChange = {
                            content = it
                            errorMsg = null
                        },
                        textStyle = TextStyle(
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = colors.text
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopStart
                            ) {
                                if (content.isEmpty()) {
                                    Text(
                                        text = "Add context, subtasks, or links...",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 12.sp,
                                        lineHeight = 19.sp,
                                        color = colors.muted.copy(alpha = 0.62f)
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEachIndexed { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(if (item.checked) colors.emerald else colors.bg)
                                    .border(
                                        LikkhoHairlineBorder,
                                        if (item.checked) colors.emerald else colors.border,
                                        RectangleShape
                                    )
                                    .clickable {
                                        items = items.map {
                                            if (it.id == item.id) it.copy(checked = !it.checked) else it
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.checked) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .background(colors.bg)
                                    .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (item.text.isEmpty()) {
                                    Text(
                                        text = "Step ${idx + 1}",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 12.sp,
                                        color = colors.muted
                                    )
                                }
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { updatedText ->
                                        items = items.map {
                                            if (it.id == item.id) it.copy(text = updatedText) else it
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 12.sp,
                                        color = if (item.checked) colors.muted else colors.text,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (items.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { items = items.filterNot { it.id == item.id } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remove step",
                                        tint = colors.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (newEntryInput.isEmpty()) {
                                Text(
                                    text = "Add step & press Enter...",
                                    fontFamily = LikkhoFontFamilies.Sans,
                                    fontSize = 12.sp,
                                    color = colors.muted
                                )
                            }
                            BasicTextField(
                                value = newEntryInput,
                                onValueChange = {
                                    newEntryInput = it
                                    errorMsg = null
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = LikkhoFontFamilies.Sans,
                                    fontSize = 12.sp,
                                    color = colors.text
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { addChecklistItem() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .alpha(if (newEntryInput.trim().isEmpty()) 0.45f else 1f)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable(enabled = newEntryInput.trim().isNotEmpty()) { addChecklistItem() }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Add",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }
    }
}
