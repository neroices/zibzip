package dev.neroices.zibzip.ui.image

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageCropTest {

    @Test
    fun `coverScale fills the crop square`() {
        assertEquals(1f, coverScale(bitmapW = 1000, bitmapH = 500, cropSide = 500f))
        assertEquals(2f, coverScale(bitmapW = 250, bitmapH = 500, cropSide = 500f))
    }

    @Test
    fun `cropBounds keeps the square centred without offset`() {
        val bounds = cropBounds(
            bitmapW = 1000,
            bitmapH = 500,
            viewportW = 1000,
            viewportH = 1000,
            cropSide = 800f,
            drawScale = 1.6f,
            offset = Offset.Zero,
        )
        assertEquals(250, bounds.left)
        assertEquals(0, bounds.top)
        assertEquals(750, bounds.right)
        assertEquals(500, bounds.bottom)
        assertEquals(bounds.width, bounds.height)
    }

    @Test
    fun `cropBounds shrinks when zoomed in`() {
        val bounds = cropBounds(
            bitmapW = 1000,
            bitmapH = 500,
            viewportW = 1000,
            viewportH = 1000,
            cropSide = 800f,
            drawScale = 3.2f,
            offset = Offset.Zero,
        )
        assertEquals(375, bounds.left)
        assertEquals(125, bounds.top)
        assertEquals(625, bounds.right)
        assertEquals(375, bounds.bottom)
    }

    @Test
    fun `clampOffset keeps the image covering the crop square`() {
        val clamped = clampOffset(
            offset = Offset(1000f, 1000f),
            viewportW = 1000,
            viewportH = 1000,
            bitmapW = 1000,
            bitmapH = 500,
            drawScale = 1.6f,
            cropSide = 800f,
        )
        assertEquals(400f, clamped.x)
        assertEquals(0f, clamped.y)
    }

    @Test
    fun `clampOffset survives a degenerate range from rounding`() {
        // Slightly less than coverScale: the old bounds inverted and coerceIn threw.
        val clamped = clampOffset(
            offset = Offset(1000f, 1000f),
            viewportW = 1000,
            viewportH = 1000,
            bitmapW = 100,
            bitmapH = 100,
            drawScale = 7.999f,
            cropSide = 800f,
        )
        assertEquals(0f, clamped.x)
        assertEquals(0f, clamped.y)
    }

    @Test
    fun `cropBounds stays inside the bitmap at the edges`() {
        val offset = clampOffset(
            offset = Offset(-4000f, 4000f),
            viewportW = 1000,
            viewportH = 1000,
            bitmapW = 1000,
            bitmapH = 500,
            drawScale = 1.6f,
            cropSide = 800f,
        )
        val bounds = cropBounds(
            bitmapW = 1000,
            bitmapH = 500,
            viewportW = 1000,
            viewportH = 1000,
            cropSide = 800f,
            drawScale = 1.6f,
            offset = offset,
        )
        assertEquals(500, bounds.left)
        assertEquals(1000, bounds.right)
        assertEquals(500, bounds.bottom)
        assertEquals(bounds.width, bounds.height)
    }
}
