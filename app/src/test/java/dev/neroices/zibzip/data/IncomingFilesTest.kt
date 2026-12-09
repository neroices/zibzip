package dev.neroices.zibzip.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingFilesTest {

    @Test
    fun `sanitizeName strips path segments and reserved characters`() {
        assertEquals("holiday.jpg", IncomingFiles.sanitizeName("/storage/emulated/0/holiday.jpg"))
        assertEquals("a_b_c.png", IncomingFiles.sanitizeName("a:b*c.png"))
        assertNull(IncomingFiles.sanitizeName("."))
        assertNull(IncomingFiles.sanitizeName("   "))
        assertNull(IncomingFiles.sanitizeName(null))
    }

    @Test
    fun `resolveName keeps a usable extension`() {
        assertEquals(
            "letter.pdf",
            IncomingFiles.resolveName("letter.pdf", "application/octet-stream", ByteArray(0)),
        )
    }

    @Test
    fun `resolveName fills a missing extension from magic bytes`() {
        val zipHead = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        assertEquals("download.zip", IncomingFiles.resolveName("download", null, zipHead))
        assertEquals("download.zip", IncomingFiles.resolveName("download.bin", null, zipHead))
    }

    @Test
    fun `resolveName falls back to the mime type`() {
        assertEquals(
            "image.jpg",
            IncomingFiles.resolveName("image", "image/jpeg", ByteArray(0)),
        )
        assertEquals(
            "file.pdf",
            IncomingFiles.resolveName(null, "application/pdf", ByteArray(0)),
        )
    }

    @Test
    fun `sniffExtension recognises archive signatures`() {
        assertEquals("zip", IncomingFiles.sniffExtension(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertEquals("7z", IncomingFiles.sniffExtension(byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)))
        assertEquals("rar", IncomingFiles.sniffExtension(byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07)))
        assertEquals("gz", IncomingFiles.sniffExtension(byteArrayOf(0x1F, 0x8B.toByte())))
        assertEquals("pdf", IncomingFiles.sniffExtension("%PDF-1.7".toByteArray()))
    }

    @Test
    fun `sniffExtension reads the tar marker at offset 257`() {
        val head = ByteArray(300).also { "ustar".toByteArray().copyInto(it, 257) }
        assertEquals("tar", IncomingFiles.sniffExtension(head))
    }

    @Test
    fun `sniffExtension ignores unknown data`() {
        assertNull(IncomingFiles.sniffExtension("plain text".toByteArray()))
        assertNull(IncomingFiles.sniffExtension(ByteArray(0)))
    }
}
