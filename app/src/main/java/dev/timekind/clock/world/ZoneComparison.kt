package dev.timekind.clock.world

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

internal data class ZoneMatch(
    val sourceOffset: ZoneOffset,
    val destination: ZonedDateTime,
    val dayShift: Long,
    val destinationOccurrence: Int?
)

internal data class ZoneComparison(
    val firstValidTime: LocalDateTime?,
    val matches: List<ZoneMatch>
)

internal fun compareZones(local: LocalDateTime, source: ZoneId, target: ZoneId): ZoneComparison {
    val rules = source.rules
    val offsets = rules.getValidOffsets(local)
    if (offsets.isEmpty()) {
        return ZoneComparison(rules.getTransition(local).dateTimeAfter, emptyList())
    }
    val matches = offsets.map { offset ->
        val destination = local.toInstant(offset).atZone(target)
        val targetOffsets = target.rules.getValidOffsets(destination.toLocalDateTime())
        ZoneMatch(
            sourceOffset = offset,
            destination = destination,
            dayShift = ChronoUnit.DAYS.between(local.toLocalDate(), destination.toLocalDate()),
            destinationOccurrence = if (targetOffsets.size > 1) {
                targetOffsets.indexOf(destination.offset) + 1
            } else {
                null
            }
        )
    }
    return ZoneComparison(null, matches)
}
