package com.likkho.diary.nativeapp.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.HabitMode
import com.likkho.diary.nativeapp.model.HabitScheduleType
import com.likkho.diary.nativeapp.model.RecurringTracker
import com.likkho.diary.nativeapp.model.ReminderRepeat
import com.likkho.diary.nativeapp.model.StandaloneReminder
import com.likkho.diary.nativeapp.model.TodoChecklistEntry
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.TrackerDayEntry
import com.likkho.diary.nativeapp.model.TrackerEntryStatus
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.notifications.ReminderAlarmScheduler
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
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class HabitHubSubView(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Outlined.Today),
    HABITS("Habits", Icons.Outlined.CalendarMonth),
    TODOS("To-Dos", Icons.Outlined.TaskAlt),
    ALARMS("Alarms", Icons.Outlined.NotificationsActive)
}

private enum class HabitListFilter(val label: String) {
    ACTIVE("Active"),
    ARCHIVED("Archived"),
    ALL("All")
}

private enum class TodoListFilter(val label: String) {
    ACTIVE("Active"),
    DONE("Done"),
    PINNED("Pinned"),
    ALL("All")
}

private data class HabitAnalytics(
    val currentStreak: Int,
    val bestStreak: Int,
    val consistency30d: Int,
    val weekCompleted: Int,
    val isWeeklyGoal: Boolean,
    val scheduledToday: Boolean
)

private data class HabitMonthlySummary(
    val presentDays: Int,
    val absentDays: Int,
    val skippedDays: Int,
    val totalQuantity: Double,
    val totalAmount: Double
)

private data class HabitPreset(
    val name: String,
    val mode: HabitMode,
    val schedule: HabitScheduleType,
    val weeklyTarget: Int,
    val unit: String,
    val defaultQty: Double,
    val rate: Double,
    val hex: String
)

private val HABIT_PRESETS = listOf(
    HabitPreset("Morning Walk", HabitMode.BUILD, HabitScheduleType.DAILY, 5, "", 1.0, 0.0, "#14866D"),
    HabitPreset("Read 20 min", HabitMode.BUILD, HabitScheduleType.DAILY, 5, "min", 20.0, 0.0, "#3366CC"),
    HabitPreset("Deep Work", HabitMode.BUILD, HabitScheduleType.WEEKDAYS, 5, "", 1.0, 0.0, "#6B4C9A"),
    HabitPreset("Workout", HabitMode.BUILD, HabitScheduleType.WEEKLY_TARGET, 4, "session", 1.0, 0.0, "#0E7490"),
    HabitPreset("No Sugar", HabitMode.QUIT, HabitScheduleType.DAILY, 7, "", 1.0, 0.0, "#B32424"),
    HabitPreset("Milk", HabitMode.HISAAB, HabitScheduleType.DAILY, 7, "L", 1.0, 65.0, "#3366CC"),
    HabitPreset("Newspaper", HabitMode.HISAAB, HabitScheduleType.DAILY, 7, "copy", 1.0, 6.0, "#0E7490"),
    HabitPreset("Maid", HabitMode.HISAAB, HabitScheduleType.DAILY, 7, "visit", 1.0, 0.0, "#14866D"),
    HabitPreset("Water Jar", HabitMode.HISAAB, HabitScheduleType.DAILY, 7, "jar", 1.0, 40.0, "#3366CC"),
    HabitPreset("Medicine", HabitMode.BUILD, HabitScheduleType.DAILY, 7, "dose", 1.0, 0.0, "#B32424")
)

private val HABIT_ACCENT_SWATCHES = listOf(
    "#3366CC",
    "#14866D",
    "#B32424",
    "#9A6700",
    "#6B4C9A",
    "#0E7490"
)

private val HABIT_CURRENCY_OPTIONS = listOf("₹", "$", "€", "£")

private data class CellQuad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

/**
 * Tab 1 — Unified Habit Hub (`VaultMode.PRIMARY`).
 *
 * Consolidates 4 focused sub-views:
 * 1. **Today** (default): Today's scheduled Habits check-in, Active To-Dos, and Upcoming Alarms.
 * 2. **Habits**: Build, Quit, and Hisaab modes, streaks, 30-day consistency %, interactive
 *    Monthly Calendar dot-matrix/quantity log, and optional daily habit reminder synced to `AlarmManager`.
 * 3. **To-Dos**: Fast task & checklist capture, pin/priority, completion archive, persistent notification
 *    pinning via [TodoNotificationScheduler], and Main Space auto-retention cleanup on load.
 * 4. **Alarms**: Full scheduled one-shot & repeating reminders list with `AlarmManager` exact-alarm handling.
 */
