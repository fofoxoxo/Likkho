package com.likkho.diary.nativeapp.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.likkho.diary.nativeapp.NativeMainActivity
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.TodoChecklistEntry
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.VaultMode
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Dedicated notification, due-alarm, Home Widget, Shortcut, and Quick Settings Tile manager
 * strictly for [TodoItem]s (Main Space).
 *
 * Per Likkho v4.0 privacy & notification policy:
 * - Notifications are exclusively allowed for To-Dos and scheduled Reminders/Alarms.
 * - Quick Notes NEVER trigger, pin, or display OS notifications or Home Widget previews.
 */
object TodoNotificationScheduler {

    private const val PREFS_NAME = "likkho_saf_prefs"
    private const val WIDGET_KEY_TITLE = "widget_todo_title"
    private const val WIDGET_KEY_BODY = "widget_todo_body"

    const val CHANNEL_PINNED_ID = "likkho_todos_channel"
    const val CHANNEL_DUE_ID = "likkho_todos_due_channel"

    const val ACTION_TODO = "com.likkho.diary.ACTION_TODO"
    const val ACTION_TODO_DUE_ALARM = "com.likkho.diary.ACTION_TODO_DUE_ALARM"
    const val ACTION_TODO_DONE = "com.likkho.diary.ACTION_TODO_DONE"
    const val ACTION_TODO_DISMISS = "com.likkho.diary.ACTION_TODO_DISMISS"

    const val EXTRA_TODO_ID = "todoId"
    const val EXTRA_NOTIF_ID = "notifId"
    const val EXTRA_TITLE = "title"
    const val EXTRA_BODY = "body"

    private const val RECEIVER_CLASS = "com.likkho.diary.TodoReceiver"
    private const val WIDGET_CLASS = "com.likkho.diary.LikkhoWidgetProvider"
    private const val TODO_TILE_CLASS = "com.likkho.diary.LikkhoTodoTileService"

    private val backgroundExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun notifIdForPinnedTodo(todoId: String): Int =
        92_000 + (abs(todoId.hashCode().toLong()) % 10_000L).toInt()

    fun requestCodeForDueTodo(todoId: String): Int =
        2_100_000 + (abs(todoId.hashCode().toLong()) % 300_000L).toInt()

