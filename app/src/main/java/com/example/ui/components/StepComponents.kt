package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LayoutConfig
import com.example.pdf.LayoutEngine
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateLine
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlideBlueBorder
import com.example.ui.theme.SlideBlueBright
import com.example.ui.theme.SlideBlueDark
import com.example.ui.theme.SlideBluePrimary
import com.example.ui.theme.SlideBlueSoft

/**
 * Clean 3-step top header matching the reference workflow.
 */
@Composable
fun SlideSheetStepHeader(
    step: Int,
    totalSteps: Int = 3,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Surface(
        color = PureWhite,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("header_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = SlateInk
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = SlateInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (trailing != null) {
                    trailing()
                } else {
                    Surface(
                        color = SlideBlueSoft,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Text(
                            text = "$step / $totalSteps",
                            style = MaterialTheme.typography.labelMedium,
                            color = SlideBluePrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (i in 1..totalSteps) {
                    val active = i <= step
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) SlideBluePrimary else SlateLine)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * Shared live vector A4 page diagram powered strictly by LayoutEngine.
 */
@Composable
fun LayoutDiagramCanvas(
    config: LayoutConfig,
    slideAspect: Float,
    modifier: Modifier = Modifier,
    showNumbers: Boolean = false,
    darkSlides: Boolean = false,
    selected: Boolean = false
) {
    val layout = LayoutEngine.computePageLayout(config, slideAspect)
    val pageRatio = layout.pageWidthMm / layout.pageHeightMm

    Canvas(modifier = modifier) {
        val availW = size.width
        val availH = size.height
        if (availW <= 4f || availH <= 4f) return@Canvas

        // Fit A4 sheet centered inside the available canvas area.
        val sheetW: Float
        val sheetH: Float
        if (availW / availH > pageRatio) {
            sheetH = availH * 0.94f
            sheetW = sheetH * pageRatio
        } else {
            sheetW = availW * 0.94f
            sheetH = sheetW / pageRatio
        }

        val originX = (availW - sheetW) / 2f
        val originY = (availH - sheetH) / 2f
        val scale = sheetW / layout.pageWidthMm

        // Subtle sheet drop shadow
        drawRoundRect(
            color = Color(0x180F172A),
            topLeft = Offset(originX + 1.5f.dp.toPx(), originY + 2f.dp.toPx()),
            size = Size(sheetW, sheetH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )

        // Crisp white A4 sheet
        drawRoundRect(
            color = PureWhite,
            topLeft = Offset(originX, originY),
            size = Size(sheetW, sheetH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )

        drawRoundRect(
            color = if (selected) SlideBluePrimary else Color(0xFFCBD5E1),
            topLeft = Offset(originX, originY),
            size = Size(sheetW, sheetH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = if (selected) 1.5.dp.toPx() else 0.8.dp.toPx())
        )

        // Draw slide rectangles at EXACT LayoutEngine positions
        for (slot in layout.slots) {
            val l = originX + slot.rectMm.left * scale
            val t = originY + slot.rectMm.top * scale
            val w = slot.rectMm.width * scale
            val h = slot.rectMm.height * scale

            drawRoundRect(
                color = if (darkSlides) Color(0xFF0F172A) else SlideBlueSoft,
                topLeft = Offset(l, t),
                size = Size(w, h),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )
            drawRoundRect(
                color = if (darkSlides) Color(0xFF334155) else SlideBlueBorder,
                topLeft = Offset(l, t),
                size = Size(w, h),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                style = Stroke(width = 0.7.dp.toPx())
            )

            // Tiny faux content lines so diagrams feel immediately readable like the reference
            val lineColor = if (darkSlides) Color(0x88FFFFFF) else Color(0xAA64748B)
            val linePadX = w * 0.12f
            val lineStroke = (h * 0.06f).coerceIn(1f, 3f)
            drawLine(
                color = if (darkSlides) Color(0xCC93C5FD) else SlideBlueDark.copy(alpha = 0.55f),
                start = Offset(l + linePadX, t + h * 0.28f),
                end = Offset(l + w * 0.65f, t + h * 0.28f),
                strokeWidth = lineStroke
            )
            drawLine(
                color = lineColor,
                start = Offset(l + linePadX, t + h * 0.50f),
                end = Offset(l + w * 0.85f, t + h * 0.50f),
                strokeWidth = lineStroke * 0.75f
            )
            drawLine(
                color = lineColor,
                start = Offset(l + linePadX, t + h * 0.70f),
                end = Offset(l + w * 0.55f, t + h * 0.70f),
                strokeWidth = lineStroke * 0.75f
            )

            if (showNumbers) {
                val badgeR = (minOf(w, h) * 0.22f).coerceIn(3.5.dp.toPx(), 9.dp.toPx())
                drawCircle(
                    color = SlideBluePrimary,
                    radius = badgeR,
                    center = Offset(l + badgeR + 2.dp.toPx(), t + badgeR + 2.dp.toPx())
                )
            }
        }

        // Quick Note box if present
        layout.notesBoxMm?.let { notes ->
            val l = originX + notes.left * scale
            val t = originY + notes.top * scale
            val w = notes.width * scale
            val h = notes.height * scale
            drawRoundRect(
                color = Color(0xFFF1F5F9),
                topLeft = Offset(l, t),
                size = Size(w, h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = SlideBlueBright.copy(alpha = 0.75f),
                topLeft = Offset(l, t),
                size = Size(w, h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                style = Stroke(width = 0.85.dp.toPx())
            )
            // Small header indicator for "Quick Note"
            drawLine(
                color = SlideBlueDark.copy(alpha = 0.65f),
                start = Offset(l + w * 0.1f, t + minOf(h * 0.25f, 5.dp.toPx())),
                end = Offset(l + minOf(w * 0.45f, 24.dp.toPx()), t + minOf(h * 0.25f, 5.dp.toPx())),
                strokeWidth = 1.4.dp.toPx()
            )
        }

        // Subtle footer page number bar
        if (layout.showPageNumbers) {
            val fy = originY + layout.footerYCenterMm * scale
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(originX + sheetW * 0.42f, fy),
                end = Offset(originX + sheetW * 0.58f, fy),
                strokeWidth = 1.2.dp.toPx()
            )
        }
    }
}

@Composable
fun SlideNumberBadge(
    number: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlideBluePrimary,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = PureWhite,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun InfoPill(
    label: String,
    value: String,
    valueColor: Color = SlateInk,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Text(
            text = "$label ",
            style = MaterialTheme.typography.labelMedium,
            color = SlateMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor
        )
    }
}
