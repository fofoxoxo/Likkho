package com.likkho.diary.nativeapp.ui.screens

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.likkho.diary.nativeapp.backup.AutoBackupScheduler
import com.likkho.diary.nativeapp.crypto.DecryptedPasswordArchive
import com.likkho.diary.nativeapp.crypto.InvalidEncryptionKeyException
import com.likkho.diary.nativeapp.crypto.PasswordArchiveCrypto
import com.likkho.diary.nativeapp.crypto.StreamCryptoEngine
import com.likkho.diary.nativeapp.data.AutoBackupFrequency
import com.likkho.diary.nativeapp.data.AutoBackupState
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.data.SafFolderLinkState
import com.likkho.diary.nativeapp.data.SafLinkStatus
import com.likkho.diary.nativeapp.data.VoiceAudioStorageStats
import com.likkho.diary.nativeapp.export.NativeExportEngine
import com.likkho.diary.nativeapp.media.NativeMediaEngine
import com.likkho.diary.nativeapp.model.DiaryLog
import com.likkho.diary.nativeapp.model.PersonalDocument
import com.likkho.diary.nativeapp.model.SavedPasswordItem
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.VaultBackupBundle
import com.likkho.diary.nativeapp.model.VaultConfig
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.notifications.TodoNotificationScheduler
import com.likkho.diary.nativeapp.ui.components.LikkhoDatePickerDialog
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoFloatingToast
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.AppThemeCategory
import com.likkho.diary.nativeapp.ui.theme.AppThemeMode
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import com.likkho.diary.nativeapp.ui.theme.resolveLikkhoPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToLong

enum class SettingsSubPage {
    MAIN,
    THEMES,
    EVERYDAY_VAULT,
    BACKUP_RESTORE,
    BACKED_UP_DIARIES,
    LEGAL_ABOUT
}

private data class GithubUpdateCheckResult(
    val hasUpdate: Boolean,
    val currentVersion: String,
    val latestVersion: String,
    val releaseName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val error: String? = null
)

private const val APP_CURRENT_VERSION = "4.0.7"
private const val DEVICE_ADMIN_RECEIVER_CLASS = "com.likkho.diary.LikkhoDeviceAdminReceiver"
private const val MAX_PASSWORD_ARCHIVE_BYTES = 10L * 1024L * 1024L
private const val DEFAULT_GITHUB_REPO = "fofoxoxo/Likkho"
private const val AUTHOR_NAME = "Abhishek Giri"
private const val AUTHOR_EMAIL = "abhishekgiri.dev@gmail.com"
private const val GITHUB_REPO_URL = "https://github.com/fofoxoxo/Likkho"
private val TODO_RETENTION_OPTIONS = listOf(1, 3, 7, 14, 30, 0)
private val HOMEPAGE_DATE_FORMAT_OPTIONS = listOf(
    "dd MMM yyyy" to "30 Nov 2026",
    "EEE, dd MMM yyyy" to "Mon, 30 Nov 2026",
    "dd/MM/yyyy" to "30/11/2026",
    "MM/dd/yyyy" to "11/30/2026",
    "yyyy-MM-dd" to "2026-11-30"
)
private val HOMEPAGE_TIME_FORMAT_OPTIONS = listOf(
    "hh:mm:ss a" to "12h · 05:52:07 PM",
    "HH:mm:ss" to "24h · 17:52:07"
)

private fun formatTodoRetentionLabel(days: Int): String = when (days) {
    0 -> "Never"
    1 -> "1 day"
    else -> "$days days"
}

private fun formatTodoRetentionBadge(days: Int): String = when (days) {
    0 -> "NEVER"
    1 -> "1 DAY"
    else -> "$days DAYS"
}

/**
 * Native Compose Settings Screen & Sub-Pages (1:1 parity with `src/components/SettingsPage.tsx`).
 */
