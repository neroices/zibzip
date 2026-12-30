package dev.neroices.zibzip.ui.files

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import dev.neroices.zibzip.R
import dev.neroices.zibzip.data.AppSettings
import dev.neroices.zibzip.data.isShortcutPinned
import dev.neroices.zibzip.data.withToggledPinnedShortcut
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.StorageVolumeInfo
import dev.neroices.zibzip.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageShortcutsTest {

    @Test
    fun `toggling pinned shortcut adds, normalizes trailing slash, and removes cleanly`() {
        val initial = AppSettings()
        val pinned = initial.withToggledPinnedShortcut("/storage/emulated/0/Projects/")
        assertEquals(listOf("/storage/emulated/0/Projects"), pinned.pinnedShortcuts)
        assertTrue(pinned.isShortcutPinned("/storage/emulated/0/Projects"))
        assertTrue(pinned.isShortcutPinned("/storage/emulated/0/Projects/"))

        val unpinned = pinned.withToggledPinnedShortcut("/storage/emulated/0/Projects")
        assertEquals(emptyList<String>(), unpinned.pinnedShortcuts)
        assertFalse(unpinned.isShortcutPinned("/storage/emulated/0/Projects"))
    }

    @Test
    fun `resolveActiveVolumePath matches deepest mounted volume prefix`() {
        val volumes = listOf(
            StorageVolumeInfo("Internal storage", "/storage/emulated/0", isRemovable = false, totalBytes = 100L, freeBytes = 50L),
            StorageVolumeInfo("SD card", "/storage/1234-5678", isRemovable = true, totalBytes = 200L, freeBytes = 100L),
        )
        assertNull(resolveActiveVolumePath(null, volumes))
        assertEquals("/storage/emulated/0", resolveActiveVolumePath("/storage/emulated/0/Download", volumes))
        assertEquals("/storage/1234-5678", resolveActiveVolumePath("/storage/1234-5678", volumes))
        assertNull(resolveActiveVolumePath("/data/local/tmp", volumes))
    }

    @Test
    fun `buildQuickShortcuts puts pinned folders first, deduplicates system folders, and filters missing dirs`() {
        val existing = setOf(
            "/storage/emulated/0/WhatsApp",
            "/storage/emulated/0/Download",
            "/storage/emulated/0/Documents",
        )
        val shortcuts = buildQuickShortcuts(
            primaryRootPath = "/storage/emulated/0",
            pinnedPaths = listOf("/storage/emulated/0/WhatsApp", "/storage/emulated/0/Download", "/storage/emulated/0/Missing"),
            existingOnly = true,
            isDir = { it in existing },
        )
        assertEquals(
            listOf("WhatsApp", "Download", "Documents"),
            shortcuts.map { it.title },
        )
        assertEquals(listOf(true, true, false), shortcuts.map { it.pinned })
    }

    @Test
    fun `buildQuickShortcuts uses minimal default template and Folder icon for pinned items`() {
        val existing = setOf(
            "/storage/emulated/0/Android/media/com.whatsapp",
            "/storage/emulated/0/Download",
            "/storage/emulated/0/DCIM",
            "/storage/emulated/0/Documents",
            "/storage/emulated/0/Pictures",
            "/storage/emulated/0/Music",
            "/storage/emulated/0/Movies",
        )
        val shortcuts = buildQuickShortcuts(
            primaryRootPath = "/storage/emulated/0",
            pinnedPaths = listOf("/storage/emulated/0/Android/media/com.whatsapp"),
            existingOnly = true,
            isDir = { it in existing },
        )
        assertEquals(
            listOf("com.whatsapp", "Download", "Camera", "Documents"),
            shortcuts.map { it.title },
        )
        assertEquals(
            Icons.Rounded.Folder,
            shortcuts.first().icon,
        )
    }

    @Test
    fun `storage volume roots are not pinnable and are excluded from quick shortcuts`() {
        val volumes = listOf(
            StorageVolumeInfo("Internal storage", "/storage/emulated/0", isRemovable = false, totalBytes = 100L, freeBytes = 50L),
            StorageVolumeInfo("SD card", "/storage/1234-5678", isRemovable = true, totalBytes = 200L, freeBytes = 100L),
        )
        assertFalse(isPinnableShortcutPath(null, volumes, "/storage/emulated/0"))
        assertFalse(isPinnableShortcutPath("/", volumes, "/storage/emulated/0"))
        assertFalse(isPinnableShortcutPath("/storage/emulated/0", volumes, "/storage/emulated/0"))
        assertFalse(isPinnableShortcutPath("/storage/emulated/0/", volumes, "/storage/emulated/0"))
        assertFalse(isPinnableShortcutPath("/storage/1234-5678", volumes, "/storage/emulated/0"))
        assertTrue(isPinnableShortcutPath("/storage/emulated/0/Projects", volumes, "/storage/emulated/0"))
        assertTrue(isPinnableShortcutPath("/storage/1234-5678/Backups", volumes, "/storage/emulated/0"))

        val shortcuts = buildQuickShortcuts(
            primaryRootPath = "/storage/emulated/0",
            pinnedPaths = listOf(
                "/storage/emulated/0",
                "/storage/1234-5678",
                "/storage/emulated/0/Projects",
            ),
            volumeRootPaths = volumes.map { it.path },
            existingOnly = false,
        )
        assertEquals(listOf("Projects", "Download", "Camera", "Documents"), shortcuts.map { it.title })
    }

    @Test
    fun `formatFolderStatusSummary distinguishes folders and direct files`() {
        val dir = FileItem("/storage/emulated/0/Docs", "Docs", isDirectory = true, size = 0L, lastModified = 0L, isHidden = false)
        val fileA = FileItem("/storage/emulated/0/a.zip", "a.zip", isDirectory = false, size = 1024L, lastModified = 0L, isHidden = false)
        val fileB = FileItem("/storage/emulated/0/b.pdf", "b.pdf", isDirectory = false, size = 1024L, lastModified = 0L, isHidden = false)

        assertEquals(UiText.res(R.string.files_empty_folder_summary), formatFolderStatusSummary(emptyList()))
        assertEquals(UiText.plural(R.plurals.folder_count, 1, 1), formatFolderStatusSummary(listOf(dir)))
        assertEquals(
            UiText.res(
                R.string.files_summary_files_only,
                UiText.plural(R.plurals.file_count, 2, 2),
                "2.0 KB",
            ),
            formatFolderStatusSummary(listOf(fileA, fileB)),
        )
        assertEquals(
            UiText.res(
                R.string.files_summary_folders_and_files,
                UiText.plural(R.plurals.folder_count, 1, 1),
                UiText.plural(R.plurals.file_count, 1, 1),
                "1.0 KB",
            ),
            formatFolderStatusSummary(listOf(dir, fileA)),
        )
    }
}
