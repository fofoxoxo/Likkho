package com.likkho.diary.nativeapp.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.ui.components.LikkhoDatePickerDialog
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.components.LikkhoTimePickerDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Native Compose To-Do Creator / Editor Modal.
 * Pure To-Dos only (no checklists, no checkboxes, no task terminology).
 * Supports optional persistent notification pinning (`isPinnedToNotification`),
 * due/reminder alarms (`dueAtMs` / `reminderAtMs`), and priority pinning (`pinned`).
 */
@Composable
fun TodoModal(
    initialTodo: TodoItem? = null,
    scrimColor: Color = Color.Black.copy(alpha = 0.54f),
    onDismiss: () -> Unit,
    onSave: (TodoItem) -> Unit
) {
    val colors = LikkhoTheme.colors
    val haptic = LocalHapticFeedback.current
    val titleFocusRequester = remember { FocusRequester() }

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
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showDueDatePicker by remember { mutableStateOf(false) }
    var showDueTimePicker by remember { mutableStateOf(false) }
    var pendingYear by remember { mutableIntStateOf(0) }
    var pendingMonth by remember { mutableIntStateOf(0) }
    var pendingDay by remember { mutableIntStateOf(1) }

    LaunchedEffect(Unit) {
        titleFocusRequester.requestFocus()
    }

    fun openDueDateTimePicker() {
        showDueDatePicker = true
    }

    fun submitTodo() {
        val trimmedTitle = title.trim()
        val finalContent = content.trim()
        if (finalContent.isEmpty() && trimmedTitle.isEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            errorMsg = "Please enter a to-do title or details."
            return
        }

        val now = System.currentTimeMillis()
        val isDone = initialTodo?.isCompleted ?: false
        val firstLine = finalContent.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        val fallbackTitle = firstLine?.take(48)
            ?: "To-Do · ${SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(now))}"

        val saved = TodoItem(
            id = initialTodo?.id ?: "todo_${now}_${UUID.randomUUID().toString().take(4)}",
            title = trimmedTitle.ifEmpty { fallbackTitle },
            content = finalContent,
            isChecklist = false,
            items = emptyList(),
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
        title = if (initialTodo != null) "Edit To-Do" else "New To-Do",
        leadingIcon = Icons.Outlined.EventNote,
        maxWidth = 460.dp,
        maxHeight = 620.dp,
        bodyPadding = 16.dp,
        scrimColor = scrimColor,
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

        // Title
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "TO-DO TITLE",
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
                                    text = "What's on your to-do?",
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
                        fontFamily = if (dueAtMs != null) LikkhoTheme.dateTimeFont else LikkhoFontFamilies.Sans,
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

        // To-Do Details
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "DETAILS (OPTIONAL)",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 136.dp)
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
                        .heightIn(min = 112.dp),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.TopStart
                        ) {
                            if (content.isEmpty()) {
                                Text(
                                    text = "Add details or notes...",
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
        }
    }

    if (showDueDatePicker) {
        val base = remember(dueAtMs) {
            Calendar.getInstance().apply {
                timeInMillis = dueAtMs ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        LikkhoDatePickerDialog(
            initialYear = base.get(Calendar.YEAR),
            initialMonth = base.get(Calendar.MONTH),
            initialDayOfMonth = base.get(Calendar.DAY_OF_MONTH),
            title = "Due Date",
            subtitle = "TO-DO ALERT",
            confirmText = "Next",
            scrimColor = scrimColor,
            onDismiss = { showDueDatePicker = false },
            onConfirm = { year, month, dayOfMonth ->
                pendingYear = year
                pendingMonth = month
                pendingDay = dayOfMonth
                showDueDatePicker = false
                showDueTimePicker = true
            }
        )
    }

    if (showDueTimePicker) {
        val base = remember(dueAtMs) {
            Calendar.getInstance().apply {
                timeInMillis = dueAtMs ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        LikkhoTimePickerDialog(
            initialHour24 = base.get(Calendar.HOUR_OF_DAY),
            initialMinute = base.get(Calendar.MINUTE),
            title = "Due Time",
            subtitle = "TO-DO ALERT",
            confirmText = "Set Alert",
            scrimColor = scrimColor,
            onDismiss = { showDueTimePicker = false },
            onConfirm = { hourOfDay, minute ->
                val picked = Calendar.getInstance().apply {
                    set(Calendar.YEAR, pendingYear)
                    set(Calendar.MONTH, pendingMonth)
                    set(Calendar.DAY_OF_MONTH, pendingDay)
                    set(Calendar.HOUR_OF_DAY, hourOfDay)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                dueAtMs = picked.timeInMillis
                showDueTimePicker = false
            }
        )
    }
}
