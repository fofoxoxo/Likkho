package com.likkho.diary.nativeapp.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.notifications.TodoNotificationScheduler
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

private enum class EverydayTodoFilter(val label: String) {
    ACTIVE("Active"),
    DONE("Done"),
    PINNED("Pinned"),
    ALL("All")
}

/**
 * Main Space Homepage (`VaultMode.PRIMARY`).
 *
 * - Editorial Cormorant Garamond header with To-Dos shortcut drawer, Search, Instant Lock & Settings.
 * - Live Date & Time card with seconds + bottom-corner Days Counter (configurable in Settings).
 * - Quick Notes logs below the clock card (Documents & Passwords moved to Settings).
 */
@Composable
fun EverydayShellScreen(
    quickNotes: List<QuickNote>,
    todos: List<TodoItem> = emptyList(),
    repository: NativeVaultRepository,
    isLoadingVault: Boolean = false,
    clockPrefsVersion: Int = 0,
    statusBanner: String? = null,
    processingBanner: String? = null,
    onDismissStatusBanner: () -> Unit = {},
    onLockApp: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickNotesUpdated: (List<QuickNote>) -> Unit,
    onTodosUpdated: (List<TodoItem>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var showTodosSheet by rememberSaveable { mutableStateOf(false) }
    var isTodosSearchOpen by rememberSaveable { mutableStateOf(false) }
    var todosSearchQuery by rememberSaveable { mutableStateOf("") }

    var isCreatingNote by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<QuickNote?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<QuickNote?>(null) }
    var noteFeedbackBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(noteFeedbackBanner) {
        if (noteFeedbackBanner != null) {
            delay(2800L)
            noteFeedbackBanner = null
        }
    }

    fun persistNotesSilently(
        nextNotes: List<QuickNote>,
        feedback: String?
    ) {
        onQuickNotesUpdated(nextNotes)
        scope.launch(Dispatchers.IO) {
            repository.saveQuickNotes(VaultMode.PRIMARY, nextNotes)
            QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(context, nextNotes)
        }
        if (!feedback.isNullOrBlank()) {
            noteFeedbackBanner = feedback
        }
    }

    var datePattern by remember(clockPrefsVersion) { mutableStateOf(repository.getHomepageDateFormat()) }
    var timePattern by remember(clockPrefsVersion) { mutableStateOf(repository.getHomepageTimeFormat()) }
    var daysCounterEnabled by remember(clockPrefsVersion) { mutableStateOf(repository.isDaysCounterEnabled()) }
    var daysCounterMode by remember(clockPrefsVersion) { mutableStateOf(repository.getDaysCounterMode()) }
    var daysCounterStartMs by remember(clockPrefsVersion) { mutableLongStateOf(repository.getDaysCounterStartDateMs()) }
    var daysCounterTargetDays by remember(clockPrefsVersion) { mutableIntStateOf(repository.getDaysCounterTargetDays()) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val remainder = current % 1000L
            delay((1000L - remainder).coerceIn(200L, 1000L))
        }
    }

    LaunchedEffect(clockPrefsVersion) {
        datePattern = repository.getHomepageDateFormat()
        timePattern = repository.getHomepageTimeFormat()
        daysCounterEnabled = repository.isDaysCounterEnabled()
        daysCounterMode = repository.getDaysCounterMode()
        daysCounterStartMs = repository.getDaysCounterStartDateMs()
        daysCounterTargetDays = repository.getDaysCounterTargetDays()
    }

    val activeTodoCount = remember(todos) { todos.count { !it.isCompleted } }

    // Main Space To-Do Auto-Retention cleanup on load
    LaunchedEffect(Unit) {
        val pruned = withContext(Dispatchers.IO) {
            repository.pruneExpiredTodos(VaultMode.PRIMARY)
        }
        val prunedIds = pruned.map { it.id }.toSet()
        val removedIds = todos.map { it.id }.filterNot { it in prunedIds }
        if (pruned.size != todos.size || removedIds.isNotEmpty()) {
            onTodosUpdated(pruned)
            withContext(Dispatchers.IO) {
                removedIds.forEach { TodoNotificationScheduler.cancelAllForTodo(context, it) }
                TodoNotificationScheduler.resyncAll(context, pruned)
            }
        }
    }

    BackHandler(
        enabled = pendingDeleteNote != null || isCreatingNote || editingNote != null || showTodosSheet || isSearchOpen
    ) {
        when {
            pendingDeleteNote != null -> pendingDeleteNote = null
            isCreatingNote || editingNote != null -> {
                isCreatingNote = false
                editingNote = null
            }
            showTodosSheet -> {
                if (isTodosSearchOpen) {
                    isTodosSearchOpen = false
                    todosSearchQuery = ""
                } else {
                    showTodosSheet = false
                }
            }
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            EverydayHeaderBar(
                activeTodoCount = activeTodoCount,
                isSearchOpen = isSearchOpen,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onOpenTodos = { showTodosSheet = true },
                onOpenSearch = { isSearchOpen = true },
                onCloseSearch = {
                    isSearchOpen = false
                    searchQuery = ""
                },
                onLockApp = onLockApp,
                onOpenSettings = onOpenSettings
            )

            if (!processingBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = processingBanner,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (!statusBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.emerald, RectangleShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusBanner,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss banner",
                        tint = colors.muted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onDismissStatusBanner() }
                    )
                }
            }

            EverydayDateTimeBox(
                nowMs = nowMs,
                datePattern = datePattern,
                timePattern = timePattern,
                daysCounterEnabled = daysCounterEnabled,
                daysCounterMode = daysCounterMode,
                daysCounterStartMs = daysCounterStartMs,
                daysCounterTargetDays = daysCounterTargetDays,
                normalizeToLocalDayMidnight = repository::normalizeToLocalDayMidnight,
                onOpenClockSettings = onOpenSettings
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (isLoadingVault) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    NotesTabScreen(
                        notes = quickNotes,
                        searchQuery = searchQuery,
                        vaultMode = VaultMode.PRIMARY,
                        repository = repository,
                        onNotesUpdated = onQuickNotesUpdated,
                        datePattern = datePattern,
                        timePattern = timePattern,
                        onRequestCreateNote = { isCreatingNote = true },
                        onRequestEditNote = { note -> editingNote = note },
                        onRequestDeleteNote = { note -> pendingDeleteNote = note },
                        externalFeedbackBanner = noteFeedbackBanner,
                        modifier = Modifier.fillMaxSize()
                    )
                }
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
                    val exists = quickNotes.any { it.id == cleanSaved.id }
                    val nextNotes = if (exists) {
                        quickNotes.map { if (it.id == cleanSaved.id) cleanSaved else it }
                    } else {
                        listOf(cleanSaved) + quickNotes
                    }
                    persistNotesSilently(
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
                            val remaining = quickNotes.filterNot { it.id == target.id }
                            persistNotesSilently(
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

        if (showTodosSheet) {
            EverydayTodosSheet(
                todos = todos,
                isSearchOpen = isTodosSearchOpen,
                searchQuery = todosSearchQuery,
                repository = repository,
                onSearchQueryChange = { todosSearchQuery = it },
                onToggleSearch = {
                    if (isTodosSearchOpen) {
                        isTodosSearchOpen = false
                        todosSearchQuery = ""
                    } else {
                        isTodosSearchOpen = true
                    }
                },
                onTodosUpdated = onTodosUpdated,
                onClose = {
                    isTodosSearchOpen = false
                    todosSearchQuery = ""
                    showTodosSheet = false
                }
            )
        }
    }
}

