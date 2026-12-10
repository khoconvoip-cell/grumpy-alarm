package com.grumpy.alarm

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmActivity : AppCompatActivity() {

    companion object {
        /** Set while an alarm screen is live so the notification's "Make it stop" can silence it. */
        @Volatile var stopSignal: (() -> Unit)? = null
    }

    private var tone: AlarmTone? = null
    private var wake: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())

    private var personality = 1
    private var alarmId = 0L
    private var snoozeDodges = 0

    private lateinit var roastView: TextView
    private lateinit var tauntView: TextView
    private lateinit var timeView: TextView
    private lateinit var holdButton: HoldButton
    private lateinit var snoozeButton: TextView
    private lateinit var snoozeLane: FrameLayout

    private var tauntTick = 0
    private var finished = false

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val timeFmtSec = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager)
                .requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }

        personality = intent.getIntExtra("p", 1).coerceIn(0, Roasts.PERSONALITIES.size - 1)
        alarmId = intent.getLongExtra("id", 0L)

        buildUi()
        startTone()
        acquireWake()

        stopSignal = {
            handler.post {
                if (!finished) {
                    finished = true
                    tone?.stop()
                    finishAndRemoveTask()
                }
            }
        }

        handler.post(object : Runnable {
            override fun run() {
                if (finished) return
                timeView.text = timeFmtSec.format(Date())
                holdButton.tick()
                handler.postDelayed(this, 80)
            }
        })

        tauntView.text = Roasts.taunt(personality, tauntTick)
        handler.post(object : Runnable {
            override fun run() {
                if (finished) return
                tauntTick++
                tauntView.animate().alpha(0f).setDuration(200).withEndAction {
                    tauntView.text = Roasts.taunt(personality, tauntTick)
                    tauntView.animate().alpha(1f).setDuration(250).start()
                }.start()
                handler.postDelayed(this, 6000)
            }
        })
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#0A0A0C"))
            setPadding(dp(22), dp(28), dp(22), dp(24))
        }

        val emoji = TextView(this).apply {
            text = Roasts.PERSONALITY_EMOJI[personality]
            textSize = 40f
        }
        root.addView(emoji)

        val personaName = TextView(this).apply {
            text = Roasts.PERSONALITIES[personality].uppercase()
            setTextColor(Color.parseColor("#C8FF3C"))
            textSize = 12f
            letterSpacing = 0.25f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        root.addView(personaName)

        timeView = TextView(this).apply {
            text = timeFmt.format(Date())
            setTextColor(Color.WHITE)
            textSize = 64f
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            setPadding(0, dp(6), 0, dp(4))
        }
        root.addView(timeView)

        roastView = TextView(this).apply {
            text = Roasts.openLine(personality)
            setTextColor(Color.parseColor("#F2F2F5"))
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        root.addView(roastView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        tauntView = TextView(this).apply {
            setTextColor(Color.parseColor("#8A8A99"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        root.addView(tauntView)

        // spacer
        root.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        holdButton = HoldButton(this)
        holdButton.onHoldStart = {
            roastView.text = Roasts.holdLine(personality, 0)
        }
        holdButton.progressTextProvider = { idx ->
            val line = Roasts.holdLine(personality, idx)
            roastView.text = line
            line
        }
        holdButton.onHoldCancel = {
            roastView.text = Roasts.openLine(personality)
        }
        holdButton.onComplete = { dismissAlarm() }
        root.addView(holdButton, LinearLayout.LayoutParams(dp(210), dp(210)))

        root.addView(View(this), LinearLayout.LayoutParams(1, dp(20)))

        snoozeLane = FrameLayout(this)
        val snoozeParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(140))
        root.addView(snoozeLane, snoozeParams)

        snoozeButton = TextView(this).apply {
            text = "SNOOZE   5 min"
            setTextColor(Color.parseColor("#0A0A0C"))
            textSize = 15f
            letterSpacing = 0.1f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#FF3D7F"))
            setPadding(dp(20), dp(14), dp(20), dp(14))
            setOnClickListener { onSnoozeTap() }
        }
        val lp = FrameLayout.LayoutParams(dp(180), dp(56)).apply {
            gravity = Gravity.CENTER
        }
        snoozeLane.addView(snoozeButton, lp)

        setContentView(root)
    }

    private fun onSnoozeTap() {
        // The button dodges the first two times. Third attempt actually works.
        snoozeDodges++
        roastView.text = Roasts.snoozeTaunt(personality, snoozeDodges)

        if (snoozeDodges < 3) {
            val laneW = snoozeLane.width.toFloat()
            val laneH = snoozeLane.height.toFloat()
            val bw = snoozeButton.width.toFloat()
            val bh = snoozeButton.height.toFloat()
            val maxX = (laneW - bw).coerceAtLeast(1f)
            val maxY = (laneH - bh).coerceAtLeast(1f)
            val nx = (Math.random() * maxX).toFloat() - (laneW - bw) / 2f
            val ny = (Math.random() * maxY).toFloat() - (laneH - bh) / 2f
            snoozeButton.animate()
                .translationX(nx).translationY(ny)
                .setDuration(140).start()
            snoozeButton.animate().rotation(if (Math.random() > 0.5) 8f else -8f).start()
            if (snoozeDodges == 2) {
                snoozeButton.text = "FINE. 5 min"
            }
            return
        }

        // Actually snooze
        tone?.stop()
        runCatching {
            androidx.core.app.NotificationManagerCompat.from(this).cancel(alarmId.toInt())
        }
        val next = System.currentTimeMillis() + 5 * 60 * 1000L
        scheduleSnooze(next)
        toast(Roasts.snoozeLine(personality))
        finishAndRemoveTask()
    }

    private fun scheduleSnooze(at: Long) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(this, AlarmReceiver::class.java).apply {
            action = "com.grumpy.alarm.FIRE"
            putExtra("id", alarmId)
            putExtra("h", 0)
            putExtra("m", 0)
            putExtra("label", "snooze")
            putExtra("p", personality)
            putExtra("rep", false)
        }
        val pi = PendingIntent.getBroadcast(
            this, alarmId.toInt() + 999, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun dismissAlarm() {
        if (finished) return
        finished = true
        stopSignal = null
        tone?.stop()
        runCatching {
            androidx.core.app.NotificationManagerCompat.from(this).cancel(alarmId.toInt())
        }
        roastView.text = Roasts.dismissLine(personality)
        toast("Alarm dismissed")
        handler.postDelayed({ finishAndRemoveTask() }, 700)
    }

    private fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun startTone() {
        runCatching {
            tone = AlarmTone(personality).also { it.start() }
        }
    }

    private fun acquireWake() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "grumpy:alarm")
                .also { it.acquire(10 * 60 * 1000L) }
        }
    }

    override fun onBackPressed() {
        // You cannot back-button your way out of accountability.
        roastView.text = Roasts.snoozeTaunt(personality, ++snoozeDodges)
    }

    override fun onDestroy() {
        finished = true
        if (stopSignal != null) stopSignal = null
        tone?.stop()
        runCatching {
            androidx.core.app.NotificationManagerCompat.from(this).cancel(alarmId.toInt())
        }
        runCatching { wake?.takeIf { it.isHeld }?.release() }
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
