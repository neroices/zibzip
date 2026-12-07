package dev.neroices.zibzip.ui.settings

import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.FolderLayout
import dev.neroices.zibzip.data.ItemSize
import dev.neroices.zibzip.data.TrashStats
import dev.neroices.zibzip.data.UpdateRelease
import dev.neroices.zibzip.data.UpdateState
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import dev.neroices.zibzip.ui.components.formatDownloadProgress
import dev.neroices.zibzip.ui.components.formatReleaseMeta
import dev.neroices.zibzip.ui.components.formatVersionLabel
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsScreenTest {

    @Test
    fun `emptyTrashTitle shows size only when loaded trash has positive bytes`() {
        assertEquals("Empty trash", emptyTrashTitle(TrashUiState.Loading))
        assertEquals("Empty trash", emptyTrashTitle(TrashUiState.Error))
        assertEquals("Empty trash", emptyTrashTitle(TrashUiState.Loaded(TrashStats(count = 0, totalBytes = 0L))))
        assertEquals(
            "Empty trash (2.0 KB)",
            emptyTrashTitle(TrashUiState.Loaded(TrashStats(count = 2, totalBytes = 2048L))),
        )
    }

    @Test
    fun `emptyTrashSubtitle handles loading, error, empty, singular, and plural states`() {
        assertEquals("Checking trash...", emptyTrashSubtitle(TrashUiState.Loading))
        assertEquals("Unable to read trash status", emptyTrashSubtitle(TrashUiState.Error))
        assertEquals("Trash is empty", emptyTrashSubtitle(TrashUiState.Loaded(TrashStats(count = 0, totalBytes = 0L))))
        assertEquals(
            "1 item · 512 B in trash",
            emptyTrashSubtitle(TrashUiState.Loaded(TrashStats(count = 1, totalBytes = 512L))),
        )
        assertEquals(
            "3 items · 1.0 KB in trash",
            emptyTrashSubtitle(TrashUiState.Loaded(TrashStats(count = 3, totalBytes = 1024L))),
        )
    }

    @Test
    fun `emptyTrashConfirmMessage uses consistent casing and optional byte label`() {
        assertEquals(
            "All items in trash will be permanently deleted.\n\nThis cannot be undone.",
            emptyTrashConfirmMessage(TrashUiState.Error),
        )
        assertEquals(
            "All items (1.0 KB) in trash will be permanently deleted.\n\nThis cannot be undone.",
            emptyTrashConfirmMessage(TrashUiState.Loaded(TrashStats(count = 1, totalBytes = 1024L))),
        )
    }

    @Test
    fun `writeUtf8Text throws when output stream cannot be opened`() {
        assertThrows(IllegalStateException::class.java) {
            writeUtf8Text({ null }, "diagnostic log")
        }
    }

    @Test
    fun `writeUtf8Text writes UTF-8 payload when stream is opened`() {
        val buffer = ByteArrayOutputStream()
        writeUtf8Text({ buffer }, "ZibZip diagnostics\nline 2")
        assertEquals("ZibZip diagnostics\nline 2", buffer.toString(Charsets.UTF_8.name()))
    }

    @Test
    fun `filesSettingsSummary reflects layout, item size, and sort field`() {
        val defaults = AppSettings()
        assertEquals("List · Medium · Sort by name", filesSettingsSummary(defaults))

        val custom = defaults.copy(
            folderLayout = FolderLayout.Grid,
            itemSize = ItemSize.Large,
            sort = SortOption(field = SortField.Date),
        )
        assertEquals("Grid · Large · Sort by date", filesSettingsSummary(custom))
    }

    @Test
    fun `updateRowSubtitle summarizes every UpdateState`() {
        assertEquals("Check GitHub for new releases", updateRowSubtitle(UpdateState.Idle))
        assertEquals("Checking for updates", updateRowSubtitle(UpdateState.Checking))
        assertEquals("Up to date", updateRowSubtitle(UpdateState.UpToDate))
        val release = UpdateRelease(
            versionName = "0.2.0-alpha.2",
            tagName = "v0.2.0-alpha.2",
            title = "v0.2.0-alpha.2",
            notes = "",
            releaseUrl = "",
            apkName = "app-arm64-v8a-release.apk",
            downloadUrl = "",
            sizeBytes = 1024L,
            preRelease = true,
        )
        assertEquals("Update available: 0.2.0-alpha.2", updateRowSubtitle(UpdateState.Available(release)))
        assertEquals("Downloading 0.2.0-alpha.2", updateRowSubtitle(UpdateState.Downloading(release, 100L, 1024L)))
        assertEquals("Ready to install 0.2.0-alpha.2", updateRowSubtitle(UpdateState.ReadyToInstall(release, "/tmp/a.apk")))
        assertEquals("Update check failed", updateRowSubtitle(UpdateState.Error("HTTP 500")))
    }

    @Test
    fun `formatReleaseMeta and formatDownloadProgress join transition, badge, and sizes cleanly`() {
        val preRelease = UpdateRelease(
            versionName = "0.2.0-alpha.2",
            tagName = "v0.2.0-alpha.2",
            title = "v0.2.0-alpha.2",
            notes = "",
            releaseUrl = "",
            apkName = "app-arm64-v8a-release.apk",
            downloadUrl = "",
            sizeBytes = 2048L,
            preRelease = true,
        )
        assertEquals("v0.2.0-alpha.121", formatVersionLabel("0.2.0-alpha.121"))
        assertEquals("v0.2.0-alpha.121", formatVersionLabel("v0.2.0-alpha.121"))
        assertEquals(
            "v0.2.0-alpha.1 → v0.2.0-alpha.2 · Pre-release · 2.0 KB",
            formatReleaseMeta("0.2.0-alpha.1", preRelease),
        )
        assertEquals(
            "v0.2.0-alpha.1 → v0.2.0-alpha.2",
            formatReleaseMeta("0.2.0-alpha.1", preRelease.copy(preRelease = false, sizeBytes = 0L)),
        )
        assertEquals("512 B / 2.0 KB", formatDownloadProgress(512L, 2048L))
        assertEquals("512 B", formatDownloadProgress(512L, 0L))
    }

    @Test
    fun `updateStatusCopy produces crisp status copy without ellipsis or raw apk filenames`() {
        val release = UpdateRelease(
            versionName = "0.2.0-alpha.2",
            tagName = "v0.2.0-alpha.2",
            title = "v0.2.0-alpha.2",
            notes = "",
            releaseUrl = "",
            apkName = "app-arm64-v8a-release.apk",
            downloadUrl = "",
            sizeBytes = 1024L,
            preRelease = false,
        )
        assertEquals(
            "v0.2.0-alpha.1" to "Check GitHub Releases for newer builds",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.Idle),
        )
        assertEquals(
            "Checking for updates" to "v0.2.0-alpha.1",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.Checking),
        )
        assertEquals(
            "Up to date" to "v0.2.0-alpha.1",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.UpToDate),
        )
        assertEquals(
            "Update available" to "v0.2.0-alpha.1 → v0.2.0-alpha.2 · 1.0 KB",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.Available(release)),
        )
        assertEquals(
            "Downloading v0.2.0-alpha.2" to "512 B / 1.0 KB",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.Downloading(release, 512L, 1024L)),
        )
        assertEquals(
            "Ready to install" to "v0.2.0-alpha.1 → v0.2.0-alpha.2 · 1.0 KB",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.ReadyToInstall(release, "/tmp/a.apk")),
        )
        assertEquals(
            "Update check failed" to "HTTP 500",
            updateStatusCopy("0.2.0-alpha.1", UpdateState.Error("HTTP 500")),
        )
    }

    @Test
    fun `formatLicenseParagraphs preserves headers and notice templates while normalizing prose`() {
        val sample = listOf(
            "                    GNU GENERAL PUBLIC LICENSE",
            "                       Version 3, 29 June 2007",
            "",
            "  0. Definitions.",
            "",
            "  The GNU General Public License is a free, copyleft license for",
            "software and other kinds of works.  Our licenses guarantee freedom.",
            "",
            "    <one line to give the program's name>",
            "    Copyright (C) <year>  <name of author>",
        ).joinToString("\n")
        assertEquals(
            listOf(
                LicenseParagraph(
                    text = "GNU GENERAL PUBLIC LICENSE\nVersion 3, 29 June 2007",
                    isHeading = true,
                    isCentered = true,
                ),
                LicenseParagraph(
                    text = "0. Definitions.",
                    isHeading = true,
                    isCentered = false,
                ),
                LicenseParagraph(
                    text = "The GNU General Public License is a free, copyleft license for software and other kinds of works. Our licenses guarantee freedom.",
                    isHeading = false,
                    isCentered = false,
                ),
                LicenseParagraph(
                    text = "<one line to give the program's name>\nCopyright (C) <year> <name of author>",
                    isHeading = false,
                    isCentered = false,
                ),
            ),
            formatLicenseParagraphs(sample),
        )
    }

    @Test
    fun `isLicenseHeading matches section titles and ignores colon-terminated prose`() {
        assertTrue(isLicenseHeading("GNU GENERAL PUBLIC LICENSE\nVersion 3, 29 June 2007"))
        assertTrue(isLicenseHeading("Preamble"))
        assertTrue(isLicenseHeading("TERMS AND CONDITIONS"))
        assertTrue(isLicenseHeading("0. Definitions."))
        assertTrue(isLicenseHeading("How to Apply These Terms to Your New Programs"))
        assertFalse(isLicenseHeading("You may convey a work based on the Program, provided that you also meet all of these conditions:"))
        assertFalse(isLicenseHeading("If the program does terminal interaction, make it output a short notice like this:"))
    }
}
