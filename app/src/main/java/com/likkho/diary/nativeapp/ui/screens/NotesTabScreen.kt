package com.likkho.diary.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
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
import com.likkho.diary.nativeapp.ui.components.LikkhoFloatingToast
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal data class QuickNoteDayBucket(
    val dayKey: String,
    val dayStartMs: Long,
    val notes: List<QuickNote>
)

internal fun quickNoteOriginTimestampMs(note: QuickNote): Long =
    note.createdAt.takeIf { it > 0L }
        ?: note.updatedAt.takeIf { it > 0L }
        ?: System.currentTimeMillis()

internal fun quickNoteDisplayTimestampMs(note: QuickNote): Long =
    note.updatedAt.takeIf { it > 0L }
        ?: note.createdAt.takeIf { it > 0L }
        ?: System.currentTimeMillis()

internal fun localDayKeyAndMidnight(epochMs: Long): Pair<String, Long> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = epochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val key = String.format(
        Locale.ENGLISH,
        "%04d-%02d-%02d",
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
    return key to cal.timeInMillis
}

internal fun shiftLocalDays(dayStartMs: Long, deltaDays: Int): String {
    val cal = Calendar.getInstance().apply {
        timeInMillis = dayStartMs
        add(Calendar.DAY_OF_YEAR, deltaDays)
    }
    return localDayKeyAndMidnight(cal.timeInMillis).first
}

internal fun formatWrappedDayTitle(
    dayKey: String,
    dayStartMs: Long,
    yesterdayKey: String,
    datePattern: String
): String {
    val dateLabel = runCatching {
        SimpleDateFormat(datePattern, Locale.ENGLISH).format(Date(dayStartMs))
    }.getOrElse {
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(dayStartMs))
    }
    return if (dayKey == yesterdayKey) "Yesterday · $dateLabel" else dateLabel
}

internal fun quickNoteMatchesQuery(
    note: QuickNote,
    queryLower: String,
    datePattern: String
): Boolean {
    if (queryLower.isEmpty()) return true
    if (note.title.lowercase(Locale.getDefault()).contains(queryLower)) return true
    if (note.content.lowercase(Locale.getDefault()).contains(queryLower)) return true
    if (note.items.any { it.text.lowercase(Locale.getDefault()).contains(queryLower) }) return true
    if (note.isVoiceNote && ("voice".contains(queryLower) || "audio".contains(queryLower) || "mic".contains(queryLower))) {
        return true
    }
    val originMs = quickNoteOriginTimestampMs(note)
    val dateText = runCatching {
        SimpleDateFormat(datePattern, Locale.ENGLISH).format(Date(originMs))
    }.getOrElse {
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(originMs))
    }.lowercase(Locale.getDefault())
    return dateText.contains(queryLower)
}

