package com.likkho.diary.nativeapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.likkho.diary.R
import com.likkho.diary.nativeapp.backup.AutoBackupScheduler
import com.likkho.diary.nativeapp.crypto.StreamCryptoEngine
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.export.NativeExportEngine
import com.likkho.diary.nativeapp.export.NativeExportFormat
import com.likkho.diary.nativeapp.media.NativeMediaEngine
import com.likkho.diary.nativeapp.model.CanvasDraggableImage
import com.likkho.diary.nativeapp.model.DiaryLog
import com.likkho.diary.nativeapp.model.DocumentCategory
import com.likkho.diary.nativeapp.model.PersonalDocument
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.RecurringTracker
import com.likkho.diary.nativeapp.model.SavedPasswordItem
import com.likkho.diary.nativeapp.model.SecretVaultMediaItem
import com.likkho.diary.nativeapp.model.StandaloneReminder
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.VaultBackupBundle
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.notifications.ReminderAlarmScheduler
import com.likkho.diary.nativeapp.notifications.TodoNotificationScheduler
import com.likkho.diary.nativeapp.ui.screens.EverydayShellScreen
import com.likkho.diary.nativeapp.ui.screens.PasscodeLockScreen
import com.likkho.diary.nativeapp.ui.screens.QuickNoteModal
import com.likkho.diary.nativeapp.ui.screens.QuickNoteSystemSync
import com.likkho.diary.nativeapp.ui.screens.SecretTextDocumentScreen
import com.likkho.diary.nativeapp.ui.screens.SecretWritingEditorScreen
import com.likkho.diary.nativeapp.ui.screens.SecretWritingScreen
import com.likkho.diary.nativeapp.ui.screens.SettingsScreen
import com.likkho.diary.nativeapp.ui.screens.SettingsSubPage
import com.likkho.diary.nativeapp.ui.screens.StealthDictionaryWikiScreen
import com.likkho.diary.nativeapp.ui.screens.TodoModal
import com.likkho.diary.nativeapp.ui.theme.AppDateTimeFont
import com.likkho.diary.nativeapp.ui.theme.AppThemeMode
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import com.likkho.diary.nativeapp.ui.theme.isSystemDarkConfiguration
import com.likkho.diary.nativeapp.ui.theme.resolveLikkhoPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class NativeScreenRoute {
    HOME,
    SECRET_EDITOR,
    SECRET_TEXT_EDITOR,
    SETTINGS
}

private data class PendingSharedContent(
    val title: String,
    val text: String,
    val mediaUri: Uri?
)

/**
 * 100% Pure Native Kotlin + Jetpack Compose Entry Activity for Likkho v4.0.
 *
 * - Owns App Shell, Theme / Dark Mode, Edge-to-Edge System Bars, Biometric / Dual-Vault Lockscreen,
 *   EverydayShellScreen (VaultMode.PRIMARY), SecretWritingScreen & SecretWritingEditorScreen (VaultMode.DECOY),
 *   SettingsScreen, QuickNoteModal, TodoModal, AlarmManager Reminders, and Intent Dispatch.
 */
class NativeMainActivity : FragmentActivity() {

    private lateinit var repository: NativeVaultRepository
    private lateinit var mediaEngine: NativeMediaEngine
    private lateinit var streamCryptoEngine: StreamCryptoEngine
    private lateinit var exportEngine: NativeExportEngine

    private val mainHandler = Handler(Looper.getMainLooper())

    // Core UI State (Compose-observed)
    private var isHydratingVault by mutableStateOf(false)
    private var appThemeMode by mutableStateOf(AppThemeMode.LIGHT)
    private var appDateTimeFont by mutableStateOf(AppDateTimeFont.SPACE_MONO)
    private var currentHourOfDay by mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private var isLocked by mutableStateOf(true)
    private var isStealthGameCoverEnabled by mutableStateOf(false)
    private var isPinScreenRevealedFromStealth by mutableStateOf(false)
    private var stealthCoverSessionSeq by mutableIntStateOf(0)
    private var currentVaultMode by mutableStateOf(VaultMode.PRIMARY)
    private var currentRoute by mutableStateOf(NativeScreenRoute.HOME)
    private var settingsInitialSubPage by mutableStateOf(SettingsSubPage.MAIN)
    private var clockPrefsVersion by mutableIntStateOf(0)

    // Hydrated Active Vault State
    private var logs by mutableStateOf<List<DiaryLog>>(emptyList())
    private var legacyPrimaryLogsCount by mutableIntStateOf(0)
    private var quickNotes by mutableStateOf<List<QuickNote>>(emptyList())
    private var todos by mutableStateOf<List<TodoItem>>(emptyList())
    private var trackers by mutableStateOf<List<RecurringTracker>>(emptyList())
    private var reminders by mutableStateOf<List<StandaloneReminder>>(emptyList())
    private var documents by mutableStateOf<List<PersonalDocument>>(emptyList())
    private var savedPasswords by mutableStateOf<List<SavedPasswordItem>>(emptyList())
    private var secretMediaItems by mutableStateOf<List<SecretVaultMediaItem>>(emptyList())

    // Secret Writing Reader / Editor State (VaultMode.DECOY)
    private var editingLog by mutableStateOf<DiaryLog?>(null)
    private var secretEditorStartInEditMode by mutableStateOf(false)
    private var editingSecretTextDoc by mutableStateOf<SecretVaultMediaItem?>(null)
    private var secretTextStartInEditMode by mutableStateOf(false)

    // Standalone Quick Note & To-Do Launch Overlays (Widget / QS Tiles / Shortcuts)
    private var showStandaloneQuickNoteModal by mutableStateOf(false)
    private var openedFromExternalQuickNoteIntent by mutableStateOf(false)
    private var showStandaloneTodoModal by mutableStateOf(false)
    private var openedFromExternalTodoIntent by mutableStateOf(false)
    private var isDismissingStandaloneModal by mutableStateOf(false)

    // Status & Export Progress Banners
    private var statusBanner by mutableStateOf<String?>(null)
    private var processingBanner by mutableStateOf<String?>(null)

    // Deferred Intent Actions (executed right after unlock)
    private var pendingNewDiaryIntent = false
    private var pendingIncomingArchiveUri: Uri? = null
    private var pendingSharedContent: PendingSharedContent? = null

    // Security & Picker Tracking
    private var isSystemPickerActive = false
    private var isActivityForeground by mutableStateOf(false)
    private var recentsPrivacyOverlayView: View? = null

    // Permission Launcher
    private lateinit var notifPermissionLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        // Switch away from the launch theme immediately so Compose PopupLayout windows (cursor/selection handles) never inherit launch background drawables
        setTheme(R.style.AppTheme_NoActionBar)
        // Follow system dark configuration so System / Auto and Dynamic Color themes track OS dark mode accurately
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        repository = NativeVaultRepository(applicationContext)
        mediaEngine = NativeMediaEngine(applicationContext, repository)
        streamCryptoEngine = StreamCryptoEngine(applicationContext, repository)
        exportEngine = NativeExportEngine(applicationContext, repository, mediaEngine)

