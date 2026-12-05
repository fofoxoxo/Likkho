package com.likkho.diary.nativeapp.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon as AndroidDrawableIcon
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.VoiceNoteRecordingService
import com.likkho.diary.nativeapp.VoiceRecordingState
import com.likkho.diary.nativeapp.VoiceRecordingStatus
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VoiceNoteSystemSync {

    const val ACTION_VOICE_NOTE = "com.likkho.diary.ACTION_VOICE_NOTE"
    private const val MIC_TILE_SERVICE_CLASS = "com.likkho.diary.LikkhoMicTileService"

    fun refreshMicTile(context: Context) {
        val appCtx = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                val tileComp = ComponentName(appCtx, MIC_TILE_SERVICE_CLASS)
                TileService.requestListeningState(appCtx, tileComp)
            }
        }
    }

    fun requestPinHomeScreenShortcut(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val sm = context.getSystemService(ShortcutManager::class.java) ?: return false
            if (!sm.isRequestPinShortcutSupported) return false
            val launchIntent = resolveOverlayIntent(context).apply {
                action = ACTION_VOICE_NOTE
                putExtra("action", "voice_note")
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            val pinInfo = ShortcutInfo.Builder(context, "shortcut_voice_note")
                .setShortLabel("Voice Note")
                .setLongLabel("Record Voice Note")
                .setIcon(AndroidDrawableIcon.createWithResource(context, android.R.drawable.ic_btn_speak_now))
                .setIntent(launchIntent)
                .build()
            sm.requestPinShortcut(pinInfo, null)
            true
        }.getOrDefault(false)
    }

    private fun resolveOverlayIntent(context: Context): Intent {
        val overlayClass = runCatching {
            Class.forName("com.likkho.diary.nativeapp.VoiceNoteOverlayActivity")
        }.getOrNull()
        if (overlayClass != null) {
            return Intent(context, overlayClass)
        }
        val mainClass = runCatching {
            Class.forName("com.likkho.diary.nativeapp.NativeMainActivity")
        }.getOrNull()
        if (mainClass != null) {
            return Intent(context, mainClass)
        }
        return context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
    }
}

private val VOICE_SPEED_STEPS = listOf(1.0f, 1.25f, 1.5f, 2.0f)

