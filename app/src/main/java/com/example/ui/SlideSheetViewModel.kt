package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AppScreen
import com.example.model.BlankStyle
import com.example.model.CleanLevel
import com.example.model.ColorMode
import com.example.model.ColourFix
import com.example.model.ExportDpi
import com.example.model.ExportState
import com.example.model.LayoutConfig
import com.example.model.NotesArea
import com.example.model.OutputSettings
import com.example.model.PageOrientation
import com.example.model.SLIDE_SHEET_TEMPLATES
import com.example.model.SheetItem
import com.example.model.SlideOrder
import com.example.model.TemplateFilter
import com.example.pdf.LayoutEngine
import com.example.pdf.PageLayoutResult
import com.example.pdf.PdfEngine
import com.example.pdf.PdfLoadResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SlideSheetUiState(
    val currentScreen: AppScreen = AppScreen.HOME,
    val isLoadingPdf: Boolean = false,
    val homeError: String? = null,
    val originalFileName: String = "",
    val totalPdfPages: Int = 0,
    val slideAspect: Float = 16f / 9f,
    val items: List<SheetItem> = emptyList(),
    val isGridView: Boolean = true,
    val selectedTemplateId: Int? = 3,
    val templateFilter: TemplateFilter = TemplateFilter.ALL,
    val isCustomLayoutTab: Boolean = false,
    val layoutConfig: LayoutConfig = SLIDE_SHEET_TEMPLATES.first { it.id == 3 }.config,
    val outputSettings: OutputSettings = OutputSettings(),
    val previewCacheVersion: Int = 0,
    val exportState: ExportState = ExportState.Idle
) {
    val totalCount: Int get() = totalPdfPages
    val removedCount: Int get() = items.count { it is SheetItem.Slide && it.removed }
    val blankCount: Int get() = items.count { it is SheetItem.Blank }
    val finalItems: List<SheetItem>
        get() = items.filter { it !is SheetItem.Slide || !it.removed }
    val finalCount: Int get() = finalItems.size
    val currentLayoutResult: PageLayoutResult
        get() = LayoutEngine.computePageLayout(layoutConfig, slideAspect)
    val outputPageCount: Int
        get() = currentLayoutResult.pageCount(finalCount)
}

/**
 * Single ViewModel preserving all slide edits, blank insertions, layout settings,
 * and colour options across screen navigation and device rotations.
 */
class SlideSheetViewModel(application: Application) : AndroidViewModel(application) {

    private val pdfEngine = PdfEngine(application.applicationContext)

    private val _uiState = MutableStateFlow(SlideSheetUiState())
    val uiState: StateFlow<SlideSheetUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null

    fun loadPdf(uri: Uri) = loadPdfs(listOf(uri))