/**
 * Main Space Tab 1 — Quick Notes (`VaultMode.PRIMARY`).
 *
 * - Today's quick notes appear as individual cards at the top.
 * - As soon as a calendar day passes, all quick notes from each past day automatically
 *   wrap into a single date-grouped log card (`03 Dec 2026`, `02 Dec 2026`, ...).
 * - Tapping any wrapped date log opens all entries written on that date for reading/editing.
 * - Pure, silent Quick Notes (zero checklists, zero checkboxes, zero to-dos, zero notifications).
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
    nowMs: Long? = null,
    playerController: VoiceNotePlayerController? = null,
    onRequestCreateNote: (() -> Unit)? = null,
    onRequestVoiceNote: (() -> Unit)? = null,
    onRequestReadNote: ((QuickNote) -> Unit)? = null,
    onRequestEditNote: ((QuickNote) -> Unit)? = null,
    onRequestDeleteNote: ((QuickNote) -> Unit)? = null,
    onRequestOpenWrappedDay: ((String) -> Unit)? = null,
    externalFeedbackBanner: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val effectivePlayerController = if (playerController != null) {
        playerController
    } else {
        rememberVoiceNotePlayerController(repository)
    }

    var fallbackNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(nowMs == null) {
        if (nowMs == null) {
            while (true) {
                fallbackNowMs = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }
    val effectiveNowMs = nowMs ?: fallbackNowMs

    var isCreatingNote by remember { mutableStateOf(false) }
    var readingNote by remember { mutableStateOf<QuickNote?>(null) }
    var editingNote by remember { mutableStateOf<QuickNote?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<QuickNote?>(null) }
    var selectedWrappedDayKey by remember { mutableStateOf<String?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    fun triggerCreateNote() {
        if (onRequestCreateNote != null) onRequestCreateNote() else isCreatingNote = true
    }

    fun triggerReadNote(note: QuickNote) {
        if (onRequestReadNote != null) onRequestReadNote(note) else readingNote = note
    }

    fun triggerEditNote(note: QuickNote) {
        if (onRequestEditNote != null) onRequestEditNote(note) else editingNote = note
    }

    fun triggerDeleteNote(note: QuickNote) {
        if (onRequestDeleteNote != null) onRequestDeleteNote(note) else pendingDeleteNote = note
    }

    fun triggerOpenWrappedDay(dayKey: String) {
        if (onRequestOpenWrappedDay != null) {
            onRequestOpenWrappedDay(dayKey)
        } else {
            selectedWrappedDayKey = dayKey
        }
    }

    BackHandler(
        enabled = isCreatingNote ||
            editingNote != null ||
            readingNote != null ||
            pendingDeleteNote != null ||
            selectedWrappedDayKey != null
    ) {
        when {
            pendingDeleteNote != null -> pendingDeleteNote = null
            isCreatingNote || editingNote != null || readingNote != null -> {
                isCreatingNote = false
                editingNote = null
                readingNote = null
            }
            selectedWrappedDayKey != null -> selectedWrappedDayKey = null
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

    val (todayKey, todayMidnightMs) = remember(effectiveNowMs) {
        localDayKeyAndMidnight(effectiveNowMs)
    }
    val yesterdayKey = remember(todayMidnightMs) {
        shiftLocalDays(todayMidnightMs, -1)
    }

    val queryLower = remember(searchQuery) {
        searchQuery.trim().lowercase(Locale.getDefault())
    }

    val filteredNotes = remember(notes, queryLower, datePattern) {
        notes.filter { note -> quickNoteMatchesQuery(note, queryLower, datePattern) }
    }

    val todayNotes = remember(filteredNotes, todayKey) {
        filteredNotes
            .filter { note ->
                localDayKeyAndMidnight(quickNoteOriginTimestampMs(note)).first >= todayKey
            }
            .sortedByDescending { maxOf(it.updatedAt, it.createdAt) }
    }

    val wrappedPastDays = remember(filteredNotes, todayKey) {
        val grouped = LinkedHashMap<String, Pair<Long, MutableList<QuickNote>>>()
        filteredNotes.forEach { note ->
            val originMs = quickNoteOriginTimestampMs(note)
            val (dayKey, dayStartMs) = localDayKeyAndMidnight(originMs)
            if (dayKey < todayKey) {
                val entry = grouped[dayKey]
                if (entry == null) {
                    grouped[dayKey] = dayStartMs to mutableListOf(note)
                } else {
                    entry.second.add(note)
                }
            }
        }
        grouped.entries
            .map { (dayKey, pair) ->
                QuickNoteDayBucket(
                    dayKey = dayKey,
                    dayStartMs = pair.first,
                    notes = pair.second.sortedBy { quickNoteOriginTimestampMs(it) }
                )
            }
            .sortedByDescending { it.dayStartMs }
    }

    val activeFeedback = externalFeedbackBanner?.takeIf { it.isNotBlank() } ?: feedbackBanner

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (todayNotes.isEmpty() && wrappedPastDays.isEmpty()) {
                NotesEmptyState(
                    hasSearchQuery = queryLower.isNotEmpty(),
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
                    if (todayNotes.isNotEmpty()) {
                        if (wrappedPastDays.isNotEmpty()) {
                            item(key = "section_today") {
                                NotesSectionLabel(
                                    label = "TODAY",
                                    countText = "${todayNotes.size}"
                                )
                            }
                        }
                        items(
                            items = todayNotes,
                            key = { it.id }
                        ) { note ->
                            if (note.isVoiceNote) {
                                EverydayVoiceNoteCard(
                                    note = note,
                                    playerController = effectivePlayerController,
                                    datePattern = datePattern,
                                    timePattern = timePattern,
                                    compactTimeOnly = false,
                                    showInlineActionButtons = false,
                                    onEditMetadata = { triggerEditNote(note) },
                                    onDelete = { triggerDeleteNote(note) }
                                )
                            } else {
                                EverydayNoteCard(
                                    note = note,
                                    datePattern = datePattern,
                                    timePattern = timePattern,
                                    onRead = { triggerReadNote(note) },
                                    onEdit = { triggerEditNote(note) },
                                    onDelete = { triggerDeleteNote(note) }
                                )
                            }
                        }
                    }

                    if (wrappedPastDays.isNotEmpty()) {
                        item(key = "section_previous_days") {
                            NotesSectionLabel(
                                label = "PREVIOUS DAYS",
                                countText = "${wrappedPastDays.size} ${if (wrappedPastDays.size == 1) "day" else "days"}",
                                modifier = Modifier.padding(top = if (todayNotes.isNotEmpty()) 6.dp else 0.dp)
                            )
                        }
                        items(
                            items = wrappedPastDays,
                            key = { "wrapped_${it.dayKey}" }
                        ) { bucket ->
                            WrappedDayLogCard(
                                bucket = bucket,
                                yesterdayKey = yesterdayKey,
                                datePattern = datePattern,
                                isFiltered = queryLower.isNotEmpty(),
                                onClick = { triggerOpenWrappedDay(bucket.dayKey) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom-Right Floating Action Cluster (Mic + Add Note)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onRequestVoiceNote != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(4.dp, RectangleShape)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onRequestVoiceNote() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Record Voice Note",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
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

        LikkhoFloatingToast(
            message = activeFeedback,
            bottomPadding = 76.dp,
            onDismiss = { feedbackBanner = null }
        )
    }

    selectedWrappedDayKey?.let { dayKey ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
        )
        QuickNotesWrappedDayPage(
            dayKey = dayKey,
            allNotes = notes,
            searchQuery = searchQuery,
            yesterdayKey = yesterdayKey,
            datePattern = datePattern,
            timePattern = timePattern,
            playerController = effectivePlayerController,
            onDismiss = { selectedWrappedDayKey = null },
            onReadNote = { note -> triggerReadNote(note) },
            onEditNote = { note -> triggerEditNote(note) },
            onDeleteNote = { note -> triggerDeleteNote(note) }
        )
    }

    val activeEditVoice = editingNote?.takeIf { it.isVoiceNote }
    if (activeEditVoice != null) {
        VoiceNoteEditMetadataModal(
            note = activeEditVoice,
            onDismiss = { editingNote = null },
            onSave = { updatedVoice ->
                val nextNotes = notes.map { if (it.id == updatedVoice.id) updatedVoice else it }
                persistSilently(
                    nextNotes = nextNotes,
                    feedback = "Voice Note updated."
                )
                editingNote = null
            }
        )
    } else if (isCreatingNote || editingNote != null || readingNote != null) {
        QuickNoteModal(
            initialNote = editingNote ?: readingNote,
            initialReadOnly = readingNote != null && editingNote == null && !isCreatingNote,
            datePattern = datePattern,
            timePattern = timePattern,
            onDismiss = {
                isCreatingNote = false
                editingNote = null
                readingNote = null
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
                readingNote = null
            }
        )
    }

    pendingDeleteNote?.let { target ->
        val previewLabel = target.title.trim()
            .takeIf { it.isNotEmpty() && !it.startsWith("Quick Note ·") }
            ?: (if (target.isVoiceNote) "this voice note" else null)
            ?: target.content.trim().lineSequence().firstOrNull()?.take(36)?.takeIf { it.isNotBlank() }
            ?: "this note"
        LikkhoHairlineDialog(
            onDismissRequest = { pendingDeleteNote = null },
            title = if (target.isVoiceNote) "Delete Voice Note" else "Delete Note",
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
                        if (target.isVoiceNote) {
                            if (effectivePlayerController.activeNoteId == target.id) {
                                effectivePlayerController.stop()
                            }
                            scope.launch(Dispatchers.IO) {
                                repository.deleteQuickVoiceAudioFile(target.audioFileId, target.audioFormat)
                            }
                        }
                        val remaining = notes.filterNot { it.id == target.id }
                        persistSilently(
                            nextNotes = remaining,
                            feedback = if (target.isVoiceNote) "Deleted voice note." else "Deleted note."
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
private fun NotesSectionLabel(
    label: String,
    countText: String,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.9.sp,
            color = colors.muted
        )
        Text(
            text = countText,
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            color = colors.muted
        )
    }
}

@Composable
private fun WrappedDayLogCard(
    bucket: QuickNoteDayBucket,
    yesterdayKey: String,
    datePattern: String,
    isFiltered: Boolean,
    onClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val dayTitle = remember(bucket.dayKey, bucket.dayStartMs, yesterdayKey, datePattern) {
        formatWrappedDayTitle(bucket.dayKey, bucket.dayStartMs, yesterdayKey, datePattern)
    }
    val entryCountLabel = remember(bucket.notes.size, isFiltered) {
        if (isFiltered) {
            "${bucket.notes.size} ${if (bucket.notes.size == 1) "match" else "matches"}"
        } else {
            "${bucket.notes.size} ${if (bucket.notes.size == 1) "entry" else "entries"}"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(colors.accent.copy(alpha = 0.08f))
                    .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.45f), RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Book,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = dayTitle,
                style = TextStyle(
                    fontFamily = LikkhoTheme.dateTimeFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colors.text,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(colors.accent.copy(alpha = 0.09f))
                    .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.38f), RectangleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = entryCountLabel,
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = colors.accent
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Open day log",
                tint = colors.muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun QuickNotesWrappedDayPage(
    dayKey: String,
    allNotes: List<QuickNote>,
    searchQuery: String,
    yesterdayKey: String,
    datePattern: String,
    timePattern: String,
    playerController: VoiceNotePlayerController,
    onDismiss: () -> Unit,
    onReadNote: (QuickNote) -> Unit,
    onEditNote: (QuickNote) -> Unit,
    onDeleteNote: (QuickNote) -> Unit
) {
    val colors = LikkhoTheme.colors
    var showAllEntriesDespiteSearch by remember(dayKey, searchQuery) { mutableStateOf(false) }

    val allDayNotes = remember(allNotes, dayKey) {
        allNotes
            .filter { note -> localDayKeyAndMidnight(quickNoteOriginTimestampMs(note)).first == dayKey }
            .sortedBy { quickNoteOriginTimestampMs(it) }
    }

    LaunchedEffect(allDayNotes.size) {
        if (allDayNotes.isEmpty()) {
            onDismiss()
        }
    }
    if (allDayNotes.isEmpty()) return

    val queryLower = remember(searchQuery) {
        searchQuery.trim().lowercase(Locale.getDefault())
    }
    val displayedNotes = remember(allDayNotes, queryLower, datePattern, showAllEntriesDespiteSearch) {
        if (queryLower.isEmpty() || showAllEntriesDespiteSearch) {
            allDayNotes
        } else {
            val matched = allDayNotes.filter { quickNoteMatchesQuery(it, queryLower, datePattern) }
            matched.ifEmpty { allDayNotes }
        }
    }

    val dayStartMs = remember(allDayNotes) {
        localDayKeyAndMidnight(quickNoteOriginTimestampMs(allDayNotes.first())).second
    }
    val dayTitle = remember(dayKey, dayStartMs, yesterdayKey, datePattern) {
        formatWrappedDayTitle(dayKey, dayStartMs, yesterdayKey, datePattern)
    }

    BackHandler(enabled = true) {
        onDismiss()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(colors.surface)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dayTitle,
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${allDayNotes.size} ${if (allDayNotes.size == 1) "ENTRY" else "ENTRIES"} WRAPPED",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (queryLower.isNotEmpty() && !showAllEntriesDespiteSearch && displayedNotes.size < allDayNotes.size) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { showAllEntriesDespiteSearch = true }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Show All (${allDayNotes.size})",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.accent
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = displayedNotes,
                key = { it.id }
            ) { note ->
                if (note.isVoiceNote) {
                    EverydayVoiceNoteCard(
                        note = note,
                        playerController = playerController,
                        datePattern = datePattern,
                        timePattern = timePattern,
                        compactTimeOnly = true,
                        showInlineActionButtons = true,
                        onEditMetadata = { onEditNote(note) },
                        onDelete = { onDeleteNote(note) }
                    )
                } else {
                    val stampMs = quickNoteOriginTimestampMs(note)
                    val timeLabel = remember(note.id, stampMs, timePattern) {
                        runCatching {
                            SimpleDateFormat(timePattern, Locale.ENGLISH).format(Date(stampMs))
                        }.getOrElse {
                            SimpleDateFormat("hh:mm:ss a", Locale.ENGLISH).format(Date(stampMs))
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
                            .clickable { onReadNote(note) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = timeLabel,
                            style = TextStyle(
                                fontFamily = LikkhoTheme.dateTimeFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = colors.accent,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(colors.surface)
                                    .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                    .clickable { onEditNote(note) },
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
                                    .size(28.dp)
                                    .background(colors.surface)
                                    .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                    .clickable { onDeleteNote(note) },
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .padding(10.dp)
                    )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EverydayNoteCard(
    note: QuickNote,
    datePattern: String,
    timePattern: String,
    onRead: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val haptic = LocalHapticFeedback.current
    var showActionsMenu by remember(note.id) { mutableStateOf(false) }

    val stampMs = quickNoteDisplayTimestampMs(note)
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

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .combinedClickable(
                    onClick = onRead,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showActionsMenu = true
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = formattedStamp,
                style = TextStyle(
                    fontFamily = LikkhoTheme.dateTimeFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = colors.muted,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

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

        DropdownMenu(
            expanded = showActionsMenu,
            onDismissRequest = { showActionsMenu = false },
            shape = RectangleShape,
            containerColor = colors.bg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(LikkhoHairlineBorder, colors.border),
            modifier = Modifier.widthIn(min = 156.dp)
        ) {
            DropdownMenuItem(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(40.dp),
                text = {
                    Text(
                        text = "Edit",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    showActionsMenu = false
                    onEdit()
                }
            )
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
            DropdownMenuItem(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(40.dp),
                text = {
                    Text(
                        text = "Delete",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.crimson
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = colors.crimson,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    showActionsMenu = false
                    onDelete()
                }
            )
        }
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
