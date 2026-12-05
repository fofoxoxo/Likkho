package com.likkho.diary.nativeapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import com.likkho.diary.R
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.ui.screens.VoiceNoteRecorderModal
import com.likkho.diary.nativeapp.ui.theme.AppDateTimeFont
import com.likkho.diary.nativeapp.ui.theme.AppThemeMode
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import com.likkho.diary.nativeapp.ui.theme.isSystemDarkConfiguration
import com.likkho.diary.nativeapp.ui.theme.resolveLikkhoPalette
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * Lightweight 0%-dim translucent overlay Activity for Voice Quick Note launcher shortcuts,
 * Quick Settings tile, Home Screen widget Mic button, and ongoing recording notification tap.
 *
 * - Runs in an isolated task with `android:excludeFromRecents="true"` so Likkho stays out
 *   of Android Recent Apps.
 * - Background recording is owned by `VoiceNoteRecordingService`, so closing/backgrounding this
 *   overlay keeps recording continuously until the user taps Stop & Save or Discard.
 */
class VoiceNoteOverlayActivity : FragmentActivity() {

    private lateinit var repository: NativeVaultRepository
    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>

    private var appThemeMode by mutableStateOf(AppThemeMode.LIGHT)
    private var appDateTimeFont by mutableStateOf(AppDateTimeFont.SPACE_MONO)
    private var currentHourOfDay by mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private var hasMicPermission by mutableStateOf(false)
    private var awaitingSaveCompletion by mutableStateOf(false)
    private var autoStartAttempted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme_TranslucentOverlay)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        repository = NativeVaultRepository(applicationContext)
        appThemeMode = repository.getThemeMode()
        appDateTimeFont = repository.getDateTimeFont()
        currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        hasMicPermission = checkMicPermission()

        runCatching {
            window?.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        }

        permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { _ ->
            val granted = checkMicPermission()
            hasMicPermission = granted
            if (granted && VoiceNoteRecordingService.state.value.status == VoiceRecordingStatus.IDLE) {
                VoiceNoteRecordingService.startRecording(this)
            }
        }

        super.onCreate(savedInstanceState)

        configureTransparentSystemBars()
        if (repository.isPasscodeProtectionFastHint()) {
            runCatching { window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }

        val currentStatus = VoiceNoteRecordingService.state.value.status
        if (currentStatus == VoiceRecordingStatus.IDLE && !autoStartAttempted) {
            autoStartAttempted = true
            if (hasMicPermission) {
                VoiceNoteRecordingService.startRecording(this)
            } else {
                requestVoicePermissions()
            }
        }

        setContent {
            val recordingState by VoiceNoteRecordingService.state.collectAsState()

            LaunchedEffect(appThemeMode) {
                if (appThemeMode == AppThemeMode.TIME_OF_DAY) {
                    while (true) {
                        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        if (nowHour != currentHourOfDay) {
                            currentHourOfDay = nowHour
                            configureTransparentSystemBars()
                        }
                        delay(60_000L)
                    }
                }
            }

            LaunchedEffect(awaitingSaveCompletion, recordingState.status) {
                if (awaitingSaveCompletion && recordingState.status == VoiceRecordingStatus.IDLE) {
                    awaitingSaveCompletion = false
                    closeOverlayWithoutRecents()
                }
            }

            LikkhoTheme(
                themeMode = appThemeMode,
                dateTimeFont = appDateTimeFont,
                currentHourOfDay = currentHourOfDay
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    VoiceNoteRecorderModal(
                        recordingState = recordingState,
                        hasMicPermission = hasMicPermission,
                        scrimColor = Color.Transparent,
                        onRequestMicPermission = { requestVoicePermissions() },
                        onStartRecording = {
                            VoiceNoteRecordingService.clearError()
                            VoiceNoteRecordingService.startRecording(this@VoiceNoteOverlayActivity)
                        },
                        onTogglePause = {
                            VoiceNoteRecordingService.togglePause(this@VoiceNoteOverlayActivity)
                        },
                        onStopAndSave = { titleDraft, noteDraft ->
                            if (!awaitingSaveCompletion) {
                                awaitingSaveCompletion = true
                                VoiceNoteRecordingService.stopAndSave(
                                    context = this@VoiceNoteOverlayActivity,
                                    titleDraft = titleDraft,
                                    noteDraft = noteDraft
                                )
                            }
                        },
                        onDiscard = {
                            VoiceNoteRecordingService.discardRecording(this@VoiceNoteOverlayActivity)
                            closeOverlayWithoutRecents()
                        },
                        onKeepInBackgroundAndClose = {
                            closeOverlayWithoutRecents()
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasMicPermission = checkMicPermission()
    }

    private fun checkMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestVoicePermissions() {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                    this@VoiceNoteOverlayActivity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        runCatching { permissionLauncher.launch(perms) }
    }

    private fun configureTransparentSystemBars() {
        runCatching {
            val win = window ?: return@runCatching
            val decor = win.decorView
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            decor.setBackgroundColor(AndroidColor.TRANSPARENT)

            @Suppress("DEPRECATION")
            win.statusBarColor = AndroidColor.TRANSPARENT
            @Suppress("DEPRECATION")
            win.navigationBarColor = AndroidColor.TRANSPARENT

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                win.navigationBarDividerColor = AndroidColor.TRANSPARENT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isStatusBarContrastEnforced = false
                win.isNavigationBarContrastEnforced = false
            }

            val palette = resolveLikkhoPalette(
                context = this,
                themeMode = appThemeMode,
                isSystemDark = isSystemDarkConfiguration(this),
                hourOfDay = currentHourOfDay
            )
            val controller = WindowCompat.getInsetsController(win, decor)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun closeOverlayWithoutRecents() {
        runCatching {
            currentFocus?.clearFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val target = currentFocus ?: window?.decorView
            if (target != null) {
                imm?.hideSoftInputFromWindow(target.windowToken, 0)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            finishAndRemoveTask()
        } else {
            finish()
        }
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
