package com.grumpy.alarm

import android.content.Context
import java.util.Calendar

data class Alarm(
    val id: Long,
    var hour: Int,
    var minute: Int,
    var label: String,
    var enabled: Boolean,
    var personality: Int,   // index into Roasts.PERSONALITIES
    var repeatDaily: Boolean
) {
    fun timeText(): String = String.format("%02d:%02d", hour, minute)

    /** Next time this alarm should fire, in epoch millis. */
    fun nextTriggerMillis(now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        while (c.timeInMillis <= now + 1000) {
            if (repeatDaily) c.add(Calendar.DAY_OF_YEAR, 1) else c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis
    }
}

object AlarmStore {
    private const val PREFS = "grumpy_alarms"
    private const val KEY = "alarms"

    fun load(ctx: Context): MutableList<Alarm> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val out = mutableListOf<Alarm>()
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Alarm(
                        id = o.getLong("id"),
                        hour = o.getInt("h"),
                        minute = o.getInt("m"),
                        label = o.optString("label", ""),
                        enabled = o.optBoolean("on", true),
                        personality = o.optInt("p", 0),
                        repeatDaily = o.optBoolean("rep", true)
                    )
                )
            }
        }
        return out
    }

    fun save(ctx: Context, list: List<Alarm>) {
        val arr = org.json.JSONArray()
        list.forEach { a ->
            arr.put(
                org.json.JSONObject()
                    .put("id", a.id).put("h", a.hour).put("m", a.minute)
                    .put("label", a.label).put("on", a.enabled)
                    .put("p", a.personality).put("rep", a.repeatDaily)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString()).apply()
    }
}