@Composable
private fun EverydayDateTimeBox(
    nowMs: Long,
    datePattern: String,
    timePattern: String,
    daysCounterEnabled: Boolean,
    daysCounterMode: String,
    daysCounterStartMs: Long,
    daysCounterTargetDays: Int,
    normalizeToLocalDayMidnight: (Long) -> Long,
    onOpenClockSettings: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val formattedTime = remember(nowMs / 1000L, timePattern) {
        runCatching {
            SimpleDateFormat(timePattern, Locale.ENGLISH).format(Date(nowMs))
        }.getOrElse {
            SimpleDateFormat(NativeVaultRepository.DEFAULT_HOMEPAGE_TIME_FORMAT, Locale.ENGLISH).format(Date(nowMs))
        }
    }
    val formattedDate = remember(nowMs / 60_000L, datePattern) {
        runCatching {
            SimpleDateFormat(datePattern, Locale.ENGLISH).format(Date(nowMs))
        }.getOrElse {
            SimpleDateFormat(NativeVaultRepository.DEFAULT_HOMEPAGE_DATE_FORMAT, Locale.ENGLISH).format(Date(nowMs))
        }
    }
    val counterBadge = remember(
        nowMs / 60_000L,
        daysCounterEnabled,
        daysCounterMode,
        daysCounterStartMs,
        daysCounterTargetDays
    ) {
        if (!daysCounterEnabled) return@remember null
        val todayMid = normalizeToLocalDayMidnight(nowMs)
        val diffDays = ((todayMid - daysCounterStartMs).toDouble() / 86_400_000.0).roundToLong()
        if (daysCounterMode == NativeVaultRepository.DAYS_COUNTER_MODE_UNTIL) {
            when {
                diffDays < 0L -> "STARTS IN ${-diffDays}D"
                diffDays >= daysCounterTargetDays.toLong() -> "0 DAYS LEFT · ${daysCounterTargetDays}D DONE"
                else -> {
                    val left = daysCounterTargetDays.toLong() - diffDays
                    "$left ${if (left == 1L) "DAY" else "DAYS"} LEFT"
                }
            }
        } else {
            if (diffDays >= 0L) {
                "DAY ${diffDays + 1}"
            } else {
                "STARTS IN ${-diffDays}D"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 2.dp)
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = formattedTime,
            style = TextStyle(
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = 0.5.sp,
                color = colors.text,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formattedDate,
                style = TextStyle(
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    letterSpacing = 0.2.sp,
                    color = colors.muted,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!counterBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.65f), RectangleShape)
                        .clickable { onOpenClockSettings() }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = counterBadge,
                        style = TextStyle(
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp,
                            color = colors.accent,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun EverydayHeaderBar(
    activeTodoCount: Int,
    isSearchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenTodos: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onLockApp: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            focusRequester.requestFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (!isSearchOpen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Likkho",
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Box(
                        modifier = Modifier
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "QUICK NOTES",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            color = colors.muted,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onOpenTodos() }
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EventNote,
                            contentDescription = "To-Dos",
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (activeTodoCount > 0) "To-Dos $activeTodoCount" else "To-Dos",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.text,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onOpenSearch() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onLockApp() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Lock App",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onOpenSettings() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "Settings",
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search quick notes...",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 13.sp,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 13.sp,
                                color = colors.text
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(onSearch = {}),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Search",
                        tint = colors.muted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onCloseSearch() }
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)
    }
}

/**
 * Pure To-Dos overlay in Main Space (no checkboxes, no task terminology).
 */
@Composable
private fun EverydayTodosSheet(
    todos: List<TodoItem>,
    isSearchOpen: Boolean,
    searchQuery: String,
    repository: NativeVaultRepository,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onTodosUpdated: (List<TodoItem>) -> Unit,
    onClose: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val searchFocusRequester = remember { FocusRequester() }

    var listFilter by remember { mutableStateOf(EverydayTodoFilter.ACTIVE) }
    var quickCaptureText by remember { mutableStateOf("") }
    var showCreateModal by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var pendingDeleteTodo by remember { mutableStateOf<TodoItem?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var retentionDays by remember { mutableIntStateOf(repository.getTodoRetentionDays()) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            searchFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2800L)
            feedbackBanner = null
        }
    }

    BackHandler(enabled = showCreateModal || editingTodo != null || pendingDeleteTodo != null) {
        when {
            pendingDeleteTodo != null -> pendingDeleteTodo = null
            showCreateModal || editingTodo != null -> {
                showCreateModal = false
                editingTodo = null
            }
        }
    }

    fun persistUpsertTodo(todo: TodoItem, feedback: String? = null) {
        if (!todo.isCompleted && (todo.isPinnedToNotification || todo.reminderAtMs != null || todo.dueAtMs != null)) {
            ensureNotificationPermissionIfNeeded()
        }
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                val list = repository.upsertTodo(VaultMode.PRIMARY, todo)
                TodoNotificationScheduler.resyncAll(context, list)
                list
            }
            onTodosUpdated(updated)
            if (!feedback.isNullOrBlank()) {
                feedbackBanner = feedback
            }
        }
    }

    fun persistDeleteTodo(todo: TodoItem) {
        scope.launch {
            val remaining = withContext(Dispatchers.IO) {
                TodoNotificationScheduler.cancelAllForTodo(context, todo.id)
                val list = repository.deleteTodo(VaultMode.PRIMARY, todo.id)
                TodoNotificationScheduler.resyncAll(context, list)
                list
            }
            onTodosUpdated(remaining)
            feedbackBanner = "Deleted To-Do."
        }
    }

    val counts = remember(todos) {
        mapOf(
            EverydayTodoFilter.ACTIVE to todos.count { !it.isCompleted },
            EverydayTodoFilter.DONE to todos.count { it.isCompleted },
            EverydayTodoFilter.PINNED to todos.count { it.pinned },
            EverydayTodoFilter.ALL to todos.size
        )
    }

    val filteredTodos = remember(todos, listFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        todos.filter { item ->
            val matchesFilter = when (listFilter) {
                EverydayTodoFilter.ACTIVE -> !item.isCompleted
                EverydayTodoFilter.DONE -> item.isCompleted
                EverydayTodoFilter.PINNED -> item.pinned
                EverydayTodoFilter.ALL -> true
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            item.title.lowercase(Locale.getDefault()).contains(q) ||
                item.content.lowercase(Locale.getDefault()).contains(q) ||
                item.items.any { it.text.lowercase(Locale.getDefault()).contains(q) }
        }.sortedWith(
            if (listFilter == EverydayTodoFilter.DONE) {
                compareByDescending<TodoItem> { it.completedAt ?: it.updatedAt }
            } else {
                compareBy<TodoItem> { it.isCompleted }
                    .thenByDescending { it.pinned }
                    .thenBy { it.reminderAtMs ?: it.dueAtMs ?: Long.MAX_VALUE }
                    .thenByDescending { it.updatedAt }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(colors.surface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!isSearchOpen) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable { onClose() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "To-Dos",
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${counts[EverydayTodoFilter.ACTIVE] ?: 0} active · ${todos.size} total",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 10.sp,
                                color = colors.muted
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable {
                                    val pinned = TodoNotificationScheduler.requestPinTodoHomeShortcut(context)
                                    feedbackBanner = if (pinned) {
                                        "To-Dos shortcut requested."
                                    } else {
                                        "Shortcut pinning is not supported on this launcher."
                                    }
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Pin Shortcut",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = colors.accent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable { onToggleSearch() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Search to-dos",
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search to-dos...",
                                    fontFamily = LikkhoFontFamilies.Sans,
                                    fontSize = 13.sp,
                                    color = colors.muted,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = LikkhoFontFamilies.Sans,
                                    fontSize = 13.sp,
                                    color = colors.text
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Search
                                ),
                                keyboardActions = KeyboardActions(onSearch = {}),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester)
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close Search",
                            tint = colors.muted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onToggleSearch() }
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = colors.border)

            // Filter Strip + Retention Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EverydayTodoFilter.entries.forEach { filter ->
                    val selected = listFilter == filter
                    val count = counts[filter] ?: 0
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .background(if (selected) colors.accent else colors.bg)
                            .border(
                                LikkhoHairlineBorder,
                                if (selected) colors.accentHover else colors.border,
                                RectangleShape
                            )
                            .clickable { listFilter = filter }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = filter.label,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (selected) Color.White else colors.text
                        )
                        Text(
                            text = "$count",
                            style = TextStyle(
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 10.sp,
                                color = if (selected) Color.White.copy(alpha = 0.9f) else colors.muted,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }

                Text(
                    text = if (retentionDays <= 0) "Keep forever" else "Auto-clean: ${retentionDays}d",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 10.sp,
                    color = colors.muted,
                    modifier = Modifier
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            // Fast Inline Add To-Do
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (quickCaptureText.isEmpty()) {
                        Text(
                            text = "Add a to-do...",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            color = colors.muted
                        )
                    }
                    BasicTextField(
                        value = quickCaptureText,
                        onValueChange = { quickCaptureText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 13.sp,
                            color = colors.text
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val clean = quickCaptureText.trim()
                                if (clean.isNotEmpty()) {
                                    val now = System.currentTimeMillis()
                                    val item = TodoItem(
                                        id = "todo_${now}_${UUID.randomUUID().toString().take(4)}",
                                        title = clean,
                                        content = "",
                                        isChecklist = false,
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                    quickCaptureText = ""
                                    persistUpsertTodo(item, "Added \"$clean\".")
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .background(if (quickCaptureText.isNotBlank()) colors.accent else colors.surface)
                        .border(
                            LikkhoHairlineBorder,
                            if (quickCaptureText.isNotBlank()) colors.accentHover else colors.border,
                            RectangleShape
                        )
                        .clickable {
                            val clean = quickCaptureText.trim()
                            if (clean.isNotEmpty()) {
                                val now = System.currentTimeMillis()
                                val item = TodoItem(
                                    id = "todo_${now}_${UUID.randomUUID().toString().take(4)}",
                                    title = clean,
                                    content = "",
                                    isChecklist = false,
                                    createdAt = now,
                                    updatedAt = now
                                )
                                quickCaptureText = ""
                                persistUpsertTodo(item, "Added \"$clean\".")
                            }
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Add",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = if (quickCaptureText.isNotBlank()) Color.White else colors.muted
                    )
                }
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            if (!feedbackBanner.isNullOrBlank()) {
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
                        text = feedbackBanner!!,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (filteredTodos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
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
                                imageVector = if (searchQuery.isNotBlank()) Icons.Outlined.Search else Icons.Outlined.EventNote,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No matching To-Dos"
                                listFilter == EverydayTodoFilter.DONE -> "No completed To-Dos yet"
                                listFilter == EverydayTodoFilter.PINNED -> "No pinned To-Dos"
                                else -> "No active To-Dos"
                            },
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = colors.text,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Add quick to-dos, pin priorities, set due-time alerts, or pin the To-Dos shortcut to your home screen.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                        if (searchQuery.isBlank() && listFilter != EverydayTodoFilter.DONE) {
                            Spacer(modifier = Modifier.height(14.dp))
                            LikkhoDialogPrimaryButton(
                                text = "New To-Do",
                                leadingIcon = Icons.Outlined.Add,
                                onClick = { showCreateModal = true }
                            )
                        }
                    }
                }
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
                    items(filteredTodos, key = { it.id }) { todo ->
                        EverydayTodoCard(
                            todo = todo,
                            onToggleComplete = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val now = System.currentTimeMillis()
                                val nextCompleted = !todo.isCompleted
                                persistUpsertTodo(
                                    todo.copy(
                                        isCompleted = nextCompleted,
                                        completedAt = if (nextCompleted) now else null,
                                        updatedAt = now
                                    ),
                                    if (nextCompleted) "Completed \"${todo.title.ifBlank { "To-Do" }}\"." else "Reopened To-Do."
                                )
                            },
                            onTogglePin = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                persistUpsertTodo(
                                    todo.copy(pinned = !todo.pinned, updatedAt = System.currentTimeMillis())
                                )
                            },
                            onToggleNotificationPin = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextPin = !todo.isPinnedToNotification
                                if (nextPin) ensureNotificationPermissionIfNeeded()
                                persistUpsertTodo(
                                    todo.copy(isPinnedToNotification = nextPin, updatedAt = System.currentTimeMillis()),
                                    if (nextPin) "Pinned To-Do to notifications." else "Removed notification pin."
                                )
                            },
                            onEdit = { editingTodo = todo },
                            onDelete = { pendingDeleteTodo = todo }
                        )
                    }
                }
            }
        }

        // Bottom-Right Floating Action Button (+ To-Do)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .shadow(6.dp, RectangleShape)
                .height(44.dp)
                .background(colors.accent)
                .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                .clickable { showCreateModal = true }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "New To-Do",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "To-Do",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White
            )
        }
    }

    if (showCreateModal || editingTodo != null) {
        val currentEditing = editingTodo
        TodoModal(
            initialTodo = currentEditing,
            onDismiss = {
                showCreateModal = false
                editingTodo = null
            },
            onSave = { saved ->
                val wasEditing = currentEditing != null
                showCreateModal = false
                editingTodo = null
                persistUpsertTodo(
                    saved,
                    if (wasEditing) "Updated To-Do." else "Saved To-Do."
                )
            }
        )
    }

    pendingDeleteTodo?.let { target ->
        LikkhoHairlineDialog(
            onDismissRequest = { pendingDeleteTodo = null },
            title = "Delete To-Do",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { pendingDeleteTodo = null }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Delete",
                    bgColor = colors.crimson,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val targetToDelete = target
                        pendingDeleteTodo = null
                        persistDeleteTodo(targetToDelete)
                    }
                )
            }
        ) {
            Text(
                text = "Delete \"${target.title.ifBlank { "To-Do" }}\" and cancel any scheduled alerts?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.text
            )
        }
    }
}

