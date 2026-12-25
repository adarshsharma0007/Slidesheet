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
     * Detects whether the image has a predominantly dark background by sampling
     * every 8th pixel and comparing the median luminance Y against 128.
     */
    fun detectIsDark(pixels: IntArray): Boolean {
        if (pixels.isEmpty()) return false
        val hist = IntArray(256)
        var count = 0
        var i = 0
        val len = pixels.size
        while (i < len) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val y = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            hist[y]++
            count++
            i += SAMPLE_STRIDE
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
            ColourFix.AUTO -> detectIsDark(pixels)
            ColourFix.KEEP -> return
        }

        when (colorMode) {
            ColorMode.BW -> {
                val low = cleanLevel.lowThreshold
                val high = cleanLevel.highThreshold
                val invRange = 1f / (high - low).coerceAtLeast(1f)
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val r = (c ushr 16) and 0xFF
                    val g = (c ushr 8) and 0xFF
                    val b = c and 0xFF
                    val s = if (isDark) {
                        max(r, max(g, b))
                    } else {
                        255 - min(r, min(g, b))
                    }
                    val t = ((s - low) * invRange).coerceIn(0f, 1f)
                    val gray = (255f * (1f - t)).roundToInt().coerceIn(0, 255)
                    pixels[i] = (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
                }
                if (cleanLevel == CleanLevel.DEEP) {
                    removeIsolatedSpecks(pixels, width, height)
                }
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
     */
    fun removeIsolatedSpecks(pixels: IntArray, width: Int, height: Int) {
        val total = width * height
        if (total == 0 || pixels.size < total) return

        val visited = BooleanArray(total)
        val queue = IntArray(16)
        val compIndices = IntArray(MIN_COMPONENT_PIXELS)

        for (start in 0 until total) {
            if (visited[start]) continue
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
