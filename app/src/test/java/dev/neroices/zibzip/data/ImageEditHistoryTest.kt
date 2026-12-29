package dev.neroices.zibzip.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ImageEditHistoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun commitOverwrite_and_restoreOriginal_preservesTrueOriginalAcrossMultipleEdits() {
        val vault = tmp.newFolder("vault")
        val history = ImageEditHistory(vault)

        val target = File(tmp.root, "photo.jpg")
        val originalBytes = "original-photo-bytes-0001".toByteArray()
        target.writeBytes(originalBytes)

        val crop1 = File(tmp.root, "crop1.tmp").apply { writeBytes("cropped-v1".toByteArray()) }
        val rec1 = history.commitOverwrite(
            targetFile = target,
            editedTempFile = crop1,
            cropRect = NormalizedCropRect(0.1f, 0.1f, 0.9f, 0.9f),
            rotationDegrees = 0f,
        )
        assertArrayEquals("cropped-v1".toByteArray(), target.readBytes())
        assertEquals(originalBytes.size.toLong(), rec1.originalSize)
        assertNotNull(history.findRecord(target))

        val crop2 = File(tmp.root, "crop2.tmp").apply { writeBytes("cropped-v2-smaller".toByteArray()) }
        val rec2 = history.commitOverwrite(
            targetFile = target,
            editedTempFile = crop2,
            cropRect = NormalizedCropRect(0.2f, 0.2f, 0.8f, 0.8f),
            rotationDegrees = 90f,
        )
        assertEquals(rec1.backupFileName, rec2.backupFileName)
        assertEquals(90f, rec2.rotationDegrees, 0.01f)
        assertArrayEquals("cropped-v2-smaller".toByteArray(), target.readBytes())

        assertTrue(history.restoreOriginal(target))
        assertArrayEquals(originalBytes, target.readBytes())
        assertNull(history.findRecord(target))
    }

    @Test
    fun findRecord_rejectsExternallyModifiedTargetFile() {
        val vault = tmp.newFolder("vault")
        val history = ImageEditHistory(vault)

        val target = File(tmp.root, "pic.png").apply { writeBytes("original-png".toByteArray()) }
        val crop = File(tmp.root, "crop.tmp").apply { writeBytes("edited-png".toByteArray()) }
        history.commitOverwrite(target, crop, NormalizedCropRect(0f, 0f, 0.5f, 0.5f), 0f)

        target.writeBytes("externally-replaced-bytes!".toByteArray())
        assertNull(history.findRecord(target))
        assertFalse(history.restoreOriginal(target))
    }

    @Test
    fun prune_evictsOldestWhenOverMaxBytes() {
        val vault = tmp.newFolder("vault")
        val history = ImageEditHistory(vault, maxTotalBytes = 15L)

        val first = File(tmp.root, "a.jpg").apply { writeBytes(ByteArray(10) { 1 }) }
        val second = File(tmp.root, "b.jpg").apply { writeBytes(ByteArray(10) { 2 }) }
        val tmpA = File(tmp.root, "tmpA").apply { writeBytes("a-edit".toByteArray()) }
        val tmpB = File(tmp.root, "tmpB").apply { writeBytes("b-edit".toByteArray()) }

        history.commitOverwrite(first, tmpA, NormalizedCropRect(0f, 0f, 1f, 1f), 0f)
        Thread.sleep(10)
        history.commitOverwrite(second, tmpB, NormalizedCropRect(0f, 0f, 1f, 1f), 0f)

        assertNull(history.findRecord(first))
        assertNotNull(history.findRecord(second))
    }
}
