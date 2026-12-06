package dev.neroices.zibzip.ui.archive

import org.junit.Assert.assertEquals
import org.junit.Test

class ArchiveDialogsTest {

    @Test
    fun `defaultExtractBasePath uses initialPath when non-blank and falls back cleanly`() {
        assertEquals(
            "/storage/emulated/0/Download",
            defaultExtractBasePath("/storage/emulated/0/Download/", "/storage/emulated/0"),
        )
        assertEquals(
            "/storage/emulated/0",
            defaultExtractBasePath(null, "/storage/emulated/0/"),
        )
        assertEquals(
            "/",
            defaultExtractBasePath("  ", "/"),
        )
    }

    @Test
    fun `buildExtractPath always appends subfolder even when parent matches archive stem`() {
        assertEquals(
            "/storage/emulated/0/backup/backup",
            buildExtractPath("/storage/emulated/0/backup", "backup", createSubfolder = true),
        )
        assertEquals(
            "/backup",
            buildExtractPath("/", "backup", createSubfolder = true),
        )
        assertEquals(
            "/storage/emulated/0/backup",
            buildExtractPath("/storage/emulated/0/backup", "backup", createSubfolder = false),
        )
    }

    @Test
    fun `stripOneExtractSubfolder removes only the trailing subfolder segment`() {
        assertEquals(
            "/storage/emulated/0/backup",
            stripOneExtractSubfolder("/storage/emulated/0/backup/backup", "backup"),
        )
        assertEquals(
            "/",
            stripOneExtractSubfolder("/backup", "backup"),
        )
        assertEquals(
            "/storage/emulated/0/Documents",
            stripOneExtractSubfolder("/storage/emulated/0/Documents", "backup"),
        )
    }
}
