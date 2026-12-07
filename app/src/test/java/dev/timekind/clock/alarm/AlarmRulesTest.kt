package dev.timekind.clock.alarm

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

import org.junit.Test

class AlarmRulesTest {
    @Test
    fun schedulesAndSkipsOccurrences() {
        val zone = ZoneId.of("America/New_York")
        fun instant(value: String) = Instant.parse(value).toEpochMilli()
        val monday = LocalDate.parse("2026-12-07")
        val morning = LocalTime.of(7, 30)
        val before = instant("2026-12-07T12:29:59Z")
        val repeat = WakeAlarm("weekdays", morning, monday, 31)
        val first = checkNotNull(repeat.next(before, zone))
        check(first == Occurrence(monday, instant("2026-12-07T12:30:00Z")))
        check(repeat.next(first.epoch, zone)?.date == monday.plusDays(1))
        check(repeat.copy(skipped = monday).next(before, zone)?.date == monday.plusDays(1))
        check(repeat.copy(skipped = monday).next(before, zone, ignoreSkip = true) == first)
        check(repeat.copy(skipped = null).next(before, zone) == first)
        check(repeat.copy(lastFired = monday).next(before, zone)?.date == monday.plusDays(1))
        check(repeat.copy(enabled = false).next(before, zone) == null)
        check(repeat.next(instant("2026-12-11T13:00:00Z"), zone)?.date == monday.plusWeeks(1))
        val once = repeat.copy(weekdays = 0)
        check(once.next(before, zone) == first)
        check(once.next(first.epoch, zone) == null)
        check(once.next(before, ZoneId.of("America/Los_Angeles"))?.epoch == instant("2026-12-07T15:30:00Z"))

        // A spring gap snaps to 03:00; a fall overlap uses the first 01:30.
        check(alarmEpoch(LocalDate.parse("2026-03-08"), LocalTime.of(2, 42), zone) ==
            instant("2026-03-08T07:00:00Z"))
        check(alarmEpoch(LocalDate.parse("2026-11-01"), LocalTime.of(1, 30), zone) ==
            instant("2026-11-01T05:30:00Z"))

        val pending = AlarmTicket("original", first.epoch)
        check(!pending.accepts(null, first.epoch))
        check(!pending.accepts("original", first.epoch - 1))
        check(pending.accepts("original", first.epoch))
        check(pending.accepts("original", first.epoch + ALARM_DELIVERY_WINDOW))
        check(!pending.accepts("original", first.epoch + ALARM_DELIVERY_WINDOW + 1))
        check(!pending.copy(token = "replacement").accepts("original", first.epoch))

        println("Alarm recurrence, skip/restore, DST, zone changes and stale tickets passed")
    }
}
