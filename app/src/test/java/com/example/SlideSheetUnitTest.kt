package com.example

import com.example.model.CleanLevel
import com.example.model.ColorMode
import com.example.model.ColourFix
import com.example.model.LayoutConfig
import com.example.model.PageOrientation
import com.example.model.SLIDE_SHEET_TEMPLATES
import com.example.model.SheetItem
import com.example.model.SlideOrder
import com.example.pdf.LayoutEngine
import com.example.pdf.PixelProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SlideSheetUnitTest {

    private val aspect16x9 = 16f / 9f

    @Test
    fun templatesMatchExactA4DimensionsFor16x9Slides() {
        val expected = mapOf(
            1 to Pair(28.1f, 15.8f),
            2 to Pair(19.4f, 10.9f),
            3 to Pair(15.8f, 8.9f),
            4 to Pair(13.2f, 7.4f),
            5 to Pair(13.9f, 7.8f),
            6 to Pair(11.6f, 6.6f),
            7 to Pair(10.6f, 6.0f),
            8 to Pair(9.5f, 5.3f),
            9 to Pair(9.5f, 5.3f),
            10 to Pair(9.2f, 5.2f)
        )

        for (template in SLIDE_SHEET_TEMPLATES) {
            val layout = LayoutEngine.computePageLayout(template.config, aspect16x9)
            val exp = expected.getValue(template.id)
            assertEquals("Template ${template.id} width cm", exp.first, layout.drawWidthCm, 0.15f)
            assertEquals("Template ${template.id} height cm", exp.second, layout.drawHeightCm, 0.15f)

            // Verify exact A4 point dimensions
            if (template.config.orientation == PageOrientation.PORTRAIT) {
                assertEquals(595f, layout.pageWidthPt, 0.01f)
                assertEquals(842f, layout.pageHeightPt, 0.01f)
            } else {
                assertEquals(842f, layout.pageWidthPt, 0.01f)
                assertEquals(595f, layout.pageHeightPt, 0.01f)
            }

            // Verify aspect ratio preserved (no stretch or crop)
            for (slot in layout.slots) {
                val ratio = slot.rectMm.width / slot.rectMm.height
                assertEquals("Template ${template.id} aspect ratio", aspect16x9, ratio, 0.01f)
            }
        }
    }

    @Test
    fun pageCountMathFor17SlidesRemove2() {
        val items = MutableList<SheetItem>(17) { idx ->
            SheetItem.Slide(pdfPageIndex = idx, removed = idx == 0 || idx == 1)
        }
        val finalCount = items.count { it !is SheetItem.Slide || !it.removed }
        assertEquals(15, finalCount)

        val t3 = LayoutEngine.computePageLayout(SLIDE_SHEET_TEMPLATES.first { it.id == 3 }.config, aspect16x9)
        assertEquals(5, t3.pageCount(finalCount))

        val t9 = LayoutEngine.computePageLayout(SLIDE_SHEET_TEMPLATES.first { it.id == 9 }.config, aspect16x9)
        assertEquals(2, t9.pageCount(finalCount))
    }

    @Test
    fun blankSlideInsertedAtExactPosition() {
        val list = mutableListOf<SheetItem>(
            SheetItem.Slide(0),
            SheetItem.Slide(1),
            SheetItem.Slide(2)
        )
        val blank = SheetItem.Blank(id = "b1")
        list.add(2, blank)
        assertEquals(listOf("slide_0", "slide_1", "blank_b1", "slide_2"), list.map { it.itemKey })
    }

    @Test
    fun rowWiseAndColumnWiseOrderingAreCorrect() {
        val rowConfig = LayoutConfig(rows = 3, cols = 2, order = SlideOrder.ROW_WISE)
        val rowLayout = LayoutEngine.computePageLayout(rowConfig, aspect16x9)
        assertEquals(0, rowLayout.slots[1].row)
        assertEquals(1, rowLayout.slots[1].col)

        val colConfig = LayoutConfig(rows = 3, cols = 2, order = SlideOrder.COLUMN_WISE)
        val colLayout = LayoutEngine.computePageLayout(colConfig, aspect16x9)
        assertEquals(1, colLayout.slots[1].row)
        assertEquals(0, colLayout.slots[1].col)
    }

    @Test
    fun defaultTemplatesArrangeSlidesVerticallyTopToBottomWithinA4Bounds() {
        for (template in SLIDE_SHEET_TEMPLATES) {
            val layout = LayoutEngine.computePageLayout(template.config, aspect16x9)
            assertEquals("Template ${template.id} default order", SlideOrder.COLUMN_WISE, template.config.order)

            val rows = template.config.rows
            val slots = layout.slots

            // First slide starts at top-left (row 0, col 0)
            assertEquals("Template ${template.id} first row", 0, slots[0].row)
            assertEquals("Template ${template.id} first col", 0, slots[0].col)

            // Every subsequent slide in a column sits directly below the previous slide
            for (i in 1 until slots.size) {
                val prev = slots[i - 1]
                val curr = slots[i]
                if (curr.col == prev.col) {
                    assertEquals("Template ${template.id} aligned left", prev.rectMm.left, curr.rectMm.left, 0.01f)
                    assertEquals("Template ${template.id} next row", prev.row + 1, curr.row)
                    assertTrue(
                        "Template ${template.id} slide $i must be below slide ${i - 1} without overlap",
                        curr.rectMm.top >= prev.rectMm.bottom + template.config.gapMm - 0.01f
                    )
                } else {
                    assertEquals("Template ${template.id} new column starts at row 0", 0, curr.row)
                    assertEquals("Template ${template.id} top aligns with row 0", slots[0].rectMm.top, curr.rectMm.top, 0.01f)
                }
            }

            // All slides fit inside A4 margins and boundaries with zero overlap
            val m = template.config.marginMm
            for (i in slots.indices) {
                val r = slots[i].rectMm
                assertTrue(r.left >= m - 0.01f)
                assertTrue(r.top >= m - 0.01f)
                assertTrue(r.right <= layout.pageWidthMm - m + 0.01f)
                assertTrue(r.bottom <= layout.pageHeightMm - m + 0.01f)
            }
            if (rows >= 2) {
                assertEquals(slots[0].col, slots[1].col)
                assertTrue(slots[1].rectMm.top > slots[0].rectMm.bottom)
            }
        }
    }

    @Test
    fun notesBoxPresentForTemplates4_6_8() {
        val t4 = LayoutEngine.computePageLayout(SLIDE_SHEET_TEMPLATES.first { it.id == 4 }.config, aspect16x9)
        assertNotNull(t4.notesBoxMm)
        assertEquals(40f, t4.notesBoxMm!!.height, 0.5f)

        val t6 = LayoutEngine.computePageLayout(SLIDE_SHEET_TEMPLATES.first { it.id == 6 }.config, aspect16x9)
        assertNotNull(t6.notesBoxMm)
        assertTrue(t6.notesBoxMm!!.left > t6.slots.first().rectMm.right)

        val t8 = LayoutEngine.computePageLayout(SLIDE_SHEET_TEMPLATES.first { it.id == 8 }.config, aspect16x9)
        assertNotNull(t8.notesBoxMm)
        // Template 8 packs rows tightly at the top so the Quick Note box fills > 90mm below
        assertTrue(t8.notesBoxMm!!.height > 90f)
    }

    @Test
    fun blackBackgroundBecomesPureWhiteAndAllInkColoursAreDarkInBwMode() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val yellow = 0xFFFFFF00.toInt()
        val green = 0xFF00FF00.toInt()
        val orange = 0xFFFF8800.toInt()
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0088FF.toInt()

        // Pad with mostly black pixels so median Y < 128 -> DARK slide
        val pixels = IntArray(64) { black }
        pixels[0] = white
        pixels[1] = yellow
        pixels[2] = green
        pixels[3] = orange
        pixels[4] = red
        pixels[5] = blue

        assertTrue(PixelProcessor.detectIsDark(pixels))

        PixelProcessor.processPixelsInPlace(
            pixels = pixels,
            width = 8,
            height = 8,
            colourFix = ColourFix.AUTO,
            colorMode = ColorMode.BW,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.NORMAL
        )

        // Black background pixel must be pure white
        assertEquals(0xFFFFFFFF.toInt(), pixels[20])

        // Every coloured handwriting pixel must be pure black (max channel = 255 >= 150)
        for (idx in 0..5) {
            val gray = pixels[idx] and 0xFF
            assertEquals("Colour ink index $idx should be crisp black on white", 0, gray)
        }
    }

    @Test
    fun deepCleanRemovesIsolatedSpecksUnder4Pixels() {
        // 10x10 mostly dark background with:
        // - 2-pixel speck at (1,1) and (1,2) -> MUST be erased to white
        // - 4-pixel stroke at (6,6),(6,7),(7,6),(7,7) -> MUST remain black
        val w = 10
        val h = 10
        val pixels = IntArray(w * h) { 0xFF000000.toInt() }
        pixels[1 * w + 1] = 0xFFFFFFFF.toInt()
        pixels[1 * w + 2] = 0xFFFFFFFF.toInt()

        pixels[6 * w + 6] = 0xFFFFFFFF.toInt()
        pixels[6 * w + 7] = 0xFFFFFFFF.toInt()
        pixels[7 * w + 6] = 0xFFFFFFFF.toInt()
        pixels[7 * w + 7] = 0xFFFFFFFF.toInt()

        PixelProcessor.processPixelsInPlace(
            pixels = pixels,
            width = w,
            height = h,
            colourFix = ColourFix.INVERT,
            colorMode = ColorMode.BW,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.DEEP
        )

        assertEquals(0xFFFFFFFF.toInt(), pixels[1 * w + 1])
        assertEquals(0xFFFFFFFF.toInt(), pixels[1 * w + 2])
        assertEquals(0xFF000000.toInt(), pixels[6 * w + 6])
        assertEquals(0xFF000000.toInt(), pixels[7 * w + 7])
    }

    @Test
    fun colourModeDarkSlideMakesBlackWhiteAndPreservesHue() {
        val pixels = IntArray(64) { 0xFF080808.toInt() }
        pixels[0] = 0xFFFFE040.toInt() // bright yellow stroke
        pixels[1] = 0xFF00FF60.toInt() // bright green stroke

        PixelProcessor.processPixelsInPlace(
            pixels = pixels,
            width = 8,
            height = 8,
            colourFix = ColourFix.AUTO,
            colorMode = ColorMode.COLOUR,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.NORMAL
        )

        // Near-black background becomes pure white
        assertEquals(0xFFFFFFFF.toInt(), pixels[20])

        // Yellow stroke retains dominant red/green over blue and is darkened if bright colourful
        val yPx = pixels[0]
        val yr = (yPx ushr 16) and 0xFF
        val yg = (yPx ushr 8) and 0xFF
        val yb = yPx and 0xFF
        assertTrue("Yellow stroke should stay warm/readable", yr > yb && yg > yb)

        // Green stroke keeps green dominance
        val gPx = pixels[1]
        val gr = (gPx ushr 16) and 0xFF
        val gg = (gPx ushr 8) and 0xFF
        val gb = gPx and 0xFF
        assertTrue("Green stroke should stay green", gg > gr && gg > gb)
    }

    @Test
    fun keepOriginalDoesNotModifyColourModePixels() {
        val sample = 0xFF123456.toInt()
        val pixels = IntArray(16) { sample }
        PixelProcessor.processPixelsInPlace(
            pixels = pixels,
            width = 4,
            height = 4,
            colourFix = ColourFix.KEEP,
            colorMode = ColorMode.COLOUR,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.DEEP
        )
        assertEquals(sample, pixels[0])
        assertFalse(abs(0) > 1)
    }

    @Test
    fun deepCleanPreservesPhotosAndBannersWhileCleaningTextAndHandwritingLikeNormal() {
        val w = 800
        val h = 450
        val bg = 0xFF0A0A0A.toInt()
        val white = 0xFFFFFFFF.toInt()
        val original = IntArray(w * h) { bg }

        // 1. Thin white handwriting stroke (3 px tall, 120 px wide) at (40, 380)
        for (y in 380..382) {
            for (x in 40..160) original[y * w + x] = white
        }

        // 2. Big pure-white title block (60 x 60) at (40, 40) -> NOT colourful/mid-gray, must become BLACK
        for (y in 40 until 100) {
            for (x in 40 until 100) original[y * w + x] = white
        }

        // 3. Colourful photo region (180 x 180) at (560, 120) with mid-gray & colourful pixels + bright Y>220 highlight
        for (y in 120 until 300) {
            for (x in 560 until 740) {
                original[y * w + x] = when {
                    x in 620..621 && y in 180..180 -> 0xFF101010.toInt() // tiny 2-px dark detail inside photo
                    y < 180 -> 0xFFDC9678.toInt() // warm skin tone (colourful, Y ~ 166)
                    y < 240 -> 0xFF646464.toInt() // mid-gray shirt (Y = 100)
                    else -> 0xFFFAFAFA.toInt()    // bright highlight (Y = 250 > 220 -> white)
                }
            }
        }

        // 4. Filled "Topics to be Covered" banner (260 x 60) at (40, 180) light gray fill with dark text line inside
        for (y in 180 until 240) {
            for (x in 40 until 300) {
                val isText = (y in 204..216 && x in 80..260)
                original[y * w + x] = if (isText) 0xFF141414.toInt() else 0xFFB8B8B8.toInt() // Y = 184 light gray
            }
        }

        // 5. Small isolated 2-pixel speck outside mask at (400, 400)
        original[400 * w + 400] = white
        original[400 * w + 401] = white

        val normalPixels = original.copyOf()
        val deepPixels = original.copyOf()

        PixelProcessor.processPixelsInPlace(
            pixels = normalPixels,
            width = w,
            height = h,
            colourFix = ColourFix.AUTO,
            colorMode = ColorMode.BW,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.NORMAL
        )
        PixelProcessor.processPixelsInPlace(
            pixels = deepPixels,
            width = w,
            height = h,
            colourFix = ColourFix.AUTO,
            colorMode = ColorMode.BW,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.DEEP
        )

        // Background is pure white in both
        assertEquals(0xFFFFFFFF.toInt(), deepPixels[10 * w + 10])

        // Thin handwriting pixel is IDENTICAL in Normal Clean and Deep Clean
        assertEquals(normalPixels[381 * w + 100], deepPixels[381 * w + 100])
        assertEquals(0, deepPixels[381 * w + 100] and 0xFF)

        // Big pure-white title block becomes crisp BLACK (NOT treated as a picture)
        assertEquals(0, deepPixels[70 * w + 70] and 0xFF)

        // Teacher photo keeps natural grayscale Y (NOT inverted like Normal Clean)
        val skinExpectedY = (0.299f * 0xDC + 0.587f * 0x96 + 0.114f * 0x78).toInt()
        val skinActual = deepPixels[150 * w + 650] and 0xFF
        assertTrue("Photo skin keeps natural luminance", abs(skinActual - skinExpectedY) <= 1)
        assertEquals(100, deepPixels[210 * w + 650] and 0xFF) // mid-gray shirt preserved
        assertEquals(255, deepPixels[270 * w + 650] and 0xFF) // Y > 220 becomes white

        // Tiny 2-px dark detail INSIDE photo mask must NOT be erased by speck removal
        assertTrue("Dark detail inside photo stays dark", (deepPixels[180 * w + 620] and 0xFF) < 30)

        // "Topics to be Covered" banner keeps natural light gray fill with black text inside
        assertEquals(184, deepPixels[190 * w + 100] and 0xFF)
        assertEquals(20, deepPixels[210 * w + 150] and 0xFF)

        // Normal Clean remains unchanged (still maps mid-gray shirt via Normal threshold)
        assertTrue("Normal Clean still processes photo via Normal formula",
            (normalPixels[210 * w + 650] and 0xFF) != 100)

        // Isolated 2-pixel speck outside mask is erased to white in Deep Clean
        assertEquals(0xFFFFFFFF.toInt(), deepPixels[400 * w + 400])
        assertEquals(0xFFFFFFFF.toInt(), deepPixels[400 * w + 401])
    }

    @Test
    fun darkSlideWithLightPanelPreservesPanelAndWhitensMarginsInBothModes() {
        val w = 800
        val h = 450
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val original = IntArray(w * h) { black }

        // Large light infographic/table panel covering > 55% of slide (so WHOLE-slide median is LIGHT,
        // while outer 3% border median is BLACK -> MUST be detected as DARK!)
        for (y in 35 until 415) {
            for (x in 80 until 720) {
                original[y * w + x] = when {
                    y in 195..205 && x in 200..400 -> 0xFF141414.toInt() // dark text inside row (Y = 20)
                    y in 180..220 && x in 100..700 -> 0xFFB0B0B0.toInt() // highlighted table row (Y = 176)
                    y in 260..320 && x in 140..300 -> 0xFF828282.toInt() // medium gray diagram box (Y = 130)
                    else -> 0xFFE6E6E6.toInt()                           // light panel paper (Y = 230)
                }
            }
        }

        // Thin white handwriting outside panel on black margin at (30, 200)
        for (y in 198..200) {
            for (x in 28..58) original[y * w + x] = white
        }

        assertTrue("Outer 3% border is black, so slide MUST be detected as DARK",
            PixelProcessor.detectIsDark(original, w, h))

        val normalPixels = original.copyOf()
        val deepPixels = original.copyOf()

        PixelProcessor.processPixelsInPlace(
            pixels = normalPixels,
            width = w,
            height = h,
            colourFix = ColourFix.AUTO,
            colorMode = ColorMode.BW,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.NORMAL
        )
        PixelProcessor.processPixelsInPlace(
            pixels = deepPixels,
            width = w,
            height = h,
            colourFix = ColourFix.AUTO,
            colorMode = ColorMode.BW,
            backgroundRemoval = true,
            cleanLevel = CleanLevel.DEEP
        )

        val expectedRowGray = (((176f - 30f) * 255f) / 195f).toInt().coerceIn(0, 255)
        val expectedBoxGray = (((130f - 30f) * 255f) / 195f).toInt().coerceIn(0, 255)

        for (modePixels in listOf(normalPixels, deepPixels)) {
            // Black margins become pure white
            assertEquals(0xFFFFFFFF.toInt(), modePixels[10 * w + 10])
            assertEquals(0xFFFFFFFF.toInt(), modePixels[440 * w + 790])

            // Light panel paper (Y=230) becomes pure white
            assertEquals(255, modePixels[60 * w + 200] and 0xFF)

            // Highlighted table row stays readable light gray with pure black text inside
            val rowGray = modePixels[185 * w + 200] and 0xFF
            assertTrue("Highlighted row gray ~ $expectedRowGray, got $rowGray",
                abs(rowGray - expectedRowGray) <= 2)
            assertEquals("Dark text inside highlighted row stays crisp black",
                0, modePixels[200 * w + 250] and 0xFF)

            // Diagram box stays medium gray (never inverted or hard-thresholded to black)
            val boxGray = modePixels[290 * w + 200] and 0xFF
            assertTrue("Diagram box gray ~ $expectedBoxGray, got $boxGray",
                abs(boxGray - expectedBoxGray) <= 2)

            // White handwriting on black margin becomes crisp black
            assertEquals(0, modePixels[199 * w + 40] and 0xFF)
        }
    }
}