@Composable
fun SettingsScreen(
    vaultMode: VaultMode,
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    logs: List<DiaryLog>,
    legacyPrimaryLogsCount: Int = 0,
    documents: List<PersonalDocument> = emptyList(),
    savedPasswords: List<SavedPasswordItem> = emptyList(),
    repository: NativeVaultRepository,
    streamCryptoEngine: StreamCryptoEngine,
    mediaEngine: NativeMediaEngine,
    exportEngine: NativeExportEngine,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onBundleRestored: (VaultBackupBundle) -> Unit,
    onRestoreSingleDiary: (DiaryLog) -> Unit,
    onLegacyPrimaryLogsMigrated: (List<DiaryLog>) -> Unit = {},
    onTodosUpdated: (List<TodoItem>) -> Unit = {},
    onDocumentsUpdated: (List<PersonalDocument>) -> Unit = {},
    onPasswordsUpdated: (List<SavedPasswordItem>) -> Unit = {},
    onSystemPickerStateChanged: (Boolean) -> Unit = {},
    onHomepageClockSettingsChanged: () -> Unit = {},
    onSwitchedToPrimaryVault: () -> Unit,
    onClearAllDataCompleted: () -> Unit,
    onBack: () -> Unit,
    initialSubPage: SettingsSubPage = SettingsSubPage.MAIN,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var currentSubPage by remember(initialSubPage) { mutableStateOf(initialSubPage) }
    var vaultSubSection by remember(vaultMode) { mutableStateOf(EverydayVaultSection.DOCUMENTS) }
    var statusToast by remember { mutableStateOf<String?>(null) }

    var hasPrimaryPasscode by remember(vaultMode) { mutableStateOf(repository.hasPrimaryPasscode()) }
    var hasDecoyPasscode by remember(vaultMode) { mutableStateOf(repository.hasDecoyPasscode()) }
    var isBiometricEnabled by remember(vaultMode) { mutableStateOf(repository.isBiometricEnabled()) }
    var isStealthCoverEnabled by remember(vaultMode) { mutableStateOf(repository.isStealthCoverToggleEnabled()) }
    var isDeviceAdminActive by remember(vaultMode) { mutableStateOf(isLikkhoDeviceAdminActive(context)) }
    var todoRetentionDays by remember(vaultMode) { mutableIntStateOf(repository.getTodoRetentionDays()) }
    var isUpdatingRetention by remember { mutableStateOf(false) }

    // Homepage Clock & Days Counter prefs
    var dateFormatPattern by remember(vaultMode) { mutableStateOf(repository.getHomepageDateFormat()) }
    var timeFormatPattern by remember(vaultMode) { mutableStateOf(repository.getHomepageTimeFormat()) }
    var daysCounterEnabled by remember(vaultMode) { mutableStateOf(repository.isDaysCounterEnabled()) }
    var daysCounterMode by remember(vaultMode) { mutableStateOf(repository.getDaysCounterMode()) }
    var daysCounterStartMs by remember(vaultMode) { mutableLongStateOf(repository.getDaysCounterStartDateMs()) }
    var daysCounterTargetDays by remember(vaultMode) { mutableIntStateOf(repository.getDaysCounterTargetDays()) }
    var draftDaysCounterEnabled by remember(vaultMode) { mutableStateOf(daysCounterEnabled) }
    var draftDaysCounterMode by remember(vaultMode) { mutableStateOf(daysCounterMode) }
    var draftDaysCounterStartMs by remember(vaultMode) { mutableLongStateOf(daysCounterStartMs) }
    var draftDaysCounterTargetDays by remember(vaultMode) { mutableIntStateOf(daysCounterTargetDays) }
    var showDateFormatDialog by remember { mutableStateOf(false) }
    var showTimeFormatDialog by remember { mutableStateOf(false) }
    var showDaysCounterDialog by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showTodoRetentionDialog by remember { mutableStateOf(false) }

    // Passcode setup dialog state (supports both Everyday vault PIN and Secret Writing PIN / 10s-hold covert gesture)
    var showPasscodeDialog by remember { mutableStateOf(false) }
    var isDecoyPinTarget by remember { mutableStateOf(false) }

    // Legacy Diaries migration confirmation (Secret Writing Mode only)
    var showLegacyMigrateDialog by remember { mutableStateOf(false) }
    var isMigratingLegacy by remember { mutableStateOf(false) }

    // Update checker state
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateModalResult by remember { mutableStateOf<GithubUpdateCheckResult?>(null) }

    // Per-space Auto Backup state
    val lifecycleOwner = LocalLifecycleOwner.current
    var autoBackupState by remember(vaultMode) { mutableStateOf(repository.getAutoBackupState(vaultMode)) }
    var autoBackupSafState by remember(vaultMode) { mutableStateOf(repository.getSafFolderLinkState(vaultMode)) }
    var autoBackupRequiresKey by remember(vaultMode) {
        mutableStateOf(!repository.getEncryptionKeyHintHash(vaultMode).isNullOrBlank())
    }
    var autoBackupFolderLockedByKey by remember(vaultMode) { mutableStateOf(false) }
    var showAutoBackupDialog by remember { mutableStateOf(false) }

    // Voice Quick Notes storage viewer state (Main Space only)
    var showVoiceStorageDialog by remember { mutableStateOf(false) }
    var voiceStorageStats by remember(vaultMode) { mutableStateOf<VoiceAudioStorageStats?>(null) }
    var isLoadingVoiceStorage by remember { mutableStateOf(false) }

    // Encrypted Passwords Export & Import/View state (Main Space only)
    var showPasswordExportKeyDialog by remember { mutableStateOf(false) }
    var pendingPasswordExportKey by remember { mutableStateOf<String?>(null) }
    var showPasswordImportKeyDialog by remember { mutableStateOf(false) }
    var pendingPasswordImportRaw by remember { mutableStateOf<String?>(null) }
    var importedPasswordArchive by remember { mutableStateOf<DecryptedPasswordArchive?>(null) }
    var isProcessingPasswordArchive by remember { mutableStateOf(false) }
    var showMissingBackupKeyNotice by remember { mutableStateOf(false) }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onSystemPickerStateChanged(false)
        val active = isLikkhoDeviceAdminActive(context)
        isDeviceAdminActive = active
        statusToast = if (active) {
            "Uninstall protection enabled."
        } else {
            "Uninstall protection was not enabled."
        }
    }

    val exportPasswordsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        onSystemPickerStateChanged(false)
        val keyForExport = pendingPasswordExportKey
        pendingPasswordExportKey = null
        if (uri == null || keyForExport.isNullOrBlank()) return@rememberLauncherForActivityResult

        isProcessingPasswordArchive = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val snapshot = repository.loadSavedPasswords(VaultMode.PRIMARY)
                    val encryptedPayload = PasswordArchiveCrypto.encrypt(snapshot, keyForExport)
                    val os = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw java.io.IOException("Unable to open destination file.")
                    os.use { out ->
                        out.write(encryptedPayload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                    snapshot.size
                }
            }
            isProcessingPasswordArchive = false
            result.fold(
                onSuccess = { count ->
                    statusToast = "Exported $count encrypted ${if (count == 1) "password" else "passwords"}."
                },
                onFailure = { err ->
                    statusToast = err.message ?: "Failed to export passwords."
                }
            )
        }
    }

    val importPasswordsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        onSystemPickerStateChanged(false)
        if (uri == null) return@rememberLauncherForActivityResult

        isProcessingPasswordArchive = true
        scope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw java.io.IOException("Unable to read selected file.")
                    val bytes = stream.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_PASSWORD_ARCHIVE_BYTES) {
                                throw IllegalArgumentException("Selected file is too large.")
                            }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    }
                    val raw = String(bytes, Charsets.UTF_8)
                    if (!PasswordArchiveCrypto.hasValidHeader(raw)) {
                        throw IllegalArgumentException(
                            "Invalid file. Only Likkho encrypted password files (.${PasswordArchiveCrypto.FILE_EXTENSION}) can be opened."
                        )
                    }
                    raw
                }
            }
            isProcessingPasswordArchive = false
            readResult.fold(
                onSuccess = { raw ->
                    pendingPasswordImportRaw = raw
                    showPasswordImportKeyDialog = true
                },
                onFailure = { err ->
                    statusToast = err.message ?: "Unable to open selected file."
                }
            )
        }
    }

    suspend fun refreshAutoBackupState() {
        val freshState = withContext(Dispatchers.IO) { repository.getAutoBackupState(vaultMode) }
        val freshSaf = withContext(Dispatchers.IO) { repository.getSafFolderLinkState(vaultMode) }
        val hasSavedKey = withContext(Dispatchers.IO) {
            !repository.getEncryptionKeyHintHash(vaultMode).isNullOrBlank()
        }
        val lockedByKey = freshSaf.treeUri?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val inspect = streamCryptoEngine.inspectSafBackup(vaultMode, uri)
                    inspect.exists && inspect.requiresCustomKey
                }.getOrDefault(false)
            }
        } ?: false
        autoBackupState = freshState
        autoBackupSafState = freshSaf
        autoBackupFolderLockedByKey = lockedByKey
        autoBackupRequiresKey = hasSavedKey || lockedByKey
    }

    suspend fun refreshVoiceStorageStats() {
        if (vaultMode != VaultMode.PRIMARY) return
        isLoadingVoiceStorage = true
        try {
            voiceStorageStats = withContext(Dispatchers.IO) {
                repository.computeVoiceAudioStorageStats(VaultMode.PRIMARY)
            }
        } finally {
            isLoadingVoiceStorage = false
        }
    }

    LaunchedEffect(vaultMode, currentSubPage) {
        if (currentSubPage == SettingsSubPage.MAIN) {
            refreshAutoBackupState()
            if (vaultMode == VaultMode.PRIMARY) {
                refreshVoiceStorageStats()
            }
        }
    }

    DisposableEffect(lifecycleOwner, vaultMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    isDeviceAdminActive = isLikkhoDeviceAdminActive(context)
                    refreshAutoBackupState()
                    if (vaultMode == VaultMode.PRIMARY) {
                        refreshVoiceStorageStats()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(statusToast) {
        if (statusToast != null) {
            delay(3200L)
            statusToast = null
        }
    }

    fun openPasscodeDialog(covertDecoy: Boolean) {
        isDecoyPinTarget = covertDecoy || (vaultMode == VaultMode.DECOY)
        showPasscodeDialog = true
    }

    fun handleBiometricToggle(enable: Boolean) {
        if (vaultMode == VaultMode.DECOY) return
        if (!hasPrimaryPasscode) {
            statusToast = "Please set an App Passcode first."
            return
        }
        if (!enable) {
            repository.setBiometricEnabled(false)
            isBiometricEnabled = false
            statusToast = "Biometric Unlock disabled."
            return
        }
        val activity = context.findSettingsFragmentActivity()
        if (activity == null) {
            statusToast = "Biometric prompt unavailable in current host."
            return
        }
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            statusToast = "No enrolled biometrics found on this device."
            return
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSystemPickerStateChanged(false)
                    repository.setBiometricEnabled(true)
                    isBiometricEnabled = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    statusToast = "Biometric Unlock enabled."
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onSystemPickerStateChanged(false)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        statusToast = errString.toString()
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Enable Biometric Unlock")
            .setSubtitle("Verify your fingerprint or face to enable biometric unlock")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(authenticators)
            .build()
        onSystemPickerStateChanged(true)
        try {
            prompt.authenticate(info)
        } catch (_: Exception) {
            onSystemPickerStateChanged(false)
            statusToast = "Unable to open biometric prompt."
        }
    }

    fun handleCheckForUpdates() {
        if (isCheckingUpdate) return
        isCheckingUpdate = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { fetchLatestGithubRelease() }
            isCheckingUpdate = false
            if (result.error != null) {
                statusToast = result.error
            } else if (!result.hasUpdate) {
                statusToast = "You are on the latest version (v$APP_CURRENT_VERSION)."
            } else {
                updateModalResult = result
            }
        }
    }

    fun openStartDatePicker() {
        showStartDatePicker = true
    }

    fun openEndDatePicker() {
        showEndDatePicker = true
    }

    when (currentSubPage) {
        SettingsSubPage.THEMES -> {
            ThemesSubScreen(
                selectedThemeMode = themeMode,
                onSelectTheme = { selected ->
                    repository.setThemeMode(selected)
                    onSelectThemeMode(selected)
                },
                onBack = { currentSubPage = SettingsSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        SettingsSubPage.EVERYDAY_VAULT -> {
            if (vaultMode == VaultMode.PRIMARY) {
                EverydayVaultSubScreen(
                    documents = documents,
                    savedPasswords = savedPasswords,
                    repository = repository,
                    selectedSection = vaultSubSection,
                    onSectionChanged = { vaultSubSection = it },
                    onDocumentsUpdated = onDocumentsUpdated,
                    onPasswordsUpdated = onPasswordsUpdated,
                    onSystemPickerStateChanged = onSystemPickerStateChanged,
                    onBack = { currentSubPage = SettingsSubPage.MAIN },
                    modifier = modifier
                )
                return
            } else {
                currentSubPage = SettingsSubPage.MAIN
            }
        }

        SettingsSubPage.BACKUP_RESTORE -> {
            BackupRestoreScreen(
                vaultMode = vaultMode,
                logs = logs,
                repository = repository,
                streamCryptoEngine = streamCryptoEngine,
                onBundleRestored = onBundleRestored,
                onSystemPickerStateChanged = onSystemPickerStateChanged,
                onBack = { currentSubPage = SettingsSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        SettingsSubPage.BACKED_UP_DIARIES -> {
            if (vaultMode == VaultMode.DECOY) {
                BackedUpDiariesScreen(
                    vaultMode = vaultMode,
                    repository = repository,
                    streamCryptoEngine = streamCryptoEngine,
                    mediaEngine = mediaEngine,
                    onRestoreSingleDiary = onRestoreSingleDiary,
                    onSystemPickerStateChanged = onSystemPickerStateChanged,
                    onBack = { currentSubPage = SettingsSubPage.MAIN },
                    modifier = modifier
                )
                return
            } else {
                currentSubPage = SettingsSubPage.MAIN
            }
        }

        SettingsSubPage.LEGAL_ABOUT -> {
            LegalAndAboutSubScreen(
                vaultMode = vaultMode,
                repository = repository,
                exportEngine = exportEngine,
                onClearAllDataCompleted = onClearAllDataCompleted,
                onBack = { currentSubPage = SettingsSubPage.MAIN },
                modifier = modifier
            )
            return
        }

        SettingsSubPage.MAIN -> Unit
    }

    BackHandler {
        when {
            showStartDatePicker -> showStartDatePicker = false
            showEndDatePicker -> showEndDatePicker = false
            showVoiceStorageDialog -> showVoiceStorageDialog = false
            showAutoBackupDialog -> showAutoBackupDialog = false
            showPasscodeDialog -> showPasscodeDialog = false
            showDaysCounterDialog -> showDaysCounterDialog = false
            showDateFormatDialog -> showDateFormatDialog = false
            showTimeFormatDialog -> showTimeFormatDialog = false
            showTodoRetentionDialog -> if (!isUpdatingRetention) showTodoRetentionDialog = false
            showLegacyMigrateDialog -> if (!isMigratingLegacy) showLegacyMigrateDialog = false
            updateModalResult != null -> updateModalResult = null
            else -> onBack()
        }
    }

    // ==================== Main Settings Layout ====================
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
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Settings",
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Group 0 (Main Space only): Personal Vault (Documents & Passwords moved from homepage)
            if (vaultMode == VaultMode.PRIMARY) {
                SettingsGroup(title = "PERSONAL VAULT") {
                    SettingsNavRow(
                        icon = Icons.Outlined.Description,
                        title = "Documents & Passwords",
                        subtitle = "${documents.size} documents · ${savedPasswords.size} passwords",
                        onClick = {
                            currentSubPage = SettingsSubPage.EVERYDAY_VAULT
                        }
                    )
                }

                val currentDateSample = remember(dateFormatPattern) {
                    HOMEPAGE_DATE_FORMAT_OPTIONS.firstOrNull { it.first == dateFormatPattern }?.second
                        ?: runCatching {
                            SimpleDateFormat(dateFormatPattern, Locale.ENGLISH).format(Date())
                        }.getOrDefault(dateFormatPattern)
                }
                val currentTimeLabel = remember(timeFormatPattern) {
                    HOMEPAGE_TIME_FORMAT_OPTIONS.firstOrNull { it.first == timeFormatPattern }?.second
                        ?: timeFormatPattern
                }
                val startDateFormatted = remember(daysCounterStartMs, dateFormatPattern) {
                    runCatching {
                        SimpleDateFormat(dateFormatPattern, Locale.ENGLISH).format(Date(daysCounterStartMs))
                    }.getOrElse {
                        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(daysCounterStartMs))
                    }
                }
                val daysCounterSummary = remember(
                    daysCounterEnabled,
                    daysCounterMode,
                    startDateFormatted,
                    daysCounterTargetDays
                ) {
                    if (!daysCounterEnabled) {
                        "Off · Tap to enable and configure"
                    } else if (daysCounterMode == NativeVaultRepository.DAYS_COUNTER_MODE_UNTIL) {
                        "On · $daysCounterTargetDays days from $startDateFormatted"
                    } else {
                        "On · Counting from $startDateFormatted"
                    }
                }

                // Homepage Clock & Days Counter
                val activeDateTimeFont = LikkhoTheme.dateTimeFont
                SettingsGroup(title = "HOMEPAGE CLOCK & DAYS COUNTER") {
                    SettingsNavRow(
                        icon = Icons.Outlined.EventNote,
                        title = "Date Format",
                        subtitle = currentDateSample,
                        subtitleFontFamily = activeDateTimeFont,
                        onClick = { showDateFormatDialog = true }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsNavRow(
                        icon = Icons.Outlined.Schedule,
                        title = "Time Format",
                        subtitle = currentTimeLabel,
                        subtitleFontFamily = activeDateTimeFont,
                        onClick = { showTimeFormatDialog = true }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsNavRow(
                        icon = Icons.Outlined.EventNote,
                        title = "Show Days Counter",
                        subtitle = daysCounterSummary,
                        onClick = {
                            draftDaysCounterEnabled = daysCounterEnabled
                            draftDaysCounterMode = daysCounterMode
                            draftDaysCounterStartMs = daysCounterStartMs
                            draftDaysCounterTargetDays = daysCounterTargetDays
                            showDaysCounterDialog = true
                        }
                    )
                }
            }

            // Group 1: Appearance
            SettingsGroup(title = "APPEARANCE") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentSubPage = SettingsSubPage.THEMES }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Themes",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = colors.text
                        )
                        Text(
                            text = themeMode.displayName,
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .border(1.dp, colors.border)
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(modifier = Modifier.size(10.dp).background(colors.bg).border(0.5.dp, colors.hairline))
                        Box(modifier = Modifier.size(10.dp).background(colors.surface).border(0.5.dp, colors.hairline))
                        Box(modifier = Modifier.size(10.dp).background(colors.accent))
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Group 2: Security & Privacy
            SettingsGroup(title = "SECURITY & PRIVACY") {
                val activePasscodeEnabled = if (vaultMode == VaultMode.DECOY) hasDecoyPasscode else hasPrimaryPasscode
                // Everyday PIN row preserves covert 10-second continuous hold gesture in Primary vault with zero UI hints
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(vaultMode, hasPrimaryPasscode) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downPos = down.position
                                var holdTriggered = false
                                var cancelledByMove = false
                                val touchSlop = viewConfiguration.touchSlop

                                val holdJob = if (vaultMode == VaultMode.PRIMARY && hasPrimaryPasscode) {
                                    scope.launch {
                                        delay(10_000L)
                                        if (!cancelledByMove) {
                                            holdTriggered = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            openPasscodeDialog(covertDecoy = true)
                                        }
                                    }
                                } else {
                                    null
                                }

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) {
                                        holdJob?.cancel()
                                        if (!holdTriggered && !cancelledByMove) {
                                            openPasscodeDialog(covertDecoy = false)
                                        }
                                        break
                                    }
                                    val dist = hypot(
                                        (change.position.x - downPos.x).toDouble(),
                                        (change.position.y - downPos.y).toDouble()
                                    ).toFloat()
                                    if (dist > touchSlop) {
                                        cancelledByMove = true
                                        holdJob?.cancel()
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (vaultMode == VaultMode.DECOY) "Secret Writing Passcode" else "Set Passcode",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = colors.text
                        )
                        Text(
                            text = when {
                                vaultMode == VaultMode.DECOY && activePasscodeEnabled ->
                                    "Enabled (Manual PIN only · Biometrics disabled)"
                                vaultMode == VaultMode.DECOY ->
                                    "Off (Protect Secret Writing with a manual 4–6 digit PIN)"
                                activePasscodeEnabled ->
                                    "Enabled (Tap to Change or Remove)"
                                else ->
                                    "Off (Protect Everyday vault with a 4–6 digit PIN)"
                            },
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            color = colors.muted
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (vaultMode == VaultMode.PRIMARY) {
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Fingerprint,
                        title = "Biometric Unlock",
                        subtitle = if (hasPrimaryPasscode) {
                            "Unlock Everyday vault with fingerprint or face"
                        } else {
                            "Set an Everyday passcode first to enable"
                        },
                        checked = isBiometricEnabled,
                        enabled = hasPrimaryPasscode,
                        onCheckedChange = { handleBiometricToggle(it) }
                    )

                    if (hasPrimaryPasscode && hasDecoyPasscode) {
                        HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                        SettingsSwitchRow(
                            icon = Icons.Outlined.VisibilityOff,
                            title = "Stealth Cover Screen",
                            subtitle = if (isStealthCoverEnabled) {
                                "Opens Dictionary & Wikipedia before PIN lock screen"
                            } else {
                                "Off (Opens PIN lock screen directly)"
                            },
                            checked = isStealthCoverEnabled,
                            enabled = true,
                            onCheckedChange = { enabled ->
                                isStealthCoverEnabled = enabled
                                repository.setStealthCoverToggleEnabled(enabled)
                                statusToast = if (enabled) {
                                    "Stealth cover enabled."
                                } else {
                                    "Stealth cover disabled."
                                }
                            }
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Shield,
                        title = "Uninstall Protection",
                        subtitle = if (isDeviceAdminActive) {
                            "Active (Device Admin prevents accidental uninstall)"
                        } else {
                            "Off (Allow Device Admin to prevent accidental delete)"
                        },
                        checked = isDeviceAdminActive,
                        enabled = true,
                        onCheckedChange = { enable ->
                            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                            val adminComp = ComponentName(context, DEVICE_ADMIN_RECEIVER_CLASS)
                            if (dpm == null) {
                                statusToast = "Device Admin service unavailable."
                            } else if (!enable) {
                                runCatching {
                                    if (dpm.isAdminActive(adminComp)) {
                                        dpm.removeActiveAdmin(adminComp)
                                    }
                                    isDeviceAdminActive = isLikkhoDeviceAdminActive(context)
                                    statusToast = "Uninstall protection disabled."
                                }.onFailure {
                                    statusToast = "Disable Likkho in Android Device Admin Settings."
                                }
                            } else {
                                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                    putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp)
                                    putExtra(
                                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                        "Prevents accidental uninstallation of Likkho. No lock, wipe, or password control permissions are requested."
                                    )
                                }
                                onSystemPickerStateChanged(true)
                                runCatching {
                                    deviceAdminLauncher.launch(intent)
                                }.onFailure {
                                    onSystemPickerStateChanged(false)
                                    statusToast = "Unable to open Device Admin screen."
                                }
                            }
                        }
                    )
                }
            }

            // Legacy Data Migration (Secret Writing Mode ONLY when older Primary diaries exist)
            if (vaultMode == VaultMode.DECOY && legacyPrimaryLogsCount > 0) {
                SettingsGroup(title = "LEGACY DATA MIGRATION") {
                    SettingsNavRow(
                        icon = Icons.Outlined.DriveFileMove,
                        title = "Move Legacy Diaries Here",
                        subtitle = "Import $legacyPrimaryLogsCount older ${if (legacyPrimaryLogsCount == 1) "diary" else "diaries"} safely into Secret Writing",
                        onClick = { showLegacyMigrateDialog = true }
                    )
                }
            }

            // Group 3: To-Do Auto-Retention (Main Space only)
            if (vaultMode == VaultMode.PRIMARY) {
                SettingsGroup(title = "TO-DO AUTO-RETENTION") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTodoRetentionDialog = true }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Keep Unpinned To-Dos For",
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = colors.text
                            )
                            Text(
                                text = "Currently ${formatTodoRetentionLabel(todoRetentionDays)} · Tap to change",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 12.sp,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(colors.surface)
                                .border(1.dp, colors.border)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = formatTodoRetentionBadge(todoRetentionDays),
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = colors.accent
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Group 4: Backup (Strictly isolated by vault mode)
            if (vaultMode == VaultMode.PRIMARY) {
                SettingsGroup(title = "BACKUP") {
                    SettingsNavRow(
                        icon = Icons.Outlined.Restore,
                        title = "Backup & Restore",
                        subtitle = "Hybrid LKSTRM03 encrypted backup to .lk_store folder",
                        onClick = { currentSubPage = SettingsSubPage.BACKUP_RESTORE }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsAutoBackupRow(
                        state = autoBackupState,
                        onClick = {
                            scope.launch {
                                refreshAutoBackupState()
                                showAutoBackupDialog = true
                            }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsNavRow(
                        icon = Icons.Outlined.Storage,
                        title = "Voice Notes Storage",
                        subtitle = voiceStorageStats?.let { st ->
                            val backupSummary = if (st.backupFolderLinked) {
                                "${st.backupFileCount} backup (${formatCompactAudioSize(st.backupTotalBytes)})"
                            } else {
                                "backup not linked"
                            }
                            "${st.localFileCount} in-app (${formatCompactAudioSize(st.localTotalBytes)}) · $backupSummary"
                        } ?: "Check audio storage in app & backup folder",
                        onClick = {
                            showVoiceStorageDialog = true
                            scope.launch { refreshVoiceStorageStats() }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsNavRow(
                        icon = Icons.Outlined.Download,
                        title = "Export Passwords",
                        subtitle = when {
                            isProcessingPasswordArchive -> "Processing encrypted password file..."
                            savedPasswords.isEmpty() -> "No saved passwords to export"
                            else -> "Save ${savedPasswords.size} passwords to encrypted .likkhopw file"
                        },
                        onClick = {
                            if (isProcessingPasswordArchive) {
                                Unit
                            } else if (savedPasswords.isEmpty()) {
                                statusToast = "No saved passwords to export."
                            } else if (repository.getEncryptionKeyHintHash(VaultMode.PRIMARY).isNullOrBlank()) {
                                showMissingBackupKeyNotice = true
                            } else {
                                showPasswordExportKeyDialog = true
                            }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsNavRow(
                        icon = Icons.Outlined.UploadFile,
                        title = "Import / View Passwords",
                        subtitle = if (isProcessingPasswordArchive) {
                            "Reading encrypted password file..."
                        } else {
                            "Open an encrypted .likkhopw file with your backup key"
                        },
                        onClick = {
                            if (isProcessingPasswordArchive) {
                                Unit
                            } else if (repository.getEncryptionKeyHintHash(VaultMode.PRIMARY).isNullOrBlank()) {
                                showMissingBackupKeyNotice = true
                            } else {
                                onSystemPickerStateChanged(true)
                                runCatching {
                                    importPasswordsLauncher.launch(arrayOf("*/*"))
                                }.onFailure {
                                    onSystemPickerStateChanged(false)
                                    statusToast = "Unable to open file picker."
                                }
                            }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface.copy(alpha = 0.6f))
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "BACKUP SCOPE",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            color = colors.muted
                        )
                        Text(
                            text = "Included: Quick Notes · Voice Audio · Documents · Passwords",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.text
                        )
                        Text(
                            text = "Excluded (device-only): To-Dos stay local and auto-clean per retention settings.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = colors.muted
                        )
                    }
                }
            } else {
                SettingsGroup(title = "VAULT & BACKUP") {
                    SettingsNavRow(
                        icon = Icons.Outlined.Restore,
                        title = "Backup & Restore",
                        subtitle = "Hybrid LKSTRM03 streaming backup to .lk_store folder",
                        onClick = { currentSubPage = SettingsSubPage.BACKUP_RESTORE }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsAutoBackupRow(
                        state = autoBackupState,
                        onClick = {
                            scope.launch {
                                refreshAutoBackupState()
                                showAutoBackupDialog = true
                            }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                    SettingsNavRow(
                        icon = Icons.Outlined.Book,
                        title = "Backed-up Diaries",
                        subtitle = "Read or restore entries directly from your vault backup",
                        onClick = { currentSubPage = SettingsSubPage.BACKED_UP_DIARIES }
                    )
                }
            }

            // Group 4: About & Updates
            SettingsGroup(title = "ABOUT & UPDATES") {
                SettingsNavRow(
                    icon = Icons.Outlined.Info,
                    title = "Legal, About & Data Notice",
                    subtitle = "Privacy policy, security architecture, .zip export & reset",
                    onClick = { currentSubPage = SettingsSubPage.LEGAL_ABOUT }
                )
                HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isCheckingUpdate) { handleCheckForUpdates() }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCheckingUpdate) "Checking for Updates..." else "Check for Updates",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = colors.text
                        )
                        Text(
                            text = "Compare against latest GitHub APK release",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 12.sp,
                            color = colors.muted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(colors.surface)
                            .border(1.dp, colors.border)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "v$APP_CURRENT_VERSION",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.accent
                        )
                    }
                }
            }
        }
        }

        LikkhoFloatingToast(
            message = statusToast,
            zIndex = 120f,
            onDismiss = { statusToast = null }
        )
    }

    // ==================== Passcode Dialog (Everyday or Secret) ====================
    if (showPasscodeDialog) {
        PasscodeSetupDialog(
            isDecoyTarget = isDecoyPinTarget,
            hasExistingPin = if (isDecoyPinTarget) hasDecoyPasscode else hasPrimaryPasscode,
            repository = repository,
            onSaved = {
                hasPrimaryPasscode = repository.hasPrimaryPasscode()
                hasDecoyPasscode = repository.hasDecoyPasscode()
                isStealthCoverEnabled = repository.isStealthCoverToggleEnabled()
                showPasscodeDialog = false
                statusToast = "Passcode saved."
            },
            onRemoved = { removedDecoy ->
                hasPrimaryPasscode = repository.hasPrimaryPasscode()
                hasDecoyPasscode = repository.hasDecoyPasscode()
                isBiometricEnabled = repository.isBiometricEnabled()
                isStealthCoverEnabled = repository.isStealthCoverToggleEnabled()
                showPasscodeDialog = false
                if (removedDecoy && vaultMode == VaultMode.DECOY) {
                    onSwitchedToPrimaryVault()
                }
                statusToast = "Passcode removed."
            },
            onDismiss = { showPasscodeDialog = false }
        )
    }

    // ==================== Missing Backup Encryption Key Dialog ====================
    if (showMissingBackupKeyNotice) {
        LikkhoHairlineDialog(
            onDismissRequest = { showMissingBackupKeyNotice = false },
            title = "Backup Key Required",
            subtitle = "ENCRYPTED PASSWORDS",
            leadingIcon = Icons.Outlined.Key,
            maxWidth = 400.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Close",
                    onClick = { showMissingBackupKeyNotice = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Open Backup Settings",
                    onClick = {
                        showMissingBackupKeyNotice = false
                        currentSubPage = SettingsSubPage.BACKUP_RESTORE
                    }
                )
            }
        ) {
            Text(
                text = "Set your backup encryption key in Backup & Restore first. Password export and import files only unlock in Likkho with that exact backup key.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }

    // ==================== Export Passwords Key Verification Dialog ====================
    if (showPasswordExportKeyDialog) {
        BackupKeyPromptDialog(
            title = "Export Encrypted Passwords",
            subtitle = "VERIFY BACKUP KEY",
            description = "Enter your backup encryption key to encrypt ${savedPasswords.size} saved passwords into a .${PasswordArchiveCrypto.FILE_EXTENSION} file.",
            confirmLabel = "Choose Save Location",
            repository = repository,
            vaultMode = VaultMode.PRIMARY,
            onVerified = { verifiedKey ->
                showPasswordExportKeyDialog = false
                pendingPasswordExportKey = verifiedKey
                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                onSystemPickerStateChanged(true)
                runCatching {
                    exportPasswordsLauncher.launch("likkho-passwords-$stamp.${PasswordArchiveCrypto.FILE_EXTENSION}")
                }.onFailure {
                    onSystemPickerStateChanged(false)
                    pendingPasswordExportKey = null
                    statusToast = "Unable to open save dialog."
                }
            },
            onDismiss = { showPasswordExportKeyDialog = false }
        )
    }

    // ==================== Import / View Passwords Key Verification Dialog ====================
    val importRawSnapshot = pendingPasswordImportRaw
    if (showPasswordImportKeyDialog && importRawSnapshot != null) {
        BackupKeyPromptDialog(
            title = "Unlock Password File",
            subtitle = "ENCRYPTED .LIKKHOPW",
            description = "Enter your backup encryption key to decrypt and view this password archive inside Likkho.",
            confirmLabel = "Unlock & View",
            repository = repository,
            vaultMode = VaultMode.PRIMARY,
            rawCiphertextToVerify = importRawSnapshot,
            onDecryptedArchive = { decrypted ->
                showPasswordImportKeyDialog = false
                pendingPasswordImportRaw = null
                importedPasswordArchive = decrypted
            },
            onVerified = { },
            onDismiss = {
                showPasswordImportKeyDialog = false
                pendingPasswordImportRaw = null
            }
        )
    }

    // ==================== Imported Passwords Viewer Dialog ====================
    val openedArchive = importedPasswordArchive
    if (openedArchive != null) {
        ImportedPasswordsViewerDialog(
            archive = openedArchive,
            existingPasswords = savedPasswords,
            onMergePasswords = { merged, addedCount ->
                onPasswordsUpdated(merged)
                scope.launch(Dispatchers.IO) {
                    repository.saveSavedPasswords(VaultMode.PRIMARY, merged)
                }
                importedPasswordArchive = null
                statusToast = if (addedCount > 0) {
                    "Imported $addedCount new ${if (addedCount == 1) "password" else "passwords"}."
                } else {
                    "All passwords from this file are already saved."
                }
            },
            onCopied = { label ->
                statusToast = "$label copied to clipboard."
            },
            onDismiss = { importedPasswordArchive = null }
        )
    }

    // ==================== Legacy Diaries Migration Confirm Dialog ====================
    if (showLegacyMigrateDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { if (!isMigratingLegacy) showLegacyMigrateDialog = false },
            title = "Move Legacy Diaries?",
            subtitle = "IMPORT TO SECRET WRITING",
            leadingIcon = Icons.Outlined.DriveFileMove,
            dismissEnabled = !isMigratingLegacy,
            maxWidth = 410.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    enabled = !isMigratingLegacy,
                    onClick = { showLegacyMigrateDialog = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = if (isMigratingLegacy) "Moving..." else "Move Here",
                    enabled = !isMigratingLegacy,
                    onClick = {
                        isMigratingLegacy = true
                        scope.launch {
                            val (addedCount, updatedLogs) = withContext(Dispatchers.IO) {
                                val added = repository.migrateLegacyPrimaryLogsToSecretVault(removeFromPrimary = true)
                                added to repository.loadLogs(VaultMode.DECOY)
                            }
                            isMigratingLegacy = false
                            showLegacyMigrateDialog = false
                            onLegacyPrimaryLogsMigrated(updatedLogs)
                            statusToast = if (addedCount > 0) {
                                "Moved $addedCount legacy ${if (addedCount == 1) "diary" else "diaries"} into Secret Writing."
                            } else {
                                "Legacy diaries synced into Secret Writing."
                            }
                        }
                    }
                )
            }
        ) {
            Text(
                text = "$legacyPrimaryLogsCount older ${if (legacyPrimaryLogsCount == 1) "diary was" else "diaries were"} found in standard storage from an earlier app version.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
            Text(
                text = "Moving them transfers all entries cleanly into Secret Writing while removing them from Everyday storage.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.muted
            )
        }
    }

    // ==================== Date Format Pop-up ====================
    if (showDateFormatDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { showDateFormatDialog = false },
            title = "Date Format",
            subtitle = "HOMEPAGE CLOCK",
            leadingIcon = Icons.Outlined.EventNote,
            maxWidth = 400.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Close",
                    onClick = { showDateFormatDialog = false }
                )
            }
        ) {
            val activeDateTimeFont = LikkhoTheme.dateTimeFont
            HOMEPAGE_DATE_FORMAT_OPTIONS.forEach { (pattern, sample) ->
                val selected = dateFormatPattern == pattern
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (selected) colors.accent.copy(alpha = 0.12f)
                            else colors.surface
                        )
                        .border(
                            1.dp,
                            if (selected) colors.accent else colors.border
                        )
                        .clickable {
                            repository.setHomepageDateFormat(pattern)
                            dateFormatPattern = pattern
                            onHomepageClockSettingsChanged()
                            showDateFormatDialog = false
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = sample,
                            fontFamily = activeDateTimeFont,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (selected) colors.accent else colors.text
                        )
                        Text(
                            text = pattern,
                            fontFamily = activeDateTimeFont,
                            fontSize = 10.sp,
                            color = colors.muted
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // ==================== Time Format Pop-up ====================
    if (showTimeFormatDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { showTimeFormatDialog = false },
            title = "Time Format",
            subtitle = "WITH SECONDS",
            leadingIcon = Icons.Outlined.Schedule,
            maxWidth = 400.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Close",
                    onClick = { showTimeFormatDialog = false }
                )
            }
        ) {
            val activeDateTimeFont = LikkhoTheme.dateTimeFont
            HOMEPAGE_TIME_FORMAT_OPTIONS.forEach { (pattern, label) ->
                val selected = timeFormatPattern == pattern
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (selected) colors.accent.copy(alpha = 0.12f)
                            else colors.surface
                        )
                        .border(
                            1.dp,
                            if (selected) colors.accent else colors.border
                        )
                        .clickable {
                            repository.setHomepageTimeFormat(pattern)
                            timeFormatPattern = pattern
                            onHomepageClockSettingsChanged()
                            showTimeFormatDialog = false
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        fontFamily = activeDateTimeFont,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (selected) colors.accent else colors.text
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // ==================== Days Counter Pop-up ====================
    if (showDaysCounterDialog) {
        val dialogStartFormatted = remember(draftDaysCounterStartMs, dateFormatPattern) {
            runCatching {
                SimpleDateFormat(dateFormatPattern, Locale.ENGLISH).format(Date(draftDaysCounterStartMs))
            }.getOrElse {
                SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(draftDaysCounterStartMs))
            }
        }
        val daysCounterEndMs = remember(draftDaysCounterStartMs, draftDaysCounterTargetDays) {
            Calendar.getInstance().apply {
                timeInMillis = draftDaysCounterStartMs
                add(Calendar.DAY_OF_YEAR, draftDaysCounterTargetDays.coerceAtLeast(1))
            }.timeInMillis
        }
        val dialogEndFormatted = remember(daysCounterEndMs, dateFormatPattern) {
            runCatching {
                SimpleDateFormat(dateFormatPattern, Locale.ENGLISH).format(Date(daysCounterEndMs))
            }.getOrElse {
                SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(daysCounterEndMs))
            }
        }
        LikkhoHairlineDialog(
            onDismissRequest = { showDaysCounterDialog = false },
            title = "Days Counter",
            subtitle = "HOMEPAGE CLOCK CORNER",
            leadingIcon = Icons.Outlined.EventNote,
            maxWidth = 420.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { showDaysCounterDialog = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Done",
                    onClick = {
                        repository.setDaysCounterEnabled(draftDaysCounterEnabled)
                        repository.setDaysCounterMode(draftDaysCounterMode)
                        repository.setDaysCounterStartDateMs(draftDaysCounterStartMs)
                        repository.setDaysCounterTargetDays(draftDaysCounterTargetDays)
                        daysCounterEnabled = repository.isDaysCounterEnabled()
                        daysCounterMode = repository.getDaysCounterMode()
                        daysCounterStartMs = repository.getDaysCounterStartDateMs()
                        daysCounterTargetDays = repository.getDaysCounterTargetDays()
                        onHomepageClockSettingsChanged()
                        showDaysCounterDialog = false
                    }
                )
            }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(1.dp, colors.hairline)
                    .clickable {
                        draftDaysCounterEnabled = !draftDaysCounterEnabled
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Show Days Counter",
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.text
                    )
                    Text(
                        text = "Display live count at bottom corner of clock",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        color = colors.muted
                    )
                }
                Switch(
                    checked = draftDaysCounterEnabled,
                    onCheckedChange = { enabled ->
                        draftDaysCounterEnabled = enabled
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.accent,
                        uncheckedThumbColor = colors.muted,
                        uncheckedTrackColor = colors.surface,
                        uncheckedBorderColor = colors.border
                    )
                )
            }

            if (draftDaysCounterEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        NativeVaultRepository.DAYS_COUNTER_MODE_SINCE to "Count From Start",
                        NativeVaultRepository.DAYS_COUNTER_MODE_UNTIL to "Target Days"
                    ).forEach { (modeKey, modeLabel) ->
                        val selected = draftDaysCounterMode == modeKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .background(
                                    if (selected) colors.accent.copy(alpha = 0.12f)
                                    else colors.surface
                                )
                                .border(
                                    1.dp,
                                    if (selected) colors.accent else colors.border
                                )
                                .clickable {
                                    draftDaysCounterMode = modeKey
                                }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = modeLabel,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                color = if (selected) colors.accent else colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(1.dp, colors.hairline)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "START DATE (COUNT FROM)",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dialogStartFormatted,
                            fontFamily = LikkhoTheme.dateTimeFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.text
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .background(colors.bg)
                                .border(1.dp, colors.border)
                                .clickable {
                                    draftDaysCounterStartMs = Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, 0)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }.timeInMillis
                                }
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Today",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = colors.text
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .background(colors.accent.copy(alpha = 0.12f))
                                .border(1.dp, colors.accent)
                                .clickable { openStartDatePicker() }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Pick Date",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = colors.accent
                            )
                        }
                    }
                }

                if (draftDaysCounterMode == NativeVaultRepository.DAYS_COUNTER_MODE_UNTIL) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .border(1.dp, colors.hairline)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "END DATE ($draftDaysCounterTargetDays ${if (draftDaysCounterTargetDays == 1) "DAY" else "DAYS"})",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.muted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = dialogEndFormatted,
                                fontFamily = LikkhoTheme.dateTimeFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = colors.text
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .background(colors.accent.copy(alpha = 0.12f))
                                .border(1.dp, colors.accent)
                                .clickable { openEndDatePicker() }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Pick Date",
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
    }

    // ==================== To-Do Auto-Retention Pop-up ====================
    if (showTodoRetentionDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { if (!isUpdatingRetention) showTodoRetentionDialog = false },
            title = "To-Do Auto-Retention",
            subtitle = "KEEP UNPINNED TO-DOS FOR",
            leadingIcon = Icons.Outlined.Schedule,
            dismissEnabled = !isUpdatingRetention,
            maxWidth = 400.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Close",
                    enabled = !isUpdatingRetention,
                    onClick = { showTodoRetentionDialog = false }
                )
            }
        ) {
            Text(
                text = "Expired unpinned to-dos clean up automatically. Pinned to-dos always stay.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = colors.muted
            )
            TODO_RETENTION_OPTIONS.forEach { days ->
                val selected = todoRetentionDays == days
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isUpdatingRetention) 0.6f else 1f)
                        .background(
                            if (selected) colors.accent.copy(alpha = 0.12f)
                            else colors.surface
                        )
                        .border(
                            1.dp,
                            if (selected) colors.accent else colors.border
                        )
                        .clickable(enabled = !isUpdatingRetention) {
                            isUpdatingRetention = true
                            scope.launch {
                                val (afterList, removedCount) = withContext(Dispatchers.IO) {
                                    val before = repository.loadTodos(VaultMode.PRIMARY)
                                    repository.setTodoRetentionDays(days)
                                    val after = repository.pruneExpiredTodos(VaultMode.PRIMARY)
                                    val afterIds = after.map { it.id }.toSet()
                                    val removedIds = before.map { it.id }.filterNot { it in afterIds }
                                    removedIds.forEach {
                                        TodoNotificationScheduler.cancelAllForTodo(context, it)
                                    }
                                    TodoNotificationScheduler.resyncAll(context, after)
                                    after to removedIds.size
                                }
                                todoRetentionDays = days
                                isUpdatingRetention = false
                                showTodoRetentionDialog = false
                                onTodosUpdated(afterList)
                                statusToast = when {
                                    removedCount > 0 ->
                                        "To-Do retention set to ${formatTodoRetentionLabel(days)} · pruned $removedCount expired ${if (removedCount == 1) "to-do" else "to-dos"} (${afterList.size} remaining)."
                                    days == 0 ->
                                        "To-Do retention set to Never · unpinned to-dos kept indefinitely (${afterList.size} kept)."
                                    else ->
                                        "To-Do retention set to ${formatTodoRetentionLabel(days)} · 0 expired to-dos removed (${afterList.size} kept)."
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatTodoRetentionLabel(days),
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (selected) colors.accent else colors.text
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // ==================== Custom Days Counter Date Pickers ====================
    if (showStartDatePicker) {
        val startCal = remember(draftDaysCounterStartMs) {
            Calendar.getInstance().apply { timeInMillis = draftDaysCounterStartMs }
        }
        LikkhoDatePickerDialog(
            initialYear = startCal.get(Calendar.YEAR),
            initialMonth = startCal.get(Calendar.MONTH),
            initialDayOfMonth = startCal.get(Calendar.DAY_OF_MONTH),
            title = "Pick Start Date",
            subtitle = "DAYS COUNTER START",
            onDismiss = { showStartDatePicker = false },
            onConfirm = { year, month, dayOfMonth ->
                val chosen = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                draftDaysCounterStartMs = chosen
                showStartDatePicker = false
            }
        )
    }

    if (showEndDatePicker) {
        val baseCal = remember(draftDaysCounterStartMs, draftDaysCounterTargetDays) {
            Calendar.getInstance().apply {
                timeInMillis = draftDaysCounterStartMs
                add(Calendar.DAY_OF_YEAR, draftDaysCounterTargetDays.coerceAtLeast(1))
            }
        }
        val minEndMs = remember(draftDaysCounterStartMs) {
            Calendar.getInstance().apply {
                timeInMillis = draftDaysCounterStartMs
                add(Calendar.DAY_OF_YEAR, 1)
            }.timeInMillis
        }
        LikkhoDatePickerDialog(
            initialYear = baseCal.get(Calendar.YEAR),
            initialMonth = baseCal.get(Calendar.MONTH),
            initialDayOfMonth = baseCal.get(Calendar.DAY_OF_MONTH),
            title = "Pick End Date",
            subtitle = "DAYS COUNTER TARGET",
            minDateMs = minEndMs,
            onDismiss = { showEndDatePicker = false },
            onConfirm = { year, month, dayOfMonth ->
                val endCal = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val diff = ((endCal - draftDaysCounterStartMs).toDouble() / 86_400_000.0).roundToLong().toInt()
                val clamped = diff.coerceIn(1, 36500)
                draftDaysCounterMode = NativeVaultRepository.DAYS_COUNTER_MODE_UNTIL
                draftDaysCounterTargetDays = clamped
                showEndDatePicker = false
            }
        )
    }

    // ==================== Auto Backup Pop-up ====================
    if (showAutoBackupDialog) {
        AutoBackupConfigDialog(
            vaultMode = vaultMode,
            initialState = autoBackupState,
            safLinkState = autoBackupSafState,
            requiresPersonalKey = autoBackupRequiresKey,
            folderLockedByPersonalKey = autoBackupFolderLockedByKey,
            repository = repository,
            streamCryptoEngine = streamCryptoEngine,
            onOpenBackupRestore = {
                showAutoBackupDialog = false
                currentSubPage = SettingsSubPage.BACKUP_RESTORE
            },
            onStateUpdated = { newState, toastMsg ->
                autoBackupState = newState
                if (toastMsg != null) {
                    statusToast = toastMsg
                }
            },
            onDismiss = { showAutoBackupDialog = false }
        )
    }

    // ==================== Voice Notes Storage Pop-up ====================
    if (showVoiceStorageDialog) {
        val stats = voiceStorageStats
        LikkhoHairlineDialog(
            onDismissRequest = { showVoiceStorageDialog = false },
            title = "Voice Notes Storage",
            subtitle = "VOICE AUDIO · APP & BACKUP",
            leadingIcon = Icons.Outlined.Storage,
            maxWidth = 420.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = if (isLoadingVoiceStorage) "Scanning..." else "Refresh",
                    leadingIcon = Icons.Outlined.Refresh,
                    enabled = !isLoadingVoiceStorage,
                    onClick = { scope.launch { refreshVoiceStorageStats() } }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Close",
                    onClick = { showVoiceStorageDialog = false }
                )
            }
        ) {
            if (isLoadingVoiceStorage && stats == null) {
                LinearProgressIndicator(
                    color = colors.accent,
                    trackColor = colors.hairline,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Scanning in-app and backup voice audio files...",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    color = colors.muted
                )
            } else {
                val safeStats = stats ?: VoiceAudioStorageStats()
                if (isLoadingVoiceStorage) {
                    LinearProgressIndicator(
                        color = colors.accent,
                        trackColor = colors.hairline,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 1. In-app storage breakdown
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(1.dp, colors.border)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "IN-APP STORAGE",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = colors.muted
                    )
                    Text(
                        text = "${formatCompactAudioSize(safeStats.localTotalBytes)} · ${safeStats.localFileCount} ${if (safeStats.localFileCount == 1) "file" else "files"}",
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = colors.text
                    )
                    Text(
                        text = "Stored unencrypted in private app audio folder (.nomedia)",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        color = colors.muted
                    )
                }

                // 2. Backup folder breakdown
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(1.dp, colors.border)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "BACKUP FOLDER STORAGE",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = colors.muted
                    )
                    if (safeStats.backupFolderLinked) {
                        Text(
                            text = "${formatCompactAudioSize(safeStats.backupTotalBytes)} · ${safeStats.backupFileCount} ${if (safeStats.backupFileCount == 1) "file" else "files"}",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = colors.text
                        )
                        Text(
                            text = "${safeStats.backupFolderName.ifBlank { "Selected Folder" }}/voice_notes",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 10.sp,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Locked with your backup key (.lkvn · AES-CTR)",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            color = colors.muted
                        )
                        if (!safeStats.backupError.isNullOrBlank()) {
                            Text(
                                text = safeStats.backupError,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 11.sp,
                                color = colors.crimson
                            )
                        }
                    } else {
                        Text(
                            text = "Not linked",
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = colors.muted
                        )
                        Text(
                            text = "Link a folder in Backup & Restore to store unencrypted audio copies in the same .lk_store folder.",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = colors.muted
                        )
                    }
                }

                // 3. Combined Audio Total
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg)
                        .border(1.dp, colors.hairline)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "TOTAL AUDIO STORAGE",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                        color = colors.muted
                    )
                    Text(
                        text = formatCompactAudioSize(safeStats.combinedTotalBytes),
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = colors.accent
                    )
                }

                // 4. Pin Voice Note Home Screen Shortcut
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .border(1.dp, colors.border)
                        .clickable {
                            val ok = VoiceNoteSystemSync.requestPinHomeScreenShortcut(context)
                            statusToast = if (ok) {
                                "Shortcut pin requested — place Voice Note on your home screen."
                            } else {
                                "Long-press Likkho app icon to access the Voice Note shortcut."
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Pin Voice Note Shortcut to Home Screen",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = colors.accent
                    )
                }
            }
        }
    }

    // ==================== App Update Dialog ====================
    val pendingUpdate = updateModalResult
    if (pendingUpdate != null) {
        AppUpdateDialog(
            result = pendingUpdate,
            onDismiss = { updateModalResult = null }
        )
    }
}

