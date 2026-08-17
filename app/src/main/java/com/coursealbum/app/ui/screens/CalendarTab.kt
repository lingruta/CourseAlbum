package com.coursealbum.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.coursealbum.app.data.PhotoEntity
import com.coursealbum.app.ui.AppViewModel
import com.coursealbum.app.ui.components.PhotoThumb
import com.coursealbum.app.ui.dayMs
import com.coursealbum.app.ui.formatDateHeader
import com.kizitonwose.calendar.compose.VerticalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.CalendarDay
import com.kizitonwose.calendar.core.DayPosition
import com.kizitonwose.calendar.core.OutDateStyle
import com.kizitonwose.calendar.core.daysOfWeek
import com.kizitonwose.calendar.core.firstDayOfWeekFromLocale
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val weekdayLabels = mapOf(
    DayOfWeek.MONDAY to "一",
    DayOfWeek.TUESDAY to "二",
    DayOfWeek.WEDNESDAY to "三",
    DayOfWeek.THURSDAY to "四",
    DayOfWeek.FRIDAY to "五",
    DayOfWeek.SATURDAY to "六",
    DayOfWeek.SUNDAY to "日",
)

/**
 * 日历视图：有照片的日期高亮并显示圆点标记，无照片的日期为灰色；
 * 点击日期可在下方查看当天照片。
 *
 * 注意：VerticalCalendar 内部是 LazyColumn（惰性滚动列表），
 * 因此本页不能再用外层 verticalScroll 包裹（嵌套无限高度会崩溃）。
 * 布局为：固定头部 + 固定高度日历 + 下方照片面板独立滚动。
 */
@Composable
fun CalendarTab(
    photos: List<PhotoEntity>,
    courseColor: Color,
    vm: AppViewModel,
) {
    val photosByDay = remember(photos) { photos.groupBy { it.takenAt } }
    // 照片 id → 在列表中的索引（避免点击/重组时反复 indexOfFirst）
    val photoIndex = remember(photos) { photos.withIndex().associate { it.value.id to it.index } }
    val today = remember { LocalDate.now() }
    var selectedDay by remember { mutableStateOf<LocalDate?>(today) }
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    val scope = rememberCoroutineScope()

    val startMonth = YearMonth.now().minusMonths(36)
    val endMonth = YearMonth.now().plusMonths(12)
    val state = rememberCalendarState(
        startMonth = startMonth,
        endMonth = endMonth,
        firstVisibleMonth = YearMonth.now(),
        firstDayOfWeek = firstDayOfWeekFromLocale(),
        // EndOfGrid：每月固定 6 行，与下方固定高度一致
        outDateStyle = OutDateStyle.EndOfGrid,
    )

    // 日期格子尺寸 = 日历宽度（屏宽 - 左右内边距）÷ 7，日历固定 6 行高度
    val cellSizeDp = ((LocalConfiguration.current.screenWidthDp - 24) / 7f).dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 月份导航
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                val new = displayedMonth.minusMonths(1).coerceAtLeast(startMonth)
                if (new != displayedMonth) {
                    scope.launch { state.scrollToMonth(new) }
                    displayedMonth = new
                }
            }) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上个月",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${displayedMonth.year}年${displayedMonth.monthValue}月",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                val new = displayedMonth.plusMonths(1).coerceAtMost(endMonth)
                if (new != displayedMonth) {
                    scope.launch { state.scrollToMonth(new) }
                    displayedMonth = new
                }
            }) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下个月",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(4.dp))
            TextButton(
                onClick = {
                    scope.launch { state.scrollToMonth(YearMonth.now()) }
                    displayedMonth = YearMonth.now()
                    selectedDay = today
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            ) {
                Text("今天", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        // 星期表头
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            daysOfWeek().forEach { dow ->
                Text(
                    text = weekdayLabels[dow] ?: "",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 日历本体：固定高度（6 行），避免滚动嵌套
        VerticalCalendar(
            modifier = Modifier
                .fillMaxWidth()
                .height(cellSizeDp * 6),
            state = state,
            userScrollEnabled = false,
            dayContent = { day ->
                DayCell(
                    day = day,
                    hasPhotos = photosByDay.containsKey(dayMs(day.date)),
                    courseColor = courseColor,
                    today = today,
                    selected = day.date == selectedDay,
                    onSelect = { selectedDay = it },
                )
            },
        )

        // 选中日期的照片面板：剩余空间内独立滚动
        selectedDay?.let { day ->
            val list = photosByDay[dayMs(day)] ?: emptyList()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 12.dp, bottom = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(courseColor),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDateHeader(dayMs(day)),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (list.isEmpty()) {
                    Text(
                        text = "这一天没有照片",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 14.dp),
                    )
                } else {
                    list.chunked(3).forEach { chunk ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            chunk.forEach { photo ->
                                val index = photoIndex[photo.id] ?: -1
                                if (index >= 0) {
                                    PhotoThumb(
                                        photo = photo,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f),
                                        onClick = { vm.openViewer(photos, index) },
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                            repeat(3 - chunk.size) {
                                Spacer(Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: CalendarDay,
    hasPhotos: Boolean,
    courseColor: Color,
    today: LocalDate,
    selected: Boolean,
    onSelect: (LocalDate) -> Unit,
) {
    val inMonth = day.position == DayPosition.MonthDate
    val isToday = day.date == today
    val textColor = when {
        !inMonth -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
        selected -> Color.White
        isToday -> courseColor
        hasPhotos -> MaterialTheme.colorScheme.onBackground
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f) // 无内容：灰色
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (selected) courseColor else Color.Transparent)
            .clickable(enabled = inMonth) { onSelect(day.date) },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${day.date.dayOfMonth}",
                fontSize = 15.sp,
                fontWeight = if (selected || isToday || hasPhotos) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor,
            )
            Spacer(Modifier.height(2.dp))
            if (hasPhotos) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(2) {
                        Box(
                            Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (selected) Color.White else courseColor),
                        )
                    }
                }
            } else {
                Box(Modifier.height(4.dp))
            }
        }
    }
}
