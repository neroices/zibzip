package dev.neroices.zibzip.ui.fileops

import dev.neroices.zibzip.data.ConflictChoice
import dev.neroices.zibzip.data.ConflictResolution
import dev.neroices.zibzip.domain.ArchiveFormat
import dev.neroices.zibzip.domain.OpState
import dev.neroices.zibzip.domain.OperationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileOpHelpersTest {

    @Test
    fun swapArchiveExtension_preservesTypedBaseNameAcrossAllFormats() {
        assertEquals(
            "Download.zip",
            swapArchiveExtension("Download.7z", ArchiveFormat.SEVEN_Z, ArchiveFormat.ZIP),
        )
        assertEquals(
            "Download.tar.zst",
            swapArchiveExtension("Download.zip", ArchiveFormat.ZIP, ArchiveFormat.TAR_ZST),
        )
        assertEquals(
            "Download.tar.gz",
            swapArchiveExtension("Download.tar.zst", ArchiveFormat.TAR_ZST, ArchiveFormat.TAR_GZ),
        )
        assertEquals(
            "Download.tar.bz2",
            swapArchiveExtension("Download.tar.gz", ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_BZ2),
        )
        assertEquals(
            "Download.tar.xz",
            swapArchiveExtension("Download.tar.bz2", ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_XZ),
        )
        assertEquals(
            "Download.rar",
            swapArchiveExtension("Download.tar.xz", ArchiveFormat.TAR_XZ, ArchiveFormat.RAR),
        )
        assertEquals(
            "release.v2.7z",
            swapArchiveExtension("release.v2.rar", ArchiveFormat.RAR, ArchiveFormat.SEVEN_Z),
        )
        assertEquals(
            "my backup.zst",
            swapArchiveExtension("my backup.gz", ArchiveFormat.GZ, ArchiveFormat.ZST),
        )
    }

    @Test
    fun validateArchiveFileName_checksStemAndInvalidChars() {
        assertTrue(validateArchiveFileName("Download.7z", ArchiveFormat.SEVEN_Z))
        assertTrue(validateArchiveFileName("backup.tar.zst", ArchiveFormat.TAR_ZST))
        assertFalse(validateArchiveFileName("", ArchiveFormat.SEVEN_Z))
        assertFalse(validateArchiveFileName(".7z", ArchiveFormat.SEVEN_Z))
        assertFalse(validateArchiveFileName("a/b.7z", ArchiveFormat.SEVEN_Z))
        assertFalse(validateArchiveFileName("..", ArchiveFormat.ZIP))
    }

    @Test
    fun formatUnixMode_formatsPosixTriplets() {
        assertEquals("rw-rw----", formatUnixMode(0b110_110_000))
        assertEquals("rwxr-xr-x", formatUnixMode(0b111_101_101))
        assertEquals("rw-r--r--", formatUnixMode(0b110_100_100))
        assertEquals("---------", formatUnixMode(0))
    }

    @Test
    fun formatEtaSeconds_handlesBoundsAndUnits() {
        assertNull(formatEtaSeconds(0, 0, 100))
        assertNull(formatEtaSeconds(100, 100, 100))
        assertNull(formatEtaSeconds(50, 100, 0))
        assertEquals("5 s", formatEtaSeconds(500, 1000, 100))
        assertEquals("1 min 30 s", formatEtaSeconds(0, 9000, 100))
        assertEquals("1 h 5 min", formatEtaSeconds(0, 3900 * 100L, 100))
    }

    @Test
    fun conflictResolution_encodesActionAndApplyAllBit() {
        assertEquals(0, ConflictResolution(ConflictChoice.KeepBoth, false).toNativeCode())
        assertEquals(1, ConflictResolution(ConflictChoice.Replace, false).toNativeCode())
        assertEquals(2, ConflictResolution(ConflictChoice.Skip, false).toNativeCode())
        assertEquals(3, ConflictResolution(ConflictChoice.Cancel, false).toNativeCode())
        assertEquals(17, ConflictResolution(ConflictChoice.Replace, true).toNativeCode())
        assertEquals(18, ConflictResolution(ConflictChoice.Skip, true).toNativeCode())
    }

    @Test
    fun hostCoordinator_prefersHigherPriorityHost() {
        val low = "host-low"
        val high = "host-high"
        FileOpHostCoordinator.register(low, priority = 0)
        FileOpHostCoordinator.register(high, priority = 1)
        try {
            assertTrue(FileOpHostCoordinator.isActiveHost(high))
            assertFalse(FileOpHostCoordinator.isActiveHost(low))
        } finally {
            FileOpHostCoordinator.unregister(high)
            FileOpHostCoordinator.unregister(low)
        }
    }

    @Test
    fun hostCoordinator_tracksMinimizeAndExpandWithoutDoubling() {
        val compress = OpState.Running(title = "Compressing a.7z", id = "t1", kind = OperationKind.Compress)
        val extract = OpState.Running(title = "Extracting b.zip", id = "t2", kind = OperationKind.Extract)
        val delete = OpState.Running(title = "Deleting", id = "t3", kind = OperationKind.Other)

        assertNull(FileOpHostCoordinator.activeSheetTaskId(listOf(delete), emptySet(), null))
        assertEquals("t2", FileOpHostCoordinator.activeSheetTaskId(listOf(compress, extract, delete), emptySet(), null))
        assertEquals("t1", FileOpHostCoordinator.activeSheetTaskId(listOf(compress, extract), setOf("t2"), null))
        assertNull(FileOpHostCoordinator.activeSheetTaskId(listOf(compress, extract), setOf("t1", "t2"), null))
        assertEquals("t1", FileOpHostCoordinator.activeSheetTaskId(listOf(compress, extract), emptySet(), "t1"))

        FileOpHostCoordinator.minimizeTask("t1")
        assertTrue("t1" in FileOpHostCoordinator.minimizedTaskIds.value)
        FileOpHostCoordinator.expandTask("t1")
        assertFalse("t1" in FileOpHostCoordinator.minimizedTaskIds.value)
        assertEquals("t1", FileOpHostCoordinator.preferredTaskId.value)
        FileOpHostCoordinator.pruneInactive(emptySet())
        assertTrue(FileOpHostCoordinator.minimizedTaskIds.value.isEmpty())
        assertNull(FileOpHostCoordinator.preferredTaskId.value)
    }

    @Test
    fun hostCoordinator_requestShowRunningAndPopoverAnchorState() {
        val compress = OpState.Running(title = "Compressing a.7z", id = "t1", kind = OperationKind.Compress)
        val extract = OpState.Running(title = "Extracting b.zip", id = "t2", kind = OperationKind.Extract)
        val copy = OpState.Running(title = "Copying", id = "t3", kind = OperationKind.Other)

        val lowAnchor = "anchor-low"
        val highAnchor = "anchor-high"
        FileOpHostCoordinator.registerPopoverAnchor(lowAnchor, priority = 0)
        FileOpHostCoordinator.registerPopoverAnchor(highAnchor, priority = 1)
        try {
            assertTrue(FileOpHostCoordinator.isActivePopoverAnchor(highAnchor))
            assertFalse(FileOpHostCoordinator.isActivePopoverAnchor(lowAnchor))

            val pulseBefore = FileOpHostCoordinator.minimizePulseEpoch.value
            FileOpHostCoordinator.minimizeTask("t1")
            assertEquals(pulseBefore + 1L, FileOpHostCoordinator.minimizePulseEpoch.value)

            FileOpHostCoordinator.requestShowRunning(listOf(compress))
            assertFalse("t1" in FileOpHostCoordinator.minimizedTaskIds.value)
            assertEquals("t1", FileOpHostCoordinator.preferredTaskId.value)
            assertFalse(FileOpHostCoordinator.showOperationsPopover.value)

            FileOpHostCoordinator.requestShowRunning(listOf(copy))
            assertTrue(FileOpHostCoordinator.showOperationsPopover.value)

            FileOpHostCoordinator.toggleOperationsPopover()
            assertFalse(FileOpHostCoordinator.showOperationsPopover.value)

            FileOpHostCoordinator.requestShowRunning(listOf(compress, extract))
            assertTrue(FileOpHostCoordinator.showOperationsPopover.value)

            FileOpHostCoordinator.expandTask("t2")
            assertFalse(FileOpHostCoordinator.showOperationsPopover.value)
            assertEquals("t2", FileOpHostCoordinator.preferredTaskId.value)

            FileOpHostCoordinator.openOperationsPopover()
            assertTrue(FileOpHostCoordinator.showOperationsPopover.value)
            FileOpHostCoordinator.pruneInactive(emptySet())
            assertFalse(FileOpHostCoordinator.showOperationsPopover.value)
        } finally {
            FileOpHostCoordinator.unregisterPopoverAnchor(highAnchor)
            FileOpHostCoordinator.unregisterPopoverAnchor(lowAnchor)
            FileOpHostCoordinator.pruneInactive(emptySet())
        }
    }
}
