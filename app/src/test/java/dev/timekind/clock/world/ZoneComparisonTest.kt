package dev.timekind.clock.world

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

import org.junit.Test

class ZoneComparisonTest {
    @Test
    fun comparesZonesAcrossClockChanges() {
        val newYork = ZoneId.of("America/New_York")
        val utc = ZoneOffset.UTC
        val gap = compareZones(LocalDateTime.parse("2025-03-09T02:30"), newYork, utc)
        check(gap.matches.isEmpty())
        check(gap.firstValidTime == LocalDateTime.parse("2025-03-09T03:00"))

        val overlap = compareZones(LocalDateTime.parse("2025-11-02T01:30"), newYork, utc)
        check(overlap.firstValidTime == null)
        check(overlap.matches.map { it.sourceOffset.id } == listOf("-04:00", "-05:00"))
        check(overlap.matches.map { it.destination.hour } == listOf(5, 6))
        check(overlap.matches.all { it.dayShift == 0L })
        overlap.matches.forEachIndexed { index, match ->
            val converted = compareZones(match.destination.toLocalDateTime(), utc, newYork).matches.single()
            check(converted.destinationOccurrence == index + 1)
            check(converted.destination.offset == match.sourceOffset)
        }

        val lordHowe = ZoneId.of("Australia/Lord_Howe")
        val halfHourGap = compareZones(LocalDateTime.parse("2025-10-05T02:15"), lordHowe, utc)
        check(halfHourGap.matches.isEmpty())
        check(halfHourGap.firstValidTime == LocalDateTime.parse("2025-10-05T02:30"))

        val pagoPago = ZoneId.of("Pacific/Pago_Pago")
        val kiritimati = ZoneId.of("Pacific/Kiritimati")
        val sourceTime = LocalDateTime.parse("2025-12-31T23:30")
        val east = compareZones(sourceTime, pagoPago, kiritimati).matches.single()
        check(east.destination.toLocalDateTime() == LocalDateTime.parse("2026-01-02T00:30"))
        check(east.dayShift == 2L)
        val west = compareZones(east.destination.toLocalDateTime(), kiritimati, pagoPago).matches.single()
        check(west.destination.toLocalDateTime() == sourceTime && west.dayShift == -2L)

        val apia = ZoneId.of("Pacific/Apia")
        val skippedDay = compareZones(LocalDateTime.parse("2011-12-30T14:00"), apia, utc)
        check(skippedDay.matches.isEmpty())
        check(skippedDay.firstValidTime == LocalDateTime.parse("2011-12-31T00:00"))

        println("Zone comparison checks passed")
    }
}