    fun loadPdfs(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.isLoadingPdf) return
        _uiState.update { it.copy(isLoadingPdf = true, homeError = null) }
        viewModelScope.launch {
            when (val result = pdfEngine.loadPdfs(uris)) {
                is PdfLoadResult.Success -> {
                    val info = result.info
                    val initialItems = List(info.pageCount) { pageIdx ->
                        SheetItem.Slide(
                            pdfPageIndex = pageIdx,
                            removed = false,
                            colourFix = ColourFix.AUTO
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingPdf = false,
                            homeError = null,
                            originalFileName = info.originalName,
                            totalPdfPages = info.pageCount,
                            slideAspect = info.slideAspect,
                            items = initialItems,
                            exportState = ExportState.Idle,
                            currentScreen = AppScreen.EDIT_PAGES
                        )
                    }
                }

                is PdfLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingPdf = false,
                            homeError = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearHomeError() {
        _uiState.update { it.copy(homeError = null) }
    }

    fun toggleGridListView() {
        _uiState.update { it.copy(isGridView = !it.isGridView) }
    }

    fun toggleSlideRemoved(itemKey: String) {
        _uiState.update { state ->
            val updated = state.items.map { item ->
                if (item is SheetItem.Slide && item.itemKey == itemKey) {
                    item.copy(removed = !item.removed)
                } else {
                    item
                }
            }
            state.copy(items = updated)
        }
    }

    fun insertBlankRelativeTo(targetKey: String, insertBefore: Boolean) {
        _uiState.update { state ->
            val idx = state.items.indexOfFirst { it.itemKey == targetKey }
            if (idx < 0) return@update state
            val mutable = state.items.toMutableList()
            val insertPos = if (insertBefore) idx else idx + 1
            mutable.add(insertPos, SheetItem.Blank(style = BlankStyle.PLAIN))
            state.copy(items = mutable)
        }
    }

    fun setBlankStyle(blankId: String, style: BlankStyle) {
        _uiState.update { state ->
            val updated = state.items.map { item ->
                if (item is SheetItem.Blank && item.id == blankId) {
                    item.copy(style = style)
                } else {
                    item
                }
            }
            state.copy(items = updated)
        }
    }

    fun deleteBlank(blankId: String) {
        _uiState.update { state ->
            state.copy(items = state.items.filterNot { it is SheetItem.Blank && it.id == blankId })
        }
    }

    fun setSlideColourFix(pdfPageIndex: Int, fix: ColourFix) {
        _uiState.update { state ->
            val updated = state.items.map { item ->
                if (item is SheetItem.Slide && item.pdfPageIndex == pdfPageIndex) {
                    item.copy(colourFix = fix)
                } else {
                    item
                }
            }
            state.copy(items = updated)
        }
    }

    fun setLayoutTab(isCustom: Boolean) {
        _uiState.update { it.copy(isCustomLayoutTab = isCustom) }
    }

    fun setTemplateFilter(filter: TemplateFilter) {
        _uiState.update { it.copy(templateFilter = filter) }
    }

    fun selectTemplate(templateId: Int) {
        val template = SLIDE_SHEET_TEMPLATES.firstOrNull { it.id == templateId } ?: return
        _uiState.update {
            it.copy(
                selectedTemplateId = template.id,
                layoutConfig = template.config.copy(
                    showPageNumbers = it.layoutConfig.showPageNumbers
                )
            )
        }
    }

    fun updateCustomLayout(transform: (LayoutConfig) -> LayoutConfig) {
        _uiState.update { state ->
            state.copy(
                selectedTemplateId = null,
                layoutConfig = transform(state.layoutConfig)
            )
        }
    }

    fun resetCustomLayout() {
        _uiState.update {
            it.copy(
                selectedTemplateId = 3,
                layoutConfig = SLIDE_SHEET_TEMPLATES.first { t -> t.id == 3 }.config
            )
        }
    }

    fun setOrientation(orientation: PageOrientation) {
        updateCustomLayout { it.copy(orientation = orientation) }
    }

    fun setRows(rows: Int) {
        updateCustomLayout { it.copy(rows = rows.coerceIn(1, 6)) }
    }

    fun setCols(cols: Int) {
        updateCustomLayout { it.copy(cols = cols.coerceIn(1, 4)) }
    }

    fun setMarginMm(marginMm: Float) {
        updateCustomLayout { it.copy(marginMm = marginMm.coerceIn(5f, 15f)) }
    }

    fun setGapMm(gapMm: Float) {
        updateCustomLayout { it.copy(gapMm = gapMm.coerceIn(0f, 10f)) }
    }

    fun setSlideOrder(order: SlideOrder) {
        updateCustomLayout { it.copy(order = order) }
    }

    fun setShowPageNumbers(show: Boolean) {
        _uiState.update { state ->
            state.copy(layoutConfig = state.layoutConfig.copy(showPageNumbers = show))
        }
    }

    fun setNotesArea(notesArea: NotesArea) {
        updateCustomLayout { config ->
            config.copy(
                notesArea = notesArea,
                packTopForFillNotes = notesArea == NotesArea.BELOW_FILL
            )
        }
    }

    fun setColorMode(colorMode: ColorMode) {
        _uiState.update {
            it.copy(outputSettings = it.outputSettings.copy(colorMode = colorMode))
        }
    }

    fun setSlideBorder(enabled: Boolean) {
        _uiState.update {
            it.copy(outputSettings = it.outputSettings.copy(slideBorder = enabled))
        }
    }

    fun setBackgroundRemoval(enabled: Boolean) {
        _uiState.update {
            it.copy(outputSettings = it.outputSettings.copy(backgroundRemoval = enabled))
        }
    }

    fun setCleanLevel(level: CleanLevel) {
        pdfEngine.clearCaches()
        _uiState.update {
            if (it.outputSettings.cleanLevel == level) {
                it
            } else {
                it.copy(
                    outputSettings = it.outputSettings.copy(cleanLevel = level),
                    previewCacheVersion = it.previewCacheVersion + 1
                )
            }
        }
    }

    fun setExportDpi(dpi: ExportDpi) {
        _uiState.update {
            it.copy(outputSettings = it.outputSettings.copy(dpi = dpi))
        }
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun goBack(): Boolean {
        val current = _uiState.value.currentScreen
        if (current == AppScreen.PREVIEW_AND_SAVE && _uiState.value.exportState is ExportState.Processing) {
            cancelExport()
            return true
        }
        return when (current) {
            AppScreen.HOME -> false
            AppScreen.EDIT_PAGES -> {
                _uiState.update { it.copy(currentScreen = AppScreen.HOME) }
                true
            }
            AppScreen.CHOOSE_LAYOUT -> {
                _uiState.update { it.copy(currentScreen = AppScreen.EDIT_PAGES) }
                true
            }
            AppScreen.PREVIEW_AND_SAVE -> {
                _uiState.update { it.copy(currentScreen = AppScreen.CHOOSE_LAYOUT, exportState = ExportState.Idle) }
                true
            }
            AppScreen.EXPORT_SUCCESS -> {
                _uiState.update { it.copy(currentScreen = AppScreen.HOME, exportState = ExportState.Idle) }
                true
            }
        }
    }

    fun resetToHome() {
        cancelExport()
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.HOME,
                exportState = ExportState.Idle,
                homeError = null
            )
        }
    }

    suspend fun loadThumbnail(pdfPageIndex: Int, targetWidthPx: Int = 360): Bitmap? {
        return pdfEngine.renderThumbnail(pdfPageIndex, targetWidthPx)
    }

    suspend fun renderPreviewPage(
        pageIndex: Int,
        processed: Boolean,
        targetLongEdgePx: Int = 1100
    ): Bitmap? {
        val snapshot = _uiState.value
        return pdfEngine.renderCompositePreview(
            pageIndex = pageIndex,
            finalItems = snapshot.finalItems,
            layoutConfig = snapshot.layoutConfig,
            slideAspect = snapshot.slideAspect,
            outputSettings = snapshot.outputSettings,
            processed = processed,
            targetLongEdgePx = targetLongEdgePx
        )
    }

    fun startExport() {
        if (exportJob?.isActive == true) return
        val snapshot = _uiState.value
        val finalItems = snapshot.finalItems
        if (finalItems.isEmpty()) return

        _uiState.update {
            it.copy(exportState = ExportState.Processing(currentSlide = 0, totalSlides = finalItems.size))
        }

        exportJob = viewModelScope.launch {
            try {
                val result = pdfEngine.exportToDownloads(
                    originalName = snapshot.originalFileName,
                    finalItems = finalItems,
                    layoutConfig = snapshot.layoutConfig,
                    slideAspect = snapshot.slideAspect,
                    outputSettings = snapshot.outputSettings,
                    onProgress = { current, total ->
                        _uiState.update { state ->
                            if (state.exportState is ExportState.Processing) {
                                state.copy(exportState = ExportState.Processing(current, total))
                            } else {
                                state
                            }
                        }
                    }
                )
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Success(
                            uri = result.uri,
                            fileName = result.fileName,
                            pageCount = result.pageCount,
                            sizeBytes = result.sizeBytes
                        ),
                        currentScreen = AppScreen.EXPORT_SUCCESS
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update { it.copy(exportState = ExportState.Idle) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Error(
                            e.message ?: "Could not save the PDF. Please check available storage and try again."
                        )
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun dismissExportError() {
        _uiState.update {
            if (it.exportState is ExportState.Error) it.copy(exportState = ExportState.Idle) else it
        }
    }

    override fun onCleared() {
        super.onCleared()
        exportJob?.cancel()
        pdfEngine.release()
    }
}
