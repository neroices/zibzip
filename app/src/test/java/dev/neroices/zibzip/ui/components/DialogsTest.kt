package dev.neroices.zibzip.ui.components

import dev.neroices.zibzip.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DialogsTest {

    @Test
    fun `validateEntryNameError accepts normal names and ignores blank input`() {
        assertNull(validateEntryNameError(""))
        assertNull(validateEntryNameError("   "))
        assertNull(validateEntryNameError("notes.txt"))
        assertNull(validateEntryNameError(".gitignore"))
        assertNull(validateEntryNameError("backup 2026.tar.zst"))
    }

    @Test
    fun `validateEntryNameError rejects dot segments, slashes, and null bytes`() {
        assertEquals(R.string.dialog_name_invalid, validateEntryNameError("."))
        assertEquals(R.string.dialog_name_invalid, validateEntryNameError(".."))
        assertEquals(R.string.dialog_name_invalid, validateEntryNameError(" .. "))
        assertEquals(R.string.dialog_name_invalid, validateEntryNameError("dir/file"))
        assertEquals(R.string.dialog_name_invalid, validateEntryNameError("bad\u0000name"))
    }

    @Test
    fun `validateEntryNameError rejects names over 255 UTF-8 bytes`() {
        assertNull(validateEntryNameError("a".repeat(255)))
        assertEquals(R.string.dialog_name_too_long, validateEntryNameError("a".repeat(256)))
        assertEquals(R.string.dialog_name_too_long, validateEntryNameError("\u00E9".repeat(128)))
    }
}
