package com.likkho.diary.nativeapp.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import com.likkho.diary.nativeapp.ui.theme.JetBrainsMonoFontFamily
import com.likkho.diary.nativeapp.ui.theme.NovaSquareFontFamily
import com.likkho.diary.nativeapp.ui.theme.SpaceMonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class ArcadeGameMode(val label: String) {
    SPRINT("Word Sprint"),
    SCRAMBLE("Scramble"),
    ZEN("Zen Flow")
}

private enum class ArcadeDifficulty(val wireValue: String, val label: String) {
    EASY("easy", "Relaxed"),
    STANDARD("standard", "Standard"),
    HARD("hard", "Challenge");

    companion object {
        fun fromWire(raw: String?): ArcadeDifficulty =
            entries.firstOrNull { it.wireValue == raw } ?: STANDARD
    }
}

private enum class ArcadeTheme(
    val wireValue: String,
    val label: String,
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val keyBg: Color,
    val keyPressedBg: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val correct: Color,
    val error: Color
) {
    PAPER(
        wireValue = "paper",
        label = "Paper Light",
        isDark = false,
        bg = Color(0xFFF6F7F9),
        surface = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        keyBg = Color(0xFFE9EDF3),
        keyPressedBg = Color(0xFFD2DCEB),
        border = Color(0xFFD0D7E2),
        text = Color(0xFF151922),
        muted = Color(0xFF5F6B7C),
        accent = Color(0xFF2B5CD9),
        correct = Color(0xFF15803D),
        error = Color(0xFFDC2626)
    ),
    SLATE(
        wireValue = "slate",
        label = "Midnight Slate",
        isDark = true,
        bg = Color(0xFF0F131A),
        surface = Color(0xFF171D27),
        card = Color(0xFF1C2430),
        keyBg = Color(0xFF242E3D),
        keyPressedBg = Color(0xFF33435B),
        border = Color(0xFF2D384B),
        text = Color(0xFFF1F5F9),
        muted = Color(0xFF94A3B8),
        accent = Color(0xFF60A5FA),
        correct = Color(0xFF34D399),
        error = Color(0xFFF87171)
    ),
    TERMINAL(
        wireValue = "terminal",
        label = "Retro Terminal",
        isDark = true,
        bg = Color(0xFF080E0B),
        surface = Color(0xFF0D1712),
        card = Color(0xFF101F18),
        keyBg = Color(0xFF15291F),
        keyPressedBg = Color(0xFF1F4231),
        border = Color(0xFF214A35),
        text = Color(0xFFD9F9E6),
        muted = Color(0xFF72B592),
        accent = Color(0xFF22C55E),
        correct = Color(0xFF4ADE80),
        error = Color(0xFFFB7185)
    );

    companion object {
        fun fromWire(raw: String?): ArcadeTheme =
            entries.firstOrNull { it.wireValue == raw } ?: PAPER
    }
}

private data class ScramblePuzzle(
    val word: String,
    val category: String,
    val clue: String
)

private data class ScrambleTile(
    val uid: Int,
    val letter: Char
)

