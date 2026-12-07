package dev.timekind.clock.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import dev.timekind.clock.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val ALARM_CHANNEL_ID = "alarm_ringing_v1"
private const val RING_NOTIFICATION = 348
private const val SNOOZE_MILLIS = 5 * 60_000L

internal data class RingSession(val token: String, val epoch: Long)

internal fun ensureAlarmChannel(context: Context): NotificationManager {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(ALARM_CHANNEL_ID, "Ringing alarms",
        NotificationManager.IMPORTANCE_HIGH).apply {
        description = "Alarm controls on the lock screen and in notifications"
        // The service owns all sound and vibration, including cleanup.
        setSound(null, null)
        enableVibration(false)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    })
    return manager
}

class AlarmRingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val vibrator by lazy {
        if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
    }
    private var focus: AudioFocusRequest? = null
    private var player: MediaPlayer? = null
    private var tone: ToneGenerator? = null
    private var backupWakeLock: PowerManager.WakeLock? = null
    private val timeout = Runnable { end() }
    private val beep = object : Runnable {
        override fun run() {
            tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800)
            handler.postDelayed(this, 2_500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val token = intent?.data?.schemeSpecificPart
        if (intent?.action != ACTION_RING || token == null) {
            if (active.value == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        val epoch = intent.getLongExtra(EXTRA_SCHEDULED_AT, 0L)
        val current = active.value
        val session = RingSession(token, epoch)
        val notifications = ensureAlarmChannel(this)
        startForeground(RING_NOTIFICATION, notification(session, notifications))
        instance = this
        active.value = session
        if (current == null) startAlert()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, ALARM_DELIVERY_WINDOW)
        return START_NOT_STICKY
    }

    private fun notification(session: RingSession, notifications: NotificationManager): Notification {
        val activity = PendingIntent.getActivity(this, 0,
            Intent(this, AlarmRingActivity::class.java)
                .setData(Uri.fromParts("timekind-alarm", session.token, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getBroadcast(this, 0, alarmEvent(this, ACTION_STOP, session.token),
            PendingIntent.FLAG_IMMUTABLE)
        val builder = Notification.Builder(this, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.notification_alarm)
            .setContentTitle("Alarm")
            .setContentText("Ringing now")
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(activity)
            .setDeleteIntent(stop)
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (Build.VERSION.SDK_INT < 34 || notifications.canUseFullScreenIntent()) {
            builder.setFullScreenIntent(activity, true)
        }
        val snooze = PendingIntent.getBroadcast(this, 0, alarmEvent(this, ACTION_SNOOZE, session.token),
            PendingIntent.FLAG_IMMUTABLE)
        builder.addAction(Notification.Action.Builder(null, "Snooze 5 min", snooze).build())
        return builder.addAction(Notification.Action.Builder(null, "Stop", stop).build()).build()
    }

    private fun startAlert() {
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attributes).build().also { audio.requestAudioFocus(it) }
        try {
            val media = MediaPlayer.create(this, R.raw.alarm_wake, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)
                ?: error("Bundled alarm tone could not be loaded")
            player = media
            media.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            media.isLooping = true
            media.setOnErrorListener { _, _, _ ->
                player?.release()
                player = null
                startBackupTone()
                true
            }
            media.start()
        } catch (error: RuntimeException) {
            Log.w("TimekindAlarm", "Bundled alarm tone failed", error)
            player?.release()
            player = null
            startBackupTone()
        }
        if (vibrator.hasVibrator()) {
            val pattern = VibrationEffect.createWaveform(longArrayOf(0, 450, 350, 450, 1_500), 0)
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(pattern, android.os.VibrationAttributes.createForUsage(
                    android.os.VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, attributes)
            }
        }
    }

    private fun startBackupTone() {
        try {
            tone = ToneGenerator(AudioManager.STREAM_ALARM, 85)
            backupWakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Timekind:AlarmBackup")
                .apply { acquire(ALARM_DELIVERY_WINDOW) }
            handler.post(beep)
        } catch (error: RuntimeException) {
            Log.e("TimekindAlarm", "Backup alarm tone failed", error)
            tone?.release()
            tone = null
        }
    }

    private fun releaseAlert() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        tone?.release()
        tone = null
        backupWakeLock?.let { if (it.isHeld) it.release() }
        backupWakeLock = null
        vibrator.cancel()
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
    }

    private fun end() {
        releaseAlert()
        active.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseAlert()
        if (instance === this) {
            instance = null
            active.value = null
        }
        super.onDestroy()
    }

    companion object {
        private var instance: AlarmRingService? = null
        private val active = MutableStateFlow<RingSession?>(null)
        internal val sessions = active.asStateFlow()

        internal fun control(context: Context, token: String, snooze: Boolean): Boolean {
            val service = instance ?: return false
            if (active.value?.token != token) return false
            if (snooze) {
                if (!canScheduleAlarm(context)) return false
                val scheduled = editAlarmPlan(context) { it.copy(snoozeAt = System.currentTimeMillis() + SNOOZE_MILLIS) }
                if (!scheduled) return false
            }
            service.end()
            return true
        }
    }
}
