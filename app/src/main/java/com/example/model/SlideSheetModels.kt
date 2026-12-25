package com.example.model

import android.net.Uri
import java.util.UUID

/**
 * Per-slide colour correction override.
 */
enum class ColourFix(val label: String, val subtitle: String) {
    AUTO("Auto", "Detect dark or light background automatically"),
    INVERT("Invert", "Force dark-background removal"),
    KEEP("Keep Original", "Best for photos, charts, or light title slides")
}

/**
 * Visual style for inserted blank note slides.
 */
enum class BlankStyle(val label: String) {
    PLAIN("Plain"),
    RULED("Ruled"),
    GRID("Grid")
}

/**
 * Ordered list item representing either a PDF slide or an inserted blank slide.
 */
sealed class SheetItem {
    abstract val itemKey: String

    data class Slide(
        val pdfPageIndex: Int,
        val removed: Boolean = false,
        val colourFix: ColourFix = ColourFix.AUTO
    ) : SheetItem() {
        override val itemKey: String get() = "slide_$pdfPageIndex"
    }

    data class Blank(
        val id: String = UUID.randomUUID().toString(),
        val style: BlankStyle = BlankStyle.PLAIN
    ) : SheetItem() {
        override val itemKey: String get() = "blank_$id"
    }
}

enum class PageOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class SlideOrder(val label: String) {
    ROW_WISE("Row-wise"),
    COLUMN_WISE("Column-wise")
}

enum class NotesArea(val label: String) {
    NONE("None"),
    BELOW_FIXED("Below"),
    BELOW_FILL("Below (Fill)"),
    SIDE("Side")
}

enum class ColorMode(val label: String) {
    BW("B&W"),
    COLOUR("Colour")
}

enum class CleanLevel(val label: String, val lowThreshold: Float, val highThreshold: Float) {
    NORMAL("Normal Clean", 40f, 150f),
    DEEP("Deep Clean", 70f, 160f)
}

enum class ExportDpi(val dpi: Int, val label: String) {
    DPI_200(200, "200 DPI"),
    DPI_300(300, "300 DPI")
}

enum class TemplateFilter(val label: String) {
    ALL("All"),
    GRID("Grid"),
    QUICK_NOTE("Quick Note")
}

/**
 * Shared configuration describing how slides are placed on each A4 sheet.
 */
data class LayoutConfig(
    val rows: Int = 3,
    val cols: Int = 1,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val marginMm: Float = DEFAULT_MARGIN_MM,
    val gapMm: Float = DEFAULT_GAP_MM,
    val footerMm: Float = DEFAULT_FOOTER_MM,
    val order: SlideOrder = SlideOrder.COLUMN_WISE,
    val showPageNumbers: Boolean = true,
    val notesArea: NotesArea = NotesArea.NONE,
    val fixedNotesHeightMm: Float = 40f,
    val packTopForFillNotes: Boolean = false
) {
    val perPage: Int get() = (rows * cols).coerceAtLeast(1)

    companion object {
        const val A4_SHORT_MM = 210f
        const val A4_LONG_MM = 297f
        const val A4_SHORT_PT = 595f
        const val A4_LONG_PT = 842f
        const val DEFAULT_MARGIN_MM = 8f
        const val DEFAULT_GAP_MM = 4f
        const val DEFAULT_FOOTER_MM = 7f
        const val DEFAULT_FIXED_NOTES_MM = 40f
        const val MIN_READABLE_WIDTH_CM = 6.0f
    }
}

/**
 * Predefined layout template.
 */
data class LayoutTemplate(
    val id: Int,
    val title: String,
    val badge: String? = null,
    val subtitle: String,
    val hasQuickNote: Boolean,
    val config: LayoutConfig
)

val SLIDE_SHEET_TEMPLATES: List<LayoutTemplate> = listOf(
    LayoutTemplate(
        id = 1,
        title = "1 Slide",
        badge = "Full",
        subtitle = "Landscape · 1×1",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 1,
            cols = 1,
            orientation = PageOrientation.LANDSCAPE
        )
    ),
    LayoutTemplate(
        id = 2,
        title = "2 Slides",
        subtitle = "Portrait · 1×2",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 2,
            cols = 1,
            orientation = PageOrientation.PORTRAIT
        )
    ),
    LayoutTemplate(
        id = 3,
        title = "3 Slides",
        badge = "Popular",
        subtitle = "Portrait · 1×3",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 3,
            cols = 1,
            orientation = PageOrientation.PORTRAIT
        )
    ),
    LayoutTemplate(
        id = 4,
        title = "3 + Notes",
        badge = "Note Box",
        subtitle = "Portrait · 1×3 below",
        hasQuickNote = true,
        config = LayoutConfig(
            rows = 3,
            cols = 1,
            orientation = PageOrientation.PORTRAIT,
            notesArea = NotesArea.BELOW_FIXED,
            fixedNotesHeightMm = 40f
        )
    ),
    LayoutTemplate(
        id = 5,
        title = "4 Slides",
        badge = "Balanced",
        subtitle = "Landscape · 2×2",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 2,
            cols = 2,
            orientation = PageOrientation.LANDSCAPE
        )
    ),
    LayoutTemplate(
        id = 6,
        title = "4 + Side Notes",
        badge = "Note Box",
        subtitle = "Portrait · 1×4 left",
        hasQuickNote = true,
        config = LayoutConfig(
            rows = 4,
            cols = 1,
            orientation = PageOrientation.PORTRAIT,
            notesArea = NotesArea.SIDE
        )
    ),
    LayoutTemplate(
        id = 7,
        title = "6 Slides",
        subtitle = "Landscape · 2×3",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 3,
            cols = 2,
            orientation = PageOrientation.LANDSCAPE
        )
    ),
    LayoutTemplate(
        id = 8,
        title = "6 + Notes",
        badge = "Note Box",
        subtitle = "Portrait · 2×3 fill",
        hasQuickNote = true,
        config = LayoutConfig(
            rows = 3,
            cols = 2,
            orientation = PageOrientation.PORTRAIT,
            notesArea = NotesArea.BELOW_FILL,
            packTopForFillNotes = true
        )
    ),
    LayoutTemplate(
        id = 9,
        title = "8 Slides",
        badge = "Save Paper",
        subtitle = "Portrait · 2×4",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 4,
            cols = 2,
            orientation = PageOrientation.PORTRAIT
        )
    ),
    LayoutTemplate(
        id = 10,
        title = "10 Slides",
        badge = "Compact",
        subtitle = "Portrait · 2×5",
        hasQuickNote = false,
        config = LayoutConfig(
            rows = 5,
            cols = 2,
            orientation = PageOrientation.PORTRAIT
        )
    )
)

data class OutputSettings(
    val colorMode: ColorMode = ColorMode.BW,
    val slideBorder: Boolean = true,
    val backgroundRemoval: Boolean = true,
    val cleanLevel: CleanLevel = CleanLevel.NORMAL,
    val dpi: ExportDpi = ExportDpi.DPI_200
)

sealed class ExportState {
    data object Idle : ExportState()
    data class Processing(val currentSlide: Int, val totalSlides: Int) : ExportState()
    data class Success(
        val uri: Uri,
        val fileName: String,
        val pageCount: Int,
        val sizeBytes: Long
    ) : ExportState()
    data class Error(val message: String) : ExportState()
}

enum class AppScreen {
    HOME,
    EDIT_PAGES,
    CHOOSE_LAYOUT,
    PREVIEW_AND_SAVE,
    EXPORT_SUCCESS
}
