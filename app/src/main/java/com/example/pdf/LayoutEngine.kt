package com.example.pdf

import com.example.model.LayoutConfig
import com.example.model.NotesArea
import com.example.model.PageOrientation
import com.example.model.SlideOrder
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min

/**
 * Axis-aligned rectangle measured in millimeters on an A4 page.
 */
data class RectMm(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    fun toPointsRect(): RectPt = RectPt(
        left = LayoutEngine.mmToPt(left),
        top = LayoutEngine.mmToPt(top),
        width = LayoutEngine.mmToPt(width),
        height = LayoutEngine.mmToPt(height)
    )
}

/**
 * Axis-aligned rectangle measured in PDF points (1/72 inch).
 */
data class RectPt(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

data class SlideSlot(
    val indexOnPage: Int,
    val row: Int,
    val col: Int,
    val rectMm: RectMm
)

data class PageLayoutResult(
    val pageWidthMm: Float,
    val pageHeightMm: Float,
    val pageWidthPt: Float,
    val pageHeightPt: Float,
    val drawWidthMm: Float,
    val drawHeightMm: Float,
    val slots: List<SlideSlot>,
    val notesBoxMm: RectMm?,
    val footerYCenterMm: Float,
    val showPageNumbers: Boolean,
    val perPage: Int
) {
    val drawWidthCm: Float get() = drawWidthMm / 10f
    val drawHeightCm: Float get() = drawHeightMm / 10f
    val isTooNarrow: Boolean get() = drawWidthCm < LayoutConfig.MIN_READABLE_WIDTH_CM

    fun pageCount(finalSlideCount: Int): Int {
        if (finalSlideCount <= 0) return 0
        return ceil(finalSlideCount.toDouble() / perPage.toDouble()).toInt()
    }

    fun formatDimensionsCm(): String {
        return String.format(Locale.US, "%.1f × %.1f cm", drawWidthCm, drawHeightCm)
    }
}

/**
 * SINGLE shared layout math engine used by BOTH the live previews and PDF export.
 */
object LayoutEngine {

    private const val PT_PER_INCH = 72f
    private const val MM_PER_INCH = 25.4f

    fun mmToPt(mm: Float): Float = mm * PT_PER_INCH / MM_PER_INCH

    fun computePageLayout(
        config: LayoutConfig,
        slideAspect: Float
    ): PageLayoutResult {
        val safeAspect = if (slideAspect.isFinite() && slideAspect > 0.05f) {
            slideAspect
        } else {
            16f / 9f
        }

        val isLandscape = config.orientation == PageOrientation.LANDSCAPE
        val pageW = if (isLandscape) LayoutConfig.A4_LONG_MM else LayoutConfig.A4_SHORT_MM
        val pageH = if (isLandscape) LayoutConfig.A4_SHORT_MM else LayoutConfig.A4_LONG_MM
        val pageWPt = if (isLandscape) LayoutConfig.A4_LONG_PT else LayoutConfig.A4_SHORT_PT
        val pageHPt = if (isLandscape) LayoutConfig.A4_SHORT_PT else LayoutConfig.A4_LONG_PT

        val margin = config.marginMm.coerceIn(0f, 30f)
        val gap = config.gapMm.coerceIn(0f, 20f)
        val footer = if (config.showPageNumbers) config.footerMm else 0f
        val rows = config.rows.coerceAtLeast(1)
        val cols = config.cols.coerceAtLeast(1)

        val contentW = (pageW - 2f * margin).coerceAtLeast(10f)
        var contentH = (pageH - 2f * margin - footer).coerceAtLeast(10f)

        val effectiveNotesArea = config.notesArea
        val hasFixedNotesBelow = effectiveNotesArea == NotesArea.BELOW_FIXED
        val notesFixedH = config.fixedNotesHeightMm.coerceIn(15f, contentH * 0.45f)

        if (hasFixedNotesBelow) {
            contentH = (contentH - notesFixedH - gap).coerceAtLeast(10f)
        }

        val baseCellW = ((contentW - (cols - 1) * gap) / cols).coerceAtLeast(1f)
        val baseCellH = ((contentH - (rows - 1) * gap) / rows).coerceAtLeast(1f)

        var drawW: Float
        var drawH: Float
        val actualCellW: Float
        val actualCellH: Float
        val notesBox: RectMm?

        when (effectiveNotesArea) {
            NotesArea.SIDE -> {
                // Fit slides by available row height first, then cap to 72% of width so side notes always have room.
                val maxSlideTotalW = (contentW - gap - 25f).coerceAtLeast(10f)
                val maxCellWForSide = ((maxSlideTotalW - (cols - 1) * gap) / cols).coerceAtLeast(1f)
                drawW = min(maxCellWForSide, baseCellH * safeAspect)
                drawH = drawW / safeAspect
                if (drawH > baseCellH) {
                    drawH = baseCellH
                    drawW = drawH * safeAspect
                }
                actualCellW = drawW
                actualCellH = baseCellH

                val slidesTotalW = cols * actualCellW + (cols - 1) * gap
                val notesLeft = margin + slidesTotalW + gap
                val notesW = (pageW - margin - notesLeft).coerceAtLeast(10f)
                notesBox = RectMm(
                    left = notesLeft,
                    top = margin,
                    width = notesW,
                    height = contentH
                )
            }

            NotesArea.BELOW_FILL -> {
                // Reserve at least 35mm for the Quick Note box if custom grid is very tall.
                val usableMaxH = (contentH - gap - 20f).coerceAtLeast(10f)
                val cellHLimit = ((usableMaxH - (rows - 1) * gap) / rows).coerceAtLeast(1f)
                drawW = min(baseCellW, cellHLimit * safeAspect)
                drawH = drawW / safeAspect

                // Place rows from the top with no extra vertical spacing (Template 8 rule).
                actualCellW = baseCellW
                actualCellH = if (config.packTopForFillNotes) drawH else drawH
                val slidesTotalH = rows * actualCellH + (rows - 1) * gap
                val notesTop = margin + slidesTotalH + gap
                val notesH = (margin + contentH - notesTop).coerceAtLeast(10f)
                notesBox = RectMm(
                    left = margin,
                    top = notesTop,
                    width = contentW,
                    height = notesH
                )
            }

            NotesArea.BELOW_FIXED -> {
                drawW = min(baseCellW, baseCellH * safeAspect)
                drawH = drawW / safeAspect
                actualCellW = baseCellW
                actualCellH = baseCellH
                val notesTop = margin + contentH + gap
                notesBox = RectMm(
                    left = margin,
                    top = notesTop,
                    width = contentW,
                    height = notesFixedH
                )
            }

            NotesArea.NONE -> {
                drawW = min(baseCellW, baseCellH * safeAspect)
                drawH = drawW / safeAspect
                actualCellW = baseCellW
                actualCellH = baseCellH
                notesBox = null
            }
        }

        val perPage = rows * cols
        val slots = ArrayList<SlideSlot>(perPage)
        for (i in 0 until perPage) {
            val row: Int
            val col: Int
            if (config.order == SlideOrder.ROW_WISE) {
                row = i / cols
                col = i % cols
            } else {
                col = i / rows
                row = i % rows
            }

            val cellX = margin + col * (actualCellW + gap)
            val cellY = margin + row * (actualCellH + gap)

            // Centre each slide within its cell without stretching or cropping.
            val slideLeft = cellX + (actualCellW - drawW) / 2f
            val slideTop = cellY + (actualCellH - drawH) / 2f

            slots.add(
                SlideSlot(
                    indexOnPage = i,
                    row = row,
                    col = col,
                    rectMm = RectMm(
                        left = slideLeft,
                        top = slideTop,
                        width = drawW,
                        height = drawH
                    )
                )
            )
        }

        val footerYCenterMm = pageH - margin - (footer / 2f)

        return PageLayoutResult(
            pageWidthMm = pageW,
            pageHeightMm = pageH,
            pageWidthPt = pageWPt,
            pageHeightPt = pageHPt,
            drawWidthMm = drawW,
            drawHeightMm = drawH,
            slots = slots,
            notesBoxMm = notesBox,
            footerYCenterMm = footerYCenterMm,
            showPageNumbers = config.showPageNumbers,
            perPage = perPage
        )
    }

    fun formatSummaryText(
        layout: PageLayoutResult,
        finalSlideCount: Int
    ): String {
        val pages = layout.pageCount(finalSlideCount)
        val pageWord = if (pages == 1) "page" else "pages"
        return "${layout.perPage} per page · $pages $pageWord · ${layout.formatDimensionsCm()} each"
    }
}
