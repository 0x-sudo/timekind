package dev.timekind.clock.timer

import java.util.UUID

internal const val TIMER_MINUTE_MS = 60_000L

internal data class TimerPreset(val duration: Long, val name: String) {
    val title: String get() = name.ifEmpty { "Timer" }
}

internal enum class TimerPhase { Running, Paused, Ready, Expired, Interrupted }
internal enum class TimerAction { Expire, Pause, Resume, Reset, AddMinute, Repeat, Remove }

internal data class TimerRun(
    val id: String,
    val preset: TimerPreset,
    val phase: TimerPhase,
    // A deadline for Running/Expired, or a saved remainder for all other phases.
    val time: Long,
    val total: Long,
    val token: String = UUID.randomUUID().toString(),
) {
    fun remaining(now: Long): Long = when (phase) {
        TimerPhase.Running -> (time - now).coerceAtLeast(0)
        TimerPhase.Expired -> 0
        else -> time
    }

    fun overtime(now: Long): Long = (now - time).coerceAtLeast(0)

    fun start(now: Long, duration: Long = preset.duration) =
        copy(phase = TimerPhase.Running, time = now + duration, total = duration)

    fun interrupt() = when (phase) {
        TimerPhase.Running, TimerPhase.Expired -> original(TimerPhase.Interrupted).withNewToken()
        else -> this
    }

    val canAddMinute: Boolean get() = when (phase) {
        TimerPhase.Running, TimerPhase.Paused, TimerPhase.Expired -> true
        else -> false
    }

    fun after(action: TimerAction, now: Long): TimerRun? {
        val updated = when (action) {
            TimerAction.Expire -> if (phase == TimerPhase.Running && now >= time) {
                copy(phase = TimerPhase.Expired)
            } else this
            TimerAction.Pause -> if (phase == TimerPhase.Running && now < time) {
                copy(phase = TimerPhase.Paused, time = remaining(now))
            } else this
            TimerAction.Resume -> when (phase) {
                TimerPhase.Paused -> copy(phase = TimerPhase.Running, time = now + time)
                TimerPhase.Ready, TimerPhase.Interrupted -> start(now)
                else -> this
            }
            TimerAction.Reset -> original(TimerPhase.Ready)
            TimerAction.AddMinute -> if (canAddMinute) {
                if (phase == TimerPhase.Expired) {
                    start(now, TIMER_MINUTE_MS)
                } else {
                    copy(time = time + TIMER_MINUTE_MS, total = total + TIMER_MINUTE_MS)
                }
            } else this
            TimerAction.Repeat -> if (phase == TimerPhase.Expired) start(now) else this
            TimerAction.Remove -> return null
        }
        return if (updated == this) this else updated.withNewToken()
    }

    private fun withNewToken() = copy(token = UUID.randomUUID().toString())

    private fun original(state: TimerPhase): TimerRun =
        copy(phase = state, time = preset.duration, total = preset.duration)
}

internal fun timerDuration(hours: String, minutes: String, seconds: String): Long? {
    val h = if (hours.isEmpty()) 0 else hours.toIntOrNull() ?: return null
    val m = if (minutes.isEmpty()) 0 else minutes.toIntOrNull() ?: return null
    val s = if (seconds.isEmpty()) 0 else seconds.toIntOrNull() ?: return null
    if (h !in 0..99 || m !in 0..59 || s !in 0..59) return null
    return ((h * 3600L + m * 60L + s) * 1_000).takeIf { it > 0 }
}

internal fun timerDisplay(ms: Long, roundUp: Boolean = true): String {
    val seconds = ms / 1_000 + if (roundUp && ms % 1_000 != 0L) 1 else 0
    val hours = seconds / 3_600
    val minutes = (seconds / 60) % 60
    val rest = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$rest" else "$minutes:$rest"
}
