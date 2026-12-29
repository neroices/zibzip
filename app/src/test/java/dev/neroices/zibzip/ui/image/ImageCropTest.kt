package dev.neroices.zibzip.ui.image

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ImageCropTest {

    private val square800 = Rect(100f, 100f, 900f, 900f)

    @Test
    fun `containScale fits the viewport`() {
        assertEquals(0.5f, containScale(bitmapW = 1000, bitmapH = 500, viewportW = 500, viewportH = 500))
        assertEquals(1f, containScale(bitmapW = 250, bitmapH = 500, viewportW = 500, viewportH = 500))
    }

    @Test
    fun `imageRect centres the scaled bitmap`() {
        val rect = imageRect(
            viewportW = 1000,
            viewportH = 1000,
            bitmapW = 1000,
            bitmapH = 500,
            drawScale = 0.5f,
            offset = Offset.Zero,
        )
        assertEquals(250f, rect.left)
        assertEquals(375f, rect.top)
        assertEquals(750f, rect.right)
        assertEquals(625f, rect.bottom)
    }

    @Test
    fun `cropBounds keeps the square centred without offset`() {
        val bounds = cropBounds(
            bitmapW = 1000,
            bitmapH = 500,
            viewportW = 1000,
            viewportH = 1000,
            drawScale = 1.6f,
            offset = Offset.Zero,
            crop = square800,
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
            drawScale = 3.2f,
            offset = Offset.Zero,
            crop = square800,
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
            crop = square800,
        )
        assertEquals(400f, clamped.x)
        assertEquals(0f, clamped.y)
    }

    @Test
    fun `clampOffset survives a degenerate range from rounding`() {
        // Slightly less than the scale needed to cover the crop: the old bounds inverted.
        val clamped = clampOffset(
            offset = Offset(1000f, 1000f),
            viewportW = 1000,
            viewportH = 1000,
            bitmapW = 100,
            bitmapH = 100,
            drawScale = 7.999f,
            crop = square800,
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
            crop = square800,
        )
        val bounds = cropBounds(
            bitmapW = 1000,
            bitmapH = 500,
            viewportW = 1000,
            viewportH = 1000,
            drawScale = 1.6f,
            offset = offset,
            crop = square800,
        )
        assertEquals(500, bounds.left)
        assertEquals(1000, bounds.right)
        assertEquals(500, bounds.bottom)
        assertEquals(bounds.width, bounds.height)
    }

    @Test
    fun `cropBounds maps a freeform rectangle`() {
        val bounds = cropBounds(
            bitmapW = 1000,
            bitmapH = 500,
            viewportW = 1000,
            viewportH = 1000,
            drawScale = 1.6f,
            offset = Offset.Zero,
            crop = Rect(100f, 200f, 900f, 600f),
        )
        assertEquals(250, bounds.left)
        assertEquals(63, bounds.top)
        assertEquals(750, bounds.right)
        assertEquals(313, bounds.bottom)
        assertEquals(2, bounds.width / bounds.height)
    }

    @Test
    fun `fitAspect keeps the requested ratio inside the bounds`() {
        val square = fitAspect(Rect(0f, 0f, 1000f, 500f), 1f)
        assertEquals(500f, square.width, 0.001f)
        assertEquals(500f, square.height, 0.001f)
        assertEquals(250f, square.left, 0.001f)

        val wide = fitAspect(Rect(0f, 0f, 1000f, 500f), 4f)
        assertEquals(1000f, wide.width, 0.001f)
        assertEquals(250f, wide.height, 0.001f)
        assertEquals(125f, wide.top, 0.001f)
    }

    @Test
    fun `initial crop uses the image aspect`() {
        val rect = initialCrop(viewportW = 1000, viewportH = 1000, bitmapW = 1000, bitmapH = 500)
        assertEquals(2f, rect.width / rect.height, 0.001f)
        assertTrue(rect.left >= 0f && rect.right <= 1000f)
        assertTrue(rect.top >= 0f && rect.bottom <= 1000f)
    }

    @Test
    fun `moveCrop stays inside the bounds`() {
        val moved = moveCrop(
            rect = Rect(100f, 100f, 300f, 300f),
            delta = Offset(-1000f, 1000f),
            bounds = Rect(0f, 0f, 1000f, 1000f),
        )
        assertEquals(Rect(0f, 800f, 200f, 1000f), moved)
    }

    @Test
    fun `resizeCrop keeps a locked aspect on corners`() {
        val resized = resizeCrop(
            rect = Rect(100f, 100f, 300f, 200f),
            handle = CropHandle.BottomRight,
            delta = Offset(10f, 10f),
            bounds = Rect(0f, 0f, 1000f, 1000f),
            minSize = 10f,
            aspect = 2f,
        )
        assertEquals(2f, resized.width / resized.height, 0.001f)
        assertEquals(100f, resized.left, 0.001f)
        assertEquals(100f, resized.top, 0.001f)
    }

    @Test
    fun `resizeCrop enforces the minimum size`() {
        val resized = resizeCrop(
            rect = Rect(100f, 100f, 200f, 200f),
            handle = CropHandle.Right,
            delta = Offset(-1000f, 0f),
            bounds = Rect(0f, 0f, 1000f, 1000f),
            minSize = 50f,
            aspect = null,
        )
        assertEquals(50f, resized.width, 0.001f)
    }

    @Test
    fun `hitTest finds corners edges and the inside`() {
        val rect = Rect(100f, 100f, 500f, 500f)
        assertEquals(CropHandle.TopLeft, hitTest(rect, Offset(102f, 98f), 20f))
        assertEquals(CropHandle.Right, hitTest(rect, Offset(505f, 300f), 20f))
        assertEquals(CropHandle.Bottom, hitTest(rect, Offset(300f, 505f), 20f))
        assertNull(hitTest(rect, Offset(300f, 300f), 20f))
    }

    @Test
    fun `a handle always resizes even in pan mode`() {
        assertEquals(
            DragActivity.Resize(CropHandle.TopLeft),
            dragActivityFor(CropHandle.TopLeft, inside = true, mode = CropDragMode.Pan),
        )
    }

    @Test
    fun `inside the box moves it in box mode`() {
        assertEquals(DragActivity.Move, dragActivityFor(null, inside = true, mode = CropDragMode.Box))
    }

    @Test
    fun `inside the box pans the image in pan mode`() {
        assertEquals(DragActivity.Pan, dragActivityFor(null, inside = true, mode = CropDragMode.Pan))
    }

    @Test
    fun `outside the box pans`() {
        assertEquals(DragActivity.Pan, dragActivityFor(null, inside = false, mode = CropDragMode.Box))
    }

    @Test
    fun `normalized crop maps cleanly to full resolution pixel bounds`() {
        val norm = normalizedCropRectOf(CropBounds(100, 50, 900, 450), bitmapW = 1000, bitmapH = 500)
        val full = pixelCropBoundsOf(norm, fullW = 4000, fullH = 2000)
        assertEquals(CropBounds(400, 200, 3600, 1800), full)
    }

    @Test
    fun `uniqueCopyFile avoids overwriting existing copies`() {
        val dir = Files.createTempDirectory("crop-copy-test").toFile()
        try {
            val orig = File(dir, "vacation.png").apply { writeBytes(byteArrayOf(1)) }
            val first = uniqueCopyFile(orig)
            assertEquals("vacation_cropped.png", first.name)
            first.writeBytes(byteArrayOf(2))
            val second = uniqueCopyFile(orig)
            assertEquals("vacation_cropped_2.png", second.name)
        } finally {
            dir.deleteRecursively()
        }
    }
}
