package com.example.pdf

import android.graphics.Bitmap
import com.example.model.CleanLevel
import com.example.model.ColorMode
import com.example.model.ColourFix
import com.example.model.OutputSettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure pixel-level colour processor for converting dark lecture slides into
 * crisp white-background printable slides without modifying handwriting,
 * formulas, or diagrams.
 */
object PixelProcessor {

    private const val SAMPLE_STRIDE = 8
    private const val DARK_MEDIAN_THRESHOLD = 128
    private const val SPECK_INK_THRESHOLD = 235
    private const val MIN_COMPONENT_PIXELS = 4

    /**
     * Detects whether the image has a predominantly dark background by computing
     * the median luminance Y of the outer 3% border (< 128 = DARK).
     */
    fun detectIsDark(pixels: IntArray, width: Int = 0, height: Int = 0): Boolean {
        if (pixels.isEmpty()) return false
        val hist = IntArray(256)
        var count = 0

        if (width > 0 && height > 0 && pixels.size >= width * height) {
            val borderX = max(1, (width * 0.03f).roundToInt())
            val borderY = max(1, (height * 0.03f).roundToInt())
            for (y in 0 until height) {
                val isBorderY = y < borderY || y >= height - borderY
                val rowOffset = y * width
                for (x in 0 until width) {
                    if (!isBorderY && x >= borderX && x < width - borderX) continue
                    val c = pixels[rowOffset + x]
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val yLum = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
                    hist[yLum]++
                    count++
                }
            }
        } else {
            var i = 0
            val len = pixels.size
            while (i < len) {
                val c = pixels[i]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val yLum = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
                hist[yLum]++
                count++
                i += SAMPLE_STRIDE
            }
        }

        if (count == 0) return false
        val half = count / 2
        var running = 0
        var median = 0
        for (lum in 0..255) {
            running += hist[lum]
            if (running > half) {
                median = lum
                break
            }
        }
        return median < DARK_MEDIAN_THRESHOLD
    }