@Composable
fun HabitHubTabScreen(
    trackers: List<RecurringTracker>,
    todos: List<TodoItem>,
    reminders: List<StandaloneReminder>,
    searchQuery: String,
    vaultMode: VaultMode,
    repository: NativeVaultRepository,
    onTrackersUpdated: (List<RecurringTracker>) -> Unit,
    onTodosUpdated: (List<TodoItem>) -> Unit,
    onRemindersUpdated: (List<StandaloneReminder>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var activeSubView by rememberSaveable { mutableStateOf(HabitHubSubView.TODAY) }
    var habitListFilter by remember { mutableStateOf(HabitListFilter.ACTIVE) }
    var todoListFilter by remember { mutableStateOf(TodoListFilter.ACTIVE) }

    val todayCalendar = remember { Calendar.getInstance() }
    val todayYear = todayCalendar.get(Calendar.YEAR)
    val todayMonth = todayCalendar.get(Calendar.MONTH)
    val todayDateKey = remember { formatDateKey(todayYear, todayMonth, todayCalendar.get(Calendar.DAY_OF_MONTH)) }
    val currentMonthPrefix = remember { formatMonthPrefix(todayYear, todayMonth) }

    var selectedTrackerId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewedYear by rememberSaveable { mutableIntStateOf(todayYear) }
    var viewedMonth by rememberSaveable { mutableIntStateOf(todayMonth) }

    var isCreatingTracker by remember { mutableStateOf(false) }
    var editingTracker by remember { mutableStateOf<RecurringTracker?>(null) }
    var pendingDeleteTracker by remember { mutableStateOf<RecurringTracker?>(null) }
    var editingDayContext by remember { mutableStateOf<Pair<RecurringTracker, String>?>(null) }

    var showTodoModal by remember { mutableStateOf(false) }
    var todoModalInitialChecklist by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var pendingDeleteTodo by remember { mutableStateOf<TodoItem?>(null) }
    var quickCaptureTodoText by remember { mutableStateOf("") }

    var todoRetentionDays by remember { mutableIntStateOf(repository.getTodoRetentionDays()) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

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

    // Main Space To-Do Auto-Retention cleanup on load
    LaunchedEffect(vaultMode) {
        val result = withContext(Dispatchers.IO) {
            val days = repository.getTodoRetentionDays()
            val pruned = repository.pruneExpiredTodos(vaultMode)
            days to pruned
        }
        todoRetentionDays = result.first
        val pruned = result.second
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

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2800L)
            feedbackBanner = null
        }
    }

    val selectedTracker = remember(trackers, selectedTrackerId) {
        selectedTrackerId?.let { id -> trackers.firstOrNull { it.id == id } }
    }

    BackHandler(
        enabled = isCreatingTracker ||
            editingTracker != null ||
            pendingDeleteTracker != null ||
            editingDayContext != null ||
            showTodoModal ||
            editingTodo != null ||
            pendingDeleteTodo != null ||
            selectedTracker != null ||
            activeSubView != HabitHubSubView.TODAY
    ) {
        when {
            pendingDeleteTracker != null -> pendingDeleteTracker = null
            pendingDeleteTodo != null -> pendingDeleteTodo = null
            editingDayContext != null -> editingDayContext = null
            isCreatingTracker || editingTracker != null -> {
                isCreatingTracker = false
                editingTracker = null
            }
            showTodoModal || editingTodo != null -> {
                showTodoModal = false
                editingTodo = null
            }
            selectedTracker != null -> selectedTrackerId = null
            activeSubView != HabitHubSubView.TODAY -> activeSubView = HabitHubSubView.TODAY
        }
    }

    // ==================== Habit Persistence & Daily Reminder Sync ====================

    fun persistHabitWithReminder(
        tracker: RecurringTracker,
        previousLinkedReminderId: String?,
        feedback: String?
    ) {
        val hasDailyAlarm = !tracker.archived && tracker.reminderHour != null && tracker.reminderMinute != null
        if (hasDailyAlarm) {
            ensureNotificationPermissionIfNeeded()
        }
        scope.launch {
            val pair = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                var finalTracker = tracker
                var updatedReminders: List<StandaloneReminder>? = null

                if (hasDailyAlarm) {
                    val hour = tracker.reminderHour!!
                    val minute = tracker.reminderMinute!!
                    val remId = tracker.linkedReminderId?.takeIf { it.isNotBlank() }
                        ?: previousLinkedReminderId?.takeIf { it.isNotBlank() }
                        ?: "rem_hab_${tracker.id}"
                    val existingRem = reminders.firstOrNull { it.id == remId }
                    val nextTriggerMs = computeDailyTriggerMs(hour, minute, now)
                    val noteText = when (tracker.habitMode) {
                        HabitMode.BUILD -> "Daily habit check-in"
                        HabitMode.QUIT -> "Stay clean today"
                        HabitMode.HISAAB -> "Daily entry"
                    }
                    val linkedRem = StandaloneReminder(
                        id = remId,
                        title = tracker.name,
                        note = noteText,
                        triggerAtMs = nextTriggerMs,
                        repeat = ReminderRepeat.DAILY,
                        isCompleted = false,
                        completedAt = null,
                        createdAt = existingRem?.createdAt ?: now,
                        updatedAt = now,
                        linkedTrackerId = tracker.id
                    )
                    updatedReminders = repository.upsertReminder(vaultMode, linkedRem)
                    ReminderAlarmScheduler.scheduleReminder(context, linkedRem, vaultMode)
                    finalTracker = tracker.copy(linkedReminderId = remId)
                } else {
                    val toCancelId = tracker.linkedReminderId ?: previousLinkedReminderId
                    if (!toCancelId.isNullOrBlank()) {
                        ReminderAlarmScheduler.cancelReminder(context, toCancelId)
                        updatedReminders = repository.deleteReminder(vaultMode, toCancelId)
                    }
                    finalTracker = tracker.copy(linkedReminderId = null)
                }

                val updatedTrackers = repository.upsertTracker(vaultMode, finalTracker)
                updatedTrackers to updatedReminders
            }
            onTrackersUpdated(pair.first)
            pair.second?.let { onRemindersUpdated(it) }
            if (!feedback.isNullOrBlank()) {
                feedbackBanner = feedback
            }
        }
    }

    fun persistDayEntry(tracker: RecurringTracker, dateKey: String, entry: TrackerDayEntry?) {
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                repository.setTrackerDayEntry(vaultMode, tracker.id, dateKey, entry)
            }
            onTrackersUpdated(updated)
        }
    }

    fun toggleTodayPresent(tracker: RecurringTracker) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val existing = tracker.entries[todayDateKey]
        val next = if (existing?.status == TrackerEntryStatus.PRESENT) {
            null
        } else {
            TrackerDayEntry(
                dateKey = todayDateKey,
                status = TrackerEntryStatus.PRESENT,
                quantity = existing?.quantity ?: tracker.defaultQuantity,
                note = existing?.note ?: "",
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDayEntry(tracker, todayDateKey, next)
    }

    fun cycleDayEntry(tracker: RecurringTracker, dateKey: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val existing = tracker.entries[dateKey]
        val nextStatus = when (existing?.status) {
            null -> TrackerEntryStatus.PRESENT
            TrackerEntryStatus.PRESENT -> TrackerEntryStatus.ABSENT
            TrackerEntryStatus.ABSENT -> TrackerEntryStatus.SKIPPED
            TrackerEntryStatus.SKIPPED -> null
        }
        val nextEntry = nextStatus?.let { status ->
            TrackerDayEntry(
                dateKey = dateKey,
                status = status,
                quantity = existing?.quantity ?: tracker.defaultQuantity,
                note = existing?.note ?: "",
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDayEntry(tracker, dateKey, nextEntry)
    }

    fun persistDeleteTracker(tracker: RecurringTracker) {
        scope.launch {
            val pair = withContext(Dispatchers.IO) {
                var updatedReminders: List<StandaloneReminder>? = null
                val linkedId = tracker.linkedReminderId
                if (!linkedId.isNullOrBlank()) {
                    ReminderAlarmScheduler.cancelReminder(context, linkedId)
                    updatedReminders = repository.deleteReminder(vaultMode, linkedId)
                }
                val remFromList = reminders.filter { it.linkedTrackerId == tracker.id }
                if (remFromList.isNotEmpty()) {
                    remFromList.forEach { rem ->
                        ReminderAlarmScheduler.cancelReminder(context, rem.id)
                        updatedReminders = repository.deleteReminder(vaultMode, rem.id)
                    }
                }
                val remaining = repository.deleteTracker(vaultMode, tracker.id)
                remaining to updatedReminders
            }
            onTrackersUpdated(pair.first)
            pair.second?.let { onRemindersUpdated(it) }
            if (selectedTrackerId == tracker.id) {
                selectedTrackerId = null
            }
            feedbackBanner = "Deleted \"${tracker.name}\"."
        }
    }

    // ==================== To-Do Persistence & Notification Sync ====================

    fun persistUpsertTodo(todo: TodoItem, feedback: String? = null) {
        if (!todo.isCompleted && (todo.isPinnedToNotification || todo.reminderAtMs != null || todo.dueAtMs != null)) {
            ensureNotificationPermissionIfNeeded()
        }
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                val list = repository.upsertTodo(vaultMode, todo)
                TodoNotificationScheduler.resyncAll(context, list)
                list
            }
            onTodosUpdated(updated)
            if (!feedback.isNullOrBlank()) {
                feedbackBanner = feedback
            }
        }
    }

    fun toggleTodoCompleted(todo: TodoItem) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val now = System.currentTimeMillis()
        val nextCompleted = !todo.isCompleted
        val updated = todo.copy(
            isCompleted = nextCompleted,
            completedAt = if (nextCompleted) now else null,
            updatedAt = now
        )
        persistUpsertTodo(
            updated,
            if (nextCompleted) "Completed \"${todo.title.ifBlank { "To-Do" }}\"." else "Reopened To-Do."
        )
    }

    fun toggleTodoChecklistEntry(todo: TodoItem, entryId: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val now = System.currentTimeMillis()
        val updatedItems = todo.items.map { item ->
            if (item.id == entryId) item.copy(checked = !item.checked) else item
        }
        val allDone = updatedItems.isNotEmpty() && updatedItems.all { it.checked }
        val updated = todo.copy(
            items = updatedItems,
            isCompleted = allDone,
            completedAt = if (allDone) (todo.completedAt ?: now) else null,
            updatedAt = now
        )
        persistUpsertTodo(updated)
    }

    fun toggleTodoPinned(todo: TodoItem) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        persistUpsertTodo(
            todo.copy(pinned = !todo.pinned, updatedAt = System.currentTimeMillis())
        )
    }

    fun toggleTodoNotificationPin(todo: TodoItem) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val nextPin = !todo.isPinnedToNotification
        if (nextPin) ensureNotificationPermissionIfNeeded()
        persistUpsertTodo(
            todo.copy(isPinnedToNotification = nextPin, updatedAt = System.currentTimeMillis()),
            if (nextPin) "Pinned To-Do to notifications." else "Removed notification pin."
        )
    }

    fun persistDeleteTodo(todo: TodoItem) {
        scope.launch {
            val remaining = withContext(Dispatchers.IO) {
                TodoNotificationScheduler.cancelAllForTodo(context, todo.id)
                val list = repository.deleteTodo(vaultMode, todo.id)
                TodoNotificationScheduler.resyncAll(context, list)
                list
            }
            onTodosUpdated(remaining)
            feedbackBanner = "Deleted To-Do."
        }
    }

    // ==================== Quick Alarm Actions (used on Today view) ====================

    fun quickCompleteReminder(reminder: StandaloneReminder) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val now = System.currentTimeMillis()
        val updatedRem = reminder.copy(isCompleted = true, completedAt = now, updatedAt = now)
        scope.launch {
            val sorted = withContext(Dispatchers.IO) {
                val list = repository.upsertReminder(vaultMode, updatedRem)
                ReminderAlarmScheduler.cancelReminder(context, updatedRem.id)
                list
            }
            onRemindersUpdated(sorted)
            feedbackBanner = "Marked \"${reminder.title.ifBlank { "Alarm" }}\" done."
        }
    }

    fun quickSnooze10mReminder(reminder: StandaloneReminder) {
        ensureNotificationPermissionIfNeeded()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val now = System.currentTimeMillis()
        val snoozeAtMs = ((now + 10L * 60_000L) / 60_000L) * 60_000L
        scope.launch {
            val sorted = withContext(Dispatchers.IO) {
                if (reminder.repeat == ReminderRepeat.NONE) {
                    val updated = reminder.copy(
                        triggerAtMs = snoozeAtMs,
                        isCompleted = false,
                        completedAt = null,
                        updatedAt = now
                    )
                    val list = repository.upsertReminder(vaultMode, updated)
                    ReminderAlarmScheduler.scheduleReminder(context, updated, vaultMode)
                    list
                } else {
                    val nextTrigger = if (reminder.triggerAtMs <= now) {
                        ReminderAlarmScheduler.computeNextOccurrenceMs(reminder.triggerAtMs, reminder.repeat, now)
                            ?: snoozeAtMs
                    } else {
                        reminder.triggerAtMs
                    }
                    val updated = reminder.copy(
                        triggerAtMs = nextTrigger,
                        isCompleted = false,
                        completedAt = null,
                        updatedAt = now
                    )
                    val list = repository.upsertReminder(vaultMode, updated)
                    ReminderAlarmScheduler.scheduleReminder(context, updated, vaultMode)
                    ReminderAlarmScheduler.scheduleSnooze(context, updated, snoozeAtMs, vaultMode)
                    list
                }
            }
            onRemindersUpdated(sorted)
            feedbackBanner = "Snoozed \"${reminder.title.ifBlank { "Alarm" }}\" +10m."
        }
    }

    // ==================== Memoized Analytics & Filters ====================

    val analyticsByTrackerId = remember(trackers, todayDateKey) {
        trackers.associate { t -> t.id to computeHabitAnalytics(t, todayCalendar) }
    }

    val normalizedQuery = remember(searchQuery) { searchQuery.trim().lowercase(Locale.getDefault()) }

    val todayHabits = remember(trackers, analyticsByTrackerId, normalizedQuery) {
        trackers.filter { t ->
            if (t.archived) return@filter false
            val analytics = analyticsByTrackerId[t.id]
            val scheduled = analytics?.scheduledToday ?: true
            if (!scheduled) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true
            t.name.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                t.notes.lowercase(Locale.getDefault()).contains(normalizedQuery)
        }.sortedWith(
            compareBy<RecurringTracker> { it.entries[todayDateKey]?.status == TrackerEntryStatus.PRESENT }
                .thenByDescending { it.updatedAt }
        )
    }

    val activeTodosSorted = remember(todos, normalizedQuery) {
        todos.filter { todo ->
            if (todo.isCompleted) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true
            todoMatchesQuery(todo, normalizedQuery)
        }.sortedWith(
            compareByDescending<TodoItem> { it.pinned }
                .thenBy { it.reminderAtMs ?: it.dueAtMs ?: Long.MAX_VALUE }
                .thenByDescending { it.updatedAt }
        )
    }

    val upcomingAlarmsSorted = remember(reminders, normalizedQuery) {
        reminders.filter { rem ->
            if (rem.isCompleted) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true
            rem.title.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                rem.note.lowercase(Locale.getDefault()).contains(normalizedQuery)
        }.sortedBy { it.triggerAtMs }
    }

    // ==================== Layout ====================

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // 4-Sub-View Top Segmented Strip (hidden while inspecting a specific habit calendar)
        if (selectedTracker == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HabitHubSubView.entries.forEach { subView ->
                    val selected = activeSubView == subView
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .background(
                                if (selected) colors.accent.copy(alpha = 0.12f)
                                else colors.bg
                            )
                            .border(
                                LikkhoHairlineBorder,
                                if (selected) colors.accent else colors.border,
                                RectangleShape
                            )
                            .clickable { activeSubView = subView }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = subView.icon,
                            contentDescription = null,
                            tint = if (selected) colors.accent else colors.muted,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = subView.label,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (selected) colors.accent else colors.text,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
        }

        if (!feedbackBanner.isNullOrBlank() && activeSubView != HabitHubSubView.ALARMS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.emerald.copy(alpha = 0.08f))
                    .border(LikkhoHairlineBorder, colors.emerald, RectangleShape)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = colors.emerald,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = feedbackBanner.orEmpty(),
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.text,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                selectedTracker != null -> {
                    HabitCalendarDetailView(
                        tracker = selectedTracker,
                        analytics = analyticsByTrackerId[selectedTracker.id]
                            ?: computeHabitAnalytics(selectedTracker, todayCalendar),
                        viewedYear = viewedYear,
                        viewedMonth = viewedMonth,
                        todayDateKey = todayDateKey,
                        todayYear = todayYear,
                        todayMonth = todayMonth,
                        onBack = { selectedTrackerId = null },
                        onPrevMonth = {
                            if (viewedMonth == 0) {
                                viewedMonth = 11
                                viewedYear -= 1
                            } else {
                                viewedMonth -= 1
                            }
                        },
                        onNextMonth = {
                            if (viewedMonth == 11) {
                                viewedMonth = 0
                                viewedYear += 1
                            } else {
                                viewedMonth += 1
                            }
                        },
                        onJumpToday = {
                            viewedYear = todayYear
                            viewedMonth = todayMonth
                        },
                        onEditTracker = { editingTracker = selectedTracker },
                        onCycleDate = { dateKey -> cycleDayEntry(selectedTracker, dateKey) },
                        onOpenDayEditor = { dateKey -> editingDayContext = selectedTracker to dateKey }
                    )
                }

                activeSubView == HabitHubSubView.TODAY -> {
                    TodayOverviewContent(
                        todayCalendar = todayCalendar,
                        todayDateKey = todayDateKey,
                        todayHabits = todayHabits,
                        analyticsByTrackerId = analyticsByTrackerId,
                        activeTodos = activeTodosSorted,
                        upcomingAlarms = upcomingAlarmsSorted,
                        searchQuery = searchQuery,
                        onToggleHabitToday = { toggleTodayPresent(it) },
                        onOpenHabitDayEditor = { editingDayContext = it to todayDateKey },
                        onOpenHabitDetail = { tracker ->
                            viewedYear = todayYear
                            viewedMonth = todayMonth
                            selectedTrackerId = tracker.id
                        },
                        onAddHabit = { isCreatingTracker = true },
                        onToggleTodoCompleted = { toggleTodoCompleted(it) },
                        onToggleChecklistItem = { todo, entryId -> toggleTodoChecklistEntry(todo, entryId) },
                        onEditTodo = { editingTodo = it },
                        onAddTodo = {
                            todoModalInitialChecklist = false
                            editingTodo = null
                            showTodoModal = true
                        },
                        onCompleteAlarm = { quickCompleteReminder(it) },
                        onSnoozeAlarm10m = { quickSnooze10mReminder(it) },
                        onSwitchSubView = { activeSubView = it }
                    )
                }

                activeSubView == HabitHubSubView.HABITS -> {
                    HabitsListContent(
                        trackers = trackers,
                        analyticsByTrackerId = analyticsByTrackerId,
                        listFilter = habitListFilter,
                        searchQuery = searchQuery,
                        todayDateKey = todayDateKey,
                        currentMonthPrefix = currentMonthPrefix,
                        onSelectFilter = { habitListFilter = it },
                        onOpenTracker = { tracker ->
                            viewedYear = todayYear
                            viewedMonth = todayMonth
                            selectedTrackerId = tracker.id
                        },
                        onQuickToggleToday = { toggleTodayPresent(it) },
                        onEditTracker = { editingTracker = it },
                        onCreateTracker = { isCreatingTracker = true }
                    )
                }

                activeSubView == HabitHubSubView.TODOS -> {
                    TodosListContent(
                        todos = todos,
                        listFilter = todoListFilter,
                        searchQuery = searchQuery,
                        retentionDays = todoRetentionDays,
                        quickCaptureText = quickCaptureTodoText,
                        onQuickCaptureTextChange = { quickCaptureTodoText = it },
                        onQuickCaptureSubmit = {
                            val clean = quickCaptureTodoText.trim()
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
                                quickCaptureTodoText = ""
                                persistUpsertTodo(item, "Added \"$clean\".")
                            }
                        },
                        onSelectFilter = { todoListFilter = it },
                        onToggleTodoCompleted = { toggleTodoCompleted(it) },
                        onToggleChecklistEntry = { todo, entryId -> toggleTodoChecklistEntry(todo, entryId) },
                        onTogglePin = { toggleTodoPinned(it) },
                        onToggleNotificationPin = { toggleTodoNotificationPin(it) },
                        onEditTodo = { editingTodo = it },
                        onDeleteTodo = { pendingDeleteTodo = it },
                        onCreateTodo = { isChecklist ->
                            todoModalInitialChecklist = isChecklist
                            editingTodo = null
                            showTodoModal = true
                        }
                    )
                }

                activeSubView == HabitHubSubView.ALARMS -> {
                    RemindersTabScreen(
                        reminders = reminders,
                        searchQuery = searchQuery,
                        vaultMode = vaultMode,
                        repository = repository,
                        onRemindersUpdated = { updatedReminders ->
                            onRemindersUpdated(updatedReminders)
                            // Sync any tracker whose linked reminder was removed from Alarms
                            val activeRemIds = updatedReminders.map { it.id }.toSet()
                            val affected = trackers.filter { t ->
                                !t.linkedReminderId.isNullOrBlank() && t.linkedReminderId !in activeRemIds
                            }
                            if (affected.isNotEmpty()) {
                                scope.launch {
                                    var latestTrackers = trackers
                                    withContext(Dispatchers.IO) {
                                        affected.forEach { t ->
                                            latestTrackers = repository.upsertTracker(
                                                vaultMode,
                                                t.copy(
                                                    reminderHour = null,
                                                    reminderMinute = null,
                                                    linkedReminderId = null,
                                                    updatedAt = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                    }
                                    onTrackersUpdated(latestTrackers)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    // ==================== Modals & Dialogs ====================

    if (isCreatingTracker || editingTracker != null) {
        val currentEditing = editingTracker
        HabitEditorDialog(
            initialTracker = currentEditing,
            onDismiss = {
                isCreatingTracker = false
                editingTracker = null
            },
            onSave = { saved ->
                val wasEditing = currentEditing != null
                val prevLinkedId = currentEditing?.linkedReminderId
                isCreatingTracker = false
                editingTracker = null
                persistHabitWithReminder(
                    tracker = saved,
                    previousLinkedReminderId = prevLinkedId,
                    feedback = if (wasEditing) "Updated \"${saved.name}\"." else "Created \"${saved.name}\"."
                )
            },
            onToggleArchive = { target ->
                editingTracker = null
                val nextArchived = !target.archived
                persistHabitWithReminder(
                    tracker = target.copy(archived = nextArchived, updatedAt = System.currentTimeMillis()),
                    previousLinkedReminderId = target.linkedReminderId,
                    feedback = if (nextArchived) "Archived \"${target.name}\"." else "Restored \"${target.name}\"."
                )
            },
            onRequestDelete = { target ->
                editingTracker = null
                pendingDeleteTracker = target
            }
        )
    }

    editingDayContext?.let { (tracker, dateKey) ->
        val freshTracker = trackers.firstOrNull { it.id == tracker.id } ?: tracker
        HabitDayEntryDialog(
            tracker = freshTracker,
            dateKey = dateKey,
            initialEntry = freshTracker.entries[dateKey],
            onDismiss = { editingDayContext = null },
            onSave = { updatedEntry ->
                editingDayContext = null
                persistDayEntry(freshTracker, dateKey, updatedEntry)
            }
        )
    }

    pendingDeleteTracker?.let { target ->
        LikkhoHairlineDialog(
            onDismissRequest = { pendingDeleteTracker = null },
            title = "Delete Habit",
            subtitle = "REMOVE LOGS & ALARM",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { pendingDeleteTracker = null }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Delete",
                    bgColor = colors.crimson,
                    onClick = {
                        val toDelete = target
                        pendingDeleteTracker = null
                        persistDeleteTracker(toDelete)
                    }
                )
            }
        ) {
            Text(
                text = "Delete \"${target.name}\" along with all ${target.entries.size} logged calendar days and any linked habit alarm?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.text
            )
        }
    }

    if (showTodoModal || editingTodo != null) {
        val currentEditingTodo = editingTodo
        TodoModal(
            initialTodo = currentEditingTodo,
            initialIsChecklist = currentEditingTodo?.isChecklist ?: todoModalInitialChecklist,
            onDismiss = {
                showTodoModal = false
                editingTodo = null
            },
            onSave = { saved ->
                val wasEditing = currentEditingTodo != null
                showTodoModal = false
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
            subtitle = "CANCEL TASK & ALERTS",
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
                        val toDelete = target
                        pendingDeleteTodo = null
                        persistDeleteTodo(toDelete)
                    }
                )
            }
        ) {
            Text(
                text = "Permanently delete \"${target.title.ifBlank { "Untitled To-Do" }}\"?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.text
            )
        }
    }
}

// ==================== Sub-View 1: TODAY ====================

@Composable
private fun TodayOverviewContent(
    todayCalendar: Calendar,
    todayDateKey: String,
    todayHabits: List<RecurringTracker>,
    analyticsByTrackerId: Map<String, HabitAnalytics>,
    activeTodos: List<TodoItem>,
    upcomingAlarms: List<StandaloneReminder>,
    searchQuery: String,
    onToggleHabitToday: (RecurringTracker) -> Unit,
    onOpenHabitDayEditor: (RecurringTracker) -> Unit,
    onOpenHabitDetail: (RecurringTracker) -> Unit,
    onAddHabit: () -> Unit,
    onToggleTodoCompleted: (TodoItem) -> Unit,
    onToggleChecklistItem: (TodoItem, String) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onAddTodo: () -> Unit,
    onCompleteAlarm: (StandaloneReminder) -> Unit,
    onSnoozeAlarm10m: (StandaloneReminder) -> Unit,
    onSwitchSubView: (HabitHubSubView) -> Unit
) {
    val colors = LikkhoTheme.colors
    val todayTitle = remember(todayCalendar) {
        SimpleDateFormat("EEEE, dd MMM", Locale.ENGLISH).format(todayCalendar.time)
    }
    val completedHabitsToday = remember(todayHabits, todayDateKey) {
        todayHabits.count { it.entries[todayDateKey]?.status == TrackerEntryStatus.PRESENT }
    }
    val nowMs = System.currentTimeMillis()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Today Snapshot Strip
        item(key = "today_snapshot") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = todayTitle,
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = colors.text
                    )
                    Text(
                        text = "TODAY",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = colors.accent
                    )
                }
                HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SnapshotStatTile(
                        label = "HABITS",
                        value = "$completedHabitsToday/${todayHabits.size}",
                        valueColor = if (todayHabits.isNotEmpty() && completedHabitsToday == todayHabits.size) {
                            colors.emerald
                        } else {
                            colors.accent
                        },
                        onClick = { onSwitchSubView(HabitHubSubView.HABITS) },
                        modifier = Modifier.weight(1f)
                    )
                    SnapshotStatTile(
                        label = "TO-DOS",
                        value = "${activeTodos.size}",
                        valueColor = colors.text,
                        onClick = { onSwitchSubView(HabitHubSubView.TODOS) },
                        modifier = Modifier.weight(1f)
                    )
                    SnapshotStatTile(
                        label = "ALARMS",
                        value = "${upcomingAlarms.size}",
                        valueColor = if (upcomingAlarms.any { it.triggerAtMs <= nowMs }) colors.crimson else colors.text,
                        onClick = { onSwitchSubView(HabitHubSubView.ALARMS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 1: Today's Scheduled Habits
        item(key = "sec_today_habits") {
            SectionHeaderRow(
                title = "TODAY'S HABITS (${completedHabitsToday}/${todayHabits.size})",
                actionLabel = "+ Habit",
                onActionClick = onAddHabit
            )
        }

        if (todayHabits.isEmpty()) {
            item(key = "empty_today_habits") {
                CompactEmptyCard(
                    message = if (searchQuery.isNotBlank()) {
                        "No habits scheduled today match \"$searchQuery\"."
                    } else {
                        "No habits scheduled for today. Create a Build, Quit, or Hisaab tracker."
                    },
                    actionLabel = if (searchQuery.isBlank()) "Create Habit" else null,
                    onAction = onAddHabit
                )
            }
        } else {
            items(todayHabits, key = { "th_${it.id}" }) { tracker ->
                val analytics = analyticsByTrackerId[tracker.id]
                    ?: computeHabitAnalytics(tracker, todayCalendar)
                TodayHabitRowCard(
                    tracker = tracker,
                    analytics = analytics,
                    todayEntry = tracker.entries[todayDateKey],
                    onTogglePresent = { onToggleHabitToday(tracker) },
                    onLongPressCheckIn = { onOpenHabitDayEditor(tracker) },
                    onOpenDetail = { onOpenHabitDetail(tracker) }
                )
            }
        }

        // Section 2: Active To-Dos
        item(key = "sec_today_todos") {
            SectionHeaderRow(
                title = "ACTIVE TO-DOS (${activeTodos.size})",
                actionLabel = "+ To-Do",
                onActionClick = onAddTodo
            )
        }

        if (activeTodos.isEmpty()) {
            item(key = "empty_today_todos") {
                CompactEmptyCard(
                    message = if (searchQuery.isNotBlank()) {
                        "No active To-Dos match \"$searchQuery\"."
                    } else {
                        "All caught up. Tap + To-Do for tasks or checklists."
                    },
                    actionLabel = if (searchQuery.isBlank()) "New To-Do" else null,
                    onAction = onAddTodo
                )
            }
        } else {
            val previewTodos = activeTodos.take(6)
            items(previewTodos, key = { "tt_${it.id}" }) { todo ->
                TodayTodoRowCard(
                    todo = todo,
                    onToggleComplete = { onToggleTodoCompleted(todo) },
                    onToggleChecklistEntry = { entryId -> onToggleChecklistItem(todo, entryId) },
                    onClick = { onEditTodo(todo) }
                )
            }
            if (activeTodos.size > previewTodos.size) {
                item(key = "more_todos_btn") {
                    ViewAllLinkRow(
                        label = "View all ${activeTodos.size} To-Dos",
                        onClick = { onSwitchSubView(HabitHubSubView.TODOS) }
                    )
                }
            }
        }

        // Section 3: Upcoming Alarms
        item(key = "sec_today_alarms") {
            SectionHeaderRow(
                title = "UPCOMING ALARMS (${upcomingAlarms.size})",
                actionLabel = "All ->",
                onActionClick = { onSwitchSubView(HabitHubSubView.ALARMS) }
            )
        }

        if (upcomingAlarms.isEmpty()) {
            item(key = "empty_today_alarms") {
                CompactEmptyCard(
                    message = if (searchQuery.isNotBlank()) {
                        "No upcoming alarms match \"$searchQuery\"."
                    } else {
                        "No upcoming alarms scheduled."
                    },
                    actionLabel = if (searchQuery.isBlank()) "Open Alarms" else null,
                    onAction = { onSwitchSubView(HabitHubSubView.ALARMS) }
                )
            }
        } else {
            val previewAlarms = upcomingAlarms.take(5)
            items(previewAlarms, key = { "ta_${it.id}" }) { alarm ->
                TodayAlarmRowCard(
                    reminder = alarm,
                    nowMs = nowMs,
                    onMarkDone = { onCompleteAlarm(alarm) },
                    onSnooze10m = { onSnoozeAlarm10m(alarm) },
                    onOpenAlarms = { onSwitchSubView(HabitHubSubView.ALARMS) }
                )
            }
            if (upcomingAlarms.size > previewAlarms.size) {
                item(key = "more_alarms_btn") {
                    ViewAllLinkRow(
                        label = "View all ${upcomingAlarms.size} alarms",
                        onClick = { onSwitchSubView(HabitHubSubView.ALARMS) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SnapshotStatTile(
    label: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = modifier
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = valueColor,
                fontFeatureSettings = "tnum"
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Mono,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.muted
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.7.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .clickable { onActionClick() }
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = actionLabel,
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = colors.accent
            )
        }
    }
}

@Composable
private fun CompactEmptyCard(
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = message,
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 12.sp,
            color = colors.muted,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .background(colors.accent)
                    .clickable { onAction() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun ViewAllLinkRow(
    label: String,
    onClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Sans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = colors.accent
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodayHabitRowCard(
    tracker: RecurringTracker,
    analytics: HabitAnalytics,
    todayEntry: TrackerDayEntry?,
    onTogglePresent: () -> Unit,
    onLongPressCheckIn: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val accentColor = parseHexColor(tracker.accentHex, colors.accent)
    val isPresent = todayEntry?.status == TrackerEntryStatus.PRESENT
    val isAbsent = todayEntry?.status == TrackerEntryStatus.ABSENT
    val isSkipped = todayEntry?.status == TrackerEntryStatus.SKIPPED

    val actionLabel = when {
        isPresent && tracker.habitMode == HabitMode.QUIT -> "Clean ✓"
        isPresent -> {
            val qty = todayEntry?.quantity ?: tracker.defaultQuantity
            if (tracker.habitMode == HabitMode.HISAAB && tracker.unitLabel.isNotBlank()) {
                "✓ ${formatQty(qty)} ${tracker.unitLabel}"
            } else {
                "Done ✓"
            }
        }
        isAbsent && tracker.habitMode == HabitMode.QUIT -> "Relapse ✗"
        isAbsent -> "Missed ✗"
        isSkipped -> "Skipped"
        tracker.habitMode == HabitMode.QUIT -> "Clean?"
        else -> "Check In"
    }

    val badgeBg = when {
        isPresent -> colors.emerald.copy(alpha = 0.14f)
        isAbsent -> colors.crimson.copy(alpha = 0.12f)
        else -> colors.bg
    }
    val badgeBorder = when {
        isPresent -> colors.emerald
        isAbsent -> colors.crimson
        else -> colors.border
    }
    val badgeTextColor = when {
        isPresent -> colors.emerald
        isAbsent -> colors.crimson
        isSkipped -> colors.muted
        else -> colors.text
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable { onOpenDetail() }
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentColor)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = tracker.name,
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModeBadge(mode = tracker.habitMode)
                    StreakBadge(analytics = analytics)
                    if (tracker.reminderHour != null && tracker.reminderMinute != null) {
                        Text(
                            text = formatHourMinute(tracker.reminderHour, tracker.reminderMinute),
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.muted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .height(34.dp)
                    .background(badgeBg)
                    .border(LikkhoHairlineBorder, badgeBorder, RectangleShape)
                    .combinedClickable(
                        onClick = onTogglePresent,
                        onLongClick = onLongPressCheckIn
                    )
                    .padding(horizontal = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = badgeTextColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TodayTodoRowCard(
    todo: TodoItem,
    onToggleComplete: () -> Unit,
    onToggleChecklistEntry: (String) -> Unit,
    onClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val dueMs = todo.reminderAtMs ?: todo.dueAtMs
    val isOverdue = !todo.isCompleted && dueMs != null && dueMs <= System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(
                LikkhoHairlineBorder,
                if (isOverdue) colors.crimson.copy(alpha = 0.6f) else colors.border,
                RectangleShape
            )
            .clickable { onClick() }
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(if (todo.isCompleted) colors.emerald else colors.bg)
                    .border(
                        LikkhoHairlineBorder,
                        if (todo.isCompleted) colors.emerald else colors.border,
                        RectangleShape
                    )
                    .clickable { onToggleComplete() },
                contentAlignment = Alignment.Center
            ) {
                if (todo.isCompleted) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Toggle done",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = todo.title.ifBlank { "Untitled To-Do" },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (todo.isCompleted) colors.muted else colors.text,
                    textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!todo.isChecklist && todo.content.isNotBlank()) {
                    Text(
                        text = todo.content.replace("\n", " "),
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (todo.pinned) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = "Pinned",
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (dueMs != null) {
                Text(
                    text = formatCompactDateTime(dueMs),
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 10.sp,
                    color = if (isOverdue) colors.crimson else colors.muted
                )
            }
        }

        if (todo.isChecklist && todo.items.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(start = 32.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                todo.items.take(4).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChecklistEntry(entry.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = if (entry.checked) {
                                Icons.Outlined.CheckBox
                            } else {
                                Icons.Outlined.CheckBoxOutlineBlank
                            },
                            contentDescription = null,
                            tint = if (entry.checked) colors.emerald else colors.muted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = entry.text,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            color = if (entry.checked) colors.muted else colors.text,
                            textDecoration = if (entry.checked) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (todo.items.size > 4) {
                    Text(
                        text = "+${todo.items.size - 4} more items...",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayAlarmRowCard(
    reminder: StandaloneReminder,
    nowMs: Long,
    onMarkDone: () -> Unit,
    onSnooze10m: () -> Unit,
    onOpenAlarms: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val isOverdue = reminder.triggerAtMs <= nowMs

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(
                LikkhoHairlineBorder,
                if (isOverdue) colors.crimson.copy(alpha = 0.6f) else colors.border,
                RectangleShape
            )
            .clickable { onOpenAlarms() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = reminder.title.ifBlank { "Alarm" },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!reminder.linkedTrackerId.isNullOrBlank()) {
                    Text(
                        text = "HABIT",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = colors.emerald,
                        modifier = Modifier
                            .background(colors.emerald.copy(alpha = 0.1f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formatCompactDateTime(reminder.triggerAtMs),
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 10.sp,
                    color = if (isOverdue) colors.crimson else colors.accent
                )
                if (reminder.repeat != ReminderRepeat.NONE) {
                    Text(
                        text = "· ${reminder.repeat.displayLabel}",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.muted
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .background(colors.bg)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable { onSnooze10m() }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+10m",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 10.sp,
                    color = colors.text
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(colors.bg)
                    .border(LikkhoHairlineBorder, colors.emerald.copy(alpha = 0.65f), RectangleShape)
                    .clickable { onMarkDone() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Mark alarm done",
                    tint = colors.emerald,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// ==================== Sub-View 2: HABITS ====================

@Composable
private fun HabitsListContent(
    trackers: List<RecurringTracker>,
    analyticsByTrackerId: Map<String, HabitAnalytics>,
    listFilter: HabitListFilter,
    searchQuery: String,
    todayDateKey: String,
    currentMonthPrefix: String,
    onSelectFilter: (HabitListFilter) -> Unit,
    onOpenTracker: (RecurringTracker) -> Unit,
    onQuickToggleToday: (RecurringTracker) -> Unit,
    onEditTracker: (RecurringTracker) -> Unit,
    onCreateTracker: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val todayCalendar = remember { Calendar.getInstance() }

    val counts = remember(trackers) {
        val active = trackers.count { !it.archived }
        val archived = trackers.count { it.archived }
        mapOf(
            HabitListFilter.ACTIVE to active,
            HabitListFilter.ARCHIVED to archived,
            HabitListFilter.ALL to trackers.size
        )
    }

    val filteredTrackers = remember(trackers, listFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        trackers.filter { t ->
            val matchesFilter = when (listFilter) {
                HabitListFilter.ACTIVE -> !t.archived
                HabitListFilter.ARCHIVED -> t.archived
                HabitListFilter.ALL -> true
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            t.name.lowercase(Locale.getDefault()).contains(q) ||
                t.unitLabel.lowercase(Locale.getDefault()).contains(q) ||
                t.habitMode.displayLabel.lowercase(Locale.getDefault()).contains(q) ||
                t.notes.lowercase(Locale.getDefault()).contains(q)
        }.sortedWith(
            compareBy<RecurringTracker> { it.archived }
                .thenByDescending { it.updatedAt }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HabitListFilter.entries.forEach { filter ->
                    val selected = listFilter == filter
                    FilterChipBox(
                        label = filter.label,
                        count = counts[filter] ?: 0,
                        selected = selected,
                        onClick = { onSelectFilter(filter) }
                    )
                }
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            if (filteredTrackers.isEmpty()) {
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
                                imageVector = if (searchQuery.isNotBlank()) {
                                    Icons.Outlined.Search
                                } else {
                                    Icons.Outlined.CalendarMonth
                                },
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No matching habits"
                                listFilter == HabitListFilter.ARCHIVED -> "No archived habits"
                                else -> "No habits or trackers yet"
                            },
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = colors.text,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No items matched \"$searchQuery\"."
                                listFilter == HabitListFilter.ARCHIVED -> "Archived trackers appear here."
                                else -> "Track Build habits, Quit streaks, or daily Milk / Hisaab quantities with streaks, 30d consistency, and optional daily alarms."
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                        if (searchQuery.isBlank() && listFilter != HabitListFilter.ARCHIVED) {
                            Spacer(modifier = Modifier.height(14.dp))
                            LikkhoDialogPrimaryButton(
                                text = "New Habit",
                                leadingIcon = Icons.Outlined.Add,
                                onClick = onCreateTracker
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
                    items(filteredTrackers, key = { it.id }) { tracker ->
                        val analytics = analyticsByTrackerId[tracker.id]
                            ?: computeHabitAnalytics(tracker, todayCalendar)
                        HabitSummaryCard(
                            tracker = tracker,
                            analytics = analytics,
                            todayEntry = tracker.entries[todayDateKey],
                            monthSummary = computeMonthlySummary(tracker, currentMonthPrefix),
                            onOpenDetail = { onOpenTracker(tracker) },
                            onQuickToggleToday = { onQuickToggleToday(tracker) },
                            onEdit = { onEditTracker(tracker) }
                        )
                    }
                }
            }
        }

        // Bottom-right FAB
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .shadow(8.dp, RectangleShape)
                .height(42.dp)
                .background(colors.accent)
                .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                .clickable { onCreateTracker() }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "New Habit",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Habit",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun HabitSummaryCard(
    tracker: RecurringTracker,
    analytics: HabitAnalytics,
    todayEntry: TrackerDayEntry?,
    monthSummary: HabitMonthlySummary,
    onOpenDetail: () -> Unit,
    onQuickToggleToday: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val accentColor = parseHexColor(tracker.accentHex, colors.accent)

    val todayBadgeText = when (todayEntry?.status) {
        TrackerEntryStatus.PRESENT -> if (tracker.habitMode == HabitMode.QUIT) "Clean ✓" else "Today ✓"
        TrackerEntryStatus.ABSENT -> if (tracker.habitMode == HabitMode.QUIT) "Relapse ✗" else "Today ✗"
        TrackerEntryStatus.SKIPPED -> "Skipped"
        null -> if (tracker.habitMode == HabitMode.QUIT) "Clean?" else "Mark Today"
    }
    val todayBadgeBg = when (todayEntry?.status) {
        TrackerEntryStatus.PRESENT -> colors.emerald.copy(alpha = 0.14f)
        TrackerEntryStatus.ABSENT -> colors.crimson.copy(alpha = 0.12f)
        else -> colors.bg
    }
    val todayBadgeBorder = when (todayEntry?.status) {
        TrackerEntryStatus.PRESENT -> colors.emerald
        TrackerEntryStatus.ABSENT -> colors.crimson
        else -> colors.border
    }
    val todayBadgeTextColor = when (todayEntry?.status) {
        TrackerEntryStatus.PRESENT -> colors.emerald
        TrackerEntryStatus.ABSENT -> colors.crimson
        TrackerEntryStatus.SKIPPED -> colors.muted
        null -> colors.text
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .alpha(if (tracker.archived) 0.72f else 1f)
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable { onOpenDetail() }
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentColor)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = tracker.name,
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModeBadge(mode = tracker.habitMode)
                        val scheduleLabel = if (tracker.scheduleType == HabitScheduleType.WEEKLY_TARGET) {
                            "${tracker.weeklyTargetCount}x/wk"
                        } else {
                            tracker.scheduleType.displayLabel
                        }
                        Text(
                            text = scheduleLabel,
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.muted,
                            modifier = Modifier
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        if (tracker.reminderHour != null && tracker.reminderMinute != null) {
                            Row(
                                modifier = Modifier
                                    .background(colors.bg)
                                    .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Alarm,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = formatHourMinute(tracker.reminderHour, tracker.reminderMinute),
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 10.sp,
                                    color = colors.text
                                )
                            }
                        }
                    }
                }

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
                        contentDescription = "Edit Habit",
                        tint = colors.muted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreakBadge(analytics = analytics)
                    Text(
                        text = "30d: ${analytics.consistency30d}%",
                        style = TextStyle(
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.text,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                    if (tracker.habitMode == HabitMode.HISAAB && tracker.ratePerUnit > 0.0) {
                        Text(
                            text = formatAmount(tracker.currencySymbol, monthSummary.totalAmount),
                            style = TextStyle(
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.accent,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .background(todayBadgeBg)
                        .border(LikkhoHairlineBorder, todayBadgeBorder, RectangleShape)
                        .clickable { onQuickToggleToday() }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = todayBadgeText,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = todayBadgeTextColor
                    )
                }
            }
        }
    }
}

// ==================== Habit Calendar Detail View ====================

@Composable
private fun HabitCalendarDetailView(
    tracker: RecurringTracker,
    analytics: HabitAnalytics,
    viewedYear: Int,
    viewedMonth: Int,
    todayDateKey: String,
    todayYear: Int,
    todayMonth: Int,
    onBack: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onEditTracker: () -> Unit,
    onCycleDate: (String) -> Unit,
    onOpenDayEditor: (String) -> Unit
) {
    val colors = LikkhoTheme.colors
    val accentColor = parseHexColor(tracker.accentHex, colors.accent)
    val monthPrefix = remember(viewedYear, viewedMonth) { formatMonthPrefix(viewedYear, viewedMonth) }
    val monthSummary = remember(tracker, monthPrefix) { computeMonthlySummary(tracker, monthPrefix) }
    val isViewingCurrentMonth = viewedYear == todayYear && viewedMonth == todayMonth

    val monthCal = remember(viewedYear, viewedMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val monthTitle = remember(viewedYear, viewedMonth) {
        SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(monthCal.time)
    }
    val daysInMonth = remember(viewedYear, viewedMonth) {
        monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val firstDayOffset = remember(viewedYear, viewedMonth) {
        monthCal.get(Calendar.DAY_OF_WEEK) - 1
    }

    val monthNotes = remember(tracker.entries, monthPrefix) {
        tracker.entries.values
            .filter { it.dateKey.startsWith(monthPrefix) && it.note.isNotBlank() }
            .sortedByDescending { it.dateKey }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Detail Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        .size(34.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.text,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(30.dp)
                        .background(accentColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tracker.name,
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tracker.habitMode.displayLabel,
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.muted
                        )
                        if (tracker.reminderHour != null && tracker.reminderMinute != null) {
                            Text(
                                text = "· Alarm ${formatHourMinute(tracker.reminderHour, tracker.reminderMinute)}",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 10.sp,
                                color = colors.accent
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colors.bg)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable { onEditTracker() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit Habit",
                    tint = colors.text,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Streak & Consistency Performance Card
            item(key = "habit_performance") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMetricTile(
                        label = if (analytics.isWeeklyGoal) "STREAK (WKS)" else "STREAK",
                        value = if (analytics.isWeeklyGoal) "${analytics.currentStreak}w" else "${analytics.currentStreak}d",
                        valueColor = if (analytics.currentStreak > 0) colors.emerald else colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    DetailMetricTile(
                        label = "BEST",
                        value = if (analytics.isWeeklyGoal) "${analytics.bestStreak}w" else "${analytics.bestStreak}d",
                        valueColor = colors.accent,
                        modifier = Modifier.weight(1f)
                    )
                    DetailMetricTile(
                        label = "30D CONSIST.",
                        value = "${analytics.consistency30d}%",
                        valueColor = if (analytics.consistency30d >= 75) colors.emerald else colors.text,
                        modifier = Modifier.weight(1f)
                    )
                    if (analytics.isWeeklyGoal) {
                        DetailMetricTile(
                            label = "THIS WEEK",
                            value = "${analytics.weekCompleted}/${tracker.weeklyTargetCount}",
                            valueColor = if (analytics.weekCompleted >= tracker.weeklyTargetCount) colors.emerald else colors.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Monthly Calendar Grid
            item(key = "calendar_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable { onPrevMonth() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "Previous month",
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = monthTitle,
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = colors.text
                            )
                            if (!isViewingCurrentMonth) {
                                Box(
                                    modifier = Modifier
                                        .background(colors.bg)
                                        .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                                        .clickable { onJumpToday() }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Today",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = colors.accent
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable { onNextMonth() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Next month",
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dayName ->
                            Text(
                                text = dayName,
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = colors.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

                    val totalCells = firstDayOffset + daysInMonth
                    val rows = (totalCells + 6) / 7
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (row in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0 until 7) {
                                    val cellIdx = row * 7 + col
                                    val dayNumber = cellIdx - firstDayOffset + 1
                                    if (dayNumber < 1 || dayNumber > daysInMonth) {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                        )
                                    } else {
                                        val dateKey = formatDateKey(viewedYear, viewedMonth, dayNumber)
                                        val entry = tracker.entries[dateKey]
                                        val isToday = dateKey == todayDateKey
                                        HabitCalendarDayCell(
                                            dayNumber = dayNumber,
                                            entry = entry,
                                            defaultQty = tracker.defaultQuantity,
                                            unitLabel = tracker.unitLabel,
                                            isToday = isToday,
                                            onClick = { onCycleDate(dateKey) },
                                            onLongClick = { onOpenDayEditor(dateKey) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hintText = if (tracker.habitMode == HabitMode.QUIT) {
                            "Tap day: Clean ✓ / Relapse ✗ / Skip · Long-press: note"
                        } else {
                            "Tap day: ✓ / ✗ / Skip · Long-press: qty & note"
                        }
                        Text(
                            text = hintText,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 10.sp,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Monthly Summary Card
            item(key = "monthly_summary") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "MONTHLY SUMMARY",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.7.sp,
                            color = colors.muted
                        )
                        Text(
                            text = monthTitle,
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.muted
                        )
                    }
                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.bg)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricTile(
                            label = if (tracker.habitMode == HabitMode.QUIT) "Clean ✓" else "Present ✓",
                            value = "${monthSummary.presentDays} d",
                            valueColor = colors.emerald,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            label = if (tracker.habitMode == HabitMode.QUIT) "Relapse ✗" else "Missed ✗",
                            value = "${monthSummary.absentDays} d",
                            valueColor = colors.crimson,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            label = "Skipped",
                            value = "${monthSummary.skippedDays} d",
                            valueColor = colors.muted,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (tracker.habitMode == HabitMode.HISAAB || tracker.ratePerUnit > 0.0 || tracker.unitLabel.isNotBlank()) {
                        HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.bg)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL QUANTITY",
                                    fontFamily = LikkhoFontFamilies.Sans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.5.sp,
                                    color = colors.muted
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val unitSuffix = tracker.unitLabel.trim().let { if (it.isEmpty()) "" else " $it" }
                                Text(
                                    text = "${formatQty(monthSummary.totalQuantity)}$unitSuffix",
                                    style = TextStyle(
                                        fontFamily = LikkhoFontFamilies.Mono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = colors.text,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }

                            if (tracker.ratePerUnit > 0.0) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "ESTIMATED BILL",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        letterSpacing = 0.5.sp,
                                        color = colors.muted
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = formatAmount(tracker.currencySymbol, monthSummary.totalAmount),
                                        style = TextStyle(
                                            fontFamily = LikkhoFontFamilies.Mono,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 19.sp,
                                            color = colors.accent,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                            }
                        }

                        if (tracker.ratePerUnit > 0.0) {
                            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                            val unitStr = tracker.unitLabel.trim().ifBlank { "unit" }
                            Text(
                                text = "${formatQty(monthSummary.totalQuantity)} $unitStr × ${formatAmount(tracker.currencySymbol, tracker.ratePerUnit)} = ${formatAmount(tracker.currencySymbol, monthSummary.totalAmount)}",
                                style = TextStyle(
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 11.sp,
                                    color = colors.muted,
                                    fontFeatureSettings = "tnum"
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surface)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (tracker.notes.isNotBlank()) {
                item(key = "habit_notes") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "HABIT NOTES",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            color = colors.muted
                        )
                        Text(
                            text = tracker.notes,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.text
                        )
                    }
                }
            }

            if (monthNotes.isNotEmpty()) {
                item(key = "day_notes_header") {
                    Text(
                        text = "DAY NOTES THIS MONTH (${monthNotes.size})",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.7.sp,
                        color = colors.muted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(monthNotes, key = { it.dateKey }) { dayEntry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onOpenDayEditor(dayEntry.dateKey) }
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = formatFriendlyDate(dayEntry.dateKey),
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = colors.accent
                                )
                                val statusBadge = when (dayEntry.status) {
                                    TrackerEntryStatus.PRESENT -> "✓"
                                    TrackerEntryStatus.ABSENT -> "✗"
                                    TrackerEntryStatus.SKIPPED -> "Skip"
                                }
                                Text(
                                    text = statusBadge,
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = when (dayEntry.status) {
                                        TrackerEntryStatus.PRESENT -> colors.emerald
                                        TrackerEntryStatus.ABSENT -> colors.crimson
                                        TrackerEntryStatus.SKIPPED -> colors.muted
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = dayEntry.note,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                color = colors.text
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit day entry",
                            tint = colors.muted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitCalendarDayCell(
    dayNumber: Int,
    entry: TrackerDayEntry?,
    defaultQty: Double,
    unitLabel: String,
    isToday: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val (bgColor, borderColor, badgeText, badgeColor) = when (entry?.status) {
        TrackerEntryStatus.PRESENT -> {
            val qtyVal = entry.quantity ?: defaultQty
            val showQty = abs(qtyVal - defaultQty) > 0.001 || (unitLabel.isNotBlank() && qtyVal > 0.0)
            val label = if (showQty) "✓${formatQty(qtyVal)}" else "✓"
            CellQuad(
                colors.emerald.copy(alpha = 0.14f),
                if (isToday) colors.accent else colors.emerald.copy(alpha = 0.7f),
                label,
                colors.emerald
            )
        }
        TrackerEntryStatus.ABSENT -> CellQuad(
            colors.crimson.copy(alpha = 0.12f),
            if (isToday) colors.accent else colors.crimson.copy(alpha = 0.7f),
            "✗",
            colors.crimson
        )
        TrackerEntryStatus.SKIPPED -> CellQuad(
            colors.surface,
            if (isToday) colors.accent else colors.border,
            "—",
            colors.muted
        )
        null -> CellQuad(
            colors.bg,
            if (isToday) colors.accent else colors.hairline,
            "",
            colors.muted
        )
    }

    Box(
        modifier = modifier
            .height(50.dp)
            .background(bgColor)
            .border(if (isToday) 1.5.dp else LikkhoHairlineBorder, borderColor, RectangleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(3.dp)
    ) {
        Text(
            text = "$dayNumber",
            style = TextStyle(
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp,
                color = if (isToday) colors.accent else colors.text,
                fontFeatureSettings = "tnum"
            ),
            modifier = Modifier.align(Alignment.TopStart)
        )

        if (!entry?.note.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(colors.accent)
                    .align(Alignment.TopEnd)
            )
        }

        if (badgeText.isNotEmpty()) {
            Text(
                text = badgeText,
                style = TextStyle(
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = badgeColor,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun DetailMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = modifier
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = valueColor,
                fontFeatureSettings = "tnum"
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Mono,
            fontSize = 9.sp,
            color = colors.muted,
            maxLines = 1
        )
    }
}

// ==================== Sub-View 3: TO-DOS ====================

@Composable
private fun TodosListContent(
    todos: List<TodoItem>,
    listFilter: TodoListFilter,
    searchQuery: String,
    retentionDays: Int,
    quickCaptureText: String,
    onQuickCaptureTextChange: (String) -> Unit,
    onQuickCaptureSubmit: () -> Unit,
    onSelectFilter: (TodoListFilter) -> Unit,
    onToggleTodoCompleted: (TodoItem) -> Unit,
    onToggleChecklistEntry: (TodoItem, String) -> Unit,
    onTogglePin: (TodoItem) -> Unit,
    onToggleNotificationPin: (TodoItem) -> Unit,
    onEditTodo: (TodoItem) -> Unit,
    onDeleteTodo: (TodoItem) -> Unit,
    onCreateTodo: (Boolean) -> Unit
) {
    val colors = LikkhoTheme.colors

    val counts = remember(todos) {
        mapOf(
            TodoListFilter.ACTIVE to todos.count { !it.isCompleted },
            TodoListFilter.DONE to todos.count { it.isCompleted },
            TodoListFilter.PINNED to todos.count { it.pinned },
            TodoListFilter.ALL to todos.size
        )
    }

    val filteredTodos = remember(todos, listFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        todos.filter { item ->
            val matchesFilter = when (listFilter) {
                TodoListFilter.ACTIVE -> !item.isCompleted
                TodoListFilter.DONE -> item.isCompleted
                TodoListFilter.PINNED -> item.pinned
                TodoListFilter.ALL -> true
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            todoMatchesQuery(item, q)
        }.sortedWith(
            if (listFilter == TodoListFilter.DONE) {
                compareByDescending<TodoItem> { it.completedAt ?: it.updatedAt }
            } else {
                compareBy<TodoItem> { it.isCompleted }
                    .thenByDescending { it.pinned }
                    .thenBy { it.reminderAtMs ?: it.dueAtMs ?: Long.MAX_VALUE }
                    .thenByDescending { it.updatedAt }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                TodoListFilter.entries.forEach { filter ->
                    FilterChipBox(
                        label = filter.label,
                        count = counts[filter] ?: 0,
                        selected = listFilter == filter,
                        onClick = { onSelectFilter(filter) }
                    )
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

            // Fast Inline Quick-Capture Row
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
                            text = "Quick capture task...",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            color = colors.muted
                        )
                    }
                    BasicTextField(
                        value = quickCaptureText,
                        onValueChange = onQuickCaptureTextChange,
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
                        keyboardActions = KeyboardActions(onDone = { onQuickCaptureSubmit() }),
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
                        .clickable { onQuickCaptureSubmit() }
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
                                imageVector = if (searchQuery.isNotBlank()) {
                                    Icons.Outlined.Search
                                } else {
                                    Icons.Outlined.TaskAlt
                                },
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No matching To-Dos"
                                listFilter == TodoListFilter.DONE -> "No completed To-Dos yet"
                                listFilter == TodoListFilter.PINNED -> "No pinned To-Dos"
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
                            text = "Capture quick tasks, interactive checklists, pin priorities, or set due-time alerts.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                        if (searchQuery.isBlank() && listFilter != TodoListFilter.DONE) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LikkhoDialogOutlineButton(
                                    text = "+ Checklist",
                                    onClick = { onCreateTodo(true) }
                                )
                                LikkhoDialogPrimaryButton(
                                    text = "New To-Do",
                                    leadingIcon = Icons.Outlined.Add,
                                    onClick = { onCreateTodo(false) }
                                )
                            }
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
                        TodoFullCard(
                            todo = todo,
                            onToggleComplete = { onToggleTodoCompleted(todo) },
                            onToggleChecklistEntry = { entryId -> onToggleChecklistEntry(todo, entryId) },
                            onTogglePin = { onTogglePin(todo) },
                            onToggleNotificationPin = { onToggleNotificationPin(todo) },
                            onEdit = { onEditTodo(todo) },
                            onDelete = { onDeleteTodo(todo) }
                        )
                    }
                }
            }
        }

        // Bottom-right Dual FABs (+ Checklist & + To-Do)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .shadow(6.dp, RectangleShape)
                    .height(42.dp)
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable { onCreateTodo(true) }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckBox,
                    contentDescription = "New Checklist",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Checklist",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = colors.text
                )
            }

            Row(
                modifier = Modifier
                    .shadow(8.dp, RectangleShape)
                    .height(42.dp)
                    .background(colors.accent)
                    .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                    .clickable { onCreateTodo(false) }
                    .padding(horizontal = 14.dp),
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
    }
}

@Composable
private fun TodoFullCard(
    todo: TodoItem,
    onToggleComplete: () -> Unit,
    onToggleChecklistEntry: (String) -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                        .background(if (todo.isCompleted) colors.emerald else colors.bg)
                        .border(
                            LikkhoHairlineBorder,
                            if (todo.isCompleted) colors.emerald else colors.border,
                            RectangleShape
                        )
                        .clickable { onToggleComplete() },
                    contentAlignment = Alignment.Center
                ) {
                    if (todo.isCompleted) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Reopen",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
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
                    if (!todo.isChecklist && todo.content.isNotBlank()) {
                        Text(
                            text = todo.content,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.muted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (todo.isChecklist && todo.items.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    todo.items.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleChecklistEntry(entry.id) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (entry.checked) {
                                    Icons.Outlined.CheckBox
                                } else {
                                    Icons.Outlined.CheckBoxOutlineBlank
                                },
                                contentDescription = null,
                                tint = if (entry.checked) colors.emerald else colors.muted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = entry.text,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                color = if (entry.checked) colors.muted else colors.text,
                                textDecoration = if (entry.checked) TextDecoration.LineThrough else TextDecoration.None,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Metadata chips row
            if (dueMs != null || todo.isChecklist || todo.isPinnedToNotification) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (dueMs != null) {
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
                                text = formatCompactDateTime(dueMs),
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 10.sp,
                                color = if (isOverdue) colors.crimson else colors.text
                            )
                        }
                    }
                    if (todo.isChecklist) {
                        val doneCount = todo.items.count { it.checked }
                        Text(
                            text = "$doneCount/${todo.items.size} items",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.muted,
                            modifier = Modifier
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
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

            // Action Strip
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

// ==================== Habit Editor & Day Entry Dialogs ====================

@Composable
private fun HabitEditorDialog(
    initialTracker: RecurringTracker?,
    onDismiss: () -> Unit,
    onSave: (RecurringTracker) -> Unit,
    onToggleArchive: (RecurringTracker) -> Unit,
    onRequestDelete: (RecurringTracker) -> Unit
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    var name by remember(initialTracker?.id) { mutableStateOf(initialTracker?.name ?: "") }
    var habitMode by remember(initialTracker?.id) {
        mutableStateOf(initialTracker?.habitMode ?: HabitMode.BUILD)
    }
    var scheduleType by remember(initialTracker?.id) {
        mutableStateOf(initialTracker?.scheduleType ?: HabitScheduleType.DAILY)
    }
    var weeklyTargetCount by remember(initialTracker?.id) {
        mutableIntStateOf(initialTracker?.weeklyTargetCount ?: 5)
    }
    var unitLabel by remember(initialTracker?.id) { mutableStateOf(initialTracker?.unitLabel ?: "") }
    var defaultQtyText by remember(initialTracker?.id) {
        mutableStateOf(formatQty(initialTracker?.defaultQuantity ?: 1.0))
    }
    var rateText by remember(initialTracker?.id) {
        val r = initialTracker?.ratePerUnit ?: 0.0
        mutableStateOf(if (r > 0.0) formatQty(r) else "")
    }
    var currencySymbol by remember(initialTracker?.id) {
        mutableStateOf(initialTracker?.currencySymbol ?: "₹")
    }
    var accentHex by remember(initialTracker?.id) {
        mutableStateOf(initialTracker?.accentHex ?: "#3366CC")
    }
    var reminderHour by remember(initialTracker?.id) {
        mutableStateOf(initialTracker?.reminderHour)
    }
    var reminderMinute by remember(initialTracker?.id) {
        mutableStateOf(initialTracker?.reminderMinute)
    }
    var notes by remember(initialTracker?.id) { mutableStateOf(initialTracker?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (initialTracker == null) {
            focusRequester.requestFocus()
        }
    }

    fun openTimePicker() {
        val themeRes = if (colors.isDark) {
            android.R.style.Theme_DeviceDefault_Dialog_Alert
        } else {
            android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        }
        val initHour = reminderHour ?: 8
        val initMinute = reminderMinute ?: 0
        TimePickerDialog(
            context,
            themeRes,
            { _, h, m ->
                reminderHour = h
                reminderMinute = m
            },
            initHour,
            initMinute,
            DateFormat.is24HourFormat(context)
        ).show()
    }

    fun submit() {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            errorMsg = "Please enter a habit or tracker name."
            return
        }
        val parsedQty = defaultQtyText.trim().toDoubleOrNull() ?: 1.0
        if (parsedQty <= 0.0) {
            errorMsg = "Default quantity must be greater than 0."
            return
        }
        val parsedRate = if (rateText.trim().isEmpty()) {
            0.0
        } else {
            val r = rateText.trim().toDoubleOrNull()
            if (r == null || r < 0.0) {
                errorMsg = "Rate per unit must be 0 or greater."
                return
            }
            r
        }
        val now = System.currentTimeMillis()
        val saved = RecurringTracker(
            id = initialTracker?.id ?: "trk_${now}_${UUID.randomUUID().toString().take(4)}",
            name = cleanName,
            unitLabel = if (habitMode == HabitMode.HISAAB) unitLabel.trim() else unitLabel.trim(),
            defaultQuantity = parsedQty,
            ratePerUnit = if (habitMode == HabitMode.HISAAB) parsedRate else 0.0,
            currencySymbol = currencySymbol.ifBlank { "₹" },
            accentHex = accentHex,
            notes = notes.trim(),
            archived = initialTracker?.archived ?: false,
            entries = initialTracker?.entries ?: emptyMap(),
            createdAt = initialTracker?.createdAt ?: now,
            updatedAt = now,
            habitMode = habitMode,
            scheduleType = scheduleType,
            weeklyTargetCount = weeklyTargetCount.coerceIn(1, 7),
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            linkedReminderId = initialTracker?.linkedReminderId
        )
        onSave(saved)
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = if (initialTracker != null) "Edit Habit" else "New Habit",
        leadingIcon = Icons.Outlined.CalendarMonth,
        maxWidth = 450.dp,
        maxHeight = 660.dp,
        bodyPadding = 16.dp,
        footer = {
            if (initialTracker != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(colors.crimson.copy(alpha = 0.08f))
                        .border(LikkhoHairlineBorder, colors.crimson.copy(alpha = 0.6f), RectangleShape)
                        .clickable { onRequestDelete(initialTracker) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete habit",
                        tint = colors.crimson,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onToggleArchive(initialTracker) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (initialTracker.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                        contentDescription = if (initialTracker.archived) "Restore" else "Archive",
                        tint = colors.text,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
            }
            LikkhoDialogOutlineButton(text = "Cancel", onClick = onDismiss)
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save",
                leadingIcon = Icons.Outlined.Check,
                onClick = { submit() }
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

        if (initialTracker == null) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "QUICK TEMPLATES",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    color = colors.muted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HABIT_PRESETS.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .background(colors.surface)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable {
                                    name = preset.name
                                    habitMode = preset.mode
                                    scheduleType = preset.schedule
                                    weeklyTargetCount = preset.weeklyTarget
                                    unitLabel = preset.unit
                                    defaultQtyText = formatQty(preset.defaultQty)
                                    rateText = if (preset.rate > 0.0) formatQty(preset.rate) else ""
                                    accentHex = preset.hex
                                    errorMsg = null
                                }
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.name,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 11.sp,
                                color = colors.text
                            )
                        }
                    }
                }
            }
        }

        HabitLabeledField(
            label = "NAME",
            value = name,
            placeholder = "e.g. Morning Walk, No Sugar, Milk...",
            onValueChange = {
                name = it
                errorMsg = null
            },
            focusRequester = focusRequester
        )

        // Habit Mode Selector (Build / Quit / Hisaab)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "MODE",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HabitMode.entries.forEach { mode ->
                    val selected = habitMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .background(if (selected) colors.accent else colors.surface)
                            .border(
                                LikkhoHairlineBorder,
                                if (selected) colors.accentHover else colors.border,
                                RectangleShape
                            )
                            .clickable { habitMode = mode },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (mode) {
                                HabitMode.BUILD -> "Build"
                                HabitMode.QUIT -> "Quit"
                                HabitMode.HISAAB -> "Hisaab"
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else colors.text
                        )
                    }
                }
            }
        }

        // Schedule Selector
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "SCHEDULE",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HabitScheduleType.entries.forEach { sched ->
                    val selected = scheduleType == sched
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .background(if (selected) colors.accent else colors.surface)
                            .border(
                                LikkhoHairlineBorder,
                                if (selected) colors.accentHover else colors.border,
                                RectangleShape
                            )
                            .clickable { scheduleType = sched },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (sched) {
                                HabitScheduleType.DAILY -> "Daily"
                                HabitScheduleType.WEEKDAYS -> "Weekdays"
                                HabitScheduleType.WEEKLY_TARGET -> "Weekly Goal"
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else colors.text,
                            maxLines = 1
                        )
                    }
                }
            }

            if (scheduleType == HabitScheduleType.WEEKLY_TARGET) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Days per week",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        color = colors.text
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable {
                                    if (weeklyTargetCount > 1) weeklyTargetCount -= 1
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("-", fontFamily = LikkhoFontFamilies.Mono, color = colors.text)
                        }
                        Text(
                            text = "$weeklyTargetCount / 7",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.accent
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable {
                                    if (weeklyTargetCount < 7) weeklyTargetCount += 1
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", fontFamily = LikkhoFontFamilies.Mono, color = colors.text)
                        }
                    }
                }
            }
        }

        // Hisaab Quantity, Unit, Rate & Currency
        if (habitMode == HabitMode.HISAAB) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HabitLabeledField(
                    label = "DEFAULT QTY",
                    value = defaultQtyText,
                    placeholder = "1",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = {
                        defaultQtyText = it
                        errorMsg = null
                    },
                    modifier = Modifier.weight(1f)
                )
                HabitLabeledField(
                    label = "UNIT",
                    value = unitLabel,
                    placeholder = "L, kg, visit...",
                    onValueChange = { unitLabel = it },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                HabitLabeledField(
                    label = "RATE PER UNIT",
                    value = rateText,
                    placeholder = "0 (no bill)",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = {
                        rateText = it
                        errorMsg = null
                    },
                    modifier = Modifier.weight(1f)
                )

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "CURRENCY",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = colors.muted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        HABIT_CURRENCY_OPTIONS.forEach { sym ->
                            val selected = currencySymbol == sym
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(if (selected) colors.accent else colors.surface)
                                    .border(
                                        LikkhoHairlineBorder,
                                        if (selected) colors.accentHover else colors.border,
                                        RectangleShape
                                    )
                                    .clickable { currencySymbol = sym },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sym,
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selected) Color.White else colors.text
                                )
                            }
                        }
                    }
                }
            }
        }

        // Optional Daily Reminder Time synced to AlarmManager
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "DAILY ALARM REMINDER (OPTIONAL)",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .background(colors.surface)
                        .border(
                            LikkhoHairlineBorder,
                            if (reminderHour != null) colors.accent else colors.border,
                            RectangleShape
                        )
                        .clickable { openTimePicker() }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Alarm,
                        contentDescription = null,
                        tint = if (reminderHour != null) colors.accent else colors.muted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (reminderHour != null && reminderMinute != null) {
                            "Daily at ${formatHourMinute(reminderHour!!, reminderMinute!!)}"
                        } else {
                            "Set daily alarm time..."
                        },
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 11.sp,
                        color = if (reminderHour != null) colors.text else colors.muted
                    )
                }

                if (reminderHour != null) {
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable {
                                reminderHour = null
                                reminderMinute = null
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Clear",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = colors.crimson
                        )
                    }
                }
            }
        }

        // Accent Swatches
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "ACCENT COLOR",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HABIT_ACCENT_SWATCHES.forEach { hex ->
                    val swatchColor = parseHexColor(hex, colors.accent)
                    val selected = accentHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(swatchColor)
                            .border(
                                if (selected) 2.dp else LikkhoHairlineBorder,
                                if (selected) colors.text else colors.border,
                                RectangleShape
                            )
                            .clickable { accentHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        HabitLabeledField(
            label = "NOTES (OPTIONAL)",
            value = notes,
            placeholder = "Motivation, vendor info, target...",
            singleLine = false,
            onValueChange = { notes = it }
        )
    }
}

@Composable
private fun HabitDayEntryDialog(
    tracker: RecurringTracker,
    dateKey: String,
    initialEntry: TrackerDayEntry?,
    onDismiss: () -> Unit,
    onSave: (TrackerDayEntry?) -> Unit
) {
    val colors = LikkhoTheme.colors
    var selectedStatus by remember(dateKey) {
        mutableStateOf<TrackerEntryStatus?>(initialEntry?.status ?: TrackerEntryStatus.PRESENT)
    }
    var qtyText by remember(dateKey) {
        mutableStateOf(formatQty(initialEntry?.quantity ?: tracker.defaultQuantity))
    }
    var note by remember(dateKey) { mutableStateOf(initialEntry?.note ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = formatFriendlyDate(dateKey),
        subtitle = tracker.name,
        leadingIcon = Icons.Outlined.CalendarMonth,
        maxWidth = 400.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Clear Day",
                textColor = colors.crimson,
                borderColor = colors.crimson.copy(alpha = 0.6f),
                bgColor = colors.crimson.copy(alpha = 0.08f),
                onClick = { onSave(null) }
            )
            Spacer(modifier = Modifier.weight(1f))
            LikkhoDialogOutlineButton(text = "Cancel", onClick = onDismiss)
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save",
                leadingIcon = Icons.Outlined.Check,
                onClick = {
                    val status = selectedStatus
                    if (status == null) {
                        onSave(null)
                        return@LikkhoDialogPrimaryButton
                    }
                    val parsedQty = if (status == TrackerEntryStatus.PRESENT) {
                        val q = qtyText.trim().toDoubleOrNull()
                        if (q == null || q < 0.0) {
                            errorMsg = "Enter a valid quantity."
                            return@LikkhoDialogPrimaryButton
                        }
                        q
                    } else {
                        qtyText.trim().toDoubleOrNull()
                    }
                    onSave(
                        TrackerDayEntry(
                            dateKey = dateKey,
                            status = status,
                            quantity = parsedQty,
                            note = note.trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            )
        }
    ) {
        if (!errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg!!,
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                color = colors.crimson,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.crimson.copy(alpha = 0.08f))
                    .border(LikkhoHairlineBorder, colors.crimson, RectangleShape)
                    .padding(10.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "STATUS",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HabitStatusChoiceButton(
                    label = if (tracker.habitMode == HabitMode.QUIT) "Clean ✓" else "Present ✓",
                    selected = selectedStatus == TrackerEntryStatus.PRESENT,
                    activeColor = colors.emerald,
                    icon = Icons.Outlined.Check,
                    onClick = { selectedStatus = TrackerEntryStatus.PRESENT },
                    modifier = Modifier.weight(1f)
                )
                HabitStatusChoiceButton(
                    label = if (tracker.habitMode == HabitMode.QUIT) "Relapse ✗" else "Missed ✗",
                    selected = selectedStatus == TrackerEntryStatus.ABSENT,
                    activeColor = colors.crimson,
                    icon = Icons.Outlined.Close,
                    onClick = { selectedStatus = TrackerEntryStatus.ABSENT },
                    modifier = Modifier.weight(1f)
                )
                HabitStatusChoiceButton(
                    label = "Skipped",
                    selected = selectedStatus == TrackerEntryStatus.SKIPPED,
                    activeColor = colors.accent,
                    icon = Icons.Outlined.Remove,
                    onClick = { selectedStatus = TrackerEntryStatus.SKIPPED },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (tracker.habitMode == HabitMode.HISAAB || tracker.unitLabel.isNotBlank()) {
            val unitSuffix = tracker.unitLabel.trim().let { if (it.isEmpty()) "" else " ($it)" }
            HabitLabeledField(
                label = "QUANTITY$unitSuffix",
                value = qtyText,
                placeholder = formatQty(tracker.defaultQuantity),
                keyboardType = KeyboardType.Decimal,
                onValueChange = {
                    qtyText = it
                    errorMsg = null
                }
            )
        }

        HabitLabeledField(
            label = "DAY NOTE (OPTIONAL)",
            value = note,
            placeholder = "Context, mood, extra notes...",
            singleLine = false,
            onValueChange = { note = it }
        )
    }
}

// ==================== Shared Small UI Primitives ====================

@Composable
private fun FilterChipBox(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = Modifier
            .height(30.dp)
            .background(if (selected) colors.accent else colors.bg)
            .border(
                LikkhoHairlineBorder,
                if (selected) colors.accentHover else colors.border,
                RectangleShape
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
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

@Composable
private fun ModeBadge(mode: HabitMode) {
    val colors = LikkhoTheme.colors
    val badgeColor = when (mode) {
        HabitMode.BUILD -> colors.emerald
        HabitMode.QUIT -> colors.crimson
        HabitMode.HISAAB -> colors.accent
    }
    val text = when (mode) {
        HabitMode.BUILD -> "BUILD"
        HabitMode.QUIT -> "QUIT"
        HabitMode.HISAAB -> "HISAAB"
    }
    Text(
        text = text,
        fontFamily = LikkhoFontFamilies.Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        color = badgeColor,
        modifier = Modifier
            .background(badgeColor.copy(alpha = 0.1f))
            .border(LikkhoHairlineBorder, badgeColor.copy(alpha = 0.45f), RectangleShape)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    )
}

@Composable
private fun StreakBadge(analytics: HabitAnalytics) {
    val colors = LikkhoTheme.colors
    val streakColor = if (analytics.currentStreak > 0) colors.emerald else colors.muted
    Row(
        modifier = Modifier
            .background(streakColor.copy(alpha = 0.1f))
            .border(LikkhoHairlineBorder, streakColor.copy(alpha = 0.45f), RectangleShape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.LocalFireDepartment,
            contentDescription = null,
            tint = streakColor,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = if (analytics.isWeeklyGoal) {
                "${analytics.currentStreak}w (${analytics.weekCompleted} wk)"
            } else {
                "${analytics.currentStreak}d"
            },
            style = TextStyle(
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = streakColor,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun HabitStatusChoiceButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = modifier
            .height(36.dp)
            .background(if (selected) activeColor.copy(alpha = 0.14f) else colors.surface)
            .border(
                LikkhoHairlineBorder,
                if (selected) activeColor else colors.border,
                RectangleShape
            )
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) activeColor else colors.muted,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Sans,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 11.sp,
            color = if (selected) activeColor else colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HabitLabeledField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    focusRequester: FocusRequester? = null
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Sans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (singleLine) Modifier.height(42.dp) else Modifier.height(74.dp))
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(horizontal = 10.dp, vertical = if (singleLine) 0.dp else 9.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    color = colors.muted,
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val fieldModifier = if (focusRequester != null) {
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            } else {
                Modifier.fillMaxWidth()
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (keyboardType == KeyboardType.Text) {
                        KeyboardCapitalization.Sentences
                    } else {
                        KeyboardCapitalization.None
                    },
                    keyboardType = keyboardType,
                    imeAction = if (singleLine) ImeAction.Next else ImeAction.Default
                ),
                textStyle = TextStyle(
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 13.sp,
                    color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = fieldModifier
            )
        }
    }
}

// ==================== Analytics & Calendar Helpers (`minSdk = 24` safe) ====================

private fun isHabitScheduledOnCalendar(tracker: RecurringTracker, cal: Calendar): Boolean {
    return when (tracker.scheduleType) {
        HabitScheduleType.DAILY -> true
        HabitScheduleType.WEEKDAYS -> {
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            dow in Calendar.MONDAY..Calendar.FRIDAY
        }
        HabitScheduleType.WEEKLY_TARGET -> true
    }
}

private fun computeHabitAnalytics(
    tracker: RecurringTracker,
    todayBase: Calendar
): HabitAnalytics {
    val todayCal = (todayBase.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val todayKey = formatDateKey(
        todayCal.get(Calendar.YEAR),
        todayCal.get(Calendar.MONTH),
        todayCal.get(Calendar.DAY_OF_MONTH)
    )
    val scheduledToday = isHabitScheduledOnCalendar(tracker, todayCal)

    // Determine earliest activity day for realistic 30-day consistency %
    var earliestActivityMs = todayCal.timeInMillis
    if (tracker.createdAt > 0L) {
        val createdCal = Calendar.getInstance().apply {
            timeInMillis = tracker.createdAt
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (createdCal.timeInMillis < earliestActivityMs) {
            earliestActivityMs = createdCal.timeInMillis
        }
    }
    val earliestKey = tracker.entries.keys.minOrNull()
    if (!earliestKey.isNullOrBlank()) {
        parseDateKeyToCalendar(earliestKey)?.let { c ->
            if (c.timeInMillis < earliestActivityMs) {
                earliestActivityMs = c.timeInMillis
            }
        }
    }

    val window29Start = (todayCal.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -29)
    }
    val consistencyStartMs = maxOf(window29Start.timeInMillis, earliestActivityMs)

    var present30 = 0
    var scheduledDenom30 = 0
    var spanDays = 0
    val iter = Calendar.getInstance().apply { timeInMillis = consistencyStartMs }
    while (iter.timeInMillis <= todayCal.timeInMillis) {
        val key = formatDateKey(
            iter.get(Calendar.YEAR),
            iter.get(Calendar.MONTH),
            iter.get(Calendar.DAY_OF_MONTH)
        )
        val status = tracker.entries[key]?.status
        if (status == TrackerEntryStatus.PRESENT) {
            present30++
        }
        if (isHabitScheduledOnCalendar(tracker, iter) && status != TrackerEntryStatus.SKIPPED) {
            scheduledDenom30++
        }
        spanDays++
        iter.add(Calendar.DAY_OF_YEAR, 1)
    }

    val consistency30d = if (tracker.scheduleType == HabitScheduleType.WEEKLY_TARGET) {
        val expected = maxOf(1.0, (tracker.weeklyTargetCount.toDouble() * spanDays.coerceAtLeast(1)) / 7.0)
        ((present30.toDouble() / expected) * 100.0).roundToInt().coerceIn(0, 100)
    } else {
        when {
            scheduledDenom30 > 0 -> ((present30 * 100.0) / scheduledDenom30).roundToInt().coerceIn(0, 100)
            present30 > 0 -> 100
            else -> 0
        }
    }

    if (tracker.scheduleType == HabitScheduleType.WEEKLY_TARGET) {
        // Weekly goal calculation (Monday..Sunday)
        val weekStart = (todayCal.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                add(Calendar.DAY_OF_YEAR, -1)
            }
        }
        val target = tracker.weeklyTargetCount.coerceIn(1, 7)

        fun countWeekPresent(monCal: Calendar): Int {
            var count = 0
            val c = monCal.clone() as Calendar
            for (i in 0..6) {
                val k = formatDateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                if (tracker.entries[k]?.status == TrackerEntryStatus.PRESENT) count++
                c.add(Calendar.DAY_OF_YEAR, 1)
            }
            return count
        }

        val thisWeekDone = countWeekPresent(weekStart)
        var currentStreak = 0
        val checkWeek = weekStart.clone() as Calendar
        if (thisWeekDone >= target) {
            currentStreak++
        }
        checkWeek.add(Calendar.DAY_OF_YEAR, -7)
        var guard = 0
        while (guard++ < 104) {
            if (countWeekPresent(checkWeek) >= target) {
                currentStreak++
                checkWeek.add(Calendar.DAY_OF_YEAR, -7)
            } else {
                break
            }
        }

        // Best weekly streak across history
        var bestWeekly = currentStreak
        var runWeekly = 0
        val oldestWeek = (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -(52 * 7)) }
        while (oldestWeek.timeInMillis <= weekStart.timeInMillis) {
            if (countWeekPresent(oldestWeek) >= target) {
                runWeekly++
                if (runWeekly > bestWeekly) bestWeekly = runWeekly
            } else {
                runWeekly = 0
            }
            oldestWeek.add(Calendar.DAY_OF_YEAR, 7)
        }

        return HabitAnalytics(
            currentStreak = currentStreak,
            bestStreak = bestWeekly,
            consistency30d = consistency30d,
            weekCompleted = thisWeekDone,
            isWeeklyGoal = true,
            scheduledToday = scheduledToday
        )
    }

    // Daily / Weekdays current streak (walk backward from today)
    var currentStreak = 0
    val backCal = todayCal.clone() as Calendar
    val todayStatus = tracker.entries[todayKey]?.status
    var canContinue = true
    if (todayStatus == TrackerEntryStatus.PRESENT) {
        currentStreak = 1
    } else if (todayStatus == TrackerEntryStatus.ABSENT) {
        currentStreak = 0
        canContinue = false
    }
    if (canContinue) {
        backCal.add(Calendar.DAY_OF_YEAR, -1)
        var guard = 0
        while (guard++ < 400) {
            val k = formatDateKey(
                backCal.get(Calendar.YEAR),
                backCal.get(Calendar.MONTH),
                backCal.get(Calendar.DAY_OF_MONTH)
            )
            val st = tracker.entries[k]?.status
            val scheduled = isHabitScheduledOnCalendar(tracker, backCal)
            when (st) {
                TrackerEntryStatus.PRESENT -> currentStreak++
                TrackerEntryStatus.SKIPPED -> { /* neutral */ }
                TrackerEntryStatus.ABSENT -> break
                null -> if (scheduled) break
            }
            backCal.add(Calendar.DAY_OF_YEAR, -1)
        }
    }

    // Best streak across recorded history (up to 400 days)
    var bestStreak = currentStreak
    var running = 0
    val scanStart = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -400) }
    val histStartMs = maxOf(scanStart.timeInMillis, earliestActivityMs)
    val fwdCal = Calendar.getInstance().apply { timeInMillis = histStartMs }
    while (fwdCal.timeInMillis <= todayCal.timeInMillis) {
        val k = formatDateKey(
            fwdCal.get(Calendar.YEAR),
            fwdCal.get(Calendar.MONTH),
            fwdCal.get(Calendar.DAY_OF_MONTH)
        )
        val st = tracker.entries[k]?.status
        val scheduled = isHabitScheduledOnCalendar(tracker, fwdCal)
        when (st) {
            TrackerEntryStatus.PRESENT -> {
                running++
                if (running > bestStreak) bestStreak = running
            }
            TrackerEntryStatus.SKIPPED -> { /* preserve */ }
            TrackerEntryStatus.ABSENT -> running = 0
            null -> if (scheduled && fwdCal.timeInMillis < todayCal.timeInMillis) {
                running = 0
            }
        }
        fwdCal.add(Calendar.DAY_OF_YEAR, 1)
    }

    return HabitAnalytics(
        currentStreak = currentStreak,
        bestStreak = bestStreak,
        consistency30d = consistency30d,
        weekCompleted = 0,
        isWeeklyGoal = false,
        scheduledToday = scheduledToday
    )
}

private fun parseDateKeyToCalendar(dateKey: String): Calendar? {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return null
        Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    } catch (_: Exception) {
        null
    }
}

private fun computeDailyTriggerMs(hourOfDay: Int, minute: Int, nowMs: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (cal.timeInMillis <= nowMs + 10_000L) {
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
}

private fun todoMatchesQuery(todo: TodoItem, q: String): Boolean {
    if (todo.title.lowercase(Locale.getDefault()).contains(q)) return true
    if (todo.content.lowercase(Locale.getDefault()).contains(q)) return true
    if (todo.items.any { it.text.lowercase(Locale.getDefault()).contains(q) }) return true
    return false
}

private fun computeMonthlySummary(
    tracker: RecurringTracker,
    monthPrefix: String
): HabitMonthlySummary {
    var present = 0
    var absent = 0
    var skipped = 0
    var qtySum = 0.0

    tracker.entries.values.forEach { entry ->
        if (!entry.dateKey.startsWith(monthPrefix)) return@forEach
        when (entry.status) {
            TrackerEntryStatus.PRESENT -> {
                present++
                qtySum += entry.quantity ?: tracker.defaultQuantity
            }
            TrackerEntryStatus.ABSENT -> absent++
            TrackerEntryStatus.SKIPPED -> skipped++
        }
    }
    return HabitMonthlySummary(
        presentDays = present,
        absentDays = absent,
        skippedDays = skipped,
        totalQuantity = qtySum,
        totalAmount = qtySum * tracker.ratePerUnit
    )
}

private fun formatMonthPrefix(year: Int, monthZeroBased: Int): String =
    String.format(Locale.US, "%04d-%02d-", year, monthZeroBased + 1)

private fun formatDateKey(year: Int, monthZeroBased: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)

private fun formatFriendlyDate(dateKey: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dateKey) ?: return dateKey
        SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).format(parsed)
    } catch (_: Exception) {
        dateKey
    }
}

private fun formatHourMinute(hour: Int, minute: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return SimpleDateFormat("hh:mm a", Locale.US).format(cal.time)
}

private fun formatCompactDateTime(ms: Long): String {
    val now = System.currentTimeMillis()
    val a = Calendar.getInstance().apply { timeInMillis = ms }
    val b = Calendar.getInstance().apply { timeInMillis = now }
    val isToday = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    val timeStr = SimpleDateFormat("hh:mm a", Locale.US).format(Date(ms))
    return if (isToday) {
        "Today · $timeStr"
    } else {
        SimpleDateFormat("dd MMM · hh:mm a", Locale.US).format(Date(ms))
    }
}

private fun formatQty(value: Double): String {
    val df = DecimalFormat("#.##")
    return df.format(value)
}

private fun formatAmount(currency: String, value: Double): String {
    val df = DecimalFormat("#,##0.##")
    return "$currency${df.format(value)}"
}

private fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        val parsed = android.graphics.Color.parseColor(hex.trim())
        Color(parsed)
    } catch (_: Exception) {
        fallback
    }
}