@Composable
private fun SettingsAutoBackupRow(
    state: AutoBackupState,
    onClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val lastTimeLabel = remember(state.lastRunAtMs) {
        if (state.lastRunAtMs > 0L) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(state.lastRunAtMs))
        } else {
            null
        }
    }
    val subtitleText = when {
        state.enabled && state.lastWasError && state.lastStatus.isNotBlank() -> state.lastStatus
        state.enabled -> buildString {
            append("Active · ${state.frequency.displayLabel}")
            if (lastTimeLabel != null) {
                append(" · Last $lastTimeLabel")
            }
        }
        else -> "Automatic scheduled backup · Currently Off"
    }
    val badgeText = if (state.enabled) state.frequency.badgeLabel else "OFF"
    val badgeColor = when {
        state.enabled && state.lastWasError -> colors.crimson
        state.enabled -> colors.accent
        else -> colors.muted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Autorenew,
            contentDescription = null,
            tint = if (state.enabled && state.lastWasError) colors.crimson else colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Auto Backup",
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = colors.text
            )
            Text(
                text = subtitleText,
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                color = if (state.enabled && state.lastWasError) colors.crimson else colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .background(colors.surface)
                .border(1.dp, if (state.enabled) badgeColor.copy(alpha = 0.65f) else colors.border)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = badgeText,
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = badgeColor
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AutoBackupConfigDialog(
    vaultMode: VaultMode,
    initialState: AutoBackupState,
    safLinkState: SafFolderLinkState,
    requiresPersonalKey: Boolean,
    folderLockedByPersonalKey: Boolean,
    repository: NativeVaultRepository,
    streamCryptoEngine: StreamCryptoEngine,
    onOpenBackupRestore: () -> Unit,
    onStateUpdated: (AutoBackupState, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vaultCfg = remember(vaultMode) { VaultConfig.forMode(vaultMode) }
    val spaceLabel = remember(vaultMode) {
        if (vaultMode == VaultMode.DECOY) "Second Space" else "Main Space"
    }

    var draftEnabled by remember(initialState) { mutableStateOf(initialState.enabled) }
    var draftFrequency by remember(initialState) { mutableStateOf(initialState.frequency) }
    var currentStatus by remember(initialState) { mutableStateOf(initialState) }
    var keyInput by remember { mutableStateOf("") }
    var showKeyText by remember { mutableStateOf(false) }
    var reauthorizingKey by remember(initialState, requiresPersonalKey) {
        mutableStateOf(requiresPersonalKey && !initialState.hasAuthorizedPersonalKey)
    }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val hasLinkedFolder = safLinkState.treeUri != null

    suspend fun verifyAndPersistPersonalKeyIfNeeded(cleanKey: String): Boolean {
        if (!requiresPersonalKey) return true
        val needNewKey = !currentStatus.hasAuthorizedPersonalKey || reauthorizingKey || cleanKey.isNotEmpty()
        if (!needNewKey) return true
        if (cleanKey.length < 4) {
            dialogError = "Enter your current Personal Encryption Key (minimum 4 characters) to authorize background Auto Backup."
            return false
        }
        val rem = withContext(Dispatchers.IO) { repository.getRemainingPasscodeCooldownSeconds() }
        if (rem > 0) {
            dialogError = "Too many wrong attempts. Please wait ${rem}s."
            return false
        }
        val hasSavedHash = withContext(Dispatchers.IO) {
            !repository.getEncryptionKeyHintHash(vaultMode).isNullOrBlank()
        }
        if (hasSavedHash) {
            val matches = withContext(Dispatchers.IO) {
                repository.verifyEncryptionKeyPassphrase(vaultMode, cleanKey)
            }
            if (!matches) {
                val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                dialogError = if (fail.cooldownSeconds > 0) {
                    "Incorrect Personal Key. Locked for ${fail.cooldownSeconds}s."
                } else {
                    "Current Personal Encryption Key is incorrect."
                }
                return false
            }
        }
        val treeUri = safLinkState.treeUri
        if (treeUri != null && folderLockedByPersonalKey) {
            val unlocks = try {
                withContext(Dispatchers.IO) {
                    streamCryptoEngine.verifyExistingBackupPassphrase(
                        vaultMode = vaultMode,
                        passphrase = cleanKey,
                        treeUri = treeUri
                    )
                }
                true
            } catch (_: InvalidEncryptionKeyException) {
                val fail = withContext(Dispatchers.IO) { repository.recordPasscodeFailure() }
                dialogError = if (fail.cooldownSeconds > 0) {
                    "Key does not unlock folder backup. Locked for ${fail.cooldownSeconds}s."
                } else {
                    "Entered Personal Key does not unlock the existing backup in this folder."
                }
                false
            } catch (err: Throwable) {
                dialogError = err.message ?: "Unable to verify existing folder backup key."
                false
            }
            if (!unlocks) return false
        }
        val savedOk = withContext(Dispatchers.IO) {
            repository.resetPasscodeFailures()
            repository.saveAutoBackupPersonalKey(vaultMode, cleanKey)
        }
        if (!savedOk) {
            dialogError = "Unable to store key in device hardware keystore."
            return false
        }
        reauthorizingKey = false
        keyInput = ""
        currentStatus = withContext(Dispatchers.IO) { repository.getAutoBackupState(vaultMode) }
        return true
    }

    LikkhoHairlineDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = "Auto Backup · $spaceLabel",
        subtitle = "SCHEDULED ENCRYPTED BACKUP",
        leadingIcon = Icons.Outlined.Autorenew,
        dismissEnabled = !isBusy,
        maxWidth = 420.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Cancel",
                enabled = !isBusy,
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = if (isBusy) "Saving..." else "Save",
                enabled = !isBusy,
                onClick = {
                    if (isBusy) return@LikkhoDialogPrimaryButton
                    dialogError = null
                    if (draftEnabled && !hasLinkedFolder) {
                        dialogError = "Link a Backup Folder in Backup & Restore before enabling Auto Backup."
                        return@LikkhoDialogPrimaryButton
                    }
                    scope.launch {
                        isBusy = true
                        try {
                            if (draftEnabled) {
                                val keyOk = verifyAndPersistPersonalKeyIfNeeded(keyInput.trim())
                                if (!keyOk) return@launch
                            }
                            val updatedState = withContext(Dispatchers.IO) {
                                repository.setAutoBackupEnabled(vaultMode, draftEnabled)
                                repository.setAutoBackupFrequency(vaultMode, draftFrequency)
                                if (draftEnabled) {
                                    AutoBackupScheduler.scheduleSpace(
                                        context = context,
                                        mode = vaultMode,
                                        frequency = draftFrequency,
                                        replaceExisting = true
                                    )
                                } else {
                                    AutoBackupScheduler.cancelSpace(context, vaultMode)
                                }
                                repository.getAutoBackupState(vaultMode)
                            }
                            onStateUpdated(
                                updatedState,
                                if (draftEnabled) {
                                    "$spaceLabel Auto Backup enabled (${draftFrequency.displayLabel})."
                                } else {
                                    "$spaceLabel Auto Backup turned off."
                                }
                            )
                            onDismiss()
                        } finally {
                            isBusy = false
                        }
                    }
                }
            )
        }
    ) {
        // 1. Master Enable Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(1.dp, colors.border)
                .clickable(enabled = !isBusy) {
                    dialogError = null
                    draftEnabled = !draftEnabled
                }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Auto Backup",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = colors.text
                )
                Text(
                    text = if (vaultMode == VaultMode.DECOY) {
                        "Backs up Secret Writing, text files & hidden media silently"
                    } else {
                        "Backs up Quick Notes, Documents & Passwords silently"
                    },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 11.sp,
                    color = colors.muted
                )
            }
            Switch(
                checked = draftEnabled,
                enabled = !isBusy,
                onCheckedChange = { checked ->
                    dialogError = null
                    draftEnabled = checked
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.bg,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.surface,
                    uncheckedBorderColor = colors.border
                )
            )
        }

        // 2. Linked Backup Folder Status
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(
                    1.dp,
                    if (hasLinkedFolder) colors.border else colors.crimson.copy(alpha = 0.7f)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = if (hasLinkedFolder) colors.accent else colors.crimson,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (hasLinkedFolder) {
                        "Folder: ${safLinkState.displayName.ifBlank { "Selected Folder" }}/${vaultCfg.safFolderName}"
                    } else if (safLinkState.status == SafLinkStatus.PERMISSION_REVOKED) {
                        "Folder access revoked"
                    } else {
                        "No Backup Folder linked"
                    },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = if (hasLinkedFolder) colors.text else colors.crimson,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!hasLinkedFolder) {
                Box(
                    modifier = Modifier
                        .background(colors.bg)
                        .border(1.dp, colors.accent)
                        .clickable(enabled = !isBusy) { onOpenBackupRestore() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Open Backup & Restore to Link Folder",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.accent
                    )
                }
            }
        }

        // 3. Personal Key Authorization (shown only when Personal Key mode / key-locked SAF backup is active)
        if (requiresPersonalKey) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(1.dp, colors.border)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Personal Key Authorization",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.text
                        )
                    }
                    if (currentStatus.hasAuthorizedPersonalKey && !reauthorizingKey) {
                        Text(
                            text = "Update",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = colors.accent,
                            modifier = Modifier.clickable(enabled = !isBusy) {
                                reauthorizingKey = true
                                dialogError = null
                            }
                        )
                    }
                }
                if (currentStatus.hasAuthorizedPersonalKey && !reauthorizingKey) {
                    Text(
                        text = "Authorized in device hardware keystore for background runs.",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        color = colors.muted
                    )
                } else {
                    Text(
                        text = "Enter your current Personal Encryption Key once so scheduled backups can run automatically without asking each time.",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = colors.muted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.bg)
                            .border(1.dp, colors.border)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = keyInput,
                            onValueChange = {
                                keyInput = it
                                dialogError = null
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            visualTransformation = if (showKeyText) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            textStyle = TextStyle(
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 12.sp,
                                color = colors.text
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (keyInput.isEmpty()) {
                                    Text(
                                        text = "Current Personal Encryption Key",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 12.sp,
                                        color = colors.muted.copy(alpha = 0.65f)
                                    )
                                }
                                inner()
                            }
                        )
                        Icon(
                            imageVector = if (showKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showKeyText) "Hide key" else "Show key",
                            tint = colors.muted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showKeyText = !showKeyText }
                        )
                    }
                }
            }
        }

        // 4. Frequency Options
        Text(
            text = "BACKUP FREQUENCY",
            fontFamily = LikkhoFontFamilies.Mono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.7.sp,
            color = colors.muted
        )
        AutoBackupFrequency.entries.forEach { option ->
            val selected = draftFrequency == option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (isBusy) 0.6f else 1f)
                    .background(
                        if (selected) colors.accent.copy(alpha = 0.12f)
                        else colors.surface
                    )
                    .border(
                        1.dp,
                        if (selected) colors.accent else colors.border
                    )
                    .clickable(enabled = !isBusy) {
                        draftFrequency = option
                        dialogError = null
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = option.displayLabel,
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp,
                    color = if (selected) colors.accent else colors.text
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = option.badgeLabel,
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = if (selected) colors.accent else colors.muted
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 5. Last Run Status & Run Now Action
        if (currentStatus.lastRunAtMs > 0L || currentStatus.lastStatus.isNotBlank()) {
            val formattedTime = if (currentStatus.lastRunAtMs > 0L) {
                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(currentStatus.lastRunAtMs))
            } else {
                ""
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .border(
                        1.dp,
                        if (currentStatus.lastWasError) colors.crimson.copy(alpha = 0.65f) else colors.border
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (formattedTime.isNotEmpty()) {
                    Text(
                        text = "Last run · $formattedTime",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 10.sp,
                        color = colors.muted
                    )
                }
                if (currentStatus.lastStatus.isNotBlank()) {
                    Text(
                        text = currentStatus.lastStatus,
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontSize = 12.sp,
                        color = if (currentStatus.lastWasError) colors.crimson else colors.text
                    )
                }
            }
        }

        if (hasLinkedFolder) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (isBusy) 0.55f else 1f)
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .clickable(enabled = !isBusy) {
                        dialogError = null
                        scope.launch {
                            isBusy = true
                            try {
                                val keyOk = verifyAndPersistPersonalKeyIfNeeded(keyInput.trim())
                                if (!keyOk) return@launch
                                val runResult = AutoBackupScheduler.runAutoBackupNow(
                                    context = context,
                                    mode = vaultMode,
                                    requireEnabled = false
                                )
                                val refreshed = withContext(Dispatchers.IO) {
                                    repository.getAutoBackupState(vaultMode)
                                }
                                currentStatus = refreshed
                                onStateUpdated(refreshed, null)
                                if (!runResult.success) {
                                    dialogError = runResult.message
                                }
                            } finally {
                                isBusy = false
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBusy) "Running Backup Now..." else "Run Backup Now",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = colors.accent
                )
            }
        }

        val err = dialogError
        if (!err.isNullOrBlank()) {
            Text(
                text = err,
                fontFamily = LikkhoFontFamilies.Sans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = colors.crimson
            )
        }
    }
}

