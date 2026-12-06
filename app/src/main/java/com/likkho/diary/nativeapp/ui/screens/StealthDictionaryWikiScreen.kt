package com.likkho.diary.nativeapp.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import com.likkho.diary.nativeapp.ui.theme.JetBrainsMonoFontFamily
import com.likkho.diary.nativeapp.ui.theme.NovaSquareFontFamily
import com.likkho.diary.nativeapp.ui.theme.SpaceMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.hypot

private enum class LexiconTab(val label: String) {
    DICTIONARY("Dictionary"),
    WIKIPEDIA("Wikipedia")
}

private enum class ReaderTheme(
    val label: String,
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val error: Color
) {
    PAPER(
        label = "Paper",
        isDark = false,
        bg = Color(0xFFF6F7F9),
        surface = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        border = Color(0xFFD4DBE5),
        text = Color(0xFF141821),
        muted = Color(0xFF5D6879),
        accent = Color(0xFF2353C7),
        error = Color(0xFFDC2626)
    ),
    SEPIA(
        label = "Sepia",
        isDark = false,
        bg = Color(0xFFF4EFE4),
        surface = Color(0xFFFAF6EE),
        card = Color(0xFFFDFBF7),
        border = Color(0xFFDCD2BF),
        text = Color(0xFF2A241B),
        muted = Color(0xFF6E6352),
        accent = Color(0xFF8B4F1D),
        error = Color(0xFFB91C1C)
    ),
    SLATE(
        label = "Slate",
        isDark = true,
        bg = Color(0xFF0F131A),
        surface = Color(0xFF171D27),
        card = Color(0xFF1C2430),
        border = Color(0xFF2C3749),
        text = Color(0xFFF1F5F9),
        muted = Color(0xFF94A3B8),
        accent = Color(0xFF60A5FA),
        error = Color(0xFFF87171)
    )
}

private enum class ReaderTextScale(val label: String, val deltaSp: Int) {
    COMPACT("Compact", -1),
    NORMAL("Default", 0),
    LARGE("Large", 2)
}

private data class DictionaryDefinitionItem(
    val definition: String,
    val example: String?
)

private data class DictionaryMeaningBlock(
    val partOfSpeech: String,
    val definitions: List<DictionaryDefinitionItem>,
    val synonyms: List<String>,
    val antonyms: List<String>
)

private data class DictionaryEntryData(
    val word: String,
    val phonetic: String?,
    val origin: String?,
    val meanings: List<DictionaryMeaningBlock>
)

private data class WikiSearchHit(
    val title: String,
    val snippet: String,
    val wordCount: Int
)

private data class WikiArticleSection(
    val heading: String?,
    val level: Int,
    val paragraphs: List<String>
)

private data class WikiArticleData(
    val title: String,
    val description: String?,
    val sections: List<WikiArticleSection>
)

private data class HttpTextResponse(
    val code: Int,
    val body: String?
)