@Composable
private fun EverydayTodoCard(
    todo: TodoItem,
    onToggleComplete: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleNotificationPin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val dueMs = todo.reminderAtMs ?: todo.dueAtMs
    val isOverdue = !todo.isCompleted && dueMs != null && dueMs <= System.currentTimeMillis()
    val stripeColor = when {
        todo.isCompleted -> colors.emerald
        isOverdue -> colors.crimson
        todo.pinned -> colors.accent
        else -> colors.border
    }
    val detailsText = remember(todo.id, todo.content, todo.items) {
        todo.content.ifBlank { todo.items.joinToString("\n") { it.text } }.trim()
    }
    val formattedDue = remember(dueMs) {
        dueMs?.let { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(it)) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .alpha(if (todo.isCompleted) 0.76f else 1f)
            .background(colors.surface)
            .border(
                LikkhoHairlineBorder,
                if (isOverdue) colors.crimson.copy(alpha = 0.6f) else colors.border,
                RectangleShape
            )
            .clickable { onEdit() }
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(stripeColor)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = todo.title.ifBlank { "Untitled To-Do" },
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    color = if (todo.isCompleted) colors.muted else colors.text,
                    textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (detailsText.isNotEmpty()) {
                    Text(
                        text = detailsText,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.muted,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (formattedDue != null || (todo.isPinnedToNotification && !todo.isCompleted)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (formattedDue != null) {
                        Row(
                            modifier = Modifier
                                .background(if (isOverdue) colors.crimson.copy(alpha = 0.08f) else colors.bg)
                                .border(
                                    LikkhoHairlineBorder,
                                    if (isOverdue) colors.crimson.copy(alpha = 0.5f) else colors.hairline,
                                    RectangleShape
                                )
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = if (isOverdue) colors.crimson else colors.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = formattedDue,
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 10.sp,
                                color = if (isOverdue) colors.crimson else colors.text
                            )
                        }
                    }
                    if (todo.isPinnedToNotification && !todo.isCompleted) {
                        Text(
                            text = "NOTIF PINNED",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = colors.accent,
                            modifier = Modifier
                                .background(colors.accent.copy(alpha = 0.08f))
                                .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.45f), RectangleShape)
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            // Action Strip (no checkboxes)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .background(if (todo.isCompleted) colors.bg else colors.emerald.copy(alpha = 0.10f))
                            .border(
                                LikkhoHairlineBorder,
                                if (todo.isCompleted) colors.hairline else colors.emerald,
                                RectangleShape
                            )
                            .clickable { onToggleComplete() }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = if (todo.isCompleted) colors.text else colors.emerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (todo.isCompleted) "Reopen" else "Done",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = if (todo.isCompleted) colors.text else colors.emerald
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .background(if (todo.pinned) colors.accent.copy(alpha = 0.12f) else colors.bg)
                            .border(
                                LikkhoHairlineBorder,
                                if (todo.pinned) colors.accent else colors.hairline,
                                RectangleShape
                            )
                            .clickable { onTogglePin() }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "Pin",
                            tint = if (todo.pinned) colors.accent else colors.muted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (todo.pinned) "Pinned" else "Pin",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = if (todo.pinned) colors.accent else colors.text
                        )
                    }

                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .background(
                                if (todo.isPinnedToNotification) colors.accent.copy(alpha = 0.12f) else colors.bg
                            )
                            .border(
                                LikkhoHairlineBorder,
                                if (todo.isPinnedToNotification) colors.accent else colors.hairline,
                                RectangleShape
                            )
                            .clickable { onToggleNotificationPin() }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (todo.isPinnedToNotification) {
                                Icons.Outlined.Notifications
                            } else {
                                Icons.Outlined.NotificationsOff
                            },
                            contentDescription = "Toggle notification pin",
                            tint = if (todo.isPinnedToNotification) colors.accent else colors.muted,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (todo.isPinnedToNotification) "Notif On" else "Notif",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = if (todo.isPinnedToNotification) colors.accent else colors.text
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .clickable { onEdit() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit To-Do",
                            tint = colors.text,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .clickable { onDelete() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete To-Do",
                            tint = colors.crimson,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