@Composable
private fun ThemesSubScreen(
    selectedThemeMode: AppThemeMode,
    onSelectTheme: (AppThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    BackHandler { onBack() }

    Column(
        modifier = modifier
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.text,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Themes",
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${AppThemeMode.entries.size} THEMES",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = colors.accent
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AppThemeCategory.entries.forEach { category ->
                val items = remember(category) {
                    AppThemeMode.entries.filter { it.category == category }
                }
                if (items.isNotEmpty()) {
                    SettingsGroup(title = category.title) {
                        items.forEachIndexed { index, mode ->
                            val isSelected = mode == selectedThemeMode
                            val previewPalette = remember(mode, systemDark, currentHour) {
                                resolveLikkhoPalette(
                                    context = context,
                                    themeMode = mode,
                                    isSystemDark = systemDark,
                                    hourOfDay = currentHour
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) colors.accent.copy(alpha = 0.08f)
                                        else colors.bg
                                    )
                                    .clickable { onSelectTheme(mode) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // 2x2 Color Swatch Tile
                                Column(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) colors.accent else previewPalette.border
                                        )
                                ) {
                                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize()
                                                .background(previewPalette.bg)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize()
                                                .background(previewPalette.surface)
                                        )
                                    }
                                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize()
                                                .background(previewPalette.accent)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize()
                                                .background(previewPalette.text)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = mode.displayName,
                                        fontFamily = LikkhoFontFamilies.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (isSelected) colors.accent else colors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 11.sp,
                                        color = colors.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isSelected) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(colors.accent.copy(alpha = 0.12f))
                                                .border(1.dp, colors.accent)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "ACTIVE",
                                                fontFamily = LikkhoFontFamilies.Mono,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = colors.accent
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = colors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (index < items.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EverydayVaultSubScreen(
    documents: List<PersonalDocument>,
    savedPasswords: List<SavedPasswordItem>,
    repository: NativeVaultRepository,
    selectedSection: EverydayVaultSection,
    onSectionChanged: (EverydayVaultSection) -> Unit,
    onDocumentsUpdated: (List<PersonalDocument>) -> Unit,
    onPasswordsUpdated: (List<SavedPasswordItem>) -> Unit,
    onSystemPickerStateChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            searchFocusRequester.requestFocus()
        }
    }

    BackHandler {
        if (isSearchOpen) {
            isSearchOpen = false
            searchQuery = ""
        } else {
            onBack()
        }
    }

    Column(
        modifier = modifier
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
            if (!isSearchOpen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Documents & Passwords",
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = colors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(colors.bg)
                        .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                        .clickable { isSearchOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search vault",
                        tint = colors.text,
                        modifier = Modifier.size(18.dp)
                    )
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
                                text = "Search ${selectedSection.label.lowercase()}...",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 13.sp,
                                color = colors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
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
                            .clickable {
                                isSearchOpen = false
                                searchQuery = ""
                            }
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)

        EverydayVaultTabScreen(
            documents = documents,
            savedPasswords = savedPasswords,
            searchQuery = searchQuery,
            vaultMode = VaultMode.PRIMARY,
            repository = repository,
            onDocumentsUpdated = onDocumentsUpdated,
            onPasswordsUpdated = onPasswordsUpdated,
            onSystemPickerStateChanged = onSystemPickerStateChanged,
            selectedSection = selectedSection,
            onSectionChanged = onSectionChanged,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

// ==================== Reusable Settings Rows ====================

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LikkhoTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            fontFamily = LikkhoFontFamilies.Sans,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.7.sp,
            color = colors.muted
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .border(1.dp, colors.border)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    subtitleFontFamily: FontFamily = LikkhoFontFamilies.Sans,
    onClick: () -> Unit
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = colors.text
            )
            Text(
                text = subtitle,
                fontFamily = subtitleFontFamily,
                fontSize = 12.sp,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LikkhoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = colors.text
            )
            Text(
                text = subtitle,
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                color = colors.muted
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.muted,
                uncheckedTrackColor = colors.surface,
                uncheckedBorderColor = colors.border
            )
        )
    }
}

// ==================== Passcode Setup Dialog ====================

@Composable
private fun PasscodeSetupDialog(
    isDecoyTarget: Boolean,
    hasExistingPin: Boolean,
    repository: NativeVaultRepository,
    onSaved: () -> Unit,
    onRemoved: (removedDecoy: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val scope = rememberCoroutineScope()

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun handleSave() {
        val clean = pin.trim()
        if (clean.length !in 4..6 || !clean.all { it.isDigit() }) {
            errorMsg = "Passcode must be 4 to 6 digits."
            return
        }
        if (clean != confirmPin.trim()) {
            errorMsg = "Passcodes do not match."
            return
        }
        scope.launch {
            val conflict = withContext(Dispatchers.IO) {
                if (isDecoyTarget) {
                    repository.doesPrimaryConflictWithCandidate(clean)
                } else {
                    repository.doesDecoyConflictWithCandidate(clean)
                }
            }
            if (conflict) {
                errorMsg = "Please choose a different passcode."
                return@launch
            }
            withContext(Dispatchers.IO) {
                if (isDecoyTarget) {
                    repository.setDecoyPasscode(clean)
                } else {
                    repository.setPrimaryPasscode(clean)
                }
            }
            onSaved()
        }
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = if (isDecoyTarget) "Set Secret Passcode" else "Set Passcode",
        leadingIcon = Icons.Outlined.Lock,
        maxWidth = 400.dp,
        footer = {
            if (hasExistingPin) {
                LikkhoDialogOutlineButton(
                    text = "Remove",
                    textColor = colors.crimson,
                    borderColor = colors.crimson.copy(alpha = 0.6f),
                    bgColor = colors.crimson.copy(alpha = 0.08f),
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (isDecoyTarget) {
                                    repository.clearDecoyPasscode()
                                } else {
                                    repository.clearPrimaryPasscode()
                                    repository.clearDecoyPasscode()
                                    repository.setBiometricEnabled(false)
                                }
                            }
                            onRemoved(isDecoyTarget)
                        }
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
            }
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Save",
                onClick = { handleSave() }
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
                    .padding(8.dp)
            )
        }

        PinDigitsInputField(
            label = "Enter 4–6 Digit PIN",
            value = pin,
            onValueChange = { next ->
                if (next.length <= 6 && next.all { it.isDigit() }) {
                    pin = next
                    errorMsg = null
                }
            }
        )

        PinDigitsInputField(
            label = "Confirm PIN",
            value = confirmPin,
            onValueChange = { next ->
                if (next.length <= 6 && next.all { it.isDigit() }) {
                    confirmPin = next
                    errorMsg = null
                }
            }
        )
    }
}

@Composable
private fun PinDigitsInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    val colors = LikkhoTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontFamily = LikkhoFontFamilies.Sans,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = colors.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = "••••",
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 14.sp,
                    color = colors.muted
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                textStyle = TextStyle(
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 16.sp,
                    letterSpacing = 4.sp,
                    color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


// ==================== Legal, About, Zip Export & Clear All Data Sub-Screen ====================

@Composable
private fun LegalAndAboutSubScreen(
    vaultMode: VaultMode,
    repository: NativeVaultRepository,
    exportEngine: NativeExportEngine,
    onClearAllDataCompleted: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var isExportingZip by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(3400L)
            statusMessage = null
        }
    }

    BackHandler {
        when {
            showClearConfirm -> showClearConfirm = false
            !isExportingZip -> onBack()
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
                    .clickable(enabled = !isExportingZip) { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.text,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Legal, About & Data Notice",
                fontFamily = LikkhoFontFamilies.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LegalSectionCard(
                title = "1. Privacy Policy",
                paragraphs = listOf(
                    "Likkho operates on a strict local-first, zero-server-storage architecture. Your habits, to-dos, alarms, documents, passwords, notes, and passcodes remain exclusively on your device.",
                    "On Android, vault JSON records are encrypted at rest inside app-private storage using AndroidKeyStore AES-256-GCM keys, and screenshots/app switcher previews are protected with FLAG_SECURE when locked or configured.",
                    "Network requests are only initiated manually by you when checking GitHub Releases for app updates."
                )
            )

            LegalSectionCard(
                title = "2. Terms of Service",
                paragraphs = listOf(
                    "Likkho is provided \"as is\" as a private personal organizer and workspace. Because no cloud servers hold your passcodes or encryption keys, lost PINs or forgotten Personal Encryption Keys cannot be recovered by the developer.",
                    "Please maintain regular encrypted LKSTRM03 backups to your selected Storage Access Framework folder or export `.zip` archives."
                )
            )

            LegalSectionCard(
                title = "3. Security & Cryptography Architecture",
                paragraphs = listOf(
                    if (vaultMode == VaultMode.DECOY) {
                        "Hybrid Vault Backups (`store_02.lkdb`) use 1.5 MB chunked AES-256-GCM framing (`LKSTRM03`) with dual 256-byte key slots and 210,000-iteration PBKDF2 SHA-512 key derivation, completely isolated from Everyday storage."
                    } else {
                        "Hybrid Vault Backups (`store_01.lkdb`) use 1.5 MB chunked AES-256-GCM framing (`LKSTRM03`) with App-Managed protection plus optional Personal Encryption Key locking and AndroidKeyStore hardware-backed local encryption."
                    }
                )
            )

            // 4. App Info & Links
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "4. App Info & Contact",
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.text
                )
                HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                Text(
                    text = "Likkho v$APP_CURRENT_VERSION · Author: $AUTHOR_NAME",
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = colors.text
                )
                Text(
                    text = GITHUB_REPO_URL,
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 11.sp,
                    color = colors.accent,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri(GITHUB_REPO_URL) } }
                )
                Text(
                    text = AUTHOR_EMAIL,
                    fontFamily = LikkhoFontFamilies.Mono,
                    fontSize = 11.sp,
                    color = colors.accent,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { runCatching { uriHandler.openUri("mailto:$AUTHOR_EMAIL") } }
                )
            }

            // 5. Data Management (.zip Export + Clear All Data)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(1.dp, colors.border)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "5. Data Management & Deletion Notice",
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = colors.text
                )
                HorizontalDivider(thickness = 1.dp, color = colors.hairline)
                Text(
                    text = if (vaultMode == VaultMode.DECOY) {
                        "Export all Secret Writing entries, attached photos, and voice notes as a standard `.zip` archive, or permanently wipe local app data."
                    } else {
                        "Export all habits, to-dos, alarms, documents, passwords, and quick notes as a standard `.zip` archive, or permanently wipe all local app data."
                    },
                    fontFamily = LikkhoFontFamilies.Sans,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.muted
                )

                if (isExportingZip) {
                    LinearProgressIndicator(
                        color = colors.accent,
                        trackColor = colors.hairline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .alpha(if (isExportingZip) 0.5f else 1f)
                        .background(colors.accent)
                        .clickable(enabled = !isExportingZip) {
                            isExportingZip = true
                            scope.launch {
                                val res = runCatching {
                                    withContext(Dispatchers.IO) {
                                        exportEngine.exportAllVaultDataAsZipToDownloads(vaultMode)
                                    }
                                }
                                isExportingZip = false
                                res.onSuccess { exported ->
                                    statusMessage = "Exported ${exported.filename} to ${exported.displayLocation}"
                                }.onFailure { err ->
                                    statusMessage = err.message ?: "ZIP export failed."
                                }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Archive,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isExportingZip) "Creating .zip Archive..." else "Export All Data (.zip)",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .alpha(if (isExportingZip) 0.5f else 1f)
                        .background(colors.crimson.copy(alpha = 0.08f))
                        .border(1.dp, colors.crimson)
                        .clickable(enabled = !isExportingZip) { showClearConfirm = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = colors.crimson,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Clear All Data",
                        fontFamily = LikkhoFontFamilies.Sans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = colors.crimson
                    )
                }
            }
        }
        }

        LikkhoFloatingToast(
            message = statusMessage,
            zIndex = 120f,
            onDismiss = { statusMessage = null }
        )
    }

    if (showClearConfirm) {
        LikkhoHairlineDialog(
            onDismissRequest = { showClearConfirm = false },
            title = "Clear All Local Data?",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson.copy(alpha = 0.7f),
            titleColor = colors.crimson,
            maxWidth = 400.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { showClearConfirm = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Erase Everything",
                    bgColor = colors.crimson,
                    onClick = {
                        showClearConfirm = false
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                repository.clearAllVaultData()
                            }
                            AutoBackupScheduler.cancelAll(context)
                            onClearAllDataCompleted()
                        }
                    }
                )
            }
        ) {
            Text(
                text = "This permanently deletes all local notes, trackers, reminders, documents, passwords, entries, media, and passcodes inside Likkho. External SAF backups are untouched.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }
}

@Composable
private fun LegalSectionCard(
    title: String,
    paragraphs: List<String>
) {
    val colors = LikkhoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg)
            .border(1.dp, colors.border)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontFamily = LikkhoFontFamilies.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = colors.text
        )
        HorizontalDivider(thickness = 1.dp, color = colors.hairline)
        paragraphs.forEach { p ->
            Text(
                text = p,
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }
}