/**
 * Ephemeral Dictionary & Wikipedia Reader ("Lexicon").
 * Serves as the stealth cover whenever both passcodes are configured;
 * zero search history, cache, or preferences are persisted on disk.
 * Pressing Back resets the current reading session cleanly from scratch.
 * Holding the Settings gear icon continuously for 5 seconds reveals the PIN unlock screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StealthDictionaryWikiScreen(
    onRevealPasscode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    // Ephemeral UI state only — zero SharedPreferences or disk persistence
    var activeTab by remember { mutableStateOf(LexiconTab.DICTIONARY) }
    var readerTheme by remember { mutableStateOf(ReaderTheme.PAPER) }
    var textScale by remember { mutableStateOf(ReaderTextScale.NORMAL) }
    var searchQuery by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var notFoundWordForWikiPrompt by remember { mutableStateOf<String?>(null) }

    var dictEntry by remember { mutableStateOf<DictionaryEntryData?>(null) }
    var wikiResults by remember { mutableStateOf<List<WikiSearchHit>>(emptyList()) }
    var wikiArticle by remember { mutableStateOf<WikiArticleData?>(null) }
    var activeFetchJob by remember { mutableStateOf<Job?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val latestOnRevealPasscode by rememberUpdatedState(onRevealPasscode)

    SideEffect {
        val act = context.findReaderActivity()
        val win = act?.window
        if (win != null) {
            val ctrl = WindowCompat.getInsetsController(win, view)
            ctrl.isAppearanceLightStatusBars = !readerTheme.isDark
            ctrl.isAppearanceLightNavigationBars = !readerTheme.isDark
        }
    }

    fun resetSessionFresh(targetTab: LexiconTab = activeTab) {
        activeFetchJob?.cancel()
        activeFetchJob = null
        activeTab = targetTab
        searchQuery = ""
        isLoading = false
        errorMessage = null
        notFoundWordForWikiPrompt = null
        dictEntry = null
        wikiResults = emptyList()
        wikiArticle = null
        keyboardController?.hide()
        scope.launch { scrollState.scrollTo(0) }
    }

    fun lookupDictionaryWord(rawTerm: String) {
        val term = rawTerm.trim()
        if (term.isEmpty()) return
        activeFetchJob?.cancel()
        activeTab = LexiconTab.DICTIONARY
        searchQuery = term
        keyboardController?.hide()
        isLoading = true
        errorMessage = null
        notFoundWordForWikiPrompt = null
        dictEntry = null

        activeFetchJob = scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                fetchDictionaryEntry(context, term)
            }
            isLoading = false
            outcome.fold(
                onSuccess = { entry ->
                    dictEntry = entry
                    scrollState.scrollTo(0)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Could not load definition."
                    if (err is DictionaryNotFoundException) {
                        notFoundWordForWikiPrompt = term
                    }
                }
            )
        }
    }

    fun searchWikipediaTopics(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return
        activeFetchJob?.cancel()
        activeTab = LexiconTab.WIKIPEDIA
        searchQuery = q
        keyboardController?.hide()
        isLoading = true
        errorMessage = null
        notFoundWordForWikiPrompt = null
        wikiArticle = null
        wikiResults = emptyList()

        activeFetchJob = scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                fetchWikipediaSearch(context, q)
            }
            isLoading = false
            outcome.fold(
                onSuccess = { hits ->
                    wikiResults = hits
                    if (hits.isEmpty()) {
                        errorMessage = "No Wikipedia articles matched \"$q\"."
                    }
                    scrollState.scrollTo(0)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Unable to search Wikipedia."
                }
            )
        }
    }

    fun openWikipediaArticle(title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        activeFetchJob?.cancel()
        activeTab = LexiconTab.WIKIPEDIA
        searchQuery = cleanTitle
        keyboardController?.hide()
        isLoading = true
        errorMessage = null
        notFoundWordForWikiPrompt = null

        activeFetchJob = scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                fetchWikipediaArticle(context, cleanTitle)
            }
            isLoading = false
            outcome.fold(
                onSuccess = { article ->
                    wikiArticle = article
                    wikiResults = emptyList()
                    scrollState.scrollTo(0)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Unable to load Wikipedia article."
                }
            )
        }
    }

    fun openRandomWikipediaArticle() {
        activeFetchJob?.cancel()
        activeTab = LexiconTab.WIKIPEDIA
        keyboardController?.hide()
        isLoading = true
        errorMessage = null
        notFoundWordForWikiPrompt = null
        wikiResults = emptyList()

        activeFetchJob = scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                fetchRandomWikipediaTitle(context).fold(
                    onSuccess = { randomTitle ->
                        fetchWikipediaArticle(context, randomTitle)
                    },
                    onFailure = { err -> Result.failure(err) }
                )
            }
            isLoading = false
            outcome.fold(
                onSuccess = { article ->
                    searchQuery = article.title
                    wikiArticle = article
                    scrollState.scrollTo(0)
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Unable to load random Wikipedia article."
                }
            )
        }
    }

    fun submitActiveSearch() {
        if (activeTab == LexiconTab.DICTIONARY) {
            lookupDictionaryWord(searchQuery)
        } else {
            searchWikipediaTopics(searchQuery)
        }
    }

    val hasActiveContent = searchQuery.isNotBlank() ||
        dictEntry != null ||
        wikiResults.isNotEmpty() ||
        wikiArticle != null ||
        errorMessage != null ||
        isLoading

    // Pressing system Back clears the session completely so everything starts fresh
    BackHandler(enabled = hasActiveContent) {
        resetSessionFresh(activeTab)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(readerTheme.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // ==================== Header Bar ====================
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(readerTheme.accent)
                            .border(1.dp, readerTheme.border, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activeTab == LexiconTab.DICTIONARY) {
                                Icons.Outlined.MenuBook
                            } else {
                                Icons.Outlined.Public
                            },
                            contentDescription = "Lexicon",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Lexicon",
                            fontFamily = NovaSquareFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = readerTheme.text,
                            lineHeight = 22.sp
                        )
                        Text(
                            text = "Dictionary & Encyclopedia",
                            fontFamily = SpaceMonoFontFamily,
                            fontSize = 10.sp,
                            color = readerTheme.muted
                        )
                    }
                }

                // Settings icon: tap opens Reader Preferences, continuous 5-sec hold reveals PIN lock
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(readerTheme.surface)
                        .border(1.dp, readerTheme.border, RoundedCornerShape(8.dp))
                        .semantics { contentDescription = "Reader Settings" }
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
                        contentDescription = "Reader Settings",
                        tint = readerTheme.text,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ==================== Dictionary / Wikipedia Switcher ====================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(readerTheme.surface)
                    .border(1.dp, readerTheme.border, RoundedCornerShape(9.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LexiconTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) readerTheme.accent else Color.Transparent)
                            .clickable {
                                if (activeTab != tab) {
                                    resetSessionFresh(targetTab = tab)
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (tab == LexiconTab.DICTIONARY) {
                                Icons.Outlined.MenuBook
                            } else {
                                Icons.Outlined.Public
                            },
                            contentDescription = null,
                            tint = if (selected) Color.White else readerTheme.muted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = tab.label,
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (selected) Color.White else readerTheme.muted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ==================== Search Bar ====================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = if (activeTab == LexiconTab.DICTIONARY) {
                                "Look up an English word..."
                            } else {
                                "Search Wikipedia articles..."
                            },
                            fontFamily = SpaceMonoFontFamily,
                            fontSize = 12.sp,
                            color = readerTheme.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = readerTheme.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (hasActiveContent) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear",
                                tint = readerTheme.muted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { resetSessionFresh(activeTab) }
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitActiveSearch() }),
                    shape = RoundedCornerShape(9.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = readerTheme.surface,
                        unfocusedContainerColor = readerTheme.surface,
                        focusedBorderColor = readerTheme.accent,
                        unfocusedBorderColor = readerTheme.border,
                        focusedTextColor = readerTheme.text,
                        unfocusedTextColor = readerTheme.text,
                        cursorColor = readerTheme.accent
                    )
                )

                Box(
                    modifier = Modifier
                        .height(54.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(readerTheme.accent)
                        .clickable(enabled = searchQuery.isNotBlank()) { submitActiveSearch() }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Go",
                        fontFamily = NovaSquareFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ==================== Main Content Area ====================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(readerTheme.card)
                    .border(1.dp, readerTheme.border, RoundedCornerShape(12.dp))
            ) {
                when {
                    isLoading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = readerTheme.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (activeTab == LexiconTab.DICTIONARY) {
                                    "Looking up definition..."
                                } else {
                                    "Loading from Wikipedia..."
                                },
                                fontFamily = SpaceMonoFontFamily,
                                fontSize = 12.sp,
                                color = readerTheme.muted
                            )
                        }
                    }

                    errorMessage != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                fontFamily = SpaceMonoFontFamily,
                                fontSize = 13.sp,
                                color = readerTheme.error
                            )
                            val fallbackTerm = notFoundWordForWikiPrompt
                            if (!fallbackTerm.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(readerTheme.accent.copy(alpha = 0.12f))
                                        .border(1.dp, readerTheme.accent, RoundedCornerShape(8.dp))
                                        .clickable { searchWikipediaTopics(fallbackTerm) }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = "Search \"$fallbackTerm\" on Wikipedia →",
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = readerTheme.accent
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(readerTheme.surface)
                                    .border(1.dp, readerTheme.border, RoundedCornerShape(8.dp))
                                    .clickable { resetSessionFresh(activeTab) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Start Fresh",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = readerTheme.text
                                )
                            }
                        }
                    }

                    activeTab == LexiconTab.DICTIONARY && dictEntry != null -> {
                        val entry = dictEntry!!
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.word,
                                        fontFamily = NovaSquareFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (26 + textScale.deltaSp).sp,
                                        color = readerTheme.text
                                    )
                                    if (!entry.phonetic.isNullOrBlank()) {
                                        Text(
                                            text = entry.phonetic,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = (13 + textScale.deltaSp).sp,
                                            color = readerTheme.accent
                                        )
                                    }
                                }
                                SmallReaderActionChip(
                                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                    label = "New",
                                    theme = readerTheme,
                                    onClick = { resetSessionFresh(LexiconTab.DICTIONARY) }
                                )
                            }

                            if (!entry.origin.isNullOrBlank()) {
                                Text(
                                    text = "Origin: ${entry.origin}",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontSize = (11 + textScale.deltaSp).sp,
                                    color = readerTheme.muted,
                                    fontStyle = FontStyle.Italic
                                )
                            }

                            HorizontalDivider(color = readerTheme.border)

                            entry.meanings.forEach { meaning ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(readerTheme.bg)
                                        .border(1.dp, readerTheme.border, RoundedCornerShape(9.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(readerTheme.accent.copy(alpha = 0.12f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = meaning.partOfSpeech.uppercase(),
                                            fontFamily = SpaceMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = readerTheme.accent
                                        )
                                    }

                                    meaning.definitions.forEachIndexed { idx, defItem ->
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "${idx + 1}. ${defItem.definition}",
                                                fontSize = (14 + textScale.deltaSp).sp,
                                                lineHeight = (20 + textScale.deltaSp).sp,
                                                color = readerTheme.text
                                            )
                                            if (!defItem.example.isNullOrBlank()) {
                                                Text(
                                                    text = "\"${defItem.example}\"",
                                                    fontSize = (12 + textScale.deltaSp).sp,
                                                    lineHeight = (18 + textScale.deltaSp).sp,
                                                    fontStyle = FontStyle.Italic,
                                                    color = readerTheme.muted,
                                                    modifier = Modifier.padding(start = 12.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (meaning.synonyms.isNotEmpty()) {
                                        Text(
                                            text = "SYNONYMS",
                                            fontFamily = SpaceMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = readerTheme.muted
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            meaning.synonyms.take(10).forEach { syn ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(readerTheme.surface)
                                                        .border(1.dp, readerTheme.border, RoundedCornerShape(6.dp))
                                                        .clickable { lookupDictionaryWord(syn) }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = syn,
                                                        fontFamily = SpaceMonoFontFamily,
                                                        fontSize = 11.sp,
                                                        color = readerTheme.accent
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (meaning.antonyms.isNotEmpty()) {
                                        Text(
                                            text = "ANTONYMS",
                                            fontFamily = SpaceMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = readerTheme.muted
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            meaning.antonyms.take(8).forEach { ant ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(readerTheme.surface)
                                                        .border(1.dp, readerTheme.border, RoundedCornerShape(6.dp))
                                                        .clickable { lookupDictionaryWord(ant) }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = ant,
                                                        fontFamily = SpaceMonoFontFamily,
                                                        fontSize = 11.sp,
                                                        color = readerTheme.muted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Direct cross-link to read encyclopedia context
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(readerTheme.surface)
                                    .border(1.dp, readerTheme.border, RoundedCornerShape(8.dp))
                                    .clickable { searchWikipediaTopics(entry.word) }
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Read \"${entry.word}\" on Wikipedia →",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = readerTheme.accent
                                )
                            }
                        }
                    }

                    activeTab == LexiconTab.WIKIPEDIA && wikiArticle != null -> {
                        val article = wikiArticle!!
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = article.title,
                                        fontFamily = NovaSquareFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (23 + textScale.deltaSp).sp,
                                        lineHeight = (28 + textScale.deltaSp).sp,
                                        color = readerTheme.text
                                    )
                                    if (!article.description.isNullOrBlank()) {
                                        Text(
                                            text = article.description,
                                            fontFamily = SpaceMonoFontFamily,
                                            fontSize = (11 + textScale.deltaSp).sp,
                                            color = readerTheme.accent
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.size(8.dp))
                                SmallReaderActionChip(
                                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                    label = "New",
                                    theme = readerTheme,
                                    onClick = { resetSessionFresh(LexiconTab.WIKIPEDIA) }
                                )
                            }

                            HorizontalDivider(color = readerTheme.border)

                            article.sections.forEach { sec ->
                                if (!sec.heading.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = sec.heading,
                                        fontFamily = NovaSquareFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = when (sec.level) {
                                            2 -> (17 + textScale.deltaSp).sp
                                            3 -> (15 + textScale.deltaSp).sp
                                            else -> (14 + textScale.deltaSp).sp
                                        },
                                        color = readerTheme.text
                                    )
                                }
                                sec.paragraphs.forEach { para ->
                                    Text(
                                        text = para,
                                        fontSize = (14 + textScale.deltaSp).sp,
                                        lineHeight = (22 + textScale.deltaSp).sp,
                                        color = readerTheme.text
                                    )
                                }
                            }
                        }
                    }

                    activeTab == LexiconTab.WIKIPEDIA && wikiResults.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "WIKIPEDIA RESULTS (${wikiResults.size})",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = readerTheme.muted
                                )
                                SmallReaderActionChip(
                                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                                    label = "Clear",
                                    theme = readerTheme,
                                    onClick = { resetSessionFresh(LexiconTab.WIKIPEDIA) }
                                )
                            }

                            wikiResults.forEach { hit ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(readerTheme.bg)
                                        .border(1.dp, readerTheme.border, RoundedCornerShape(9.dp))
                                        .clickable { openWikipediaArticle(hit.title) }
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = hit.title,
                                            fontFamily = NovaSquareFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = readerTheme.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (hit.wordCount > 0) {
                                            Text(
                                                text = "${hit.wordCount} w",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = readerTheme.muted
                                            )
                                        }
                                    }
                                    if (hit.snippet.isNotBlank()) {
                                        Text(
                                            text = "${hit.snippet}...",
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            color = readerTheme.muted,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Clean Empty Starting State (zero history stored)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = if (activeTab == LexiconTab.DICTIONARY) {
                                    "English Dictionary"
                                } else {
                                    "Wikipedia Reader"
                                },
                                fontFamily = NovaSquareFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = readerTheme.text
                            )
                            Text(
                                text = if (activeTab == LexiconTab.DICTIONARY) {
                                    "Search any English word for meanings, pronunciations, usage examples, and synonyms."
                                } else {
                                    "Search and read Wikipedia articles cleanly without distractions. Going back resets the view."
                                },
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = readerTheme.muted
                            )

                            HorizontalDivider(color = readerTheme.border)

                            Text(
                                text = if (activeTab == LexiconTab.DICTIONARY) {
                                    "TRY LOOKING UP"
                                } else {
                                    "EXPLORE TOPICS"
                                },
                                fontFamily = SpaceMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = readerTheme.muted
                            )

                            val suggestions = if (activeTab == LexiconTab.DICTIONARY) {
                                SUGGESTED_DICTIONARY_WORDS
                            } else {
                                SUGGESTED_WIKI_TOPICS
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                suggestions.forEach { suggestion ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(readerTheme.bg)
                                            .border(1.dp, readerTheme.border, RoundedCornerShape(7.dp))
                                            .clickable {
                                                if (activeTab == LexiconTab.DICTIONARY) {
                                                    lookupDictionaryWord(suggestion)
                                                } else {
                                                    openWikipediaArticle(suggestion)
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = suggestion,
                                            fontFamily = SpaceMonoFontFamily,
                                            fontSize = 12.sp,
                                            color = readerTheme.text
                                        )
                                    }
                                }
                            }

                            if (activeTab == LexiconTab.WIKIPEDIA) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(readerTheme.accent.copy(alpha = 0.12f))
                                        .border(1.dp, readerTheme.accent, RoundedCornerShape(8.dp))
                                        .clickable { openRandomWikipediaArticle() }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shuffle,
                                        contentDescription = null,
                                        tint = readerTheme.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Read Random Wikipedia Article",
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = readerTheme.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== Reader Settings Dialog (opened on normal tap) ====================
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
                        .background(readerTheme.surface)
                        .border(1.5.dp, readerTheme.border, RoundedCornerShape(12.dp))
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
                                    tint = readerTheme.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Reader Settings",
                                    fontFamily = NovaSquareFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = readerTheme.text
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(readerTheme.bg)
                                    .border(1.dp, readerTheme.border, RoundedCornerShape(6.dp))
                                    .clickable { showSettingsDialog = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Close",
                                    tint = readerTheme.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = readerTheme.border)

                        Text(
                            text = "READING THEME",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = readerTheme.muted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReaderTheme.entries.forEach { option ->
                                val selected = readerTheme == option
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) readerTheme.accent else readerTheme.bg)
                                        .border(
                                            1.dp,
                                            if (selected) readerTheme.accent else readerTheme.border,
                                            RoundedCornerShape(7.dp)
                                        )
                                        .clickable { readerTheme = option }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = option.label,
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) Color.White else readerTheme.text
                                    )
                                }
                            }
                        }

                        Text(
                            text = "ARTICLE TEXT SIZE",
                            fontFamily = SpaceMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = readerTheme.muted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReaderTextScale.entries.forEach { scale ->
                                val selected = textScale == scale
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) readerTheme.accent else readerTheme.bg)
                                        .border(
                                            1.dp,
                                            if (selected) readerTheme.accent else readerTheme.border,
                                            RoundedCornerShape(7.dp)
                                        )
                                        .clickable { textScale = scale }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = scale.label,
                                        fontFamily = SpaceMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) Color.White else readerTheme.text
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(readerTheme.bg)
                                .border(1.dp, readerTheme.border, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "STATELESS READING",
                                fontFamily = SpaceMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = readerTheme.muted
                            )
                            Text(
                                text = "Searches and articles stay in memory only for your current view and clear automatically when you go back.",
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = readerTheme.text
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(readerTheme.accent.copy(alpha = 0.12f))
                                    .border(1.dp, readerTheme.accent, RoundedCornerShape(6.dp))
                                    .clickable {
                                        resetSessionFresh(activeTab)
                                        showSettingsDialog = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Reset View Now",
                                    fontFamily = SpaceMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = readerTheme.accent
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(readerTheme.accent)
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
private fun SmallReaderActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    theme: ReaderTheme,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(theme.surface)
            .border(1.dp, theme.border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = theme.accent,
            modifier = Modifier.size(14.dp)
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

private class DictionaryNotFoundException(message: String) : Exception(message)

private fun Context.findReaderActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun isNetworkConnected(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val active = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }.getOrDefault(true)
}

private fun httpGetText(endpoint: String): HttpTextResponse {
    var conn: HttpURLConnection? = null
    return try {
        val url = URL(endpoint)
        conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 8000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LexiconReader/1.0 (Android; Educational Reference)")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }
        HttpTextResponse(code = code, body = body)
    } catch (_: Exception) {
        HttpTextResponse(code = -1, body = null)
    } finally {
        conn?.disconnect()
    }
}

private fun fetchDictionaryEntry(context: Context, word: String): Result<DictionaryEntryData> {
    if (!isNetworkConnected(context)) {
        return Result.failure(Exception("No internet connection. Connect to look up \"$word\"."))
    }
    val encoded = runCatching { URLEncoder.encode(word, "UTF-8") }.getOrDefault(word)
    val res = httpGetText("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
    if (res.code == 404) {
        return Result.failure(DictionaryNotFoundException("No dictionary entry found for \"$word\"."))
    }
    if (res.code !in 200..299 || res.body.isNullOrBlank()) {
        return Result.failure(Exception("Unable to reach Dictionary API right now."))
    }

    return runCatching {
        val arr = JSONArray(res.body)
        if (arr.length() == 0) {
            throw DictionaryNotFoundException("No dictionary entry found for \"$word\".")
        }
        val first = arr.getJSONObject(0)
        val resolvedWord = first.optString("word", word).trim().ifBlank { word }

        var phonetic = first.optString("phonetic", "").trim().takeIf { it.isNotBlank() }
        if (phonetic == null) {
            val phoneticsArr = first.optJSONArray("phonetics")
            if (phoneticsArr != null) {
                for (i in 0 until phoneticsArr.length()) {
                    val pText = phoneticsArr.optJSONObject(i)?.optString("text", "")?.trim()
                    if (!pText.isNullOrBlank()) {
                        phonetic = pText
                        break
                    }
                }
            }
        }
        val origin = first.optString("origin", "").trim().takeIf { it.isNotBlank() }

        val meaningBlocks = ArrayList<DictionaryMeaningBlock>()
        for (entryIdx in 0 until arr.length()) {
            val entryObj = arr.optJSONObject(entryIdx) ?: continue
            val meaningsArr = entryObj.optJSONArray("meanings") ?: continue
            for (mIdx in 0 until meaningsArr.length()) {
                val mObj = meaningsArr.optJSONObject(mIdx) ?: continue
                val pos = mObj.optString("partOfSpeech", "term").trim().ifBlank { "term" }
                val defsArr = mObj.optJSONArray("definitions") ?: JSONArray()

                val synSet = LinkedHashSet<String>()
                val antSet = LinkedHashSet<String>()
                collectJsonStrings(mObj.optJSONArray("synonyms"), synSet)
                collectJsonStrings(mObj.optJSONArray("antonyms"), antSet)

                val defItems = ArrayList<DictionaryDefinitionItem>()
                for (dIdx in 0 until defsArr.length()) {
                    val dObj = defsArr.optJSONObject(dIdx) ?: continue
                    val defText = dObj.optString("definition", "").trim()
                    if (defText.isBlank()) continue
                    val exText = dObj.optString("example", "").trim().takeIf { it.isNotBlank() }
                    defItems.add(DictionaryDefinitionItem(defText, exText))
                    collectJsonStrings(dObj.optJSONArray("synonyms"), synSet)
                    collectJsonStrings(dObj.optJSONArray("antonyms"), antSet)
                }

                if (defItems.isNotEmpty()) {
                    meaningBlocks.add(
                        DictionaryMeaningBlock(
                            partOfSpeech = pos,
                            definitions = defItems,
                            synonyms = synSet.toList(),
                            antonyms = antSet.toList()
                        )
                    )
                }
            }
        }

        if (meaningBlocks.isEmpty()) {
            throw DictionaryNotFoundException("No dictionary entry found for \"$word\".")
        }

        DictionaryEntryData(
            word = resolvedWord,
            phonetic = phonetic,
            origin = origin,
            meanings = meaningBlocks
        )
    }
}

private fun collectJsonStrings(arr: JSONArray?, out: MutableSet<String>) {
    if (arr == null) return
    for (i in 0 until arr.length()) {
        val v = arr.optString(i, "").trim()
        if (v.isNotBlank()) out.add(v)
    }
}

private fun fetchWikipediaSearch(context: Context, query: String): Result<List<WikiSearchHit>> {
    if (!isNetworkConnected(context)) {
        return Result.failure(Exception("No internet connection. Connect to search Wikipedia."))
    }
    val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
    val res = httpGetText(
        "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=12"
    )
    if (res.code !in 200..299 || res.body.isNullOrBlank()) {
        return Result.failure(Exception("Unable to reach Wikipedia right now."))
    }

    return runCatching {
        val root = JSONObject(res.body)
        val arr = root.optJSONObject("query")?.optJSONArray("search") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title", "").trim()
                if (title.isBlank()) continue
                val snippet = stripWikiHtml(item.optString("snippet", ""))
                val wordCount = item.optInt("wordcount", 0)
                add(WikiSearchHit(title = title, snippet = snippet, wordCount = wordCount))
            }
        }
    }
}

private fun fetchRandomWikipediaTitle(context: Context): Result<String> {
    if (!isNetworkConnected(context)) {
        return Result.failure(Exception("No internet connection. Connect to load Wikipedia."))
    }
    val res = httpGetText("https://en.wikipedia.org/api/rest_v1/page/random/summary")
    if (res.code !in 200..299 || res.body.isNullOrBlank()) {
        return Result.failure(Exception("Unable to fetch a random Wikipedia topic."))
    }
    return runCatching {
        val obj = JSONObject(res.body)
        val title = obj.optString("title", "").trim()
        if (title.isBlank()) throw IllegalStateException("Empty random Wikipedia title")
        title
    }
}

private fun fetchWikipediaArticle(context: Context, title: String): Result<WikiArticleData> {
    if (!isNetworkConnected(context)) {
        return Result.failure(Exception("No internet connection. Connect to read Wikipedia."))
    }
    val encoded = runCatching { URLEncoder.encode(title, "UTF-8") }.getOrDefault(title)
    val res = httpGetText(
        "https://en.wikipedia.org/w/api.php?action=query&prop=extracts|description&explaintext=1&exsectionformat=wiki&redirects=1&titles=$encoded&format=json&utf8=1"
    )
    if (res.code !in 200..299 || res.body.isNullOrBlank()) {
        return Result.failure(Exception("Unable to load Wikipedia article right now."))
    }

    return runCatching {
        val root = JSONObject(res.body)
        val pages = root.optJSONObject("query")?.optJSONObject("pages")
            ?: throw IllegalStateException("Article unavailable.")
        val keys = pages.keys()
        if (!keys.hasNext()) throw IllegalStateException("Article not found.")
        val pageObj = pages.getJSONObject(keys.next())
        if (pageObj.has("missing")) {
            throw IllegalStateException("Wikipedia article \"$title\" was not found.")
        }
        val resolvedTitle = pageObj.optString("title", title).trim().ifBlank { title }
        val description = pageObj.optString("description", "").trim().takeIf { it.isNotBlank() }
        val rawExtract = pageObj.optString("extract", "").trim()
        val sections = parseWikiExtractSections(rawExtract)
        if (sections.isEmpty()) {
            throw IllegalStateException("No readable content available for \"$resolvedTitle\".")
        }
        WikiArticleData(
            title = resolvedTitle,
            description = description,
            sections = sections
        )
    }
}

private fun parseWikiExtractSections(rawExtract: String): List<WikiArticleSection> {
    if (rawExtract.isBlank()) return emptyList()
    val sections = ArrayList<WikiArticleSection>()
    var currentHeading: String? = null
    var currentLevel = 2
    var currentParagraphs = ArrayList<String>()

    fun flushSection() {
        val nonEmptyHeading = currentHeading?.takeIf { it.isNotBlank() }
        val isTrailingEmptyMeta = nonEmptyHeading != null &&
            currentParagraphs.isEmpty() &&
            nonEmptyHeading.lowercase() in EMPTY_WIKI_TRAILING_SECTIONS
        if (!isTrailingEmptyMeta && (nonEmptyHeading != null || currentParagraphs.isNotEmpty())) {
            if (currentParagraphs.isNotEmpty() || nonEmptyHeading == null) {
                sections.add(
                    WikiArticleSection(
                        heading = nonEmptyHeading,
                        level = currentLevel,
                        paragraphs = currentParagraphs.toList()
                    )
                )
            }
        }
        currentParagraphs = ArrayList()
    }

    val lines = rawExtract.lines()
    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) continue
        val headingMatch = WIKI_HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            flushSection()
            val eqCount = headingMatch.groupValues[1].length.coerceIn(2, 4)
            currentLevel = eqCount
            currentHeading = headingMatch.groupValues[2].trim()
        } else {
            currentParagraphs.add(trimmed)
        }
    }
    flushSection()
    return sections
}

private fun stripWikiHtml(raw: String): String {
    return raw
        .replace(Regex("<[^>]*>"), "")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private val WIKI_HEADING_REGEX = Regex("^(={2,4})\\s*(.+?)\\s*\\1$")
private val EMPTY_WIKI_TRAILING_SECTIONS = setOf(
    "see also", "references", "external links", "further reading", "notes", "bibliography"
)

private val SUGGESTED_DICTIONARY_WORDS = listOf(
    "ephemeral", "serendipity", "lucid", "resilient", "paradigm", "eloquent", "candid", "zenith"
)

private val SUGGESTED_WIKI_TOPICS = listOf(
    "Solar System", "Quantum mechanics", "Renaissance", "Botany", "Cryptography", "Architecture"
)
