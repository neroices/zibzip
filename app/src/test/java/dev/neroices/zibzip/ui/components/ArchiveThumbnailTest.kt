package dev.neroices.zibzip.ui.components

import dev.neroices.zibzip.domain.ArchiveEntryItem
import dev.neroices.zibzip.domain.ArchiveFormat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ArchiveThumbnailTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun isZipThumbnailEligible_filtersByFormatEncryptionTypeAndSize() {
        val validImg = ArchiveEntryItem("pics/a.jpg", false, 4096, 3000, 0L, isEncrypted = false)
        assertTrue(isZipThumbnailEligible(ArchiveFormat.ZIP, validImg))
        assertFalse(isZipThumbnailEligible(ArchiveFormat.SEVEN_Z, validImg))
        assertFalse(isZipThumbnailEligible(ArchiveFormat.TAR_ZST, validImg))
        assertFalse(isZipThumbnailEligible(ArchiveFormat.ZIP, validImg.copy(isEncrypted = true)))
        assertFalse(isZipThumbnailEligible(ArchiveFormat.ZIP, validImg.copy(isDirectory = true)))
        assertFalse(isZipThumbnailEligible(ArchiveFormat.ZIP, validImg.copy(path = "icon.svg")))
        assertFalse(isZipThumbnailEligible(ArchiveFormat.ZIP, validImg.copy(path = "readme.txt")))
        assertFalse(
            isZipThumbnailEligible(
                ArchiveFormat.ZIP,
                validImg.copy(size = ThumbnailLoader.MAX_ARCHIVE_THUMB_ENTRY_BYTES + 1),
            ),
        )
    }

    @Test
    fun readZipEntryBytes_readsMatchingEntryAndEnforcesCap() {
        val zipFile = File(tmp.root, "album.zip")
        val payload = byteArrayOf(1, 2, 3, 4, 5, 6)
        ZipOutputStream(zipFile.outputStream()).use { zos ->
            zos.putNextEntry(ZipEntry("photos/cover.jpg"))
            zos.write(payload)
            zos.closeEntry()
        }

        assertArrayEquals(payload, readZipEntryBytes(zipFile, "photos/cover.jpg", 1024))
        assertArrayEquals(payload, readZipEntryBytes(zipFile, "/photos/cover.jpg", 1024))
        assertNull(readZipEntryBytes(zipFile, "photos/cover.jpg", 4))
        assertNull(readZipEntryBytes(zipFile, "missing.jpg", 1024))
    }
}
