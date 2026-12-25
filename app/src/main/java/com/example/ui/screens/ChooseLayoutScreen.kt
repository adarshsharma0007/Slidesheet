package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CropLandscape
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LayoutTemplate
import com.example.model.NotesArea
import com.example.model.PageOrientation
import com.example.model.SLIDE_SHEET_TEMPLATES
import com.example.model.SlideOrder
import com.example.model.TemplateFilter
import com.example.pdf.LayoutEngine
import com.example.ui.SlideSheetUiState
import com.example.ui.components.LayoutDiagramCanvas
import com.example.ui.components.SlideSheetStepHeader
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentAmberSoft
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SlateLine
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateSecondary
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlideBlueBorder
import com.example.ui.theme.SlideBluePrimary
import com.example.ui.theme.SlideBlueSoft
import kotlin.math.roundToInt

@Composable
fun ChooseLayoutScreen(
    state: SlideSheetUiState,
    onSelectTab: (isCustom: Boolean) -> Unit,
    onSelectFilter: (TemplateFilter) -> Unit,
    onSelectTemplate: (Int) -> Unit,
    onResetCustom: () -> Unit,
    onSetOrientation: (PageOrientation) -> Unit,
    onSetRows: (Int) -> Unit,
    onSetCols: (Int) -> Unit,
    onSetMarginMm: (Float) -> Unit,
    onSetGapMm: (Float) -> Unit,
    onSetSlideOrder: (SlideOrder) -> Unit,
    onSetShowPageNumbers: (Boolean) -> Unit,
    onSetNotesArea: (NotesArea) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    BackHandler(onBack = onBack)

    val currentLayout = state.currentLayoutResult
    val outputPages = currentLayout.pageCount(state.finalCount)
    val pageLabel = if (outputPages == 1) "page" else "pages"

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
                    step = 2,
                    totalSteps = 3,
                    title = "Choose Layout",
                    subtitle = "${state.finalCount} slides · $outputPages A4 $pageLabel",
                    onBack = onBack,
                    trailing = if (state.isCustomLayoutTab) {
                        {
                            TextButton(
                                onClick = onResetCustom,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .testTag("custom_reset_button")
                            ) {
                                Text(
                                    text = "Reset",
                                    color = SlideBluePrimary,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    } else null
                )

                // Templates / Custom tab bar matching reference page 8
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LayoutTabButton(
                        title = "Templates",
                        icon = Icons.Outlined.GridView,
                        selected = !state.isCustomLayoutTab,
                        testTag = "tab_templates",
                        onClick = { onSelectTab(false) },
                        modifier = Modifier.weight(1f)
                    )
                    LayoutTabButton(
                        title = "Custom",
                        icon = Icons.Outlined.DashboardCustomize,
                        selected = state.isCustomLayoutTab,
                        testTag = "tab_custom",
                        onClick = { onSelectTab(true) },
                        modifier = Modifier.weight(1f)
                    )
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
                    Button(
                        onClick = onContinue,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlideBluePrimary,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("continue_to_preview_button")
                    ) {
                        Text(
                            text = "Preview $outputPages A4 $pageLabel",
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
        if (!state.isCustomLayoutTab) {
            TemplatesTabContent(
                state = state,
                onSelectFilter = onSelectFilter,
                onSelectTemplate = onSelectTemplate,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            CustomLayoutTabContent(
                state = state,
                onSetOrientation = onSetOrientation,
                onSetRows = onSetRows,
                onSetCols = onSetCols,
                onSetMarginMm = onSetMarginMm,
                onSetGapMm = onSetGapMm,
                onSetSlideOrder = onSetSlideOrder,
                onSetShowPageNumbers = onSetShowPageNumbers,
                onSetNotesArea = onSetNotesArea,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}

@Composable
private fun LayoutTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) SlideBlueSoft else PureWhite,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SlideBluePrimary else SlateLine
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) SlideBluePrimary else SlateMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) SlideBluePrimary else SlateSecondary
            )
        }
    }
}

