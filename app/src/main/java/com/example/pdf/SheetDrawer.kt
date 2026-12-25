package com.example.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.BlankStyle

/**
 * Shared Canvas drawing helpers used by both the in-app A4 preview renderer
 * and the PdfDocument exporter so previews and saved PDFs match visually.
 */
object SheetDrawer {

    fun drawBlankSlideContent(
        canvas: Canvas,
        rect: RectF,
        style: BlankStyle,
        lineScale: Float = 1f
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.style = Paint.Style.FILL
        }
        canvas.drawRect(rect, bgPaint)

        when (style) {
            BlankStyle.PLAIN -> Unit

            BlankStyle.RULED -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(203, 213, 225)
                    strokeWidth = (0.75f * lineScale).coerceAtLeast(0.6f)
                }
                val spacing = (rect.height() / 9f).coerceAtLeast(6f * lineScale)
                val padX = rect.width() * 0.04f
                var y = rect.top + spacing
                while (y < rect.bottom - spacing * 0.35f) {
                    canvas.drawLine(rect.left + padX, y, rect.right - padX, y, linePaint)
                    y += spacing
                }
            }

            BlankStyle.GRID -> {
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(214, 224, 236)
                    strokeWidth = (0.6f * lineScale).coerceAtLeast(0.5f)
                }
                val step = (rect.height() / 10f).coerceAtLeast(6f * lineScale)
                var x = rect.left + step
                while (x < rect.right - step * 0.3f) {
                    canvas.drawLine(x, rect.top, x, rect.bottom, gridPaint)
                    x += step
                }
                var y = rect.top + step
                while (y < rect.bottom - step * 0.3f) {
                    canvas.drawLine(rect.left, y, rect.right, y, gridPaint)
                    y += step
                }
            }
        }
    }

    fun drawSlideBorder(
        canvas: Canvas,
        rect: RectF,
        strokeWidth: Float
    ) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 190, 205)
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth.coerceAtLeast(0.6f)
        }
        canvas.drawRect(rect, borderPaint)
    }

    fun drawQuickNoteBox(
        canvas: Canvas,
        rect: RectF,
        scaleToPt: Float
    ) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            style = Paint.Style.STROKE
            strokeWidth = (0.85f * scaleToPt).coerceAtLeast(0.75f)
        }
        val radius = 3.2f * scaleToPt
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        val labelText = "Quick Note"
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = (8.5f * scaleToPt).coerceAtLeast(7f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val textWidth = labelPaint.measureText(labelText)
        val labelLeft = rect.left + 8f * scaleToPt
        val fm = labelPaint.fontMetrics
        val labelBaseline = rect.top - (fm.ascent + fm.descent) / 2f

        // Knockout white pill behind the Quick Note title on the top edge (reference p.12 look).
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val padH = 3.5f * scaleToPt
        canvas.drawRect(
            labelLeft - padH,
            rect.top - 4f * scaleToPt,
            labelLeft + textWidth + padH,
            rect.top + 4f * scaleToPt,
            bgPaint
        )
        canvas.drawText(labelText, labelLeft, labelBaseline, labelPaint)

        // Subtle writing guide dots in the bottom-right corner like the reference output.
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.FILL
        }
        val dotStep = 5.5f * scaleToPt
        val dotRadius = 0.65f * scaleToPt
        for (col in 0 until 5) {
            val countInCol = 5 - col
            for (row in 0 until countInCol) {
                val dx = rect.right - 6f * scaleToPt - col * dotStep
                val dy = rect.bottom - 6f * scaleToPt - row * dotStep
                if (dx > rect.left + 6f * scaleToPt && dy > rect.top + 10f * scaleToPt) {
                    canvas.drawCircle(dx, dy, dotRadius, dotPaint)
                }
            }
        }
    }

    fun drawFooterPageNumber(
        canvas: Canvas,
        pageIndexZeroBased: Int,
        totalPages: Int,
        pageWidthPx: Float,
        footerYCenterPx: Float,
        scaleToPt: Float
    ) {
        val text = "Page ${pageIndexZeroBased + 1} / $totalPages"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = (8f * scaleToPt).coerceAtLeast(6.5f)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val fm = paint.fontMetrics
        val baseline = footerYCenterPx - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, pageWidthPx / 2f, baseline, paint)
    }
}
