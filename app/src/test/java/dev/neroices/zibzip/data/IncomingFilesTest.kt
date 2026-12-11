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
    fun `resolveName keeps bin for ELF payloads`() {
        val elfHead = byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00)
        assertEquals(
            "firmware.bin",
            IncomingFiles.resolveName("firmware.bin", "application/octet-stream", elfHead),
        )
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
        assertEquals("zip", FileMagic.sniffExtension(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertEquals("7z", FileMagic.sniffExtension(byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C)))
        assertEquals("rar", FileMagic.sniffExtension(byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07)))
        assertEquals("gz", FileMagic.sniffExtension(byteArrayOf(0x1F, 0x8B.toByte())))
        assertEquals("pdf", FileMagic.sniffExtension("%PDF-1.7".toByteArray()))
    }

    @Test
    fun `sniffExtension reads the tar marker at offset 257`() {
        val head = ByteArray(300).also { "ustar".toByteArray().copyInto(it, 257) }
        assertEquals("tar", FileMagic.sniffExtension(head))
    }

    @Test
    fun `sniffExtension ignores unknown data`() {
        assertNull(FileMagic.sniffExtension("plain text".toByteArray()))
        assertNull(FileMagic.sniffExtension(ByteArray(0)))
    }

    @Test
    fun `sniffExtension recognises ELF binaries`() {
        assertEquals(
            "elf",
            FileMagic.sniffExtension(byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00)),
        )
    }

    @Test
    fun `elfKind distinguishes shared objects from executables`() {
        val shared = ByteArray(18).also {
            byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01).copyInto(it)
            it[16] = 0x03
            it[17] = 0x00
        }
        val executable = ByteArray(18).also {
            byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01).copyInto(it)
            it[16] = 0x02
            it[17] = 0x00
        }
        assertEquals(FileMagic.ElfKind.SharedObject, FileMagic.elfKind(shared))
        assertEquals(FileMagic.ElfKind.Executable, FileMagic.elfKind(executable))
        assertNull(FileMagic.elfKind("plain text".toByteArray()))
    }
}