@Stable
class VoiceNotePlayerController(
    private val context: Context,
    private val repository: NativeVaultRepository
) {
    private var mediaPlayer: MediaPlayer? = null

    var activeNoteId by mutableStateOf<String?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var playbackSpeed by mutableFloatStateOf(1.0f)
        private set

    fun togglePlayPause(note: QuickNote) {
        if (!note.isVoiceNote) return
        val existingPlayer = mediaPlayer
        if (activeNoteId == note.id && existingPlayer != null) {
            if (isPlaying) {
                runCatching { existingPlayer.pause() }
                isPlaying = false
                positionMs = runCatching { existingPlayer.currentPosition.toLong() }.getOrDefault(positionMs)
            } else {
                applySpeed(existingPlayer, playbackSpeed)
                runCatching { existingPlayer.start() }
                isPlaying = true
            }
            return
        }

        val audioFile = repository.resolveQuickVoiceAudioFile(note.audioFileId, note.audioFormat)
        if (audioFile == null || !audioFile.exists() || audioFile.length() <= 0L) {
            Toast.makeText(context, "Audio file missing", Toast.LENGTH_SHORT).show()
            stop()
            return
        }

        startFreshPlayback(note, audioFile, initialSeekMs = 0L, startImmediately = true)
    }

    fun seekTo(note: QuickNote, targetMs: Long) {
        if (!note.isVoiceNote) return
        val clamped = targetMs.coerceAtLeast(0L)
        val existingPlayer = mediaPlayer
        if (activeNoteId == note.id && existingPlayer != null) {
            val safeTarget = clamped.coerceAtMost(durationMs.coerceAtLeast(note.audioDurationMs).coerceAtLeast(1L))
            runCatching { existingPlayer.seekTo(safeTarget.toInt()) }
            positionMs = safeTarget
            return
        }

        val audioFile = repository.resolveQuickVoiceAudioFile(note.audioFileId, note.audioFormat)
        if (audioFile == null || !audioFile.exists() || audioFile.length() <= 0L) {
            Toast.makeText(context, "Audio file missing", Toast.LENGTH_SHORT).show()
            return
        }
        startFreshPlayback(note, audioFile, initialSeekMs = clamped, startImmediately = false)
    }

    fun cycleSpeed() {
        val idx = VOICE_SPEED_STEPS.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }
        val nextSpeed = VOICE_SPEED_STEPS[(idx + 1) % VOICE_SPEED_STEPS.size]
        playbackSpeed = nextSpeed
        mediaPlayer?.let { player ->
            if (isPlaying) {
                applySpeed(player, nextSpeed)
            }
        }
    }

    fun refreshProgress() {
        val player = mediaPlayer ?: return
        if (isPlaying) {
            val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(positionMs)
            positionMs = pos.coerceAtLeast(0L)
        }
    }

    fun stop() {
        val old = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (old != null) {
                if (old.isPlaying) old.stop()
                old.reset()
                old.release()
            }
        }
        activeNoteId = null
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
    }

    private fun startFreshPlayback(
        note: QuickNote,
        audioFile: File,
        initialSeekMs: Long,
        startImmediately: Boolean
    ) {
        stop()
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(audioFile.absolutePath)
            player.prepare()
            val total = player.duration.toLong().coerceAtLeast(note.audioDurationMs).coerceAtLeast(1L)
            mediaPlayer = player
            activeNoteId = note.id
            durationMs = total
            val targetPos = initialSeekMs.coerceIn(0L, total)
            if (targetPos > 0L) {
                player.seekTo(targetPos.toInt())
            }
            positionMs = targetPos

            player.setOnCompletionListener { mp ->
                isPlaying = false
                positionMs = 0L
                runCatching { mp.seekTo(0) }
            }
            player.setOnErrorListener { _, _, _ ->
                stop()
                Toast.makeText(context, "Unable to play audio", Toast.LENGTH_SHORT).show()
                true
            }

            if (startImmediately) {
                applySpeed(player, playbackSpeed)
                player.start()
                isPlaying = true
            } else {
                isPlaying = false
            }
        } catch (_: Exception) {
            runCatching { player.release() }
            stop()
            Toast.makeText(context, "Unable to open audio", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                player.playbackParams = player.playbackParams.setSpeed(speed)
            }
        }
    }
}

@Composable
fun rememberVoiceNotePlayerController(repository: NativeVaultRepository): VoiceNotePlayerController {
    val context = LocalContext.current
    val controller = remember(context, repository) {
        VoiceNotePlayerController(context.applicationContext, repository)
    }

    LaunchedEffect(controller.isPlaying, controller.activeNoteId) {
        while (controller.isPlaying) {
            controller.refreshProgress()
            delay(100L)
        }
    }

    DisposableEffect(controller) {
        onDispose {
            controller.stop()
        }
    }

    return controller
}

fun formatCompactAudioSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        return "${String.format(Locale.US, "%.0f", kb.coerceAtLeast(1.0))} KB"
    }
    val mb = kb / 1024.0
    if (mb < 1024.0) {
        return "${String.format(Locale.US, "%.2f", mb)} MB"
    }
    val gb = mb / 1024.0
    return "${String.format(Locale.US, "%.2f", gb)} GB"
}

