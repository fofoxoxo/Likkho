package com.likkho.diary.nativeapp.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.text.HtmlCompat
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.export.NativeExportFormat
import com.likkho.diary.nativeapp.media.NativeMediaEngine
import com.likkho.diary.nativeapp.model.DiaryLog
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private sealed interface SecretWritingFeedItem {
    val stableKey: String
    val sortPinned: Boolean
    val sortEpoch: Long

    data class Reflection(val log: DiaryLog) : SecretWritingFeedItem {
        override val stableKey: String = "log_${log.id}"
        override val sortPinned: Boolean = log.pinned
        override val sortEpoch: Long = maxOf(log.updatedAt, log.createdAt)
    }

    data class EncryptedText(val item: SecretVaultMediaItem) : SecretWritingFeedItem {
        override val stableKey: String = "txt_${item.id}"
        override val sortPinned: Boolean = item.pinned
        override val sortEpoch: Long = maxOf(item.updatedAt, item.createdAt)
    }
}

private enum class SecretEntryUnlockAction {
    OPEN,
    SHARE,
    EXPORT,
    DELETE
}

private data class SecretEntryUnlockRequest(
    val log: DiaryLog,
    val action: SecretEntryUnlockAction
)

private enum class SecretTextUnlockAction {
    OPEN,
    OPEN_EXTERNAL,
    EDIT,
    COPY,
    MANAGE_PIN,
    DELETE
}

private data class SecretTextUnlockRequest(
    val item: SecretVaultMediaItem,
    val action: SecretTextUnlockAction
)

private data class SecretExportFormatMeta(
    val format: NativeExportFormat,
    val label: String,
    val desc: String
)

private val SECRET_EXPORT_FORMATS = listOf(
    SecretExportFormatMeta(NativeExportFormat.TXT, ".txt", "Plain Text Document"),
    SecretExportFormatMeta(NativeExportFormat.MD, ".md", "Markdown Document"),
    SecretExportFormatMeta(NativeExportFormat.PDF, ".pdf", "PDF Printable Document"),
    SecretExportFormatMeta(NativeExportFormat.RTF, ".rtf", "Rich Text Format"),
    SecretExportFormatMeta(NativeExportFormat.HTML, ".html", "Web Page Archive"),
    SecretExportFormatMeta(NativeExportFormat.JSON, ".json", "Structured JSON Data"),
    SecretExportFormatMeta(NativeExportFormat.CSV, ".csv", "Comma-Separated Values"),
    SecretExportFormatMeta(NativeExportFormat.TSV, ".tsv", "Tab-Separated Values"),
    SecretExportFormatMeta(NativeExportFormat.XML, ".xml", "Extensible Markup Language")
)

/**
 * Pure Native Compose Second Space Screen (`VaultMode.DECOY`).
 *
 * Unified Secret Writing workspace:
 * - Directly below the "Secret Writing" header sits a unified chronological/pinned feed of
 *   Secret Reflections (`DiaryLog`) and Encrypted Text / Imported Code Documents (`AES-256-GCM`).
 * - Floating bottom-right `Import` (any text or source code file) + `Write` (new reflection) actions.
 */
