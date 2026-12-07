package dev.timekind.clock.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.util.Log
import dev.timekind.clock.MainActivity
import dev.timekind.clock.widget.refreshAlarmWidget
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

private const val PREFS = "timekind_alarms"
private const val WAKE_ALARMS = "alarms"
internal const val ACTION_FIRE = "dev.timekind.clock.alarm.FIRE"
internal const val ACTION_STOP = "dev.timekind.clock.alarm.STOP"
internal const val ACTION_SNOOZE = "dev.timekind.clock.alarm.SNOOZE"
internal const val ACTION_RING = "dev.timekind.clock.alarm.RING"
internal const val EXTRA_SCHEDULED_AT = "scheduledAt"

internal fun alarmPrefs(context: Context): SharedPreferences =
    context.createDeviceProtectedStorageContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

internal fun alarmTabIntent(context: Context) =
    Intent(context, MainActivity::class.java).putExtra("tab", "alarm")
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

internal fun canScheduleAlarm(context: Context): Boolean =
    Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal data class AlarmPlan(
    val alarms: List<WakeAlarm>,
    val snoozeAt: Long,
    val ticket: AlarmTicket?,
) {
    fun nextWake(after: Long, zone: ZoneId): Long? =
        (alarms.mapNotNull { it.next(after, zone)?.epoch } + listOfNotNull(snoozeAt.takeIf { it > after }))
            .minOrNull()
}

private fun JSONObject.dateOrNull(key: String): LocalDate? =
    optString(key).takeIf { it.isNotEmpty() }?.let(LocalDate::parse)

internal fun readAlarmPlan(context: Context): AlarmPlan {
    val prefs = alarmPrefs(context)
    val rows = JSONArray(prefs.getString(WAKE_ALARMS, "[]"))
    val alarms = List(rows.length()) { index ->
        val row = rows.getJSONObject(index)
        WakeAlarm(
            row.getString("id"), LocalTime.ofSecondOfDay(row.getLong("time")),
            LocalDate.ofEpochDay(row.getLong("date")), row.getInt("weekdays"),
            row.getBoolean("enabled"), row.dateOrNull("skipped"), row.dateOrNull("lastFired"),
        )
    }
    return AlarmPlan(
        alarms, prefs.getLong("snooze", 0),
        prefs.getString("token", null)?.let { AlarmTicket(it, prefs.getLong("epoch", 0)) },
    )
}

// All writes run in the app process on the main thread, including boot and alarm delivery.
private fun savePlan(context: Context, plan: AlarmPlan): Boolean {
    val rows = JSONArray()
    plan.alarms.forEach { alarm ->
        rows.put(JSONObject()
            .put("id", alarm.id).put("time", alarm.time.toSecondOfDay())
            .put("date", alarm.date.toEpochDay()).put("weekdays", alarm.weekdays)
            .put("enabled", alarm.enabled).put("skipped", alarm.skipped?.toString())
            .put("lastFired", alarm.lastFired?.toString()))
    }
    val saved = alarmPrefs(context).edit().putString(WAKE_ALARMS, rows.toString())
        .remove("test").putLong("snooze", plan.snoozeAt)
        .putString("token", plan.ticket?.token).putLong("epoch", plan.ticket?.epoch ?: 0)
        .commit()
    if (!saved) Log.e("TimekindAlarm", "Could not save alarm plan")
    return saved
}

internal fun alarmEvent(context: Context, action: String, token: String) =
    Intent(context, AlarmReceiver::class.java).setAction(action)
        .setData(Uri.fromParts("timekind-alarm", token, null))