    fun syncWidgetAndTile(context: Context, todos: List<TodoItem>) {
        val appCtx = context.applicationContext
        val active = todos.filter { !it.isCompleted }
        val chosen = active.firstOrNull { it.isPinnedToNotification }
            ?: active.firstOrNull { it.pinned }
            ?: active.firstOrNull()

        val title: String
        val summary: String
        if (chosen == null) {
            title = ""
            summary = ""
        } else {
            title = chosen.title.ifBlank { "To-Do" }.trim()
            summary = when {
                chosen.isChecklist && chosen.items.isNotEmpty() -> {
                    val pending = chosen.items.filter { !it.checked }.map { "☐ ${it.text}" }
                    val done = chosen.items.filter { it.checked }.map { "☑ ${it.text}" }
                    (pending + done).joinToString(" · ")
                }
                chosen.content.isNotBlank() -> chosen.content.replace(Regex("\\s+"), " ").trim()
                chosen.items.isNotEmpty() -> chosen.items.joinToString(" · ") { it.text }
                else -> "Active to-do"
            }.take(220)
        }

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(WIDGET_KEY_TITLE, title)
            .putString(WIDGET_KEY_BODY, summary)
            .apply()

        runCatching {
            val widgetClass = Class.forName(WIDGET_CLASS)
            val method = widgetClass.getMethod("updateAllWidgets", Context::class.java)
            method.invoke(null, appCtx)
        }.onFailure {
            runCatching {
                val component = ComponentName(appCtx, WIDGET_CLASS)
                val manager = AppWidgetManager.getInstance(appCtx)
                val ids = manager?.getAppWidgetIds(component)
                if (ids != null && ids.isNotEmpty()) {
                    val updateIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                        setComponent(component)
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    appCtx.sendBroadcast(updateIntent)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                val tileComp = ComponentName(appCtx, TODO_TILE_CLASS)
                TileService.requestListeningState(appCtx, tileComp)
            }
        }
    }

    fun syncPinnedNotification(
        context: Context,
        todo: TodoItem?,
        cancelTodoId: String? = null
    ) {
        val appCtx = context.applicationContext
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (todo == null || todo.isCompleted || !todo.isPinnedToNotification) {
            val idToCancel = todo?.id ?: cancelTodoId
            if (!idToCancel.isNullOrBlank()) {
                runCatching { nm.cancel(notifIdForPinnedTodo(idToCancel)) }
            }
            return
        }

        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_PINNED_ID,
                "Likkho To-Dos",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }

        val notifId = notifIdForPinnedTodo(todo.id)
        val openIntent = Intent(appCtx, NativeMainActivity::class.java).apply {
            action = ACTION_TODO
            putExtra("action", "todo")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openPi = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val receiverComponent = ComponentName(appCtx, RECEIVER_CLASS)
        val doneIntent = Intent(ACTION_TODO_DONE).apply {
            component = receiverComponent
            putExtra(EXTRA_TODO_ID, todo.id)
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        val donePi = PendingIntent.getBroadcast(
            appCtx,
            notifId + 100_000,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(ACTION_TODO_DISMISS).apply {
            component = receiverComponent
            putExtra(EXTRA_TODO_ID, todo.id)
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        val dismissPi = PendingIntent.getBroadcast(
            appCtx,
            notifId + 200_000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val itemsToSync = if (todo.items.isNotEmpty()) {
            todo.items
        } else {
            todo.content
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line ->
                    TodoChecklistEntry(id = "line_$idx", text = line, checked = false)
                }
        }

        val safeTitle = todo.title.ifBlank { "To-Do" }
        val inbox = NotificationCompat.InboxStyle().setBigContentTitle(safeTitle)

        val summary = StringBuilder()
        var doneCount = 0
        itemsToSync.forEach { item ->
            if (item.checked) doneCount++
            val line = if (todo.isChecklist) {
                "${if (item.checked) "☑" else "☐"} ${item.text}"
            } else {
                item.text
            }
            inbox.addLine(line)
            if (summary.isNotEmpty()) summary.append(" · ")
            summary.append(line)
        }
        if (todo.isChecklist && itemsToSync.isNotEmpty()) {
            inbox.setSummaryText("$doneCount/${itemsToSync.size} completed")
        } else {
            inbox.setSummaryText("Likkho To-Do")
        }

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_PINNED_ID)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle(safeTitle)
            .setContentText(if (summary.isNotEmpty()) summary.toString() else "To-Do")
            .setStyle(inbox)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(android.R.drawable.checkbox_on_background, "Done", donePi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Dismiss", dismissPi)

        runCatching { nm.notify(notifId, builder.build()) }
    }

    @SuppressLint("MissingPermission")
    fun syncDueAlarm(context: Context, todo: TodoItem) {
        val appCtx = context.applicationContext
        val targetMs = todo.reminderAtMs ?: todo.dueAtMs
        if (todo.isCompleted || targetMs == null || targetMs <= System.currentTimeMillis() - 60_000L) {
            cancelDueAlarm(appCtx, todo.id)
            return
        }

        val effectiveTrigger = maxOf(targetMs, System.currentTimeMillis() + 1500L)
        val reqCode = requestCodeForDueTodo(todo.id)
        val body = when {
            todo.isChecklist && todo.items.isNotEmpty() -> {
                val pending = todo.items.count { !it.checked }
                "$pending remaining item${if (pending == 1) "" else "s"}"
            }
            todo.content.isNotBlank() -> todo.content.replace(Regex("\\s+"), " ").trim().take(160)
            else -> "To-Do is due"
        }

        runCatching {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent().apply {
                component = ComponentName(appCtx, RECEIVER_CLASS)
                action = ACTION_TODO_DUE_ALARM
                putExtra(EXTRA_TODO_ID, todo.id)
                putExtra(EXTRA_NOTIF_ID, reqCode)
                putExtra(EXTRA_TITLE, todo.title.ifBlank { "To-Do Due" })
                putExtra(EXTRA_BODY, body)
            }
            val pi = PendingIntent.getBroadcast(
                appCtx,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, pi)
                }
            } else {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, pi)
                } catch (_: SecurityException) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, effectiveTrigger, pi)
                }
            }
        }
    }

    fun cancelDueAlarm(context: Context, todoId: String) {
        if (todoId.isBlank()) return
        val appCtx = context.applicationContext
        val reqCode = requestCodeForDueTodo(todoId)
        runCatching {
            val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent().apply {
                component = ComponentName(appCtx, RECEIVER_CLASS)
                action = ACTION_TODO_DUE_ALARM
            }
            val pi = PendingIntent.getBroadcast(
                appCtx,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
        }
        runCatching {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(reqCode)
        }
    }

    fun cancelAllForTodo(context: Context, todoId: String) {
        if (todoId.isBlank()) return
        val appCtx = context.applicationContext
        runCatching {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(notifIdForPinnedTodo(todoId))
        }
        cancelDueAlarm(appCtx, todoId)
    }

    fun resyncAll(context: Context, todos: List<TodoItem>) {
        val appCtx = context.applicationContext
        syncWidgetAndTile(appCtx, todos)
        todos.forEach { todo ->
            if (todo.isCompleted) {
                cancelAllForTodo(appCtx, todo.id)
            } else {
                if (todo.isPinnedToNotification) {
                    syncPinnedNotification(appCtx, todo)
                } else {
                    syncPinnedNotification(appCtx, null, cancelTodoId = todo.id)
                }
                syncDueAlarm(appCtx, todo)
            }
        }
    }

    fun cancelAllActiveNotifications(context: Context, todos: List<TodoItem>) {
        val appCtx = context.applicationContext
        todos.forEach { cancelAllForTodo(appCtx, it.id) }
        syncWidgetAndTile(appCtx, emptyList())
    }

    fun requestPinTodoHomeShortcut(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val sm = context.getSystemService(ShortcutManager::class.java) ?: return false
            if (!sm.isRequestPinShortcutSupported) return false
            val launchIntent = Intent(context, NativeMainActivity::class.java).apply {
                action = ACTION_TODO
                putExtra("action", "todo")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pinInfo = ShortcutInfo.Builder(context, "shortcut_new_todo")
                .setShortLabel("New To-Do")
                .setLongLabel("Create Likkho To-Do")
                .setIcon(Icon.createWithResource(context, android.R.drawable.ic_input_add))
                .setIntent(launchIntent)
                .build()
            sm.requestPinShortcut(pinInfo, null)
            true
        }.getOrDefault(false)
    }

    @JvmStatic
    fun handleBroadcastAsync(
        context: Context,
        intent: Intent?,
        pendingResult: BroadcastReceiver.PendingResult?
    ) {
        val appCtx = context.applicationContext
        val runResult = runCatching {
            backgroundExecutor.execute {
                try {
                    handleBroadcastInternal(appCtx, intent)
                } finally {
                    pendingResult?.finish()
                }
            }
        }
        if (runResult.isFailure) {
            pendingResult?.finish()
        }
    }

    private fun handleBroadcastInternal(context: Context, intent: Intent?) {
        if (intent == null) return
        val action = intent.action

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val repo = NativeVaultRepository(context)
            val todos = repo.loadTodos(VaultMode.PRIMARY)
            resyncAll(context, todos)
            return
        }

        val todoId = intent.getStringExtra(EXTRA_TODO_ID).orEmpty()
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, notifIdForPinnedTodo(todoId))
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        when (action) {
            ACTION_TODO_DISMISS -> {
                nm?.cancel(notifId)
                return
            }

            ACTION_TODO_DONE -> {
                nm?.cancel(notifId)
                if (todoId.isNotBlank()) {
                    cancelAllForTodo(context, todoId)
                    if (NativeMainActivity.currentInstance != null) {
                        NativeMainActivity.currentInstance?.onTodoMarkedDone(todoId)
                    } else {
                        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        val existing = prefs.getStringSet("pending_done_todo_ids", null)
                        val nextSet = existing?.let { HashSet(it) } ?: HashSet()
                        nextSet.add(todoId)
                        prefs.edit().putStringSet("pending_done_todo_ids", nextSet).apply()
                    }
                }
                return
            }

            ACTION_TODO_DUE_ALARM -> {
                val repo = NativeVaultRepository(context)
                val target = repo.loadTodos(VaultMode.PRIMARY).firstOrNull { it.id == todoId }
                if (target != null && target.isCompleted) {
                    return
                }
                val title = target?.title?.takeIf { it.isNotBlank() }
                    ?: intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
                    ?: "Likkho To-Do"
                val body = intent.getStringExtra(EXTRA_BODY)?.takeIf { it.isNotBlank() }
                    ?: "You have a scheduled to-do."
                postDueNotification(context, notifId, todoId, title, body)
            }
        }
    }

    private fun postDueNotification(
        context: Context,
        notifId: Int,
        todoId: String,
        title: String,
        body: String
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val ch = NotificationChannel(
                CHANNEL_DUE_ID,
                "Likkho To-Do Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                setSound(soundUri, audioAttrs)
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(context, NativeMainActivity::class.java).apply {
            action = ACTION_TODO
            putExtra("action", "todo")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_DUE_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setSound(soundUri)
            .setAutoCancel(true)
            .setContentIntent(contentPi)

        if (todoId.isNotBlank()) {
            val receiverComp = ComponentName(context, RECEIVER_CLASS)
            val doneIntent = Intent(ACTION_TODO_DONE).apply {
                component = receiverComp
                putExtra(EXTRA_TODO_ID, todoId)
                putExtra(EXTRA_NOTIF_ID, notifId)
            }
            val donePi = PendingIntent.getBroadcast(
                context,
                notifId + 400_000,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(android.R.drawable.checkbox_on_background, "Mark Done", donePi)
        }

        runCatching { nm.notify(notifId, builder.build()) }
    }
}
