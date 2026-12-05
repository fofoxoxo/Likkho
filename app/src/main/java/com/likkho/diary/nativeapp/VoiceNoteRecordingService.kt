package com.likkho.diary.nativeapp

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.VaultMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

enum class VoiceRecordingStatus {
    IDLE,
    RECORDING,
    PAUSED,
    SAVING
}

data class VoiceRecordingState(
    val status: VoiceRecordingStatus = VoiceRecordingStatus.IDLE,
    val elapsedMs: Long = 0L,
    val amplitude: Float = 0f,
    val activeFileId: String? = null,
    val startedAtMs: Long = 0L,
    val titleDraft: String = "",
    val noteDraft: String = "",
    val errorMessage: String? = null,
    val lastSavedAtMs: Long = 0L,
    val lastSavedNoteId: String? = null
) {
    val isActive: Boolean
        get() = status == VoiceRecordingStatus.RECORDING || status == VoiceRecordingStatus.PAUSED
}

/**
 * Background Foreground Service for continuous Voice Quick Note recording.
 *
 * - Runs continuously in the background (with a persistent low-importance notification
 *   featuring Stop & Save, Pause/Resume, and Discard actions) until manually stopped.
 * - Writes plain, unencrypted `.m4a` (MPEG-4 AAC) files directly into `quickVoiceNotesDir`.
 * - Stops & persists immediately as a `QuickNote` whether stopped from inside the app,
 *   the external floating overlay, or the notification action button.
 */
class VoiceNoteRecordingService : Service() {

    private lateinit var repository: NativeVaultRepository
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var mediaRecorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var currentFileId: String? = null
    private var startedAtMs: Long = 0L
    private var segmentStartRealtimeMs: Long = 0L
    private var accumulatedRecordedMs: Long = 0L
    private var tickerCount: Int = 0
    private var smoothedAmp: Float = 0f

