package dev.timekind.clock.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import dev.timekind.clock.MainActivity
import dev.timekind.clock.R

internal data class TimerDelivery(
    val exact: Boolean,
    val notifications: Boolean,
    val alertImportance: Int,
    val alertsSilent: Boolean,
)

internal class TimerAlerts(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    init {
        notifications.createNotificationChannel(
            NotificationChannel(ACTIVE_CHANNEL, "Active timers", NotificationManager.IMPORTANCE_LOW),
        )
        notifications.createNotificationChannel(
            NotificationChannel(EXPIRED_CHANNEL, "Timer alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
                enableVibration(true)
            },
        )
    }

    fun status(): TimerDelivery {
        val channel = notifications.getNotificationChannel(EXPIRED_CHANNEL)
        val importance = channel?.importance ?: NotificationManager.IMPORTANCE_NONE
        return TimerDelivery(
            exact = canScheduleExactly(),
            notifications = notifications.areNotificationsEnabled(),
            alertImportance = importance,
            alertsSilent = channel != null && (
                importance < NotificationManager.IMPORTANCE_DEFAULT || (channel.sound == null && !channel.shouldVibrate())
            ),
        )
    }

    private fun canScheduleExactly() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    fun schedule(timer: TimerRun) {
        val primary = broadcast(timer, TimerAction.Expire.name)
        if (canScheduleExactly()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, timer.time, primary)
                // Android cancels exact alarms when special access is revoked. Keep a separate fallback.
                alarms.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP, timer.time + TIMER_MINUTE_MS,
                    broadcast(timer, BACKUP_EXPIRY),
                )
                return
            } catch (_: SecurityException) {
                // Access can change between the check and the request.
            }
        }
        cancelAlarm(timer, BACKUP_EXPIRY)
        alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, timer.time, primary)
    }

    fun cancel(timer: TimerRun) {
        cancelSchedule(timer)
        cancelNotification(timer)
    }

    fun cancelSchedule(timer: TimerRun) {
        cancelAlarm(timer, TimerAction.Expire.name)
        cancelAlarm(timer, BACKUP_EXPIRY)
    }

    private fun cancelAlarm(timer: TimerRun, command: String) {
        PendingIntent.getBroadcast(
            context, 0, commandIntent(timer, command), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }

    fun cancelNotification(timer: TimerRun) {
        notifications.cancel(timer.id, NOTIFICATION_ID)
    }

    fun show(timer: TimerRun) {
        if (!notifications.areNotificationsEnabled()) return
        val now = SystemClock.elapsedRealtime()
        val expired = timer.phase == TimerPhase.Expired
        val builder = Notification.Builder(context, if (expired) EXPIRED_CHANNEL else ACTIVE_CHANNEL)
            .setSmallIcon(R.drawable.notification_timer)
            .setContentTitle(timer.preset.title)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openTimer(timer))
            .setOngoing(timer.phase == TimerPhase.Running || timer.phase == TimerPhase.Paused)
            .setShowWhen(false)
            .setOnlyAlertOnce(!expired)
            .setCategory(if (expired) Notification.CATEGORY_ALARM else Notification.CATEGORY_PROGRESS)

        val controls = when (timer.phase) {
            TimerPhase.Running -> {
                builder.setWhen(System.currentTimeMillis() + timer.remaining(now))
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                listOf(TimerAction.Pause to "Pause", TimerAction.Reset to "Reset")
            }
            TimerPhase.Paused -> {
                builder.setContentText("Paused at ${timerDisplay(timer.remaining(now))}")
                listOf(TimerAction.Resume to "Resume", TimerAction.Reset to "Reset")
            }
            TimerPhase.Expired -> {
                builder.setContentText("Time is up")
                listOf(TimerAction.Repeat to "Repeat", TimerAction.Reset to "Reset")
            }
            TimerPhase.Ready, TimerPhase.Interrupted -> {
                cancelNotification(timer)
                return
            }
        }
        controls.forEach { (command, label) ->
            builder.addAction(Notification.Action.Builder(null, label, broadcast(timer, command.name)).build())
        }
        if (timer.canAddMinute) {
            builder.addAction(
                Notification.Action.Builder(null, "+1 min", broadcast(timer, TimerAction.AddMinute.name)).build(),
            )
        }
        try {
            notifications.notify(timer.id, NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
            // Notification access can change while dispatching a timer action.
        }
    }

    private fun openTimer(timer: TimerRun): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setData(Uri.Builder().scheme("timekind-timer").authority("open").appendPath(timer.id).build())
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("tab", "timer")
            .putExtra("timer_id", timer.id)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun commandIntent(timer: TimerRun, command: String) =
        Intent(context, TimerReceiver::class.java)
            .setAction(ACTION_PREFIX + command)
            .setData(
                Uri.Builder().scheme("timekind-timer").authority("action")
                    .appendPath(timer.id).appendPath(timer.token).build(),
            )

    private fun broadcast(timer: TimerRun, command: String): PendingIntent =
        PendingIntent.getBroadcast(context, 0, commandIntent(timer, command), PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val EXPIRED_CHANNEL = "timer_expired"
        private const val ACTIVE_CHANNEL = "timer_active"
        private const val ACTION_PREFIX = "dev.timekind.clock.timer."
        private const val BACKUP_EXPIRY = "ExpireBackup"
        private const val NOTIFICATION_ID = 1

        fun action(value: String?): TimerAction? {
            val name = value?.takeIf { it.startsWith(ACTION_PREFIX) }?.removePrefix(ACTION_PREFIX) ?: return null
            if (name == BACKUP_EXPIRY) return TimerAction.Expire
            return TimerAction.entries.firstOrNull { it.name == name }
        }
    }
}
