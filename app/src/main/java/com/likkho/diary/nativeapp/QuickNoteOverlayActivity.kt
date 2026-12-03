package com.likkho.diary.nativeapp

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.likkho.diary.R
import com.likkho.diary.nativeapp.data.NativeVaultRepository
import com.likkho.diary.nativeapp.model.QuickNote
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.ui.screens.QuickNoteModal
import com.likkho.diary.nativeapp.ui.screens.QuickNoteSystemSync
import com.likkho.diary.nativeapp.ui.theme.AppDateTimeFont
import com.likkho.diary.nativeapp.ui.theme.AppThemeMode
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import com.likkho.diary.nativeapp.ui.theme.isSystemDarkConfiguration
import com.likkho.diary.nativeapp.ui.theme.resolveLikkhoPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Lightweight translucent floating overlay Activity for Quick Note launcher shortcuts,
 * Quick Settings tile, and Home Screen widget capture.
 *
 * - Runs in an isolated task with `android:excludeFromRecents="true"` so Likkho never
 *   appears in Android Recent Apps after capturing a note.
 * - Shows ONLY the editorial `QuickNoteModal` floating box directly over the user's
 *   home screen or active background app without opening the full Likkho app shell.
 */
class QuickNoteOverlayActivity : FragmentActivity() {

    private lateinit var repository: NativeVaultRepository

    private var appThemeMode by mutableStateOf(AppThemeMode.LIGHT)
    private var appDateTimeFont by mutableStateOf(AppDateTimeFont.SPACE_MONO)
    private var currentHourOfDay by mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private var dateFormatPattern by mutableStateOf(NativeVaultRepository.DEFAULT_HOMEPAGE_DATE_FORMAT)
    private var timeFormatPattern by mutableStateOf(NativeVaultRepository.DEFAULT_HOMEPAGE_TIME_FORMAT)
    private var isSaving by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme_TranslucentOverlay)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        repository = NativeVaultRepository(applicationContext)
        appThemeMode = repository.getThemeMode()
        appDateTimeFont = repository.getDateTimeFont()
        currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        dateFormatPattern = repository.getHomepageDateFormat()
        timeFormatPattern = repository.getHomepageTimeFormat()

        runCatching {
            window?.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        }

        super.onCreate(savedInstanceState)

        configureTransparentSystemBars()
        if (repository.isPasscodeProtectionFastHint()) {
            runCatching { window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }

        setContent {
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

            LikkhoTheme(
                themeMode = appThemeMode,
                dateTimeFont = appDateTimeFont,
                currentHourOfDay = currentHourOfDay
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    QuickNoteModal(
                        initialNote = null,
                        initialReadOnly = false,
                        datePattern = dateFormatPattern,
                        timePattern = timeFormatPattern,
                        scrimColor = Color.Transparent,
                        onDismiss = {
                            if (!isSaving) {
                                closeOverlayWithoutRecents()
                            }
                        },
                        onSave = { note ->
                            if (!isSaving) {
                                saveQuickNoteAndClose(note)
                            }
                        }
                    )
                }
            }
        }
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

    private fun saveQuickNoteAndClose(note: QuickNote) {
        isSaving = true
        val cleanNote = note.copy(isPinnedToNotification = false)
        lifecycleScope.launch {
            val nextNotes = withContext(Dispatchers.IO) {
                val existing = repository.loadQuickNotes(VaultMode.PRIMARY)
                val updated = listOf(cleanNote) + existing.filterNot { it.id == cleanNote.id }
                repository.saveQuickNotes(VaultMode.PRIMARY, updated)
                QuickNoteSystemSync.cancelAllLegacyQuickNoteNotifications(
                    this@QuickNoteOverlayActivity,
                    updated
                )
                updated
            }
            NativeMainActivity.currentInstance?.notifyExternalQuickNoteSaved(
                VaultMode.PRIMARY,
                nextNotes
            )
            Toast.makeText(
                this@QuickNoteOverlayActivity,
                "Quick Note saved",
                Toast.LENGTH_SHORT
            ).show()
            closeOverlayWithoutRecents()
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
