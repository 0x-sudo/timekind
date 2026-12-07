package dev.timekind.clock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.timekind.clock.MainActivity
import dev.timekind.clock.R

class TimerWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_timer).apply {
            setOnClickPendingIntent(R.id.widget_timer_one, openPreset(context, minutes = 1))
            setOnClickPendingIntent(R.id.widget_timer_five, openPreset(context, minutes = 5))
        }
        manager.updateAppWidget(ids, views)
    }

    private fun openPreset(context: Context, minutes: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            minutes,
            Intent(context, MainActivity::class.java)
                .setAction("dev.timekind.clock.widget.OPEN_TIMER_PRESET")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("tab", "timer")
                .putExtra("widget_timer_minutes", minutes),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
