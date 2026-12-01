package com.likkho.diary.nativeapp.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.ColorDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.exifinterface.media.ExifInterface
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.SecretMediaType
import com.likkho.diary.nativeapp.model.SecretVaultMediaItem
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class SecretMediaFilter(val label: String, val icon: ImageVector) {
    ALL("All", Icons.Outlined.PhotoLibrary),
    PHOTO("Photos", Icons.Outlined.Image),
    VIDEO("Videos", Icons.Outlined.VideoLibrary),
    AUDIO("Audio", Icons.Outlined.LibraryMusic)
}

/**
 * Second Space (`VaultMode.DECOY`) Private `.nomedia` Multimedia Vault:
 * - Photos, Videos, and Audio stored inside private `.nomedia` `vault_media/` (0 ms playback, no decryption needed)
 * - Non-destructive multi-select import (device gallery originals remain untouched)
 * - Cached `<=360px` thumbnails (`vault_media_thumbs/`) for low-RAM smooth browsing
 * - Full-screen native pinch-zoom Photo Viewer, smooth Android `VideoView` Player with scrubber, & inline Audio Player
 */
@Composable
fun SecretMediaVaultScreen(
    items: List<SecretVaultMediaItem>,
    searchQuery: String,
    repository: NativeVaultRepository,
    onItemsUpdated: (List<SecretVaultMediaItem>) -> Unit,
    onSystemPickerStateChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var activeFilter by remember { mutableStateOf(SecretMediaFilter.ALL) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var isImporting by remember { mutableStateOf(false) }
    var importProgressText by remember { mutableStateOf("") }

    var viewingPhotoItem by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var playingVideoItem by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var renamingItem by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<SecretVaultMediaItem?>(null) }

    // Inline Audio Player state
    var activeAudioId by remember { mutableStateOf<String?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioPosMs by remember { mutableLongStateOf(0L) }
    var audioDurationMs by remember { mutableLongStateOf(0L) }
    var activeAudioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopInlineAudio() {
        runCatching { activeAudioPlayer?.stop() }
        runCatching { activeAudioPlayer?.release() }
        activeAudioPlayer = null
        activeAudioId = null
        isAudioPlaying = false
        audioPosMs = 0L
        audioDurationMs = 0L
    }

    DisposableEffect(Unit) {
        onDispose {
            stopInlineAudio()
        }
    }

    LaunchedEffect(activeAudioId, isAudioPlaying) {
        while (isActive && activeAudioId != null && isAudioPlaying) {
            val mp = activeAudioPlayer
            if (mp != null) {
                runCatching {
                    audioPosMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                    if (audioDurationMs <= 0L) {
                        audioDurationMs = mp.duration.toLong().coerceAtLeast(0L)
                    }
                }
            }
            delay(250L)
        }
    }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(3200L)
            feedbackBanner = null
        }
    }

    BackHandler(
        enabled = pendingDeleteItem != null ||
            renamingItem != null ||
            viewingPhotoItem != null ||
            playingVideoItem != null
    ) {
        when {
            pendingDeleteItem != null -> pendingDeleteItem = null
            renamingItem != null -> renamingItem = null
            viewingPhotoItem != null -> viewingPhotoItem = null
            playingVideoItem != null -> playingVideoItem = null
        }
    }

    fun handleImportedUris(uris: List<Uri>, typeHint: SecretMediaType?) {
        if (uris.isEmpty()) return
        scope.launch {
            isImporting = true
            var addedCount = 0
            var latestList = items
            val total = uris.size
            for ((idx, uri) in uris.withIndex()) {
                importProgressText = "Importing ${idx + 1} of $total privately..."
                val imported = withContext(Dispatchers.IO) {
                    repository.importSecretMediaFromUri(VaultMode.DECOY, uri, typeHint)
                }
                if (imported != null) {
                    latestList = withContext(Dispatchers.IO) {
                        repository.upsertSecretMediaItem(VaultMode.DECOY, imported)
                    }
                    addedCount++
                }
            }
            onItemsUpdated(latestList)
            isImporting = false
            importProgressText = ""
            if (addedCount > 0) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                feedbackBanner = "Copied $addedCount ${if (addedCount == 1) "file" else "files"} to private .nomedia vault. Phone originals untouched."
            } else {
                feedbackBanner = "Could not import selected media."
            }
        }
    }

    val photoVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        onSystemPickerStateChanged(false)
        handleImportedUris(uris, null)
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        onSystemPickerStateChanged(false)
        handleImportedUris(uris, SecretMediaType.AUDIO)
    }

    fun togglePin(item: SecretVaultMediaItem) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val updated = item.copy(pinned = !item.pinned, updatedAt = System.currentTimeMillis())
        scope.launch {
            val next = withContext(Dispatchers.IO) {
                repository.upsertSecretMediaItem(VaultMode.DECOY, updated)
            }
            onItemsUpdated(next)
            if (viewingPhotoItem?.id == updated.id) viewingPhotoItem = updated
            if (playingVideoItem?.id == updated.id) playingVideoItem = updated
            feedbackBanner = if (updated.pinned) "Pinned \"${updated.title}\"." else "Unpinned \"${updated.title}\"."
        }
    }

    fun toggleInlineAudio(item: SecretVaultMediaItem) {
        val fid = item.fileId ?: return
        if (activeAudioId == item.id && activeAudioPlayer != null) {
            val mp = activeAudioPlayer!!
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                    isAudioPlaying = false
                } else {
                    mp.start()
                    isAudioPlaying = true
                }
            }
            return
        }

        stopInlineAudio()
        val file = repository.resolveSecretMediaFile(VaultMode.DECOY, fid)
        if (file == null) {
            feedbackBanner = "Audio file missing from vault."
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    isAudioPlaying = false
                    audioPosMs = 0L
                    runCatching { it.seekTo(0) }
                }
                prepare()
                audioDurationMs = duration.toLong().coerceAtLeast(item.durationMs)
                start()
            }
            activeAudioPlayer = mp
            activeAudioId = item.id
            audioPosMs = 0L
            isAudioPlaying = true
        }.onFailure {
            stopInlineAudio()
            feedbackBanner = "Unable to play audio file."
        }
    }

    fun seekInlineAudio(positionMs: Long) {
        val mp = activeAudioPlayer ?: return
        runCatching {
            mp.seekTo(positionMs.toInt())
            audioPosMs = positionMs
        }
    }

    val mediaOnly = remember(items) {
        items.filter { it.mediaType != SecretMediaType.TEXT }
    }
    val photoCount = remember(mediaOnly) { mediaOnly.count { it.mediaType == SecretMediaType.PHOTO } }
    val videoCount = remember(mediaOnly) { mediaOnly.count { it.mediaType == SecretMediaType.VIDEO } }
    val audioCount = remember(mediaOnly) { mediaOnly.count { it.mediaType == SecretMediaType.AUDIO } }

    val filteredMedia = remember(mediaOnly, activeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        mediaOnly
            .filter { item ->
                val matchesFilter = when (activeFilter) {
                    SecretMediaFilter.ALL -> true
                    SecretMediaFilter.PHOTO -> item.mediaType == SecretMediaType.PHOTO
                    SecretMediaFilter.VIDEO -> item.mediaType == SecretMediaType.VIDEO
                    SecretMediaFilter.AUDIO -> item.mediaType == SecretMediaType.AUDIO
                }
                if (!matchesFilter) return@filter false
                if (q.isEmpty()) return@filter true
                item.title.lowercase(Locale.getDefault()).contains(q) ||
                    item.fileName.lowercase(Locale.getDefault()).contains(q)
            }
            .sortedWith(
                compareByDescending<SecretVaultMediaItem> { it.pinned }
                    .thenByDescending { maxOf(it.updatedAt, it.createdAt) }
            )
    }

    val visualItems = remember(filteredMedia) {
        filteredMedia.filter { it.mediaType == SecretMediaType.PHOTO || it.mediaType == SecretMediaType.VIDEO }
    }
    val audioItems = remember(filteredMedia) {
        filteredMedia.filter { it.mediaType == SecretMediaType.AUDIO }
    }
    val photoCarouselList = remember(mediaOnly) {
        mediaOnly
            .filter { it.mediaType == SecretMediaType.PHOTO }
            .sortedWith(
                compareByDescending<SecretVaultMediaItem> { it.pinned }
                    .thenByDescending { maxOf(it.updatedAt, it.createdAt) }
            )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sub-filter strip: All / Photos / Videos / Audio
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SecretMediaFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        SecretMediaFilter.ALL -> mediaOnly.size
                        SecretMediaFilter.PHOTO -> photoCount
                        SecretMediaFilter.VIDEO -> videoCount
                        SecretMediaFilter.AUDIO -> audioCount
                    }
                    val selected = activeFilter == filter
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .background(if (selected) colors.accent else colors.bg)
                            .border(
                                LikkhoHairlineBorder,
                                if (selected) colors.accentHover else colors.border,
                                RectangleShape
                            )
                            .clickable { activeFilter = filter }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = filter.icon,
                            contentDescription = null,
                            tint = if (selected) Color.White else colors.muted,
                            modifier = Modifier.size(13.dp)
                        )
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
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            // Import Action Bar (Photos/Videos & Audio)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                        .clickable(enabled = !isImporting) {
                            onSystemPickerStateChanged(true)
                            runCatching {
                                photoVideoPickerLauncher.launch(arrayOf("image/*", "video/*"))
                            }.onFailure {
                                onSystemPickerStateChanged(false)
                                feedbackBanner = "Unable to open media picker."
                            }
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Import Photos / Videos",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .background(colors.surface)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable(enabled = !isImporting) {
                            onSystemPickerStateChanged(true)
                            runCatching {
                                audioPickerLauncher.launch(arrayOf("audio/*"))
                            }.onFailure {
                                onSystemPickerStateChanged(false)
                                feedbackBanner = "Unable to open audio picker."
                            }
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LibraryMusic,
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "+ Audio",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.text
                    )
                }
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            if (isImporting) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = importProgressText.ifBlank { "Copying into private .nomedia vault..." },
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text
                    )
                    LinearProgressIndicator(
                        color = colors.accent,
                        trackColor = colors.hairline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
                HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
            }

            if (filteredMedia.isEmpty()) {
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
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = activeFilter.icon,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No Matching Media" else "Hidden .nomedia Media Vault",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = colors.text,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No private media matched \"$searchQuery\"."
                            } else {
                                "Import private photos, videos, and audio files cleanly. Media stays hidden from system gallery with 0 ms native playback; device originals remain untouched."
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (visualItems.isNotEmpty()) {
                        val visualRows = visualItems.chunked(3)
                        items(
                            items = visualRows,
                            key = { row -> row.joinToString("_") { it.id } }
                        ) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { item ->
                                    SecretMediaGridTile(
                                        item = item,
                                        repository = repository,
                                        onOpen = {
                                            if (item.mediaType == SecretMediaType.VIDEO) {
                                                stopInlineAudio()
                                                playingVideoItem = item
                                            } else {
                                                viewingPhotoItem = item
                                            }
                                        },
                                        onTogglePin = { togglePin(item) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (audioItems.isNotEmpty()) {
                        if (visualItems.isNotEmpty()) {
                            item(key = "audio_section_header") {
                                Text(
                                    text = "AUDIO VAULT (${audioItems.size})",
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.muted,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                        items(items = audioItems, key = { it.id }) { audioItem ->
                            val isActive = activeAudioId == audioItem.id
                            SecretAudioVaultRow(
                                item = audioItem,
                                isActive = isActive,
                                isPlaying = isActive && isAudioPlaying,
                                currentPosMs = if (isActive) audioPosMs else 0L,
                                durationMs = if (isActive && audioDurationMs > 0L) audioDurationMs else audioItem.durationMs,
                                onTogglePlay = { toggleInlineAudio(audioItem) },
                                onSeek = { targetMs -> seekInlineAudio(targetMs) },
                                onTogglePin = { togglePin(audioItem) },
                                onRename = { renamingItem = audioItem },
                                onDelete = { pendingDeleteItem = audioItem }
                            )
                        }
                    }

                    item(key = "nomedia_privacy_footer") {
                        Text(
                            text = "Stored in private .nomedia sandbox (${mediaOnly.size} files) · Phone originals remain untouched.",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        )
                    }
                }
            }
        }

        LikkhoFloatingToast(
            message = feedbackBanner,
            onDismiss = { feedbackBanner = null }
        )
    }

    val activeItemDialogs: @Composable () -> Unit = {
        // Rename Media Dialog
        renamingItem?.let { target ->
            SecretMediaRenameDialog(
                initialTitle = target.title,
                onDismiss = { renamingItem = null },
                onConfirmRename = { nextTitle ->
                    val updated = target.copy(
                        title = nextTitle,
                        updatedAt = System.currentTimeMillis()
                    )
                    renamingItem = null
                    scope.launch {
                        val refreshed = withContext(Dispatchers.IO) {
                            repository.upsertSecretMediaItem(VaultMode.DECOY, updated)
                        }
                        onItemsUpdated(refreshed)
                        if (viewingPhotoItem?.id == updated.id) viewingPhotoItem = updated
                        if (playingVideoItem?.id == updated.id) playingVideoItem = updated
                        feedbackBanner = "Renamed to \"$nextTitle\"."
                    }
                }
            )
        }

        // Delete Confirmation Dialog
        pendingDeleteItem?.let { target ->
            LikkhoHairlineDialog(
                onDismissRequest = { pendingDeleteItem = null },
                title = "Delete from Media Vault?",
                leadingIcon = Icons.Outlined.WarningAmber,
                leadingIconTint = colors.crimson,
                borderColor = colors.crimson,
                titleColor = colors.crimson,
                maxWidth = 390.dp,
                footer = {
                    LikkhoDialogOutlineButton(
                        text = "Cancel",
                        onClick = { pendingDeleteItem = null }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LikkhoDialogPrimaryButton(
                        text = "Delete",
                        bgColor = colors.crimson,
                        leadingIcon = Icons.Outlined.DeleteOutline,
                        onClick = {
                            val toRemove = target
                            pendingDeleteItem = null
                            if (activeAudioId == toRemove.id) stopInlineAudio()
                            if (viewingPhotoItem?.id == toRemove.id) viewingPhotoItem = null
                            if (playingVideoItem?.id == toRemove.id) playingVideoItem = null
                            scope.launch {
                                val remaining = withContext(Dispatchers.IO) {
                                    repository.deleteSecretMediaItem(VaultMode.DECOY, toRemove.id, pruneFiles = true)
                                }
                                onItemsUpdated(remaining)
                                feedbackBanner = "Removed \"${toRemove.title}\" from private vault."
                            }
                        }
                    )
                }
            ) {
                Text(
                    text = "Permanently delete \"${target.title}\" and its cached thumbnail from Likkho's private vault? Any copy in your system gallery remains untouched.",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.text
                )
            }
        }
    }

    // Full-Screen Photo Viewer
    viewingPhotoItem?.let { currentPhoto ->
        val photoFile = currentPhoto.fileId?.let {
            repository.resolveSecretMediaFile(VaultMode.DECOY, it)
        }
        val currentIdx = photoCarouselList.indexOfFirst { it.id == currentPhoto.id }
        val prevPhoto = if (currentIdx > 0) photoCarouselList[currentIdx - 1] else null
        val nextPhoto = if (currentIdx in 0 until (photoCarouselList.size - 1)) photoCarouselList[currentIdx + 1] else null

        SecretFullScreenPhotoViewer(
            item = currentPhoto,
            file = photoFile,
            positionLabel = if (currentIdx >= 0) "${currentIdx + 1} / ${photoCarouselList.size}" else "",
            hasPrevious = prevPhoto != null,
            hasNext = nextPhoto != null,
            onPrevious = { if (prevPhoto != null) viewingPhotoItem = prevPhoto },
            onNext = { if (nextPhoto != null) viewingPhotoItem = nextPhoto },
            onTogglePin = { togglePin(currentPhoto) },
            onRename = { renamingItem = currentPhoto },
            onDelete = { pendingDeleteItem = currentPhoto },
            onDismiss = { viewingPhotoItem = null },
            overlayDialog = activeItemDialogs
        )
    }

    // Full-Screen Video Player
    playingVideoItem?.let { currentVideo ->
        val videoFile = currentVideo.fileId?.let {
            repository.resolveSecretMediaFile(VaultMode.DECOY, it)
        }
        SecretFullScreenVideoPlayer(
            item = currentVideo,
            file = videoFile,
            onTogglePin = { togglePin(currentVideo) },
            onRename = { renamingItem = currentVideo },
            onDelete = { pendingDeleteItem = currentVideo },
            onDismiss = { playingVideoItem = null },
            overlayDialog = activeItemDialogs
        )
    }

    if (viewingPhotoItem == null && playingVideoItem == null) {
        activeItemDialogs()
    }
}

@Composable
private fun SecretMediaGridTile(
    item: SecretVaultMediaItem,
    repository: NativeVaultRepository,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val thumbBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        item.id,
        item.thumbnailFileId,
        item.fileId
    ) {
        value = withContext(Dispatchers.IO) {
            val thumbFile = item.thumbnailFileId?.let {
                repository.resolveSecretMediaThumbFile(VaultMode.DECOY, it)
            }
            if (thumbFile != null) {
                BitmapFactory.decodeFile(thumbFile.absolutePath)?.asImageBitmap()
            } else if (item.mediaType == SecretMediaType.PHOTO) {
                val orig = item.fileId?.let { repository.resolveSecretMediaFile(VaultMode.DECOY, it) }
                orig?.let { decodeOrientedSecretBitmap(it, maxDimension = 360)?.asImageBitmap() }
            } else {
                null
            }
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable { onOpen() }
    ) {
        if (thumbBitmap != null) {
            Image(
                bitmap = thumbBitmap!!,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (item.mediaType == SecretMediaType.VIDEO) Icons.Outlined.Videocam else Icons.Outlined.Image,
                    contentDescription = null,
                    tint = colors.muted,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.title,
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 10.sp,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Pin Indicator / Toggle Top-Left
        if (item.pinned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .background(Color(0xCC14181E))
                    .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                    .clickable { onTogglePin() }
                    .padding(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = "Pinned",
                    tint = colors.accent,
                    modifier = Modifier.size(11.dp)
                )
            }
        }

        // Video Overlay Badge Bottom-Right
        if (item.mediaType == SecretMediaType.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .background(Color(0xB814181E))
                    .border(LikkhoHairlineBorder, Color.White.copy(alpha = 0.65f), RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (item.durationMs > 0L) {
                Text(
                    text = formatMillisMmSs(item.durationMs),
                    style = TextStyle(
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color(0xCC14181E))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SecretAudioVaultRow(
    item: SecretVaultMediaItem,
    isActive: Boolean,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(
                LikkhoHairlineBorder,
                if (isActive) colors.accent else colors.border,
                RectangleShape
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(if (isPlaying) colors.accent else colors.bg)
                    .border(
                        LikkhoHairlineBorder,
                        if (isPlaying) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { onTogglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (isPlaying) Color.White else colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (item.pinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = "Pinned",
                            tint = colors.accent,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = item.title.ifBlank { item.fileName.ifBlank { "Audio" } },
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val durText = if (durationMs > 0L) formatMillisMmSs(durationMs) else "Audio"
                val sizeText = if (item.fileSizeBytes > 0L) " · ${formatSecretMediaSize(item.fileSizeBytes)}" else ""
                Text(
                    text = "$durText$sizeText · ${formatShortSecretDate(item.updatedAt.takeIf { it > 0L } ?: item.createdAt)}",
                    style = TextStyle(
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(if (item.pinned) colors.accent.copy(alpha = 0.1f) else colors.bg)
                        .border(
                            LikkhoHairlineBorder,
                            if (item.pinned) colors.accent else colors.hairline,
                            RectangleShape
                        )
                        .clickable { onTogglePin() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "Pin",
                        tint = if (item.pinned) colors.accent else colors.muted,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                        .clickable { onRename() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Rename",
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
                        contentDescription = "Delete",
                        tint = colors.crimson,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (isActive && durationMs > 0L) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Slider(
                    value = currentPosMs.coerceIn(0L, durationMs).toFloat(),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..durationMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatMillisMmSs(currentPosMs),
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.accent
                    )
                    Text(
                        text = formatMillisMmSs(durationMs),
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
private fun SecretFullScreenPhotoViewer(
    item: SecretVaultMediaItem,
    file: File?,
    positionLabel: String,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    overlayDialog: @Composable () -> Unit = {}
) {
    val colors = LikkhoTheme.colors
    var bitmap by remember(file?.absolutePath) { mutableStateOf<ImageBitmap?>(null) }
    var loadFailed by remember(file?.absolutePath) { mutableStateOf(false) }

    var scale by remember(file?.absolutePath) { mutableFloatStateOf(1f) }
    var offsetX by remember(file?.absolutePath) { mutableFloatStateOf(0f) }
    var offsetY by remember(file?.absolutePath) { mutableFloatStateOf(0f) }

    LaunchedEffect(file?.absolutePath) {
        bitmap = null
        loadFailed = false
        if (file == null) {
            loadFailed = true
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            decodeOrientedSecretBitmap(file, maxDimension = 2048)
        }
        if (decoded != null) {
            bitmap = decoded.asImageBitmap()
        } else {
            loadFailed = true
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val win = (dialogView.parent as? DialogWindowProvider)?.window
            win?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.parseColor("#FF0A0D10")))
            win?.setDimAmount(0f)
            @Suppress("DEPRECATION")
            win?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0D10))
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
            // Canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                when {
                    loadFailed -> {
                        Text(
                            text = "Unable to decode photo file.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 13.sp,
                            color = Color(0xFF9AA0A6),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    bitmap == null -> {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.Center)
                        )
                    }
                    else -> {
                        Image(
                            bitmap = bitmap!!,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(file?.absolutePath) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (scale > 1.2f) {
                                                scale = 1f
                                                offsetX = 0f
                                                offsetY = 0f
                                            } else {
                                                scale = 2.5f
                                            }
                                        }
                                    )
                                }
                                .pointerInput(file?.absolutePath) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                        scale = nextScale
                                        if (nextScale <= 1.01f) {
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            val maxOffsetX = (size.width * (nextScale - 1f)) * 0.6f
                                            val maxOffsetY = (size.height * (nextScale - 1f)) * 0.6f
                                            offsetX = (offsetX + pan.x).coerceIn(-maxOffsetX, maxOffsetX)
                                            offsetY = (offsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        }
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                        )
                    }
                }
            }

            // Top Viewer Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xD9101418))
                    .border(LikkhoHairlineBorder, Color(0xFF2B3138), RectangleShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF1A1F24))
                        .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Close viewer",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { "Private Photo" },
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (positionLabel.isNotBlank()) append(positionLabel)
                        if (item.fileSizeBytes > 0L) {
                            if (isNotEmpty()) append(" · ")
                            append(formatSecretMediaSize(item.fileSizeBytes))
                        }
                    }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = Color(0xFF9AA0A6)
                        )
                    }
                }

                ViewerIconAction(
                    icon = Icons.Outlined.PushPin,
                    contentDescription = "Pin",
                    tint = if (item.pinned) colors.accent else Color.White,
                    onClick = onTogglePin
                )
                ViewerIconAction(
                    icon = Icons.Outlined.Edit,
                    contentDescription = "Rename",
                    tint = Color.White,
                    onClick = onRename
                )
                ViewerIconAction(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete",
                    tint = colors.crimson,
                    onClick = onDelete
                )
            }

            // Bottom Prev/Next + Zoom Reset Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0xD9101418))
                    .border(LikkhoHairlineBorder, Color(0xFF2B3138), RectangleShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .background(Color(0xFF1A1F24))
                            .border(
                                LikkhoHairlineBorder,
                                if (hasPrevious) Color(0xFF4A515A) else Color(0xFF252A30),
                                RectangleShape
                            )
                            .clickable(enabled = hasPrevious) { onPrevious() }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Previous",
                            tint = if (hasPrevious) Color.White else Color(0xFF555B63),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Prev",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = if (hasPrevious) Color.White else Color(0xFF555B63)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .background(Color(0xFF1A1F24))
                            .border(
                                LikkhoHairlineBorder,
                                if (hasNext) Color(0xFF4A515A) else Color(0xFF252A30),
                                RectangleShape
                            )
                            .clickable(enabled = hasNext) { onNext() }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Next",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = if (hasNext) Color.White else Color(0xFF555B63)
                        )
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Next",
                            tint = if (hasNext) Color.White else Color(0xFF555B63),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = String.format(Locale.US, "%.1fx · Reset", scale),
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 10.sp,
                    color = Color.White,
                    modifier = Modifier
                        .background(Color(0xFF1A1F24))
                        .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
                        .clickable {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            }

            // Render active Rename / Delete dialog inside this Dialog window above the viewer
            overlayDialog()
        }
    }
}

@Composable
private fun SecretFullScreenVideoPlayer(
    item: SecretVaultMediaItem,
    file: File?,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    overlayDialog: @Composable () -> Unit = {}
) {
    val colors = LikkhoTheme.colors
    val videoKey = "${item.id}:${file?.absolutePath.orEmpty()}"
    var mediaPlayerRef by remember(videoKey) { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember(videoKey) { mutableStateOf<Surface?>(null) }
    var isPrepared by remember(videoKey) { mutableStateOf(false) }
    var isPlaying by remember(videoKey) { mutableStateOf(false) }
    var isMuted by remember(videoKey) { mutableStateOf(false) }
    var durationMs by remember(videoKey) { mutableLongStateOf(item.durationMs.coerceAtLeast(0L)) }
    var positionMs by remember(videoKey) { mutableLongStateOf(0L) }
    var videoWidth by remember(videoKey) { mutableIntStateOf(0) }
    var videoHeight by remember(videoKey) { mutableIntStateOf(0) }
    var showOverlay by remember(videoKey) { mutableStateOf(true) }
    var videoError by remember(videoKey) { mutableStateOf<String?>(null) }

    val overlayInteraction = remember { MutableInteractionSource() }
    val chromeInteraction = remember { MutableInteractionSource() }

    DisposableEffect(videoKey) {
        val targetFile = file
        val mp = if (targetFile != null && targetFile.exists()) MediaPlayer() else null
        mediaPlayerRef = mp
        if (mp != null && targetFile != null) {
            runCatching {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                mp.setDataSource(targetFile.absolutePath)
                activeSurface?.let { surf ->
                    if (surf.isValid) mp.setSurface(surf)
                }
                mp.setOnVideoSizeChangedListener { _, w, h ->
                    if (w > 0 && h > 0) {
                        videoWidth = w
                        videoHeight = h
                    }
                }
                mp.setOnPreparedListener { player ->
                    isPrepared = true
                    runCatching {
                        if (player.videoWidth > 0 && player.videoHeight > 0) {
                            videoWidth = player.videoWidth
                            videoHeight = player.videoHeight
                        }
                        player.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                        val dur = player.duration.toLong()
                        if (dur > 0L) durationMs = dur
                        activeSurface?.let { surf ->
                            if (surf.isValid) player.setSurface(surf)
                        }
                        player.start()
                        isPlaying = true
                    }
                }
                mp.setOnCompletionListener {
                    isPlaying = false
                    positionMs = durationMs
                }
                mp.setOnErrorListener { _, _, _ ->
                    videoError = "Unable to play this video format."
                    isPlaying = false
                    isPrepared = false
                    true
                }
                mp.prepareAsync()
            }.onFailure { err ->
                videoError = err.message?.takeIf { it.isNotBlank() } ?: "Unable to open video file."
                isPrepared = false
                isPlaying = false
            }
        }

        onDispose {
            val activePlayer = mediaPlayerRef
            mediaPlayerRef = null
            isPlaying = false
            isPrepared = false
            if (activePlayer != null) {
                runCatching { activePlayer.setSurface(null) }
                runCatching { if (activePlayer.isPlaying) activePlayer.stop() }
                runCatching { activePlayer.reset() }
                runCatching { activePlayer.release() }
            }
            val surf = activeSurface
            activeSurface = null
            runCatching { surf?.release() }
        }
    }

    LaunchedEffect(videoKey, isPlaying, isPrepared) {
        while (isActive && isPlaying && isPrepared) {
            mediaPlayerRef?.let { mp ->
                runCatching {
                    positionMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                    if (durationMs <= 0L) {
                        val dur = mp.duration.toLong()
                        if (dur > 0L) durationMs = dur
                    }
                }
            }
            delay(250L)
        }
    }

    fun seekVideoTo(targetMs: Long) {
        val mp = mediaPlayerRef ?: return
        if (!isPrepared) return
        val clamped = targetMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        positionMs = clamped
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                mp.seekTo(clamped, MediaPlayer.SEEK_CLOSEST)
            } else {
                mp.seekTo(clamped.toInt())
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayerRef ?: return
        if (!isPrepared) return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                isPlaying = false
            } else {
                mp.start()
                isPlaying = true
            }
        }
    }

    fun toggleMute() {
        val nextMuted = !isMuted
        isMuted = nextMuted
        runCatching {
            mediaPlayerRef?.setVolume(if (nextMuted) 0f else 1f, if (nextMuted) 0f else 1f)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            val win = (dialogView.parent as? DialogWindowProvider)?.window
            win?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
            win?.setDimAmount(0f)
            @Suppress("DEPRECATION")
            win?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .clickable(
                        interactionSource = overlayInteraction,
                        indication = null
                    ) { showOverlay = !showOverlay }
            ) {
                if (file == null || !file.exists()) {
                    Text(
                        text = "Video file is missing from private vault.",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 13.sp,
                        color = Color(0xFF9AA0A6),
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    key(videoKey) {
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val ratio = if (videoWidth > 0 && videoHeight > 0) {
                                (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.1f, 10f)
                            } else {
                                16f / 9f
                            }
                            val containerRatio = if (maxHeight.value > 0f) {
                                maxWidth.value / maxHeight.value
                            } else {
                                1f
                            }
                            val videoModifier = if (ratio > containerRatio) {
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(ratio)
                            } else {
                                Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(ratio)
                            }

                            AndroidView(
                                factory = { ctx ->
                                    TextureView(ctx).apply {
                                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                            override fun onSurfaceTextureAvailable(
                                                st: SurfaceTexture,
                                                width: Int,
                                                height: Int
                                            ) {
                                                val surf = Surface(st)
                                                activeSurface?.let { old -> runCatching { old.release() } }
                                                activeSurface = surf
                                                runCatching { mediaPlayerRef?.setSurface(surf) }
                                            }

                                            override fun onSurfaceTextureSizeChanged(
                                                st: SurfaceTexture,
                                                width: Int,
                                                height: Int
                                            ) = Unit

                                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                                runCatching { mediaPlayerRef?.setSurface(null) }
                                                activeSurface?.let { old -> runCatching { old.release() } }
                                                activeSurface = null
                                                return true
                                            }

                                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                                        }
                                    }
                                },
                                modifier = videoModifier
                            )
                        }
                    }

                    if (!isPrepared && videoError == null) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(28.dp)
                                .align(Alignment.Center)
                        )
                    }
                }

                if (videoError != null) {
                    Text(
                        text = videoError.orEmpty(),
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 13.sp,
                        color = colors.crimson,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(Color(0xDD101418))
                            .border(LikkhoHairlineBorder, colors.crimson, RectangleShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }

                if (showOverlay) {
                    // Top Player Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .clickable(
                                interactionSource = chromeInteraction,
                                indication = null
                            ) {}
                            .background(Color(0xD9101418))
                            .border(LikkhoHairlineBorder, Color(0xFF2B3138), RectangleShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFF1A1F24))
                                .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Close player",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title.ifBlank { "Private Video" },
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.fileSizeBytes > 0L) {
                                Text(
                                    text = formatSecretMediaSize(item.fileSizeBytes),
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 10.sp,
                                    color = Color(0xFF9AA0A6)
                                )
                            }
                        }

                        ViewerIconAction(
                            icon = if (isMuted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = if (isMuted) colors.crimson else Color.White,
                            onClick = { toggleMute() }
                        )
                        ViewerIconAction(
                            icon = Icons.Outlined.PushPin,
                            contentDescription = "Pin",
                            tint = if (item.pinned) colors.accent else Color.White,
                            onClick = onTogglePin
                        )
                        ViewerIconAction(
                            icon = Icons.Outlined.Edit,
                            contentDescription = "Rename",
                            tint = Color.White,
                            onClick = onRename
                        )
                        ViewerIconAction(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete",
                            tint = colors.crimson,
                            onClick = onDelete
                        )
                    }

                    // Bottom Scrub & Playback Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .clickable(
                                interactionSource = chromeInteraction,
                                indication = null
                            ) {}
                            .background(Color(0xD9101418))
                            .border(LikkhoHairlineBorder, Color(0xFF2B3138), RectangleShape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val safeMax = durationMs.coerceAtLeast(1L)
                        Slider(
                            value = positionMs.coerceIn(0L, safeMax).toFloat(),
                            onValueChange = { target ->
                                seekVideoTo(target.toLong())
                            },
                            valueRange = 0f..safeMax.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = Color(0xFF3A4047)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(colors.accent)
                                        .clickable { togglePlayPause() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    text = "-10s",
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    modifier = Modifier
                                        .background(Color(0xFF1A1F24))
                                        .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
                                        .clickable {
                                            seekVideoTo((positionMs - 10_000L).coerceAtLeast(0L))
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                                Text(
                                    text = "+10s",
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    modifier = Modifier
                                        .background(Color(0xFF1A1F24))
                                        .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
                                        .clickable {
                                            seekVideoTo((positionMs + 10_000L).coerceAtMost(safeMax))
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }

                            Text(
                                text = "${formatMillisMmSs(positionMs)} / ${formatMillisMmSs(durationMs)}",
                                style = TextStyle(
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }

            // Render active Rename / Delete dialog inside this Dialog window above the video player
            overlayDialog()
        }
    }
}

@Composable
private fun ViewerIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .background(Color(0xFF1A1F24))
            .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SecretMediaRenameDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit
) {
    val colors = LikkhoTheme.colors
    var draftTitle by remember(initialTitle) { mutableStateOf(initialTitle) }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = "Rename Media",
        leadingIcon = Icons.Outlined.Edit,
        maxWidth = 380.dp,
        footer = {
            LikkhoDialogOutlineButton(text = "Cancel", onClick = onDismiss)
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save",
                enabled = draftTitle.trim().isNotEmpty(),
                onClick = { onConfirmRename(draftTitle.trim()) }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (draftTitle.isEmpty()) {
                Text(
                    text = "Title...",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    color = colors.muted
                )
            }
            BasicTextField(
                value = draftTitle,
                onValueChange = { draftTitle = it },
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
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Encrypted Text Notes / `.txt` / `.md` Vault Sub-Section inside Second Space (`Writing & Text`).
 * Data is stored encrypted at rest inside `secret_media.enc` (`AES-256-GCM`).
 */
@Composable
fun SecretEncryptedTextFilesSection(
    textItems: List<SecretVaultMediaItem>,
    searchQuery: String,
    repository: NativeVaultRepository,
    onItemsUpdated: (List<SecretVaultMediaItem>) -> Unit,
    onSystemPickerStateChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var isCreatingNote by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var viewingNote by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var pendingDeleteNote by remember { mutableStateOf<SecretVaultMediaItem?>(null) }

    LaunchedEffect(feedbackBanner) {
        if (feedbackBanner != null) {
            delay(2800L)
            feedbackBanner = null
        }
    }

    BackHandler(
        enabled = isCreatingNote || editingNote != null || viewingNote != null || pendingDeleteNote != null
    ) {
        when {
            pendingDeleteNote != null -> pendingDeleteNote = null
            editingNote != null || isCreatingNote -> {
                editingNote = null
                isCreatingNote = false
            }
            viewingNote != null -> viewingNote = null
        }
    }

    val textFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        onSystemPickerStateChanged(false)
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            var count = 0
            var latest = emptyList<SecretVaultMediaItem>()
            for (uri in uris) {
                val imported = withContext(Dispatchers.IO) {
                    repository.importSecretMediaFromUri(VaultMode.DECOY, uri, SecretMediaType.TEXT)
                }
                if (imported != null) {
                    latest = withContext(Dispatchers.IO) {
                        repository.upsertSecretMediaItem(VaultMode.DECOY, imported)
                    }
                    count++
                }
            }
            if (count > 0) {
                onItemsUpdated(latest)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                feedbackBanner = "Encrypted $count text ${if (count == 1) "file" else "files"} into Second Space."
            } else {
                feedbackBanner = "Could not import selected text file."
            }
        }
    }

    val filteredTextNotes = remember(textItems, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        textItems
            .filter { item ->
                if (q.isEmpty()) true
                else item.title.lowercase(Locale.getDefault()).contains(q) ||
                    item.fileName.lowercase(Locale.getDefault()).contains(q) ||
                    item.textContent.lowercase(Locale.getDefault()).contains(q)
            }
            .sortedWith(
                compareByDescending<SecretVaultMediaItem> { it.pinned }
                    .thenByDescending { maxOf(it.updatedAt, it.createdAt) }
            )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Action Bar: + Encrypted Text Note | Import .txt / .md
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .background(colors.accent)
                        .clickable { isCreatingNote = true }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NoteAdd,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+ Encrypted Note",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable {
                            onSystemPickerStateChanged(true)
                            runCatching {
                                textFilePickerLauncher.launch(arrayOf("text/plain", "text/markdown", "text/*"))
                            }.onFailure {
                                onSystemPickerStateChanged(false)
                                feedbackBanner = "Unable to open text file picker."
                            }
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Import .txt / .md",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.text
                    )
                }
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)

            if (filteredTextNotes.isEmpty()) {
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
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No Matching Text Files" else "Encrypted Long Notes & Text Files",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colors.text,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No encrypted text note matched \"$searchQuery\"."
                            } else {
                                "Store sensitive plain-text notes, drafts, or imported .txt/.md files encrypted with AES-256-GCM inside Second Space."
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = filteredTextNotes, key = { it.id }) { note ->
                        SecretEncryptedTextCard(
                            item = note,
                            onOpen = { viewingNote = note },
                            onEdit = { editingNote = note },
                            onCopy = {
                                if (note.textContent.isNotEmpty()) {
                                    clipboard.setText(AnnotatedString(note.textContent))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    feedbackBanner = "Copied text from \"${note.title}\"."
                                }
                            },
                            onTogglePin = {
                                val updated = note.copy(pinned = !note.pinned, updatedAt = System.currentTimeMillis())
                                scope.launch {
                                    val next = withContext(Dispatchers.IO) {
                                        repository.upsertSecretMediaItem(VaultMode.DECOY, updated)
                                    }
                                    onItemsUpdated(next)
                                }
                            },
                            onDelete = { pendingDeleteNote = note }
                        )
                    }
                }
            }
        }

        LikkhoFloatingToast(
            message = feedbackBanner,
            onDismiss = { feedbackBanner = null }
        )
    }

    // View Encrypted Text Note Dialog
    viewingNote?.let { activeNote ->
        LikkhoHairlineDialog(
            onDismissRequest = { viewingNote = null },
            title = activeNote.title.ifBlank { "Encrypted Note" },
            subtitle = "${activeNote.textContent.length} chars · AES-256-GCM",
            leadingIcon = Icons.Outlined.Lock,
            maxWidth = 520.dp,
            maxHeight = 640.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Copy",
                    onClick = {
                        clipboard.setText(AnnotatedString(activeNote.textContent))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        feedbackBanner = "Copied \"${activeNote.title}\"."
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogOutlineButton(
                    text = "Edit",
                    onClick = {
                        viewingNote = null
                        editingNote = activeNote
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Close",
                    onClick = { viewingNote = null }
                )
            }
        ) {
            Text(
                text = activeNote.textContent.ifBlank { "(Empty text note)" },
                fontFamily = LikkhoFontFamilies.Mono,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = colors.text
            )
        }
    }

    // Create / Edit Encrypted Text Note Dialog
    if (isCreatingNote || editingNote != null) {
        SecretTextNoteEditorDialog(
            initialItem = editingNote,
            onDismiss = {
                isCreatingNote = false
                editingNote = null
            },
            onSave = { savedItem ->
                val wasEditing = editingNote != null
                isCreatingNote = false
                editingNote = null
                scope.launch {
                    val refreshed = withContext(Dispatchers.IO) {
                        repository.upsertSecretMediaItem(VaultMode.DECOY, savedItem)
                    }
                    onItemsUpdated(refreshed)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    feedbackBanner = if (wasEditing) "Updated \"${savedItem.title}\"." else "Saved encrypted note \"${savedItem.title}\"."
                }
            }
        )
    }

    // Delete Text Note Dialog
    pendingDeleteNote?.let { target ->
        LikkhoHairlineDialog(
            onDismissRequest = { pendingDeleteNote = null },
            title = "Delete Text Note?",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson,
            titleColor = colors.crimson,
            maxWidth = 380.dp,
            footer = {
                LikkhoDialogOutlineButton(text = "Cancel", onClick = { pendingDeleteNote = null })
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Delete",
                    bgColor = colors.crimson,
                    onClick = {
                        val toDelete = target
                        pendingDeleteNote = null
                        scope.launch {
                            val remaining = withContext(Dispatchers.IO) {
                                repository.deleteSecretMediaItem(VaultMode.DECOY, toDelete.id, pruneFiles = false)
                            }
                            onItemsUpdated(remaining)
                            feedbackBanner = "Deleted \"${toDelete.title}\"."
                        }
                    }
                )
            }
        ) {
            Text(
                text = "Permanently delete \"${target.title.ifBlank { "Text Note" }}\" from Second Space?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }
}

@Composable
private fun SecretEncryptedTextCard(
    item: SecretVaultMediaItem,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
            .clickable { onOpen() }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                Box(
                    modifier = Modifier
                        .background(colors.accent.copy(alpha = 0.09f))
                        .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.45f), RectangleShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "AES-256 TEXT",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = colors.accent
                    )
                }
                if (item.fileName.isNotBlank()) {
                    Text(
                        text = item.fileName,
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(if (item.pinned) colors.accent.copy(alpha = 0.1f) else colors.bg)
                        .border(
                            LikkhoHairlineBorder,
                            if (item.pinned) colors.accent else colors.hairline,
                            RectangleShape
                        )
                        .clickable { onTogglePin() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "Pin",
                        tint = if (item.pinned) colors.accent else colors.muted,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.hairline, RectangleShape)
                        .clickable { onCopy() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy text",
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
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
                        contentDescription = "Edit",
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
                        contentDescription = "Delete",
                        tint = colors.crimson,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Text(
            text = item.title.ifBlank { "Untitled Text Note" },
            fontFamily = LikkhoFontFamilies.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (item.textContent.isNotBlank()) {
            Text(
                text = item.textContent.trim(),
                fontFamily = LikkhoFontFamilies.Mono,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = colors.muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        val epoch = item.updatedAt.takeIf { it > 0L } ?: item.createdAt
        Text(
            text = "${item.textContent.length} chars · ${formatSecretMediaSize(item.fileSizeBytes)} · ${formatShortSecretDate(epoch)}",
            style = TextStyle(
                fontFamily = LikkhoTheme.dateTimeFont,
                fontSize = 10.sp,
                color = colors.muted,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun SecretTextNoteEditorDialog(
    initialItem: SecretVaultMediaItem?,
    onDismiss: () -> Unit,
    onSave: (SecretVaultMediaItem) -> Unit
) {
    val colors = LikkhoTheme.colors
    var title by remember(initialItem?.id) { mutableStateOf(initialItem?.title.orEmpty()) }
    var body by remember(initialItem?.id) { mutableStateOf(initialItem?.textContent.orEmpty()) }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = if (initialItem == null) "New Encrypted Text Note" else "Edit Encrypted Text Note",
        leadingIcon = Icons.Outlined.Lock,
        maxWidth = 520.dp,
        maxHeight = 640.dp,
        footer = {
            LikkhoDialogOutlineButton(text = "Cancel", onClick = onDismiss)
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save Encrypted",
                enabled = title.trim().isNotEmpty() || body.trim().isNotEmpty(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val cleanTitle = title.trim().ifBlank { "Encrypted Note" }
                    val byteLen = body.toByteArray(Charsets.UTF_8).size.toLong()
                    val saved = SecretVaultMediaItem(
                        id = initialItem?.id ?: "${NativeVaultRepository.SECRET_MEDIA_ID_PREFIX}${now}_${UUID.randomUUID().toString().take(8)}",
                        title = cleanTitle,
                        mediaType = SecretMediaType.TEXT,
                        fileId = null,
                        thumbnailFileId = null,
                        fileName = initialItem?.fileName?.ifBlank { "$cleanTitle.txt" } ?: "$cleanTitle.txt",
                        mimeType = initialItem?.mimeType?.ifBlank { "text/plain" } ?: "text/plain",
                        fileSizeBytes = byteLen,
                        durationMs = 0L,
                        textContent = body,
                        isEncryptedText = true,
                        pinned = initialItem?.pinned ?: false,
                        createdAt = initialItem?.createdAt ?: now,
                        updatedAt = now
                    )
                    onSave(saved)
                }
            )
        }
    ) {
        Text(
            text = "TITLE",
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (title.isEmpty()) {
                Text(
                    text = "Title (e.g. Keys, Private Draft...)",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    color = colors.muted
                )
            }
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Text(
            text = "ENCRYPTED BODY",
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp, max = 340.dp)
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(10.dp)
        ) {
            if (body.isEmpty()) {
                Text(
                    text = "Write long text, codes, or sensitive notes encrypted with AndroidKeyStore AES-256-GCM...",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 12.sp,
                    color = colors.muted
                )
            }
            BasicTextField(
                value = body,
                onValueChange = { body = it },
                textStyle = TextStyle(
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}

private fun decodeOrientedSecretBitmap(file: File, maxDimension: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while (rawW / sample > maxDimension || rawH / sample > maxDimension) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val exifOrientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        if (matrix.isIdentity) {
            decoded
        } else {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        }
    } catch (_: Exception) {
        null
    }
}

private fun formatMillisMmSs(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun formatSecretMediaSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun formatShortSecretDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(epochMs))
}
