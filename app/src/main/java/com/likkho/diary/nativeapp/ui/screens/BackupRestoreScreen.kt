package com.likkho.diary.nativeapp.ui.screens

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.likkho.diary.nativeapp.crypto.InvalidEncryptionKeyException
import com.likkho.diary.nativeapp.crypto.SafBackupInspectResult
import com.likkho.diary.nativeapp.crypto.StreamCryptoEngine
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.data.SafLinkStatus
import com.likkho.diary.nativeapp.model.CustomFontItem
import com.likkho.diary.nativeapp.model.DiaryLog
import com.likkho.diary.nativeapp.model.MicRecordingSettings
import com.likkho.diary.nativeapp.model.VaultBackupBundle
import com.likkho.diary.nativeapp.model.VaultConfig
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.ui.components.LikkhoFloatingToast
import com.likkho.diary.nativeapp.ui.components.LikkhoToastTone
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BackupStatusType {
    SUCCESS,
    ERROR
}

private data class BackupStatusBanner(
    val type: BackupStatusType,
    val text: String
)

/**
 * Native Hybrid Envelope Backup & Restore Screen (`LKSTRM03` + legacy `LKSTRM02`/`LKSTRM01`/`WIKILOG_VAULT_V1`).
 *
 * Hybrid Security Model:
 * - Instant 1-tap App-Managed Encryption: encrypts the archive using AES-256-GCM so external apps
 *   and file managers only see unreadable binary data, with zero password friction.
 * - Optional Personal Encryption Key Upgrade: lets the user lock an existing backup (even right after
 *   backing up!) by re-wrapping the 256-byte envelope key slot in <1s without rewriting gigabytes of media.
 * - Selective Scope: Main Space backs up Habits (+ linked reminders), Documents, Passwords, and Quick Notes
 *   (excluding ephemeral To-Dos). Second Space backs up Secret Writing, Encrypted Text Files, and Hidden Media Vault.
 */