// ==================== App Update Dialog ====================

@Composable
private fun AppUpdateDialog(
    result: GithubUpdateCheckResult,
    onDismiss: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val uriHandler = LocalUriHandler.current
    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = "Update Available",
        subtitle = "Installed v${result.currentVersion} → Latest v${result.latestVersion}",
        leadingIcon = Icons.Outlined.SystemUpdate,
        maxWidth = 440.dp,
        maxHeight = 560.dp,
        bodyPadding = 16.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Later",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = "Download Update",
                leadingIcon = Icons.Outlined.Download,
                onClick = {
                    runCatching { uriHandler.openUri(result.downloadUrl) }
                    onDismiss()
                }
            )
        }
    ) {
        Text(
            text = "${result.releaseName} (v${result.latestVersion})",
            fontFamily = LikkhoFontFamilies.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = colors.accent
        )
        HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
        Text(
            text = result.releaseNotes.ifBlank { "A new version of Likkho is available on GitHub." },
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.text
        )
    }
}

// ==================== Helpers ====================

private tailrec fun Context.findSettingsFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findSettingsFragmentActivity()
    else -> null
}


private fun compareSemver(a: String, b: String): Int {
    val cleanA = a.trim().removePrefix("v").removePrefix("V").substringBefore('-')
    val cleanB = b.trim().removePrefix("v").removePrefix("V").substringBefore('-')
    val partsA = cleanA.split('.').map { it.toIntOrNull() ?: 0 }
    val partsB = cleanB.split('.').map { it.toIntOrNull() ?: 0 }
    val len = maxOf(partsA.size, partsB.size)
    for (i in 0 until len) {
        val pa = partsA.getOrElse(i) { 0 }
        val pb = partsB.getOrElse(i) { 0 }
        if (pa != pb) return pa.compareTo(pb)
    }
    return 0
}

