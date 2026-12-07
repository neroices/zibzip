package dev.neroices.zibzip.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingChromeTest {

    @Test
    fun `resolveBottomBarMode selects FilesActions or FilesSelection on Files screen`() {
        assertEquals(
            FloatingBottomBarMode.FilesActions,
            resolveBottomBarMode(
                screen = AppScreen.Files,
                filesAtFolder = true,
                filesSearchOpen = false,
                filesHasSelection = false,
                libraryHasSelection = true,
            ),
        )
        assertEquals(
            FloatingBottomBarMode.FilesSelection,
            resolveBottomBarMode(
                screen = AppScreen.Files,
                filesAtFolder = true,
                filesSearchOpen = true,
                filesHasSelection = true,
                libraryHasSelection = false,
            ),
        )
        assertEquals(
            FloatingBottomBarMode.Hidden,
            resolveBottomBarMode(
                screen = AppScreen.Files,
                filesAtFolder = true,
                filesSearchOpen = true,
                filesHasSelection = false,
                libraryHasSelection = false,
            ),
        )
        assertEquals(
            FloatingBottomBarMode.Hidden,
            resolveBottomBarMode(
                screen = AppScreen.Files,
                filesAtFolder = false,
                filesSearchOpen = false,
                filesHasSelection = false,
                libraryHasSelection = false,
            ),
        )
    }

    @Test
    fun `resolveBottomBarMode selects LibrarySelection on Library only when selected`() {
        assertEquals(
            FloatingBottomBarMode.LibrarySelection,
            resolveBottomBarMode(
                screen = AppScreen.Library,
                filesAtFolder = true,
                filesSearchOpen = false,
                filesHasSelection = false,
                libraryHasSelection = true,
            ),
        )
        assertEquals(
            FloatingBottomBarMode.Hidden,
            resolveBottomBarMode(
                screen = AppScreen.Library,
                filesAtFolder = true,
                filesSearchOpen = false,
                filesHasSelection = true,
                libraryHasSelection = false,
            ),
        )
    }

    @Test
    fun `resolveBottomBarMode keeps Hidden on Settings and Trash even with background selections`() {
        listOf(AppScreen.Settings, AppScreen.Trash).forEach { screen ->
            assertEquals(
                FloatingBottomBarMode.Hidden,
                resolveBottomBarMode(
                    screen = screen,
                    filesAtFolder = true,
                    filesSearchOpen = false,
                    filesHasSelection = true,
                    libraryHasSelection = true,
                ),
            )
        }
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

    @Test
    fun `selectionMenuEntries includes Open location only for single item when provided`() {
        assertEquals(
            listOf("Open location", "Rename", "Share", "Details"),
            selectionMenuEntries(
                single = true,
                singleIsArchive = false,
                onOpenLocation = {},
            ).map { it.label },
        )
        assertEquals(
            listOf("Extract", "Open location", "Rename", "Share", "Details"),
            selectionMenuEntries(
                single = true,
                singleIsArchive = true,
                onOpenLocation = {},
            ).map { it.label },
        )
        assertEquals(
            listOf("Share", "Details"),
            selectionMenuEntries(
                single = false,
                singleIsArchive = false,
                onOpenLocation = {},
            ).map { it.label },
        )
    }

    @Test
    fun `folderActionMenuEntries tracks pinned label and optional actions`() {
        assertEquals(
            listOf("Select all", "Pin shortcut", "Refresh", "Details"),
            folderActionMenuEntries(
                pinned = false,
                onSelectAll = {},
                onTogglePin = {},
                onRefresh = {},
                onDetails = {},
            ).map { it.label },
        )
        assertEquals(
            listOf("Select all", "Unpin shortcut", "Details"),
            folderActionMenuEntries(
                pinned = true,
                onSelectAll = {},
                onTogglePin = {},
                onDetails = {},
            ).map { it.label },
        )
    }
}
