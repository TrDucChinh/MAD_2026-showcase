package com.proptit.mad.ui.main.receipt

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

class OcrOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class OcrBox(
        val rect: RectF,
        val label: String = ""
    )

    private val boxes = mutableListOf<OcrBox>()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#402E7DFF") // xanh 25% opacity
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2E7DFF")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2E7DFF")
        textSize = 28f
        style = Paint.Style.FILL
    }

    /**
     * Cập nhật danh sách boxes theo tỷ lệ view (normalized 0..1)
     * @param normalizedBoxes List<OcrBox> với rect trong [0,1]x[0,1]
     */
    fun setBoxes(normalizedBoxes: List<OcrBox>) {
        boxes.clear()
        boxes.addAll(normalizedBoxes)
        invalidate()
    }

    fun clearBoxes() {
        boxes.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        for (box in boxes) {
            val rect = RectF(
                box.rect.left * w,
                box.rect.top * h,
                box.rect.right * w,
                box.rect.bottom * h
            )
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
        }
    }
}