private fun fetchGithubJson(endpointUrl: String): Pair<Int, String?> {
    var conn: HttpURLConnection? = null
    return try {
        val url = URL(endpointUrl)
        conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github.v3+json")
            setRequestProperty("User-Agent", "Likkho-Android/$APP_CURRENT_VERSION")
        }
        val code = conn.responseCode
        val body = if (code in 200..299) {
            conn.inputStream.bufferedReader().use { it.readText() }
        } else {
            null
        }
        code to body
    } finally {
        conn?.disconnect()
    }
}

private fun fetchLatestGithubRelease(): GithubUpdateCheckResult {
    return try {
        val (latestCode, latestBody) = fetchGithubJson(
            "https://api.github.com/repos/$DEFAULT_GITHUB_REPO/releases/latest"
        )

        val releaseJson: JSONObject? = when {
            latestCode in 200..299 && !latestBody.isNullOrBlank() -> JSONObject(latestBody)
            latestCode == 404 -> {
                val (listCode, listBody) = fetchGithubJson(
                    "https://api.github.com/repos/$DEFAULT_GITHUB_REPO/releases?per_page=5"
                )
                if (listCode !in 200..299 || listBody.isNullOrBlank()) {
                    return GithubUpdateCheckResult(
                        hasUpdate = false,
                        currentVersion = APP_CURRENT_VERSION,
                        latestVersion = APP_CURRENT_VERSION,
                        releaseName = "",
                        releaseNotes = "",
                        downloadUrl = GITHUB_REPO_URL,
                        error = "Unable to check updates right now (HTTP $listCode)."
                    )
                }
                val arr = JSONArray(listBody)
                var chosen: JSONObject? = null
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (!item.optBoolean("draft", false)) {
                        chosen = item
                        break
                    }
                }
                chosen
            }
            else -> {
                return GithubUpdateCheckResult(
                    hasUpdate = false,
                    currentVersion = APP_CURRENT_VERSION,
                    latestVersion = APP_CURRENT_VERSION,
                    releaseName = "",
                    releaseNotes = "",
                    downloadUrl = GITHUB_REPO_URL,
                    error = "Unable to check updates right now (HTTP $latestCode)."
                )
            }
        }

        if (releaseJson == null) {
            return GithubUpdateCheckResult(
                hasUpdate = false,
                currentVersion = APP_CURRENT_VERSION,
                latestVersion = APP_CURRENT_VERSION,
                releaseName = "",
                releaseNotes = "",
                downloadUrl = GITHUB_REPO_URL,
                error = null
            )
        }

        val tag = releaseJson.optString("tag_name", APP_CURRENT_VERSION)
        val latestClean = tag.trim().removePrefix("v").removePrefix("V")
        val releaseName = releaseJson.optString("name", tag).ifBlank { tag }
        val releaseNotes = releaseJson.optString("body", "")
        val htmlUrl = releaseJson.optString("html_url", GITHUB_REPO_URL)

        var downloadUrl = htmlUrl
        val assets = releaseJson.optJSONArray("assets")
        if (assets != null) {
            var anyApk: String? = null
            var signedReleaseApk: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "").lowercase(Locale.US)
                val dl = asset.optString("browser_download_url", "")
                if (assetName.endsWith(".apk") && dl.isNotBlank()) {
                    if (assetName.contains("release")) {
                        signedReleaseApk = dl
                        break
                    } else if (anyApk == null) {
                        anyApk = dl
                    }
                }
            }
            downloadUrl = signedReleaseApk ?: anyApk ?: htmlUrl
        }

        GithubUpdateCheckResult(
            hasUpdate = compareSemver(latestClean, APP_CURRENT_VERSION) > 0,
            currentVersion = APP_CURRENT_VERSION,
            latestVersion = latestClean,
            releaseName = releaseName,
            releaseNotes = releaseNotes,
            downloadUrl = downloadUrl,
            error = null
        )
    } catch (_: Exception) {
        GithubUpdateCheckResult(
            hasUpdate = false,
            currentVersion = APP_CURRENT_VERSION,
            latestVersion = APP_CURRENT_VERSION,
            releaseName = "",
            releaseNotes = "",
            downloadUrl = GITHUB_REPO_URL,
            error = "Network unavailable. Could not check for updates."
        )
    }
}

