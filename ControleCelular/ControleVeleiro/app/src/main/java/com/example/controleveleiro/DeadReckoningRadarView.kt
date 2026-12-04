package com.example.controleveleiro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class DeadReckoningRadarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val trail = ArrayList<Pair<Float, Float>>()
    private var curX = 0f
    private var curY = 0f
    private var headingDeg = 0f
    private var twdDeg = 0f

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2B394A")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#29B6F6")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val homePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66BB6A")
        style = Paint.Style.FILL
    }
    private val boatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFCA28")
        style = Paint.Style.FILL
    }
    private val windPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#90A4AE")
        textSize = 22f
    }
    private val boatPath = Path()

    fun resetOrigin() {
        trail.clear()
        curX = 0f
        curY = 0f
        trail.add(0f to 0f)
        invalidate()
    }

    fun pushStep(dxMeters: Float, dyMeters: Float, heading: Float, twd: Float) {
        curX += dxMeters
        curY += dyMeters
        headingDeg = heading
        twdDeg = twd
        val last = trail.lastOrNull()
        if (last == null || abs(curX - last.first) > 0.35f || abs(curY - last.second) > 0.35f) {
            trail.add(curX to curY)
            if (trail.size > 300) trail.removeAt(0)
        }
        invalidate()
    }

    fun updatePoseOnly(heading: Float, twd: Float) {
        headingDeg = heading
        twdDeg = twd
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = min(w, h) * 0.44f

        // Escala automática (mínimo 25m de raio)
        var maxSpan = 25f
        for (p in trail) {
            maxSpan = max(maxSpan, max(abs(p.first), abs(p.second)) * 1.25f)
        }
        val pxPerMeter = r / maxSpan

        // Grade polar
        canvas.drawCircle(cx, cy, r, gridPaint)
        canvas.drawCircle(cx, cy, r * 0.5f, gridPaint)
        canvas.drawLine(cx - r, cy, cx + r, cy, gridPaint)
        canvas.drawLine(cx, cy - r, cx, cy + r, gridPaint)
        canvas.drawText("N (${maxSpan.toInt()}m)", cx + 6f, cy - r + 20f, labelPaint)

        // Seta de direção do Vento Real (TWD) no canto superior direito
        val wCx = w - 42f
        val wCy = 42f
        val wRad = Math.toRadians((twdDeg - 90f).toDouble())
        canvas.drawCircle(wCx, wCy, 24f, gridPaint)
        canvas.drawLine(
            wCx - 16f * cos(wRad).toFloat(), wCy - 16f * sin(wRad).toFloat(),
            wCx + 16f * cos(wRad).toFloat(), wCy + 16f * sin(wRad).toFloat(),
            windPaint
        )
        canvas.drawText("V", wCx - 7f, wCy + 7f, labelPaint)

        // Ponto HOME (0,0)
        canvas.drawCircle(cx, cy, 7f, homePaint)

        // Rastro estimado
        if (trail.size >= 2) {
            for (i in 1 until trail.size) {
                val p0 = trail[i - 1]
                val p1 = trail[i]
                canvas.drawLine(
                    cx + p0.first * pxPerMeter, cy - p0.second * pxPerMeter,
                    cx + p1.first * pxPerMeter, cy - p1.second * pxPerMeter,
                    trailPaint
                )
            }
        }

        // Barquinho na posição atual
        val bx = cx + curX * pxPerMeter
        val by = cy - curY * pxPerMeter
        val hRad = Math.toRadians((headingDeg - 90f).toDouble())
        val cosH = cos(hRad).toFloat()
        val sinH = sin(hRad).toFloat()
        boatPath.reset()
        boatPath.moveTo(bx + 14f * cosH, by + 14f * sinH)
        boatPath.lineTo(bx - 10f * cosH + 7f * sinH, by - 10f * sinH - 7f * cosH)
        boatPath.lineTo(bx - 10f * cosH - 7f * sinH, by - 10f * sinH + 7f * cosH)
        boatPath.close()
        canvas.drawPath(boatPath, boatPaint)
    }
}
