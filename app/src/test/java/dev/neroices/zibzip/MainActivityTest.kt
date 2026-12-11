package dev.neroices.zibzip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainActivityTest {

    @Test
    fun `single pick also sets the data uri`() {
        val result = buildPickResult(listOf("a"))
        assertEquals("a", result.data)
        assertEquals(listOf("a"), result.uris)
    }

    @Test
    fun `multi pick only uses clip data`() {
        val result = buildPickResult(listOf("a", "b"))
        assertNull(result.data)
        assertEquals(listOf("a", "b"), result.uris)
    }

    @Test
    fun `empty pick has no data uri`() {
        assertNull(buildPickResult(emptyList<String>()).data)
    }
}
