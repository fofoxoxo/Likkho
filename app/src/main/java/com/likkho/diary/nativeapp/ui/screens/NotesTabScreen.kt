package com.likkho.diary.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Main Space Tab 1 — Quick Notes (`VaultMode.PRIMARY`).
 *
 * - Pure, silent Quick Notes (zero checklists, zero checkboxes, zero to-dos, zero notifications)
 * - Live search filtering
 * - Rectangular `+ Note` creation action & Home-Screen shortcut pinning (`Quick Notes`)
 */
@Composable
fun NotesTabScreen(
    notes: List<QuickNote>,
    searchQuery: String,
    vaultMode: VaultMode,
    repository: NativeVaultRepository,
    onNotesUpdated: (List<QuickNote>) -> Unit,
    datePattern: String = NativeVaultRepository.DEFAULT_HOMEPAGE_DATE_FORMAT,
    timePattern: String = NativeVaultRepository.DEFAULT_HOMEPAGE_TIME_FORMAT,
    onRequestCreateNote: (() -> Unit)? = null,
    onRequestEditNote: ((QuickNote) -> Unit)? = null,
    onRequestDeleteNote: ((QuickNote) -> Unit)? = null,
    externalFeedbackBanner: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var isCreatingNote by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<QuickNote?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<QuickNote?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    fun triggerCreateNote() {
        if (onRequestCreateNote != null) onRequestCreateNote() else isCreatingNote = true
    }

    fun triggerEditNote(note: QuickNote) {
        if (onRequestEditNote != null) onRequestEditNote(note) else editingNote = note
    }

    fun triggerDeleteNote(note: QuickNote) {
        if (onRequestDeleteNote != null) onRequestDeleteNote(note) else pendingDeleteNote = note
    }

    BackHandler(
        enabled = isCreatingNote || editingNote != null || pendingDeleteNote != null
    ) {
        when {
            pendingDeleteNote != null -> pendingDeleteNote = null
            isCreatingNote || editingNote != null -> {
                isCreatingNote = false
                editingNote = null
            }
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2800L)
            feedbackBanner = null
        }
    }

    fun persistSilently(
        nextNotes: List<QuickNote>,
        feedback: String?
    ) {
        onNotesUpdated(nextNotes)
        scope.launch(Dispatchers.IO) {
            repository.saveQuickNotes(vaultMode, nextNotes)
            QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(context, nextNotes)
        }
        if (!feedback.isNullOrBlank()) {
            feedbackBanner = feedback
        }
    }

    val filteredNotes = remember(notes, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        notes
            .filter { note ->
                if (q.isEmpty()) return@filter true
                note.title.lowercase(Locale.getDefault()).contains(q) ||
                    note.content.lowercase(Locale.getDefault()).contains(q) ||
                    note.items.any { it.text.lowercase(Locale.getDefault()).contains(q) }
            }
            .sortedByDescending { maxOf(it.updatedAt, it.createdAt) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val activeFeedback = externalFeedbackBanner?.takeIf { it.isNotBlank() } ?: feedbackBanner
            if (!activeFeedback.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.emerald.copy(alpha = 0.08f))
                        .border(LikkhoHairlineBorder, colors.emerald, RectangleShape)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = colors.emerald,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = activeFeedback,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (filteredNotes.isEmpty()) {
                NotesEmptyState(
                    hasSearchQuery = searchQuery.trim().isNotEmpty(),
                    searchQuery = searchQuery,
                    onCreateNote = { triggerCreateNote() },
                    onPinShortcut = {
                        val pinned = QuickNoteSystemSync.requestPinHomeScreenShortcut(context)
                        feedbackBanner = if (pinned) {
                            "Quick Notes shortcut requested."
                        } else {
                            "Shortcut pinning is not supported on this launcher."
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 12.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = filteredNotes,
                        key = { it.id }
                    ) { note ->
                        EverydayNoteCard(
                            note = note,
                            datePattern = datePattern,
                            timePattern = timePattern,
                            onEdit = { triggerEditNote(note) },
                            onDelete = { triggerDeleteNote(note) }
                        )
                    }
                }
            }
        }

        // Bottom-Right Floating Action Button (+ Add Note)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .height(44.dp)
                .shadow(4.dp, RectangleShape)
                .background(colors.accent)
                .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                .clickable { triggerCreateNote() }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Add Note",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "Add Note",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White
            )
        }
    }

    if (isCreatingNote || editingNote != null) {
        QuickNoteModal(
            initialNote = editingNote,
            onDismiss = {
                isCreatingNote = false
                editingNote = null
            },
            onSave = { saved ->
                val cleanSaved = saved.copy(
                    isChecklist = false,
                    items = emptyList(),
                    isDone = false,
                    isPinnedToNotification = false
                )
                val exists = notes.any { it.id == cleanSaved.id }
                val nextNotes = if (exists) {
                    notes.map { if (it.id == cleanSaved.id) cleanSaved else it }
                } else {
                    listOf(cleanSaved) + notes
                }
                persistSilently(
                    nextNotes = nextNotes,
                    feedback = "Quick Note saved."
                )
                isCreatingNote = false
                editingNote = null
            }
        )
    }

    pendingDeleteNote?.let { target ->
        val previewLabel = target.title.trim()
            .takeIf { it.isNotEmpty() && !it.startsWith("Quick Note ·") }
            ?: target.content.trim().lineSequence().firstOrNull()?.take(36)?.takeIf { it.isNotBlank() }
            ?: "this note"
        LikkhoHairlineDialog(
            onDismissRequest = { pendingDeleteNote = null },
            title = "Delete Note",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson,
            maxWidth = 380.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { pendingDeleteNote = null }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Delete",
                    bgColor = colors.crimson,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val remaining = notes.filterNot { it.id == target.id }
                        persistSilently(
                            nextNotes = remaining,
                            feedback = "Deleted note."
                        )
                        pendingDeleteNote = null
                    }
                )
            }
        ) {
            Text(
                text = "Delete \"$previewLabel\" permanently?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.text
            )
        }
    }
}

