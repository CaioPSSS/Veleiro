package com.example.controleveleiro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class NavalCockpitView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var headingDeg: Float = 0f
        set(value) { field = VeleiroProtocol.wrap360(value); invalidate() }
    var awaDeg: Float = 0f
        set(value) { field = VeleiroProtocol.wrap180(value); invalidate() }
    var twdDeg: Float = 0f
        set(value) { field = VeleiroProtocol.wrap360(value); invalidate() }
    var rollDeg: Float = 0f
        set(value) { field = value.coerceIn(-45f, 45f); invalidate() }
    var windKnots: Float = 0f
        set(value) { field = value; invalidate() }
    var lemeRealByte: Int = 128
        set(value) { field = value.coerceIn(0, 255); invalidate() }
    var velaRealByte: Int = 0
        set(value) { field = value.coerceIn(0, 255); invalidate() }
    var modoOperacao: ModoOperacao = ModoOperacao.MANUAL
        set(value) { field = value; invalidate() }
    var targetAngleDeg: Int = 0
        set(value) { field = value; invalidate() }
    var gustAliviando: Boolean = false
        set(value) { field = value; invalidate() }
    var sensorsActive: Boolean = false
        set(value) { field = value; invalidate() }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#37474F")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#78909C")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val cardinalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val hullPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CFD8DC")
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val hullFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#263238")
        style = Paint.Style.FILL
    }
    private val boomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#42A5F5")
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }
    private val rudderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66BB6A")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }
    private val awaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00E5FF")
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 3.5f
    }
    private val twdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFB300")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4081")
        style = Paint.Style.FILL
    }
    private val deadZonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2EE53935")
        style = Paint.Style.FILL
    }
    private val textBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val textSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#90A4AE")
        textAlign = Paint.Align.CENTER
    }
    private val clinometerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#263238")
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    private val clinometerDangerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E53935")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val clinometerNeedlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4CAF50")
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }

    private val compassRect = RectF()
    private val clinometerRect = RectF()
    private val hullPath = Path()
    private val arrowPath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w * 0.5f
        val cy = h * 0.43f
        val radius = min(w * 0.42f, h * 0.36f)
        if (radius < 20f) return

        // 1. Cone translúcido da Zona Morta (±45° em torno do vento aparente ou TWD)
        compassRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val windScreenAngle = if (sensorsActive) {
            VeleiroProtocol.wrap360(awaDeg)
        } else {
            VeleiroProtocol.wrap360(twdDeg - headingDeg)
        }
        canvas.drawArc(compassRect, windScreenAngle - 90f - 45f, 90f, true, deadZonePaint)

        // 2. Rosa dos Ventos giratória (Proa do barco fixa para cima = -90° canvas)
        canvas.drawCircle(cx, cy, radius, ringPaint)
        cardinalPaint.textSize = (radius * 0.16f).coerceIn(11f, 22f)

        for (deg in 0 until 360 step 10) {
            val screenDeg = deg - headingDeg - 90f
            val rad = Math.toRadians(screenDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val isMajor = (deg % 30 == 0)
            val innerR = radius * (if (isMajor) 0.86f else 0.92f)
            canvas.drawLine(cx + innerR * cosA, cy + innerR * sinA, cx + radius * cosA, cy + radius * sinA, tickPaint)

            if (deg % 90 == 0) {
                val label = when (deg) {
                    0 -> "N"
                    90 -> "L"
                    180 -> "S"
                    else -> "O"
                }
                cardinalPaint.color = if (deg == 0) Color.parseColor("#FF5252") else Color.parseColor("#CFD8DC")
                val lr = radius * 0.74f
                canvas.drawText(label, cx + lr * cosA, cy + lr * sinA + cardinalPaint.textSize * 0.35f, cardinalPaint)
            }
        }

        // 3. Ponteiro TWD (Âmbar na borda externa)
        val twdScreenRad = Math.toRadians((twdDeg - headingDeg - 90f).toDouble())
        canvas.drawLine(
            cx + radius * 0.94f * cos(twdScreenRad).toFloat(),
            cy + radius * 0.94f * sin(twdScreenRad).toFloat(),
            cx + radius * 1.12f * cos(twdScreenRad).toFloat(),
            cy + radius * 1.12f * sin(twdScreenRad).toFloat(),
            twdPaint
        )

        // 4. Bug do Alvo do Piloto Automático (quando em RUMO ou VENTO)
        if (modoOperacao == ModoOperacao.RUMO || modoOperacao == ModoOperacao.VENTO) {
            val targetRel = if (modoOperacao == ModoOperacao.RUMO) {
                targetAngleDeg.toFloat() - headingDeg
            } else {
                targetAngleDeg.toFloat()
            }
            val tRad = Math.toRadians((targetRel - 90f).toDouble())
            val bx = cx + (radius * 1.03f) * cos(tRad).toFloat()
            val by = cy + (radius * 1.03f) * sin(tRad).toFloat()
            canvas.drawCircle(bx, by, radius * 0.075f, targetPaint)
        }

        // 5. Ponteiro Ciano de Vento Aparente (AWA)
        val awaRad = Math.toRadians((awaDeg - 90f).toDouble())
        val ax1 = cx + radius * 0.96f * cos(awaRad).toFloat()
        val ay1 = cy + radius * 0.96f * sin(awaRad).toFloat()
        val ax2 = cx + radius * 0.56f * cos(awaRad).toFloat()
        val ay2 = cy + radius * 0.56f * sin(awaRad).toFloat()
        canvas.drawLine(ax1, ay1, ax2, ay2, awaPaint)
        arrowPath.reset()
        val tipR = radius * 0.52f
        val wingR = radius * 0.64f
        val wingOff = 0.12
        arrowPath.moveTo(cx + tipR * cos(awaRad).toFloat(), cy + tipR * sin(awaRad).toFloat())
        arrowPath.lineTo(cx + wingR * cos(awaRad + wingOff).toFloat(), cy + wingR * sin(awaRad + wingOff).toFloat())
        arrowPath.lineTo(cx + wingR * cos(awaRad - wingOff).toFloat(), cy + wingR * sin(awaRad - wingOff).toFloat())
        arrowPath.close()
        canvas.drawPath(arrowPath, awaPaint)

        // 6. Silhueta Central do Veleiro + Retranca + Leme Reais
        val boatLen = radius * 0.62f
        val beam = radius * 0.19f
        hullPath.reset()
        hullPath.moveTo(cx, cy - boatLen)
        hullPath.quadTo(cx + beam * 1.15f, cy - boatLen * 0.1f, cx + beam * 0.72f, cy + boatLen * 0.85f)
        hullPath.lineTo(cx - beam * 0.72f, cy + boatLen * 0.85f)
        hullPath.quadTo(cx - beam * 1.15f, cy - boatLen * 0.1f, cx, cy - boatLen)
        hullPath.close()
        canvas.drawPath(hullPath, hullFillPaint)
        canvas.drawPath(hullPath, hullPaint)

        // Retranca real (Vela 0=solta ±78°, Vela 255=caçada ±6°, lado oposto ao vento aparente)
        val velaNorm = velaRealByte / 255f
        val boomAngleMax = 78f - velaNorm * 70f
        val boomSide = if (awaDeg >= 0f) -1f else 1f
        val boomRad = Math.toRadians((90f + boomSide * boomAngleMax).toDouble())
        val mastY = cy - boatLen * 0.18f
        val boomLen = boatLen * 0.78f
        canvas.drawLine(
            cx, mastY,
            cx + boomLen * cos(boomRad).toFloat(),
            mastY + boomLen * sin(boomRad).toFloat(),
            boomPaint
        )

        // Pá do Leme real (lemeRealByte 0..255 -> ±35°)
        val rudderDeg = ((lemeRealByte - 128) / 127f) * 35f
        val rudRad = Math.toRadians((90f - rudderDeg).toDouble())
        val sternY = cy + boatLen * 0.85f
        val rudLen = boatLen * 0.28f
        canvas.drawLine(
            cx, sternY,
            cx + rudLen * cos(rudRad).toFloat(),
            sternY + rudLen * sin(rudRad).toFloat(),
            rudderPaint
        )

        // 7. Leituras Digitais (Topo do instrumento)
        textBigPaint.textSize = (radius * 0.25f).coerceIn(15f, 28f)
        textSubPaint.textSize = (radius * 0.14f).coerceIn(10f, 16f)

        val hdgStr = if (sensorsActive) String.format("%03d°", headingDeg.roundToInt() % 360) else "---°"
        canvas.drawText(hdgStr, cx, cy - radius - 14f, textBigPaint)

        val awaStr = "AWA ${if (awaDeg >= 0) "+" else ""}${awaDeg.roundToInt()}° • ${String.format("%.1f", windKnots)} kt"
        textSubPaint.color = Color.parseColor("#80DEEA")
        canvas.drawText(awaStr, cx, cy + radius + textSubPaint.textSize * 1.15f, textSubPaint)

        // 8. Clinômetro Inferior (-45° .. +45° com marcação crítica ±24°)
        val clinoY = cy + radius + textSubPaint.textSize * 2.5f
        val clinoR = radius * 0.72f
        if (clinoY + 26f < h) {
            clinometerRect.set(cx - clinoR, clinoY - clinoR, cx + clinoR, clinoY + clinoR)
            // Arco de 225° a 315° (-45° a +45° em torno do topo 270°)
            canvas.drawArc(clinometerRect, 225f, 90f, false, clinometerBgPaint)

            // Marcas críticas ±24°
            for (crit in listOf(-24f, 24f)) {
                val cRad = Math.toRadians((270f + crit).toDouble())
                canvas.drawLine(
                    cx + (clinoR - 9f) * cos(cRad).toFloat(),
                    clinoY + (clinoR - 9f) * sin(cRad).toFloat(),
                    cx + (clinoR + 9f) * cos(cRad).toFloat(),
                    clinoY + (clinoR + 9f) * sin(cRad).toFloat(),
                    clinometerDangerPaint
                )
            }

            // Arco ativo de Roll
            val absR = abs(rollDeg)
            clinometerNeedlePaint.color = when {
                gustAliviando -> Color.parseColor("#FF5252")
                absR >= 21f -> Color.parseColor("#FF9800")
                else -> Color.parseColor("#4CAF50")
            }
            canvas.drawArc(clinometerRect, 270f, rollDeg, false, clinometerNeedlePaint)

            textSubPaint.color = if (gustAliviando) Color.parseColor("#FF5252") else Color.parseColor("#CFD8DC")
            val rollLabel = if (gustAliviando) {
                "RAJADA! ${String.format("%.1f", rollDeg)}°"
            } else {
                "Banda: ${String.format("%.1f", rollDeg)}°"
            }
            canvas.drawText(rollLabel, cx, clinoY - clinoR + 22f, textSubPaint)
        }
    }
}
