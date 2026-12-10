package com.grumpy.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object AlarmScheduler {

    private fun fireIntent(ctx: Context, alarm: Alarm): Intent =
        Intent(ctx, AlarmReceiver::class.java).apply {
            action = "com.grumpy.alarm.FIRE"
            putExtra("id", alarm.id)
            putExtra("h", alarm.hour)
            putExtra("m", alarm.minute)
            putExtra("label", alarm.label)
            putExtra("p", alarm.personality)
            putExtra("rep", alarm.repeatDaily)
        }

    private fun pending(ctx: Context, alarm: Alarm): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, alarm.id.toInt(), fireIntent(ctx, alarm),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /**
     * Show-alarm intent used by AlarmManager.setAlarmClock(). The system treats this
     * like the stock clock app: the launch is allowed from the background, an alarm
     * icon appears in the status bar, and the screen surfaces even when locked.
     */
    private fun showPending(ctx: Context, alarm: Alarm): PendingIntent =
        PendingIntent.getActivity(
            ctx, alarm.id.toInt() + 500,
            Intent(ctx, AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra("id", alarm.id)
                putExtra("h", alarm.hour)
                putExtra("m", alarm.minute)
                putExtra("label", alarm.label)
                putExtra("p", alarm.personality)
                putExtra("rep", alarm.repeatDaily)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun schedule(ctx: Context, alarm: Alarm) {
        if (!alarm.enabled) return cancel(ctx, alarm)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val at = alarm.nextTriggerMillis()
        val pi = pending(ctx, alarm)
        val show = showPending(ctx, alarm)
        val clockInfo = AlarmManager.AlarmClockInfo(at, show)

        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                // No exact-alarm grant: inexact wakeup still fires, maybe a minute late.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAlarmClock(clockInfo, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(ctx: Context, alarm: Alarm) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(ctx, alarm))
        am.cancel(showPending(ctx, alarm))
    }

    fun rescheduleAll(ctx: Context) {
        AlarmStore.load(ctx).forEach { if (it.enabled) schedule(ctx, it) }
    }
}
