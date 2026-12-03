package com.likkho.diary.nativeapp.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.nativeapp.ui.theme.LikkhoFontFamilies
import com.likkho.diary.nativeapp.ui.theme.LikkhoTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val WEEKDAY_HEADERS = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
private val PICKER_YEARS = (1950..2099).toList()
private val QUICK_MINUTES = listOf(0, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55)

private enum class TimeEditSegment {
    HOUR,
    MINUTE
}

private fun normalizeLocalMidnight(epochMs: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = epochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun dayMidnightOf(year: Int, month: Int, dayOfMonth: Int): Long {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
        val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
        set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDay))
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun isDateAllowed(dayMid: Long, minDayMid: Long?, maxDayMid: Long?): Boolean {
    if (minDayMid != null && dayMid < minDayMid) return false
    if (maxDayMid != null && dayMid > maxDayMid) return false
    return true
}

/**
 * Custom editorial Calendar Date Picker styled 1:1 with Likkho's hairline design language.
 * Replaces all system `android.app.DatePickerDialog` instances.
 */
@Composable
fun LikkhoDatePickerDialog(
    initialYear: Int,
    initialMonth: Int,
    initialDayOfMonth: Int,
    title: String = "Select Date",
    subtitle: String? = null,
    confirmText: String = "Set Date",
    minDateMs: Long? = null,
    maxDateMs: Long? = null,
    scrimColor: Color = Color.Black.copy(alpha = 0.54f),
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int, dayOfMonth: Int) -> Unit
) {
    val colors = LikkhoTheme.colors
    val normMinMid = remember(minDateMs) { minDateMs?.let(::normalizeLocalMidnight) }
    val normMaxMid = remember(maxDateMs) { maxDateMs?.let(::normalizeLocalMidnight) }

    val clampedInitialCal = remember(initialYear, initialMonth, initialDayOfMonth, normMinMid, normMaxMid) {
        var ms = dayMidnightOf(initialYear, initialMonth, initialDayOfMonth)
        if (normMinMid != null && ms < normMinMid) ms = normMinMid
        if (normMaxMid != null && ms > normMaxMid) ms = normMaxMid
        Calendar.getInstance().apply { timeInMillis = ms }
    }

    var selectedYear by remember(clampedInitialCal) {
        mutableIntStateOf(clampedInitialCal.get(Calendar.YEAR))
    }
    var selectedMonth by remember(clampedInitialCal) {
        mutableIntStateOf(clampedInitialCal.get(Calendar.MONTH))
    }
    var selectedDay by remember(clampedInitialCal) {
        mutableIntStateOf(clampedInitialCal.get(Calendar.DAY_OF_MONTH))
    }

    var viewedYear by remember(clampedInitialCal) {
        mutableIntStateOf(clampedInitialCal.get(Calendar.YEAR))
    }
    var viewedMonth by remember(clampedInitialCal) {
        mutableIntStateOf(clampedInitialCal.get(Calendar.MONTH))
    }
    var showYearSelector by remember { mutableStateOf(false) }

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
    val todayMid = remember { normalizeLocalMidnight(System.currentTimeMillis()) }
    val isTodayAllowed = remember(todayMid, normMinMid, normMaxMid) {
        isDateAllowed(todayMid, normMinMid, normMaxMid)
    }

    val selectedPreviewText = remember(selectedYear, selectedMonth, selectedDay) {
        val ms = dayMidnightOf(selectedYear, selectedMonth, selectedDay)
        SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).format(Date(ms)).uppercase(Locale.ENGLISH)
    }

    val monthTitle = remember(viewedYear, viewedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
    }

    val (firstDayOffset, daysInMonth) = remember(viewedYear, viewedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        (cal.get(Calendar.DAY_OF_WEEK) - 1) to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun stepMonth(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, viewedYear)
            set(Calendar.MONTH, viewedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        viewedYear = cal.get(Calendar.YEAR).coerceIn(PICKER_YEARS.first(), PICKER_YEARS.last())
        viewedMonth = cal.get(Calendar.MONTH)
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle ?: selectedPreviewText,
        subtitleFontFamily = LikkhoTheme.dateTimeFont,
        leadingIcon = Icons.Outlined.CalendarToday,
        maxWidth = 400.dp,
        zIndex = 130f,
        scrimColor = scrimColor,
        footer = {
            if (isTodayAllowed) {
                LikkhoDialogOutlineButton(
                    text = "Today",
                    onClick = {
                        selectedYear = todayYear
                        selectedMonth = todayMonth
                        selectedDay = todayDay
                        viewedYear = todayYear
                        viewedMonth = todayMonth
                        showYearSelector = false
                    }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = confirmText,
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = dayMidnightOf(selectedYear, selectedMonth, selectedDay)
                    }
                    onConfirm(
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                }
            )
        }
    ) {
        // Selected Date Readout Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SELECTED",
                fontFamily = LikkhoFontFamilies.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = colors.muted
            )
            Text(
                text = selectedPreviewText,
                style = TextStyle(
                    fontFamily = LikkhoTheme.dateTimeFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = colors.accent,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        // Month & Year Header Navigation (fixed horizontal geometry so arrows never shift)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable {
                        if (showYearSelector) {
                            viewedYear = (viewedYear - 1).coerceIn(PICKER_YEARS.first(), PICKER_YEARS.last())
                        } else {
                            stepMonth(-1)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "Previous month",
                    tint = colors.text,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .background(
                        if (showYearSelector) colors.accent.copy(alpha = 0.12f) else colors.surface
                    )
                    .border(
                        LikkhoHairlineBorder,
                        if (showYearSelector) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { showYearSelector = !showYearSelector }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (showYearSelector) "$viewedYear" else monthTitle,
                    fontFamily = LikkhoFontFamilies.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (showYearSelector) colors.accent else colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (showYearSelector) {
                        Icons.Outlined.KeyboardArrowUp
                    } else {
                        Icons.Outlined.KeyboardArrowDown
                    },
                    contentDescription = "Choose year",
                    tint = if (showYearSelector) colors.accent else colors.muted,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colors.surface)
                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                    .clickable {
                        if (showYearSelector) {
                            viewedYear = (viewedYear + 1).coerceIn(PICKER_YEARS.first(), PICKER_YEARS.last())
                        } else {
                            stepMonth(1)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Next month",
                    tint = colors.text,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Fixed-height calendar & year-dropdown container so arrows & header never shift vertically
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(272.dp)
        ) {
            if (showYearSelector) {
                val yearGridState = rememberLazyGridState()
                LaunchedEffect(Unit) {
                    val idx = PICKER_YEARS.indexOf(viewedYear).coerceAtLeast(0)
                    yearGridState.scrollToItem((idx - 4).coerceAtLeast(0))
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    state = yearGridState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(PICKER_YEARS) { yr ->
                        val isSelectedYear = yr == viewedYear
                        val isCurrentYear = yr == todayYear
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .background(
                                    when {
                                        isSelectedYear -> colors.accent
                                        isCurrentYear -> colors.surface
                                        else -> colors.bg
                                    }
                                )
                                .border(
                                    LikkhoHairlineBorder,
                                    when {
                                        isSelectedYear -> colors.accent
                                        isCurrentYear -> colors.accent.copy(alpha = 0.7f)
                                        else -> colors.border
                                    },
                                    RectangleShape
                                )
                                .clickable {
                                    viewedYear = yr
                                    showYearSelector = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = yr.toString(),
                                style = TextStyle(
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = if (isSelectedYear || isCurrentYear) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = when {
                                        isSelectedYear -> Color.White
                                        isCurrentYear -> colors.accent
                                        else -> colors.text
                                    },
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Weekday Headers
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WEEKDAY_HEADERS.forEach { dayName ->
                            Text(
                                text = dayName,
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Fixed 6-row Month Day Cells Grid (consistent height across 4/5/6-week months)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (rowIdx in 0 until 6) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (colIdx in 0..6) {
                                    val cellIdx = rowIdx * 7 + colIdx
                                    val dayNum = cellIdx - firstDayOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val cellMid = dayMidnightOf(viewedYear, viewedMonth, dayNum)
                                        val isAllowed = isDateAllowed(cellMid, normMinMid, normMaxMid)
                                        val isSelected = viewedYear == selectedYear &&
                                            viewedMonth == selectedMonth &&
                                            dayNum == selectedDay
                                        val isToday = viewedYear == todayYear &&
                                            viewedMonth == todayMonth &&
                                            dayNum == todayDay

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .alpha(if (isAllowed) 1f else 0.28f)
                                                .background(
                                                    when {
                                                        isSelected -> colors.accent
                                                        isToday -> colors.surface
                                                        else -> colors.bg
                                                    }
                                                )
                                                .border(
                                                    LikkhoHairlineBorder,
                                                    when {
                                                        isSelected -> colors.accent
                                                        isToday -> colors.accent
                                                        else -> colors.hairline
                                                    },
                                                    RectangleShape
                                                )
                                                .clickable(enabled = isAllowed) {
                                                    selectedYear = viewedYear
                                                    selectedMonth = viewedMonth
                                                    selectedDay = dayNum
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = TextStyle(
                                                    fontFamily = LikkhoFontFamilies.Mono,
                                                    fontWeight = when {
                                                        isSelected || isToday -> FontWeight.Bold
                                                        else -> FontWeight.Medium
                                                    },
                                                    fontSize = 12.sp,
                                                    color = when {
                                                        isSelected -> Color.White
                                                        isToday -> colors.accent
                                                        else -> colors.text
                                                    },
                                                    fontFeatureSettings = "tnum"
                                                )
                                            )
                                        }
                                    } else {
                                        Spacer(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom editorial Digital Clock Time Picker styled 1:1 with Likkho's hairline design language.
 * Replaces all system `android.app.TimePickerDialog` instances.
 */
@Composable
fun LikkhoTimePickerDialog(
    initialHour24: Int,
    initialMinute: Int,
    title: String = "Select Time",
    subtitle: String? = null,
    confirmText: String = "Set Time",
    is24Hour: Boolean = DateFormat.is24HourFormat(LocalContext.current),
    scrimColor: Color = Color.Black.copy(alpha = 0.54f),
    onDismiss: () -> Unit,
    onConfirm: (hour24: Int, minute: Int) -> Unit
) {
    val colors = LikkhoTheme.colors
    var hour24 by remember(initialHour24) { mutableIntStateOf(initialHour24.coerceIn(0, 23)) }
    var minute by remember(initialMinute) { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    var editingSegment by remember { mutableStateOf(TimeEditSegment.HOUR) }

    val isPm = hour24 >= 12
    val displayHour = if (is24Hour) {
        hour24
    } else {
        (hour24 % 12).let { if (it == 0) 12 else it }
    }

    val previewFormatted = remember(hour24, minute, is24Hour) {
        val hStr = displayHour.toString().padStart(2, '0')
        val mStr = minute.toString().padStart(2, '0')
        if (is24Hour) "$hStr:$mStr" else "$hStr:$mStr ${if (isPm) "PM" else "AM"}"
    }

    LikkhoHairlineDialog(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle ?: previewFormatted,
        subtitleFontFamily = LikkhoTheme.dateTimeFont,
        leadingIcon = Icons.Outlined.Schedule,
        maxWidth = 390.dp,
        zIndex = 130f,
        scrimColor = scrimColor,
        footer = {
            LikkhoDialogOutlineButton(
                text = "Now",
                onClick = {
                    val nowCal = Calendar.getInstance()
                    hour24 = nowCal.get(Calendar.HOUR_OF_DAY)
                    minute = nowCal.get(Calendar.MINUTE)
                }
            )
            Spacer(modifier = Modifier.weight(1f))
            LikkhoDialogOutlineButton(
                text = "Cancel",
                onClick = onDismiss
            )
            Spacer(modifier = Modifier.width(8.dp))
            LikkhoDialogPrimaryButton(
                text = confirmText,
                onClick = { onConfirm(hour24, minute) }
            )
        }
    ) {
        // Large Editorial Digital Clock Readout (tap Hour or Minute counter box directly) + AM/PM
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp)
                    .background(
                        if (editingSegment == TimeEditSegment.HOUR) {
                            colors.accent.copy(alpha = 0.12f)
                        } else {
                            colors.surface
                        }
                    )
                    .border(
                        if (editingSegment == TimeEditSegment.HOUR) 1.5.dp else LikkhoHairlineBorder,
                        if (editingSegment == TimeEditSegment.HOUR) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { editingSegment = TimeEditSegment.HOUR },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = displayHour.toString().padStart(2, '0'),
                        style = TextStyle(
                            fontFamily = LikkhoTheme.dateTimeFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 27.sp,
                            color = if (editingSegment == TimeEditSegment.HOUR) colors.accent else colors.text,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = "HOUR",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp,
                        color = if (editingSegment == TimeEditSegment.HOUR) colors.accent else colors.muted
                    )
                }
            }

            Text(
                text = ":",
                style = TextStyle(
                    fontFamily = LikkhoTheme.dateTimeFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = colors.muted
                )
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp)
                    .background(
                        if (editingSegment == TimeEditSegment.MINUTE) {
                            colors.accent.copy(alpha = 0.12f)
                        } else {
                            colors.surface
                        }
                    )
                    .border(
                        if (editingSegment == TimeEditSegment.MINUTE) 1.5.dp else LikkhoHairlineBorder,
                        if (editingSegment == TimeEditSegment.MINUTE) colors.accent else colors.border,
                        RectangleShape
                    )
                    .clickable { editingSegment = TimeEditSegment.MINUTE },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = minute.toString().padStart(2, '0'),
                        style = TextStyle(
                            fontFamily = LikkhoTheme.dateTimeFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 27.sp,
                            color = if (editingSegment == TimeEditSegment.MINUTE) colors.accent else colors.text,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    Text(
                        text = "MIN",
                        fontFamily = LikkhoFontFamilies.Mono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp,
                        color = if (editingSegment == TimeEditSegment.MINUTE) colors.accent else colors.muted
                    )
                }
            }

            if (!is24Hour) {
                Column(
                    modifier = Modifier.width(56.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to "AM", true to "PM").forEach { (targetPm, label) ->
                        val active = isPm == targetPm
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .background(if (active) colors.accent else colors.surface)
                                .border(
                                    LikkhoHairlineBorder,
                                    if (active) colors.accent else colors.border,
                                    RectangleShape
                                )
                                .clickable {
                                    if (targetPm && hour24 < 12) {
                                        hour24 += 12
                                    } else if (!targetPm && hour24 >= 12) {
                                        hour24 -= 12
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontFamily = LikkhoFontFamilies.Mono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (active) Color.White else colors.text
                            )
                        }
                    }
                }
            }
        }

        // Fixed-height Hour/Minute selector container so switching between Hour and Minute never shifts UI
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            if (editingSegment == TimeEditSegment.HOUR) {
                if (is24Hour) {
                    val rows24 = remember { (0..23).chunked(6) }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        rows24.forEach { rowHours ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowHours.forEach { hr ->
                                    val selected = hr == hour24
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(if (selected) colors.accent else colors.surface)
                                            .border(
                                                LikkhoHairlineBorder,
                                                if (selected) colors.accent else colors.border,
                                                RectangleShape
                                            )
                                            .clickable {
                                                hour24 = hr
                                                editingSegment = TimeEditSegment.MINUTE
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = hr.toString().padStart(2, '0'),
                                            style = TextStyle(
                                                fontFamily = LikkhoFontFamilies.Mono,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp,
                                                color = if (selected) Color.White else colors.text,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val rows12 = remember { (1..12).chunked(4) }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rows12.forEach { rowHours ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                rowHours.forEach { hr12 ->
                                    val selected = displayHour == hr12
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(if (selected) colors.accent else colors.surface)
                                            .border(
                                                LikkhoHairlineBorder,
                                                if (selected) colors.accent else colors.border,
                                                RectangleShape
                                            )
                                            .clickable {
                                                val h12Mod = if (hr12 == 12) 0 else hr12
                                                hour24 = if (isPm) h12Mod + 12 else h12Mod
                                                editingSegment = TimeEditSegment.MINUTE
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = hr12.toString().padStart(2, '0'),
                                            style = TextStyle(
                                                fontFamily = LikkhoFontFamilies.Mono,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 14.sp,
                                                color = if (selected) Color.White else colors.text,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val minuteRows = remember { QUICK_MINUTES.chunked(4) }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    minuteRows.forEach { rowMins ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            rowMins.forEach { m ->
                                val selected = minute == m
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(if (selected) colors.accent else colors.surface)
                                        .border(
                                            LikkhoHairlineBorder,
                                            if (selected) colors.accent else colors.border,
                                            RectangleShape
                                        )
                                        .clickable { minute = m },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = m.toString().padStart(2, '0'),
                                        style = TextStyle(
                                            fontFamily = LikkhoFontFamilies.Mono,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = if (selected) Color.White else colors.text,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Exact Minute Stepper Bar (-5m / -1m / :MM / +1m / +5m)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(-5 to "-5m", -1 to "-1m").forEach { (delta, label) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(colors.bg)
                                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                    .clickable { minute = (minute + delta + 60) % 60 },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = colors.text
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                                .background(colors.surface)
                                .border(LikkhoHairlineBorder, colors.accent, RectangleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ":${minute.toString().padStart(2, '0')}",
                                style = TextStyle(
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = colors.accent,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                        listOf(1 to "+1m", 5 to "+5m").forEach { (delta, label) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(colors.bg)
                                    .border(LikkhoHairlineBorder, colors.border, RectangleShape)
                                    .clickable { minute = (minute + delta + 60) % 60 },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = LikkhoFontFamilies.Mono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = colors.text
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