        appThemeMode = repository.getThemeMode()
        appDateTimeFont = repository.getDateTimeFont()
        currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        val initialPalette = resolveLikkhoPalette(
            context = applicationContext,
            themeMode = appThemeMode,
            isSystemDark = isSystemDarkConfiguration(applicationContext),
            hourOfDay = currentHourOfDay
        )
        runCatching {
            window?.setBackgroundDrawable(ColorDrawable(initialPalette.bg.toArgb()))
        }

        super.onCreate(savedInstanceState)
        currentInstance = this

        val passcodeProtected = repository.isPasscodeProtectionFastHint()
        isStealthGameCoverEnabled = passcodeProtected && repository.isStealthGameCoverFastHint()
        isPinScreenRevealedFromStealth = false

        initPermissionLaunchers()
        applySystemBars(appThemeMode)
        applyPasscodeSecurityFlags(passcodeProtected)

        parseIncomingIntent(intent)

        if (!passcodeProtected) {
            currentVaultMode = VaultMode.PRIMARY
            isHydratingVault = true
            isLocked = false
            currentRoute = NativeScreenRoute.HOME
        } else {
            isLocked = true
        }

        setContent {
            LaunchedEffect(appThemeMode) {
                if (appThemeMode == AppThemeMode.TIME_OF_DAY) {
                    while (true) {
                        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        if (nowHour != currentHourOfDay) {
                            currentHourOfDay = nowHour
                            applySystemBars(appThemeMode)
                        }
                        delay(60_000L)
                    }
                }
            }

            LaunchedEffect(statusBanner) {
                if (statusBanner != null) {
                    delay(3200L)
                    statusBanner = null
                }
            }

            LikkhoTheme(
                themeMode = appThemeMode,
                dateTimeFont = appDateTimeFont,
                currentHourOfDay = currentHourOfDay
            ) {
                val rootColors = LikkhoTheme.colors
                val isStandaloneCaptureOpen = showStandaloneQuickNoteModal ||
                    showStandaloneTodoModal ||
                    isDismissingStandaloneModal
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(rootColors.bg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .background(rootColors.surface)
                            .align(Alignment.TopCenter)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsBottomHeight(WindowInsets.navigationBars)
                            .background(rootColors.bg)
                            .align(Alignment.BottomCenter)
                    )
                    when {
                        isStandaloneCaptureOpen -> {
                            // Neutral scrim host while shortcut/tile capture dialog is open (no lockscreen/biometric interruption, no vault data exposed)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(rootColors.bg)
                            )
                        }

                        isLocked -> {
                            if (isStealthGameCoverEnabled && !isPinScreenRevealedFromStealth) {
                                key(stealthCoverSessionSeq) {
                                    StealthDictionaryWikiScreen(
                                        onRevealPasscode = {
                                            applySystemBars(appThemeMode)
                                            isPinScreenRevealedFromStealth = true
                                        }
                                    )
                                }
                            } else {
                                PasscodeLockScreen(
                                    repository = repository,
                                    biometricsEnabled = repository.isBiometricEnabled() && repository.hasPrimaryPasscode(),
                                    isActivityForeground = isActivityForeground,
                                    onBackToCover = if (isStealthGameCoverEnabled) {
                                        {
                                            stealthCoverSessionSeq += 1
                                            isPinScreenRevealedFromStealth = false
                                        }
                                    } else {
                                        null
                                    },
                                    onUnlocked = { unlockedMode ->
                                        onVaultUnlocked(unlockedMode)
                                    }
                                )
                            }
                        }

                        else -> {
                            when (currentRoute) {
                                NativeScreenRoute.HOME -> {
                                    if (currentVaultMode == VaultMode.PRIMARY) {
                                        EverydayShellScreen(
                                            quickNotes = quickNotes,
                                            todos = todos,
                                            repository = repository,
                                            isLoadingVault = isHydratingVault,
                                            clockPrefsVersion = clockPrefsVersion,
                                            statusBanner = statusBanner,
                                            processingBanner = processingBanner,
                                            onDismissStatusBanner = { statusBanner = null },
                                            onLockApp = { lockVault() },
                                            onOpenSettings = {
                                                settingsInitialSubPage = SettingsSubPage.MAIN
                                                currentRoute = NativeScreenRoute.SETTINGS
                                            },
                                            onQuickNotesUpdated = { updatedNotes ->
                                                quickNotes = updatedNotes
                                            },
                                            onTodosUpdated = { updatedTodos ->
                                                todos = updatedTodos
                                            },
                                            onSystemPickerStateChanged = { isOpen ->
                                                isSystemPickerActive = isOpen
                                            }
                                        )
                                    } else {
                                        SecretWritingScreen(
                                            logs = logs,
                                            secretMediaItems = secretMediaItems,
                                            legacyPrimaryLogsCount = legacyPrimaryLogsCount,
                                            repository = repository,
                                            mediaEngine = mediaEngine,
                                            isLoadingLogs = isHydratingVault,
                                            statusBanner = statusBanner,
                                            processingBanner = processingBanner,
                                            onDismissStatusBanner = { statusBanner = null },
                                            onMigrateLegacyPrimaryLogs = {
                                                migrateLegacyPrimaryLogsIntoSecretVault()
                                            },
                                            onSecretMediaItemsUpdated = { updatedMedia ->
                                                secretMediaItems = updatedMedia
                                            },
                                            onSystemPickerStateChanged = { isOpen ->
                                                isSystemPickerActive = isOpen
                                            },
                                            onLockApp = { lockVault() },
                                            onOpenSettings = {
                                                settingsInitialSubPage = SettingsSubPage.MAIN
                                                currentRoute = NativeScreenRoute.SETTINGS
                                            },
                                            onCreateEntry = {
                                                editingLog = null
                                                secretEditorStartInEditMode = true
                                                currentRoute = NativeScreenRoute.SECRET_EDITOR
                                            },
                                            onOpenEntry = { log ->
                                                editingLog = log
                                                secretEditorStartInEditMode = false
                                                currentRoute = NativeScreenRoute.SECRET_EDITOR
                                            },
                                            onOpenTextDocument = { doc ->
                                                editingSecretTextDoc = doc
                                                secretTextStartInEditMode = false
                                                currentRoute = NativeScreenRoute.SECRET_TEXT_EDITOR
                                            },
                                            onEditTextDocument = { doc ->
                                                editingSecretTextDoc = doc
                                                secretTextStartInEditMode = true
                                                currentRoute = NativeScreenRoute.SECRET_TEXT_EDITOR
                                            },
                                            onTogglePin = { log ->
                                                val updated = log.copy(pinned = !log.pinned)
                                                lifecycleScope.launch {
                                                    val refreshed = withContext(Dispatchers.IO) {
                                                        repository.upsertLog(VaultMode.DECOY, updated)
                                                    }
                                                    logs = refreshed
                                                }
                                            },
                                            onShareLikkho = { log ->
                                                shareDiaryAsLikkho(log)
                                            },
                                            onExportEntry = { log, format ->
                                                exportSingleDiary(log, format)
                                            },
                                            onDeleteEntry = { log ->
                                                handleSecretDeleteLog(log.id)
                                            }
                                        )
                                    }
                                }

                                NativeScreenRoute.SECRET_EDITOR -> {
                                    if (currentVaultMode == VaultMode.DECOY) {
                                        SecretWritingEditorScreen(
                                            initialLog = editingLog,
                                            startInEditMode = secretEditorStartInEditMode,
                                            repository = repository,
                                            mediaEngine = mediaEngine,
                                            onSaveLog = { savedLog, exitAfterSave ->
                                                handleSecretSaveLog(savedLog, exitAfterSave)
                                            },
                                            onDeleteLog = { deletedId ->
                                                handleSecretDeleteLog(deletedId)
                                            },
                                            onShareLikkho = { target ->
                                                shareDiaryAsLikkho(target)
                                            },
                                            onExportEntry = { target, format ->
                                                exportSingleDiary(target, format)
                                            },
                                            onSystemPickerStateChanged = { isOpen ->
                                                isSystemPickerActive = isOpen
                                            },
                                            onExitWorkspace = {
                                                editingLog = null
                                                currentRoute = NativeScreenRoute.HOME
                                            }
                                        )
                                    } else {
                                        currentRoute = NativeScreenRoute.HOME
                                    }
                                }

                                NativeScreenRoute.SECRET_TEXT_EDITOR -> {
                                    val activeDoc = editingSecretTextDoc
                                    if (currentVaultMode == VaultMode.DECOY && activeDoc != null) {
                                        SecretTextDocumentScreen(
                                            initialItem = activeDoc,
                                            startInEditMode = secretTextStartInEditMode,
                                            onSaveDocument = { savedDoc, exitAfterSave ->
                                                lifecycleScope.launch {
                                                    val refreshed = withContext(Dispatchers.IO) {
                                                        repository.upsertSecretMediaItem(VaultMode.DECOY, savedDoc)
                                                    }
                                                    secretMediaItems = refreshed
                                                    editingSecretTextDoc = savedDoc
                                                    if (exitAfterSave) {
                                                        editingSecretTextDoc = null
                                                        currentRoute = NativeScreenRoute.HOME
                                                    }
                                                }
                                            },
                                            onDeleteDocument = { deletedId ->
                                                lifecycleScope.launch {
                                                    val remaining = withContext(Dispatchers.IO) {
                                                        repository.deleteSecretMediaItem(
                                                            VaultMode.DECOY,
                                                            deletedId,
                                                            pruneFiles = false
                                                        )
                                                    }
                                                    secretMediaItems = remaining
                                                    editingSecretTextDoc = null
                                                    currentRoute = NativeScreenRoute.HOME
                                                    statusBanner = "Document deleted."
                                                }
                                            },
                                            onExitWorkspace = {
                                                editingSecretTextDoc = null
                                                currentRoute = NativeScreenRoute.HOME
                                            }
                                        )
                                    } else {
                                        editingSecretTextDoc = null
                                        currentRoute = NativeScreenRoute.HOME
                                    }
                                }

                                NativeScreenRoute.SETTINGS -> {
                                    SettingsScreen(
                                        vaultMode = currentVaultMode,
                                        themeMode = appThemeMode,
                                        logs = logs,
                                        legacyPrimaryLogsCount = if (currentVaultMode == VaultMode.DECOY) legacyPrimaryLogsCount else 0,
                                        documents = documents,
                                        savedPasswords = savedPasswords,
                                        repository = repository,
                                        streamCryptoEngine = streamCryptoEngine,
                                        mediaEngine = mediaEngine,
                                        exportEngine = exportEngine,
                                        onSelectThemeMode = { selectedMode ->
                                            appThemeMode = selectedMode
                                            repository.setThemeMode(selectedMode)
                                            applySystemBars(selectedMode)
                                        },
                                        onBundleRestored = { bundle ->
                                            applyRestoredBackupBundle(bundle)
                                        },
                                        onRestoreSingleDiary = { restoredLog ->
                                            lifecycleScope.launch {
                                                val nextLogs = withContext(Dispatchers.IO) {
                                                    repository.upsertLog(currentVaultMode, restoredLog)
                                                }
                                                logs = nextLogs
                                                statusBanner = "Restored \"${restoredLog.heading.ifBlank { "Entry" }}\"."
                                            }
                                        },
                                        onLegacyPrimaryLogsMigrated = { migratedLogs ->
                                            logs = migratedLogs
                                            legacyPrimaryLogsCount = 0
                                            statusBanner = "Moved legacy diaries into Secret Writing."
                                        },
                                        onTodosUpdated = { updatedTodos ->
                                            todos = updatedTodos
                                        },
                                        onDocumentsUpdated = { updatedDocuments ->
                                            documents = updatedDocuments
                                        },
                                        onPasswordsUpdated = { updatedPasswords ->
                                            savedPasswords = updatedPasswords
                                        },
                                        onSystemPickerStateChanged = { isOpen ->
                                            isSystemPickerActive = isOpen
                                        },
                                        onHomepageClockSettingsChanged = {
                                            clockPrefsVersion += 1
                                        },
                                        onSwitchedToPrimaryVault = {
                                            onVaultUnlocked(VaultMode.PRIMARY)
                                        },
                                        onClearAllDataCompleted = {
                                            handleClearAllDataCompleted()
                                        },
                                        onBack = {
                                            applyPasscodeSecurityFlags(repository.isAppPasscodeProtectionEnabled())
                                            clockPrefsVersion += 1
                                            currentRoute = NativeScreenRoute.HOME
                                            lifecycleScope.launch {
                                                savedPasswords = withContext(Dispatchers.IO) {
                                                    repository.loadSavedPasswords(currentVaultMode)
                                                }
                                            }
                                        },
                                        initialSubPage = settingsInitialSubPage
                                    )
                                }
                            }
                        }
                    }

                    if (showStandaloneQuickNoteModal) {
                        QuickNoteModal(
                            initialNote = null,
                            onDismiss = { dismissStandaloneQuickNoteModal() },
                            onSave = { savedNote ->
                                saveStandaloneQuickNote(savedNote)
                            }
                        )
                    }

                    if (showStandaloneTodoModal) {
                        TodoModal(
                            initialTodo = null,
                            onDismiss = { dismissStandaloneTodoModal() },
                            onSave = { savedTodo ->
                                saveStandaloneTodo(savedTodo)
                            }
                        )
                    }
                }
            }
        }

        if (!passcodeProtected) {
            hydratePrimaryVaultAtStartup()
        } else {
            lifecycleScope.launch {
                val (verifiedProtected, verifiedStealthDual) = withContext(Dispatchers.IO) {
                    repository.isAppPasscodeProtectionEnabled() to repository.isDualVaultPasscodeActive()
                }
                if (!verifiedProtected) {
                    isStealthGameCoverEnabled = false
                    isPinScreenRevealedFromStealth = false
                    applyPasscodeSecurityFlags(false)
                    hydratePrimaryVaultAtStartup()
                } else {
                    isStealthGameCoverEnabled = verifiedStealthDual
                    withContext(Dispatchers.IO) {
                        val primaryNotes = repository.loadQuickNotes(VaultMode.PRIMARY)
                        QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(this@NativeMainActivity, primaryNotes)
                        val primaryTodos = repository.pruneExpiredTodos(VaultMode.PRIMARY)
                        TodoNotificationScheduler.resyncAll(this@NativeMainActivity, primaryTodos)
                    }
                    checkPendingTodoDoneFromNotification()
                    processPendingActionsIfReady()
                    scheduleNotificationPermissionRequestIfNeeded()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIncomingIntent(intent)
        processPendingActionsIfReady()
    }

    override fun onResume() {
        super.onResume()
        currentInstance = this
        isActivityForeground = true
        isSystemPickerActive = false
        hideRecentsPrivacyShield()
        currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        applySystemBars(appThemeMode)
        applyPasscodeSecurityFlags(repository.isAppPasscodeProtectionEnabled())

        checkPendingTodoDoneFromNotification()
        if (!isLocked) {
            processPendingActionsIfReady()
        }
    }

    override fun onPause() {
        isActivityForeground = false
        clearNativeSelection()
        if (repository.isAppPasscodeProtectionEnabled() && !isSystemPickerActive) {
            showRecentsPrivacyShield()
        }
        super.onPause()
    }

    override fun onStop() {
        isActivityForeground = false
        clearNativeSelection()
        isDismissingStandaloneModal = false
        if (repository.isAppPasscodeProtectionEnabled() && !isSystemPickerActive) {
            showRecentsPrivacyShield()
            if (!isChangingConfigurations) {
                if (!isLocked) {
                    lockVault()
                } else {
                    isStealthGameCoverEnabled = repository.isDualVaultPasscodeActive()
                    isPinScreenRevealedFromStealth = false
                    stealthCoverSessionSeq += 1
                }
            }
        }
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideRecentsPrivacyShield()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySystemBars(appThemeMode)
    }

    override fun onDestroy() {
        if (currentInstance === this) {
            currentInstance = null
        }
        super.onDestroy()
    }

    // ==================== Startup & Vault Hydration ====================

    private fun initPermissionLaunchers() {
        notifPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { _ ->
            // Quick note / reminder notifications will publish cleanly next sync if granted
        }
    }

    private fun scheduleNotificationPermissionRequestIfNeeded() {
        if (!showStandaloneQuickNoteModal && !showStandaloneTodoModal && Build.VERSION.SDK_INT >= 33) {
            mainHandler.postDelayed({
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    runCatching { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }
            }, 900L)
        }
    }

    private fun hydratePrimaryVaultAtStartup() {
        isHydratingVault = true
        lifecycleScope.launch {
            try {
                val hydrated = withContext(Dispatchers.IO) {
                    loadVaultDataParallel(VaultMode.PRIMARY)
                }
                currentVaultMode = VaultMode.PRIMARY
                logs = hydrated.logs
                legacyPrimaryLogsCount = 0
                quickNotes = hydrated.quickNotes
                todos = hydrated.todos
                trackers = hydrated.trackers
                reminders = hydrated.reminders
                documents = hydrated.documents
                savedPasswords = hydrated.savedPasswords
                secretMediaItems = hydrated.secretMediaItems
                isLocked = false
            } finally {
                isHydratingVault = false
            }

            withContext(Dispatchers.IO) {
                QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(
                    this@NativeMainActivity,
                    quickNotes
                )
                TodoNotificationScheduler.resyncAll(
                    this@NativeMainActivity,
                    todos
                )
                AutoBackupScheduler.resyncAll(this@NativeMainActivity, repository)
            }
            val syncedReminders = withContext(Dispatchers.IO) {
                ReminderAlarmScheduler.rescheduleAllPendingAlarms(
                    this@NativeMainActivity,
                    VaultMode.PRIMARY
                )
            }
            reminders = syncedReminders

            checkPendingTodoDoneFromNotification()
            processPendingActionsIfReady()
            scheduleNotificationPermissionRequestIfNeeded()
        }
    }

    private suspend fun loadVaultDataParallel(mode: VaultMode): HydratedVaultData = coroutineScope {
        val logsDeferred = async(Dispatchers.IO) { repository.loadLogs(mode) }
        val legacyCountDeferred = async(Dispatchers.IO) {
            if (mode == VaultMode.DECOY) repository.getLegacyPrimaryLogsCount() else 0
        }
        val notesDeferred = async(Dispatchers.IO) { repository.loadQuickNotes(mode) }
        val todosDeferred = async(Dispatchers.IO) {
            if (mode == VaultMode.PRIMARY) repository.pruneExpiredTodos(VaultMode.PRIMARY) else emptyList()
        }
        val trackersDeferred = async(Dispatchers.IO) { repository.loadTrackers(mode) }
        val remindersDeferred = async(Dispatchers.IO) { repository.loadReminders(mode) }
        val docsDeferred = async(Dispatchers.IO) { repository.loadDocuments(mode) }
        val passwordsDeferred = async(Dispatchers.IO) { repository.loadSavedPasswords(mode) }
        val secretMediaDeferred = async(Dispatchers.IO) {
            if (mode == VaultMode.DECOY) repository.loadSecretMediaItems(VaultMode.DECOY) else emptyList()
        }
        HydratedVaultData(
            logs = logsDeferred.await(),
            legacyPrimaryLogsCount = legacyCountDeferred.await(),
            quickNotes = notesDeferred.await(),
            todos = todosDeferred.await(),
            trackers = trackersDeferred.await(),
            reminders = remindersDeferred.await(),
            documents = docsDeferred.await(),
            savedPasswords = passwordsDeferred.await(),
            secretMediaItems = secretMediaDeferred.await()
        )
    }

    private fun onVaultUnlocked(mode: VaultMode) {
        if (isHydratingVault) return
        isHydratingVault = true

        lifecycleScope.launch {
            try {
                val hydrated = withContext(Dispatchers.IO) {
                    loadVaultDataParallel(mode)
                }
                currentVaultMode = mode
                logs = hydrated.logs
                legacyPrimaryLogsCount = hydrated.legacyPrimaryLogsCount
                quickNotes = hydrated.quickNotes
                todos = hydrated.todos
                trackers = hydrated.trackers
                reminders = hydrated.reminders
                documents = hydrated.documents
                savedPasswords = hydrated.savedPasswords
                secretMediaItems = hydrated.secretMediaItems
                editingLog = null
                statusBanner = null
                currentRoute = NativeScreenRoute.HOME
                isPinScreenRevealedFromStealth = false
                isLocked = false
                applySystemBars(appThemeMode)
            } finally {
                isHydratingVault = false
            }

            withContext(Dispatchers.IO) {
                QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(
                    this@NativeMainActivity,
                    quickNotes
                )
            }
            if (mode == VaultMode.PRIMARY) {
                withContext(Dispatchers.IO) {
                    TodoNotificationScheduler.resyncAll(this@NativeMainActivity, todos)
                }
                val syncedReminders = withContext(Dispatchers.IO) {
                    ReminderAlarmScheduler.rescheduleAllPendingAlarms(
                        this@NativeMainActivity,
                        VaultMode.PRIMARY
                    )
                }
                reminders = syncedReminders
            }

            withContext(Dispatchers.IO) {
                AutoBackupScheduler.resyncSpace(this@NativeMainActivity, mode, repository)
            }
            applyPasscodeSecurityFlags(repository.isAppPasscodeProtectionEnabled())
            processPendingActionsIfReady()
        }
    }

    private fun lockVault() {
        editingLog = null
        editingSecretTextDoc = null
        logs = emptyList()
        legacyPrimaryLogsCount = 0
        quickNotes = emptyList()
        todos = emptyList()
        trackers = emptyList()
        reminders = emptyList()
        documents = emptyList()
        savedPasswords = emptyList()
        secretMediaItems = emptyList()
        statusBanner = null
        currentRoute = NativeScreenRoute.HOME
        isStealthGameCoverEnabled = repository.isAppPasscodeProtectionEnabled() && repository.isDualVaultPasscodeActive()
        isPinScreenRevealedFromStealth = false
        stealthCoverSessionSeq += 1
        isLocked = true
        applySystemBars(appThemeMode)
        applyPasscodeSecurityFlags(repository.isAppPasscodeProtectionEnabled())
    }

    private fun handleClearAllDataCompleted() {
        cancelAllLoadedReminders()
        TodoNotificationScheduler.cancelAllActiveNotifications(this, todos)
        QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(this, quickNotes)
        AutoBackupScheduler.cancelAll(this)
        appThemeMode = AppThemeMode.LIGHT
        appDateTimeFont = AppDateTimeFont.SPACE_MONO
        logs = emptyList()
        legacyPrimaryLogsCount = 0
        quickNotes = emptyList()
        todos = emptyList()
        trackers = emptyList()
        reminders = emptyList()
        documents = emptyList()
        savedPasswords = emptyList()
        secretMediaItems = emptyList()
        editingLog = null
        editingSecretTextDoc = null
        currentVaultMode = VaultMode.PRIMARY
        currentRoute = NativeScreenRoute.HOME
        isStealthGameCoverEnabled = false
        isPinScreenRevealedFromStealth = false
        isLocked = false
        applySystemBars(AppThemeMode.LIGHT)
        applyPasscodeSecurityFlags(false)
        statusBanner = "All Likkho vault data cleared."
    }

    private fun cancelAllLoadedReminders() {
        for (l in logs) {
            if (l.reminderAt != null) {
                ReminderAlarmScheduler.cancelDiaryReminder(this, l.id)
            }
        }
        for (r in reminders) {
            ReminderAlarmScheduler.cancelReminder(this, r.id)
        }
    }

    private fun applyRestoredBackupBundle(bundle: VaultBackupBundle) {
        lifecycleScope.launch {
            val (restoredReminders, nextLegacyCount) = withContext(Dispatchers.IO) {
                QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(
                    this@NativeMainActivity,
                    bundle.quickNotes
                )
                val syncedReminders = if (currentVaultMode == VaultMode.PRIMARY) {
                    ReminderAlarmScheduler.rescheduleAllPendingAlarms(
                        this@NativeMainActivity,
                        VaultMode.PRIMARY
                    )
                } else {
                    bundle.reminders
                }
                val legacyCount = if (currentVaultMode == VaultMode.DECOY) {
                    repository.getLegacyPrimaryLogsCount()
                } else {
                    0
                }
                syncedReminders to legacyCount
            }
            logs = bundle.logs
            legacyPrimaryLogsCount = nextLegacyCount
            quickNotes = bundle.quickNotes
            trackers = bundle.trackers
            reminders = restoredReminders
            documents = bundle.documents
            savedPasswords = bundle.savedPasswords
            secretMediaItems = if (currentVaultMode == VaultMode.DECOY) bundle.secretMediaItems else emptyList()
            currentRoute = NativeScreenRoute.HOME
            statusBanner = if (currentVaultMode == VaultMode.DECOY) {
                val mediaPart = if (bundle.secretMediaItems.isNotEmpty()) {
                    " & ${bundle.secretMediaItems.size} vault files"
                } else {
                    ""
                }
                if (bundle.skippedMediaCount > 0) {
                    "Restored ${bundle.logs.size} entries$mediaPart (${bundle.skippedMediaCount} files skipped)."
                } else {
                    "Restored ${bundle.logs.size} encrypted entries$mediaPart."
                }
            } else {
                val restoredItems = bundle.quickNotes.size +
                    bundle.trackers.size +
                    bundle.reminders.size +
                    bundle.documents.size +
                    bundle.savedPasswords.size
                "Restored $restoredItems items to vault."
            }
        }
    }

    private fun migrateLegacyPrimaryLogsIntoSecretVault() {
        if (currentVaultMode != VaultMode.DECOY) return
        processingBanner = "Moving legacy diaries into Secret Writing..."
        lifecycleScope.launch {
            val (addedCount, migratedLogs) = withContext(Dispatchers.IO) {
                val added = repository.migrateLegacyPrimaryLogsToSecretVault(removeFromPrimary = true)
                added to repository.loadLogs(VaultMode.DECOY)
            }
            processingBanner = null
            logs = migratedLogs
            legacyPrimaryLogsCount = 0
            statusBanner = if (addedCount > 0) {
                "Moved $addedCount legacy ${if (addedCount == 1) "diary" else "diaries"} into Secret Writing."
            } else {
                "Legacy diaries synced into Secret Writing."
            }
        }
    }

    // ==================== Secret Writing Callbacks ====================

    private fun handleSecretSaveLog(savedLog: DiaryLog, exitAfterSave: Boolean) {
        lifecycleScope.launch {
            val nextLogs = withContext(Dispatchers.IO) {
                repository.upsertLog(VaultMode.DECOY, savedLog)
            }
            logs = nextLogs
            editingLog = savedLog
            if (exitAfterSave) {
                editingLog = null
                currentRoute = NativeScreenRoute.HOME
            }
        }
    }

    private fun handleSecretDeleteLog(deletedId: String) {
        ReminderAlarmScheduler.cancelDiaryReminder(this, deletedId)
        lifecycleScope.launch {
            val remaining = withContext(Dispatchers.IO) {
                repository.deleteLog(VaultMode.DECOY, deletedId)
            }
            logs = remaining
            editingLog = null
            currentRoute = NativeScreenRoute.HOME
            statusBanner = "Entry deleted."
        }
    }

    // ==================== Secret Writing Export & `.likkho` Share ====================

    private fun shareDiaryAsLikkho(log: DiaryLog) {
        processingBanner = "Packing \"${log.heading.ifBlank { "Diary" }}\" (.likkho)..."
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val file = exportEngine.packDiaryToLikkhoFile(log)
                    exportEngine.buildShareLikkhoIntent(file, log.heading)
                }
            }
            processingBanner = null
            res.onSuccess { chooserIntent ->
                isSystemPickerActive = true
                runCatching { startActivity(chooserIntent) }
                    .onFailure {
                        isSystemPickerActive = false
                        Toast.makeText(
                            this@NativeMainActivity,
                            "Unable to open share sheet: ${it.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }.onFailure { err ->
                Toast.makeText(
                    this@NativeMainActivity,
                    "Share error: ${err.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun exportSingleDiary(log: DiaryLog, format: NativeExportFormat) {
        processingBanner = "Exporting \"${log.heading.ifBlank { "Diary" }}\" (.${format.ext})..."
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    exportEngine.exportDiaryToDownloads(log, format)
                }
            }
            processingBanner = null
            res.onSuccess { exported ->
                statusBanner = "Saved to ${exported.displayLocation}"
                Toast.makeText(
                    this@NativeMainActivity,
                    "Saved to ${exported.displayLocation}",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@NativeMainActivity,
                    "Export failed: ${err.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // ==================== Standalone Quick Note & Intent Handling ====================

    private fun parseIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        val action = incoming.action
        val extraAction = incoming.getStringExtra("action")
        val dataUri = incoming.data

        if ("quick_note" == extraAction ||
            "com.likkho.diary.ACTION_QUICK_NOTE" == action ||
            "quick_note" == dataUri?.getQueryParameter("action")
        ) {
            isDismissingStandaloneModal = false
            openedFromExternalQuickNoteIntent = true
            showStandaloneQuickNoteModal = true
            showStandaloneTodoModal = false
            clearIntentAction(incoming)
            return
        }

        if ("todo" == extraAction ||
            TodoNotificationScheduler.ACTION_TODO == action ||
            "todo" == dataUri?.getQueryParameter("action")
        ) {
            isDismissingStandaloneModal = false
            openedFromExternalTodoIntent = true
            showStandaloneTodoModal = true
            showStandaloneQuickNoteModal = false
            clearIntentAction(incoming)
            return
        }

        if ("new_diary" == extraAction ||
            "com.likkho.diary.ACTION_NEW_DIARY" == action ||
            "new_diary" == dataUri?.getQueryParameter("action")
        ) {
            pendingNewDiaryIntent = true
            clearIntentAction(incoming)
            return
        }

        if (Intent.ACTION_VIEW == action || Intent.ACTION_EDIT == action || Intent.ACTION_SEND == action) {
            @Suppress("DEPRECATION")
            val streamUri: Uri? = if (Intent.ACTION_SEND == action) {
                incoming.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                    ?: incoming.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            } else {
                null
            }
            val candidateUri = dataUri ?: streamUri

            if (Intent.ACTION_SEND == action && !isLikelyLikkhoArchiveIntent(incoming, candidateUri)) {
                val subject = incoming.getStringExtra(Intent.EXTRA_SUBJECT)
                    ?: incoming.getStringExtra(Intent.EXTRA_TITLE)
                    ?: ""
                val text = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                    ?: incoming.getStringExtra(Intent.EXTRA_TEXT)
                    ?: ""
                if (subject.isNotBlank() || text.isNotBlank() || candidateUri != null) {
                    pendingSharedContent = PendingSharedContent(subject.trim(), text.trim(), candidateUri)
                }
                clearIntentAction(incoming)
            } else if (candidateUri != null) {
                pendingIncomingArchiveUri = candidateUri
                clearIntentAction(incoming)
            }
        }
    }

    private fun clearIntentAction(intent: Intent) {
        intent.action = Intent.ACTION_MAIN
        intent.removeExtra("action")
        intent.data = null
    }

    private fun isLikelyLikkhoArchiveIntent(intent: Intent, uri: Uri?): Boolean {
        val mime = intent.type?.lowercase(Locale.US).orEmpty()
        if (mime.contains("likkho")) return true
        if (uri != null) {
            if (uri.toString().lowercase(Locale.US).endsWith(".likkho")) return true
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val name = c.getString(0)
                        if (name != null && name.lowercase(Locale.US).endsWith(".likkho")) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun processPendingActionsIfReady() {
        if (isLocked) return

        val archiveUri = pendingIncomingArchiveUri
        if (archiveUri != null) {
            pendingIncomingArchiveUri = null
            if (currentVaultMode != VaultMode.DECOY) {
                Toast.makeText(
                    this@NativeMainActivity,
                    "Archive cannot be opened in Everyday mode.",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            processingBanner = "Opening shared .likkho archive..."
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val unpacked = exportEngine.unpackLikkhoFromUri(archiveUri)
                        val updatedLogs = repository.upsertLog(VaultMode.DECOY, unpacked)
                        unpacked to updatedLogs
                    }
                }
                processingBanner = null
                res.onSuccess { (unpacked, updatedLogs) ->
                    logs = updatedLogs
                    editingLog = unpacked
                    secretEditorStartInEditMode = false
                    currentRoute = NativeScreenRoute.SECRET_EDITOR
                    statusBanner = "Opened \"${unpacked.heading.ifBlank { "Shared Entry" }}\"."
                }.onFailure { err ->
                    Toast.makeText(
                        this@NativeMainActivity,
                        "Could not open .likkho archive: ${err.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            return
        }

        val shared = pendingSharedContent
        if (shared != null) {
            pendingSharedContent = null
            if (currentVaultMode == VaultMode.PRIMARY) {
                lifecycleScope.launch {
                    val now = System.currentTimeMillis()
                    if (shared.mediaUri != null) {
                        val importedResult = withContext(Dispatchers.IO) {
                            val imp = repository.importDocumentFromUri(shared.mediaUri)
                            if (imp != null) {
                                val fallbackTitle = imp.fileName.substringBeforeLast('.').ifBlank { "Shared Document" }
                                val doc = PersonalDocument(
                                    id = "doc_share_${now}_${UUID.randomUUID().toString().take(4)}",
                                    title = shared.title.ifBlank { fallbackTitle },
                                    category = DocumentCategory.OTHER,
                                    fileId = imp.fileId,
                                    fileName = imp.fileName,
                                    mimeType = imp.mimeType,
                                    fileSizeBytes = imp.sizeBytes,
                                    notes = shared.text,
                                    pinned = false,
                                    createdAt = now,
                                    updatedAt = now
                                )
                                doc to repository.upsertDocument(VaultMode.PRIMARY, doc)
                            } else {
                                null
                            }
                        }
                        if (importedResult != null) {
                            documents = importedResult.second
                            statusBanner = "Saved document \"${importedResult.first.title}\"."
                            return@launch
                        }
                    }

                    val sharedBody = listOf(shared.title.trim(), shared.text.trim())
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .joinToString("\n\n")
                    if (sharedBody.isBlank()) {
                        statusBanner = "Could not import shared file."
                        return@launch
                    }
                    val newNote = QuickNote(
                        id = "qn_share_${now}_${UUID.randomUUID().toString().take(4)}",
                        title = "",
                        content = sharedBody,
                        createdAt = now,
                        updatedAt = now,
                        isDone = false,
                        isChecklist = false,
                        isPinnedToNotification = false
                    )
                    val nextNotes = withContext(Dispatchers.IO) {
                        val updated = listOf(newNote) + repository.loadQuickNotes(VaultMode.PRIMARY)
                        repository.saveQuickNotes(VaultMode.PRIMARY, updated)
                        QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(this@NativeMainActivity, updated)
                        updated
                    }
                    quickNotes = nextNotes
                    statusBanner = "Saved shared quick note."
                }
                return
            }
            processingBanner = "Creating shared draft..."
            lifecycleScope.launch {
                val created = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val dateStamp = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(now))
                    val timeStamp = SimpleDateFormat("hh:mm a", Locale.US).format(Date(now))
                    val canvasImgs = ArrayList<CanvasDraggableImage>()
                    if (shared.mediaUri != null) {
                        runCatching { mediaEngine.importImageFromUri(shared.mediaUri) }
                            .getOrNull()?.let { imp ->
                                val w = imp.width.coerceIn(120, 280).toDouble()
                                val aspect = imp.height.toDouble() / imp.width.coerceAtLeast(1).toDouble()
                                canvasImgs.add(
                                    CanvasDraggableImage(
                                        id = "img_share_${now}",
                                        dataUrl = imp.assetUrl,
                                        x = 24.0,
                                        y = 80.0,
                                        width = w,
                                        height = (w * aspect).coerceAtLeast(80.0),
                                        opacity = 1.0,
                                        rotation = 0.0,
                                        layer = "foreground"
                                    )
                                )
                            }
                    }
                    val html = convertPlainTextToParagraphHtml(shared.text)
                    val preview = shared.text.replace(Regex("\\s+"), " ").trim().take(180)
                    val draft = DiaryLog(
                        id = "log_share_${now}_${UUID.randomUUID().toString().take(4)}",
                        heading = shared.title.ifBlank { "Shared Note" },
                        contentHtml = html,
                        plainPreview = preview,
                        createdAt = now,
                        updatedAt = now,
                        dateStamp = dateStamp,
                        timeStamp = timeStamp,
                        canvasImages = canvasImgs
                    )
                    val nextLogs = repository.upsertLog(VaultMode.DECOY, draft)
                    draft to nextLogs
                }
                processingBanner = null
                logs = created.second
                editingLog = created.first
                secretEditorStartInEditMode = true
                currentRoute = NativeScreenRoute.SECRET_EDITOR
            }
            return
        }

        if (pendingNewDiaryIntent) {
            pendingNewDiaryIntent = false
            if (currentVaultMode == VaultMode.PRIMARY) {
                showStandaloneTodoModal = true
            } else {
                editingLog = null
                secretEditorStartInEditMode = true
                currentRoute = NativeScreenRoute.SECRET_EDITOR
            }
        }
    }

    private fun saveStandaloneQuickNote(note: QuickNote) {
        val targetMode = if (isLocked) VaultMode.PRIMARY else currentVaultMode
        val shouldMinimize = openedFromExternalQuickNoteIntent
        val cleanNote = note.copy(isPinnedToNotification = false)
        lifecycleScope.launch {
            val nextNotes = withContext(Dispatchers.IO) {
                val existing = repository.loadQuickNotes(targetMode)
                val updated = listOf(cleanNote) + existing.filterNot { it.id == cleanNote.id }
                repository.saveQuickNotes(targetMode, updated)
                QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(this@NativeMainActivity, updated)
                updated
            }
            if (!isLocked && targetMode == currentVaultMode) {
                quickNotes = nextNotes
            }
            if (shouldMinimize || isLocked) {
                isDismissingStandaloneModal = true
            }
            showStandaloneQuickNoteModal = false
            openedFromExternalQuickNoteIntent = false
            Toast.makeText(
                this@NativeMainActivity,
                "Quick Note saved",
                Toast.LENGTH_SHORT
            ).show()
            if (shouldMinimize) {
                minimizeModalHost()
            } else {
                isDismissingStandaloneModal = false
            }
        }
    }

    fun notifyExternalQuickNoteSaved(mode: VaultMode, updatedNotes: List<QuickNote>) {
        mainHandler.post {
            if (!isLocked && currentVaultMode == mode) {
                quickNotes = updatedNotes
            }
        }
    }

    private fun dismissStandaloneQuickNoteModal() {
        val shouldMinimize = openedFromExternalQuickNoteIntent
        if (shouldMinimize || isLocked) {
            isDismissingStandaloneModal = true
        }
        showStandaloneQuickNoteModal = false
        openedFromExternalQuickNoteIntent = false
        if (shouldMinimize) {
            minimizeModalHost()
        } else {
            isDismissingStandaloneModal = false
        }
    }

    private fun saveStandaloneTodo(todo: TodoItem) {
        val shouldMinimize = openedFromExternalTodoIntent
        lifecycleScope.launch {
            val nextTodos = withContext(Dispatchers.IO) {
                val updated = repository.upsertTodo(VaultMode.PRIMARY, todo)
                TodoNotificationScheduler.resyncAll(this@NativeMainActivity, updated)
                updated
            }
            if (!isLocked && currentVaultMode == VaultMode.PRIMARY) {
                todos = nextTodos
            }
            if (shouldMinimize || isLocked) {
                isDismissingStandaloneModal = true
            }
            showStandaloneTodoModal = false
            openedFromExternalTodoIntent = false
            val toastLabel = if (todo.isPinnedToNotification || todo.dueAtMs != null) {
                "To-Do saved & scheduled"
            } else {
                "To-Do saved"
            }
            Toast.makeText(
                this@NativeMainActivity,
                toastLabel,
                Toast.LENGTH_SHORT
            ).show()
            if (shouldMinimize) {
                minimizeModalHost()
            } else {
                isDismissingStandaloneModal = false
            }
        }
    }

    fun notifyExternalTodosUpdated(mode: VaultMode, updatedTodos: List<TodoItem>) {
        mainHandler.post {
            if (!isLocked && currentVaultMode == mode) {
                todos = updatedTodos
            }
        }
    }

    private fun dismissStandaloneTodoModal() {
        val shouldMinimize = openedFromExternalTodoIntent
        if (shouldMinimize || isLocked) {
            isDismissingStandaloneModal = true
        }
        showStandaloneTodoModal = false
        openedFromExternalTodoIntent = false
        if (shouldMinimize) {
            minimizeModalHost()
        } else {
            isDismissingStandaloneModal = false
        }
    }

    private fun minimizeModalHost() {
        clearNativeSelection()
        hideSoftKeyboard()
        if (!moveTaskToBack(true)) {
            finish()
        }
    }

    fun onTodoMarkedDone(todoId: String) {
        if (todoId.isBlank()) return
        mainHandler.post {
            lifecycleScope.launch {
                val updatedPrimary = withContext(Dispatchers.IO) {
                    val existing = repository.loadTodos(VaultMode.PRIMARY)
                    val target = existing.firstOrNull { it.id == todoId } ?: return@withContext null
                    val now = System.currentTimeMillis()
                    val nextTodo = target.copy(
                        isCompleted = true,
                        completedAt = now,
                        isPinnedToNotification = false,
                        items = target.items.map { it.copy(checked = true) },
                        updatedAt = now
                    )
                    val updated = repository.upsertTodo(VaultMode.PRIMARY, nextTodo)
                    TodoNotificationScheduler.cancelAllForTodo(this@NativeMainActivity, todoId)
                    TodoNotificationScheduler.syncWidgetAndTile(this@NativeMainActivity, updated)
                    updated
                }
                if (!isLocked && currentVaultMode == VaultMode.PRIMARY && updatedPrimary != null) {
                    todos = updatedPrimary
                }
            }
        }
    }

    private fun checkPendingTodoDoneFromNotification() {
        val prefs = getSharedPreferences("likkho_saf_prefs", Context.MODE_PRIVATE)
        val pendingIds = LinkedHashSet<String>()
        prefs.getStringSet("pending_done_todo_ids", null)?.let { set ->
            set.filterTo(pendingIds) { it.isNotBlank() }
        }
        prefs.getString("pending_done_todo_id", null)?.takeIf { it.isNotBlank() }?.let {
            pendingIds.add(it)
        }
        if (pendingIds.isNotEmpty()) {
            prefs.edit()
                .remove("pending_done_todo_ids")
                .remove("pending_done_todo_id")
                .apply()
            pendingIds.forEach { onTodoMarkedDone(it) }
        }
    }

    // ==================== AlarmManager Receiver Sync ====================

    fun refreshRemindersFromVault() {
        mainHandler.post {
            if (isLocked) return@post
            val targetMode = currentVaultMode
            lifecycleScope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    repository.loadReminders(targetMode)
                }
                if (!isLocked && currentVaultMode == targetMode) {
                    reminders = loaded
                }
            }
        }
    }

    // ==================== Window System Bars & Privacy Shield ====================

    private fun applySystemBars(themeMode: AppThemeMode) {
        mainHandler.post {
            runCatching {
                val win = window ?: return@runCatching
                val decor = win.decorView
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    decor.isForceDarkAllowed = false
                }
                WindowCompat.setDecorFitsSystemWindows(win, false)

                val palette = resolveLikkhoPalette(
                    context = this,
                    themeMode = themeMode,
                    isSystemDark = isSystemDarkConfiguration(this),
                    hourOfDay = currentHourOfDay
                )
                val navColor = palette.bg.toArgb()

                @Suppress("DEPRECATION")
                win.statusBarColor = AndroidColor.TRANSPARENT
                @Suppress("DEPRECATION")
                win.navigationBarColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O || palette.isDark) {
                    AndroidColor.TRANSPARENT
                } else {
                    AndroidColor.parseColor("#80000000")
                }
                win.setBackgroundDrawable(ColorDrawable(navColor))
                decor.setBackgroundColor(navColor)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    win.navigationBarDividerColor = AndroidColor.TRANSPARENT
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    win.isStatusBarContrastEnforced = false
                    win.isNavigationBarContrastEnforced = false
                }

                val controller = WindowCompat.getInsetsController(win, decor)
                controller.isAppearanceLightStatusBars = !palette.isDark
                controller.isAppearanceLightNavigationBars = !palette.isDark
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun applyPasscodeSecurityFlags(enabled: Boolean) {
        mainHandler.post {
            runCatching {
                val win = window ?: return@runCatching
                if (enabled) {
                    win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    hideRecentsPrivacyShield()
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    setRecentsScreenshotEnabled(!enabled)
                }
            }
        }
    }

    private fun showRecentsPrivacyShield() {
        mainHandler.post {
            runCatching {
                val decor = window?.decorView as? ViewGroup ?: return@runCatching
                val overlay = recentsPrivacyOverlayView ?: View(this).apply {
                    setBackgroundColor(AndroidColor.BLACK)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    recentsPrivacyOverlayView = this
                }
                if (overlay.parent == null) {
                    decor.addView(overlay)
                }
                overlay.visibility = View.VISIBLE
                overlay.bringToFront()
            }
        }
    }

    private fun hideRecentsPrivacyShield() {
        mainHandler.post {
            runCatching {
                recentsPrivacyOverlayView?.visibility = View.GONE
            }
        }
    }

    private fun clearNativeSelection() {
        mainHandler.post {
            runCatching { currentFocus?.clearFocus() }
        }
    }

    private fun hideSoftKeyboard() {
        runCatching {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
            val target = currentFocus ?: window?.decorView
            if (target != null) {
                imm.hideSoftInputFromWindow(target.windowToken, 0)
            }
        }
    }

    private fun convertPlainTextToParagraphHtml(rawText: String): String {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.split(Regex("\\r?\\n")).joinToString("") { line ->
            val escaped = line
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            "<p>${if (escaped.isNotEmpty()) escaped else "&nbsp;"}</p>"
        }
    }

    private data class HydratedVaultData(
        val logs: List<DiaryLog>,
        val legacyPrimaryLogsCount: Int,
        val quickNotes: List<QuickNote>,
        val todos: List<TodoItem>,
        val trackers: List<RecurringTracker>,
        val reminders: List<StandaloneReminder>,
        val documents: List<PersonalDocument>,
        val savedPasswords: List<SavedPasswordItem>,
        val secretMediaItems: List<SecretVaultMediaItem> = emptyList()
    )

    companion object {
        @JvmField
        var currentInstance: NativeMainActivity? = null
    }
}
