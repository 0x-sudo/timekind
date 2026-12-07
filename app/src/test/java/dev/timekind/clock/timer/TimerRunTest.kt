package dev.timekind.clock.timer

import org.junit.Test

class TimerRunTest {
    @Test
    fun validatesAndUpdatesCountdowns() {
        check(timerDuration("", "", "") == null)
        check(timerDuration("00", "00", "00") == null)
        check(timerDuration("01", "59", "60") == null)
        check(timerDuration("99", "59", "59") == 359_999_000L)
        check(timerDisplay(1L) == "0:01")
        check(timerDisplay(999L, roundUp = false) == "0:00")
        check(timerDisplay(3_601_000L) == "1:00:01")

        val preset = TimerPreset(30_000L, "Tea")
        val first = TimerRun("first", preset, TimerPhase.Ready, preset.duration, preset.duration).start(1_000L)
        val second = first.copy(id = "second").start(15_000L)
        check(first.id != second.id && first.time != second.time)
        check(first.after(TimerAction.Expire, 30_999L) == first)

        val paused = checkNotNull(first.after(TimerAction.Pause, 11_000L))
        check(paused.token != first.token && paused.id == first.id)
        check(paused.time == 20_000L && paused.remaining(900_000L) == 20_000L)
        check(paused.interrupt() == paused)
        val extended = checkNotNull(paused.after(TimerAction.AddMinute, 11_000L))
        check(extended.time == 80_000L && extended.total == 90_000L)
        val resumed = checkNotNull(extended.after(TimerAction.Resume, 700_000L))
        check(resumed.time == 780_000L && resumed.preset == preset)
        check(resumed.after(TimerAction.Pause, 780_000L) == resumed)

        val expired = checkNotNull(resumed.after(TimerAction.Expire, 785_000L))
        check(expired.phase == TimerPhase.Expired && expired.overtime(785_000L) == 5_000L)
        val extra = checkNotNull(expired.after(TimerAction.AddMinute, 785_000L))
        check(extra.time == 845_000L && extra.preset == preset)
        val expiredAgain = checkNotNull(extra.after(TimerAction.Expire, 845_000L))
        val repeated = checkNotNull(expiredAgain.after(TimerAction.Repeat, 850_000L))
        check(repeated.time == 880_000L && repeated.id == first.id && repeated.token != expiredAgain.token)
        val reset = checkNotNull(repeated.after(TimerAction.Reset, 855_000L))
        check(reset.phase == TimerPhase.Ready && reset.remaining(999_000L) == preset.duration)
        check(reset.after(TimerAction.Remove, 855_000L) == null)

        val interrupted = resumed.interrupt()
        check(interrupted.phase == TimerPhase.Interrupted && interrupted.time == preset.duration && interrupted.token != resumed.token)
        check(expired.interrupt().phase == TimerPhase.Interrupted)
        check(interrupted.after(TimerAction.Resume, 12_000L)?.time == 42_000L)
        println("Timer model checks passed")
    }
}
