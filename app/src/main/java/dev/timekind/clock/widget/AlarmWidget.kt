package dev.timekind.clock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.icu.text.DateFormat as IcuDateFormat
import android.icu.util.TimeZone
import android.os.UserManager
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import dev.timekind.clock.R
import dev.timekind.clock.alarm.ACTION_FIRE
import dev.timekind.clock.alarm.alarmEvent
import dev.timekind.clock.alarm.alarmTabIntent
import dev.timekind.clock.alarm.alarmTime
import dev.timekind.clock.alarm.canScheduleAlarm
import dev.timekind.clock.alarm.readAlarmPlan
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Date

class AlarmWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAlarmWidgets(context, manager, ids)
    }
}

internal fun refreshAlarmWidget(context: Context) {
    // The scheduler also runs before unlock, when the widget service cannot load this user.
    if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
    try {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, AlarmWidgetReceiver::class.java))
        updateAlarmWidgets(context, manager, ids)
    } catch (error: RuntimeException) {
        // Launcher updates must not interrupt alarm scheduling or delivery.
        Log.w("TimekindAlarm", "Could not update alarm widget", error)
    }
}

private fun updateAlarmWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
    if (ids.isEmpty()) return

    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val plan = readAlarmPlan(context)
    val next = plan.nextWake(now, zone)
    val epoch = plan.ticket?.takeIf { it.epoch == next && canScheduleAlarm(context) }?.let { ticket ->
        val fire = PendingIntent.getBroadcast(
            context,
            0,
            alarmEvent(context, ACTION_FIRE, ticket.token),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        ticket.epoch.takeIf { fire != null }
    }
    val openAlarm = PendingIntent.getActivity(
        context,
        0,
        alarmTabIntent(context)
            .setAction("dev.timekind.clock.widget.OPEN_ALARM")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val views = RemoteViews(context.packageName, R.layout.widget_alarm).apply {
        setOnClickPendingIntent(android.R.id.background, openAlarm)
        if (epoch != null) {
            val time = alarmTime(context, epoch)
            val date = Instant.ofEpochMilli(epoch).atZone(zone).toLocalDate()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val locale = context.resources.configuration.locales[0]
            val fullDate = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
            setTextViewText(R.id.widget_alarm_time, time)
            setContentDescription(
                android.R.id.background,
                context.getString(R.string.widget_alarm_scheduled, time, fullDate),
            )
            val skeleton = if (ChronoUnit.DAYS.between(today, date) < 7) "EEE" else "MMMd"
            val day = IcuDateFormat.getInstanceForSkeleton(skeleton, locale).apply {
                timeZone = TimeZone.getTimeZone(zone.id)
            }.format(Date(epoch))
            setTextViewText(R.id.widget_alarm_day, day)
        } else {
            val label = if (next == null) R.string.widget_alarm_empty else R.string.widget_alarm_unavailable
            val description = if (next == null) R.string.widget_alarm_empty_description
                else R.string.widget_alarm_unavailable_description
            setTextViewText(R.id.widget_alarm_status, context.getString(label))
            setContentDescription(android.R.id.background, context.getString(description))
        }
        setViewVisibility(R.id.widget_alarm_day, if (epoch != null) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_alarm_time, if (epoch != null) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_alarm_status, if (epoch == null) View.VISIBLE else View.GONE)
    }
    manager.updateAppWidget(ids, views)
}
