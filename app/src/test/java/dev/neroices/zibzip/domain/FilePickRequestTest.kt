package dev.neroices.zibzip.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilePickRequestTest {

    private fun file(name: String) = FileItem(
        path = "/storage/emulated/0/$name",
        name = name,
        isDirectory = false,
        size = 1L,
        lastModified = 0L,
        isHidden = false,
    )

    @Test
    fun `unconstrained request accepts every file`() {
        val request = FilePickRequest(listOf("*/*"), allowMultiple = false)
        assertTrue(request.accepts(file("archive.zip")))
        assertTrue(request.accepts(file("photo.jpg")))
        assertTrue(request.accepts(file("binary.so")))
        assertFalse(request.isConstrained)
    }

    @Test
    fun `image request only accepts image files`() {
        val request = FilePickRequest(listOf("image/*"), allowMultiple = false)
        assertTrue(request.accepts(file("photo.JPG")))
        assertTrue(request.accepts(file("scan.png")))
        assertFalse(request.accepts(file("document.pdf")))
        assertFalse(request.accepts(file("archive.zip")))
    }

    @Test
    fun `exact mime request matches by extension`() {
        val request = FilePickRequest(listOf("application/pdf"), allowMultiple = true)
        assertTrue(request.accepts(file("manual.pdf")))
        assertFalse(request.accepts(file("photo.jpg")))
    }

    @Test
    fun `archive aliases resolve to the same type`() {
        val request = FilePickRequest(listOf("application/x-zip-compressed"), allowMultiple = false)
        assertTrue(request.accepts(file("backup.zip")))
        assertFalse(request.accepts(file("backup.7z")))
    }

    @Test
    fun `text request accepts documents and code`() {
        val request = FilePickRequest(listOf("text/*"), allowMultiple = false)
        assertTrue(request.accepts(file("notes.md")))
        assertTrue(request.accepts(file("script.kt")))
        assertFalse(request.accepts(file("photo.png")))
    }

    @Test
    fun `octet stream accepts unknown binaries`() {
        val request = FilePickRequest(listOf("application/octet-stream"), allowMultiple = false)
        assertTrue(request.accepts(file("firmware.bin")))
        assertTrue(request.accepts(file("libexample.so")))
    }

    @Test
    fun `type wildcard matches the extension family`() {
        val request = FilePickRequest(listOf("application/*"), allowMultiple = true)
        assertTrue(request.accepts(file("manual.pdf")))
        assertTrue(request.accepts(file("backup.zip")))
        assertFalse(request.accepts(file("photo.png")))
    }

    @Test
    fun `folders stay accepted for navigation`() {
        val request = FilePickRequest(listOf("image/*"), allowMultiple = false)
        val folder = FileItem(
            path = "/storage/emulated/0/Pictures",
            name = "Pictures",
            isDirectory = true,
            size = 0L,
            lastModified = 0L,
            isHidden = false,
        )
        assertTrue(request.accepts(folder))
        assertFalse(request.canSelect(folder))
    }
}
