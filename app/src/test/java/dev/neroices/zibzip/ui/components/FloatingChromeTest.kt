package dev.neroices.zibzip.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingChromeTest {

    @Test
    fun `resolveBottomBarMode selects FilesSelection only when Files tab has selection`() {
        assertEquals(
            FloatingBottomBarMode.FilesSelection,
            resolveBottomBarMode(tab = Tab.Files, filesHasSelection = true, libraryHasSelection = false),
        )
        assertEquals(
            FloatingBottomBarMode.MainNav,
            resolveBottomBarMode(tab = Tab.Files, filesHasSelection = false, libraryHasSelection = true),
        )
    }

    @Test
    fun `resolveBottomBarMode selects LibrarySelection on Categories and Recents tabs`() {
        assertEquals(
            FloatingBottomBarMode.LibrarySelection,
            resolveBottomBarMode(tab = Tab.Categories, filesHasSelection = false, libraryHasSelection = true),
        )
        assertEquals(
            FloatingBottomBarMode.LibrarySelection,
            resolveBottomBarMode(tab = Tab.Recents, filesHasSelection = false, libraryHasSelection = true),
        )
    }

    @Test
    fun `resolveBottomBarMode keeps MainNav on Settings even with background selections`() {
        assertEquals(
            FloatingBottomBarMode.MainNav,
            resolveBottomBarMode(tab = Tab.Settings, filesHasSelection = true, libraryHasSelection = true),
        )
    }

    @Test
    fun `selectionMenuEntries orders actions consistently for archive, single file, and multi-select`() {
        assertEquals(
            listOf("Extract", "Rename", "Share", "Details"),
            selectionMenuEntries(single = true, singleIsArchive = true).map { it.label },
        )
        assertEquals(
            listOf("Rename", "Share", "Details"),
            selectionMenuEntries(single = true, singleIsArchive = false).map { it.label },
        )
        assertEquals(
            listOf("Share", "Details"),
            selectionMenuEntries(single = false, singleIsArchive = false).map { it.label },
        )
    }

    @Test
    fun `selectionMenuEntries includes pin and unpin actions only for single directories`() {
        assertEquals(
            listOf("Rename", "Pin shortcut", "Share", "Details"),
            selectionMenuEntries(
                single = true,
                singleIsArchive = false,
                singleIsDirectory = true,
                singlePinned = false,
                onTogglePin = {},
            ).map { it.label },
        )
        assertEquals(
            listOf("Rename", "Unpin shortcut", "Share", "Details"),
            selectionMenuEntries(
                single = true,
                singleIsArchive = false,
                singleIsDirectory = true,
                singlePinned = true,
                onTogglePin = {},
            ).map { it.label },
        )
    }
}
