package dev.timekind.clock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import dev.timekind.clock.MainActivity
import dev.timekind.clock.R
import dev.timekind.clock.world.homeZoneId

private const val WIDE_WIDTH_DP = 240
private const val WIDE_HEIGHT_DP = 56

class ClockWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateClockWidgets(context, manager, ids)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            updateClockWidgets(context, manager, intArrayOf(id))
        }
    }
}

internal fun refreshClockWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetReceiver::class.java))
    updateClockWidgets(context, manager, ids)
}

private fun updateClockWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
    if (ids.isEmpty()) return

    val openClock = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .setAction("dev.timekind.clock.widget.OPEN_CLOCK")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("tab", "clock"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    fun clockView(homeZone: String?): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_clock).apply {
            setOnClickPendingIntent(android.R.id.background, openClock)
            // A host can reuse the current layout when the widget shrinks.
            setViewVisibility(R.id.widget_home_panel, if (homeZone == null) View.GONE else View.VISIBLE)
            if (homeZone != null) setString(R.id.widget_home_time, "setTimeZone", homeZone)
        }
    }

    val compact = clockView(homeZone = null)
    val homeZone = homeZoneId(context)
    if (homeZone == null) {
        manager.updateAppWidget(ids, compact)
        return
    }

    val wide = clockView(homeZone)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val layouts = mapOf(
            SizeF(0f, 0f) to compact,
            SizeF(WIDE_WIDTH_DP.toFloat(), WIDE_HEIGHT_DP.toFloat()) to wide,
        )
        manager.updateAppWidget(ids, RemoteViews(layouts))
    } else {
        // shortcut: older hosts report bounds for all orientations; use the minimum so both fit.
        ids.forEach { id ->
            val options = manager.getAppWidgetOptions(id)
            val fitsWide = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= WIDE_WIDTH_DP &&
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) >= WIDE_HEIGHT_DP
            manager.updateAppWidget(id, if (fitsWide) wide else compact)
        }
    }
}