@Composable
fun BackupRestoreScreen(
    vaultMode: VaultMode,
    logs: List<DiaryLog>,
    customFonts: List<CustomFontItem> = emptyList(),
    micSettings: MicRecordingSettings = MicRecordingSettings(),
    repository: NativeVaultRepository,
    streamCryptoEngine: StreamCryptoEngine,
    onBundleRestored: (VaultBackupBundle) -> Unit,
    onSystemPickerStateChanged: (Boolean) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val vaultCfg = remember(vaultMode) { VaultConfig.forMode(vaultMode) }

    var safLinkState by remember(vaultMode) { mutableStateOf(repository.getSafFolderLinkState(vaultMode)) }
    val safTreeUri = safLinkState.treeUri
    val safFolderLabel = safLinkState.displayName
    var savedKeyHash by remember(vaultMode) {
        mutableStateOf(repository.getEncryptionKeyHintHash(vaultMode))
    }
    var usePersonalKeyMode by remember(vaultMode) {
        mutableStateOf(!repository.getEncryptionKeyHintHash(vaultMode).isNullOrBlank())
    }
    var backupMeta by remember(vaultMode) {
        mutableStateOf(repository.loadBackupMetadata(vaultMode))
    }
    var safInspect by remember(vaultMode) {
        mutableStateOf<SafBackupInspectResult?>(null)
    }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var currentPersonalKeyForRekey by remember(vaultMode) { mutableStateOf("") }
    var newKey by remember(vaultMode) { mutableStateOf("") }
    var confirmKey by remember(vaultMode) { mutableStateOf("") }
    var showKeyText by remember(vaultMode) { mutableStateOf(false) }

    var backupPassphrase by remember(vaultMode) { mutableStateOf("") }
    var restorePassphrase by remember(vaultMode) { mutableStateOf("") }
    var showPostBackupKeyPrompt by remember(vaultMode) { mutableStateOf(false) }

    var statusBanner by remember { mutableStateOf<BackupStatusBanner?>(null) }
    var isBackingUp by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var isLockingKey by remember { mutableStateOf(false) }
    val isBusy = isBackingUp || isRestoring || isLockingKey

    var progressCurrent by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var progressBytes by remember { mutableLongStateOf(0L) }

    var cooldownSec by remember {
        mutableIntStateOf(repository.getRemainingPasscodeCooldownSeconds())
    }
    val isCoolingDown = cooldownSec > 0

    suspend fun refreshInspect() {
        val freshState = repository.getSafFolderLinkState(vaultMode)
        safLinkState = freshState
        val uri = freshState.treeUri
        safInspect = if (uri != null) {
            withContext(Dispatchers.IO) {
                streamCryptoEngine.inspectSafBackup(vaultMode, uri)
            }
        } else {
            null
        }
    }

    LaunchedEffect(vaultMode, safTreeUri) {
        refreshInspect()
    }

    DisposableEffect(lifecycleOwner, vaultMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                safLinkState = repository.getSafFolderLinkState(vaultMode)
                scope.launch { refreshInspect() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onSystemPickerStateChanged(false)
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3400L)
            statusBanner = null
        }
    }

    BackHandler {
        if (!isBusy) {
            onBack()
        }
    }

    LaunchedEffect(cooldownSec) {
        while (true) {
            val rem = withContext(Dispatchers.IO) {
                repository.getRemainingPasscodeCooldownSeconds()
            }
            cooldownSec = rem
            if (rem <= 0) break
            delay(500L)
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { pickedUri: Uri? ->
        onSystemPickerStateChanged(false)
        if (pickedUri != null) {
            val updatedState = repository.persistSafTreeUri(vaultMode, pickedUri)
            safLinkState = updatedState
            if (!updatedState.lastError.isNullOrBlank()) {
                statusBanner = BackupStatusBanner(
                    type = BackupStatusType.ERROR,
                    text = updatedState.lastError
                )
            } else if (updatedState.status == SafLinkStatus.LINKED) {
                statusBanner = BackupStatusBanner(
                    type = BackupStatusType.SUCCESS,
                    text = "Backup folder linked: ${updatedState.displayName.ifEmpty { "Selected Folder" }}/${vaultCfg.safFolderName}"
                )
            }
            scope.launch { refreshInspect() }
        }
    }

    val hasPersonalKeySaved = !savedKeyHash.isNullOrBlank()
    val existingBackupLockedByUserKey = safInspect?.let { it.exists && it.requiresCustomKey } == true
    val existingBackupIsAppManagedV3 = safInspect?.let { it.exists && it.formatVersion >= 3 && !it.requiresCustomKey } == true
    val requiresCurrentKeyForUpdate = existingBackupLockedByUserKey || hasPersonalKeySaved

    fun handleApplyOrSavePersonalKey() {
        if (isBusy) return
        val trimmedNew = newKey.trim()
        if (trimmedNew.length < 4) {
            statusBanner = BackupStatusBanner(
                BackupStatusType.ERROR,
                "Personal Encryption Key must be at least 4 characters."
            )
            return
        }
        if (newKey != confirmKey) {
            statusBanner = BackupStatusBanner(
                BackupStatusType.ERROR,
                "Encryption Keys do not match."
            )
            return
        }

        scope.launch {
            isLockingKey = true
            statusBanner = null
            try {
                val rem = withContext(Dispatchers.IO) {
                    repository.getRemainingPasscodeCooldownSeconds()
                }
                if (rem > 0) {
                    cooldownSec = rem
                    statusBanner = BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Too many wrong attempts. Please wait ${rem}s."
                    )
                    return@launch
                }

                val freshState = repository.getSafFolderLinkState(vaultMode)
                safLinkState = freshState
                val uri = freshState.treeUri
                val freshInspect = if (uri != null) {
                    withContext(Dispatchers.IO) {
                        streamCryptoEngine.inspectSafBackup(vaultMode, uri)
                    }
                } else {
                    null
                }
                safInspect = freshInspect

                val freshHasSavedKey = withContext(Dispatchers.IO) {
                    !repository.getEncryptionKeyHintHash(vaultMode).isNullOrBlank()
                }
                val existingLockedOnDisk = freshInspect?.let { it.exists && it.requiresCustomKey } == true
                val needsCurrentKey = existingLockedOnDisk || freshHasSavedKey
                val oldKeyTrimmed = currentPersonalKeyForRekey.trim()

                if (needsCurrentKey && oldKeyTrimmed.isEmpty()) {
                    statusBanner = BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Enter your current Personal Key to update it."
                    )
                    return@launch
                }

                val canRekeyStream = uri != null && freshInspect != null && freshInspect.exists && freshInspect.formatVersion >= 1
                val isLegacyJsonOnDisk = uri != null && freshInspect != null && freshInspect.exists && freshInspect.formatVersion == 0

                if (canRekeyStream) {
                    val inspect = freshInspect!!
                    try {
                        if (!inspect.requiresCustomKey && freshHasSavedKey) {
                            val matchesSaved = withContext(Dispatchers.IO) {
                                repository.verifyEncryptionKeyPassphrase(vaultMode, oldKeyTrimmed)
                            }
                            if (!matchesSaved) {
                                throw InvalidEncryptionKeyException("Current Personal Key is incorrect.")
                            }
                        }

                        val updatedMeta = withContext(Dispatchers.IO) {
                            streamCryptoEngine.applyPersonalKeyToExistingBackup(
                                vaultMode = vaultMode,
                                newPassphrase = trimmedNew,
                                currentPassphrase = if (inspect.requiresCustomKey) oldKeyTrimmed else "",
                                treeUri = uri
                            )
                        }
                        withContext(Dispatchers.IO) {
                            repository.resetPasscodeFailures()
                            if (repository.isAutoBackupEnabled(vaultMode) || repository.hasAutoBackupPersonalKey(vaultMode)) {
                                repository.saveAutoBackupPersonalKey(vaultMode, trimmedNew)
                            }
                        }
                        savedKeyHash = updatedMeta.keyHintHash
                        usePersonalKeyMode = true
                        backupMeta = updatedMeta
                        backupPassphrase = trimmedNew
                        currentPersonalKeyForRekey = ""
                        newKey = ""
                        confirmKey = ""
                        showPostBackupKeyPrompt = false
                        refreshInspect()
                        statusBanner = BackupStatusBanner(
                            BackupStatusType.SUCCESS,
                            if (inspect.requiresCustomKey) {
                                "Personal Encryption Key updated on existing backup."
                            } else {
                                "Existing backup is now locked with your Personal Encryption Key."
                            }
                        )
                    } catch (badKey: InvalidEncryptionKeyException) {
                        val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                        statusBanner = if (fail.cooldownSeconds > 0) {
                            cooldownSec = fail.cooldownSeconds
                            BackupStatusBanner(
                                BackupStatusType.ERROR,
                                "Current key is incorrect. Locked for ${fail.cooldownSeconds}s."
                            )
                        } else {
                            BackupStatusBanner(BackupStatusType.ERROR, badKey.message ?: "Current key is incorrect.")
                        }
                    } catch (err: Throwable) {
                        if (err is SecurityException || err.cause is SecurityException) {
                            safLinkState = repository.getSafFolderLinkState(vaultMode)
                            statusBanner = BackupStatusBanner(
                                BackupStatusType.ERROR,
                                "Folder access was revoked or unavailable. Please re-link your Backup Folder."
                            )
                        } else {
                            statusBanner = BackupStatusBanner(
                                BackupStatusType.ERROR,
                                err.message ?: "Unable to lock backup with Personal Key."
                            )
                        }
                    }
                } else if (isLegacyJsonOnDisk) {
                    try {
                        withContext(Dispatchers.IO) {
                            streamCryptoEngine.verifyExistingBackupPassphrase(
                                vaultMode = vaultMode,
                                passphrase = oldKeyTrimmed,
                                treeUri = uri
                            )
                        }
                        val hash = withContext(Dispatchers.IO) {
                            repository.resetPasscodeFailures()
                            val savedHash = repository.setEncryptionKeyPassphrase(vaultMode, trimmedNew)
                            if (repository.isAutoBackupEnabled(vaultMode) || repository.hasAutoBackupPersonalKey(vaultMode)) {
                                repository.saveAutoBackupPersonalKey(vaultMode, trimmedNew)
                            }
                            savedHash
                        }
                        savedKeyHash = hash
                        usePersonalKeyMode = true
                        backupPassphrase = trimmedNew
                        currentPersonalKeyForRekey = ""
                        newKey = ""
                        confirmKey = ""
                        showPostBackupKeyPrompt = false
                        statusBanner = BackupStatusBanner(
                            BackupStatusType.SUCCESS,
                            "Personal Key updated. Tap 'Backup with Personal Key' to upgrade the legacy backup file."
                        )
                    } catch (badKey: InvalidEncryptionKeyException) {
                        val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                        statusBanner = if (fail.cooldownSeconds > 0) {
                            cooldownSec = fail.cooldownSeconds
                            BackupStatusBanner(
                                BackupStatusType.ERROR,
                                "Current key is incorrect. Locked for ${fail.cooldownSeconds}s."
                            )
                        } else {
                            BackupStatusBanner(BackupStatusType.ERROR, badKey.message ?: "Current key is incorrect.")
                        }
                    } catch (err: Throwable) {
                        if (err is SecurityException || err.cause is SecurityException) {
                            safLinkState = repository.getSafFolderLinkState(vaultMode)
                            statusBanner = BackupStatusBanner(
                                BackupStatusType.ERROR,
                                "Folder access was revoked or unavailable. Please re-link your Backup Folder."
                            )
                        } else {
                            statusBanner = BackupStatusBanner(
                                BackupStatusType.ERROR,
                                err.message ?: "Unable to verify existing backup key."
                            )
                        }
                    }
                } else {
                    try {
                        if (freshHasSavedKey) {
                            val matchesSaved = withContext(Dispatchers.IO) {
                                repository.verifyEncryptionKeyPassphrase(vaultMode, oldKeyTrimmed)
                            }
                            if (!matchesSaved) {
                                val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                                statusBanner = if (fail.cooldownSeconds > 0) {
                                    cooldownSec = fail.cooldownSeconds
                                    BackupStatusBanner(
                                        BackupStatusType.ERROR,
                                        "Current key is incorrect. Locked for ${fail.cooldownSeconds}s."
                                    )
                                } else {
                                    BackupStatusBanner(BackupStatusType.ERROR, "Current key is incorrect.")
                                }
                                return@launch
                            }
                        }
                        val hash = withContext(Dispatchers.IO) {
                            repository.resetPasscodeFailures()
                            val savedHash = repository.setEncryptionKeyPassphrase(vaultMode, trimmedNew)
                            if (repository.isAutoBackupEnabled(vaultMode) || repository.hasAutoBackupPersonalKey(vaultMode)) {
                                repository.saveAutoBackupPersonalKey(vaultMode, trimmedNew)
                            }
                            savedHash
                        }
                        savedKeyHash = hash
                        usePersonalKeyMode = true
                        backupPassphrase = trimmedNew
                        currentPersonalKeyForRekey = ""
                        newKey = ""
                        confirmKey = ""
                        showPostBackupKeyPrompt = false
                        statusBanner = BackupStatusBanner(
                            BackupStatusType.SUCCESS,
                            if (freshHasSavedKey) {
                                "Personal Encryption Key updated. Your next backup will lock with this key."
                            } else {
                                "Personal Encryption Key saved. Your next backup will lock with this key."
                            }
                        )
                    } catch (err: Throwable) {
                        statusBanner = BackupStatusBanner(
                            BackupStatusType.ERROR,
                            err.message ?: "Unable to update Personal Encryption Key."
                        )
                    }
                }
            } finally {
                isLockingKey = false
            }
        }
    }

    fun handleSwitchToAppManagedFutureBackups() {
        scope.launch {
            withContext(Dispatchers.IO) {
                repository.clearEncryptionKeyPassphrase(vaultMode)
                repository.clearAutoBackupPersonalKey(vaultMode)
            }
            savedKeyHash = null
            usePersonalKeyMode = false
            backupPassphrase = ""
            currentPersonalKeyForRekey = ""
            newKey = ""
            confirmKey = ""
            showPostBackupKeyPrompt = false
            statusBanner = BackupStatusBanner(
                BackupStatusType.SUCCESS,
                "Switched to App-Managed Backup mode."
            )
        }
    }

    fun handleSwitchToPersonalKeyMode() {
        usePersonalKeyMode = true
        showPostBackupKeyPrompt = false
        statusBanner = BackupStatusBanner(
            BackupStatusType.SUCCESS,
            "Switched to Personal Key mode. Enter or set your encryption key."
        )
    }

    fun handleStartBackup(forceAppManaged: Boolean = false) {
        scope.launch {
            val rem = withContext(Dispatchers.IO) {
                repository.getRemainingPasscodeCooldownSeconds()
            }
            if (rem > 0) {
                cooldownSec = rem
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    "Too many wrong attempts. Please wait ${rem}s."
                )
                return@launch
            }
            val freshState = repository.getSafFolderLinkState(vaultMode)
            safLinkState = freshState
            val uri = freshState.treeUri
            if (uri == null) {
                safInspect = null
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    if (freshState.status == SafLinkStatus.PERMISSION_REVOKED) {
                        "Backup folder access was revoked in system settings. Please re-link your Backup Folder."
                    } else {
                        "Please choose a Backup Folder first."
                    }
                )
                return@launch
            }

            val useKeyForThisBackup = !forceAppManaged && usePersonalKeyMode
            val effectiveKey = if (useKeyForThisBackup) backupPassphrase.trim() else ""
            if (useKeyForThisBackup && effectiveKey.length < 4) {
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    if (hasPersonalKeySaved) {
                        "Enter your Personal Encryption Key (or switch to App-Managed)."
                    } else {
                        "Enter a Personal Encryption Key (minimum 4 characters) or set one below."
                    }
                )
                return@launch
            }

            isBackingUp = true
            progressCurrent = 0
            progressTotal = 0
            progressBytes = 0L
            statusBanner = null

            try {
                if (effectiveKey.isNotEmpty()) {
                    val keyMatches = withContext(Dispatchers.IO) {
                        val existing = repository.getEncryptionKeyHintHash(vaultMode)
                        if (existing != null) repository.verifyEncryptionKeyPassphrase(vaultMode, effectiveKey) else true
                    }
                    if (!keyMatches) {
                        val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                        statusBanner = if (fail.cooldownSeconds > 0) {
                            cooldownSec = fail.cooldownSeconds
                            BackupStatusBanner(
                                BackupStatusType.ERROR,
                                "Incorrect Encryption Key. Locked for ${fail.cooldownSeconds}s."
                            )
                        } else {
                            BackupStatusBanner(BackupStatusType.ERROR, "Incorrect Encryption Key.")
                        }
                        isBackingUp = false
                        return@launch
                    }
                }

                val trackers = withContext(Dispatchers.IO) { repository.loadTrackers(vaultMode) }
                val allReminders = withContext(Dispatchers.IO) { repository.loadReminders(vaultMode) }
                val reminders = if (vaultMode == VaultMode.PRIMARY) {
                    allReminders.filter { !it.linkedTrackerId.isNullOrBlank() }
                } else {
                    allReminders
                }
                val documents = withContext(Dispatchers.IO) { repository.loadDocuments(vaultMode) }
                val savedPasswords = withContext(Dispatchers.IO) { repository.loadSavedPasswords(vaultMode) }
                val quickNotes = withContext(Dispatchers.IO) { repository.loadQuickNotes(vaultMode) }
                val secretMedia = withContext(Dispatchers.IO) {
                    if (vaultMode == VaultMode.DECOY) repository.loadSecretMediaItems(vaultMode) else emptyList()
                }
                val effectiveFonts = withContext(Dispatchers.IO) {
                    customFonts.ifEmpty { repository.loadCustomFonts(vaultMode) }
                }
                val effectiveMic = withContext(Dispatchers.IO) {
                    repository.loadMicSettings(vaultMode)
                }
                withContext(Dispatchers.IO) { repository.resetPasscodeFailures() }

                val bundle = VaultBackupBundle(
                    logs = logs,
                    customFonts = effectiveFonts,
                    micSettings = effectiveMic,
                    savedPasswords = savedPasswords,
                    quickNotes = quickNotes,
                    trackers = trackers,
                    reminders = reminders,
                    documents = documents,
                    secretMediaItems = secretMedia
                )

                val result = withContext(Dispatchers.IO) {
                    streamCryptoEngine.backupVaultToSafTree(
                        bundle = bundle,
                        passphrase = effectiveKey,
                        vaultMode = vaultMode,
                        treeUri = uri
                    ) { currentItem, totalItems, bytesWritten ->
                        mainHandler.post {
                            progressCurrent = currentItem
                            progressTotal = totalItems
                            progressBytes = bytesWritten
                        }
                    }
                }

                if (effectiveKey.isNotEmpty()) {
                    savedKeyHash = withContext(Dispatchers.IO) {
                        if (repository.isAutoBackupEnabled(vaultMode) || repository.hasAutoBackupPersonalKey(vaultMode)) {
                            repository.saveAutoBackupPersonalKey(vaultMode, effectiveKey)
                        }
                        repository.getEncryptionKeyHintHash(vaultMode)
                            ?: repository.setEncryptionKeyPassphrase(vaultMode, effectiveKey)
                    }
                    usePersonalKeyMode = true
                    showPostBackupKeyPrompt = false
                } else {
                    if (forceAppManaged || !usePersonalKeyMode) {
                        withContext(Dispatchers.IO) {
                            repository.clearEncryptionKeyPassphrase(vaultMode)
                            repository.clearAutoBackupPersonalKey(vaultMode)
                        }
                        savedKeyHash = null
                        usePersonalKeyMode = false
                    }
                    showPostBackupKeyPrompt = false
                }
                backupMeta = withContext(Dispatchers.IO) { repository.loadBackupMetadata(vaultMode) }
                refreshInspect()

                val countNoun = if (vaultMode == VaultMode.PRIMARY) "items" else "entries"
                val modeTag = if (effectiveKey.isNotEmpty()) "Personal Key Locked" else "App-Managed Encrypted"
                statusBanner = if (result.failedMediaCount > 0) {
                    BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Backup finished with warnings: ${result.failedMediaCount} attached files could not be archived."
                    )
                } else {
                    BackupStatusBanner(
                        BackupStatusType.SUCCESS,
                        "Backup completed ($modeTag · ${result.entryCount} $countNoun · ${formatReadableSize(result.totalBytes)})."
                    )
                }
            } catch (err: Throwable) {
                if (err is SecurityException || err.cause is SecurityException) {
                    safLinkState = repository.getSafFolderLinkState(vaultMode)
                    statusBanner = BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Folder access was revoked or unavailable. Please re-link your Backup Folder."
                    )
                } else {
                    statusBanner = BackupStatusBanner(
                        BackupStatusType.ERROR,
                        err.message ?: "Backup failed."
                    )
                }
            } finally {
                isBackingUp = false
            }
        }
    }

    fun handleStartRestore() {
        scope.launch {
            val rem = withContext(Dispatchers.IO) {
                repository.getRemainingPasscodeCooldownSeconds()
            }
            if (rem > 0) {
                cooldownSec = rem
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    "Too many wrong attempts. Please wait ${rem}s."
                )
                return@launch
            }
            val freshState = repository.getSafFolderLinkState(vaultMode)
            safLinkState = freshState
            val uri = freshState.treeUri
            if (uri == null) {
                safInspect = null
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    if (freshState.status == SafLinkStatus.PERMISSION_REVOKED) {
                        "Backup folder access was revoked in system settings. Please re-link your Backup Folder."
                    } else {
                        "Please choose a Backup Folder first."
                    }
                )
                return@launch
            }
            val inspect = withContext(Dispatchers.IO) {
                streamCryptoEngine.inspectSafBackup(vaultMode, uri)
            }
            safInspect = inspect
            if (!inspect.exists) {
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    "No backup file found in selected folder."
                )
                return@launch
            }

            val key = restorePassphrase.trim()
            if (inspect.requiresCustomKey && key.isEmpty()) {
                statusBanner = BackupStatusBanner(
                    BackupStatusType.ERROR,
                    "This backup is locked. Please enter your Personal Encryption Key."
                )
                return@launch
            }

            isRestoring = true
            statusBanner = null
            try {
                val restoredBundle = withContext(Dispatchers.IO) {
                    streamCryptoEngine.restoreFromSafTree(
                        passphrase = key,
                        vaultMode = vaultMode,
                        treeUri = uri,
                        writeMediaToDisk = true
                    )
                }

                withContext(Dispatchers.IO) {
                    repository.resetPasscodeFailures()
                    if (inspect.requiresCustomKey && key.isNotEmpty()) {
                        savedKeyHash = repository.setEncryptionKeyPassphrase(vaultMode, key)
                        if (repository.isAutoBackupEnabled(vaultMode) || repository.hasAutoBackupPersonalKey(vaultMode)) {
                            repository.saveAutoBackupPersonalKey(vaultMode, key)
                        }
                    } else if (!inspect.requiresCustomKey) {
                        repository.clearEncryptionKeyPassphrase(vaultMode)
                        repository.clearAutoBackupPersonalKey(vaultMode)
                        savedKeyHash = null
                    }
                    repository.saveLogs(vaultMode, restoredBundle.logs)
                    repository.saveCustomFonts(vaultMode, restoredBundle.customFonts)
                    repository.saveMicSettings(vaultMode, restoredBundle.micSettings)
                    repository.saveSavedPasswords(vaultMode, restoredBundle.savedPasswords)
                    repository.saveQuickNotes(vaultMode, restoredBundle.quickNotes)
                    repository.saveTrackers(vaultMode, restoredBundle.trackers)
                    repository.saveReminders(vaultMode, restoredBundle.reminders)
                    repository.saveDocuments(vaultMode, restoredBundle.documents)
                    if (vaultMode == VaultMode.DECOY) {
                        repository.saveSecretMediaItems(vaultMode, restoredBundle.secretMediaItems)
                    }
                }

                savedKeyHash = withContext(Dispatchers.IO) { repository.getEncryptionKeyHintHash(vaultMode) }
                usePersonalKeyMode = !savedKeyHash.isNullOrBlank()
                backupMeta = withContext(Dispatchers.IO) { repository.loadBackupMetadata(vaultMode) }
                refreshInspect()
                onBundleRestored(restoredBundle)
                restorePassphrase = ""

                val restoredCount = if (vaultMode == VaultMode.PRIMARY) {
                    restoredBundle.quickNotes.size +
                        restoredBundle.trackers.size +
                        restoredBundle.reminders.size +
                        restoredBundle.documents.size +
                        restoredBundle.savedPasswords.size
                } else {
                    restoredBundle.logs.size + restoredBundle.secretMediaItems.size
                }
                val countNoun = if (vaultMode == VaultMode.PRIMARY) "items" else "entries"
                statusBanner = if (restoredBundle.skippedMediaCount > 0) {
                    BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Data restored with warnings: ${restoredBundle.skippedMediaCount} incomplete files were skipped."
                    )
                } else {
                    BackupStatusBanner(
                        BackupStatusType.SUCCESS,
                        "Data restored successfully ($restoredCount $countNoun)."
                    )
                }
            } catch (badKey: InvalidEncryptionKeyException) {
                val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                statusBanner = if (fail.cooldownSeconds > 0) {
                    cooldownSec = fail.cooldownSeconds
                    BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Incorrect Encryption Key. Locked for ${fail.cooldownSeconds}s."
                    )
                } else {
                    BackupStatusBanner(
                        BackupStatusType.ERROR,
                        badKey.message ?: "Incorrect Encryption Key."
                    )
                }
            } catch (err: Throwable) {
                if (err is SecurityException || err.cause is SecurityException) {
                    safLinkState = repository.getSafFolderLinkState(vaultMode)
                    statusBanner = BackupStatusBanner(
                        BackupStatusType.ERROR,
                        "Folder access was revoked or unavailable. Please re-link your Backup Folder."
                    )
                } else {
                    statusBanner = BackupStatusBanner(
                        BackupStatusType.ERROR,
                        err.message ?: "Failed to restore backup."
                    )
                }
            } finally {
                isRestoring = false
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
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(colors.surface)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(enabled = !isBusy) { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text(
                text = "Backup & Restore",
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = colors.text
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isCoolingDown) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.crimson.copy(alpha = 0.10f))
                        .border(1.dp, colors.crimson)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.crimson,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Cooldown active due to continuous wrong attempts: ${cooldownSec}s remaining",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = colors.crimson
                    )
                }
            }

            // 1. SAF Backup Folder Selection
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Backup Folder (SAF)",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colors.text
                        )
                    }
                    when (safLinkState.status) {
                        SafLinkStatus.LINKED -> {
                            Text(
                                text = "✓ Linked",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = colors.emerald
                            )
                        }
                        SafLinkStatus.PERMISSION_REVOKED -> {
                            Text(
                                text = "Access Revoked",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = colors.crimson
                            )
                        }
                        SafLinkStatus.NOT_SELECTED -> {
                            Text(
                                text = "Not Linked",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = colors.muted
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = colors.hairline)

                Text(
                    text = when (safLinkState.status) {
                        SafLinkStatus.LINKED -> {
                            val sharedHint = if (safLinkState.isSharedFromPrimary) " (Shared)" else ""
                            "Location: ${safFolderLabel.ifEmpty { "Selected Storage" }}/${vaultCfg.safFolderName}/${vaultCfg.dbFilename}$sharedHint"
                        }
                        SafLinkStatus.PERMISSION_REVOKED -> {
                            "Folder access for \"${safFolderLabel.ifEmpty { "previous folder" }}\" was revoked in system settings. Re-link a folder to continue backing up or restoring."
                        }
                        SafLinkStatus.NOT_SELECTED -> {
                            "Choose a device folder to save encrypted vault backups (${vaultCfg.safFolderName}/${vaultCfg.dbFilename})."
                        }
                    },
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 11.sp,
                    color = if (safLinkState.status == SafLinkStatus.PERMISSION_REVOKED) colors.crimson else colors.muted
                )

                if (backupMeta.exists && backupMeta.lastBackupAt != null) {
                    val dateStr = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.ENGLISH)
                        .format(Date(backupMeta.lastBackupAt!!))
                    val unitLabel = if (vaultMode == VaultMode.PRIMARY) "items" else "entries"
                    val encLabel = if (backupMeta.usesCustomKey) "Personal Key Locked" else "App-Managed"
                    Text(
                        text = "Last Backup: $dateStr · ${backupMeta.entryCount} $unitLabel · ${formatReadableSize(backupMeta.sizeBytes)} · $encLabel",
                        fontFamily = LikkhoTheme.dateTimeFont,
                        fontSize = 10.sp,
                        color = colors.muted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .alpha(if (isBusy) 0.5f else 1f)
                            .background(colors.surface)
                            .border(
                                1.dp,
                                if (safLinkState.status == SafLinkStatus.PERMISSION_REVOKED) colors.crimson else colors.border
                            )
                            .clickable(enabled = !isBusy) {
                                onSystemPickerStateChanged(true)
                                try {
                                    folderPickerLauncher.launch(null)
                                } catch (_: Exception) {
                                    onSystemPickerStateChanged(false)
                                    statusBanner = BackupStatusBanner(
                                        BackupStatusType.ERROR,
                                        "Unable to open folder picker on this device."
                                    )
                                }
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when (safLinkState.status) {
                                SafLinkStatus.LINKED -> "Change Backup Folder"
                                SafLinkStatus.PERMISSION_REVOKED -> "Re-link Backup Folder"
                                SafLinkStatus.NOT_SELECTED -> "Choose Backup Folder"
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.text
                        )
                    }

                    if (repository.hasExplicitSafTreeUri(vaultMode)) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .alpha(if (isBusy) 0.5f else 1f)
                                .background(colors.surface)
                                .border(1.dp, colors.border)
                                .clickable(enabled = !isBusy) {
                                    safLinkState = repository.unlinkSafTreeUri(vaultMode)
                                    safInspect = null
                                    statusBanner = BackupStatusBanner(
                                        BackupStatusType.SUCCESS,
                                        "Backup folder unlinked for this space."
                                    )
                                    scope.launch { refreshInspect() }
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LinkOff,
                                contentDescription = "Unlink folder",
                                tint = colors.muted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Unlink",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = colors.muted
                            )
                        }
                    }
                }
            }

            // 2. Active Encryption Protection Info
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(1.dp, if (usePersonalKeyMode && showPostBackupKeyPrompt) colors.emerald else colors.border)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = if (usePersonalKeyMode) colors.accent else colors.emerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (usePersonalKeyMode) "Personal Key Protection" else "App-Managed Protection",
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = colors.text
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = colors.hairline)

                if (usePersonalKeyMode) {
                    Text(
                        text = "• Personal Encryption Key: Adds zero-knowledge protection—not even Likkho can decrypt the backup without your key. Keep your key safe; forgotten keys cannot be recovered.",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.text
                    )
                    if (existingBackupIsAppManagedV3) {
                        Text(
                            text = "Current backup on disk uses App-Managed protection. You can lock it with a Personal Key below without re-uploading media.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = colors.emerald
                        )
                    }
                } else {
                    Text(
                        text = "• App-Managed (1-Tap): Backup is encrypted with AES-256-GCM. Other apps & file managers only see unreadable binary data, while Likkho restores it automatically without needing a password.",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.text
                    )
                }
            }

            // 3. Streaming Backup
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Save,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Backup Now",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colors.text
                        )
                    }
                    Text(
                        text = if (usePersonalKeyMode) "Personal Key Mode" else "App-Managed Mode",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = if (usePersonalKeyMode) colors.accent else colors.emerald
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = colors.hairline)

                Text(
                    text = if (vaultMode == VaultMode.PRIMARY) {
                        "Includes: Habits & habit reminders · Documents · Passwords · Hidden Quick Notes (To-Dos stay local)."
                    } else {
                        "Includes: Secret Writing Reflections · Encrypted Text & Code Documents."
                    },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = colors.muted
                )

                if (usePersonalKeyMode) {
                    EncryptionKeyInputField(
                        label = "Personal Encryption Key",
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        placeholder = if (hasPersonalKeySaved) "Enter your personal key" else "Enter key (min 4 characters)",
                        showText = showKeyText,
                        onToggleVisibility = { showKeyText = !showKeyText },
                        enabled = !isBusy && !isCoolingDown
                    )
                }

                if (isBackingUp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (progressTotal > 0) {
                            LinearProgressIndicator(
                                progress = { (progressCurrent.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f) },
                                color = colors.accent,
                                trackColor = colors.hairline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                            Text(
                                text = "Streaming encrypted media $progressCurrent/$progressTotal (${formatReadableSize(progressBytes)} written)...",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 11.sp,
                                color = colors.muted
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.accent,
                                trackColor = colors.hairline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                            Text(
                                text = "Encrypting envelope & vault archive...",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 11.sp,
                                color = colors.muted
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .alpha(if (isBusy || isCoolingDown) 0.5f else 1f)
                        .background(colors.accent)
                        .clickable(enabled = !isBusy && !isCoolingDown) {
                            handleStartBackup(forceAppManaged = !usePersonalKeyMode)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(
                        text = when {
                            isCoolingDown -> "Wait ${cooldownSec}s"
                            isBackingUp -> "Backing up..."
                            usePersonalKeyMode -> "Backup with Personal Key"
                            else -> "Instant Backup (App-Managed)"
                        },
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (usePersonalKeyMode) {
                            "Or run 1-tap App-Managed backup instead"
                        } else {
                            "Want password-only backup protection?"
                        },
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        color = colors.muted,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .alpha(if (isBusy) 0.5f else 1f)
                            .background(colors.surface)
                            .border(1.dp, colors.accent)
                            .clickable(enabled = !isBusy) {
                                if (usePersonalKeyMode) {
                                    handleSwitchToAppManagedFutureBackups()
                                } else {
                                    handleSwitchToPersonalKeyMode()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (usePersonalKeyMode) "Switch to App-Managed" else "Switch to Personal Key",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.accent
                        )
                    }
                }
            }

            // 4. Add / Update Personal Encryption Key (Visible only in Personal Key Mode)
            if (usePersonalKeyMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .border(1.dp, if (showPostBackupKeyPrompt) colors.accent else colors.border)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    requiresCurrentKeyForUpdate -> "Change Personal Encryption Key"
                                    existingBackupIsAppManagedV3 -> "Lock Backup with Personal Key"
                                    else -> "Personal Encryption Key"
                                },
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = colors.text
                            )
                        }
                        if (hasPersonalKeySaved) {
                            Text(
                                text = "✓ Key Set",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = colors.emerald
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)

                    if (requiresCurrentKeyForUpdate) {
                        EncryptionKeyInputField(
                            label = "Current Personal Key",
                            value = currentPersonalKeyForRekey,
                            onValueChange = { currentPersonalKeyForRekey = it },
                            placeholder = if (existingBackupLockedByUserKey) "Enter existing key to re-lock" else "Enter current personal key",
                            showText = showKeyText,
                            onToggleVisibility = { showKeyText = !showKeyText },
                            enabled = !isBusy && !isCoolingDown
                        )
                    }

                    EncryptionKeyInputField(
                        label = if (requiresCurrentKeyForUpdate) "New Personal Key" else "Personal Encryption Key",
                        value = newKey,
                        onValueChange = { newKey = it },
                        placeholder = "Minimum 4 characters",
                        showText = showKeyText,
                        onToggleVisibility = { showKeyText = !showKeyText },
                        enabled = !isBusy && !isCoolingDown
                    )

                    EncryptionKeyInputField(
                        label = "Confirm Personal Key",
                        value = confirmKey,
                        onValueChange = { confirmKey = it },
                        placeholder = "Re-enter personal key",
                        showText = showKeyText,
                        onToggleVisibility = null,
                        enabled = !isBusy && !isCoolingDown
                    )

                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .alpha(if (isBusy || isCoolingDown) 0.5f else 1f)
                            .background(colors.surface)
                            .border(1.dp, colors.border)
                            .clickable(enabled = !isBusy && !isCoolingDown) { handleApplyOrSavePersonalKey() }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isLockingKey -> "Updating Envelope Key..."
                                existingBackupLockedByUserKey -> "Update Key on Existing Backup"
                                existingBackupIsAppManagedV3 -> "Lock Existing Backup Now"
                                hasPersonalKeySaved -> "Update Personal Key"
                                else -> "Save Personal Key"
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.text
                        )
                    }
                }
            }

            // 5. Streaming Restore (Auto-detects App-Managed vs Personal Key)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Restore,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Restore",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = colors.text
                        )
                    }
                    safInspect?.takeIf { it.exists }?.let { insp ->
                        Text(
                            text = if (insp.requiresCustomKey) "Personal Key Required" else "1-Tap App-Managed",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = if (insp.requiresCustomKey) colors.accent else colors.emerald
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = colors.hairline)

                safInspect?.let { insp ->
                    if (insp.exists) {
                        val verLabel = when (insp.formatVersion) {
                            3 -> "Hybrid v3"
                            2 -> "Legacy v2"
                            1 -> "Legacy v1"
                            else -> "Legacy JSON"
                        }
                        val lockLabel = if (insp.requiresCustomKey) "Locked with Personal Key" else "App-Managed Protection"
                        Text(
                            text = "Detected: ${insp.fileName.ifBlank { vaultCfg.dbFilename }} · ${formatReadableSize(insp.fileSizeBytes)} · $verLabel · $lockLabel",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 11.sp,
                            color = colors.muted
                        )
                    } else if (safTreeUri != null) {
                        Text(
                            text = "No backup file found yet in ${safFolderLabel.ifEmpty { "selected folder" }}.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = colors.muted
                        )
                    }
                }

                if (safInspect?.let { it.exists && it.requiresCustomKey } == true) {
                    EncryptionKeyInputField(
                        label = "Encryption Key",
                        value = restorePassphrase,
                        onValueChange = { restorePassphrase = it },
                        placeholder = "Enter encryption key to restore",
                        showText = showKeyText,
                        onToggleVisibility = { showKeyText = !showKeyText },
                        enabled = !isBusy && !isCoolingDown
                    )
                }

                if (isRestoring) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            color = colors.accent,
                            trackColor = colors.hairline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                        Text(
                            text = "Decrypting streaming vault backup...",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 11.sp,
                            color = colors.muted
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .alpha(if (isBusy || isCoolingDown) 0.5f else 1f)
                        .background(colors.surface)
                        .border(1.dp, colors.accent)
                        .clickable(enabled = !isBusy && !isCoolingDown) { handleStartRestore() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(
                        text = when {
                            isCoolingDown -> "Wait ${cooldownSec}s"
                            isRestoring -> "Restoring..."
                            existingBackupIsAppManagedV3 -> "Restore Now (1-Tap)"
                            else -> "Restore Backup"
                        },
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = colors.accent
                    )
                }
            }
        }
        }

        LikkhoFloatingToast(
            message = statusBanner?.text,
            tone = statusBanner?.let {
                if (it.type == BackupStatusType.SUCCESS) LikkhoToastTone.POSITIVE else LikkhoToastTone.NEGATIVE
            },
            onDismiss = { statusBanner = null }
        )
    }
}

@Composable
private fun EncryptionKeyInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showText: Boolean,
    onToggleVisibility: (() -> Unit)?,
    enabled: Boolean
) {
    val colors = LikkhoTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Sans,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = colors.text
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .alpha(if (enabled) 1f else 0.5f)
                .background(colors.surface)
                .border(1.dp, colors.border)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    textStyle = TextStyle(
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 12.sp,
                        color = colors.text
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (onToggleVisibility != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onToggleVisibility() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = "Toggle visibility",
                        tint = colors.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun formatReadableSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
