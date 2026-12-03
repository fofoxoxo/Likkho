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
import com.likkho.diary.nativeapp.model.TodoItem
import com.likkho.diary.nativeapp.model.VaultMode
import com.likkho.diary.nativeapp.notifications.TodoNotificationScheduler
import com.likkho.diary.nativeapp.ui.screens.TodoModal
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
 * Lightweight translucent floating overlay Activity for To-Do launcher shortcuts,
 * Quick Settings tile, and Home Screen widget capture.
 *
 * - Runs in an isolated task with `android:excludeFromRecents="true"` so Likkho never
 *   appears in Android Recent Apps after capturing a To-Do.
 * - Uses 0% zero-dim (`Color.Transparent`) so the user's OS Home Screen / active app
 *   remains completely bright and undimmed behind the floating TodoModal card.
 */
class TodoOverlayActivity : FragmentActivity() {

    private lateinit var repository: NativeVaultRepository

    private var appThemeMode by mutableStateOf(AppThemeMode.LIGHT)
    private var appDateTimeFont by mutableStateOf(AppDateTimeFont.SPACE_MONO)
    private var currentHourOfDay by mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private var isSaving by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.AppTheme_TranslucentOverlay)
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        repository = NativeVaultRepository(applicationContext)
        appThemeMode = repository.getThemeMode()
        appDateTimeFont = repository.getDateTimeFont()
        currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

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
                    TodoModal(
                        initialTodo = null,
                        scrimColor = Color.Transparent,
                        onDismiss = {
                            if (!isSaving) {
                                closeOverlayWithoutRecents()
                            }
                        },
                        onSave = { todo ->
                            if (!isSaving) {
                                saveTodoAndClose(todo)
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

    private fun saveTodoAndClose(todo: TodoItem) {
        isSaving = true
        lifecycleScope.launch {
            val nextTodos = withContext(Dispatchers.IO) {
                val updated = repository.upsertTodo(VaultMode.PRIMARY, todo)
                TodoNotificationScheduler.resyncAll(this@TodoOverlayActivity, updated)
                updated
            }
            NativeMainActivity.currentInstance?.notifyExternalTodosUpdated(
                VaultMode.PRIMARY,
                nextTodos
            )
            val toastLabel = if (todo.isPinnedToNotification || todo.dueAtMs != null) {
                "To-Do saved & scheduled"
            } else {
                "To-Do saved"
            }
            Toast.makeText(
                this@TodoOverlayActivity,
                toastLabel,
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
