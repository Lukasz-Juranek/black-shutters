package com.lj.blackshutters

import java.time.LocalDate
import java.time.LocalDateTime

private val DayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
val DayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

fun shutterStatus(s: Shutter): String = when {
    !s.online -> "Offline"
    s.moving == "UP" -> "Opening… ${s.position ?: ""}%".replace(" %", "")
    s.moving == "DOWN" -> "Closing… ${s.position ?: ""}%".replace(" %", "")
    s.position == null -> "Position unknown"
    s.position >= 100 -> "Open"
    s.position <= 0 -> "Closed"
    else -> "${s.position}% open"
}

fun daysLabel(days: List<Int>): String {
    val d = days.distinct().sorted()
    return when {
        d.size == 7 -> "Every day"
        d == listOf(0, 1, 2, 3, 4) -> "Mon–Fri"
        d == listOf(5, 6) -> "Weekends"
        d.isEmpty() -> "Never"
        else -> d.joinToString(", ") { DayShort[it] }
    }
}

fun whenLabel(s: Schedule): String = when (s.trigger) {
    "sunrise", "sunset" -> {
        val name = if (s.trigger == "sunrise") "Sunrise" else "Sunset"
        when {
            s.offset > 0 -> "$name +${s.offset} min"
            s.offset < 0 -> "$name −${-s.offset} min"
            else -> name
        }
    }
    else -> s.time
}

fun actionLabel(s: Schedule) = when (s.action) {
    "close" -> "Close"
    "position" -> "Move to ${s.position}%"
    else -> "Open"
}

fun targetLabel(t: Target, config: Config?, shutters: List<Shutter>): String = when (t.type) {
    "zone" -> config?.zones?.firstOrNull { it.id == t.id }?.name ?: "Deleted zone"
    "shutter" -> shutters.firstOrNull { it.id == t.id }?.name ?: "Removed shutter"
    else -> "All shutters"
}

/** "2026-11-28T07:00" -> "Today 07:00" / "Tomorrow 07:00" / "Fri 07:00". */
fun nextLabel(at: String?): String? {
    if (at == null) return null
    return try {
        val t = LocalDateTime.parse(at)
        val today = LocalDate.now()
        val day = when (t.toLocalDate()) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> DayShort[t.dayOfWeek.value - 1]
        }
        "$day ${"%02d:%02d".format(t.hour, t.minute)}"
    } catch (_: Exception) {
        at
    }
}

fun logTime(t: String): String = try {
    val d = LocalDateTime.parse(t)
    val day = if (d.toLocalDate() == LocalDate.now()) "" else "${d.dayOfMonth}.${d.monthValue} "
    "$day${"%02d:%02d".format(d.hour, d.minute)}"
} catch (_: Exception) {
    t
}
