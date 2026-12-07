package dev.timekind.clock.alarm

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal const val ALARM_DELIVERY_WINDOW = 10 * 60_000L

internal data class WakeAlarm(
    val id: String,
    val time: LocalTime,
    val date: LocalDate,
    val weekdays: Int,
    val enabled: Boolean = true,
    val skipped: LocalDate? = null,
    val lastFired: LocalDate? = null,
) {
    val repeats: Boolean get() = weekdays != 0
}

internal data class Occurrence(val date: LocalDate, val epoch: Long)

internal fun alarmEpoch(date: LocalDate, time: LocalTime, zone: ZoneId): Long {
    val local = date.atTime(time)
    val rules = zone.rules
    val offsets = rules.getValidOffsets(local)
    return if (offsets.isEmpty()) {
        // Ring at the transition itself, even if the requested minute was deeper in the gap.
        checkNotNull(rules.getTransition(local)).instant.toEpochMilli()
    } else {
        local.toInstant(offsets.first()).toEpochMilli()
    }
}

internal fun WakeAlarm.next(after: Long, zone: ZoneId, ignoreSkip: Boolean = false): Occurrence? {
    if (!enabled) return null
    val today = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
    // One scheduled weekday can be skipped, and another may already have fired.
    val dates = if (repeats) (0L..21L).asSequence().map(today::plusDays) else sequenceOf(date)
    for (candidate in dates) {
        if (repeats && weekdays and (1 shl (candidate.dayOfWeek.value - 1)) == 0) continue
        if (candidate == lastFired || (!ignoreSkip && candidate == skipped)) continue
        val epoch = alarmEpoch(candidate, time, zone)
        if (epoch > after) return Occurrence(candidate, epoch)
    }
    return null
}

internal data class AlarmTicket(val token: String, val epoch: Long) {
    fun accepts(received: String?, now: Long): Boolean =
        token == received && now >= epoch && now - epoch <= ALARM_DELIVERY_WINDOW
}