    /**
     * Processes a mutable ARGB_8888 bitmap in place using the given slide
     * colour override and output settings.
     */
    fun processBitmapInPlace(
        bitmap: Bitmap,
        colourFix: ColourFix,
        settings: OutputSettings
    ) {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        processPixelsInPlace(
            pixels = pixels,
            width = width,
            height = height,
            colourFix = colourFix,
            colorMode = settings.colorMode,
            backgroundRemoval = settings.backgroundRemoval,
            cleanLevel = settings.cleanLevel
        )
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    /**
     * Core pixel pipeline separated from Android Bitmap so it can be unit-tested
     * directly on the JVM.
     */
    fun processPixelsInPlace(
        pixels: IntArray,
        width: Int,
        height: Int,
        colourFix: ColourFix,
        colorMode: ColorMode,
        backgroundRemoval: Boolean,
        cleanLevel: CleanLevel
    ) {
        if (pixels.isEmpty()) return

        // KEEP override: grayscale in B&W mode, completely untouched in Colour mode.
        if (colourFix == ColourFix.KEEP) {
            if (colorMode == ColorMode.BW) {
                convertToGrayscale(pixels)
            }
            return
        }

        // Background removal OFF: keep original colours (grayscale if B&W selected).
        if (!backgroundRemoval) {
            if (colorMode == ColorMode.BW) {
                convertToGrayscale(pixels)
            }
            return
        }

        val isDark = when (colourFix) {
            ColourFix.INVERT -> true
            ColourFix.AUTO -> detectIsDark(pixels, width, height)
            ColourFix.KEEP -> return
        }

        when (colorMode) {
            ColorMode.BW -> {
                applyBwWithLightPanels(pixels, width, height, isDark, cleanLevel)
            }

            ColorMode.COLOUR -> {
                if (isDark) {
                    for (i in pixels.indices) {
                        val c = pixels[i]
                        val r = (c ushr 16) and 0xFF
                        val g = (c ushr 8) and 0xFF
                        val b = c and 0xFF
                        val mx = max(r, max(g, b))
                        if (mx < 40) {
                            pixels[i] = 0xFFFFFFFF.toInt()
                            continue
                        }
                        val mn = min(r, min(g, b))
                        val delta = 255 - mx - mn
                        var nr = (r + delta).coerceIn(0, 255)
                        var ng = (g + delta).coerceIn(0, 255)
                        var nb = (b + delta).coerceIn(0, 255)

                        val nMax = max(nr, max(ng, nb))
                        val nMin = min(nr, min(ng, nb))
                        val y = 0.299f * nr + 0.587f * ng + 0.114f * nb
                        if (y in 150f..240f && (nMax - nMin) > 60) {
                            nr = (nr * 0.65f).roundToInt().coerceIn(0, 255)
                            ng = (ng * 0.65f).roundToInt().coerceIn(0, 255)
                            nb = (nb * 0.65f).roundToInt().coerceIn(0, 255)
                        }
                        pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                    }
                } else {
                    // LIGHT slide in Colour mode: snap near-white pixels to pure white.
                    for (i in pixels.indices) {
                        val c = pixels[i]
                        val r = (c ushr 16) and 0xFF
                        val g = (c ushr 8) and 0xFF
                        val b = c and 0xFF
                        val mx = max(r, max(g, b))
                        val mn = min(r, min(g, b))
                        val y = 0.299f * r + 0.587f * g + 0.114f * b
                        if (mn >= 220 || (y >= 232f && (mx - mn) <= 28)) {
                            pixels[i] = 0xFFFFFFFF.toInt()
                        } else {
                            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        }
                    }
                }
            }
        }
    }

    /**
     * B&W background removal supporting light panels on dark (or light) slides
     * for BOTH Normal Clean and Deep Clean:
     * - Inside a light panel bounding rect: gray = clamp((Y - 30) * 255 / 195, 0, 255)
     * - Outside panels on a DARK slide: max(R,G,B) formula (Normal Clean), plus
     *   Deep Clean picture detection applied strictly outside panels.
     * - Outside panels on a LIGHT slide: existing 255 - min(R,G,B) formula.
     */
    private fun applyBwWithLightPanels(
        pixels: IntArray,
        width: Int,
        height: Int,
        isDark: Boolean,
        cleanLevel: CleanLevel
    ) {
        if (width <= 0 || height <= 0) return

        // Work on an 800 px wide copy for consistent detection across preview & export.
        // Keep tiny synthetic inputs (< 100 px) at native size.
        val workW = if (width >= 100) 800 else width
        val workH = max(1, (height.toLong() * workW / width).toInt())
        val workPixels = if (workW == width && workH == height) {
            pixels
        } else {
            val scaled = IntArray(workW * workH)
            for (y in 0 until workH) {
                val srcY = ((y.toLong() * height) / workH).toInt().coerceIn(0, height - 1)
                val srcRow = srcY * width
                val dstRow = y * workW
                for (x in 0 until workW) {
                    val srcX = ((x.toLong() * width) / workW).toInt().coerceIn(0, width - 1)
                    scaled[dstRow + x] = pixels[srcRow + srcX]
                }
            }
            scaled
        }

        // Step 2: Detect light panels (Y > 140, open 0.7%, fill holes, area >= 8%, fill >= 75% bbox).
        val panelMaskWork = findLightPanelMask(workPixels, workW, workH)

        // Deep Clean picture detection applies ONLY outside light panels on DARK slides.
        val pictureMaskWork = if (isDark && cleanLevel == CleanLevel.DEEP) {
            buildDeepCleanPictureMask(workPixels, workW, workH, excludePanelMask = panelMaskWork)
        } else {
            null
        }

        // On DARK slides outside panels, always use the Normal Clean max(R,G,B) formula.
        val low = if (isDark) CleanLevel.NORMAL.lowThreshold else cleanLevel.lowThreshold
        val high = if (isDark) CleanLevel.NORMAL.highThreshold else cleanLevel.highThreshold
        val invRange = 1f / (high - low).coerceAtLeast(1f)

        val total = width * height
        val excludeFromSpecks = if (cleanLevel == CleanLevel.DEEP) BooleanArray(total) else null

        for (y in 0 until height) {
            val maskY = ((y.toLong() * workH) / height).toInt().coerceIn(0, workH - 1)
            val maskRow = maskY * workW
            val rowOffset = y * width
            for (x in 0 until width) {
                val maskX = ((x.toLong() * workW) / width).toInt().coerceIn(0, workW - 1)
                val mIdx = maskRow + maskX
                val idx = rowOffset + x
                val c = pixels[idx]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF

                val gray = when {
                    panelMaskWork[mIdx] -> {
                        if (excludeFromSpecks != null) excludeFromSpecks[idx] = true
                        val yLum = 0.299f * r + 0.587f * g + 0.114f * b
                        (((yLum - 30f) * 255f) / 195f).roundToInt().coerceIn(0, 255)
                    }

                    pictureMaskWork != null && pictureMaskWork[mIdx] -> {
                        if (excludeFromSpecks != null) excludeFromSpecks[idx] = true
                        val lum = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
                        if (lum > 220) 255 else lum
                    }

                    else -> {
                        val s = if (isDark) {
                            max(r, max(g, b))
                        } else {
                            255 - min(r, min(g, b))
                        }
                        val t = ((s - low) * invRange).coerceIn(0f, 1f)
                        (255f * (1f - t)).roundToInt().coerceIn(0, 255)
                    }
                }
                pixels[idx] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
            }
        }

        if (cleanLevel == CleanLevel.DEEP) {
            removeIsolatedSpecks(pixels, width, height, excludeMask = excludeFromSpecks)
        }
    }

    /**
     * Finds light rectangular panels on the working copy:
     * - Mask Y > 140
     * - Morphological opening with radius 0.7% of width
     * - 8-connected regions with interior holes filled
     * - Panel criteria: filled area >= 8% of slide AND >= 75% of bounding box
     * - Marks the full bounding rectangle of each qualifying panel.
     */
    internal fun findLightPanelMask(
        workPixels: IntArray,
        workW: Int,
        workH: Int
    ): BooleanArray {
        val total = workW * workH
        val panelMask = BooleanArray(total)
        if (total == 0 || workPixels.size < total) return panelMask

        val lightMask = BooleanArray(total)
        for (i in 0 until total) {
            val c = workPixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val yLum = 0.299f * r + 0.587f * g + 0.114f * b
            lightMask[i] = yLum > 140f
        }

        val openRadius = max(1, (workW * 0.007f).roundToInt())
        val eroded = erodeSeparable(lightMask, workW, workH, openRadius)
        val opened = dilateSeparable(eroded, workW, workH, openRadius)

        val labels = IntArray(total)
        val minArea = total * 0.08f
        var currentLabel = 0
        var bfsQueue = IntArray(256)

        for (start in 0 until total) {
            if (!opened[start] || labels[start] != 0) continue
            currentLabel++
            val label = currentLabel

            var head = 0
            var tail = 0
            labels[start] = label
            bfsQueue[tail++] = start

            var minX = start % workW
            var maxX = minX
            var minY = start / workW
            var maxY = minY

            while (head < tail) {
                val curr = bfsQueue[head++]
                val cx = curr % workW
                val cy = curr / workW
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy

                val yMin = if (cy > 0) cy - 1 else 0
                val yMax = if (cy + 1 < workH) cy + 1 else workH - 1
                val xMin = if (cx > 0) cx - 1 else 0
                val xMax = if (cx + 1 < workW) cx + 1 else workW - 1
                for (ny in yMin..yMax) {
                    val rowOffset = ny * workW
                    for (nx in xMin..xMax) {
                        val ni = rowOffset + nx
                        if (!opened[ni] || labels[ni] != 0) continue
                        labels[ni] = label
                        if (tail == bfsQueue.size) {
                            bfsQueue = bfsQueue.copyOf(bfsQueue.size * 2)
                        }
                        bfsQueue[tail++] = ni
                    }
                }
            }

            val boxW = maxX - minX + 1
            val boxH = maxY - minY + 1
            val boxArea = boxW.toLong() * boxH.toLong()
            if (boxArea < minArea) continue

            // Fill interior holes via exterior 4-connected flood fill on 1-px padded bounding box.
            val padW = boxW + 2
            val padH = boxH + 2
            val exterior = BooleanArray(padW * padH)
            var extQueue = IntArray(max(64, padW * 2 + padH * 2))
            var eHead = 0
            var eTail = 0
            exterior[0] = true
            extQueue[eTail++] = 0

            while (eHead < eTail) {
                val pIdx = extQueue[eHead++]
                val px = pIdx % padW
                val py = pIdx / padW

                if (px > 0) {
                    val ni = pIdx - 1
                    if (!exterior[ni] && isNotRegionLabel(px - 1, py, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
                if (px + 1 < padW) {
                    val ni = pIdx + 1
                    if (!exterior[ni] && isNotRegionLabel(px + 1, py, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
                if (py > 0) {
                    val ni = pIdx - padW
                    if (!exterior[ni] && isNotRegionLabel(px, py - 1, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
                if (py + 1 < padH) {
                    val ni = pIdx + padW
                    if (!exterior[ni] && isNotRegionLabel(px, py + 1, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
            }

            var filledArea = 0L
            for (by in 0 until boxH) {
                val extRow = (by + 1) * padW
                for (bx in 0 until boxW) {
                    if (!exterior[extRow + bx + 1]) filledArea++
                }
            }

            val fillRatio = filledArea.toFloat() / boxArea.toFloat()
            if (filledArea >= minArea && fillRatio >= 0.75f) {
                // Mark the entire bounding rectangle as a light panel.
                for (wy in minY..maxY) {
                    val rowOffset = wy * workW
                    for (wx in minX..maxX) {
                        panelMask[rowOffset + wx] = true
                    }
                }
            }
        }

        return panelMask
    }

    /**
     * Builds the dilated picture mask on the working copy:
     * 1. Dominant background colour in outer 3% border; foreground dist > 60.
     * 2. Morphological opening with radius 0.7% of width.
     * 3. Connected regions with internal holes filled.
     * 4. Keep regions with area 0.15%-60%, shortest side >= 5% of width, and
     *    >= 25% non-background pixels colourful (max-min > 50) or mid-gray (Y 60-200).
     * 5. Dilate final picture mask by 2 px.
     */
    internal fun buildDeepCleanPictureMask(
        workPixels: IntArray,
        workW: Int,
        workH: Int,
        excludePanelMask: BooleanArray? = null
    ): BooleanArray {
        val total = workW * workH
        val empty = BooleanArray(total)
        if (total == 0 || workPixels.size < total) return empty

        // Step 1: Dominant colour in outer 3% border (5-bit RGB quantization + exact average).
        val borderX = max(1, (workW * 0.03f).roundToInt())
        val borderY = max(1, (workH * 0.03f).roundToInt())
        val buckets = IntArray(32 * 32 * 32)
        var bestBucket = 0
        var bestCount = 0

        for (y in 0 until workH) {
            val isBorderY = y < borderY || y >= workH - borderY
            val rowOffset = y * workW
            for (x in 0 until workW) {
                if (!isBorderY && x >= borderX && x < workW - borderX) continue
                val c = workPixels[rowOffset + x]
                val rB = ((c ushr 16) and 0xFF) ushr 3
                val gB = ((c ushr 8) and 0xFF) ushr 3
                val bB = (c and 0xFF) ushr 3
                val bucket = (rB shl 10) or (gB shl 5) or bB
                val cnt = ++buckets[bucket]
                if (cnt > bestCount) {
                    bestCount = cnt
                    bestBucket = bucket
                }
            }
        }

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var avgCount = 0L
        for (y in 0 until workH) {
            val isBorderY = y < borderY || y >= workH - borderY
            val rowOffset = y * workW
            for (x in 0 until workW) {
                if (!isBorderY && x >= borderX && x < workW - borderX) continue
                val c = workPixels[rowOffset + x]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val bucket = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
                if (bucket == bestBucket) {
                    sumR += r
                    sumG += g
                    sumB += b
                    avgCount++
                }
            }
        }

        val bgR = if (avgCount > 0L) (sumR / avgCount).toInt() else 0
        val bgG = if (avgCount > 0L) (sumG / avgCount).toInt() else 0
        val bgB = if (avgCount > 0L) (sumB / avgCount).toInt() else 0

        // Foreground mask: Euclidean RGB distance > 60 (distSq > 3600), strictly outside light panels.
        val distSqThreshold = 60 * 60
        val fgMask = BooleanArray(total)
        for (i in 0 until total) {
            if (excludePanelMask != null && excludePanelMask[i]) continue
            val c = workPixels[i]
            val dr = ((c ushr 16) and 0xFF) - bgR
            val dg = ((c ushr 8) and 0xFF) - bgG
            val db = (c and 0xFF) - bgB
            fgMask[i] = (dr * dr + dg * dg + db * db) > distSqThreshold
        }

        // Step 2: Morphological opening (erode then dilate) with radius 0.7% of width.
        val openRadius = max(1, (workW * 0.007f).roundToInt())
        val eroded = erodeSeparable(fgMask, workW, workH, openRadius)
        val opened = dilateSeparable(eroded, workW, workH, openRadius)

        // Step 3 + 4: Find 8-connected regions, fill holes, and classify PICTURE regions.
        val labels = IntArray(total)
        val pictureMask = BooleanArray(total)
        val minArea = total * 0.0015f
        val maxArea = total * 0.60f
        val minShortSide = workW * 0.05f

        var currentLabel = 0
        var bfsQueue = IntArray(256)

        for (start in 0 until total) {
            if (!opened[start] || labels[start] != 0) continue
            currentLabel++
            val label = currentLabel

            var head = 0
            var tail = 0
            labels[start] = label
            bfsQueue[tail++] = start

            var minX = start % workW
            var maxX = minX
            var minY = start / workW
            var maxY = minY
            var rawArea = 0

            while (head < tail) {
                val curr = bfsQueue[head++]
                rawArea++
                val cx = curr % workW
                val cy = curr / workW
                if (cx < minX) minX = cx
                if (cx > maxX) maxX = cx
                if (cy < minY) minY = cy
                if (cy > maxY) maxY = cy

                val yMin = if (cy > 0) cy - 1 else 0
                val yMax = if (cy + 1 < workH) cy + 1 else workH - 1
                val xMin = if (cx > 0) cx - 1 else 0
                val xMax = if (cx + 1 < workW) cx + 1 else workW - 1
                for (ny in yMin..yMax) {
                    val rowOffset = ny * workW
                    for (nx in xMin..xMax) {
                        val ni = rowOffset + nx
                        if (!opened[ni] || labels[ni] != 0) continue
                        labels[ni] = label
                        if (tail == bfsQueue.size) {
                            bfsQueue = bfsQueue.copyOf(bfsQueue.size * 2)
                        }
                        bfsQueue[tail++] = ni
                    }
                }
            }

            val boxW = maxX - minX + 1
            val boxH = maxY - minY + 1
            val shortSide = min(boxW, boxH)

            // Fast bounding-box rejection before hole filling.
            if (shortSide < minShortSide) continue
            if (boxW.toLong() * boxH.toLong() < minArea) continue
            if (rawArea > maxArea) continue

            // Fill holes inside this region by flood-filling exterior of a 1-px padded bounding box.
            val padW = boxW + 2
            val padH = boxH + 2
            val exterior = BooleanArray(padW * padH)
            var extQueue = IntArray(max(64, padW * 2 + padH * 2))
            var eHead = 0
            var eTail = 0
            exterior[0] = true
            extQueue[eTail++] = 0

            while (eHead < eTail) {
                val pIdx = extQueue[eHead++]
                val px = pIdx % padW
                val py = pIdx / padW

                // 4-connected exterior flood fill so diagonal region boundaries never leak.
                if (px > 0) {
                    val ni = pIdx - 1
                    if (!exterior[ni] && isNotRegionLabel(px - 1, py, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
                if (px + 1 < padW) {
                    val ni = pIdx + 1
                    if (!exterior[ni] && isNotRegionLabel(px + 1, py, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
                if (py > 0) {
                    val ni = pIdx - padW
                    if (!exterior[ni] && isNotRegionLabel(px, py - 1, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
                if (py + 1 < padH) {
                    val ni = pIdx + padW
                    if (!exterior[ni] && isNotRegionLabel(px, py + 1, minX, minY, boxW, boxH, workW, labels, label)) {
                        exterior[ni] = true
                        if (eTail == extQueue.size) extQueue = extQueue.copyOf(extQueue.size * 2)
                        extQueue[eTail++] = ni
                    }
                }
            }

            // Evaluate hole-filled area and picture colour/mid-gray ratio.
            var filledArea = 0
            var nonBgCount = 0
            var picPixelCount = 0

            for (by in 0 until boxH) {
                val wy = minY + by
                val workRow = wy * workW
                val extRow = (by + 1) * padW
                for (bx in 0 until boxW) {
                    if (exterior[extRow + bx + 1]) continue
                    filledArea++
                    val wx = minX + bx
                    val c = workPixels[workRow + wx]
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val dr = r - bgR
                    val dg = g - bgG
                    val db = b - bgB
                    if (dr * dr + dg * dg + db * db <= distSqThreshold) continue

                    nonBgCount++
                    val mx = max(r, max(g, b))
                    val mn = min(r, min(g, b))
                    val yLum = 0.299f * r + 0.587f * g + 0.114f * b
                    if ((mx - mn) > 50 || (yLum >= 60f && yLum <= 200f)) {
                        picPixelCount++
                    }
                }
            }

            val isPicture = filledArea >= minArea &&
                filledArea <= maxArea &&
                shortSide >= minShortSide &&
                nonBgCount > 0 &&
                (picPixelCount.toFloat() / nonBgCount.toFloat()) >= 0.25f

            if (isPicture) {
                for (by in 0 until boxH) {
                    val wy = minY + by
                    val workRow = wy * workW
                    val extRow = (by + 1) * padW
                    for (bx in 0 until boxW) {
                        if (!exterior[extRow + bx + 1]) {
                            pictureMask[workRow + minX + bx] = true
                        }
                    }
                }
            }
        }

        // Step 5: Dilate the picture mask by 2 px.
        return dilateSeparable(pictureMask, workW, workH, 2)
    }

    private fun isNotRegionLabel(
        px: Int,
        py: Int,
        minX: Int,
        minY: Int,
        boxW: Int,
        boxH: Int,
        workW: Int,
        labels: IntArray,
        label: Int
    ): Boolean {
        val bx = px - 1
        val by = py - 1
        if (bx < 0 || bx >= boxW || by < 0 || by >= boxH) return true
        return labels[(minY + by) * workW + (minX + bx)] != label
    }

    /**
     * O(W*H) separable morphological erosion using sliding zero-counts.
     */
    private fun erodeSeparable(src: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray {
        if (radius <= 0) return src.copyOf()
        val horiz = BooleanArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            var zeros = 0
            val initEnd = min(width - 1, radius)
            for (x in 0..initEnd) {
                if (!src[row + x]) zeros++
            }
            for (x in 0 until width) {
                horiz[row + x] = (zeros == 0)
                val outX = x - radius
                if (outX >= 0 && !src[row + outX]) zeros--
                val inX = x + radius + 1
                if (inX < width && !src[row + inX]) zeros++
            }
        }

        val out = BooleanArray(width * height)
        for (x in 0 until width) {
            var zeros = 0
            val initEnd = min(height - 1, radius)
            for (y in 0..initEnd) {
                if (!horiz[y * width + x]) zeros++
            }
            for (y in 0 until height) {
                out[y * width + x] = (zeros == 0)
                val outY = y - radius
                if (outY >= 0 && !horiz[outY * width + x]) zeros--
                val inY = y + radius + 1
                if (inY < height && !horiz[inY * width + x]) zeros++
            }
        }
        return out
    }

    /**
     * O(W*H) separable morphological dilation using sliding true-counts.
     */
    private fun dilateSeparable(src: BooleanArray, width: Int, height: Int, radius: Int): BooleanArray {
        if (radius <= 0) return src.copyOf()
        val horiz = BooleanArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            var trues = 0
            val initEnd = min(width - 1, radius)
            for (x in 0..initEnd) {
                if (src[row + x]) trues++
            }
            for (x in 0 until width) {
                horiz[row + x] = (trues > 0)
                val outX = x - radius
                if (outX >= 0 && src[row + outX]) trues--
                val inX = x + radius + 1
                if (inX < width && src[row + inX]) trues++
            }
        }

        val out = BooleanArray(width * height)
        for (x in 0 until width) {
            var trues = 0
            val initEnd = min(height - 1, radius)
            for (y in 0..initEnd) {
                if (horiz[y * width + x]) trues++
            }
            for (y in 0 until height) {
                out[y * width + x] = (trues > 0)
                val outY = y - radius
                if (outY >= 0 && horiz[outY * width + x]) trues--
                val inY = y + radius + 1
                if (inY < height && horiz[inY * width + x]) trues++
            }
        }
        return out
    }

    private fun convertToGrayscale(pixels: IntArray) {
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val gray = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
    }

    /**
     * Removes isolated dark specks whose 8-connected component has fewer than 4 pixels.
     * Uses compact reusable primitive arrays to avoid GC churn on high-DPI slides.
     * When [excludeMask] is provided, pixels inside the mask are ignored.
     */
    fun removeIsolatedSpecks(
        pixels: IntArray,
        width: Int,
        height: Int,
        excludeMask: BooleanArray? = null
    ) {
        val total = width * height
        if (total == 0 || pixels.size < total) return

        val visited = BooleanArray(total)
        val queue = IntArray(16)
        val compIndices = IntArray(MIN_COMPONENT_PIXELS)

        for (start in 0 until total) {
            if (visited[start]) continue
            if (excludeMask != null && excludeMask[start]) continue
            if ((pixels[start] and 0xFF) >= SPECK_INK_THRESHOLD) continue

            // Fast BFS capped at checking whether component size >= MIN_COMPONENT_PIXELS.
            var head = 0
            var tail = 0
            var count = 0
            var isLarge = false

            visited[start] = true
            queue[tail++] = start
            compIndices[count++] = start

            var dynamicQueue = queue
            while (head < tail) {
                val curr = dynamicQueue[head++]
                val cx = curr % width
                val cy = curr / width

                val yMin = if (cy > 0) cy - 1 else 0
                val yMax = if (cy + 1 < height) cy + 1 else height - 1
                val xMin = if (cx > 0) cx - 1 else 0
                val xMax = if (cx + 1 < width) cx + 1 else width - 1

                for (ny in yMin..yMax) {
                    val rowOffset = ny * width
                    for (nx in xMin..xMax) {
                        val ni = rowOffset + nx
                        if (visited[ni]) continue
                        if (excludeMask != null && excludeMask[ni]) continue
                        if ((pixels[ni] and 0xFF) >= SPECK_INK_THRESHOLD) continue
                        visited[ni] = true
                        if (count < MIN_COMPONENT_PIXELS) {
                            compIndices[count++] = ni
                        } else {
                            isLarge = true
                        }
                        if (tail == dynamicQueue.size) {
                            dynamicQueue = dynamicQueue.copyOf(dynamicQueue.size * 2)
                        }
                        dynamicQueue[tail++] = ni
                    }
                }
            }

            if (!isLarge && count < MIN_COMPONENT_PIXELS) {
                for (k in 0 until count) {
                    pixels[compIndices[k]] = 0xFFFFFFFF.toInt()
                }
            }
        }
    }
}
