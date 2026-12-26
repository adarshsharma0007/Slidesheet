package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CleanLevel
import com.example.model.ColorMode
import com.example.model.ExportDpi
import com.example.model.ExportState
import com.example.ui.SlideSheetUiState
import com.example.ui.components.SlideSheetStepHeader
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateLine
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSecondary
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlideBlueBright
import com.example.ui.theme.SlideBluePrimary
import com.example.ui.theme.SlideBlueSoft
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PreviewAndSaveScreen(
    state: SlideSheetUiState,
    onRenderPreviewPage: suspend (pageIndex: Int, processed: Boolean, targetLongEdgePx: Int) -> Bitmap?,
    onSetColorMode: (ColorMode) -> Unit,
    onSetSlideBorder: (Boolean) -> Unit,
    onSetBackgroundRemoval: (Boolean) -> Unit,
    onSetCleanLevel: (CleanLevel) -> Unit,
    onSetExportDpi: (ExportDpi) -> Unit,
    onBuildAndSave: () -> Unit,
    onCancelExport: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val totalPages = state.outputPageCount.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { totalPages })
    val scope = rememberCoroutineScope()

    var splitFraction by remember { mutableFloatStateOf(0.45f) }
    var zoomedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val layout = state.currentLayoutResult
    val sheetAspect = layout.pageWidthMm / layout.pageHeightMm
    val settingsKey = "${state.outputSettings}_${state.previewCacheVersion}_${state.layoutConfig}_${state.items.hashCode()}"

    Scaffold(
        containerColor = SlateSurface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .background(PureWhite)
                    .statusBarsPadding()
            ) {
                SlideSheetStepHeader(
                    step = 3,
                    totalSteps = 3,
                    title = "Preview & Save",
                    subtitle = "Drag slider to compare Before & After",
                    onBack = onBack
                )
            }
        },
        bottomBar = {
            Surface(
                color = PureWhite,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onBuildAndSave,
                        enabled = state.finalCount > 0 && state.exportState !is ExportState.Processing,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlideBluePrimary,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("build_and_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SaveAlt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Build & Save PDF",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Swipeable A4 preview pager with Before/After slider
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preview_pager")
            ) { pageIndex ->
                var beforeBmp by remember(pageIndex, state.layoutConfig, state.finalItems) {
                    mutableStateOf<Bitmap?>(null)
                }
                var afterBmp by remember(pageIndex, settingsKey) {
                    mutableStateOf<Bitmap?>(null)
                }
                var loading by remember(pageIndex, settingsKey) { mutableStateOf(true) }

                LaunchedEffect(pageIndex, settingsKey) {
                    loading = true
                    if (beforeBmp == null || beforeBmp?.isRecycled == true) {
                        beforeBmp = onRenderPreviewPage(pageIndex, false, 980)
                    }
                    afterBmp = onRenderPreviewPage(pageIndex, true, 980)
                    loading = false
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = PureWhite,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateLine),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth(if (sheetAspect < 1f) 0.80f else 1f)
                            .aspectRatio(sheetAspect)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            BeforeAfterSplitView(
                                beforeBitmap = beforeBmp,
                                afterBitmap = afterBmp,
                                splitFraction = splitFraction,
                                onSplitChange = { splitFraction = it },
                                isLoading = loading
                            )

                            // Fullscreen zoom button
                            Surface(
                                color = SlideBluePrimary,
                                shape = CircleShape,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        val bmp = afterBmp ?: beforeBmp
                                        if (bmp != null && !bmp.isRecycled) {
                                            zoomedBitmap = bmp
                                        }
                                    }
                                    .testTag("zoom_preview_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fullscreen,
                                        contentDescription = "Zoom preview",
                                        tint = PureWhite,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Page indicator & arrows
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                        scope.launch { pagerState.animateScrollToPage(prev) }
                    },
                    enabled = pagerState.currentPage > 0,
                    modifier = Modifier.testTag("preview_prev_page")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronLeft,
                        contentDescription = "Previous page",
                        tint = if (pagerState.currentPage > 0) SlideBluePrimary else SlateLine
                    )
                }
                Surface(
                    color = SlideBlueSoft,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "Page ${pagerState.currentPage + 1} of $totalPages",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = SlideBluePrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val next = (pagerState.currentPage + 1).coerceAtMost(totalPages - 1)
                        scope.launch { pagerState.animateScrollToPage(next) }
                    },
                    enabled = pagerState.currentPage < totalPages - 1,
                    modifier = Modifier.testTag("preview_next_page")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = "Next page",
                        tint = if (pagerState.currentPage < totalPages - 1) SlideBluePrimary else SlateLine
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Output Options Panel matching reference page 11
            Surface(
                color = PureWhite,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, SlateLine),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Print Color Preset",
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ColorPresetCard(
                            title = "Colour Mode",
                            subtitle = "Keep hue & notes",
                            isBw = false,
                            selected = state.outputSettings.colorMode == ColorMode.COLOUR,
                            testTag = "preset_colour",
                            onClick = { onSetColorMode(ColorMode.COLOUR) },
                            modifier = Modifier.weight(1f)
                        )
                        ColorPresetCard(
                            title = "B&W Mode",
                            subtitle = "Crispest ink saver",
                            isBw = true,
                            selected = state.outputSettings.colorMode == ColorMode.BW,
                            testTag = "preset_bw",
                            onClick = { onSetColorMode(ColorMode.BW) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Slide Border & Background Removal switches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Slide Border",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk
                            )
                            Text(
                                text = "Thin outline around every slide",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        Switch(
                            checked = state.outputSettings.slideBorder,
                            onCheckedChange = onSetSlideBorder,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = SlideBluePrimary
                            ),
                            modifier = Modifier.testTag("slide_border_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background Removal",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk
                            )
                            Text(
                                text = "Convert dark backgrounds to pure white",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        Switch(
                            checked = state.outputSettings.backgroundRemoval,
                            onCheckedChange = onSetBackgroundRemoval,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = SlideBluePrimary
                            ),
                            modifier = Modifier.testTag("background_removal_switch")
                        )
                    }

                    // Normal Clean vs Deep Clean
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Clean Strength",
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CleanLevel.entries.forEach { level ->
                            val selected = state.outputSettings.cleanLevel == level
                            OptionPillButton(
                                title = level.label,
                                subtitle = if (level == CleanLevel.NORMAL) "Balanced strokes" else "Removes specks",
                                selected = selected,
                                enabled = state.outputSettings.backgroundRemoval &&
                                    state.outputSettings.colorMode == ColorMode.BW,
                                testTag = "clean_${level.name.lowercase()}",
                                onClick = { onSetCleanLevel(level) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // DPI quality selector (200 DPI default / 300 DPI)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Export Quality",
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExportDpi.entries.forEach { dpi ->
                            OptionPillButton(
                                title = dpi.label,
                                subtitle = if (dpi == ExportDpi.DPI_200) "Fast & sharp" else "Ultra crisp print",
                                selected = state.outputSettings.dpi == dpi,
                                enabled = true,
                                testTag = "dpi_${dpi.dpi}",
                                onClick = { onSetExportDpi(dpi) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Fullscreen pinch-to-zoom dialog
    zoomedBitmap?.let { bmp ->
        ZoomPreviewDialog(
            bitmap = bmp,
            onDismiss = { zoomedBitmap = null }
        )
    }

    // Export processing modal dialog
    val exportState = state.exportState
    if (exportState is ExportState.Processing) {
        Dialog(
            onDismissRequest = { /* prevent accidental dismiss */ },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(
                color = PureWhite,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_progress_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = SlideBluePrimary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Building A4 PDF",
                        style = MaterialTheme.typography.titleLarge,
                        color = SlateInk
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Processing slide ${exportState.currentSlide.coerceAtLeast(1)} of ${exportState.totalSlides}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val progress = if (exportState.totalSlides > 0) {
                        exportState.currentSlide.toFloat() / exportState.totalSlides.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        color = SlideBluePrimary,
                        trackColor = SlideBlueSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onCancelExport,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("cancel_export_button")
                    ) {
                        Text(text = "Cancel", color = SlateInk)
                    }
                }
            }
        }
    }

    if (exportState is ExportState.Error) {
        AlertDialog(
            onDismissRequest = onDismissError,
            containerColor = PureWhite,
            title = { Text("Could Not Save PDF", color = SlateInk) },
            text = { Text(exportState.message, color = SlateSecondary) },
            confirmButton = {
                TextButton(onClick = onDismissError) {
                    Text("OK", color = SlideBluePrimary)
                }
            }
        )
    }
}

@Composable
private fun BeforeAfterSplitView(
    beforeBitmap: Bitmap?,
    afterBitmap: Bitmap?,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit,
    isLoading: Boolean
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PureWhite)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                    onSplitChange(frac)
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val handleX = (widthPx * splitFraction).roundToInt()

        // Base layer: AFTER (cleaned printable output)
        if (afterBitmap != null && !afterBitmap.isRecycled) {
            Image(
                bitmap = afterBitmap.asImageBitmap(),
                contentDescription = "After cleaning preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Clipped overlay: BEFORE (original slides)
        if (beforeBitmap != null && !beforeBitmap.isRecycled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(right = size.width * splitFraction) {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                Image(
                    bitmap = beforeBitmap.asImageBitmap(),
                    contentDescription = "Before cleaning preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isLoading && afterBitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PureWhite.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = SlideBluePrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Crisp vertical split divider line
        Box(
            modifier = Modifier
                .offset { IntOffset(handleX - 1, 0) }
                .fillMaxHeight()
                .width(2.5.dp)
                .background(SlideBlueBright)
        )

        // Draggable circular arrow handle matching reference page 11
        Surface(
            color = PureWhite,
            shape = CircleShape,
            border = BorderStroke(2.dp, SlideBlueBright),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((handleX - with(density) { 19.dp.toPx() }).roundToInt(), 0) }
                .size(38.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronLeft,
                    contentDescription = null,
                    tint = SlideBluePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = SlideBluePrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // BEFORE / AFTER pill labels at bottom
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = SlateInk.copy(alpha = 0.85f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "BEFORE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Surface(
                color = SlideBluePrimary.copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "AFTER",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ColorPresetCard(
    title: String,
    subtitle: String,
    isBw: Boolean,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.2.dp else 1.dp,
            color = if (selected) SlideBluePrimary else SlateLine
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isBw) {
                                Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF334155)))
                            } else {
                                Brush.horizontalGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED)))
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }

            if (selected) {
                Surface(
                    color = SlideBluePrimary,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, PureWhite),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = PureWhite,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionPillButton(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = if (enabled) 1f else 0.48f
    Surface(
        color = if (selected) SlideBlueSoft else PureWhite,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SlideBluePrimary else SlateLine
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) SlideBluePrimary else SlateInk
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
        }
    }
}

@Composable
private fun ZoomPreviewDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEE0F172A))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        offset = if (newScale > 1.05f) offset + pan else Offset.Zero
                    }
                }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Zoomable preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .background(Color(0x88000000), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close zoom",
                    tint = PureWhite
                )
            }
            Text(
                text = "Pinch to zoom · Drag to pan",
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp)
            )
        }
    }
}
