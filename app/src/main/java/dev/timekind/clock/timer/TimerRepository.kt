package dev.timekind.clock.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class TimerState(
    val timers: List<TimerRun> = emptyList(),
    val pins: List<TimerPreset> = emptyList(),
    val recents: List<TimerPreset> = emptyList(),
)

// Both Compose events and the manifest receiver call this repository on the main thread.
internal class TimerRepository private constructor(private val context: Context) {
    private val preferences = context.getSharedPreferences("timer_state", Context.MODE_PRIVATE)
    private val bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    private val alerts = TimerAlerts(context)
    private val data = MutableStateFlow(read())
    val state = data.asStateFlow()
    private val delivery = MutableStateFlow(alerts.status())
    val status = delivery.asStateFlow()

    init {
        val previous = data.value
        if (bootCount == -1 || preferences.getInt("boot_count", -1) != bootCount) {
            save(previous.copy(timers = previous.timers.map(TimerRun::interrupt)))
            previous.timers.forEach(alerts::cancel)
        }
        expireDue()
        restoreAlerts()
    }

    fun refresh(force: Boolean = false) {
        val latest = alerts.status()
        val changed = delivery.value != latest
        delivery.value = latest
        expireDue()
        if (force || changed) restoreAlerts()
    }

    fun start(preset: TimerPreset): String? {
        val timer = TimerRun(UUID.randomUUID().toString(), preset, TimerPhase.Ready, preset.duration, preset.duration)
            .start(SystemClock.elapsedRealtime())
        val previous = data.value
        val recents = (listOf(preset) + previous.recents.filterNot { it == preset }).take(8)
        if (save(previous.copy(timers = previous.timers + timer, recents = recents))) {
            alerts.schedule(timer)
            alerts.show(timer)
            return timer.id
        }
        return null
    }

    fun togglePin(preset: TimerPreset): Boolean {
        val previous = data.value
        val pins = if (preset in previous.pins) previous.pins - preset else previous.pins + preset
        return save(previous.copy(pins = pins))
    }

    fun apply(id: String, token: String, action: TimerAction): Boolean {
        val now = SystemClock.elapsedRealtime()
        val previous = data.value
        val timer = previous.timers.firstOrNull { it.id == id && it.token == token } ?: return false
        // One wakeup can cover several simultaneous deadlines without waiting for idle quotas.
        if (timer.phase == TimerPhase.Running && now >= timer.time) {
            expireDue(now)
            return false
        }
        val updated = timer.after(action, now)
        if (timer == updated) return false
        val timers = previous.timers.mapNotNull { if (it.id == id) updated else it }
        if (!save(previous.copy(timers = timers))) return false
        deliverChange(timer, updated)
        return true
    }

    fun expireDue(now: Long = SystemClock.elapsedRealtime()) {
        val previous = data.value
        val expired = previous.timers.map { checkNotNull(it.after(TimerAction.Expire, now)) }
        if (previous.timers == expired || !save(previous.copy(timers = expired))) return
        previous.timers.zip(expired).forEach { (old, new) ->
            if (old != new) deliverChange(old, new)
        }
    }

    private fun deliverChange(old: TimerRun, new: TimerRun?) {
        if (new?.phase == TimerPhase.Running) alerts.schedule(new)
        alerts.cancelSchedule(old)
        if (new == null || old.phase == TimerPhase.Expired || new.phase == TimerPhase.Expired) {
            alerts.cancelNotification(old)
        }
        if (new != null) alerts.show(new)
    }

    private fun restoreAlerts() {
        data.value.timers.forEach { timer ->
            if (timer.phase == TimerPhase.Running) alerts.schedule(timer)
            if (timer.phase != TimerPhase.Expired) alerts.show(timer)
        }
    }

    private fun save(value: TimerState): Boolean {
        val json = JSONObject()
            .put("timers", JSONArray(value.timers.map { timer ->
                timer.preset.json()
                    .put("id", timer.id)
                    .put("phase", timer.phase.name)
                    .put("time", timer.time)
                    .put("total", timer.total)
                    .put("token", timer.token)
            }))
            .put("pins", JSONArray(value.pins.map { it.json() }))
            .put("recents", JSONArray(value.recents.map { it.json() }))
        if (!preferences.edit().putInt("boot_count", bootCount).putString("state", json.toString()).commit()) {
            Toast.makeText(context, "Could not save timers", Toast.LENGTH_SHORT).show()
            return false
        }
        data.value = value
        return true
    }

    private fun read(): TimerState {
        val saved = preferences.getString("state", null) ?: return TimerState()
        val json = JSONObject(saved)
        return TimerState(
            timers = json.getJSONArray("timers").items {
                TimerRun(
                    getString("id"), preset(), TimerPhase.valueOf(getString("phase")),
                    getLong("time"), getLong("total"), getString("token"),
                )
            },
            pins = json.getJSONArray("pins").items { preset() },
            recents = json.getJSONArray("recents").items { preset() },
        )
    }

    private fun TimerPreset.json() = JSONObject().put("duration", duration).put("name", name)
    private fun JSONObject.preset() = TimerPreset(getLong("duration"), getString("name"))
    private fun <T> JSONArray.items(read: JSONObject.() -> T) = List(length()) { getJSONObject(it).read() }

    companion object {
        private var instance: TimerRepository? = null

        fun get(context: Context): TimerRepository =
            instance ?: TimerRepository(context.applicationContext).also { instance = it }
    }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repository = TimerRepository.get(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> repository.refresh(force = true)
            else -> {
                val parts = intent.data?.pathSegments ?: return
                if (parts.size != 2) return
                val action = TimerAlerts.action(intent.action) ?: return
                repository.apply(parts[0], parts[1], action)
            }
        }
    }
}
