package dev.neroices.zibzip.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThumbnailLoaderTest {

    @Test
    fun `formatApkVersionLabel normalizes version names and falls back to version code`() {
        assertEquals("v1.5.0", formatApkVersionLabel("1.5.0", 10L))
        assertEquals("v2.3.1", formatApkVersionLabel("v2.3.1", 20L))
        assertEquals("v3.0", formatApkVersionLabel(" V3.0 ", 30L))
        assertEquals("v42", formatApkVersionLabel(null, 42L))
        assertEquals("v42", formatApkVersionLabel("   ", 42L))
        assertNull(formatApkVersionLabel(null, 0L))
        assertNull(formatApkVersionLabel("", -1L))
    }
}
