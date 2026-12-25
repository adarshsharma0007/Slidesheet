package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BlankStyle
import com.example.model.ColourFix
import com.example.model.SheetItem
import com.example.ui.SlideSheetUiState
import com.example.ui.components.InfoPill
import com.example.ui.components.SlideSheetStepHeader
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentRed
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateLine
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlideBlueBorder
import com.example.ui.theme.SlideBluePrimary
import com.example.ui.theme.SlideBlueSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPagesScreen(
    state: SlideSheetUiState,
    onLoadThumbnail: suspend (pdfPageIndex: Int, targetWidthPx: Int) -> Bitmap?,
    onToggleGridList: () -> Unit,
    onToggleSlideRemoved: (itemKey: String) -> Unit,
    onInsertBlank: (targetKey: String, insertBefore: Boolean) -> Unit,
    onChangeBlankStyle: (blankId: String, style: BlankStyle) -> Unit,
    onDeleteBlank: (blankId: String) -> Unit,
    onSetColourFix: (pdfPageIndex: Int, fix: ColourFix) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    BackHandler(onBack = onBack)

    var editingColourSlide by remember { mutableStateOf<SheetItem.Slide?>(null) }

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
                    step = 1,
                    totalSteps = 3,
                    title = "Edit Pages",
                    subtitle = "Tap to remove · Hold for colour fix · + adds blank",
                    onBack = onBack,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            IconButton(
                                onClick = { if (!state.isGridView) onToggleGridList() },
                                modifier = Modifier.testTag("view_grid_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridView,
                                    contentDescription = "Grid view",
                                    tint = if (state.isGridView) SlideBluePrimary else SlateMuted
                                )
                            }
                            IconButton(
                                onClick = { if (state.isGridView) onToggleGridList() },
                                modifier = Modifier.testTag("view_list_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ViewAgenda,
                                    contentDescription = "List view",
                                    tint = if (!state.isGridView) SlideBluePrimary else SlateMuted
                                )
                            }
                        }
                    }
                )

                // Live counter strip matching reference page 7
                Surface(
                    color = PureWhite,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("live_counter_row"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InfoPill(label = "Total:", value = state.totalCount.toString(), valueColor = SlateInk)
                        CounterDot()
                        InfoPill(
                            label = "Removed:",
                            value = state.removedCount.toString(),
                            valueColor = if (state.removedCount > 0) AccentRed else SlateInk
                        )
                        CounterDot()
                        InfoPill(
                            label = "Blank:",
                            value = state.blankCount.toString(),
                            valueColor = if (state.blankCount > 0) AccentGreen else SlateInk
                        )
                        CounterDot()
                        InfoPill(
                            label = "Final:",
                            value = state.finalCount.toString(),
                            valueColor = SlideBluePrimary
                        )
                    }
                }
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
                    val finalCount = state.finalCount
                    val pageWord = if (finalCount == 1) "page" else "pages"
                    Button(
                        onClick = onContinue,
                        enabled = finalCount > 0,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlideBluePrimary,
                            contentColor = PureWhite,
                            disabledContainerColor = SlateLine,
                            disabledContentColor = SlateMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("continue_with_pages_button")
                    ) {
                        Text(
                            text = "Continue with $finalCount $pageWord",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val columns = if (state.isGridView) 2 else 1
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 14.dp,
                bottom = 22.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("edit_pages_grid")
        ) {
            itemsIndexed(
                items = state.items,
                key = { _, item -> item.itemKey }
            ) { _, item ->
                when (item) {
                    is SheetItem.Slide -> {
                        SlideThumbnailItem(
                            item = item,
                            slideAspect = state.slideAspect,
                            isListMode = !state.isGridView,
                            onLoadThumbnail = onLoadThumbnail,
                            onToggleRemoved = { onToggleSlideRemoved(item.itemKey) },
                            onLongPress = { editingColourSlide = item },
                            onInsertBefore = { onInsertBlank(item.itemKey, true) },
                            onInsertAfter = { onInsertBlank(item.itemKey, false) }
                        )
                    }

                    is SheetItem.Blank -> {
                        BlankSlideItem(
                            item = item,
                            slideAspect = state.slideAspect,
                            onChangeStyle = { style -> onChangeBlankStyle(item.id, style) },
                            onDelete = { onDeleteBlank(item.id) },
                            onInsertBefore = { onInsertBlank(item.itemKey, true) },
                            onInsertAfter = { onInsertBlank(item.itemKey, false) }
                        )
                    }
                }
            }
        }
    }

    // Long-press Colour Fix Bottom Sheet
    editingColourSlide?.let { slide ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingColourSlide = null },
            sheetState = sheetState,
            containerColor = PureWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Colour Fix · Slide ${slide.pdfPageIndex + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = SlateInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose how this slide's background is cleaned for printing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                Spacer(modifier = Modifier.height(14.dp))

                ColourFix.entries.forEach { fix ->
                    val isSelected = slide.colourFix == fix
                    Surface(
                        color = if (isSelected) SlideBlueSoft else PureWhite,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) SlideBluePrimary else SlateLine
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                onSetColourFix(slide.pdfPageIndex, fix)
                                editingColourSlide = null
                            }
                            .testTag("colour_fix_${fix.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = SlideBluePrimary)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fix.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SlateInk
                                )
                                Text(
                                    text = fix.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CounterDot() {
    Text(
        text = "  ·  ",
        style = MaterialTheme.typography.labelMedium,
        color = SlateMuted
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SlideThumbnailItem(
    item: SheetItem.Slide,
    slideAspect: Float,
    isListMode: Boolean,
    onLoadThumbnail: suspend (Int, Int) -> Bitmap?,
    onToggleRemoved: () -> Unit,
    onLongPress: () -> Unit,
    onInsertBefore: () -> Unit,
    onInsertAfter: () -> Unit
) {
    val thumbWidth = if (isListMode) 560 else 360
    var thumbnail by remember(item.pdfPageIndex, thumbWidth) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.pdfPageIndex, thumbWidth) {
        thumbnail = onLoadThumbnail(item.pdfPageIndex, thumbWidth)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = Color(0xFF0F172A),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                width = if (item.removed) 2.dp else 1.dp,
                color = if (item.removed) AccentRed else SlateLine
            ),
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(slideAspect.coerceIn(0.6f, 2.2f))
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onToggleRemoved,
                    onLongClick = onLongPress
                )
                .testTag("slide_card_${item.pdfPageIndex}")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val bmp = thumbnail
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Slide ${item.pdfPageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PureWhite)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFE2E8F0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${item.pdfPageIndex + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            color = SlateMuted
                        )
                    }
                }

                // Red removal overlay when removed
                if (item.removed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(AccentRed.copy(alpha = 0.50f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = AccentRed,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "Removed · Tap to restore",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Top-left slide number badge + optional ColourFix tag
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = SlateInk.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${item.pdfPageIndex + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (item.colourFix != ColourFix.AUTO && !item.removed) {
                        Surface(
                            color = if (item.colourFix == ColourFix.KEEP) {
                                Color(0xFF0EA5E9)
                            } else {
                                Color(0xFF7C3AED)
                            },
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (item.colourFix == ColourFix.KEEP) "Keep" else "Invert",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Top-right kept/removed checkmark indicator matching reference
                Surface(
                    color = if (item.removed) AccentRed else SlideBluePrimary,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, PureWhite),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (item.removed) Icons.Filled.Close else Icons.Filled.Check,
                            contentDescription = if (item.removed) "Removed" else "Included",
                            tint = PureWhite,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        // Green circular '+' button on LEFT edge (insert blank before) — 48dp touch target
        EdgePlusButton(
            contentDescription = "Insert blank slide before slide ${item.pdfPageIndex + 1}",
            testTag = "insert_before_${item.pdfPageIndex}",
            onClick = onInsertBefore,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-18).dp)
        )

        // Green circular '+' button on RIGHT edge (insert blank after) — 48dp touch target
        EdgePlusButton(
            contentDescription = "Insert blank slide after slide ${item.pdfPageIndex + 1}",
            testTag = "insert_after_${item.pdfPageIndex}",
            onClick = onInsertAfter,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 18.dp)
        )
    }
}

@Composable
private fun BlankSlideItem(
    item: SheetItem.Blank,
    slideAspect: Float,
    onChangeStyle: (BlankStyle) -> Unit,
    onDelete: () -> Unit,
    onInsertBefore: () -> Unit,
    onInsertAfter: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = PureWhite,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, AccentGreen.copy(alpha = 0.7f)),
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(slideAspect.coerceIn(0.6f, 2.2f))
                .testTag("blank_card_${item.id}")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Live pattern preview matching the exported blank slide style
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when (item.style) {
                        BlankStyle.PLAIN -> Unit
                        BlankStyle.RULED -> {
                            val step = size.height / 7f
                            var y = step
                            while (y < size.height - step * 0.4f) {
                                drawLine(
                                    color = Color(0xFFCBD5E1),
                                    start = Offset(10.dp.toPx(), y),
                                    end = Offset(size.width - 10.dp.toPx(), y),
                                    strokeWidth = 1.dp.toPx()
                                )
                                y += step
                            }
                        }
                        BlankStyle.GRID -> {
                            val step = size.height / 7f
                            var x = step
                            while (x < size.width - step * 0.3f) {
                                drawLine(
                                    color = Color(0xFFD6E0EC),
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 0.8.dp.toPx()
                                )
                                x += step
                            }
                            var y = step
                            while (y < size.height - step * 0.3f) {
                                drawLine(
                                    color = Color(0xFFD6E0EC),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 0.8.dp.toPx()
                                )
                                y += step
                            }
                        }
                    }
                }

                // Top header: Blank tag + delete icon button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(start = 8.dp, end = 0.dp, top = 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = AccentGreen,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Blank",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_blank_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete blank slide",
                            tint = AccentRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Bottom compact style chips: Plain / Ruled / Grid
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BlankStyle.entries.forEach { style ->
                        val active = item.style == style
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (active) SlideBluePrimary else PureWhite.copy(alpha = 0.92f)
                                )
                                .clickable { onChangeStyle(style) }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) PureWhite else SlateInk,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        EdgePlusButton(
            contentDescription = "Insert blank slide before",
            testTag = "insert_before_${item.itemKey}",
            onClick = onInsertBefore,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-18).dp)
        )
        EdgePlusButton(
            contentDescription = "Insert blank slide after",
            testTag = "insert_after_${item.itemKey}",
            onClick = onInsertAfter,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 18.dp)
        )
    }
}

@Composable
private fun EdgePlusButton(
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Surface(
            color = AccentGreen,
            shape = CircleShape,
            border = BorderStroke(2.dp, PureWhite),
            shadowElevation = 2.dp,
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = contentDescription,
                    tint = PureWhite,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
