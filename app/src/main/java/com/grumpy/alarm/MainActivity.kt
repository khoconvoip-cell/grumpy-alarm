package com.grumpy.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private lateinit var headerLine: TextView
    private lateinit var footerHint: TextView
    private val clockFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val alarms = mutableListOf<Alarm>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        AlarmReceiver.ensureChannel(this)
        requestNotifications()
        warnIfExactAlarmsBlocked()
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0A0A0C"))
        }

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
        }

        // Header
        val topRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.addView(TextView(this).apply {
            text = "GRUMPY"
            setTextColor(Color.WHITE)
            textSize = 26f
            letterSpacing = 0.12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        titleBox.addView(TextView(this).apply {
            text = "ALARM"
            setTextColor(Color.parseColor("#C8FF3C"))
            textSize = 26f
            letterSpacing = 0.12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        topRow.addView(titleBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val clock = TextView(this).apply {
            id = View.generateViewId()
            setTextColor(Color.parseColor("#F2F2F5"))
            textSize = 34f
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            text = clockFmt.format(Date())
        }
        topRow.addView(clock)
        content.addView(topRow)

        headerLine = TextView(this).apply {
            setTextColor(Color.parseColor("#8A8A99"))
            textSize = 13f
            setPadding(0, dp(10), 0, dp(22))
        }
        content.addView(headerLine)

        // "New alarm" button
        val addBtn = TextView(this).apply {
            text = "+  SET AN ALARM"
            setTextColor(Color.parseColor("#0A0A0C"))
            textSize = 15f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#C8FF3C"))
            }
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setOnClickListener { showAlarmEditor(null) }
        }
        content.addView(addBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        content.addView(TextView(this).apply {
            text = "YOUR EXCUSES"
            setTextColor(Color.parseColor("#8A8A99"))
            textSize = 11f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(0, dp(26), 0, dp(12))
        })

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listContainer)

        footerHint = TextView(this).apply {
            text = "Hold the button for 3 whole seconds to dismiss. Buttons dodge. Your phone will not have feelings about it."
            setTextColor(Color.parseColor("#55555F"))
            textSize = 11f
            setPadding(0, dp(24), 0, 0)
        }
        content.addView(footerHint)

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        // live clock in header
        val h = android.os.Handler(mainLooper)
        h.post(object : Runnable {
            override fun run() {
                clock.text = clockFmt.format(Date())
                h.postDelayed(this, 1000)
            }
        })
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor("#16161C"))
            setStroke(dp(1), Color.parseColor("#22222C"))
        }
        setPadding(dp(18), dp(16), dp(18), dp(16))
    }

    private fun reload() {
        alarms.clear()
        alarms.addAll(AlarmStore.load(this).sortedBy { it.hour * 60 + it.minute })
        listContainer.removeAllViews()

        headerLine.text = Roasts.headerLine(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

        if (alarms.isEmpty()) {
            footerHint.visibility = View.GONE
            listContainer.addView(card().apply {
                addView(TextView(this@MainActivity).apply {
                    text = "No alarms. Bold strategy."
                    setTextColor(Color.parseColor("#F2F2F5"))
                    textSize = 17f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                })
                addView(TextView(this@MainActivity).apply {
                    text = "Set one and I'll be there, unhappily, to remind you what mornings are."
                    setTextColor(Color.parseColor("#8A8A99"))
                    textSize = 13f
                    setPadding(0, dp(6), 0, 0)
                })
            })
            return
        }

        alarms.forEach { a -> listContainer.addView(rowFor(a)) }
        footerHint.visibility = View.VISIBLE
    }

    private fun rowFor(a: Alarm): View {
        val c = card()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        val timeCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setOnClickListener { showAlarmEditor(a) }
        }
        val displayedTime = run {
            // 12h-ish friendly form
            val hh = if (a.hour % 12 == 0) 12 else a.hour % 12
            val ap = if (a.hour < 12) "AM" else "PM"
            "$hh:" + String.format("%02d", a.minute) + " $ap"
        }
        timeCol.addView(TextView(this).apply {
            text = displayedTime
            setTextColor(if (a.enabled) Color.WHITE else Color.parseColor("#5C5C66"))
            textSize = 40f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        })
        top.addView(timeCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val sw = Switch(this).apply {
            isChecked = a.enabled
            setOnCheckedChangeListener { _, checked ->
                a.enabled = checked
                AlarmStore.save(this@MainActivity, alarms)
                if (checked) AlarmScheduler.schedule(this@MainActivity, a)
                else AlarmScheduler.cancel(this@MainActivity, a)
                reload()
            }
        }
        top.addView(sw)
        c.addView(top)

        val sub = TextView(this).apply {
            val labelBit = if (a.label.isNotBlank()) " \u00b7 ${a.label}" else ""
            val personaBit = Roasts.PERSONALITIES[a.personality] + Roasts.PERSONALITY_EMOJI[a.personality]
            text = "$personaBit$labelBit\n" + Roasts.weekdayTimeText(a)
            setTextColor(Color.parseColor("#8A8A99"))
            textSize = 12f
            setPadding(0, dp(4), 0, 0)
        }
        c.addView(sub)

        c.setOnClickListener { showAlarmEditor(a) }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(12)
        c.layoutParams = lp
        return c
    }

    private fun showAlarmEditor(existing: Alarm?) {
        val ctx = this
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(18), dp(24), dp(8))
        }

        var hour = existing?.hour ?: 7
        var minute = existing?.minute ?: 0
        var personality = existing?.personality ?: 1
        var repeat = existing?.repeatDaily ?: true

        val timeText = TextView(ctx).apply {
            text = String.format("%02d:%02d", hour, minute)
            setTextColor(Color.WHITE)
            textSize = 52f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        root.addView(timeText)

        fun updateTimeText() { timeText.text = String.format("%02d:%02d", hour, minute) }

        val stepper = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun mkBtn(label: String, onClick: () -> Unit) = TextView(ctx).apply {
            text = label
            setTextColor(Color.parseColor("#0A0A0C"))
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#C8FF3C"))
            }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { onClick(); updateTimeText() }
        }
        stepper.addView(mkBtn("-1h") { hour = (hour + 23) % 24 })
        stepper.addView(View(ctx), LinearLayout.LayoutParams(dp(10), 1))
        stepper.addView(mkBtn("+1h") { hour = (hour + 1) % 24 })
        stepper.addView(View(ctx), LinearLayout.LayoutParams(dp(22), 1))
        stepper.addView(mkBtn("-5m") { minute = (minute - 5 + 60) % 60 })
        stepper.addView(View(ctx), LinearLayout.LayoutParams(dp(10), 1))
        stepper.addView(mkBtn("+5m") { minute = (minute + 5) % 60 })
        root.addView(stepper, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        root.addView(TextView(ctx).apply {
            text = "WHO'S WAKING YOU UP"
            setTextColor(Color.parseColor("#8A8A99"))
            textSize = 11f
            letterSpacing = 0.18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(4), dp(22), 0, dp(10))
        })

        val personaRow = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val chips = mutableListOf<TextView>()
        val preview = TextView(ctx).apply {
            setTextColor(Color.parseColor("#8A8A99"))
            textSize = 12f
            setPadding(dp(4), dp(16), dp(4), 0)
        }
        fun refreshPreview() { preview.text = "\u201C" + Roasts.openLine(personality) + "\u201D" }
        fun renderChips() {
            chips.forEachIndexed { i, chip ->
                val selected = i == personality
                chip.background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (selected) Color.parseColor("#C8FF3C") else Color.parseColor("#1F1F28"))
                    setStroke(dp(1), if (selected) Color.parseColor("#C8FF3C") else Color.parseColor("#2C2C36"))
                }
                chip.setTextColor(if (selected) Color.parseColor("#0A0A0C") else Color.parseColor("#F2F2F5"))
            }
            refreshPreview()
        }
        Roasts.PERSONALITIES.forEachIndexed { i, name ->
            val chip = TextView(ctx).apply {
                text = "${Roasts.PERSONALITY_EMOJI[i]}  $name"
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setOnClickListener { personality = i; renderChips() }
            }
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = dp(8)
            personaRow.addView(chip, lp)
            chips.add(chip)
        }
        renderChips()
        root.addView(personaRow)

        val repRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, 0)
        }
        repRow.addView(TextView(ctx).apply {
            text = "Repeat every day"
            setTextColor(Color.WHITE)
            textSize = 15f
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val repSwitch = Switch(ctx).apply {
            isChecked = repeat
            setOnCheckedChangeListener { _, b -> repeat = b }
        }
        repRow.addView(repSwitch)
        root.addView(repRow)

        val scroller = ScrollView(ctx).apply { addView(root) }

        val dlg = AlertDialog.Builder(ctx)
            .setTitle(if (existing == null) "New alarm" else "Edit alarm")
            .setView(scroller)
            .setPositiveButton(if (existing == null) "Set it" else "Save") { _, _ ->
                val target = existing ?: Alarm(
                    id = System.currentTimeMillis(), hour = hour, minute = minute,
                    label = "", enabled = true, personality = personality, repeatDaily = repeat
                )
                target.hour = hour
                target.minute = minute
                target.personality = personality
                target.repeatDaily = repeat
                target.enabled = true
                val store = AlarmStore.load(ctx)
                val idx = store.indexOfFirst { it.id == target.id }
                if (idx >= 0) store[idx] = target else store.add(target)
                AlarmStore.save(ctx, store)
                AlarmScheduler.schedule(ctx, target)
                reload()
            }
            .setNeutralButton(if (existing != null) "Delete" else "Cancel") { _, _ ->
                if (existing != null) {
                    AlarmScheduler.cancel(ctx, existing)
                    val store = AlarmStore.load(ctx)
                    store.removeAll { it.id == existing.id }
                    AlarmStore.save(ctx, store)
                    reload()
                }
            }
            .create()

        dlg.show()
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
        }
    }

    private fun warnIfExactAlarmsBlocked() {
        if (Build.VERSION.SDK_INT >= 31) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                android.widget.Toast.makeText(
                    this,
                    "Alarms may be up to a minute late. Allow exact alarms to fix.",
                    android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
}
