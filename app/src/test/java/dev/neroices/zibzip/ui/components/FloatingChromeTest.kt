package dev.neroices.zibzip.ui.components

import dev.neroices.zibzip.R
import dev.neroices.zibzip.ui.UiText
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
            listOf(
                UiText.res(R.string.action_extract),
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = true, singleIsArchive = true).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = true, singleIsArchive = false).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = false, singleIsArchive = false).map { it.label },
        )
    }

    @Test
    fun `selectionMenuEntries includes pin and unpin actions only for single directories`() {
        assertEquals(
            listOf(
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_pin_shortcut),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(
                single = true,
                singleIsArchive = false,
                singleIsDirectory = true,
                singlePinned = false,
                onTogglePin = {},
            ).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_unpin_shortcut),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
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
            listOf(
                UiText.res(R.string.action_open_location),
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(
                single = true,
                singleIsArchive = false,
                onOpenLocation = {},
            ).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_extract),
                UiText.res(R.string.action_open_location),
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(
                single = true,
                singleIsArchive = true,
                onOpenLocation = {},
            ).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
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
            listOf(
                UiText.res(R.string.action_select_all),
                UiText.res(R.string.action_pin_shortcut),
                UiText.res(R.string.action_refresh),
                UiText.res(R.string.action_details),
            ),
            folderActionMenuEntries(
                pinned = false,
                onSelectAll = {},
                onTogglePin = {},
                onRefresh = {},
                onDetails = {},
            ).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_select_all),
                UiText.res(R.string.action_unpin_shortcut),
                UiText.res(R.string.action_details),
            ),
            folderActionMenuEntries(
                pinned = true,
                onSelectAll = {},
                onTogglePin = {},
                onDetails = {},
            ).map { it.label },
        )
    }
}
