package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenSoft
import com.example.ui.theme.AccentRed
import com.example.ui.theme.AccentRedSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateLine
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSecondary
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlideBlueBorder
import com.example.ui.theme.SlideBlueBright
import com.example.ui.theme.SlideBlueDark
import com.example.ui.theme.SlideBluePrimary
import com.example.ui.theme.SlideBlueSoft

@Composable
fun HomeScreen(
    isLoadingPdf: Boolean,
    errorMessage: String?,
    onChoosePdf: () -> Unit,
    onDismissError: () -> Unit
) {
    Scaffold(
        containerColor = SlateSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Crisp blue top header matching the brand identity
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(SlideBlueBright, SlideBluePrimary, SlideBlueDark),
                            start = Offset(0f, 0f),
                            end = Offset(1000f, 500f)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .align(Alignment.Center)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = PureWhite.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "SlideSheet",
                                style = MaterialTheme.typography.headlineSmall,
                                color = PureWhite
                            )
                            Text(
                                text = "Lecture slides to printable A4",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(20.dp))

                // Before -> After transformation hero card
                TransformationHeroCard()

                Spacer(modifier = Modifier.height(22.dp))

                // Error feedback banner for empty, damaged, or password-protected PDFs
                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        color = AccentRedSoft,
                        border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("home_error_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Error",
                                tint = AccentRed,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentRed,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissError) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss error",
                                    tint = AccentRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Primary action card
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, SlideBlueBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = SlideBlueSoft,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = SlideBluePrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Start a Printable Sheet",
                            style = MaterialTheme.typography.titleLarge,
                            color = SlateInk,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Pick a lecture slide PDF to remove dark backgrounds, keep handwriting razor-sharp, and arrange multiple slides per A4 page.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = onChoosePdf,
                            enabled = !isLoadingPdf,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlideBluePrimary,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("choose_pdf_button")
                        ) {
                            if (isLoadingPdf) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Opening PDF…",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Choose PDF",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            color = AccentGreenSoft,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = AccentGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "100% on-device · No uploads · Zero ads",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = AccentGreen
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // 3-step guide cards
                Text(
                    text = "How it works",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HowItWorksTile(
                        icon = Icons.Outlined.Layers,
                        title = "Edit Pages",
                        desc = "Drop slides & add blanks",
                        modifier = Modifier.weight(1f)
                    )
                    HowItWorksTile(
                        icon = Icons.Outlined.AutoAwesomeMosaic,
                        title = "Pick Layout",
                        desc = "1 to 10 slides on A4",
                        modifier = Modifier.weight(1f)
                    )
                    HowItWorksTile(
                        icon = Icons.Outlined.Print,
                        title = "Save Ink",
                        desc = "Clean white & save PDF",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Feature guarantee chips
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SlateLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(SlideBlueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = SlideBluePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Original strokes preserved",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk
                            )
                            Text(
                                text = "Adjusts pixel colours only — handwriting, formulas, and diagrams are never redrawn.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun TransformationHeroCard() {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SlideBlueBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
            ) {
                val w = size.width
                val h = size.height

                // Left side: dark blackboard lecture slides stacked
                val darkW = w * 0.40f
                val darkH = h * 0.41f
                val leftX = w * 0.02f

                // Top dark slide
                drawDarkMiniSlide(
                    topLeft = Offset(leftX, h * 0.06f),
                    size = Size(darkW, darkH),
                    strokeAccent = Color(0xFFFDE047)
                )
                // Bottom dark slide
                drawDarkMiniSlide(
                    topLeft = Offset(leftX, h * 0.53f),
                    size = Size(darkW, darkH),
                    strokeAccent = Color(0xFF4ADE80)
                )

                // Center arrow badge
                val cx = w * 0.50f
                val cy = h * 0.50f
                drawCircle(
                    color = SlideBlueSoft,
                    radius = 18.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = SlideBlueBorder,
                    radius = 18.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                val arrowStart = cx - 7.dp.toPx()
                val arrowEnd = cx + 7.dp.toPx()
                drawLine(
                    color = SlideBluePrimary,
                    start = Offset(arrowStart, cy),
                    end = Offset(arrowEnd, cy),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val arrowHead = Path().apply {
                    moveTo(arrowEnd - 4.5.dp.toPx(), cy - 4.5.dp.toPx())
                    lineTo(arrowEnd, cy)
                    lineTo(arrowEnd - 4.5.dp.toPx(), cy + 4.5.dp.toPx())
                }
                drawPath(
                    path = arrowHead,
                    color = SlideBluePrimary,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Right side: crisp white printable A4 sheet with 3 clean slides
                val sheetH = h * 0.94f
                val sheetW = (sheetH * (210f / 297f)).coerceAtMost(w * 0.38f)
                val sheetX = w * 0.78f - sheetW / 2f
                val sheetY = (h - sheetH) / 2f

                drawRoundRect(
                    color = Color(0x140F172A),
                    topLeft = Offset(sheetX + 2.dp.toPx(), sheetY + 3.dp.toPx()),
                    size = Size(sheetW, sheetH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = PureWhite,
                    topLeft = Offset(sheetX, sheetY),
                    size = Size(sheetW, sheetH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = SlideBluePrimary,
                    topLeft = Offset(sheetX, sheetY),
                    size = Size(sheetW, sheetH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = 1.4.dp.toPx())
                )

                val pad = 5.dp.toPx()
                val innerW = sheetW - pad * 2
                val innerGap = 3.5.dp.toPx()
                val slotH = (sheetH - pad * 2 - innerGap * 2 - 6.dp.toPx()) / 3f
                for (i in 0 until 3) {
                    val sy = sheetY + pad + i * (slotH + innerGap)
                    drawRoundRect(
                        color = SlateSurface,
                        topLeft = Offset(sheetX + pad, sy),
                        size = Size(innerW, slotH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFFCBD5E1),
                        topLeft = Offset(sheetX + pad, sy),
                        size = Size(innerW, slotH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                    // Dark ink handwriting lines on pure white
                    drawLine(
                        color = SlateInk,
                        start = Offset(sheetX + pad + 4.dp.toPx(), sy + slotH * 0.38f),
                        end = Offset(sheetX + pad + innerW * 0.72f, sy + slotH * 0.38f),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = SlateSecondary,
                        start = Offset(sheetX + pad + 4.dp.toPx(), sy + slotH * 0.68f),
                        end = Offset(sheetX + pad + innerW * 0.50f, sy + slotH * 0.68f),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // Mini page footer bar
                drawLine(
                    color = SlateMuted,
                    start = Offset(sheetX + sheetW * 0.38f, sheetY + sheetH - 4.dp.toPx()),
                    end = Offset(sheetX + sheetW * 0.62f, sheetY + sheetH - 4.dp.toPx()),
                    strokeWidth = 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dark class slides",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted,
                    modifier = Modifier.padding(start = 6.dp)
                )
                Text(
                    text = "Clean A4 printable",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlideBluePrimary,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDarkMiniSlide(
    topLeft: Offset,
    size: Size,
    strokeAccent: Color
) {
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = topLeft,
        size = size,
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
    )
    drawLine(
        color = strokeAccent,
        start = Offset(topLeft.x + 10.dp.toPx(), topLeft.y + size.height * 0.32f),
        end = Offset(topLeft.x + size.width * 0.65f, topLeft.y + size.height * 0.32f),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0xEEFFFFFF),
        start = Offset(topLeft.x + 10.dp.toPx(), topLeft.y + size.height * 0.56f),
        end = Offset(topLeft.x + size.width * 0.82f, topLeft.y + size.height * 0.56f),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0x9993C5FD),
        start = Offset(topLeft.x + 10.dp.toPx(), topLeft.y + size.height * 0.76f),
        end = Offset(topLeft.x + size.width * 0.48f, topLeft.y + size.height * 0.76f),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}

@Composable
private fun HowItWorksTile(
    icon: ImageVector,
    title: String,
    desc: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SlateLine),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlideBlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SlideBluePrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = SlateInk,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
