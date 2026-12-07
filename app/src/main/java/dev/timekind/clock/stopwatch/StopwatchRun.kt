package dev.timekind.clock.stopwatch

internal data class StopwatchRun(
    val checkpoint: Long = 0,
    val runningSince: Long? = null,
    val marks: List<Long> = emptyList(),
    val interrupted: Boolean = false,
) {
    val running: Boolean get() = runningSince != null
    val hasResult: Boolean get() = checkpoint > 0 || marks.isNotEmpty() || interrupted

    fun elapsedAt(now: Long): Long =
        checkpoint + (runningSince?.let { (now - it).coerceAtLeast(0) } ?: 0)

    fun unmarkedAt(elapsed: Long): Long = elapsed - (marks.lastOrNull() ?: 0)

    fun split(index: Int): Long = marks[index] - (marks.getOrNull(index - 1) ?: 0)

    fun start(now: Long): StopwatchRun =
        if (running) this else copy(runningSince = now, interrupted = false)

    fun pause(now: Long): StopwatchRun = copy(checkpoint = elapsedAt(now), runningSince = null)

    fun lap(now: Long): StopwatchRun {
        if (!running) return this
        val total = elapsedAt(now)
        return copy(checkpoint = total, runningSince = now, marks = marks + total)
    }

    fun undo(now: Long): StopwatchRun {
        if (!running || marks.isEmpty()) return this
        return copy(checkpoint = elapsedAt(now), runningSince = now, marks = marks.dropLast(1))
    }

    fun restore(now: Long, sameBoot: Boolean): StopwatchRun {
        val anchor = runningSince ?: return this
        if (sameBoot && anchor <= now) return this
        return copy(runningSince = null, interrupted = true)
    }
}

internal fun formatStopwatchTime(millis: Long): String {
    val hours = (millis / 3_600_000).toString().padStart(2, '0')
    val minutes = ((millis / 60_000) % 60).toString().padStart(2, '0')
    val seconds = ((millis / 1_000) % 60).toString().padStart(2, '0')
    val hundredths = ((millis / 10) % 100).toString().padStart(2, '0')
    return "$hours:$minutes:$seconds.$hundredths"
}