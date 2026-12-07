package dev.timekind.clock

import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants as Haptic
import android.view.View
import androidx.annotation.MainThread
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal enum class HapticLevel(val key: String, val label: String) {
    Off("off", "Off"),
    Subtle("subtle", "Subtle"),
    Normal("normal", "Normal");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: Subtle
    }
}

internal enum class SoundMode(val key: String, val label: String) {
    Auto("auto", "Auto"),
    On("on", "On"),
    Off("off", "Off");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: Auto
    }
}

internal val LocalTimekindFeedback = staticCompositionLocalOf { TimekindFeedback.forView(null, null) }

@Composable
internal fun TimekindFeedbackProvider(content: @Composable () -> Unit) {
    val view = LocalView.current
    val app = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(app) {
        withContext(Dispatchers.IO) { FeedbackSettings.bind(app) }
    }
    val feedback = remember(view, lifecycle) { TimekindFeedback.forView(view, lifecycle) }
    LifecycleStartEffect(feedback) {
        feedback.start(app)
        onStopOrDispose { feedback.stop() }
    }
    DisposableEffect(feedback) { onDispose { feedback.close() } }
    CompositionLocalProvider(LocalTimekindFeedback provides feedback, content = content)
}

/**
 * One semantic layer for the whole app. Every entry point is an explicit user action.
 * The only sound is a short confirmation, gated by settings, lifecycle and audio state.
 */
@MainThread
internal class TimekindFeedback private constructor(
    @Volatile private var view: View?,
    private val lifecycle: Lifecycle?
) {
    private var sound: Chime? = null
    @Volatile private var generation = 0
    private var nextCue = 0L
    private var nextConfirm = 0L

    fun tick() = emit(Cue.Tick)
    fun toggle(on: Boolean) = emit(if (on) Cue.On else Cue.Off)
    fun confirm() = emit(Cue.Confirm)
    fun reject() = emit(Cue.Reject)

    internal fun start(context: Context) {
        val app = context.applicationContext
        val token = generation
        feedbackIO.launch { if (token == generation) ensureChime(app) }
    }

    /** No haptics or sound after the host stops; any pending play is dropped. */
    internal fun stop() {
        generation++
        feedbackIO.launch {
            synchronized(this@TimekindFeedback) {
                sound?.release()
                sound = null
            }
        }
    }

    internal fun close() {
        view = null
        stop()
    }

    private fun emit(cue: Cue) {
        val host = activeView() ?: return
        val settings = FeedbackSettings.current()
        val now = SystemClock.uptimeMillis()
        if (cue == Cue.Confirm) {
            if (now < nextConfirm) return
            nextConfirm = now + 280
        } else {
            if (now < nextCue) return
            nextCue = now + 40
        }
        if (settings.haptics != HapticLevel.Off && host.isHapticFeedbackEnabled) {
            host.performHapticFeedback(cue.haptic(subtle = settings.haptics == HapticLevel.Subtle))
        }
        if (cue == Cue.Confirm && soundModeAllows(host)) play(host, now)
    }

    private fun play(host: View, started: Long) {
        val app = host.context.applicationContext
        val token = generation
        feedbackIO.launch {
            if (token != generation) return@launch
            val chime = ensureChime(app) ?: return@launch
            val sample = withTimeoutOrNull(120) { chime.loaded.await() } ?: return@launch
            if (sample == 0 || token != generation || !environmentAllows(app)) return@launch
            if (FeedbackSettings.current().sounds == SoundMode.Auto &&
                Settings.System.getInt(app.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 0) == 0
            ) return@launch
            withContext(Dispatchers.Main.immediate) {
                if (token != generation || SystemClock.uptimeMillis() - started > 200) return@withContext
                val current = activeView() ?: return@withContext
                if (soundModeAllows(current)) chime.play(sample)
            }
        }
    }

    private fun ensureChime(context: Context): Chime? = synchronized(this) {
        sound ?: runCatching { Chime(context) }.getOrNull()?.also { sound = it }
    }

    private fun activeView(): View? {
        val host = view ?: return null
        val resumed = lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) ?: true
        return host.takeIf {
            resumed && it.isAttachedToWindow && it.isShown && it.windowVisibility == View.VISIBLE
        }
    }

    /** Cheap, main-thread preference and system touch-sound check. */
    private fun soundModeAllows(host: View): Boolean = when (FeedbackSettings.current().sounds) {
        SoundMode.Off -> false
        SoundMode.On -> true
        SoundMode.Auto -> host.isSoundEffectsEnabled
    }

    companion object {
        /** A host without a view (previews, tests) emits nothing. */
        fun forView(view: View?, lifecycle: Lifecycle?) = TimekindFeedback(view, lifecycle)
    }
}

