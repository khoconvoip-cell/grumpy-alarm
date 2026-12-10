package com.grumpy.alarm

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View

/**
 * Hold-to-dismiss. Draws a circular progress ring; the label changes as you hold.
 * Fires once the ring fills.
 */
class HoldButton(ctx: Context) : View(ctx) {

    var onComplete: (() -> Unit)? = null
    var onHoldStart: (() -> Unit)? = null
    var onHoldCancel: (() -> Unit)? = null
    var progressTextProvider: ((Int) -> String)? = null

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    private val trackRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = Color.parseColor("#26262F")
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.parseColor("#0A0A0C")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private var progress = 0f       // 0..1
    private var holding = false
    private var holdStartTime = 0L
    private val holdDurationMs = 3000L
    private var done = false
    private var tauntIndex = 0

    private val rect = RectF()

    init {
        isClickable = true
        setWillNotDraw(false)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val r = (minOf(w, h) / 2f) - 8f
        rect.set(cx - r, cy - r, cx + r, cy + r)

        fill.color = if (holding) Color.parseColor("#C8FF3C") else Color.parseColor("#1B1B23")
        canvas.drawCircle(cx, cy, r - 6f, fill)

        canvas.drawArc(rect, -90f, 360f, false, trackRing)
        ring.color = if (done) Color.parseColor("#FF3D7F") else Color.parseColor("#C8FF3C")
        canvas.drawArc(rect, -90f, progress * 360f, false, ring)

        text.color = if (holding) Color.parseColor("#0A0A0C") else Color.parseColor("#F2F2F5")
        text.textSize = r * 0.34f
        canvas.drawText(if (done) "DONE" else "HOLD", cx, cy + r * 0.12f, text)
        sub.color = if (holding) Color.parseColor("#0A0A0C") else Color.parseColor("#8A8A99")
        sub.textSize = r * 0.16f
        val subText = if (done) "" else if (holding) "${(progress * 100).toInt()}%" else "TO SHUT ME UP"
        canvas.drawText(subText, cx, cy + r * 0.42f, sub)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                if (done) return false
                holding = true
                holdStartTime = System.currentTimeMillis()
                onHoldStart?.invoke()
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                holding = false
                if (!done) {
                    progress = 0f
                    onHoldCancel?.invoke()
                }
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun tick() {
        if (done) return
        if (holding) {
            val elapsed = System.currentTimeMillis() - holdStartTime
            val p = (elapsed.toFloat() / holdDurationMs).coerceIn(0f, 1f)
            if (p != progress) {
                progress = p
                val newIndex = (p * 8).toInt()
                if (newIndex != tauntIndex) {
                    tauntIndex = newIndex
                    progressTextProvider?.invoke(tauntIndex)
                }
                invalidate()
            }
            if (p >= 1f) {
                done = true
                onComplete?.invoke()
            }
        }
    }

    fun reset() {
        done = false
        holding = false
        progress = 0f
        invalidate()
    }
}
