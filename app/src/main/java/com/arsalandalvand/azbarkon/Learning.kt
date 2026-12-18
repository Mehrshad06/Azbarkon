package com.arsalandalvand.azbarkon

import java.util.Calendar

fun String.searchKey(): String = replace('ي', 'ی').replace('ك', 'ک')
    .filterNot { it.isWhitespace() || it == '\u200c' || it in '\u064b'..'\u065f' || it in "،؛؟!.,ـ" }

internal fun String.asciiDigits() = map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")

internal fun String.minutes(): Int? {
    val parts = asciiDigits().split(':')
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val m = parts[1].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    return h * 60 + m
}

internal fun String.dayKey(): Int? {
    val parts = asciiDigits().split('/')
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull()?.takeIf { it in 1..9999 } ?: return null
    val m = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    val d = parts[2].toIntOrNull()?.takeIf { it in 1..(if (m <= 6) 31 else 30) } ?: return null
    return y * 10000 + m * 100 + d
}

internal fun Beyt.scheduled(day: Int, weekday: Int, minute: Int? = null): Boolean {
    if (sh == "0") return false
    when (kind) {
        1 -> Unit
        2 -> return weekDays.getOrNull(weekday) == '1'
        3 -> return startD.dayKey()?.rem(100) == day % 100
        4 -> if (day !in (startD.dayKey() ?: return false)..(endD.dayKey() ?: return false)) return false
        else -> return false
    }
    if (minute == null) return true
    val from = startT.minutes() ?: return false
    val to = endT.minutes() ?: return false
    return if (from <= to) minute in from..to else minute >= from || minute <= to
}

internal fun localDay(now: Calendar = Calendar.getInstance()): Long =
    (now.timeInMillis + now.timeZone.getOffset(now.timeInMillis)) / 86_400_000L

internal data class Step(val box: Int, val due: Long)

internal fun advance(box: Int, correct: Boolean, today: Long): Step {
    val next = if (correct) (box + 1).coerceIn(1, 5) else 0
    return Step(next, today + intArrayOf(1, 2, 4, 8, 16, 32)[next])
}