@Composable
fun SecretWritingScreen(
    logs: List<DiaryLog>,
    secretMediaItems: List<SecretVaultMediaItem> = emptyList(),
    legacyPrimaryLogsCount: Int = 0,
    repository: NativeVaultRepository,
    mediaEngine: NativeMediaEngine,
    isLoadingLogs: Boolean = false,
    statusBanner: String? = null,
    processingBanner: String? = null,
    onDismissStatusBanner: () -> Unit = {},
    onMigrateLegacyPrimaryLogs: () -> Unit = {},
    onSecretMediaItemsUpdated: (List<SecretVaultMediaItem>) -> Unit = {},
    onSystemPickerStateChanged: (Boolean) -> Unit = {},
    onLockApp: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateEntry: () -> Unit,
    onOpenEntry: (DiaryLog) -> Unit,
    onOpenTextDocument: (SecretVaultMediaItem) -> Unit = {},
    onEditTextDocument: (SecretVaultMediaItem) -> Unit = {},
    onTogglePin: (DiaryLog) -> Unit,
    onShareLikkho: (DiaryLog) -> Unit,
    onExportEntry: (DiaryLog, NativeExportFormat) -> Unit,
    onDeleteEntry: (DiaryLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isBusy = !processingBanner.isNullOrBlank()

    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var openMenuKey by remember { mutableStateOf<String?>(null) }

    var pendingUnlockRequest by remember { mutableStateOf<SecretEntryUnlockRequest?>(null) }
    var pendingTextUnlockRequest by remember { mutableStateOf<SecretTextUnlockRequest?>(null) }
    var pinManageTextDoc by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var pendingDeleteLog by remember { mutableStateOf<DiaryLog?>(null) }
    var exportingLog by remember { mutableStateOf<DiaryLog?>(null) }
    var showMigrateLegacyDialog by remember { mutableStateOf(false) }

    var pendingDeleteTextDoc by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var viewingSecretFileItem by remember { mutableStateOf<SecretVaultMediaItem?>(null) }
    var localToastMessage by remember { mutableStateOf<String?>(null) }
    var isImportingFiles by remember { mutableStateOf(false) }

    LaunchedEffect(localToastMessage) {
        if (localToastMessage != null) {
            delay(2800L)
            localToastMessage = null
        }
    }

    fun openSecretFileWithOs(item: SecretVaultMediaItem) {
        val fId = item.fileId ?: run {
            localToastMessage = "File data not found."
            return
        }
        scope.launch {
            val viewIntentRes = withContext(Dispatchers.IO) {
                runCatching {
                    cleanupSharedDocsCache(context)
                    val source = repository.resolveSecretMediaFile(VaultMode.DECOY, fId)
                        ?: error("Document file not found in vault.")
                    val safeName = sanitizeShareFileName(
                        item.fileName.ifBlank { source.name },
                        source.extension.ifBlank { "bin" }
                    )
                    val cacheDir = File(context.cacheDir, SHARED_DOCS_CACHE_DIR).apply {
                        if (!exists()) mkdirs()
                    }
                    val tempFile = File(cacheDir, safeName)
                    source.inputStream().use { inp ->
                        tempFile.outputStream().use { out -> inp.copyTo(out, 32_768) }
                    }
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        tempFile,
                        safeName
                    )
                    val resolvedMime = item.mimeType
                        .takeIf { it.isNotBlank() && it != "application/octet-stream" }
                        ?: inferMimeType(safeName)
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, resolvedMime)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    Intent.createChooser(viewIntent, "Open ${item.title.ifBlank { "document" }} with")
                        .apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                }
            }
            viewIntentRes.onSuccess { chooser ->
                onSystemPickerStateChanged(true)
                runCatching { context.startActivity(chooser) }
                    .onFailure {
                        onSystemPickerStateChanged(false)
                        localToastMessage = "No app available on this device to open this file."
                    }
            }.onFailure { err ->
                localToastMessage = "Unable to open file: ${err.message}"
            }
        }
    }

    fun openSecretDocumentSmart(item: SecretVaultMediaItem) {
        if (item.mediaType == SecretMediaType.TEXT) {
            onOpenTextDocument(item)
        } else if (secretViewerKind(item) != SecretBuiltInViewerKind.NONE) {
            viewingSecretFileItem = item
        } else {
            openSecretFileWithOs(item)
        }
    }

    val textFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        onSystemPickerStateChanged(false)
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isImportingFiles = true
            try {
                var importedCount = 0
                var failedCount = 0
                var latest = secretMediaItems
                for (uri in uris) {
                    val imported = withContext(Dispatchers.IO) {
                        repository.importSecretMediaFromUri(
                            mode = VaultMode.DECOY,
                            uri = uri,
                            mediaTypeHint = null,
                            preferTextIfReadable = true
                        )
                    }
                    if (imported != null) {
                        latest = withContext(Dispatchers.IO) {
                            repository.upsertSecretMediaItem(VaultMode.DECOY, imported)
                        }
                        importedCount++
                    } else {
                        failedCount++
                    }
                }
                if (importedCount > 0) {
                    onSecretMediaItemsUpdated(latest)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    localToastMessage = if (failedCount > 0) {
                        "Imported $importedCount ${if (importedCount == 1) "document" else "documents"} ($failedCount failed)."
                    } else {
                        "Imported $importedCount ${if (importedCount == 1) "document" else "documents"} into Secret Writing."
                    }
                } else {
                    localToastMessage = "Could not import selected document."
                }
            } finally {
                isImportingFiles = false
            }
        }
    }

    val encryptedTextItems = remember(secretMediaItems) {
        secretMediaItems
    }

    BackHandler(
        enabled = viewingSecretFileItem != null ||
            openMenuKey != null ||
            pendingUnlockRequest != null ||
            pendingTextUnlockRequest != null ||
            pinManageTextDoc != null ||
            pendingDeleteLog != null ||
            exportingLog != null ||
            showMigrateLegacyDialog ||
            pendingDeleteTextDoc != null ||
            isSearchOpen
    ) {
        when {
            viewingSecretFileItem != null -> viewingSecretFileItem = null
            openMenuKey != null -> openMenuKey = null
            pendingUnlockRequest != null -> pendingUnlockRequest = null
            pendingTextUnlockRequest != null -> pendingTextUnlockRequest = null
            pinManageTextDoc != null -> pinManageTextDoc = null
            pendingDeleteLog != null -> pendingDeleteLog = null
            exportingLog != null -> exportingLog = null
            showMigrateLegacyDialog -> showMigrateLegacyDialog = false
            pendingDeleteTextDoc != null -> pendingDeleteTextDoc = null
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
        }
    }

    val unifiedFeedItems = remember(logs, encryptedTextItems, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        val reflectionFeed = logs
            .filter { log ->
                if (q.isEmpty()) true
                else {
                    val isLocked = !log.diaryLockPin.isNullOrEmpty()
                    log.heading.lowercase(Locale.getDefault()).contains(q) ||
                        log.dateStamp.lowercase(Locale.getDefault()).contains(q) ||
                        (log.updatedDateStamp ?: "").lowercase(Locale.getDefault()).contains(q) ||
                        (!isLocked && (
                            log.plainPreview.lowercase(Locale.getDefault()).contains(q) ||
                                extractReadablePreviewText(log).lowercase(Locale.getDefault()).contains(q)
                            ))
                }
            }
            .map { SecretWritingFeedItem.Reflection(it) }

        val textDocFeed = encryptedTextItems
            .filter { item ->
                if (q.isEmpty()) true
                else {
                    val isLocked = !item.lockPin.isNullOrEmpty()
                    item.title.lowercase(Locale.getDefault()).contains(q) ||
                        item.fileName.lowercase(Locale.getDefault()).contains(q) ||
                        (!isLocked && item.textContent.lowercase(Locale.getDefault()).contains(q))
                }
            }
            .map { SecretWritingFeedItem.EncryptedText(it) }

        (reflectionFeed + textDocFeed).sortedWith(
            compareByDescending<SecretWritingFeedItem> { it.sortPinned }
                .thenByDescending { it.sortEpoch }
        )
    }

    val activeToast = localToastMessage ?: statusBanner

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecretWritingHeaderBar(
                isSearchOpen = isSearchOpen,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onOpenSearch = { isSearchOpen = true },
                onCloseSearch = {
                    isSearchOpen = false
                    searchQuery = ""
                },
                onLockApp = onLockApp,
                onOpenSettings = onOpenSettings
            )

            // Processing Banner (Backup / Export / Import)
            val activeProcessing = processingBanner ?: if (isImportingFiles) "Importing documents into Secret Writing..." else null
            if (!activeProcessing.isNullOrBlank()) {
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
                        text = activeProcessing,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.text,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (unifiedFeedItems.isEmpty()) {
                if (isLoadingLogs) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (legacyPrimaryLogsCount > 0 && searchQuery.isBlank()) {
                            LegacyDiariesMoveBanner(
                                count = legacyPrimaryLogsCount,
                                onMoveClick = { showMigrateLegacyDialog = true }
                            )
                        }
                        SecretWritingEmptyState(
                            hasSearchQuery = searchQuery.trim().isNotEmpty(),
                            searchQuery = searchQuery
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    if (legacyPrimaryLogsCount > 0 && searchQuery.isBlank()) {
                        item(key = "legacy_migration_banner") {
                            LegacyDiariesMoveBanner(
                                count = legacyPrimaryLogsCount,
                                onMoveClick = { showMigrateLegacyDialog = true }
                            )
                        }
                    }

                    items(
                        items = unifiedFeedItems,
                        key = { it.stableKey }
                    ) { entry ->
                        when (entry) {
                            is SecretWritingFeedItem.Reflection -> {
                                val log = entry.log
                                SecretEntryRow(
                                    log = log,
                                    mediaEngine = mediaEngine,
                                    isMenuOpen = openMenuKey == entry.stableKey,
                                    isBusy = isBusy,
                                    onRowClick = {
                                        if (!log.diaryLockPin.isNullOrEmpty()) {
                                            pendingUnlockRequest = SecretEntryUnlockRequest(
                                                log = log,
                                                action = SecretEntryUnlockAction.OPEN
                                            )
                                        } else {
                                            onOpenEntry(log)
                                        }
                                    },
                                    onToggleMenu = {
                                        openMenuKey = if (openMenuKey == entry.stableKey) null else entry.stableKey
                                    },
                                    onDismissMenu = {
                                        if (openMenuKey == entry.stableKey) openMenuKey = null
                                    },
                                    onTogglePin = {
                                        openMenuKey = null
                                        onTogglePin(log)
                                    },
                                    onShare = {
                                        openMenuKey = null
                                        if (!log.diaryLockPin.isNullOrEmpty()) {
                                            pendingUnlockRequest = SecretEntryUnlockRequest(
                                                log = log,
                                                action = SecretEntryUnlockAction.SHARE
                                            )
                                        } else {
                                            onShareLikkho(log)
                                        }
                                    },
                                    onExport = {
                                        openMenuKey = null
                                        if (!log.diaryLockPin.isNullOrEmpty()) {
                                            pendingUnlockRequest = SecretEntryUnlockRequest(
                                                log = log,
                                                action = SecretEntryUnlockAction.EXPORT
                                            )
                                        } else {
                                            exportingLog = log
                                        }
                                    },
                                    onDelete = {
                                        openMenuKey = null
                                        if (!log.diaryLockPin.isNullOrEmpty()) {
                                            pendingUnlockRequest = SecretEntryUnlockRequest(
                                                log = log,
                                                action = SecretEntryUnlockAction.DELETE
                                            )
                                        } else {
                                            pendingDeleteLog = log
                                        }
                                    }
                                )
                            }

                            is SecretWritingFeedItem.EncryptedText -> {
                                val doc = entry.item
                                val isLockedDoc = !doc.lockPin.isNullOrEmpty()
                                SecretEncryptedTextRow(
                                    item = doc,
                                    isMenuOpen = openMenuKey == entry.stableKey,
                                    onRowClick = {
                                        if (isLockedDoc) {
                                            pendingTextUnlockRequest = SecretTextUnlockRequest(
                                                item = doc,
                                                action = SecretTextUnlockAction.OPEN
                                            )
                                        } else {
                                            openSecretDocumentSmart(doc)
                                        }
                                    },
                                    onOpenExternal = {
                                        openMenuKey = null
                                        if (isLockedDoc) {
                                            pendingTextUnlockRequest = SecretTextUnlockRequest(
                                                item = doc,
                                                action = SecretTextUnlockAction.OPEN_EXTERNAL
                                            )
                                        } else {
                                            openSecretFileWithOs(doc)
                                        }
                                    },
                                    onToggleMenu = {
                                        openMenuKey = if (openMenuKey == entry.stableKey) null else entry.stableKey
                                    },
                                    onDismissMenu = {
                                        if (openMenuKey == entry.stableKey) openMenuKey = null
                                    },
                                    onCopy = {
                                        openMenuKey = null
                                        if (isLockedDoc) {
                                            pendingTextUnlockRequest = SecretTextUnlockRequest(
                                                item = doc,
                                                action = SecretTextUnlockAction.COPY
                                            )
                                        } else if (doc.textContent.isNotEmpty()) {
                                            clipboard.setText(AnnotatedString(doc.textContent))
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            localToastMessage = "Copied \"${doc.title.ifBlank { "Text" }}\"."
                                        } else {
                                            localToastMessage = "Document is empty."
                                        }
                                    },
                                    onEdit = {
                                        openMenuKey = null
                                        if (isLockedDoc) {
                                            pendingTextUnlockRequest = SecretTextUnlockRequest(
                                                item = doc,
                                                action = SecretTextUnlockAction.EDIT
                                            )
                                        } else {
                                            onEditTextDocument(doc)
                                        }
                                    },
                                    onManagePin = {
                                        openMenuKey = null
                                        if (isLockedDoc) {
                                            pendingTextUnlockRequest = SecretTextUnlockRequest(
                                                item = doc,
                                                action = SecretTextUnlockAction.MANAGE_PIN
                                            )
                                        } else {
                                            pinManageTextDoc = doc
                                        }
                                    },
                                    onTogglePin = {
                                        openMenuKey = null
                                        val updated = doc.copy(
                                            pinned = !doc.pinned,
                                            updatedAt = System.currentTimeMillis()
                                        )
                                        scope.launch {
                                            val refreshed = withContext(Dispatchers.IO) {
                                                repository.upsertSecretMediaItem(VaultMode.DECOY, updated)
                                            }
                                            onSecretMediaItemsUpdated(refreshed)
                                        }
                                    },
                                    onDelete = {
                                        openMenuKey = null
                                        if (isLockedDoc) {
                                            pendingTextUnlockRequest = SecretTextUnlockRequest(
                                                item = doc,
                                                action = SecretTextUnlockAction.DELETE
                                            )
                                        } else {
                                            pendingDeleteTextDoc = doc
                                        }
                                    }
                                )
                            }
                        }
                        HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                    }
                }
            }
        }

        LikkhoFloatingToast(
            message = activeToast,
            bottomPadding = 86.dp,
            onDismiss = {
                localToastMessage = null
                onDismissStatusBanner()
            }
        )

        // Floating Bottom-Right Actions: Import (any text/code) + Write (reflection)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .height(50.dp)
                    .shadow(6.dp, RectangleShape)
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable(enabled = !isImportingFiles) {
                        onSystemPickerStateChanged(true)
                        runCatching {
                            textFilePickerLauncher.launch(arrayOf("*/*"))
                        }.onFailure {
                            onSystemPickerStateChanged(false)
                            localToastMessage = "Unable to open file picker."
                        }
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = "Import text or code file",
                    tint = colors.accent,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "Import",
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.text
                )
            }

            Row(
                modifier = Modifier
                    .height(50.dp)
                    .shadow(6.dp, RectangleShape)
                    .background(colors.accent)
                    .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                    .clickable { onCreateEntry() }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = "Write new thought",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Write",
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White
                )
            }
        }

        viewingSecretFileItem?.let { activeFile ->
            SecretFileViewerOverlay(
                item = activeFile,
                repository = repository,
                onOpenExternal = { openSecretFileWithOs(activeFile) },
                onDismiss = { viewingSecretFileItem = null }
            )
        }
    }

    pendingUnlockRequest?.let { req ->
        SecretPinUnlockDialog(
            title = "Unlock \"${req.log.heading.ifBlank { "Entry" }}\"",
            expectedPin = req.log.diaryLockPin.orEmpty(),
            pinLabel = "Enter Entry PIN",
            repository = repository,
            onDismiss = { pendingUnlockRequest = null },
            onUnlocked = {
                pendingUnlockRequest = null
                when (req.action) {
                    SecretEntryUnlockAction.OPEN -> onOpenEntry(req.log)
                    SecretEntryUnlockAction.SHARE -> onShareLikkho(req.log)
                    SecretEntryUnlockAction.EXPORT -> exportingLog = req.log
                    SecretEntryUnlockAction.DELETE -> pendingDeleteLog = req.log
                }
            }
        )
    }

    pendingTextUnlockRequest?.let { req ->
        SecretPinUnlockDialog(
            title = "Unlock \"${req.item.title.ifBlank { "Document" }}\"",
            expectedPin = req.item.lockPin.orEmpty(),
            pinLabel = "Enter Document PIN",
            repository = repository,
            onDismiss = { pendingTextUnlockRequest = null },
            onUnlocked = {
                pendingTextUnlockRequest = null
                when (req.action) {
                    SecretTextUnlockAction.OPEN -> openSecretDocumentSmart(req.item)
                    SecretTextUnlockAction.OPEN_EXTERNAL -> openSecretFileWithOs(req.item)
                    SecretTextUnlockAction.EDIT -> onEditTextDocument(req.item)
                    SecretTextUnlockAction.COPY -> {
                        if (req.item.textContent.isNotEmpty()) {
                            clipboard.setText(AnnotatedString(req.item.textContent))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            localToastMessage = "Copied \"${req.item.title.ifBlank { "Text" }}\"."
                        } else {
                            localToastMessage = "Document is empty."
                        }
                    }
                    SecretTextUnlockAction.MANAGE_PIN -> pinManageTextDoc = req.item
                    SecretTextUnlockAction.DELETE -> pendingDeleteTextDoc = req.item
                }
            }
        )
    }

    pinManageTextDoc?.let { targetDoc ->
        EntryLockPinDialog(
            currentPin = targetDoc.lockPin,
            subjectLabel = "Document",
            onSavePin = { nextPin ->
                pinManageTextDoc = null
                val updated = targetDoc.copy(
                    lockPin = nextPin?.takeIf { it.isNotBlank() },
                    updatedAt = System.currentTimeMillis()
                )
                scope.launch {
                    val refreshed = withContext(Dispatchers.IO) {
                        repository.upsertSecretMediaItem(VaultMode.DECOY, updated)
                    }
                    onSecretMediaItemsUpdated(refreshed)
                    localToastMessage = if (nextPin.isNullOrBlank()) {
                        "Document lock removed."
                    } else {
                        "Document lock PIN saved."
                    }
                }
            },
            onDismiss = { pinManageTextDoc = null }
        )
    }

    pendingDeleteLog?.let { targetLog ->
        SecretDeleteConfirmDialog(
            log = targetLog,
            onDismiss = { pendingDeleteLog = null },
            onConfirmDelete = {
                pendingDeleteLog = null
                onDeleteEntry(targetLog)
            }
        )
    }

    exportingLog?.let { targetLog ->
        SecretExportFormatDialog(
            log = targetLog,
            onDismiss = { exportingLog = null },
            onSelectFormat = { fmt ->
                exportingLog = null
                onExportEntry(targetLog, fmt)
            }
        )
    }

    pendingDeleteTextDoc?.let { targetDoc ->
        LikkhoHairlineDialog(
            onDismissRequest = { pendingDeleteTextDoc = null },
            title = "Delete Document?",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson,
            titleColor = colors.crimson,
            maxWidth = 380.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { pendingDeleteTextDoc = null }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Delete",
                    bgColor = colors.crimson,
                    leadingIcon = Icons.Outlined.DeleteOutline,
                    onClick = {
                        val toDelete = targetDoc
                        pendingDeleteTextDoc = null
                        scope.launch {
                            val remaining = withContext(Dispatchers.IO) {
                                repository.deleteSecretMediaItem(
                                    VaultMode.DECOY,
                                    toDelete.id,
                                    pruneFiles = toDelete.mediaType != SecretMediaType.TEXT
                                )
                            }
                            onSecretMediaItemsUpdated(remaining)
                            localToastMessage = "Deleted \"${toDelete.title.ifBlank { "Document" }}\"."
                        }
                    }
                )
            }
        ) {
            Text(
                text = "Are you sure you want to permanently delete \"${targetDoc.title.ifBlank { "Document" }}\" from Secret Writing?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }

    if (showMigrateLegacyDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { showMigrateLegacyDialog = false },
            title = "Move Legacy Diaries?",
            subtitle = "ONE-TIME SECURE MIGRATION",
            leadingIcon = Icons.Outlined.DriveFileMove,
            maxWidth = 410.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Later",
                    onClick = { showMigrateLegacyDialog = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Move $legacyPrimaryLogsCount Entries",
                    onClick = {
                        showMigrateLegacyDialog = false
                        onMigrateLegacyPrimaryLogs()
                    }
                )
            }
        ) {
            Text(
                text = "$legacyPrimaryLogsCount older diary ${if (legacyPrimaryLogsCount == 1) "entry was" else "entries were"} found in standard storage from an earlier version.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
            Text(
                text = "Moving them here places all your private diaries strictly inside Secret Writing with their original formatting, photos, audio recordings, and locks intact, while removing them from Everyday storage.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.muted
            )
        }
    }
}

