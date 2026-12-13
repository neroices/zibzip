package dev.neroices.zibzip.data.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ShizukuFileBridgeTest {

    private fun encode(value: String): String =
        Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    @Test
    fun `parses a directory entry`() {
        val item = parseListEntry(
            "1\t0\t1700000000000\t1\t${encode(".photos")}\t${encode("/storage/emulated/0/.photos")}",
        )

        assertEquals("/storage/emulated/0/.photos", item?.path)
        assertEquals(".photos", item?.name)
        assertTrue(item?.isDirectory == true)
        assertTrue(item?.isHidden == true)
        assertEquals(1700000000000L, item?.lastModified)
    }

    @Test
    fun `parses a file entry`() {
        val item = parseListEntry(
            "0\t2048\t1700000001000\t0\t${encode("photo 1.jpg")}\t${encode("/storage/emulated/0/DCIM/photo 1.jpg")}",
        )

        assertEquals("photo 1.jpg", item?.name)
        assertEquals(2048L, item?.size)
        assertEquals(false, item?.isDirectory)
        assertEquals(false, item?.isHidden)
    }

    @Test
    fun `rejects malformed lines`() {
        assertNull(parseListEntry("0\t1\t2"))
        assertNull(parseListEntry("0\t1\t2\t0\tnot-base64\t${encode("/tmp/a")}"))
    }
}