private fun isLikkhoDeviceAdminActive(context: Context): Boolean {
    return runCatching {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return@runCatching false
        dpm.isAdminActive(ComponentName(context, DEVICE_ADMIN_RECEIVER_CLASS))
    }.getOrDefault(false)
}

@Composable
private fun BackupKeyPromptDialog(
    title: String,
    subtitle: String,
    description: String,
    confirmLabel: String,
    repository: NativeVaultRepository,
    vaultMode: VaultMode,
    rawCiphertextToVerify: String? = null,
    onDecryptedArchive: ((DecryptedPasswordArchive) -> Unit)? = null,
    onVerified: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val scope = rememberCoroutineScope()
    var keyInput by remember { mutableStateOf("") }
    var revealKey by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val clean = keyInput.trim()
        if (clean.isEmpty()) {
            errorMsg = "Please enter your backup encryption key."
            return
        }
        errorMsg = null
        isWorking = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                if (!repository.verifyEncryptionKeyPassphrase(vaultMode, clean)) {
                    Result.failure(InvalidEncryptionKeyException("Incorrect backup encryption key for this app."))
                } else if (rawCiphertextToVerify != null && onDecryptedArchive != null) {
                    runCatching { PasswordArchiveCrypto.decrypt(rawCiphertextToVerify, clean) }
                } else {
                    Result.success(null)
                }
            }
            isWorking = false
            outcome.fold(
                onSuccess = { archive ->
                    if (archive != null && onDecryptedArchive != null) {
                        onDecryptedArchive(archive)
                    } else {
                        onVerified(clean)
                    }
                },
                onFailure = { err ->
                    errorMsg = err.message ?: "Unable to verify encryption key."
                }
            )
        }
    }

    LikkhoHairlineDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        title = title,
        subtitle = subtitle,
        leadingIcon = Icons.Outlined.Key,
        dismissEnabled = !isWorking,
        maxWidth = 410.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Cancel",
                enabled = !isWorking,
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = if (isWorking) "Checking..." else confirmLabel,
                enabled = !isWorking,
                onClick = { submit() }
            )
        }
    ) {
        Text(
            text = description,
            fontFamily = LikkhoFontFamilies.Sans,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = colors.muted
        )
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
                    .padding(8.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "BACKUP ENCRYPTION KEY",
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = colors.muted
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bg)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (keyInput.isEmpty()) {
                        Text(
                            text = "Enter backup key...",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 13.sp,
                            color = colors.muted.copy(alpha = 0.65f)
                        )
                    }
                    BasicTextField(
                        value = keyInput,
                        onValueChange = {
                            keyInput = it
                            errorMsg = null
                        },
                        singleLine = true,
                        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                        textStyle = TextStyle(
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 13.sp,
                            color = colors.text
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(
                    imageVector = if (revealKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (revealKey) "Hide key" else "Show key",
                    tint = colors.muted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { revealKey = !revealKey }
                )
            }
        }
    }
}