@Composable
private fun TemplatesTabContent(
    state: SlideSheetUiState,
    onSelectFilter: (TemplateFilter) -> Unit,
    onSelectTemplate: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = SLIDE_SHEET_TEMPLATES.filter { template ->
        when (state.templateFilter) {
            TemplateFilter.ALL -> true
            TemplateFilter.GRID -> !template.hasQuickNote
            TemplateFilter.QUICK_NOTE -> template.hasQuickNote
        }
    }

    Column(modifier = modifier) {
        // Filter chips matching reference page 8
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TemplateFilter.entries.forEach { filter ->
                val selected = state.templateFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SlideBluePrimary,
                        selectedLabelColor = PureWhite,
                        containerColor = PureWhite,
                        labelColor = SlateSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = SlateLine,
                        selectedBorderColor = SlideBluePrimary
                    ),
                    modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { template ->
                TemplateCard(
                    template = template,
                    slideAspect = state.slideAspect,
                    finalCount = state.finalCount,
                    selected = state.selectedTemplateId == template.id,
                    onClick = { onSelectTemplate(template.id) }
                )
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: LayoutTemplate,
    slideAspect: Float,
    finalCount: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val computed = LayoutEngine.computePageLayout(template.config, slideAspect)
    val pages = computed.pageCount(finalCount)
    val pagesText = if (pages == 1) "1 page" else "$pages pages"

    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (selected) 2.2.dp else 1.dp,
            color = if (selected) SlideBluePrimary else SlateLine
        ),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("template_card_${template.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SlateInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Surface(
                        color = SlideBluePrimary,
                        shape = CircleShape,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                } else if (template.badge != null) {
                    Surface(
                        color = if (template.hasQuickNote) SlideBlueSoft else Color(0xFFECFDF5),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = template.badge,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (template.hasQuickNote) SlideBluePrimary else AccentGreen,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real A4 vector diagram powered by LayoutEngine
            LayoutDiagramCanvas(
                config = template.config,
                slideAspect = slideAspect,
                selected = selected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = template.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) SlideBluePrimary else SlateSecondary,
                maxLines = 1
            )
            Text(
                text = "${computed.formatDimensionsCm()} · $pagesText",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CustomLayoutTabContent(
    state: SlideSheetUiState,
    onSetOrientation: (PageOrientation) -> Unit,
    onSetRows: (Int) -> Unit,
    onSetCols: (Int) -> Unit,
    onSetMarginMm: (Float) -> Unit,
    onSetGapMm: (Float) -> Unit,
    onSetSlideOrder: (SlideOrder) -> Unit,
    onSetShowPageNumbers: (Boolean) -> Unit,
    onSetNotesArea: (NotesArea) -> Unit,
    modifier: Modifier = Modifier
) {
    val config = state.layoutConfig
    val layout = state.currentLayoutResult
    val summary = LayoutEngine.formatSummaryText(layout, state.finalCount)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Live page diagram card matching reference page 10
        Surface(
            color = PureWhite,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SlideBlueBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LayoutDiagramCanvas(
                    config = config,
                    slideAspect = state.slideAspect,
                    showNumbers = true,
                    darkSlides = true,
                    selected = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SlateInk,
                    modifier = Modifier.testTag("custom_layout_summary")
                )
            }
        }

        // Narrow slide readability warning (< 6 cm)
        AnimatedVisibility(visible = layout.isTooNarrow) {
            Surface(
                color = AccentAmberSoft,
                border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .testTag("narrow_slide_warning")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Warning",
                        tint = AccentAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Slides are ${layout.formatDimensionsCm()} — narrower than 6.0 cm. Small text or formulas may be hard to read.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateInk
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Controls Card
        Surface(
            color = PureWhite,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SlateLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Orientation
                Text(
                    text = "Page orientation",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateInk
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChoiceOptionButton(
                        label = "Portrait",
                        icon = Icons.Outlined.CropPortrait,
                        selected = config.orientation == PageOrientation.PORTRAIT,
                        testTag = "orientation_portrait",
                        onClick = { onSetOrientation(PageOrientation.PORTRAIT) },
                        modifier = Modifier.weight(1f)
                    )
                    ChoiceOptionButton(
                        label = "Landscape",
                        icon = Icons.Outlined.CropLandscape,
                        selected = config.orientation == PageOrientation.LANDSCAPE,
                        testTag = "orientation_landscape",
                        onClick = { onSetOrientation(PageOrientation.LANDSCAPE) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Rows & Columns steppers
                Text(
                    text = "Slides on each sheet",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StepperControl(
                        label = "Rows",
                        value = config.rows,
                        min = 1,
                        max = 6,
                        testTagPrefix = "rows",
                        onValueChange = onSetRows,
                        modifier = Modifier.weight(1f)
                    )
                    StepperControl(
                        label = "Columns",
                        value = config.cols,
                        min = 1,
                        max = 4,
                        testTagPrefix = "cols",
                        onValueChange = onSetCols,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Margin slider (5-15 mm)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Margin",
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk
                    )
                    Text(
                        text = "${config.marginMm.roundToInt()} mm",
                        style = MaterialTheme.typography.labelLarge,
                        color = SlideBluePrimary
                    )
                }
                Slider(
                    value = config.marginMm,
                    onValueChange = { onSetMarginMm(it.roundToInt().toFloat()) },
                    valueRange = 5f..15f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = SlideBluePrimary,
                        activeTrackColor = SlideBluePrimary
                    ),
                    modifier = Modifier.testTag("margin_slider")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Gap slider (0-10 mm)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gap between slides",
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk
                    )
                    Text(
                        text = "${config.gapMm.roundToInt()} mm",
                        style = MaterialTheme.typography.labelLarge,
                        color = SlideBluePrimary
                    )
                }
                Slider(
                    value = config.gapMm,
                    onValueChange = { onSetGapMm(it.roundToInt().toFloat()) },
                    valueRange = 0f..10f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = SlideBluePrimary,
                        activeTrackColor = SlideBluePrimary
                    ),
                    modifier = Modifier.testTag("gap_slider")
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Order: Row-wise / Column-wise
                Text(
                    text = "Slide order",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateInk
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SlideOrder.entries.forEach { order ->
                        ChoiceOptionButton(
                            label = order.label,
                            icon = null,
                            selected = config.order == order,
                            testTag = "order_${order.name.lowercase()}",
                            onClick = { onSetSlideOrder(order) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Notes area: None / Below / Side
                Text(
                    text = "Notes area (Quick Note)",
                    style = MaterialTheme.typography.titleSmall,
                    color = SlateInk
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isBelow = config.notesArea == NotesArea.BELOW_FIXED || config.notesArea == NotesArea.BELOW_FILL
                    ChoiceOptionButton(
                        label = "None",
                        icon = null,
                        selected = config.notesArea == NotesArea.NONE,
                        testTag = "notes_none",
                        onClick = { onSetNotesArea(NotesArea.NONE) },
                        modifier = Modifier.weight(1f)
                    )
                    ChoiceOptionButton(
                        label = "Below",
                        icon = null,
                        selected = isBelow,
                        testTag = "notes_below",
                        onClick = { onSetNotesArea(NotesArea.BELOW_FIXED) },
                        modifier = Modifier.weight(1f)
                    )
                    ChoiceOptionButton(
                        label = "Side",
                        icon = null,
                        selected = config.notesArea == NotesArea.SIDE,
                        testTag = "notes_side",
                        onClick = { onSetNotesArea(NotesArea.SIDE) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Page numbers toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Page numbers",
                            style = MaterialTheme.typography.titleSmall,
                            color = SlateInk
                        )
                        Text(
                            text = "Show footer like Page 1 / 5",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                    Switch(
                        checked = config.showPageNumbers,
                        onCheckedChange = onSetShowPageNumbers,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = SlideBluePrimary
                        ),
                        modifier = Modifier.testTag("page_numbers_switch")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun ChoiceOptionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) SlideBlueSoft else PureWhite,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SlideBluePrimary else SlateLine
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) SlideBluePrimary else SlateMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) SlideBluePrimary else SlateSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StepperControl(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    testTagPrefix: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SlateLine),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = { if (value > min) onValueChange(value - 1) },
                    enabled = value > min,
                    modifier = Modifier.testTag("${testTagPrefix}_minus")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Decrease $label",
                        tint = if (value > min) SlideBluePrimary else SlateLine
                    )
                }
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = SlateInk
                )
                IconButton(
                    onClick = { if (value < max) onValueChange(value + 1) },
                    enabled = value < max,
                    modifier = Modifier.testTag("${testTagPrefix}_plus")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Increase $label",
                        tint = if (value < max) SlideBluePrimary else SlateLine
                    )
                }
            }
        }
    }
}
