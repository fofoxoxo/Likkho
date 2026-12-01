package com.likkho.diary.nativeapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import java.util.Locale

enum class LikkhoToastTone {
    POSITIVE,
    NEGATIVE
}

private val QuotedTextRegex = Regex("\"[^\"]*\"")

fun inferToastTone(message: String?): LikkhoToastTone {
    val raw = message?.trim().orEmpty()
    if (raw.isEmpty()) return LikkhoToastTone.POSITIVE
    val unquoted = raw.replace(QuotedTextRegex, "\"\"").lowercase(Locale.ENGLISH)
    if (unquoted.startsWith("to-do retention set")) return LikkhoToastTone.POSITIVE

    val negativeKeywords = listOf(
        "error",
        "failed",
        "unable",
        "could not",
        "couldn't",
        "cannot",
        "can't",
        "not found",
        "not supported",
        "unsupported",
        "unavailable",
        "no external app",
        "no enrolled",
        "wrong",
        "incorrect",
        "mismatch",
        "do not match",
        "invalid",
        "must be at least",
        "too many",
        "locked for",
        "please set",
        "please enter",
        "please choose",
        "cancelled",
        "canceled",
        "skipped",
        "denied",
        "deleted",
        "removed",
        "cleared",
        "disabled",
        "http "
    )
    return if (negativeKeywords.any { unquoted.contains(it) }) {
        LikkhoToastTone.NEGATIVE
    } else {
        LikkhoToastTone.POSITIVE
    }
}

/**
 * Floating Likkho Toast anchored at the bottom center of a root Box.
 * - Positive events render in Green (emerald accent + tinted surface + check badge).
 * - Negative / unwanted / destructive events render in Red (crimson accent + tinted surface + warning badge).
 */
@Composable
fun BoxScope.LikkhoFloatingToast(
    message: String?,
    tone: LikkhoToastTone? = null,
    bottomPadding: Dp = 18.dp,
    zIndex: Float = 90f,
    onDismiss: (() -> Unit)? = null
) {
    val colors = LikkhoTheme.colors
    var lastMessage by remember { mutableStateOf("") }
    var lastTone by remember { mutableStateOf(LikkhoToastTone.POSITIVE) }

    val isVisible = !message.isNullOrBlank()
    if (isVisible) {
        lastMessage = message!!.trim()
        lastTone = tone ?: inferToastTone(lastMessage)
    }

    val accentColor = when (lastTone) {
        LikkhoToastTone.POSITIVE -> colors.emerald
        LikkhoToastTone.NEGATIVE -> colors.crimson
    }
    val toastBg = lerp(
        start = colors.surface,
        stop = accentColor,
        fraction = if (colors.isDark) 0.20f else 0.12f
    )
    val badgeIcon = when (lastTone) {
        LikkhoToastTone.POSITIVE -> Icons.Outlined.Check
        LikkhoToastTone.NEGATIVE -> Icons.Outlined.WarningAmber
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .zIndex(zIndex)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = bottomPadding)
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 180.dp, max = 440.dp)
                .fillMaxWidth()
                .shadow(6.dp, RectangleShape)
                .background(toastBg)
                .border(1.25.dp, accentColor, RectangleShape)
                .let { mod ->
                    if (onDismiss != null) mod.clickable { onDismiss() } else mod
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = lastMessage,
                fontFamily = LikkhoFontFamilies.Sans,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                color = colors.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