// A silent audio environment never gets a late chime.
private fun environmentAllows(context: Context): Boolean {
    val audio = context.getSystemService(AudioManager::class.java) ?: return false
    if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
    val notifications = context.getSystemService(NotificationManager::class.java) ?: return false
    if (notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return false
    val power = context.getSystemService(PowerManager::class.java) ?: return false
    return power.isInteractive && !power.isPowerSaveMode
}

// One serial worker: no load/release race, and no audio work on the UI thread.
private val feedbackIO = CoroutineScope(Dispatchers.IO.limitedParallelism(1) + SupervisorJob())

private enum class Cue {
    Tick, On, Off, Reject, Confirm;

    fun haptic(subtle: Boolean): Int {
        val modern = Build.VERSION.SDK_INT >= 34
        return when (this) {
            Tick -> if (modern) {
                if (subtle) Haptic.SEGMENT_FREQUENT_TICK else Haptic.SEGMENT_TICK
            } else Haptic.CLOCK_TICK
            On -> if (modern) Haptic.TOGGLE_ON else Haptic.KEYBOARD_TAP
            Off -> if (modern) Haptic.TOGGLE_OFF else Haptic.CLOCK_TICK
            Reject -> if (Build.VERSION.SDK_INT >= 30) Haptic.REJECT else Haptic.KEYBOARD_TAP
            Confirm -> when {
                Build.VERSION.SDK_INT < 30 -> Haptic.KEYBOARD_TAP
                subtle -> Haptic.CONTEXT_CLICK
                else -> Haptic.CONFIRM
            }
        }
    }
}

private class Chime(context: Context) {
    val loaded = CompletableDeferred<Int>()
    private val pool: SoundPool? = runCatching {
        SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    }.getOrNull()

    init {
        val pool = pool
        if (pool == null) {
            loaded.complete(0)
        } else {
            pool.setOnLoadCompleteListener { _, id, status -> loaded.complete(if (status == 0) id else 0) }
            if (pool.load(context, R.raw.interaction_confirm, 1) == 0) loaded.complete(0)
        }
    }

    fun play(id: Int) {
        pool?.play(id, 1f, 1f, 1, 0, 1f)
    }

    fun release() {
        loaded.complete(0)
        pool?.setOnLoadCompleteListener(null)
        pool?.release()
    }
}

internal data class FeedbackValues(val haptics: HapticLevel, val sounds: SoundMode)

internal object FeedbackSettings {
    private const val PREFS = "feedback"
    private const val HAPTICS = "haptics"
    private const val SOUNDS = "sounds"
    private val quiet = FeedbackValues(HapticLevel.Off, SoundMode.Off)
    private val state = MutableStateFlow<FeedbackValues?>(null)
    @Volatile private var prefs: SharedPreferences? = null

    val values: StateFlow<FeedbackValues?> = state

    @Synchronized
    fun bind(context: Context) {
        if (prefs != null) return
        val store = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = store
        state.value = FeedbackValues(
            HapticLevel.fromKey(store.getString(HAPTICS, null)),
            SoundMode.fromKey(store.getString(SOUNDS, null))
        )
    }

    fun current(): FeedbackValues = state.value ?: quiet

    fun setHaptics(level: HapticLevel) {
        prefs?.edit()?.putString(HAPTICS, level.key)?.apply()
        state.value = current().copy(haptics = level)
    }

    fun setSounds(mode: SoundMode) {
        prefs?.edit()?.putString(SOUNDS, mode.key)?.apply()
        state.value = current().copy(sounds = mode)
    }
}
