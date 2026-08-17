package com.coursealbum.app.ui

import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

/** LocalDate（日历用）→ 当天 0 点毫秒（与 takenAt 对齐） */
fun dayMs(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** 时间线日期头：如「3月12日 周三」「今天 · 3月12日 周三」 */
fun formatDateHeader(dayMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = dayMs }
    val now = Calendar.getInstance()
    val isToday = cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    val sameYear = cal.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    val week = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[cal.get(Calendar.DAY_OF_WEEK) - 1]
    val md = "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
    val year = if (!sameYear) " ${cal.get(Calendar.YEAR)}年" else ""
    return (if (isToday) "今天 · " else "") + md + year + " $week"
}

/** 看图页完整日期：如「2025年3月12日 · 周三」 */
fun formatDateFull(dayMs: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = dayMs }
    val week = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[cal.get(Calendar.DAY_OF_WEEK) - 1]
    return "${cal.get(Calendar.YEAR)}年${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日 · $week"
}