@Composable
private fun ImportedPasswordsViewerDialog(
    archive: DecryptedPasswordArchive,
    existingPasswords: List<SavedPasswordItem>,
    onMergePasswords: (merged: List<SavedPasswordItem>, addedCount: Int) -> Unit,
    onCopied: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LikkhoTheme.colors
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val revealedMap = remember { mutableStateMapOf<String, Boolean>() }

    val exportedDateLabel = remember(archive.exportedAt) {
        if (archive.exportedAt > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(archive.exportedAt))
        } else {
            "Unknown date"
        }
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = "Encrypted Passwords (${archive.passwords.size})",
        subtitle = "EXPORTED $exportedDateLabel",
        leadingIcon = Icons.Outlined.Key,
        maxWidth = 430.dp,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Close",
                onClick = onDismiss
            )
            if (archive.passwords.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Merge Into App",
                    onClick = {
                        val existingIds = existingPasswords.map { it.id }.toMutableSet()
                        val existingKeys = existingPasswords.map {
                            "${it.name.trim().lowercase(Locale.ROOT)}|${it.username.trim().lowercase(Locale.ROOT)}|${it.password}"
                        }.toMutableSet()
                        val toAdd = ArrayList<SavedPasswordItem>()
                        archive.passwords.forEach { item ->
                            val sig = "${item.name.trim().lowercase(Locale.ROOT)}|${item.username.trim().lowercase(Locale.ROOT)}|${item.password}"
                            if (item.id !in existingIds && sig !in existingKeys) {
                                toAdd.add(item)
                                existingIds.add(item.id)
                                existingKeys.add(sig)
                            }
                        }
                        onMergePasswords(existingPasswords + toAdd, toAdd.size)
                    }
                )
            }
        }
    ) {
        if (archive.passwords.isEmpty()) {
            Text(
                text = "This encrypted file contains no saved passwords.",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                color = colors.muted
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                archive.passwords.forEachIndexed { idx, item ->
                    val entryKey = item.id.ifBlank { "idx_$idx" }
                    val isRevealed = revealedMap[entryKey] == true
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = item.name.ifBlank { "Untitled Credential" },
                            fontFamily = LikkhoFontFamilies.Serif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = colors.text
                        )
                        if (item.username.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.username,
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontSize = 11.sp,
                                    color = colors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy username",
                                    tint = colors.accent,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable {
                                            clipboard.setText(AnnotatedString(item.username))
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onCopied("Username")
                                        }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isRevealed) item.password else "•".repeat(item.password.length.coerceIn(6, 14)),
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 12.sp,
                                color = colors.text,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (isRevealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (isRevealed) "Hide password" else "Show password",
                                tint = colors.muted,
                                modifier = Modifier
                                    .size(17.dp)
                                    .clickable { revealedMap[entryKey] = !isRevealed }
                            )
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy password",
                                tint = colors.accent,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        clipboard.setText(AnnotatedString(item.password))
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCopied("Password")
                                    }
                            )
                        }
                        if (item.url.isNotBlank()) {
                            Text(
                                text = item.url,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 11.sp,
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.notes.isNotBlank()) {
                            Text(
                                text = item.notes,
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontSize = 11.sp,
                                color = colors.muted
                            )
                        }
                    }
                }
            }
        }
    }
}

