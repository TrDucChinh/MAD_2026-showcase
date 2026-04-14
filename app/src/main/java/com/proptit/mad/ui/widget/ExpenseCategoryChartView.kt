package com.proptit.mad.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.proptit.mad.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class ExpenseCategoryChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var segments: List<Segment> = emptyList()

    private val segmentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val separatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.home_card_white)
        strokeWidth = dp(2f)
    }

    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.home_card_white)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.home_tab_unselected)
        textSize = dp(12f)
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    init {
        setSegments(
            listOf(
                Segment(60f, ContextCompat.getColor(context, R.color.home_blue_gradient_end), "60%"),
                Segment(10f, 0xFF57A4F2.toInt(), "10%"),
                Segment(30f, 0xFFA0CCF8.toInt(), "30%"),
            ),
        )
    }

    fun setSegments(newSegments: List<Segment>) {
        val filtered = newSegments.filter { it.percent > 0f }
        val total = filtered.sumOf { it.percent.toDouble() }.toFloat()
        if (total <= 0f) return
        segments = filtered.map { segment ->
            segment.copy(percent = segment.percent * (100f / total))
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (segments.isEmpty()) return

        val size = min(width, height).toFloat()
        val chartSize = size * 0.9f
        val centerX = width / 2f
        val centerY = height / 2f
        val radius = chartSize / 2f
        val pieRect = RectF(
            centerX - radius,
            centerY - radius,
            centerX + radius,
            centerY + radius,
        )

        // Matches Figma orientation: 60% left/bottom, 10% top-right, 30% right.
        var startAngle = 120f
        for (segment in segments) {
            val sweep = 360f * (segment.percent / 100f)
            segmentPaint.color = segment.color
            canvas.drawArc(pieRect, startAngle, sweep, true, segmentPaint)

            // White separator edges between slices.
            val startRad = Math.toRadians(startAngle.toDouble())
            val endRad = Math.toRadians((startAngle + sweep).toDouble())
            canvas.drawLine(
                centerX,
                centerY,
                centerX + radius * cos(startRad).toFloat(),
                centerY + radius * sin(startRad).toFloat(),
                separatorPaint,
            )
            canvas.drawLine(
                centerX,
                centerY,
                centerX + radius * cos(endRad).toFloat(),
                centerY + radius * sin(endRad).toFloat(),
                separatorPaint,
            )

            val midAngle = startAngle + sweep / 2f
            val labelRadius = radius * 0.62f
            val x = centerX + (labelRadius * cos(Math.toRadians(midAngle.toDouble()))).toFloat()
            val y = centerY + (labelRadius * sin(Math.toRadians(midAngle.toDouble()))).toFloat() + dp(3f)
            canvas.drawText(segment.label, x, y, labelPaint)

            startAngle += sweep
        }
        canvas.drawCircle(centerX, centerY, dp(9f), centerDotPaint)
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    data class Segment(
        val percent: Float,
        val color: Int,
        val label: String,
    )
}
