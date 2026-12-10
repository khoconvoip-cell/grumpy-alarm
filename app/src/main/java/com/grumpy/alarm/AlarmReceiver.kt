package com.grumpy.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "grumpy_alarm_v1"
        const val ACTION_STOP = "com.grumpy.alarm.STOP"

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= 26) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Alarms",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "The part that actually wakes you up."
                        enableVibration(true)
                        vibrationPattern = longArrayOf(0, 400, 200, 400)
                        setBypassDnd(true)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                        setSound(null, null)
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra("id", 0L)
        val p = intent.getIntExtra("p", 1)
        val label = intent.getStringExtra("label").orEmpty()
        val h = intent.getIntExtra("h", 7)
        val m = intent.getIntExtra("m", 0)
        val rep = intent.getBooleanExtra("rep", true)

        if (intent.action == ACTION_STOP) {
            NotificationManagerCompat.from(ctx).cancel(id.toInt())
            AlarmActivity.stopSignal?.invoke()
            if (rep) {
                AlarmStore.load(ctx).firstOrNull { it.id == id }
                    ?.let { AlarmScheduler.schedule(ctx, it) }
            }
            return
        }

        // --- actual alarm fire ---
        ensureChannel(ctx)

        val full = Intent(ctx, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra("id", id)
            putExtra("h", h)
            putExtra("m", m)
            putExtra("label", label)
            putExtra("p", p)
            putExtra("rep", rep)
        }
        val fullPi = PendingIntent.getActivity(
            ctx, id.toInt(), full,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPi = PendingIntent.getBroadcast(
            ctx, id.toInt() + 7,
            Intent(ctx, AlarmReceiver::class.java).apply {
                action = ACTION_STOP
                putExtra("id", id)
                putExtra("rep", rep)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val roast = Roasts.openLine(p)
        val title = if (label.isNotBlank()) label else Roasts.notifyTitle(p)

        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(roast)
            .setStyle(NotificationCompat.BigTextStyle().bigText(roast))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSubText(String.format("%02d:%02d", h, m))
            .setContentIntent(fullPi)
            .setFullScreenIntent(fullPi, true)
            .addAction(0, "Make it stop", stopPi)
            .build()

        val granted = Build.VERSION.SDK_INT < 33 ||
                ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching { NotificationManagerCompat.from(ctx).notify(id.toInt(), n) }
        }

        // Direct launch works when we still have foreground privileges;
        // the full-screen intent covers the background-launch block otherwise.
        runCatching { ctx.startActivity(full) }

        if (rep) {
            AlarmStore.load(ctx).firstOrNull { it.id == id }
                ?.let { AlarmScheduler.schedule(ctx, it) }
        } else {
            val list = AlarmStore.load(ctx)
            list.firstOrNull { it.id == id }?.let { it.enabled = false; AlarmStore.save(ctx, list) }
        }
    }
}
