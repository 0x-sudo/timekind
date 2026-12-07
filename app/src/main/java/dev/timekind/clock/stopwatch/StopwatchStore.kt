package dev.timekind.clock.stopwatch

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// The stopwatch is shared by all instances of its screen on the main thread.
internal class StopwatchStore private constructor(context: Context) {
    private val preferences = context.getSharedPreferences("stopwatch", Context.MODE_PRIVATE)
    private val bootCount = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: SecurityException) {
        -1
    }

    var run by mutableStateOf(load())
        private set

    fun update(next: StopwatchRun) {
        if (next == run) return
        val saved = JSONObject()
            .put("checkpoint", next.checkpoint)
            .put("runningSince", next.runningSince ?: JSONObject.NULL)
            .put("marks", JSONArray(next.marks))
            .put("interrupted", next.interrupted)
            .put("bootCount", bootCount)
        preferences.edit().putString("run", saved.toString()).apply()
        run = next
    }

    private fun load(): StopwatchRun {
        val raw = preferences.getString("run", null) ?: return StopwatchRun()
        val saved = try {
            val data = JSONObject(raw)
            val marks = data.getJSONArray("marks")
            StopwatchRun(
                checkpoint = data.getLong("checkpoint"),
                runningSince = if (data.isNull("runningSince")) null else data.getLong("runningSince"),
                marks = List(marks.length()) { marks.getLong(it) },
                interrupted = data.getBoolean("interrupted"),
            ) to data.getInt("bootCount")
        } catch (_: JSONException) {
            return StopwatchRun()
        }
        return saved.first.restore(
            now = SystemClock.elapsedRealtime(),
            sameBoot = bootCount >= 0 && bootCount == saved.second,
        )
    }

    companion object {
        private var instance: StopwatchStore? = null

        fun from(context: Context): StopwatchStore =
            instance ?: StopwatchStore(context.applicationContext).also { instance = it }
    }
}