/**
 * Fully functional standalone Typing & Word Arcade screen ("LexiType").
 * Serves as the stealth cover whenever both Vault passcodes are configured;
 * holding the Settings gear icon continuously for 5 seconds reveals the PIN unlock screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StealthWordGameScreen(
    onRevealPasscode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.getSharedPreferences(GAME_PREFS_NAME, Context.MODE_PRIVATE)
    }

    var gameMode by remember { mutableStateOf(ArcadeGameMode.SPRINT) }
    var difficulty by remember {
        mutableStateOf(ArcadeDifficulty.fromWire(prefs.getString(KEY_DIFFICULTY, ArcadeDifficulty.STANDARD.wireValue)))
    }
    var theme by remember {
        mutableStateOf(ArcadeTheme.fromWire(prefs.getString(KEY_THEME, ArcadeTheme.PAPER.wireValue)))
    }
    var sprintDurationSec by remember {
        mutableIntStateOf(prefs.getInt(KEY_SPRINT_SECONDS, 60).takeIf { it in listOf(30, 60, 90) } ?: 60)
    }
    var hapticsEnabled by remember {
        mutableStateOf(prefs.getBoolean(KEY_HAPTICS, true))
    }

    // Persisted personal bests
    var bestWpm by remember { mutableIntStateOf(prefs.getInt(KEY_BEST_WPM, 0)) }
    var bestSprintScore by remember { mutableIntStateOf(prefs.getInt(KEY_BEST_SPRINT_SCORE, 0)) }
    var bestScrambleStreak by remember { mutableIntStateOf(prefs.getInt(KEY_BEST_SCRAMBLE_STREAK, 0)) }
    var totalWordsSolved by remember { mutableIntStateOf(prefs.getInt(KEY_TOTAL_WORDS, 0)) }

    // Sprint & Zen shared typing state
    var wordQueue by remember(difficulty) {
        mutableStateOf(generateWordQueue(difficulty, count = 8))
    }
    var typedInput by remember { mutableStateOf("") }
    var typingRunning by remember { mutableStateOf(false) }
    var typingFinished by remember { mutableStateOf(false) }
    var remainingSec by remember(sprintDurationSec) { mutableIntStateOf(sprintDurationSec) }
    var sessionStartRealtimeMs by remember { mutableLongStateOf(0L) }
    var liveWpm by remember { mutableIntStateOf(0) }
    var sprintScore by remember { mutableIntStateOf(0) }
    var wordsCompletedCount by remember { mutableIntStateOf(0) }
    var currentStreak by remember { mutableIntStateOf(0) }
    var sessionBestStreak by remember { mutableIntStateOf(0) }
    var correctKeystrokes by remember { mutableIntStateOf(0) }
    var totalKeystrokes by remember { mutableIntStateOf(0) }
    var wrongFlashActive by remember { mutableStateOf(false) }
    var newBestAchieved by remember { mutableStateOf(false) }

    // Scramble puzzle state
    var scrambleIndex by remember { mutableIntStateOf(Random.nextInt(SCRAMBLE_PUZZLES.size)) }
    var scrambleLevel by remember { mutableIntStateOf(1) }
    var scrambleScore by remember { mutableIntStateOf(0) }
    var scrambleStreak by remember { mutableIntStateOf(0) }
    var scrambleTiles by remember(scrambleIndex) {
        mutableStateOf(buildScrambledTiles(SCRAMBLE_PUZZLES[scrambleIndex].word))
    }
    var selectedTileIds by remember(scrambleIndex) { mutableStateOf<List<Int>>(emptyList()) }
    var scrambleStatusBanner by remember { mutableStateOf<String?>(null) }
    var scrambleIsSuccess by remember { mutableStateOf(false) }
    var scrambleIsError by remember { mutableStateOf(false) }

    // UI & Keyboard press animation state
    var pressedKeyLabel by remember { mutableStateOf<String?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val latestOnRevealPasscode by rememberUpdatedState(onRevealPasscode)

    // Sync system status/nav bar icon brightness with game theme cleanly
    SideEffect {
        val act = context.findArcadeActivity()
        val win = act?.window
        if (win != null) {
            val ctrl = WindowCompat.getInsetsController(win, view)
            ctrl.isAppearanceLightStatusBars = !theme.isDark
            ctrl.isAppearanceLightNavigationBars = !theme.isDark
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(wrongFlashActive) {
        if (wrongFlashActive) {
            delay(220L)
            wrongFlashActive = false
        }
    }

    LaunchedEffect(pressedKeyLabel) {
        if (pressedKeyLabel != null) {
            delay(90L)
            pressedKeyLabel = null
        }
    }

    // Active timer & live WPM ticker for Sprint / Zen
    LaunchedEffect(gameMode, typingRunning, typingFinished, sprintDurationSec) {
        if (!typingRunning || typingFinished) return@LaunchedEffect
        while (typingRunning && !typingFinished) {
            val nowMs = SystemClock.elapsedRealtime()
            val elapsedMs = (nowMs - sessionStartRealtimeMs).coerceAtLeast(1L)
            val elapsedMin = elapsedMs / 60_000.0
            if (elapsedMs >= 500L) {
                liveWpm = ((correctKeystrokes / 5.0) / elapsedMin).roundToInt().coerceIn(0, 260)
            }
            if (gameMode == ArcadeGameMode.SPRINT) {
                val elapsedSec = (elapsedMs / 1000L).toInt()
                val nextRem = (sprintDurationSec - elapsedSec).coerceAtLeast(0)
                remainingSec = nextRem
                if (nextRem <= 0) {
                    typingRunning = false
                    typingFinished = true
                    var hitBest = false
                    if (liveWpm > bestWpm) {
                        bestWpm = liveWpm
                        prefs.edit().putInt(KEY_BEST_WPM, bestWpm).apply()
                        hitBest = true
                    }
                    if (sprintScore > bestSprintScore) {
                        bestSprintScore = sprintScore
                        prefs.edit().putInt(KEY_BEST_SPRINT_SCORE, bestSprintScore).apply()
                        hitBest = true
                    }
                    newBestAchieved = hitBest
                    break
                }
            }
            delay(200L)
        }
    }

    fun triggerKeyHaptic(strong: Boolean = false) {
        if (!hapticsEnabled) return
        haptic.performHapticFeedback(
            if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
        )
    }

    fun resetTypingSession(startImmediately: Boolean = false) {
        wordQueue = generateWordQueue(difficulty, count = 8)
        typedInput = ""
        typingFinished = false
        remainingSec = sprintDurationSec
        liveWpm = 0
        sprintScore = 0
        wordsCompletedCount = 0
        currentStreak = 0
        sessionBestStreak = 0
        correctKeystrokes = 0
        totalKeystrokes = 0
        wrongFlashActive = false
        newBestAchieved = false
        if (startImmediately) {
            sessionStartRealtimeMs = SystemClock.elapsedRealtime()
            typingRunning = true
        } else {
            sessionStartRealtimeMs = 0L
            typingRunning = false
        }
    }

    fun advanceTypingWord() {
        val currentTarget = wordQueue.firstOrNull().orEmpty()
        wordsCompletedCount += 1
        currentStreak += 1
        if (currentStreak > sessionBestStreak) {
            sessionBestStreak = currentStreak
        }
        val multiplier = 1 + (currentStreak / 5).coerceAtMost(4)
        sprintScore += (currentTarget.length * 4 + 10) * multiplier
        totalWordsSolved += 1
        prefs.edit().putInt(KEY_TOTAL_WORDS, totalWordsSolved).apply()
        if (gameMode == ArcadeGameMode.ZEN && liveWpm > bestWpm && wordsCompletedCount >= 3) {
            bestWpm = liveWpm
            prefs.edit().putInt(KEY_BEST_WPM, bestWpm).apply()
        }

        val tail = wordQueue.drop(1).toMutableList()
        while (tail.size < 8) {
            tail.add(pickRandomWord(difficulty, exclude = tail.lastOrNull()))
        }
        wordQueue = tail
        typedInput = ""
    }

    fun skipCurrentTypingWord() {
        if (typingFinished) return
        triggerKeyHaptic()
        currentStreak = 0
        val tail = wordQueue.drop(1).toMutableList()
        while (tail.size < 8) {
            tail.add(pickRandomWord(difficulty, exclude = tail.lastOrNull()))
        }
        wordQueue = tail
        typedInput = ""
    }

    fun loadNextScramble(advanceLevel: Boolean) {
        val nextIdx = pickNextScrambleIndex(scrambleIndex)
        scrambleIndex = nextIdx
        scrambleStatusBanner = null
        scrambleIsSuccess = false
        scrambleIsError = false
        if (advanceLevel) {
            scrambleLevel += 1
        }
    }

    fun evaluateScrambleGuess(nextSelectedIds: List<Int>) {
        val puzzle = SCRAMBLE_PUZZLES[scrambleIndex]
        if (nextSelectedIds.size < puzzle.word.length) {
            scrambleIsError = false
            scrambleStatusBanner = null
            return
        }
        val guess = nextSelectedIds.mapNotNull { uid ->
            scrambleTiles.firstOrNull { it.uid == uid }?.letter
        }.joinToString("")
        if (guess.equals(puzzle.word, ignoreCase = true)) {
            triggerKeyHaptic(strong = true)
            scrambleIsSuccess = true
            scrambleIsError = false
            scrambleStreak += 1
            val pts = puzzle.word.length * 5 + (scrambleStreak * 5).coerceAtMost(30)
            scrambleScore += pts
            scrambleStatusBanner = "Nice! +$pts pts"
            totalWordsSolved += 1
            prefs.edit().putInt(KEY_TOTAL_WORDS, totalWordsSolved).apply()
            if (scrambleStreak > bestScrambleStreak) {
                bestScrambleStreak = scrambleStreak
                prefs.edit().putInt(KEY_BEST_SCRAMBLE_STREAK, bestScrambleStreak).apply()
            }
            scope.launch {
                delay(650L)
                loadNextScramble(advanceLevel = true)
            }
        } else {
            triggerKeyHaptic(strong = true)
            scrambleIsError = true
            scrambleStreak = 0
            scrambleStatusBanner = "Not quite — tap tiles or backspace to adjust"
        }
    }

    fun handleLetterPress(rawLetter: Char) {
        val letter = rawLetter.lowercaseChar()
        if (letter !in 'a'..'z') return
        pressedKeyLabel = letter.uppercaseChar().toString()

        if (gameMode == ArcadeGameMode.SCRAMBLE) {
            if (scrambleIsSuccess) return
            val puzzle = SCRAMBLE_PUZZLES[scrambleIndex]
            if (selectedTileIds.size >= puzzle.word.length) return
            val availableTile = scrambleTiles.firstOrNull { tile ->
                tile.letter.equals(letter, ignoreCase = true) && tile.uid !in selectedTileIds
            }
            if (availableTile != null) {
                triggerKeyHaptic()
                val nextIds = selectedTileIds + availableTile.uid
                selectedTileIds = nextIds
                evaluateScrambleGuess(nextIds)
            } else {
                triggerKeyHaptic(strong = true)
            }
            return
        }

        if (typingFinished) return
        if (!typingRunning) {
            sessionStartRealtimeMs = SystemClock.elapsedRealtime()
            typingRunning = true
        }
        val target = wordQueue.firstOrNull() ?: return
        if (typedInput.length >= target.length) {
            wrongFlashActive = true
            triggerKeyHaptic(strong = true)
            return
        }

        val expectedChar = target[typedInput.length].lowercaseChar()
        totalKeystrokes += 1
        val nextTyped = typedInput + letter
        if (letter == expectedChar) {
            correctKeystrokes += 1
            triggerKeyHaptic()
        } else {
            wrongFlashActive = true
            currentStreak = 0
            triggerKeyHaptic(strong = true)
        }
        typedInput = nextTyped

        if (nextTyped.equals(target, ignoreCase = true)) {
            triggerKeyHaptic()
            advanceTypingWord()
        }
    }

    fun handleBackspacePress() {
        pressedKeyLabel = "BACK"
        triggerKeyHaptic()
        if (gameMode == ArcadeGameMode.SCRAMBLE) {
            if (scrambleIsSuccess || selectedTileIds.isEmpty()) return
            selectedTileIds = selectedTileIds.dropLast(1)
            scrambleIsError = false
            scrambleStatusBanner = null
            return
        }
        if (typingFinished || typedInput.isEmpty()) return
        typedInput = typedInput.dropLast(1)
    }

    fun handleSpaceOrNextPress() {
        pressedKeyLabel = "SPACE"
        if (gameMode == ArcadeGameMode.SCRAMBLE) {
            if (scrambleIsSuccess) return
            triggerKeyHaptic()
            // Shuffle remaining tiles in Scramble mode
            val used = selectedTileIds.toSet()
            val selectedTiles = scrambleTiles.filter { it.uid in used }
            val unusedShuffled = scrambleTiles.filter { it.uid !in used }.shuffled()
            scrambleTiles = selectedTiles + unusedShuffled
            return
        }
        if (typingFinished) {
            triggerKeyHaptic()
            resetTypingSession(startImmediately = false)
            return
        }
        val target = wordQueue.firstOrNull().orEmpty()
        if (typedInput.equals(target, ignoreCase = true)) {
            triggerKeyHaptic()
            advanceTypingWord()
        } else {
            skipCurrentTypingWord()
        }
    }

    fun revealScrambleHint() {
        if (scrambleIsSuccess) return
        val puzzle = SCRAMBLE_PUZZLES[scrambleIndex]
        // Keep only the longest valid matching prefix, then place the next right letter
        var validPrefixLen = 0
        for (i in selectedTileIds.indices) {
            val ch = scrambleTiles.firstOrNull { it.uid == selectedTileIds[i] }?.letter
            if (ch != null && ch.equals(puzzle.word[i], ignoreCase = true)) {
                validPrefixLen++
            } else {
                break
            }
        }
        val prefixIds = selectedTileIds.take(validPrefixLen)
        if (validPrefixLen >= puzzle.word.length) return
        val neededChar = puzzle.word[validPrefixLen]
        val matchingTile = scrambleTiles.firstOrNull { tile ->
            tile.letter.equals(neededChar, ignoreCase = true) && tile.uid !in prefixIds
        } ?: return
        triggerKeyHaptic()
        val nextIds = prefixIds + matchingTile.uid
        selectedTileIds = nextIds
        scrambleIsError = false
        scrambleStatusBanner = "Hint applied"
        evaluateScrambleGuess(nextIds)
    }

    val currentTargetWord = wordQueue.firstOrNull().orEmpty()
    val upcomingWords = wordQueue.drop(1).take(3)
    val accuracyPct = if (totalKeystrokes > 0) {
        ((correctKeystrokes.toFloat() / totalKeystrokes.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else {
        100
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.bg)
            .focusRequester(focusRequester)
            .focusTarget()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Backspace -> {
                        handleBackspacePress()
                        true
                    }
                    Key.Spacebar, Key.Enter -> {
                        handleSpaceOrNextPress()
                        true
                    }
                    else -> {
                        val cp = keyEvent.utf16CodePoint
                        val ch = if (cp > 0) cp.toChar() else '\u0000'
                        if (ch in 'a'..'z' || ch in 'A'..'Z') {
                            handleLetterPress(ch)
                            true
                        } else {
                            false
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ==================== Top Bar ====================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.accent)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Keyboard,
                            contentDescription = "LexiType",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "LexiType",
                            fontFamily = NovaSquareFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = theme.text,
                            lineHeight = 22.sp
                        )
                        Text(
                            text = "Word & Typing Arcade",
                            fontFamily = SpaceMonoFontFamily,
                            fontSize = 10.sp,
                            color = theme.muted
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EmojiEvents,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (gameMode == ArcadeGameMode.SCRAMBLE) {
                                "STREAK $bestScrambleStreak"
                            } else {
                                "BEST $bestWpm WPM"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = theme.text
                        )
                    }

                    // Game Settings button (tap = Game Settings; continuous 5s press = PIN unlock screen)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .semantics { contentDescription = "Game Settings" }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downPos = down.position
                                    var holdTriggered = false
                                    var cancelledByMove = false
                                    val generousSlop = viewConfiguration.touchSlop * 2.5f

                                    val holdJob = scope.launch {
                                        delay(5_000L)
                                        if (!cancelledByMove) {
                                            holdTriggered = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            latestOnRevealPasscode()
                                        }
                                    }

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        val change = event.changes.firstOrNull() ?: break
                                        if (!change.pressed) {
                                            holdJob.cancel()
                                            if (!holdTriggered && !cancelledByMove) {
                                                showSettingsDialog = true
                                            }
                                            break
                                        }
                                        val dist = hypot(
                                            (change.position.x - downPos.x).toDouble(),
                                            (change.position.y - downPos.y).toDouble()
                                        ).toFloat()
                                        if (dist > generousSlop) {
                                            cancelledByMove = true
                                            holdJob.cancel()
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Game Settings",
                            tint = theme.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ==================== Mode Switcher ====================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.surface)
                    .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ArcadeGameMode.entries.forEach { mode ->
                    val selected = gameMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) theme.accent else Color.Transparent)
                            .clickable {
                                if (gameMode != mode) {
                                    triggerKeyHaptic()
                                    gameMode = mode
                                    if (mode != ArcadeGameMode.SCRAMBLE) {
                                        resetTypingSession(startImmediately = false)
                                    }
                                }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (selected) Color.White else theme.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ==================== Live Metrics Strip ====================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (gameMode) {
                    ArcadeGameMode.SPRINT -> {
                        ArcadeStatCell(
                            label = "TIME",
                            value = "${remainingSec}s",
                            highlight = remainingSec <= 10 && typingRunning,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeStatCell(
                            label = "WPM",
                            value = "$liveWpm",
                            highlight = false,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeStatCell(
                            label = "SCORE",
                            value = "$sprintScore",
                            highlight = currentStreak >= 5,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ArcadeGameMode.SCRAMBLE -> {
                        ArcadeStatCell(
                            label = "LEVEL",
                            value = "$scrambleLevel",
                            highlight = false,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeStatCell(
                            label = "STREAK",
                            value = "×$scrambleStreak",
                            highlight = scrambleStreak >= 3,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeStatCell(
                            label = "SCORE",
                            value = "$scrambleScore",
                            highlight = false,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ArcadeGameMode.ZEN -> {
                        ArcadeStatCell(
                            label = "WORDS",
                            value = "$wordsCompletedCount",
                            highlight = false,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeStatCell(
                            label = "WPM",
                            value = "$liveWpm",
                            highlight = false,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeStatCell(
                            label = "ACCURACY",
                            value = "$accuracyPct%",
                            highlight = false,
                            theme = theme,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ==================== Center Gameplay Stage ====================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(theme.card)
                    .border(
                        width = if (wrongFlashActive || scrambleIsError) 1.5.dp else 1.dp,
                        color = when {
                            wrongFlashActive || scrambleIsError -> theme.error
                            scrambleIsSuccess -> theme.correct
                            else -> theme.border
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    gameMode == ArcadeGameMode.SPRINT && typingFinished -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (newBestAchieved) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.correct.copy(alpha = 0.14f))
                                        .border(1.dp, theme.correct, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "NEW PERSONAL BEST",
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = theme.correct
                                    )
                                }
                            }
                            Text(
                                text = "Sprint Complete",
                                fontFamily = NovaSquareFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = theme.text
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArcadeStatCell(
                                    label = "NET WPM",
                                    value = "$liveWpm",
                                    highlight = true,
                                    theme = theme,
                                    modifier = Modifier.weight(1f)
                                )
                                ArcadeStatCell(
                                    label = "ACCURACY",
                                    value = "$accuracyPct%",
                                    highlight = false,
                                    theme = theme,
                                    modifier = Modifier.weight(1f)
                                )
                                ArcadeStatCell(
                                    label = "WORDS",
                                    value = "$wordsCompletedCount",
                                    highlight = false,
                                    theme = theme,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = "Score $sprintScore · Max Streak ×$sessionBestStreak",
                                fontFamily = SpaceMonoFontFamily,
                                fontSize = 12.sp,
                                color = theme.muted
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.accent)
                                    .clickable {
                                        triggerKeyHaptic()
                                        resetTypingSession(startImmediately = false)
                                    }
                                    .padding(horizontal = 22.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "Play Again",
                                    fontFamily = NovaSquareFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    gameMode == ArcadeGameMode.SCRAMBLE -> {
                        val puzzle = SCRAMBLE_PUZZLES[scrambleIndex]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.accent.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "${puzzle.category.uppercase()} · ${puzzle.word.length} LETTERS",
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = theme.accent
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallArcadeActionChip(
                                        icon = Icons.Outlined.Lightbulb,
                                        label = "Hint",
                                        theme = theme,
                                        onClick = { revealScrambleHint() }
                                    )
                                    SmallArcadeActionChip(
                                        icon = Icons.Outlined.Refresh,
                                        label = "Skip",
                                        theme = theme,
                                        onClick = {
                                            triggerKeyHaptic()
                                            scrambleStreak = 0
                                            loadNextScramble(advanceLevel = false)
                                        }
                                    )
                                }
                            }

                            Text(
                                text = "Clue: ${puzzle.clue}",
                                fontFamily = SpaceMonoFontFamily,
                                fontSize = 12.sp,
                                color = theme.muted,
                                textAlign = TextAlign.Center
                            )

                            // Answer Slots
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (i in puzzle.word.indices) {
                                    val tileId = selectedTileIds.getOrNull(i)
                                    val tile = tileId?.let { id -> scrambleTiles.firstOrNull { it.uid == id } }
                                    val slotBorder = when {
                                        scrambleIsSuccess -> theme.correct
                                        scrambleIsError -> theme.error
                                        tile != null -> theme.accent
                                        else -> theme.border
                                    }
                                    val slotBg = when {
                                        scrambleIsSuccess -> theme.correct.copy(alpha = 0.15f)
                                        scrambleIsError -> theme.error.copy(alpha = 0.14f)
                                        tile != null -> theme.accent.copy(alpha = 0.10f)
                                        else -> theme.surface
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(
                                                width = if (puzzle.word.length >= 7) 36.dp else 42.dp,
                                                height = 46.dp
                                            )
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(slotBg)
                                            .border(1.5.dp, slotBorder, RoundedCornerShape(8.dp))
                                            .clickable(enabled = tile != null && !scrambleIsSuccess) {
                                                triggerKeyHaptic()
                                                selectedTileIds = selectedTileIds.filterNot { it == tileId }
                                                scrambleIsError = false
                                                scrambleStatusBanner = null
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tile?.letter?.uppercaseChar()?.toString() ?: "",
                                            fontFamily = NovaSquareFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                            color = when {
                                                scrambleIsSuccess -> theme.correct
                                                scrambleIsError -> theme.error
                                                else -> theme.text
                                            }
                                        )
                                    }
                                }
                            }

                            // Scrambled Letter Tiles
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                scrambleTiles.forEach { tile ->
                                    val isUsed = tile.uid in selectedTileIds
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isUsed) theme.bg else theme.keyBg)
                                            .border(
                                                1.dp,
                                                if (isUsed) theme.border.copy(alpha = 0.45f) else theme.border,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable(enabled = !isUsed && !scrambleIsSuccess) {
                                                triggerKeyHaptic()
                                                val nextIds = selectedTileIds + tile.uid
                                                selectedTileIds = nextIds
                                                evaluateScrambleGuess(nextIds)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isUsed) "" else tile.letter.uppercaseChar().toString(),
                                            fontFamily = NovaSquareFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            color = theme.text
                                        )
                                    }
                                }
                            }

                            val banner = scrambleStatusBanner
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!banner.isNullOrBlank()) {
                                    Text(
                                        text = banner,
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = when {
                                            scrambleIsSuccess -> theme.correct
                                            scrambleIsError -> theme.error
                                            else -> theme.accent
                                        }
                                    )
                                } else {
                                    Text(
                                        text = "Tap tiles or use keyboard below",
                                        fontFamily = SpaceMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = theme.muted
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // SPRINT (active/ready) or ZEN FLOW
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Bolt,
                                        contentDescription = null,
                                        tint = if (currentStreak >= 5) theme.correct else theme.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (currentStreak > 0) {
                                            "STREAK ×$currentStreak · ACC $accuracyPct%"
                                        } else {
                                            "${difficulty.label.uppercase()} · ACC $accuracyPct%"
                                        },
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = theme.muted
                                    )
                                }
                                SmallArcadeActionChip(
                                    icon = Icons.Outlined.Refresh,
                                    label = "Reset",
                                    theme = theme,
                                    onClick = {
                                        triggerKeyHaptic()
                                        resetTypingSession(startImmediately = false)
                                    }
                                )
                            }

                            // Target Word Character-by-Character Box
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                currentTargetWord.forEachIndexed { idx, targetChar ->
                                    val typedChar = typedInput.getOrNull(idx)
                                    val isCurrentCursor = idx == typedInput.length
                                    val isCorrectChar = typedChar != null && typedChar.equals(targetChar, ignoreCase = true)
                                    val isWrongChar = typedChar != null && !isCorrectChar

                                    val boxBg by animateColorAsState(
                                        targetValue = when {
                                            isCorrectChar -> theme.correct.copy(alpha = 0.14f)
                                            isWrongChar -> theme.error.copy(alpha = 0.18f)
                                            isCurrentCursor -> theme.accent.copy(alpha = 0.12f)
                                            else -> theme.surface
                                        },
                                        label = "charBg"
                                    )
                                    val boxBorder = when {
                                        isCorrectChar -> theme.correct
                                        isWrongChar -> theme.error
                                        isCurrentCursor -> theme.accent
                                        else -> theme.border
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(
                                                width = if (currentTargetWord.length >= 9) 28.dp else 34.dp,
                                                height = 44.dp
                                            )
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(boxBg)
                                            .border(
                                                width = if (isCurrentCursor || isWrongChar) 1.5.dp else 1.dp,
                                                color = boxBorder,
                                                shape = RoundedCornerShape(6.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isWrongChar) {
                                                typedChar.toString()
                                            } else {
                                                targetChar.toString()
                                            },
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (currentTargetWord.length >= 9) 18.sp else 21.sp,
                                            color = when {
                                                isCorrectChar -> theme.correct
                                                isWrongChar -> theme.error
                                                isCurrentCursor -> theme.text
                                                else -> theme.muted
                                            }
                                        )
                                    }
                                }
                            }

                            // Typed status hint
                            val hasTypo = typedInput.indices.any { idx ->
                                idx < currentTargetWord.length &&
                                    !typedInput[idx].equals(currentTargetWord[idx], ignoreCase = true)
                            }
                            Text(
                                text = when {
                                    hasTypo -> "Tap ⌫ to fix typo"
                                    !typingRunning -> "Type the first letter to begin"
                                    else -> "Keep typing · ${upcomingWords.size} queued"
                                },
                                fontFamily = SpaceMonoFontFamily,
                                fontSize = 11.sp,
                                color = if (hasTypo) theme.error else theme.muted
                            )

                            // Upcoming Words Preview Strip
                            if (upcomingWords.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "NEXT:",
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = theme.muted
                                    )
                                    upcomingWords.forEach { nextWord ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(theme.surface)
                                                .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = nextWord,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                color = theme.muted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ==================== Tactile On-Screen QWERTY Keyboard ====================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val row1 = listOf('Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P')
                val row2 = listOf('A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L')
                val row3 = listOf('Z', 'X', 'C', 'V', 'B', 'N', 'M')

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row1.forEach { ch ->
                        ArcadeKeyButton(
                            label = ch.toString(),
                            isPressed = pressedKeyLabel == ch.toString(),
                            theme = theme,
                            onClick = { handleLetterPress(ch) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row2.forEach { ch ->
                        ArcadeKeyButton(
                            label = ch.toString(),
                            isPressed = pressedKeyLabel == ch.toString(),
                            theme = theme,
                            onClick = { handleLetterPress(ch) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Left action key: Shuffle in Scramble / Skip in Typing
                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(7.dp))
                            .clickable {
                                if (gameMode == ArcadeGameMode.SCRAMBLE) {
                                    handleSpaceOrNextPress()
                                } else {
                                    skipCurrentTypingWord()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (gameMode == ArcadeGameMode.SCRAMBLE) {
                                Icons.Outlined.Shuffle
                            } else {
                                Icons.Outlined.Refresh
                            },
                            contentDescription = if (gameMode == ArcadeGameMode.SCRAMBLE) "Shuffle" else "Skip word",
                            tint = theme.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    row3.forEach { ch ->
                        ArcadeKeyButton(
                            label = ch.toString(),
                            isPressed = pressedKeyLabel == ch.toString(),
                            theme = theme,
                            onClick = { handleLetterPress(ch) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Backspace
                    Box(
                        modifier = Modifier
                            .weight(1.35f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (pressedKeyLabel == "BACK") theme.keyPressedBg else theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(7.dp))
                            .clickable { handleBackspacePress() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                            contentDescription = "Backspace",
                            tint = theme.text,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Space / Next / Clear Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(7.dp))
                            .clickable {
                                triggerKeyHaptic()
                                if (gameMode == ArcadeGameMode.SCRAMBLE) {
                                    selectedTileIds = emptyList()
                                    scrambleIsError = false
                                    scrambleStatusBanner = null
                                } else {
                                    typedInput = ""
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "CLEAR",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = theme.muted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(2.6f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (pressedKeyLabel == "SPACE") theme.keyPressedBg else theme.keyBg)
                            .border(1.dp, theme.border, RoundedCornerShape(7.dp))
                            .clickable { handleSpaceOrNextPress() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                gameMode == ArcadeGameMode.SCRAMBLE -> "SHUFFLE TILES"
                                typingFinished -> "PLAY AGAIN"
                                else -> "NEXT WORD"
                            },
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = theme.text
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(theme.surface)
                            .border(1.dp, theme.border, RoundedCornerShape(7.dp))
                            .clickable {
                                triggerKeyHaptic()
                                if (gameMode == ArcadeGameMode.SCRAMBLE) {
                                    revealScrambleHint()
                                } else {
                                    resetTypingSession(startImmediately = false)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (gameMode == ArcadeGameMode.SCRAMBLE) "HINT" else "RESTART",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = theme.accent
                        )
                    }
                }
            }
        }

        // ==================== Game Settings Dialog (opened on normal tap) ====================
        if (showSettingsDialog) {
            Dialog(
                onDismissRequest = { showSettingsDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .widthIn(max = 400.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(theme.surface)
                        .border(1.5.dp, theme.border, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                    tint = theme.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "LexiType Settings",
                                    fontFamily = NovaSquareFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = theme.text
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(theme.bg)
                                    .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                                    .clickable { showSettingsDialog = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Close",
                                    tint = theme.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = theme.border)

                        // Theme selector
                        Text(
                            text = "APPEARANCE",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = theme.muted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArcadeTheme.entries.forEach { option ->
                                val selected = theme == option
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) theme.accent else theme.bg)
                                        .border(
                                            1.dp,
                                            if (selected) theme.accent else theme.border,
                                            RoundedCornerShape(7.dp)
                                        )
                                        .clickable {
                                            theme = option
                                            prefs.edit().putString(KEY_THEME, option.wireValue).apply()
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = option.label,
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = if (selected) Color.White else theme.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Difficulty selector
                        Text(
                            text = "WORD DIFFICULTY",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = theme.muted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArcadeDifficulty.entries.forEach { diff ->
                                val selected = difficulty == diff
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) theme.accent else theme.bg)
                                        .border(
                                            1.dp,
                                            if (selected) theme.accent else theme.border,
                                            RoundedCornerShape(7.dp)
                                        )
                                        .clickable {
                                            difficulty = diff
                                            prefs.edit().putString(KEY_DIFFICULTY, diff.wireValue).apply()
                                            resetTypingSession(startImmediately = false)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = diff.label,
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) Color.White else theme.text
                                    )
                                }
                            }
                        }

                        // Sprint Duration selector
                        Text(
                            text = "SPRINT TIMER",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = theme.muted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(30, 60, 90).forEach { secs ->
                                val selected = sprintDurationSec == secs
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) theme.accent else theme.bg)
                                        .border(
                                            1.dp,
                                            if (selected) theme.accent else theme.border,
                                            RoundedCornerShape(7.dp)
                                        )
                                        .clickable {
                                            sprintDurationSec = secs
                                            prefs.edit().putInt(KEY_SPRINT_SECONDS, secs).apply()
                                            resetTypingSession(startImmediately = false)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${secs}s",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (selected) Color.White else theme.text
                                    )
                                }
                            }
                        }

                        // Haptic Feedback Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.bg)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Keypress Haptics",
                                    fontFamily = NovaSquareFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = theme.text
                                )
                                Text(
                                    text = "Tactile vibration on key tap",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = theme.muted
                                )
                            }
                            Switch(
                                checked = hapticsEnabled,
                                onCheckedChange = { next ->
                                    hapticsEnabled = next
                                    prefs.edit().putBoolean(KEY_HAPTICS, next).apply()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = theme.accent
                                )
                            )
                        }

                        // Stats & Reset
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.bg)
                                .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ALL-TIME STATS",
                                fontFamily = SpaceMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = theme.muted
                            )
                            Text(
                                text = "Best WPM: $bestWpm · Best Score: $bestSprintScore · Words Solved: $totalWordsSolved",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = theme.text
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(theme.error.copy(alpha = 0.12f))
                                    .border(1.dp, theme.error, RoundedCornerShape(6.dp))
                                    .clickable {
                                        bestWpm = 0
                                        bestSprintScore = 0
                                        bestScrambleStreak = 0
                                        totalWordsSolved = 0
                                        prefs.edit()
                                            .putInt(KEY_BEST_WPM, 0)
                                            .putInt(KEY_BEST_SPRINT_SCORE, 0)
                                            .putInt(KEY_BEST_SCRAMBLE_STREAK, 0)
                                            .putInt(KEY_TOTAL_WORDS, 0)
                                            .apply()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Reset Records",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = theme.error
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(theme.accent)
                                .clickable { showSettingsDialog = false }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Done",
                                fontFamily = NovaSquareFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArcadeStatCell(
    label: String,
    value: String,
    highlight: Boolean,
    theme: ArcadeTheme,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(theme.surface)
            .border(
                1.dp,
                if (highlight) theme.accent else theme.border,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = SpaceMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = theme.muted
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = if (highlight) theme.accent else theme.text,
            maxLines = 1
        )
    }
}

@Composable
private fun SmallArcadeActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    theme: ArcadeTheme,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = theme.accent,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            fontFamily = SpaceMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = theme.text
        )
    }
}

@Composable
private fun ArcadeKeyButton(
    label: String,
    isPressed: Boolean,
    theme: ArcadeTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (isPressed) theme.keyPressedBg else theme.keyBg)
            .border(
                1.dp,
                if (isPressed) theme.accent else theme.border,
                RoundedCornerShape(7.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = NovaSquareFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = theme.text
        )
    }
}

private fun Context.findArcadeActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun buildScrambledTiles(word: String): List<ScrambleTile> {
    val chars = word.uppercase().toList()
    if (chars.size <= 1) return chars.mapIndexed { idx, c -> ScrambleTile(idx, c) }
    var shuffled = chars.shuffled()
    var attempts = 0
    while (shuffled.joinToString("") == word.uppercase() && attempts < 8) {
        shuffled = chars.shuffled()
        attempts++
    }
    return shuffled.mapIndexed { idx, c -> ScrambleTile(idx, c) }
}

private fun pickNextScrambleIndex(current: Int): Int {
    if (SCRAMBLE_PUZZLES.size <= 1) return 0
    var candidate = Random.nextInt(SCRAMBLE_PUZZLES.size)
    if (candidate == current) {
        candidate = (current + 1) % SCRAMBLE_PUZZLES.size
    }
    return candidate
}

private fun generateWordQueue(difficulty: ArcadeDifficulty, count: Int): List<String> {
    val out = ArrayList<String>(count)
    repeat(count) {
        out.add(pickRandomWord(difficulty, exclude = out.lastOrNull()))
    }
    return out
}

private fun pickRandomWord(difficulty: ArcadeDifficulty, exclude: String?): String {
    val pool = when (difficulty) {
        ArcadeDifficulty.EASY -> EASY_WORDS
        ArcadeDifficulty.STANDARD -> STANDARD_WORDS
        ArcadeDifficulty.HARD -> HARD_WORDS
    }
    var pick = pool[Random.nextInt(pool.size)]
    if (pool.size > 1 && pick == exclude) {
        pick = pool[(pool.indexOf(pick) + 1) % pool.size]
    }
    return pick
}

private const val GAME_PREFS_NAME = "lexitype_word_arcade_prefs"
private const val KEY_THEME = "arcade_theme"
private const val KEY_DIFFICULTY = "arcade_difficulty"
private const val KEY_SPRINT_SECONDS = "arcade_sprint_sec"
private const val KEY_HAPTICS = "arcade_haptics"
private const val KEY_BEST_WPM = "arcade_best_wpm"
private const val KEY_BEST_SPRINT_SCORE = "arcade_best_score"
private const val KEY_BEST_SCRAMBLE_STREAK = "arcade_best_scramble_streak"
private const val KEY_TOTAL_WORDS = "arcade_total_words"

private val EASY_WORDS = listOf(
    "time", "word", "play", "fast", "star", "moon", "book", "code", "tree", "rain",
    "wind", "fire", "wave", "lake", "path", "glow", "note", "song", "peak", "lamp",
    "mint", "gold", "snow", "leaf", "bird", "hand", "mind", "door", "road", "home",
    "desk", "line", "page", "mark", "calm", "bold", "blue", "dark", "warm", "cool",
    "jump", "flow", "spin", "race", "quiz", "tile", "grid", "type", "keys", "echo"
)

private val STANDARD_WORDS = listOf(
    "planet", "silver", "bridge", "forest", "stream", "galaxy", "puzzle", "signal",
    "rocket", "garden", "window", "camera", "memory", "bright", "motion", "legend",
    "sprint", "canvas", "castle", "desert", "horizon", "lantern", "meadow", "anchor",
    "orbit", "quartz", "rhythm", "shadow", "tunnel", "velvet", "wonder", "beacon",
    "breeze", "canyon", "cipher", "dragon", "energy", "falcon", "harbor", "island",
    "jungle", "kettle", "marble", "nectar", "oracle", "pillar", "ribbon", "summit",
    "timber", "voyage", "winter", "zenith", "cobalt", "amber", "prism", "spark"
)

private val HARD_WORDS = listOf(
    "keyboard", "labyrinth", "spectrum", "velocity", "chronicle", "momentum", "abstract",
    "algorithm", "blueprint", "constellation", "discovery", "frequency", "harmonic",
    "illusion", "kaleidoscope", "midnight", "navigation", "obsidian", "paradigm",
    "quantum", "resonance", "sanctuary", "telescope", "umbrella", "vignette",
    "wilderness", "zephyr", "crescent", "equilibrium", "silhouette", "catalyst",
    "monolith", "solstice", "threshold", "aperture", "symmetry", "cascade", "velocity",
    "compass", "evergreen", "glacier", "mercury", "pendulum", "quadrant", "starlight"
)

private val SCRAMBLE_PUZZLES = listOf(
    ScramblePuzzle("PLANET", "Space", "Large body orbiting a star"),
    ScramblePuzzle("PUZZLE", "Games", "Brain teaser or riddle to solve"),
    ScramblePuzzle("FOREST", "Nature", "Dense area filled with trees"),
    ScramblePuzzle("BRIDGE", "Structure", "Connects two sides over water"),
    ScramblePuzzle("SILVER", "Element", "Shiny precious grey metal"),
    ScramblePuzzle("ROCKET", "Space", "Vehicle built for orbital launch"),
    ScramblePuzzle("RHYTHM", "Music", "Repeated pattern of beats"),
    ScramblePuzzle("ANCHOR", "Ocean", "Heavy hook keeping a ship still"),
    ScramblePuzzle("BEACON", "Signal", "Guiding tower of light"),
    ScramblePuzzle("CANVAS", "Art", "Woven cloth surface for painting"),
    ScramblePuzzle("SUMMIT", "Mountain", "Highest peak of a climb"),
    ScramblePuzzle("GALAXY", "Space", "Massive system of stars and dust"),
    ScramblePuzzle("SHADOW", "Light", "Dark shape cast behind an object"),
    ScramblePuzzle("CIPHER", "Logic", "Method for transforming text"),
    ScramblePuzzle("HARBOR", "Coast", "Sheltered water where boats dock"),
    ScramblePuzzle("MEADOW", "Nature", "Open field of grass and wildflowers"),
    ScramblePuzzle("QUARTZ", "Mineral", "Crystal used in accurate watches"),
    ScramblePuzzle("VOYAGE", "Travel", "Long journey across sea or space"),
    ScramblePuzzle("ZENITH", "Sky", "Highest point directly overhead"),
    ScramblePuzzle("PRISM", "Optics", "Glass shape splitting white light"),
    ScramblePuzzle("LANTERN", "Light", "Portable enclosed lamp"),
    ScramblePuzzle("COMPASS", "Travel", "Magnetic needle pointing north"),
    ScramblePuzzle("ORBIT", "Space", "Curved path around a star"),
    ScramblePuzzle("BREEZE", "Weather", "Gentle refreshing wind"),
    ScramblePuzzle("FALCON", "Wildlife", "Fast-diving bird of prey"),
    ScramblePuzzle("ISLAND", "Geography", "Land completely surrounded by water"),
    ScramblePuzzle("MARBLE", "Stone", "Smooth polished metamorphic rock"),
    ScramblePuzzle("CANYON", "Geography", "Deep gorge carved by a river"),
    ScramblePuzzle("CHRONICLE", "History", "Written record of events over time"),
    ScramblePuzzle("SPECTRUM", "Science", "Full band of visible colors"),
    ScramblePuzzle("KEYBOARD", "Tech", "Panel of keys used for typing"),
    ScramblePuzzle("TELESCOPE", "Space", "Instrument for viewing distant stars"),
    ScramblePuzzle("GLACIER", "Nature", "Slow-moving river of dense ice"),
    ScramblePuzzle("CASCADE", "Water", "Series of small steep waterfalls"),
    ScramblePuzzle("PENDULUM", "Physics", "Swinging weight regulating a clock"),
    ScramblePuzzle("HORIZON", "View", "Line where earth meets the sky"),
    ScramblePuzzle("STARLIGHT", "Night", "Faint glow from distant suns"),
    ScramblePuzzle("NECTAR", "Nature", "Sweet liquid sought by bees"),
    ScramblePuzzle("CRYSTAL", "Mineral", "Solid with repeating geometric faces"),
    ScramblePuzzle("VELOCITY", "Physics", "Speed in a given direction")
)
