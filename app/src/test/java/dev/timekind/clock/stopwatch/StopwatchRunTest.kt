package dev.timekind.clock.stopwatch

import org.junit.Test

class StopwatchRunTest {
    @Test
    fun recordsRestoresAndFormatsLaps() {
        val started = StopwatchRun().start(100_000)
        val firstLap = started.lap(112_000)
        val secondLap = firstLap.lap(127_400)
        check(secondLap.marks == listOf(12_000L, 27_400L))
        check(secondLap.split(1) == 15_400L)

        val undone = secondLap.undo(130_000)
        check(undone.marks == firstLap.marks)
        check(undone.elapsedAt(131_000) == 31_000L)
        check(undone.unmarkedAt(31_000) == 19_000L)
        check(undone.lap(132_000).split(1) == 20_000L)

        val paused = undone.pause(140_000)
        check(paused.elapsedAt(200_000) == 40_000L)
        check(paused.undo(200_000) == paused && paused.lap(200_000) == paused)
        check(paused.restore(10, sameBoot = false) == paused)
        val resumed = paused.start(200_000)
        check(resumed.restore(205_000, sameBoot = true).elapsedAt(205_000) == 45_000L)

        val interrupted = secondLap.restore(500_000, sameBoot = false)
        check(interrupted.interrupted && !interrupted.running)
        check(interrupted.marks == secondLap.marks && interrupted.elapsedAt(500_000) == 27_400L)
        check(secondLap.restore(10, sameBoot = true) == interrupted)
        val restarted = interrupted.start(500_000)
        check(!restarted.interrupted && restarted.elapsedAt(501_000) == 28_400L)

        check(formatStopwatchTime(0) == "00:00:00.00")
        check(formatStopwatchTime(27_400) == "00:00:27.40")
        check(formatStopwatchTime(366_101_009) == "101:41:41.00")
        println("Stopwatch timing, lap, undo, restore, and formatting checks passed.")
    }
}