private fun applyPlan(context: Context, plan: AlarmPlan, epoch: Long?, rotate: Boolean = false): Boolean {
    val manager = context.getSystemService(AlarmManager::class.java)
    val old = plan.ticket
    val ticket = epoch?.takeIf { canScheduleAlarm(context) }?.let {
        if (!rotate && old?.epoch == it) old else AlarmTicket(UUID.randomUUID().toString(), it)
    }
    val updated = plan.copy(ticket = ticket)
    if (updated != readAlarmPlan(context) && !savePlan(context, updated)) return false
    if (old != null && old != ticket) {
        PendingIntent.getBroadcast(context, 0, alarmEvent(context, ACTION_FIRE, old.token),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
            manager.cancel(it)
            it.cancel()
        }
    }
    val scheduled = if (ticket == null) {
        epoch == null
    } else {
        val fire = PendingIntent.getBroadcast(context, 0, alarmEvent(context, ACTION_FIRE, ticket.token),
            PendingIntent.FLAG_IMMUTABLE)
        val show = PendingIntent.getActivity(context, 349, alarmTabIntent(context), PendingIntent.FLAG_IMMUTABLE)
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(ticket.epoch, show), fire)
            true
        } catch (error: SecurityException) {
            Log.w("TimekindAlarm", "Exact alarms unavailable", error)
            fire.cancel()
            savePlan(context, updated.copy(ticket = null))
            false
        }
    }
    refreshAlarmWidget(context)
    return scheduled
}

internal fun editAlarmPlan(context: Context, transform: (AlarmPlan) -> AlarmPlan): Boolean {
    val plan = transform(readAlarmPlan(context))
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val due = plan.dueEpoch(now, zone)
    return applyPlan(context, plan, due ?: plan.nextWake(now, zone), rotate = due == null)
}

private fun AlarmPlan.dueEpoch(now: Long, zone: ZoneId): Long? = ticket?.let {
    it.epoch.takeIf { epoch -> it.accepts(it.token, now) && nextWake(epoch - 1, zone) == epoch }
}

internal fun reconcileAlarms(context: Context, timeChanged: Boolean = false, rearm: Boolean = false) {
    val plan = readAlarmPlan(context)
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val due = if (timeChanged) null else plan.dueEpoch(now, zone)
    // An already due alarm may be queued for delivery while the app is opening.
    if (due != null && !rearm && canScheduleAlarm(context)) return
    val current = if (due == null) plan.dropExpiredSnooze(now) else plan
    applyPlan(context, current, due ?: current.nextWake(now, zone), rotate = timeChanged)
}

private fun AlarmPlan.dropExpiredSnooze(now: Long): AlarmPlan =
    copy(snoozeAt = snoozeAt.takeIf { it > now } ?: 0)

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val token = intent.data?.schemeSpecificPart
        when (intent.action) {
            ACTION_FIRE -> deliver(context, token)
            ACTION_STOP, ACTION_SNOOZE -> {
                if (token != null) AlarmRingService.control(context, token, intent.action == ACTION_SNOOZE)
            }
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                reconcileAlarms(
                    context,
                    timeChanged = intent.action == Intent.ACTION_TIME_CHANGED ||
                        intent.action == Intent.ACTION_TIMEZONE_CHANGED,
                    rearm = true,
                )
        }
    }

    private fun deliver(context: Context, token: String?) {
        val plan = readAlarmPlan(context)
        val ticket = plan.ticket ?: return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        if (!ticket.accepts(token, now) || plan.dueEpoch(now, zone) == null) {
            if (token == ticket.token) reconcileAlarms(context)
            return
        }
        val dueSince = ticket.epoch - 1
        var wake = plan.snoozeAt in ticket.epoch..now
        val alarms = plan.alarms.map { alarm ->
            val occurrence = alarm.next(dueSince, zone)
            if (occurrence == null || occurrence.epoch > now) alarm else {
                wake = true
                alarm.copy(enabled = alarm.repeats, lastFired = occurrence.date)
            }
        }
        // Consume the ticket before exposing controls; duplicate broadcasts cannot ring twice.
        val updated = plan.dropExpiredSnooze(now).copy(alarms = alarms, ticket = null)
        if (!savePlan(context, updated)) return
        if (wake) {
            try {
                context.startForegroundService(Intent(context, AlarmRingService::class.java)
                    .setAction(ACTION_RING).setData(Uri.fromParts("timekind-alarm", ticket.token, null))
                    .putExtra(EXTRA_SCHEDULED_AT, ticket.epoch))
            } catch (error: IllegalStateException) {
                Log.e("TimekindAlarm", "Ringing service could not start", error)
            }
        }
        reconcileAlarms(context)
    }
}
