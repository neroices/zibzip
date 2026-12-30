package dev.neroices.zibzip.ui.components

import dev.neroices.zibzip.R
import dev.neroices.zibzip.domain.FileKind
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
    fun `resolveSelectionPrimaryAction picks contextual center action by file kind`() {
        assertEquals(
            SelectionPrimaryAction.Extract,
            resolveSelectionPrimaryAction(single = true, singleKind = FileKind.Archive),
        )
        listOf(FileKind.Image, FileKind.Video, FileKind.Audio, FileKind.Apk).forEach { kind ->
            assertEquals(
                SelectionPrimaryAction.Share,
                resolveSelectionPrimaryAction(single = true, singleKind = kind),
            )
        }
        listOf(FileKind.Folder, FileKind.Document, FileKind.Code, FileKind.Other).forEach { kind ->
            assertEquals(
                SelectionPrimaryAction.Compress,
                resolveSelectionPrimaryAction(single = true, singleKind = kind),
            )
        }
        assertEquals(
            SelectionPrimaryAction.Compress,
            resolveSelectionPrimaryAction(single = false, singleKind = FileKind.Archive),
        )
    }

    @Test
    fun `selectionMenuEntries orders actions consistently for archive, media, code, and multi-select`() {
        assertEquals(
            listOf(
                UiText.res(R.string.action_compress),
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = true, singleKind = FileKind.Archive).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_compress),
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = true, singleKind = FileKind.Image).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = true, singleKind = FileKind.Code).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(single = false, singleKind = null).map { it.label },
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
                singleKind = FileKind.Folder,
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
                singleKind = FileKind.Folder,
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
                singleKind = FileKind.Document,
                onOpenLocation = {},
            ).map { it.label },
        )
        assertEquals(
            listOf(
                UiText.res(R.string.action_compress),
                UiText.res(R.string.action_open_location),
                UiText.res(R.string.action_rename),
                UiText.res(R.string.action_share),
                UiText.res(R.string.action_details),
            ),
            selectionMenuEntries(
                single = true,
                singleKind = FileKind.Archive,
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
                singleKind = null,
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
