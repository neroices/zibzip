package dev.neroices.zibzip.ui.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileDetailsTest {

    @Test
    fun `hexDump renders offsets bytes and ascii`() {
        val dump = hexDump(byteArrayOf(0x41, 0x00, 0x7F, 0x42))
        assertTrue(dump.startsWith("00000000  41 00 7F 42"))
        assertTrue(dump.endsWith("A..B"))
    }

    @Test
    fun `hexDump continues offsets on the next line`() {
        val dump = hexDump(ByteArray(9) { it.toByte() }, bytesPerLine = 8)
        val lines = dump.lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("00000000"))
        assertTrue(lines[1].startsWith("00000008"))
    }

    @Test
    fun `hexDump is empty for an empty file`() {
        assertEquals("", hexDump(ByteArray(0)))
    }
}
