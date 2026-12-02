package com.likkho.diary.nativeapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.model.SecretVaultMediaItem
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogOutlineButton
import com.likkho.diary.nativeapp.ui.components.LikkhoDialogPrimaryButton
import com.likkho.diary.nativeapp.ui.components.LikkhoFloatingToast
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineBorder
import com.likkho.diary.nativeapp.ui.components.LikkhoHairlineDialog
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-screen normal Reader & Editor for Imported / Encrypted Text & Code Documents (`VaultMode.DECOY`).
 * Mirrors `SecretWritingEditorScreen`'s calm full-page editorial experience without modal pop-ups.
 */
@Composable
fun SecretTextDocumentScreen(
    initialItem: SecretVaultMediaItem,
    startInEditMode: Boolean = false,
    onSaveDocument: (SecretVaultMediaItem, Boolean) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onExitWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LikkhoTheme.colors
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current

    val sessionKey = remember(initialItem.id) { initialItem.id }
    var isEditMode by remember(sessionKey) { mutableStateOf(startInEditMode) }
    var wrapLines by remember(sessionKey) { mutableStateOf(true) }

    var title by remember(sessionKey) { mutableStateOf(initialItem.title) }
    var bodyText by remember(sessionKey) { mutableStateOf(initialItem.textContent) }
    var baselineTitle by remember(sessionKey) { mutableStateOf(initialItem.title) }
    var baselineBody by remember(sessionKey) { mutableStateOf(initialItem.textContent) }
    var isPinned by remember(sessionKey) { mutableStateOf(initialItem.pinned) }
    var itemLockPin by remember(sessionKey) { mutableStateOf(initialItem.lockPin) }
    var lastUpdatedAt by remember(sessionKey) {
        mutableLongStateOf(initialItem.updatedAt.takeIf { it > 0L } ?: initialItem.createdAt)
    }

    var isMenuOpen by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600L)
            toastMessage = null
        }
    }

    val hasUnsavedChanges = remember(title, baselineTitle, bodyText, baselineBody) {
        title != baselineTitle || bodyText != baselineBody
    }

    fun buildUpdatedItem(
        overridePinned: Boolean = isPinned,
        overrideLockPin: String? = itemLockPin
    ): SecretVaultMediaItem {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { initialItem.fileName.ifBlank { "Untitled Document" } }
        val byteLen = bodyText.toByteArray(Charsets.UTF_8).size.toLong()
        return initialItem.copy(
            title = cleanTitle,
            fileName = initialItem.fileName.ifBlank { "$cleanTitle.txt" },
            fileSizeBytes = byteLen,
            textContent = bodyText,
            isEncryptedText = true,
            pinned = overridePinned,
            lockPin = overrideLockPin?.takeIf { it.isNotBlank() },
            updatedAt = now
        )
    }

    fun saveAndUpdateBaseline(exitAfter: Boolean) {
        val saved = buildUpdatedItem()
        baselineTitle = saved.title
        baselineBody = saved.textContent
        title = saved.title
        lastUpdatedAt = saved.updatedAt
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onSaveDocument(saved, exitAfter)
        if (!exitAfter) {
            toastMessage = "Saved \"${saved.title}\"."
        }
    }

    fun attemptExit() {
        if (isEditMode && hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onExitWorkspace()
        }
    }

    BackHandler {
        when {
            showDiscardDialog -> showDiscardDialog = false
            showDeleteDialog -> showDeleteDialog = false
            showPinDialog -> showPinDialog = false
            isMenuOpen -> isMenuOpen = false
            else -> attemptExit()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Editorial Bar (mirrors SecretWritingEditorScreen)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(colors.surface)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clickable { attemptExit() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.text,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Document Lock PIN toggle
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(colors.bg)
                            .border(
                                LikkhoHairlineBorder,
                                if (!itemLockPin.isNullOrEmpty()) colors.crimson else colors.border,
                                RectangleShape
                            )
                            .clickable { showPinDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!itemLockPin.isNullOrEmpty()) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = "Document lock PIN",
                            tint = if (!itemLockPin.isNullOrEmpty()) colors.crimson else colors.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (!isEditMode) {
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable { wrapLines = !wrapLines }
                                .padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (wrapLines) "WRAP" else "RAW",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.accent
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable {
                                    clipboard.setText(AnnotatedString(bodyText))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toastMessage = "Copied \"${title.ifBlank { "Document" }}\"."
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Toggle Read / Edit
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .background(colors.bg)
                            .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                            .clickable {
                                if (isEditMode && hasUnsavedChanges) {
                                    saveAndUpdateBaseline(exitAfter = false)
                                }
                                isEditMode = !isEditMode
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                            contentDescription = if (isEditMode) "Switch to Read mode" else "Edit document",
                            tint = colors.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isEditMode) "Read" else "Edit",
                            fontFamily = LikkhoFontFamilies.Sans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.text
                        )
                    }

                    if (isEditMode) {
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .background(colors.accent)
                                .border(LikkhoHairlineBorder, colors.accentHover, RectangleShape)
                                .clickable { saveAndUpdateBaseline(exitAfter = false) }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Save",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Save",
                                fontFamily = LikkhoFontFamilies.Sans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color.White
                            )
                        }
                    }

                    Box {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(colors.bg)
                                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                .clickable { isMenuOpen = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Document options",
                                tint = colors.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = isMenuOpen,
                            onDismissRequest = { isMenuOpen = false },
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
                                        text = if (isPinned) "Unpin from Top" else "Pin to Top",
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
                                onClick = {
                                    isMenuOpen = false
                                    val nextPin = !isPinned
                                    isPinned = nextPin
                                    val saved = buildUpdatedItem(overridePinned = nextPin)
                                    baselineTitle = saved.title
                                    baselineBody = saved.textContent
                                    lastUpdatedAt = saved.updatedAt
                                    onSaveDocument(saved, false)
                                    toastMessage = if (nextPin) "Pinned to top." else "Unpinned."
                                }
                            )
                            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                            DropdownMenuItem(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(40.dp),
                                text = {
                                    Text(
                                        text = if (itemLockPin.isNullOrEmpty()) "Lock with PIN" else "Change / Remove PIN",
                                        fontFamily = LikkhoFontFamilies.Sans,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.text
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (itemLockPin.isNullOrEmpty()) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = if (itemLockPin.isNullOrEmpty()) colors.accent else colors.crimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                onClick = {
                                    isMenuOpen = false
                                    showPinDialog = true
                                }
                            )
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
                                onClick = {
                                    isMenuOpen = false
                                    clipboard.setText(AnnotatedString(bodyText))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toastMessage = "Copied \"${title.ifBlank { "Document" }}\"."
                                }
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
                                onClick = {
                                    isMenuOpen = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.border)

            // Full-Screen Content Canvas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                if (isEditMode) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (title.isEmpty()) {
                            Text(
                                text = "Title...",
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                color = colors.muted.copy(alpha = 0.55f)
                            )
                        }
                        BasicTextField(
                            value = title,
                            onValueChange = { title = it },
                            textStyle = TextStyle(
                                fontFamily = LikkhoFontFamilies.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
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
                } else {
                    if (isPinned || !itemLockPin.isNullOrEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            if (isPinned) {
                                Text(
                                    text = "PINNED",
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.accent,
                                    modifier = Modifier
                                        .background(colors.accent.copy(alpha = 0.08f))
                                        .border(LikkhoHairlineBorder, colors.accent.copy(alpha = 0.5f), RectangleShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (!itemLockPin.isNullOrEmpty()) {
                                Text(
                                    text = "PIN LOCKED",
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.crimson,
                                    modifier = Modifier
                                        .background(colors.crimson.copy(alpha = 0.08f))
                                        .border(LikkhoHairlineBorder, colors.crimson.copy(alpha = 0.5f), RectangleShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = title.ifBlank { "Untitled Document" },
                        fontFamily = LikkhoFontFamilies.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        color = colors.text
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val dateStr = formatDocDate(lastUpdatedAt)
                    val timeStr = formatDocTime(lastUpdatedAt)
                    Text(
                        text = "$dateStr · $timeStr",
                        style = TextStyle(
                            fontFamily = LikkhoTheme.dateTimeFont,
                            fontSize = 11.sp,
                            color = colors.muted,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (initialItem.fileName.isNotBlank()) {
                        Text(
                            text = "· ${initialItem.fileName}",
                            fontFamily = LikkhoFontFamilies.Mono,
                            fontSize = 11.sp,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Text(
                        text = "· ${bodyText.length} ch",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontSize = 11.sp,
                        color = colors.muted,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = LikkhoHairlineBorder, color = colors.hairline)
                Spacer(modifier = Modifier.height(16.dp))

                if (isEditMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 320.dp)
                    ) {
                        if (bodyText.isEmpty()) {
                            Text(
                                text = "Write or edit text / source code...",
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = colors.muted.copy(alpha = 0.6f)
                            )
                        }
                        BasicTextField(
                            value = bodyText,
                            onValueChange = { bodyText = it },
                            textStyle = TextStyle(
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = colors.text
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 320.dp)
                        )
                    }
                } else {
                    val contentMod = if (wrapLines) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    }
                    Box(modifier = contentMod) {
                        SelectionContainer {
                            Text(
                                text = bodyText.ifBlank { "(Empty document)" },
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = colors.text
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(48.dp))
            }
        }

        LikkhoFloatingToast(
            message = toastMessage,
            onDismiss = { toastMessage = null }
        )
    }

    if (showDiscardDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "Unsaved Changes",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.accent,
            maxWidth = 380.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Discard",
                    textColor = colors.crimson,
                    borderColor = colors.crimson,
                    onClick = {
                        showDiscardDialog = false
                        onExitWorkspace()
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogOutlineButton(
                    text = "Keep Editing",
                    onClick = { showDiscardDialog = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Save",
                    onClick = {
                        showDiscardDialog = false
                        saveAndUpdateBaseline(exitAfter = true)
                    }
                )
            }
        ) {
            Text(
                text = "Save your changes to \"${title.ifBlank { "Untitled Document" }}\" before going back?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }

    if (showPinDialog) {
        EntryLockPinDialog(
            currentPin = itemLockPin,
            subjectLabel = "Document",
            onSavePin = { nextPin ->
                itemLockPin = nextPin
                showPinDialog = false
                val saved = buildUpdatedItem(overrideLockPin = nextPin)
                baselineTitle = saved.title
                baselineBody = saved.textContent
                title = saved.title
                lastUpdatedAt = saved.updatedAt
                onSaveDocument(saved, false)
                toastMessage = if (nextPin.isNullOrBlank()) "Document lock removed." else "Document lock PIN saved."
            },
            onDismiss = { showPinDialog = false }
        )
    }

    if (showDeleteDialog) {
        LikkhoHairlineDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = "Delete Document?",
            leadingIcon = Icons.Outlined.WarningAmber,
            leadingIconTint = colors.crimson,
            borderColor = colors.crimson,
            titleColor = colors.crimson,
            maxWidth = 380.dp,
            footer = {
                LikkhoDialogOutlineButton(
                    text = "Cancel",
                    onClick = { showDeleteDialog = false }
                )
                Spacer(modifier = Modifier.width(8.dp))
                LikkhoDialogPrimaryButton(
                    text = "Delete",
                    bgColor = colors.crimson,
                    leadingIcon = Icons.Outlined.DeleteOutline,
                    onClick = {
                        showDeleteDialog = false
                        onDeleteDocument(initialItem.id)
                    }
                )
            }
        ) {
            Text(
                text = "Permanently delete \"${title.ifBlank { "Document" }}\" from Secret Writing?",
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.text
            )
        }
    }
}

private fun formatDocDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(epochMs))
}

private fun formatDocTime(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(epochMs))
}