@Composable
private fun LegacyDiariesMoveBanner(
    count: Int,
    onMoveClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .background(colors.surface)
            .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.65f), RectangleShape)
            .clickable { onMoveClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(colors.accent.copy(alpha = 0.1f))
                .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.4f), RectangleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.DriveFileMove,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Found $count Legacy ${if (count == 1) "Diary" else "Diaries"}",
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.text
            )
            Text(
                text = "Tap to safely import them into Secret Writing",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 11.sp,
                color = colors.muted
            )
        }
        Box(
            modifier = Modifier
                .background(colors.accent)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Move",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun SecretWritingHeaderBar(
    isSearchOpen: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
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

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(colors.surface)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isSearchOpen) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.accent, RectangleShape)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search logs & documents...",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                color = colors.muted
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                color = colors.text
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Search
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onCloseSearch() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close search",
                            tint = colors.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Secret Writing",
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isSearchOpen) {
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
                            contentDescription = "Search entries",
                            tint = colors.text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { onLockApp() }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Lock Vault",
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Lock",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = colors.text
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
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.border)
    }
}

@Composable
private fun SecretWritingEmptyState(
    hasSearchQuery: Boolean,
    searchQuery: String
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MenuBook,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasSearchQuery) "No Matching Entries" else "Quiet Pages",
            fontFamily = LikkhoFontFamilies.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = colors.text,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasSearchQuery) {
                "No reflection or document contains \"$searchQuery\"."
            } else {
                "Tap Write for private reflections, or Import to store any text or code file encrypted."
            },
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.muted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SecretEntryRow(
    log: DiaryLog,
    mediaEngine: NativeMediaEngine,
    isMenuOpen: Boolean,
    isBusy: Boolean,
    onRowClick: () -> Unit,
    onToggleMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val isLockedEntry = !log.diaryLockPin.isNullOrEmpty()
    val thumbRef = remember(log.pfpDataUrl, log.canvasImages) {
        log.pfpDataUrl?.takeIf { it.isNotBlank() }
            ?: log.canvasImages.firstOrNull { it.dataUrl.isNotBlank() }?.dataUrl
    }

    val thumbBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = thumbRef) {
        value = withContext(Dispatchers.IO) {
            decodeSecretThumbnailBitmap(mediaEngine, thumbRef)
        }
    }

    val previewText = remember(log.id, isLockedEntry, log.plainPreview, log.contentHtml) {
        if (isLockedEntry) "" else extractReadablePreviewText(log)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1:1 Editorial Thumbnail / Monograph Fallback
        Box(
            modifier = Modifier
                .size(50.dp)
                .background(if (thumbBitmap != null) colors.surface else colors.bg)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape),
            contentAlignment = Alignment.Center
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap!!,
                    contentDescription = log.heading,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = log.heading.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "L",
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = colors.muted,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (log.pinned) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "Pinned",
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isLockedEntry) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Locked",
                        tint = colors.crimson,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = log.heading.ifBlank { "Untitled Reflection" },
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isLockedEntry) {
                Text(
                    text = "Locked with entry PIN",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 11.sp,
                    color = colors.crimson.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            } else if (previewText.isNotEmpty()) {
                Text(
                    text = previewText,
                    fontFamily = LikkhoFontFamilies.Prose,
                    fontSize = 13.sp,
                    color = colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val createdDate = log.dateStamp.ifBlank { formatSecretShortDate(log.createdAt) }
            val createdTime = log.timeStamp.ifBlank { formatSecretShortTime(log.createdAt) }
            val modifiedEpoch = if (log.updatedAt > 0L) log.updatedAt else log.createdAt
            val modifiedDate = log.updatedDateStamp?.takeIf { it.isNotBlank() } ?: formatSecretShortDate(modifiedEpoch)
            val modifiedTime = log.updatedTimeStamp?.takeIf { it.isNotBlank() } ?: formatSecretShortTime(modifiedEpoch)
            val showModified = log.updatedAt > log.createdAt + 60_000L

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (showModified) "$modifiedDate · $modifiedTime" else "$createdDate · $createdTime",
                    style = TextStyle(
                        fontFamily = LikkhoTheme.dateTimeFont,
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!isLockedEntry && log.canvasImages.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${log.canvasImages.size}",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.accent
                        )
                    }
                }

                if (!isLockedEntry && log.audioAttachments.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${log.audioAttachments.size}",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.accent
                        )
                    }
                }
            }
        }

        // 3-Dots Dropdown Menu
        Box {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clickable { onToggleMenu() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Entry options",
                    tint = colors.muted,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = isMenuOpen,
                onDismissRequest = onDismissMenu,
                shape = RectangleShape,
                containerColor = colors.bg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(LikkhoHairlineBorder, colors.border),
                modifier = Modifier.widthIn(min = 176.dp)
            ) {
                DropdownMenuItem(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(40.dp),
                    text = {
                        Text(
                            text = if (log.pinned) "Unpin from Top" else "Pin to Top",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = onTogglePin
                )
                HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                DropdownMenuItem(
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(40.dp),
                    text = {
                        Text(
                            text = "Share (.likkho)",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = onShare
                )
                HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                DropdownMenuItem(
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(40.dp),
                    text = {
                        Text(
                            text = if (isBusy) "Exporting..." else "Export",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = onExport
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
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun SecretEncryptedTextRow(
    item: SecretVaultMediaItem,
    isMenuOpen: Boolean,
    onRowClick: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onManagePin: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val isLockedDoc = !item.lockPin.isNullOrEmpty()
    val isInlineText = item.mediaType == SecretMediaType.TEXT
    val viewerKind = remember(item.id, item.mediaType, item.mimeType, item.fileName) {
        secretViewerKind(item)
    }
    val extBadge = remember(item.fileName, item.mediaType) {
        val ext = item.fileName.substringAfterLast('.', "").trim().uppercase(Locale.ENGLISH)
        when {
            ext.isNotEmpty() && ext != item.fileName.uppercase(Locale.ENGLISH) && ext.length <= 5 -> ext
            isInlineText -> "TXT"
            else -> "FILE"
        }
    }
    val epoch = item.updatedAt.takeIf { it > 0L } ?: item.createdAt

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1:1 Editorial File Extension Badge
        Box(
            modifier = Modifier
                .size(50.dp)
                .background(colors.surface)
                .border(
                    LikkhoHairlineBorder,
                    if (isLockedDoc) colors.crimson.copy(alpha = 0.6f) else colors.accent.copy(alpha = 0.55f),
                    RectangleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = extBadge,
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = if (extBadge.length >= 4) 10.sp else 12.sp,
                color = if (isLockedDoc) colors.crimson else colors.accent,
                textAlign = TextAlign.Center,
                maxLines = 1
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
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isLockedDoc) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Locked",
                        tint = colors.crimson,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = item.title.ifBlank { "Untitled Document" },
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isLockedDoc) {
                Text(
                    text = "Locked with entry PIN",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 11.sp,
                    color = colors.crimson.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 2.dp)
                )
            } else if (isInlineText && item.textContent.isNotBlank()) {
                Text(
                    text = item.textContent.trim(),
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            } else if (!isInlineText) {
                val hintText = when (viewerKind) {
                    SecretBuiltInViewerKind.PDF -> "PDF document · Built-in viewer"
                    SecretBuiltInViewerKind.IMAGE -> "Image file · Built-in viewer"
                    SecretBuiltInViewerKind.NONE -> "${item.fileName.ifBlank { "Imported file" }} · Open with device app"
                }
                Text(
                    text = hintText,
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 11.sp,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${formatSecretShortDate(epoch)} · ${formatSecretShortTime(epoch)}",
                    style = TextStyle(
                        fontFamily = LikkhoTheme.dateTimeFont,
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isLockedDoc) {
                    val metaSuffix = if (isInlineText) {
                        "· ${item.textContent.length} ch · ${formatSecretDocSize(item.fileSizeBytes)}"
                    } else {
                        "· ${formatSecretDocSize(item.fileSizeBytes)}"
                    }
                    Text(
                        text = metaSuffix,
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3-Dots Dropdown Menu
        Box {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clickable { onToggleMenu() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Document options",
                    tint = colors.muted,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = isMenuOpen,
                onDismissRequest = onDismissMenu,
                shape = RectangleShape,
                containerColor = colors.bg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(LikkhoHairlineBorder, colors.border),
                modifier = Modifier.widthIn(min = 184.dp)
            ) {
                if (!isInlineText) {
                    DropdownMenuItem(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier.height(40.dp),
                        text = {
                            Text(
                                text = "Open With App",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.text
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        onClick = onOpenExternal
                    )
                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                }
                DropdownMenuItem(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(40.dp),
                    text = {
                        Text(
                            text = if (isLockedDoc) "Change / Remove PIN" else "Lock with PIN",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isLockedDoc) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = null,
                            tint = if (isLockedDoc) colors.crimson else colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = onManagePin
                )
                if (isInlineText) {
                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                    DropdownMenuItem(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier.height(40.dp),
                        text = {
                            Text(
                                text = "Copy Text / Code",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.text
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        onClick = onCopy
                    )
                    HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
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
                        onClick = onEdit
                    )
                }
                HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                DropdownMenuItem(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier.height(40.dp),
                    text = {
                        Text(
                            text = if (item.pinned) "Unpin from Top" else "Pin to Top",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.text
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = onTogglePin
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
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun SecretPinUnlockDialog(
    title: String,
    expectedPin: String,
    pinLabel: String,
    repository: NativeVaultRepository,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var inputPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var cooldownSec by remember {
        mutableIntStateOf(repository.getRemainingPasscodeCooldownSeconds())
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(cooldownSec) {
        while (cooldownSec > 0) {
            delay(500L)
            cooldownSec = withContext(Dispatchers.IO) {
                repository.getRemainingPasscodeCooldownSeconds()
            }
        }
    }

    fun submitUnlock() {
        scope.launch {
            val rem = withContext(Dispatchers.IO) {
                repository.getRemainingPasscodeCooldownSeconds()
            }
            if (rem > 0) {
                cooldownSec = rem
                errorMsg = "Too many wrong attempts. Wait ${rem}s."
                return@launch
            }
            if (inputPin.trim() == expectedPin) {
                withContext(Dispatchers.IO) {
                    repository.resetPasscodeFailures()
                }
                cooldownSec = 0
                onUnlocked()
            } else {
                val fail = withContext(Dispatchers.IO) {
                    repository.recordPasscodeFailure()
                }
                if (fail.cooldownSeconds > 0) {
                    cooldownSec = fail.cooldownSeconds
                    errorMsg = "Incorrect passcode. Locked for ${fail.cooldownSeconds}s."
                } else {
                    errorMsg = "Incorrect entry passcode."
                }
            }
        }
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = title,
        leadingIcon = Icons.Outlined.Lock,
        leadingIconTint = colors.crimson,
        maxWidth = 360.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = if (cooldownSec > 0) "Wait ${cooldownSec}s" else "Unlock",
                onClick = { submitUnlock() },
                enabled = cooldownSec == 0
            )
        }
    ) {
        if (cooldownSec > 0) {
            Text(
                text = "Locked for ${cooldownSec}s due to continuous wrong attempts.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = colors.crimson,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.crimson.copy(alpha = 0.08f))
                    .border(LikkhoHairlineBorder, colors.crimson, RectangleShape)
                    .padding(10.dp)
            )
        } else if (!errorMsg.isNullOrBlank()) {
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

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = pinLabel,
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = colors.text
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (inputPin.isEmpty()) {
                    Text(
                        text = "Passcode...",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        color = colors.muted
                    )
                }
                BasicTextField(
                    value = inputPin,
                    onValueChange = {
                        inputPin = it
                        errorMsg = null
                    },
                    enabled = cooldownSec == 0,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = TextStyle(
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 13.sp,
                        color = colors.text
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (cooldownSec == 0) submitUnlock() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
        }
    }
}

@Composable
private fun SecretDeleteConfirmDialog(
    log: DiaryLog,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = LikkhoTheme.colors
    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = "Delete Entry?",
        leadingIcon = Icons.Outlined.WarningAmber,
        leadingIconTint = colors.crimson,
        borderColor = colors.crimson,
        titleColor = colors.crimson,
        maxWidth = 380.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Delete",
                onClick = onConfirmDelete,
                bgColor = colors.crimson,
                leadingIcon = Icons.Outlined.DeleteOutline
            )
        }
    ) {
        Text(
            text = "Are you sure you want to permanently delete \"${log.heading.ifBlank { "Untitled" }}\"? This action cannot be undone.",
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.text
        )
    }
}

@Composable
internal fun SecretExportFormatDialog(
    log: DiaryLog,
    onDismiss: () -> Unit,
    onSelectFormat: (NativeExportFormat) -> Unit
) {
    val colors = LikkhoTheme.colors
    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = "Export \"${log.heading.ifBlank { "Entry" }}\"",
        leadingIcon = Icons.Outlined.FileDownload,
        leadingIconTint = colors.accent,
        maxWidth = 420.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Close",
                onClick = onDismiss
            )
        }
    ) {
        Text(
            text = "Choose a file format to save to Downloads/Likkho:",
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 12.sp,
            color = colors.muted
        )

        SECRET_EXPORT_FORMATS.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(colors.surface)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable { onSelectFormat(item.format) }
                            .padding(10.dp)
                    ) {
                        Text(
                            text = item.label,
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.accent
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.desc,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 10.sp,
                            color = colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun decodeSecretThumbnailBitmap(
    mediaEngine: NativeMediaEngine,
    ref: String?
): ImageBitmap? {
    if (ref.isNullOrBlank()) return null
    return try {
        if (ref.startsWith("data:image/")) {
            val comma = ref.indexOf(',')
            if (comma < 0) return null
            val bytes = Base64.decode(ref.substring(comma + 1), Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = calculateSecretSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                NativeMediaEngine.DEFAULT_PFP_PREVIEW_PX
            )
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )?.asImageBitmap()
        } else {
            val previewFile = mediaEngine.getOrGeneratePreviewFile(
                mediaIdOrRef = ref,
                maxPreviewPx = NativeMediaEngine.DEFAULT_PFP_PREVIEW_PX,
                isPfp = true
            ) ?: return null
            BitmapFactory.decodeFile(previewFile.absolutePath)?.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }
}

private fun calculateSecretSampleSize(width: Int, height: Int, maxDim: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    var curW = width
    var curH = height
    while (curW / 2 >= maxDim && curH / 2 >= maxDim) {
        sample *= 2
        curW /= 2
        curH /= 2
    }
    return sample
}

private fun extractReadablePreviewText(log: DiaryLog): String {
    val cleanPlain = log.plainPreview.trim()
    if (cleanPlain.isNotEmpty() && cleanPlain != "Reminder scheduled.") {
        return cleanPlain
    }
    if (log.contentHtml.isBlank()) return ""
    return HtmlCompat.fromHtml(log.contentHtml, HtmlCompat.FROM_HTML_MODE_LEGACY)
        .toString()
        .replace('\u00A0', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(180)
}

private fun formatSecretShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(epochMs))
}

private fun formatSecretShortTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(epochMs))
}

private enum class SecretBuiltInViewerKind {
    PDF,
    IMAGE,
    NONE
}

private fun secretViewerKind(item: SecretVaultMediaItem): SecretBuiltInViewerKind {
    if (item.mediaType == SecretMediaType.TEXT || item.fileId.isNullOrBlank()) {
        return SecretBuiltInViewerKind.NONE
    }
    val mime = item.mimeType.lowercase(Locale.US)
    val ext = item.fileName.substringAfterLast('.', item.fileId.substringAfterLast('.', "")).lowercase(Locale.US)
    return when {
        mime == "application/pdf" || ext == "pdf" -> SecretBuiltInViewerKind.PDF
        mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> SecretBuiltInViewerKind.IMAGE
        else -> SecretBuiltInViewerKind.NONE
    }
}

@Composable
private fun SecretFileViewerOverlay(
    item: SecretVaultMediaItem,
    repository: NativeVaultRepository,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val kind = remember(item.id, item.mediaType, item.mimeType, item.fileName) {
        secretViewerKind(item)
    }
    var resolvedFile by remember(item.id, item.fileId) { mutableStateOf<File?>(null) }
    var lookupDone by remember(item.id, item.fileId) { mutableStateOf(false) }

    LaunchedEffect(item.id, item.fileId) {
        lookupDone = false
        resolvedFile = withContext(Dispatchers.IO) {
            item.fileId?.let { repository.resolveSecretMediaFile(VaultMode.DECOY, it) }
        }
        lookupDone = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(130f)
            .background(Color(0xFF0B0E11))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(Color(0xFF14181E))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title.ifBlank { item.fileName.ifBlank { "Document" } },
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatSecretDocSize(item.fileSizeBytes),
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 9.sp,
                        color = Color(0xFF9AA0A6),
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier
                    .height(34.dp)
                    .background(Color(0xFF1E242C))
                    .border(LikkhoHairlineBorder, Color(0xFF3A4047), RectangleShape)
                    .clickable { onOpenExternal() }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = "Open with device app",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Open With",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Color.White
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF272D34))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                !lookupDone -> {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(26.dp)
                            .align(Alignment.Center)
                    )
                }

                resolvedFile == null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = colors.crimson,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Document file not found in Second Space.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                }

                kind == SecretBuiltInViewerKind.IMAGE -> {
                    ZoomableImageCanvas(file = resolvedFile!!)
                }

                kind == SecretBuiltInViewerKind.PDF -> {
                    NativePdfRendererViewer(
                        file = resolvedFile!!,
                        onOpenExternal = onOpenExternal
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = item.fileName.ifBlank { "Imported Document" },
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${item.mimeType.ifBlank { "File" }} · ${formatSecretDocSize(item.fileSizeBytes)}",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 11.sp,
                            color = Color(0xFF9AA0A6)
                        )
                        LikkhoDialogPrimaryButton(
                            text = "Open With App",
                            leadingIcon = Icons.Outlined.OpenInNew,
                            onClick = onOpenExternal
                        )
                    }
                }
            }
        }
    }
}

private fun formatSecretDocSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.1f KB", kb)
    return String.format(Locale.ENGLISH, "%.1f MB", kb / 1024.0)
}
