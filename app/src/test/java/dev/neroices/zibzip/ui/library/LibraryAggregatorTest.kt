package dev.neroices.zibzip.ui.library

import dev.neroices.zibzip.domain.FileCategory
import dev.neroices.zibzip.domain.FileItem
import dev.neroices.zibzip.domain.FileTypes
import dev.neroices.zibzip.domain.SortField
import dev.neroices.zibzip.domain.SortOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryAggregatorTest {

    private fun file(path: String, size: Long = 100L, modified: Long = 1000L): FileItem {
        val name = path.substringAfterLast('/')
        return FileItem(
            path = path,
            name = name,
            isDirectory = false,
            size = size,
            lastModified = modified,
            isHidden = name.startsWith("."),
        )
    }

    @Test
    fun mergeLibraryItems_deduplicatesByPathAndComputesSummaries() {
        val stalePdf = file("/Download/report.pdf", size = 500L, modified = 100L)
        val freshPdf = file("/Download/report.pdf", size = 1200L, modified = 500L)
        val docx = file("/Documents/notes.docx", size = 800L, modified = 300L)
        val apk = file("/Download/app.apk", size = 4096L, modified = 400L)
        val miscRecent = file("/Download/build.log", size = 64L, modified = 900L)

        val snapshot = mergeLibraryItems(
            mediaStoreCategoryItems = listOf(stalePdf, apk),
            mediaStoreRecents = listOf(miscRecent, stalePdf),
            diskCategoryItems = listOf(freshPdf, docx),
            sort = SortOption(SortField.Date, ascending = false),
        )

        assertEquals(listOf(freshPdf, docx), snapshot.categories[FileCategory.Documents])
        assertEquals(listOf(apk), snapshot.categories[FileCategory.Apps])
        assertEquals(2, snapshot.summaries[FileCategory.Documents]?.count)
        assertEquals(2000L, snapshot.summaries[FileCategory.Documents]?.totalBytes)
        assertEquals(0, snapshot.summaries[FileCategory.Videos]?.count)
        assertEquals(listOf(miscRecent, freshPdf, docx), snapshot.recents)
    }

    @Test
    fun mergeLibraryItems_respectsRecentsLimitAndOrdersNewestFirst() {
        val items = (1..10).map { i -> file("/Download/f$i.pdf", size = 10L, modified = i * 100L) }

        val snapshot = mergeLibraryItems(
            mediaStoreCategoryItems = emptyList(),
            mediaStoreRecents = emptyList(),
            diskCategoryItems = items,
            sort = SortOption(SortField.Name, ascending = true),
            recentsLimit = 3,
        )

        assertEquals(listOf("f10.pdf", "f9.pdf", "f8.pdf"), snapshot.recents.map { it.name })
    }

    @Test
    fun isVisibleLibraryPath_excludesTrashAndHiddenWhenDisabled() {
        assertFalse(isVisibleLibraryPath("/storage/emulated/0/.zibzip_trash/old.zip", showHidden = true))
        assertFalse(isVisibleLibraryPath("/storage/emulated/0/.secret/photo.jpg", showHidden = false))
        assertTrue(isVisibleLibraryPath("/storage/emulated/0/.secret/photo.jpg", showHidden = true))
        assertTrue(isVisibleLibraryPath("/storage/emulated/0/Download/slides.pptx", showHidden = false))
    }

    @Test
    fun filterLibraryItems_filtersCaseInsensitively() {
        val a = file("/a/Quarterly_Report.xlsx")
        val b = file("/a/photo.jpg")
        assertEquals(listOf(a), filterLibraryItems(listOf(a, b), "report"))
        assertEquals(listOf(a, b), filterLibraryItems(listOf(a, b), "  "))
    }

    @Test
    fun libraryCategoryExtensions_coversAllCategoryKindsAndSkipsCode() {
        val exts = FileTypes.libraryCategoryExtensions().toSet()
        assertTrue(exts.containsAll(listOf("zip", "7z", "tar.gz", "apk", "jpg", "mp4", "mp3", "pdf")))
        assertFalse(exts.contains("kt"))
    }

    @Test
    fun shouldStartInitialLibraryScan_requiresAccessAndNotAlreadyScannedOrRunning() {
        assertFalse(shouldStartInitialLibraryScan(hasAccess = false, scanned = false, scanning = false))
        assertTrue(shouldStartInitialLibraryScan(hasAccess = true, scanned = false, scanning = false))
        assertFalse(shouldStartInitialLibraryScan(hasAccess = true, scanned = false, scanning = true))
        assertFalse(shouldStartInitialLibraryScan(hasAccess = true, scanned = true, scanning = false))
    }
}