private fun formatSpeedBadge(speed: Float): String = when {
    kotlin.math.abs(speed - 1.0f) < 0.05f -> "1x"
    kotlin.math.abs(speed - 1.25f) < 0.05f -> "1.25x"
    kotlin.math.abs(speed - 1.5f) < 0.05f -> "1.5x"
    else -> "2x"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EverydayVoiceNoteCard(
    note: QuickNote,
    playerController: VoiceNotePlayerController,
    datePattern: String,
    timePattern: String,
    compactTimeOnly: Boolean = false,
    showInlineActionButtons: Boolean = false,
    onEditMetadata: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val haptic = LocalHapticFeedback.current
    var showActionsMenu by remember(note.id) { mutableStateOf(false) }
    var scrubbingFraction by remember(note.id) { mutableStateOf<Float?>(null) }

    val isActiveNote = playerController.activeNoteId == note.id
    val isPlaying = isActiveNote && playerController.isPlaying
    val effectiveDurationMs = if (isActiveNote && playerController.durationMs > 0L) {
        playerController.durationMs
    } else {
        note.audioDurationMs.coerceAtLeast(1000L)
    }
    val currentPosMs = if (isActiveNote) {
        playerController.positionMs.coerceIn(0L, effectiveDurationMs)
    } else {
        0L
    }
    val sliderFraction = scrubbingFraction ?: if (effectiveDurationMs > 0L) {
        (currentPosMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayPosMs = scrubbingFraction?.let { (it * effectiveDurationMs).toLong() } ?: currentPosMs

    val stampMs = if (compactTimeOnly) {
        quickNoteOriginTimestampMs(note)
    } else {
        quickNoteDisplayTimestampMs(note)
    }
    val formattedStamp = remember(stampMs, datePattern, timePattern, compactTimeOnly) {
        val pattern = if (compactTimeOnly) timePattern else "$datePattern · $timePattern"
        val fallback = if (compactTimeOnly) "hh:mm:ss a" else "dd MMM yyyy · hh:mm:ss a"
        runCatching {
            SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(stampMs))
        }.getOrElse {
            SimpleDateFormat(fallback, Locale.ENGLISH).format(Date(stampMs))
        }
    }
    val customHeading = remember(note.id, note.title) {
        note.title.trim().takeIf { it.isNotEmpty() && !it.startsWith("Quick Note ·") }
    }
    val metaBadge = remember(note.audioFormat, note.audioSizeBytes) {
        val fmt = note.audioFormat.ifBlank { "m4a" }.uppercase(Locale.US)
        if (note.audioSizeBytes > 0L) "$fmt · ${formatCompactAudioSize(note.audioSizeBytes)}" else fmt
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .border(
                    LikkhoHairlineBorder,
                    if (isActiveNote) colors.accent else colors.border,
                    RectangleShape
                )
                .combinedClickable(
                    onClick = { playerController.togglePlayPause(note) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showActionsMenu = true
                    }
                )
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
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = formattedStamp,
                        style = TextStyle(
                            fontFamily = LikkhoTheme.dateTimeFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = if (compactTimeOnly) colors.accent else colors.muted,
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
                            .background(colors.surface)
                            .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = metaBadge,
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp,
                            color = colors.muted
                        )
                    }
                    if (showInlineActionButtons) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(colors.surface)
                                .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                .clickable { onEditMetadata() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit voice note",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(colors.surface)
                                .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                                .clickable { onDelete() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete voice note",
                                tint = colors.crimson,
                                modifier = Modifier.size(14.dp)
                            )
                        }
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

            // Playback controls card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(colors.accent)
                            .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                            .clickable { playerController.togglePlayPause(note) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Slider(
                        value = sliderFraction,
                        onValueChange = { nextFraction ->
                            scrubbingFraction = nextFraction.coerceIn(0f, 1f)
                        },
                        onValueChangeFinished = {
                            val targetFraction = scrubbingFraction ?: sliderFraction
                            scrubbingFraction = null
                            val targetMs = (targetFraction * effectiveDurationMs).toLong()
                            playerController.seekTo(note, targetMs)
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent,
                            inactiveTrackColor = colors.border
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                    )

                    Box(
                        modifier = Modifier
                            .height(26.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { playerController.cycleSpeed() }
                            .padding(horizontal = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formatSpeedBadge(playerController.playbackSpeed),
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = colors.accent
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isPlaying) "PLAYING" else if (isActiveNote && currentPosMs > 0L) "PAUSED" else "VOICE NOTE",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                        letterSpacing = 0.6.sp,
                        color = if (isPlaying) colors.accent else colors.muted
                    )
                    Text(
                        text = "${VoiceNoteRecordingService.formatVoiceDuration(displayPosMs)} / ${VoiceNoteRecordingService.formatVoiceDuration(effectiveDurationMs)}",
                        style = TextStyle(
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = colors.text,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }

            if (note.content.isNotBlank()) {
                Text(
                    text = note.content.trim(),
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.muted,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        DropdownMenu(
            expanded = showActionsMenu,
            onDismissRequest = { showActionsMenu = false },
            shape = RectangleShape,
            containerColor = colors.bg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(LikkhoHairlineBorder, colors.border),
            modifier = Modifier.widthIn(min = 166.dp)
        ) {
            DropdownMenuItem(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(40.dp),
                text = {
                    Text(
                        text = if (isPlaying) "Pause" else "Play",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                },
                onClick = {
                    showActionsMenu = false
                    playerController.togglePlayPause(note)
                }
            )
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
            DropdownMenuItem(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                modifier = Modifier.height(40.dp),
                text = {
                    Text(
                        text = "Edit Label / Note",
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
                    onEditMetadata()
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
fun ActiveVoiceRecordingBanner(
    recordingState: VoiceRecordingState,
    onOpenModal: () -> Unit,
    onTogglePause: () -> Unit,
    onStopAndSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!recordingState.isActive && recordingState.status != VoiceRecordingStatus.SAVING) return

    val colors = LikkhoTheme.colors
    val isPaused = recordingState.status == VoiceRecordingStatus.PAUSED
    val isSaving = recordingState.status == VoiceRecordingStatus.SAVING

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .background(colors.crimson.copy(alpha = 0.09f))
            .border(LikkhoHairlineBorder, colors.crimson, RectangleShape)
            .clickable(enabled = !isSaving) { onOpenModal() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.GraphicEq,
            contentDescription = null,
            tint = colors.crimson,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    isSaving -> "SAVING VOICE NOTE..."
                    isPaused -> "MIC PAUSED · ${VoiceNoteRecordingService.formatVoiceDuration(recordingState.elapsedMs)}"
                    else -> "REC IN BACKGROUND · ${VoiceNoteRecordingService.formatVoiceDuration(recordingState.elapsedMs)}"
                },
                style = TextStyle(
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = colors.crimson,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Continues until you tap Stop & Save",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 10.sp,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!isSaving) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(colors.bg)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable { onTogglePause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = if (isPaused) "Resume" else "Pause",
                    tint = colors.text,
                    modifier = Modifier.size(16.dp)
                )
            }
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .background(colors.crimson)
                    .border(LikkhoHairlineBorder, colors.crimson, RectangleShape)
                    .clickable { onStopAndSave() }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Stop,
                    contentDescription = "Stop & Save",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Save",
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
fun VoiceNoteRecorderModal(
    recordingState: VoiceRecordingState,
    hasMicPermission: Boolean,
    scrimColor: Color = Color.Black.copy(alpha = 0.54f),
    onRequestMicPermission: () -> Unit,
    onStartRecording: () -> Unit,
    onTogglePause: () -> Unit,
    onStopAndSave: (titleDraft: String, noteDraft: String) -> Unit,
    onDiscard: () -> Unit,
    onKeepInBackgroundAndClose: () -> Unit
) {
    val colors = LikkhoTheme.colors
    var titleDraft by remember(recordingState.activeFileId) {
        mutableStateOf(recordingState.titleDraft)
    }
    var noteDraft by remember(recordingState.activeFileId) {
        mutableStateOf(recordingState.noteDraft)
    }

    val isRecording = recordingState.status == VoiceRecordingStatus.RECORDING
    val isPaused = recordingState.status == VoiceRecordingStatus.PAUSED
    val isSaving = recordingState.status == VoiceRecordingStatus.SAVING
    val isActive = recordingState.isActive

    BackHandler(enabled = true) {
        if (!isSaving) {
            onKeepInBackgroundAndClose()
        }
    }

    val barFactors = remember {
        listOf(0.32f, 0.55f, 0.78f, 0.96f, 0.65f, 0.88f, 1.0f, 0.72f, 0.92f, 0.60f, 0.85f, 0.50f, 0.70f, 0.40f)
    }

    LikkhoHairlineDialog(
        onDismissRequest = {
            if (!isSaving) {
                onKeepInBackgroundAndClose()
            }
        },
        title = "Voice Quick Note",
        subtitle = when {
            isSaving -> "SAVING AUDIO..."
            isPaused -> "PAUSED · BACKGROUND READY"
            isRecording -> "RECORDING IN BACKGROUND"
            else -> "UNENCRYPTED AUDIO NOTE"
        },
        leadingIcon = Icons.Outlined.Mic,
        leadingIconTint = if (isRecording) colors.crimson else colors.accent,
        borderColor = if (isRecording) colors.crimson else colors.border,
        dismissEnabled = !isSaving,
        maxWidth = 440.dp,
        bodyPadding = 16.dp,
        scrimColor = scrimColor,
        footer = {
            if (!hasMicPermission) {
                LikkhoDialogOutlineButton(
                    text = "Close",
                    onClick = onKeepInBackgroundAndClose
                )
                Spacer(modifier = Modifier.weight(1f))
                LikkhoDialogPrimaryButton(
                    text = "Allow Mic",
                    leadingIcon = Icons.Outlined.Mic,
                    onClick = onRequestMicPermission
                )
            } else if (!isActive && !isSaving) {
                LikkhoDialogOutlineButton(
                    text = "Close",
                    onClick = onKeepInBackgroundAndClose
                )
                Spacer(modifier = Modifier.weight(1f))
                LikkhoDialogPrimaryButton(
                    text = "Start Recording",
                    leadingIcon = Icons.Outlined.Mic,
                    bgColor = colors.crimson,
                    onClick = onStartRecording
                )
            } else {
                LikkhoDialogOutlineButton(
                    text = "Discard",
                    enabled = !isSaving,
                    textColor = colors.crimson,
                    borderColor = colors.crimson.copy(alpha = 0.5f),
                    onClick = onDiscard
                )
                Spacer(modifier = Modifier.width(6.dp))
                LikkhoDialogOutlineButton(
                    text = "Background",
                    enabled = !isSaving,
                    onClick = onKeepInBackgroundAndClose
                )
                Spacer(modifier = Modifier.weight(1f))
                LikkhoDialogPrimaryButton(
                    text = if (isSaving) "Saving..." else "Stop & Save",
                    leadingIcon = Icons.Outlined.Stop,
                    enabled = !isSaving,
                    bgColor = colors.accent,
                    onClick = { onStopAndSave(titleDraft, noteDraft) }
                )
            }
        }
    ) {
        if (!recordingState.errorMessage.isNullOrBlank()) {
            Text(
                text = recordingState.errorMessage,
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

        if (!hasMicPermission) {
            Text(
                text = "Microphone access is needed to record Voice Quick Notes. Tap Allow Mic to grant permission.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = colors.text
            )
        } else {
            // Timer + Live Waveform Bar Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(
                        LikkhoHairlineBorder,
                        if (isRecording) colors.crimson.copy(alpha = 0.7f) else colors.border,
                        RectangleShape
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = VoiceNoteRecordingService.formatVoiceDuration(recordingState.elapsedMs),
                        style = TextStyle(
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = if (isRecording) colors.crimson else colors.text,
                            fontFeatureSettings = "tnum"
                        )
                    )

                    if (isActive) {
                        Row(
                            modifier = Modifier
                                .height(34.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable(enabled = !isSaving) { onTogglePause() }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                contentDescription = if (isPaused) "Resume" else "Pause",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isPaused) "Resume" else "Pause",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = colors.text
                            )
                        }
                    }
                }

                // Live Level Meter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val liveAmp = if (isRecording) recordingState.amplitude.coerceIn(0.08f, 1f) else 0.08f
                    barFactors.forEach { weight ->
                        val heightFraction = (liveAmp * weight).coerceIn(0.14f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((28.dp * heightFraction).coerceAtLeast(4.dp))
                                .background(if (isRecording) colors.crimson else colors.muted.copy(alpha = 0.45f))
                        )
                    }
                }

                Text(
                    text = if (isActive) {
                        "Recording keeps running in background even if you tap Background or switch apps, until you tap Stop & Save."
                    } else {
                        "Tap Start Recording to begin. Audio saves directly as a Quick Note."
                    },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.muted,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isActive) {
                // Optional Title / Label field
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    BasicTextField(
                        value = titleDraft,
                        onValueChange = {
                            titleDraft = it
                            VoiceNoteRecordingService.updateDraftMetadata(titleDraft, noteDraft)
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 13.sp,
                            color = colors.text
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (titleDraft.isEmpty()) {
                                    Text(
                                        text = "Voice note title (optional)",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 13.sp,
                                        color = colors.muted.copy(alpha = 0.65f)
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }

                // Optional Note / Context field
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp, max = 120.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    BasicTextField(
                        value = noteDraft,
                        onValueChange = {
                            noteDraft = it
                            VoiceNoteRecordingService.updateDraftMetadata(titleDraft, noteDraft)
                        },
                        textStyle = TextStyle(
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = colors.text
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (noteDraft.isEmpty()) {
                                    Text(
                                        text = "Add context or note (optional)",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 13.sp,
                                        color = colors.muted.copy(alpha = 0.65f)
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceNoteEditMetadataModal(
    note: QuickNote,
    onDismiss: () -> Unit,
    onSave: (QuickNote) -> Unit
) {
    val colors = LikkhoTheme.colors
    var titleText by remember(note.id) { mutableStateOf(note.title) }
    var bodyText by remember(note.id) { mutableStateOf(note.content) }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = "Edit Voice Note",
        subtitle = "${note.audioFormat.uppercase(Locale.US)} · ${VoiceNoteRecordingService.formatVoiceDuration(note.audioDurationMs)}",
        leadingIcon = Icons.Outlined.Mic,
        maxWidth = 440.dp,
        bodyPadding = 16.dp,
        footer = {
            Spacer(modifier = Modifier.weight(1f))
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save",
                leadingIcon = Icons.Outlined.Check,
                onClick = {
                    onSave(
                        note.copy(
                            title = titleText.trim(),
                            content = bodyText.trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            )
        }
    ) {
        Text(
            text = "TITLE",
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = titleText,
                onValueChange = { titleText = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 14.sp,
                    color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (titleText.isEmpty()) {
                            Text(
                                text = "Optional voice note title",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 14.sp,
                                color = colors.muted.copy(alpha = 0.6f)
                            )
                        }
                        inner()
                    }
                }
            )
        }

        Text(
            text = "NOTE",
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 110.dp, max = 220.dp)
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(10.dp)
        ) {
            BasicTextField(
                value = bodyText,
                onValueChange = { bodyText = it },
                textStyle = TextStyle(
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (bodyText.isEmpty()) {
                            Text(
                                text = "Optional note or transcript...",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 14.sp,
                                color = colors.muted.copy(alpha = 0.6f)
                            )
                        }
                        inner()
                    }
                }
            )
        }
    }
}