@Composable
private fun EverydayNoteCard(
    note: QuickNote,
    datePattern: String,
    timePattern: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val stampMs = note.updatedAt.takeIf { it > 0L } ?: note.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
    val formattedStamp = remember(stampMs, datePattern, timePattern) {
        runCatching {
            SimpleDateFormat("$datePattern · $timePattern", Locale.ENGLISH).format(Date(stampMs))
        }.getOrElse {
            SimpleDateFormat("dd MMM yyyy · hh:mm:ss a", Locale.ENGLISH).format(Date(stampMs))
        }
    }
    val customHeading = remember(note.id, note.title) {
        note.title.trim().takeIf { it.isNotEmpty() && !it.startsWith("Quick Note ·") }
    }
    val bodyText = remember(note.id, note.content, note.items) {
        note.content
            .ifBlank { note.items.joinToString("\n") { it.text } }
            .ifBlank { "Empty note" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable { onEdit() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = formattedStamp,
                    style = TextStyle(
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.muted,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onEdit() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit note",
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete note",
                        tint = colors.crimson,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

        if (!customHeading.isNullOrBlank()) {
            Text(
                text = customHeading,
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.text
            )
        }

        Text(
            text = bodyText,
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = colors.text,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                .padding(10.dp)
        )
    }
}

@Composable
private fun NotesEmptyState(
    hasSearchQuery: Boolean,
    searchQuery: String,
    onCreateNote: () -> Unit,
    onPinShortcut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(colors.bg)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasSearchQuery) Icons.Outlined.Search else Icons.Outlined.Description,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasSearchQuery) "No matching notes" else "No Quick Notes Yet",
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = colors.text,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasSearchQuery) {
                    "No quick notes match \"${searchQuery.trim()}\"."
                } else {
                    "Quick Notes stay private and silent with zero notifications. Capture anytime via the Quick Notes shortcut or Quick Settings tile."
                },
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.muted,
                textAlign = TextAlign.Center
            )
            if (!hasSearchQuery) {
                Spacer(modifier = Modifier.height(16.dp))
                LikkhoDialogPrimaryButton(
                    text = "Add Note",
                    leadingIcon = Icons.Outlined.Add,
                    onClick = onCreateNote
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onPinShortcut() }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Pin Quick Notes Shortcut",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.accent
                    )
                }
            }
        }
    }
}
