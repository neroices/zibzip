package dev.neroices.zibzip.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioPlayerControllerTest {

    @Test
    fun `uses the exception message when present`() {
        assertEquals("boom", playbackFailureReason(IllegalStateException("boom")))
    }

    @Test
    fun `falls back to the exception class when the message is blank`() {
        assertEquals("IllegalStateException", playbackFailureReason(IllegalStateException()))
        assertEquals("IllegalStateException", playbackFailureReason(IllegalStateException("  ")))
    }
}