    private val tickerRunnable = object : Runnable {
        override fun run() {
            val st = _state.value
            if (!st.isActive) return

            val currentElapsed = if (st.status == VoiceRecordingStatus.RECORDING) {
                accumulatedRecordedMs + (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
            } else {
                accumulatedRecordedMs
            }

            val rawAmp = if (st.status == VoiceRecordingStatus.RECORDING) {
                runCatching { (mediaRecorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0f)
            } else {
                0f
            }.coerceIn(0f, 1f)
            smoothedAmp = if (st.status == VoiceRecordingStatus.RECORDING) {
                (smoothedAmp * 0.55f + rawAmp * 0.45f).coerceIn(0f, 1f)
            } else {
                0f
            }

            _state.value = _state.value.copy(
                elapsedMs = currentElapsed,
                amplitude = smoothedAmp
            )

            tickerCount++
            if (tickerCount % 6 == 0) {
                refreshNotification(currentElapsed, st.status == VoiceRecordingStatus.PAUSED)
            }

            mainHandler.postDelayed(this, 150L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = NativeVaultRepository(applicationContext)
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStartRecording()
            ACTION_TOGGLE_PAUSE -> handleTogglePause()
            ACTION_STOP_AND_SAVE -> {
                val titleExtra = intent.getStringExtra(EXTRA_TITLE_DRAFT)
                val noteExtra = intent.getStringExtra(EXTRA_NOTE_DRAFT)
                handleStopAndSave(titleExtra, noteExtra)
            }
            ACTION_DISCARD -> handleDiscard()
            else -> {
                if (!_state.value.isActive && _state.value.status != VoiceRecordingStatus.SAVING) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep continuous background recording alive even if the user closes the overlay or app task.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(tickerRunnable)
        releaseRecorderSafely()
        ioExecutor.shutdown()
        super.onDestroy()
    }

    private fun handleStartRecording() {
        val current = _state.value
        if (current.isActive || current.status == VoiceRecordingStatus.SAVING) {
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _state.value = VoiceRecordingState(
                status = VoiceRecordingStatus.IDLE,
                errorMessage = "Microphone permission is required."
            )
            stopSelf()
            return
        }

        // Promote to foreground immediately so Android 12+/14+ foreground deadlines never fail.
        promoteToForeground(buildNotification(elapsedMs = 0L, isPaused = false))

        val now = System.currentTimeMillis()
        val fileId = "qn_voice_${now}_${UUID.randomUUID().toString().take(6)}"
        val targetFile = repository.createQuickVoiceAudioFile(fileId, "m4a")

        try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(targetFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            currentFile = targetFile
            currentFileId = fileId
            startedAtMs = now
            accumulatedRecordedMs = 0L
            segmentStartRealtimeMs = SystemClock.elapsedRealtime()
            tickerCount = 0
            smoothedAmp = 0f

            _state.value = VoiceRecordingState(
                status = VoiceRecordingStatus.RECORDING,
                elapsedMs = 0L,
                amplitude = 0f,
                activeFileId = fileId,
                startedAtMs = now,
                titleDraft = "",
                noteDraft = "",
                errorMessage = null,
                lastSavedAtMs = current.lastSavedAtMs,
                lastSavedNoteId = current.lastSavedNoteId
            )

            mainHandler.removeCallbacks(tickerRunnable)
            mainHandler.post(tickerRunnable)
        } catch (err: Exception) {
            releaseRecorderSafely()
            runCatching { targetFile.delete() }
            currentFile = null
            currentFileId = null
            _state.value = VoiceRecordingState(
                status = VoiceRecordingStatus.IDLE,
                errorMessage = err.message ?: "Unable to access microphone."
            )
            stopForegroundCompat()
            stopSelf()
        }
    }

    private fun handleTogglePause() {
        val current = _state.value
        val recorder = mediaRecorder ?: return
        if (current.status == VoiceRecordingStatus.RECORDING) {
            runCatching {
                accumulatedRecordedMs += (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
                recorder.pause()
                _state.value = current.copy(
                    status = VoiceRecordingStatus.PAUSED,
                    elapsedMs = accumulatedRecordedMs,
                    amplitude = 0f
                )
                refreshNotification(accumulatedRecordedMs, isPaused = true)
            }
        } else if (current.status == VoiceRecordingStatus.PAUSED) {
            runCatching {
                segmentStartRealtimeMs = SystemClock.elapsedRealtime()
                recorder.resume()
                _state.value = current.copy(
                    status = VoiceRecordingStatus.RECORDING,
                    elapsedMs = accumulatedRecordedMs
                )
                refreshNotification(accumulatedRecordedMs, isPaused = false)
            }
        }
    }

    private fun handleStopAndSave(titleOverride: String?, noteOverride: String?) {
        val snapshot = _state.value
        if (!snapshot.isActive && mediaRecorder == null) {
            stopForegroundCompat()
            stopSelf()
            return
        }

        mainHandler.removeCallbacks(tickerRunnable)
        val capturedElapsedMs = if (snapshot.status == VoiceRecordingStatus.RECORDING) {
            accumulatedRecordedMs + (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
        } else {
            accumulatedRecordedMs
        }

        val finalTitle = (titleOverride ?: snapshot.titleDraft).trim()
        val finalNoteText = (noteOverride ?: snapshot.noteDraft).trim()
        val fileRef = currentFile
        val fileIdRef = currentFileId
        val startMs = startedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()

        _state.value = snapshot.copy(
            status = VoiceRecordingStatus.SAVING,
            elapsedMs = capturedElapsedMs,
            amplitude = 0f
        )

        stopRecorderForFinalize()

        ioExecutor.execute {
            val now = System.currentTimeMillis()
            var savedNote: QuickNote? = null
            if (fileRef != null && fileIdRef != null && fileRef.exists() && fileRef.length() > 0L) {
                val realDurationMs = extractDurationMs(fileRef).takeIf { it > 0L }
                    ?: capturedElapsedMs.coerceAtLeast(1000L)
                val sizeBytes = fileRef.length()
                val note = QuickNote(
                    id = "qn_voice_${now}_${UUID.randomUUID().toString().take(4)}",
                    title = finalTitle,
                    items = emptyList(),
                    createdAt = startMs,
                    updatedAt = now,
                    isDone = false,
                    content = finalNoteText,
                    isChecklist = false,
                    isPinnedToNotification = false,
                    audioFileId = fileIdRef,
                    audioFormat = "m4a",
                    audioDurationMs = realDurationMs,
                    audioSizeBytes = sizeBytes
                )
                val existing = repository.loadQuickNotes(VaultMode.PRIMARY)
                val updated = listOf(note) + existing.filterNot { it.id == note.id }
                repository.saveQuickNotes(VaultMode.PRIMARY, updated)
                NativeMainActivity.currentInstance?.notifyExternalQuickNoteSaved(
                    VaultMode.PRIMARY,
                    updated
                )
                savedNote = note
            } else {
                runCatching { fileRef?.delete() }
            }

            mainHandler.post {
                currentFile = null
                currentFileId = null
                accumulatedRecordedMs = 0L
                startedAtMs = 0L

                if (savedNote != null) {
                    _state.value = VoiceRecordingState(
                        status = VoiceRecordingStatus.IDLE,
                        lastSavedAtMs = now,
                        lastSavedNoteId = savedNote.id
                    )
                    Toast.makeText(
                        applicationContext,
                        "Voice Note saved",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    _state.value = VoiceRecordingState(
                        status = VoiceRecordingStatus.IDLE,
                        errorMessage = "Recording was too short or empty."
                    )
                    Toast.makeText(
                        applicationContext,
                        "Voice Note empty — not saved",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    private fun handleDiscard() {
        mainHandler.removeCallbacks(tickerRunnable)
        stopRecorderForFinalize()
        val fileRef = currentFile
        currentFile = null
        currentFileId = null
        accumulatedRecordedMs = 0L
        startedAtMs = 0L
        ioExecutor.execute {
            runCatching { fileRef?.delete() }
        }
        _state.value = VoiceRecordingState(status = VoiceRecordingStatus.IDLE)
        Toast.makeText(applicationContext, "Recording discarded", Toast.LENGTH_SHORT).show()
        stopForegroundCompat()
        stopSelf()
    }

    private fun stopRecorderForFinalize() {
        val rec = mediaRecorder ?: return
        mediaRecorder = null
        runCatching { rec.stop() }
        runCatching { rec.reset() }
        runCatching { rec.release() }
    }

    private fun releaseRecorderSafely() {
        val rec = mediaRecorder ?: return
        mediaRecorder = null
        runCatching { rec.reset() }
        runCatching { rec.release() }
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Voice Note Recording",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Ongoing indicator while recording a Voice Quick Note in background"
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun refreshNotification(elapsedMs: Long, isPaused: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(elapsedMs, isPaused))
    }

    private fun buildNotification(elapsedMs: Long, isPaused: Boolean): Notification {
        val openOverlayIntent = Intent(this, VoiceNoteOverlayActivity::class.java).apply {
            action = ACTION_OPEN_OVERLAY
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        }
        val contentPi = PendingIntent.getActivity(
            this,
            601,
            openOverlayIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, VoiceNoteRecordingService::class.java).apply {
            action = ACTION_STOP_AND_SAVE
        }
        val stopPi = PendingIntent.getService(
            this,
            602,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, VoiceNoteRecordingService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
        }
        val pausePi = PendingIntent.getService(
            this,
            603,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val discardIntent = Intent(this, VoiceNoteRecordingService::class.java).apply {
            action = ACTION_DISCARD
        }
        val discardPi = PendingIntent.getService(
            this,
            604,
            discardIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedTime = formatVoiceDuration(elapsedMs)
        val title = if (isPaused) "Voice Note Paused · $formattedTime" else "Recording Voice Note · $formattedTime"
        val subtitle = "Recording continues in background until you tap Stop & Save"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPi)
            .addAction(
                android.R.drawable.ic_media_pause,
                if (isPaused) "Resume" else "Pause",
                pausePi
            )
            .addAction(
                android.R.drawable.ic_menu_save,
                "Stop & Save",
                stopPi
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Discard",
                discardPi
            )
            .build()
    }

    companion object {
        const val ACTION_START = "com.likkho.diary.voice.ACTION_START"
        const val ACTION_TOGGLE_PAUSE = "com.likkho.diary.voice.ACTION_TOGGLE_PAUSE"
        const val ACTION_STOP_AND_SAVE = "com.likkho.diary.voice.ACTION_STOP_AND_SAVE"
        const val ACTION_DISCARD = "com.likkho.diary.voice.ACTION_DISCARD"
        const val ACTION_OPEN_OVERLAY = "com.likkho.diary.ACTION_VOICE_NOTE"
        const val EXTRA_TITLE_DRAFT = "extra_title_draft"
        const val EXTRA_NOTE_DRAFT = "extra_note_draft"

        private const val CHANNEL_ID = "likkho_voice_note_recording"
        private const val NOTIFICATION_ID = 77_501

        private val _state = MutableStateFlow(VoiceRecordingState())
        val state: StateFlow<VoiceRecordingState> = _state.asStateFlow()

        fun updateDraftMetadata(title: String, note: String) {
            val cur = _state.value
            if (cur.isActive) {
                _state.value = cur.copy(titleDraft = title, noteDraft = note)
            }
        }

        fun clearError() {
            val cur = _state.value
            if (cur.errorMessage != null) {
                _state.value = cur.copy(errorMessage = null)
            }
        }

        fun startRecording(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, VoiceNoteRecordingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(appCtx, intent)
        }

        fun togglePause(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, VoiceNoteRecordingService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
            appCtx.startService(intent)
        }

        fun stopAndSave(context: Context, titleDraft: String? = null, noteDraft: String? = null) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, VoiceNoteRecordingService::class.java).apply {
                action = ACTION_STOP_AND_SAVE
                if (titleDraft != null) putExtra(EXTRA_TITLE_DRAFT, titleDraft)
                if (noteDraft != null) putExtra(EXTRA_NOTE_DRAFT, noteDraft)
            }
            appCtx.startService(intent)
        }

        fun discardRecording(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, VoiceNoteRecordingService::class.java).apply {
                action = ACTION_DISCARD
            }
            appCtx.startService(intent)
        }

        fun formatVoiceDuration(ms: Long): String {
            val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.ENGLISH, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.ENGLISH, "%02d:%02d", minutes, seconds)
            }
        }
    }
}
