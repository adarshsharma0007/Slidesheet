package com.example.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.model.BlankStyle
import com.example.model.ColourFix
import com.example.model.LayoutConfig
import com.example.model.OutputSettings
import com.example.model.SheetItem
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Result of opening and validating a picked PDF in cache.
 */
data class LoadedPdfInfo(
    val cachedFile: File,
    val originalName: String,
    val pageCount: Int,
    val slideAspect: Float
)

data class ExportOutput(
    val uri: Uri,
    val fileName: String,
    val pageCount: Int,
    val sizeBytes: Long
)

sealed class PdfLoadResult {
    data class Success(val info: LoadedPdfInfo) : PdfLoadResult()
    data class Error(val message: String) : PdfLoadResult()
}

/**
 * Thread-safe PDF rendering and export engine.
 * All PdfRenderer access is serialized on ONE dedicated single-thread dispatcher.
 */
class PdfEngine(private val context: Context) {

    private val pdfDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SlideSheet-PdfWorker").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    // Bounded thumbnail cache so even 100+ page PDFs stay comfortably within memory.
    private val thumbCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024) / 10).toInt().coerceIn(8 * 1024, 36 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private data class SourcePdf(
        val file: File,
        val pageCount: Int,
        val startOffset: Int
    )

    private val sources = mutableListOf<SourcePdf>()
    private var totalGlobalPages: Int = 0
    private var activeSourceIndex: Int = -1
    private var activePfd: ParcelFileDescriptor? = null
    private var activeRenderer: PdfRenderer? = null

    /**
     * Loads a single PDF URI (delegates to loadPdfs).
     */
    suspend fun loadPdf(uri: Uri): PdfLoadResult = loadPdfs(listOf(uri))

    /**
     * Copies one or more user-selected PDF URIs into app cache, validates that each
     * is non-empty, readable, and not password-protected, and indexes their pages
     * into one continuous page sequence.
     */
    suspend fun loadPdfs(uris: List<Uri>): PdfLoadResult = withContext(pdfDispatcher) {
        if (uris.isEmpty()) {
            return@withContext PdfLoadResult.Error("Please choose at least one PDF file.")
        }

        val cacheDir = File(context.cacheDir, "picked_pdfs").apply { mkdirs() }

        // Release any previous PdfRenderer and delete stale cached PDFs before loading new ones.
        closeActiveRendererInternal()
        clearCaches()
        sources.clear()
        totalGlobalPages = 0
        cacheDir.listFiles()?.forEach { it.delete() }

        var firstOriginalName = "slides"
        var firstAspect = 16f / 9f
        var runningOffset = 0
        val stagedSources = mutableListOf<SourcePdf>()

        for ((index, uri) in uris.withIndex()) {
            val displayName = queryDisplayName(uri)
                ?.substringBeforeLast('.')
                ?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                ?.trim('_')
                ?.take(48)
                ?.ifEmpty { "slides_${index + 1}" }
                ?: "slides_${index + 1}"

            if (index == 0) {
                firstOriginalName = displayName
            }

            val label = if (uris.size > 1) "PDF #${index + 1} ($displayName)" else "This PDF"
            val targetFile = File(cacheDir, "source_$index.pdf")

            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext PdfLoadResult.Error(
                        "Could not open $label. Please choose a valid PDF."
                    )

                inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val copied = input.copyTo(output)
                        if (copied <= 0L) {
                            return@withContext PdfLoadResult.Error(
                                "$label is empty (0 bytes)."
                            )
                        }
                    }
                }
            } catch (e: SecurityException) {
                return@withContext PdfLoadResult.Error(
                    "Permission to read $label was denied. Please try choosing it again."
                )
            } catch (e: Exception) {
                return@withContext PdfLoadResult.Error(
                    "Could not copy $label into temporary storage."
                )
            }

            try {
                val pfd = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = try {
                    PdfRenderer(pfd)
                } catch (sec: SecurityException) {
                    pfd.close()
                    return@withContext PdfLoadResult.Error(
                        "$label is password protected. Please unlock it first and try again."
                    )
                } catch (io: IOException) {
                    pfd.close()
                    return@withContext PdfLoadResult.Error(
                        "$label appears damaged or is not a valid PDF document."
                    )
                }

                val pageCount = try {
                    val count = renderer.pageCount
                    if (count > 0 && index == 0) {
                        firstAspect = renderer.openPage(0).use { page ->
                            if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 16f / 9f
                        }.coerceIn(0.35f, 3.0f)
                    }
                    count
                } finally {
                    try {
                        renderer.close()
                    } catch (_: Exception) {
                    }
                    try {
                        pfd.close()
                    } catch (_: Exception) {
                    }
                }

                if (pageCount <= 0) {
                    return@withContext PdfLoadResult.Error(
                        "$label contains no pages."
                    )
                }

                stagedSources.add(
                    SourcePdf(
                        file = targetFile,
                        pageCount = pageCount,
                        startOffset = runningOffset
                    )
                )
                runningOffset += pageCount
            } catch (sec: SecurityException) {
                return@withContext PdfLoadResult.Error(
                    "$label is password protected. Please unlock it first and try again."
                )
            } catch (e: Exception) {
                return@withContext PdfLoadResult.Error(
                    "Could not read $label. It may be corrupted or unsupported."
                )
            }
        }

        sources.addAll(stagedSources)
        totalGlobalPages = runningOffset

        val combinedName = if (uris.size == 1) {
            firstOriginalName
        } else {
            "${firstOriginalName}_plus_${uris.size - 1}"
        }

        PdfLoadResult.Success(
            LoadedPdfInfo(
                cachedFile = stagedSources.first().file,
                originalName = combinedName,
                pageCount = totalGlobalPages,
                slideAspect = firstAspect
            )
        )
    }

    /**
     * Maps a global page index (0 until totalGlobalPages) to (sourceIndex, localPageIndex).
     */
    private fun resolveSourcePage(globalPageIndex: Int): Pair<Int, Int>? {
        if (globalPageIndex < 0 || globalPageIndex >= totalGlobalPages) return null
        for (i in sources.indices) {
            val src = sources[i]
            val local = globalPageIndex - src.startOffset
            if (local >= 0 && local < src.pageCount) {
                return i to local
            }
        }
        return null
    }

    /**
     * Lazily opens the PdfRenderer for the requested source PDF (closing the previous
     * one if different) so even 10-20+ uploaded PDFs never exhaust file descriptors.
     */
    private fun openPageForGlobalIndex(globalPageIndex: Int): PdfRenderer.Page? {
        val (srcIdx, localIdx) = resolveSourcePage(globalPageIndex) ?: return null
        val renderer = if (activeSourceIndex == srcIdx && activeRenderer != null) {
            activeRenderer
        } else {
            closeActiveRendererInternal()
            val file = sources[srcIdx].file
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val newRenderer = try {
                PdfRenderer(pfd)
            } catch (e: Exception) {
                pfd.close()
                throw e
            }
            activeSourceIndex = srcIdx
            activePfd = pfd
            activeRenderer = newRenderer
            newRenderer
        } ?: return null

        if (localIdx < 0 || localIdx >= renderer.pageCount) return null
        return renderer.openPage(localIdx)
    }

    /**
     * Renders a slide thumbnail (raw original PDF page) with LRU caching.
     */
    suspend fun renderThumbnail(
        pdfPageIndex: Int,
        targetWidthPx: Int = 360
    ): Bitmap? = withContext(pdfDispatcher) {
        val cacheKey = "thumb_${pdfPageIndex}_$targetWidthPx"
        thumbCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        try {
            val page = openPageForGlobalIndex(pdfPageIndex) ?: return@withContext null
            val bitmap = page.use { p ->
                val aspect = if (p.height > 0) {
                    p.width.toFloat() / p.height.toFloat()
                } else {
                    16f / 9f
                }
                val w = targetWidthPx.coerceIn(120, 640)
                val h = (w / aspect).roundToInt().coerceIn(80, 640)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
            thumbCache.put(cacheKey, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Renders a complete composite A4 preview Bitmap for either BEFORE (original)
     * or AFTER (processed with selected settings) using the shared LayoutEngine.
     */
    suspend fun renderCompositePreview(
        pageIndex: Int,
        finalItems: List<SheetItem>,
        layoutConfig: LayoutConfig,
        slideAspect: Float,
        outputSettings: OutputSettings,
        processed: Boolean,
        targetLongEdgePx: Int = 1100
    ): Bitmap? = withContext(pdfDispatcher) {
        val layout = LayoutEngine.computePageLayout(layoutConfig, slideAspect)
        val totalPages = layout.pageCount(finalItems.size)
        if (pageIndex < 0 || pageIndex >= totalPages) return@withContext null

        val isLandscape = layout.pageWidthMm > layout.pageHeightMm
        val outW: Int
        val outH: Int
        if (isLandscape) {
            outW = targetLongEdgePx
            outH = (targetLongEdgePx * (layout.pageHeightMm / layout.pageWidthMm)).roundToInt()
        } else {
            outH = targetLongEdgePx
            outW = (targetLongEdgePx * (layout.pageWidthMm / layout.pageHeightMm)).roundToInt()
        }

        val pxPerMm = outW / layout.pageWidthMm
        val scaleToPt = outW / layout.pageWidthPt

        val sheetBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        sheetBmp.eraseColor(Color.WHITE)
        val canvas = Canvas(sheetBmp)

        val startIdx = pageIndex * layout.perPage

        for (slot in layout.slots) {
            coroutineContext.ensureActive()
            val itemIdx = startIdx + slot.indexOnPage
            if (itemIdx >= finalItems.size) break

            val item = finalItems[itemIdx]
            val destRectF = RectF(
                slot.rectMm.left * pxPerMm,
                slot.rectMm.top * pxPerMm,
                slot.rectMm.right * pxPerMm,
                slot.rectMm.bottom * pxPerMm
            )

            when (item) {
                is SheetItem.Blank -> {
                    SheetDrawer.drawBlankSlideContent(
                        canvas = canvas,
                        rect = destRectF,
                        style = item.style,
                        lineScale = scaleToPt
                    )
                }

                is SheetItem.Slide -> {
                    if (item.pdfPageIndex in 0 until totalGlobalPages) {
                        val slideW = destRectF.width().roundToInt().coerceAtLeast(16)
                        val slideH = destRectF.height().roundToInt().coerceAtLeast(16)
                        val slideBmp = Bitmap.createBitmap(slideW, slideH, Bitmap.Config.ARGB_8888)
                        slideBmp.eraseColor(Color.WHITE)
                        try {
                            openPageForGlobalIndex(item.pdfPageIndex)?.use { page ->
                                page.render(
                                    slideBmp,
                                    null,
                                    null,
                                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                )
                            }
                            if (processed) {
                                PixelProcessor.processBitmapInPlace(
                                    bitmap = slideBmp,
                                    colourFix = item.colourFix,
                                    settings = outputSettings
                                )
                            }
                            canvas.drawBitmap(slideBmp, null, destRectF, null)
                        } finally {
                            slideBmp.recycle()
                        }
                    }
                }
            }

            if (processed && outputSettings.slideBorder) {
                SheetDrawer.drawSlideBorder(
                    canvas = canvas,
                    rect = destRectF,
                    strokeWidth = 0.6f * scaleToPt
                )
            }
        }

        layout.notesBoxMm?.let { notesMm ->
            val notesRect = RectF(
                notesMm.left * pxPerMm,
                notesMm.top * pxPerMm,
                notesMm.right * pxPerMm,
                notesMm.bottom * pxPerMm
            )
            SheetDrawer.drawQuickNoteBox(canvas, notesRect, scaleToPt)
        }

        if (layout.showPageNumbers) {
            SheetDrawer.drawFooterPageNumber(
                canvas = canvas,
                pageIndexZeroBased = pageIndex,
                totalPages = totalPages,
                pageWidthPx = outW.toFloat(),
                footerYCenterPx = layout.footerYCenterMm * pxPerMm,
                scaleToPt = scaleToPt
            )
        }

        sheetBmp
    }

    /**
     * Exports the final printable A4 PDF to Downloads via MediaStore.
     * Opens one source page at a time, processes pixels in place, draws it into
     * the A4 PdfDocument page, and immediately recycles each bitmap to avoid OOM
     * even on 100+ page lecture decks.
     */
    suspend fun exportToDownloads(
        originalName: String,
        finalItems: List<SheetItem>,
        layoutConfig: LayoutConfig,
        slideAspect: Float,
        outputSettings: OutputSettings,
        onProgress: (currentSlide: Int, totalSlides: Int) -> Unit
    ): ExportOutput = withContext(pdfDispatcher) {
        if (sources.isEmpty() || totalGlobalPages == 0) {
            throw IOException("Source PDF is no longer open. Please choose the PDF again.")
        }

        val totalSlides = finalItems.size
        if (totalSlides == 0) {
            throw IllegalStateException("No slides selected to export.")
        }

        val layout = LayoutEngine.computePageLayout(layoutConfig, slideAspect)
        val totalOutputPages = layout.pageCount(totalSlides)
        val pageWPt = layout.pageWidthPt.roundToInt()
        val pageHPt = layout.pageHeightPt.roundToInt()
        val dpi = outputSettings.dpi.dpi

        // Compute exact pixel width from physical mm width and selected DPI (200 or 300).
        val targetSlidePixelW = ((layout.drawWidthMm / 25.4f) * dpi).roundToInt().coerceIn(64, 3600)
        val targetSlidePixelH = ((layout.drawHeightMm / 25.4f) * dpi).roundToInt().coerceIn(64, 3600)

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeBase = originalName.ifBlank { "slides" }
        val fileName = "SlideSheet_${safeBase}_$timestamp.pdf"

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val outputUri = resolver.insert(collection, values)
            ?: throw IOException("Could not create output file in Downloads.")

        val pdfDocument = PdfDocument()
        var processedCount = 0

        try {
            for (outPageIdx in 0 until totalOutputPages) {
                coroutineContext.ensureActive()

                val pageInfo = PdfDocument.PageInfo.Builder(pageWPt, pageHPt, outPageIdx + 1).create()
                val pdfPage = pdfDocument.startPage(pageInfo)
                val canvas = pdfPage.canvas
                canvas.drawColor(Color.WHITE)

                val startItemIdx = outPageIdx * layout.perPage

                for (slot in layout.slots) {
                    coroutineContext.ensureActive()
                    val itemIdx = startItemIdx + slot.indexOnPage
                    if (itemIdx >= totalSlides) break

                    val item = finalItems[itemIdx]
                    processedCount++
                    onProgress(processedCount, totalSlides)

                    val rectPt = slot.rectMm.toPointsRect()
                    val destRectF = RectF(rectPt.left, rectPt.top, rectPt.right, rectPt.bottom)

                    when (item) {
                        is SheetItem.Blank -> {
                            SheetDrawer.drawBlankSlideContent(
                                canvas = canvas,
                                rect = destRectF,
                                style = item.style,
                                lineScale = 1f
                            )
                        }

                        is SheetItem.Slide -> {
                            if (item.pdfPageIndex in 0 until totalGlobalPages) {
                                val bmp = Bitmap.createBitmap(
                                    targetSlidePixelW,
                                    targetSlidePixelH,
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                try {
                                    openPageForGlobalIndex(item.pdfPageIndex)?.use { srcPage ->
                                        srcPage.render(
                                            bmp,
                                            null,
                                            null,
                                            PdfRenderer.Page.RENDER_MODE_FOR_PRINT
                                        )
                                    }
                                    PixelProcessor.processBitmapInPlace(
                                        bitmap = bmp,
                                        colourFix = item.colourFix,
                                        settings = outputSettings
                                    )
                                    val srcBounds = Rect(0, 0, bmp.width, bmp.height)
                                    canvas.drawBitmap(bmp, srcBounds, destRectF, null)
                                } finally {
                                    bmp.recycle()
                                }
                            }
                        }
                    }

                    if (outputSettings.slideBorder) {
                        SheetDrawer.drawSlideBorder(
                            canvas = canvas,
                            rect = destRectF,
                            strokeWidth = 0.65f
                        )
                    }
                }

                layout.notesBoxMm?.let { notesMm ->
                    val notesPt = notesMm.toPointsRect()
                    SheetDrawer.drawQuickNoteBox(
                        canvas = canvas,
                        rect = RectF(notesPt.left, notesPt.top, notesPt.right, notesPt.bottom),
                        scaleToPt = 1f
                    )
                }

                if (layout.showPageNumbers) {
                    val footerYPt = LayoutEngine.mmToPt(layout.footerYCenterMm)
                    SheetDrawer.drawFooterPageNumber(
                        canvas = canvas,
                        pageIndexZeroBased = outPageIdx,
                        totalPages = totalOutputPages,
                        pageWidthPx = pageWPt.toFloat(),
                        footerYCenterPx = footerYPt,
                        scaleToPt = 1f
                    )
                }

                pdfDocument.finishPage(pdfPage)
            }

            coroutineContext.ensureActive()

            resolver.openOutputStream(outputUri)?.use { out ->
                pdfDocument.writeTo(out)
            } ?: throw IOException("Failed to open Downloads output stream.")

            val finalValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(outputUri, finalValues, null, null)

            val fileSize = queryFileSize(outputUri)
            ExportOutput(
                uri = outputUri,
                fileName = fileName,
                pageCount = totalOutputPages,
                sizeBytes = fileSize
            )
        } catch (t: Throwable) {
            try {
                resolver.delete(outputUri, null, null)
            } catch (_: Exception) {
                // Ignore cleanup errors
            }
            throw t
        } finally {
            pdfDocument.close()
        }
    }

    fun clearCaches() {
        thumbCache.evictAll()
    }

    private fun closeActiveRendererInternal() {
        try {
            activeRenderer?.close()
        } catch (_: Exception) {
        }
        activeRenderer = null
        try {
            activePfd?.close()
        } catch (_: Exception) {
        }
        activePfd = null
        activeSourceIndex = -1
    }

    fun release() {
        try {
            clearCaches()
            closeActiveRendererInternal()
        } catch (_: Exception) {
        }
        pdfDispatcher.close()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0) cursor.getLong(idx) else 0L
                } else {
                    0L
                }
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
