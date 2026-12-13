package dev.neroices.zibzip.audio

import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AudioPlayerControllerLifecycleTest {

    private fun track(durationMs: Int = 2_000): Pair<AudioPlayerController, AudioTrack> {
        val file = File.createTempFile("track", ".mp3").apply { writeBytes(ByteArray(16)) }
        ShadowMediaPlayer.addMediaInfo(
            DataSource.toDataSource(file.absolutePath),
            ShadowMediaPlayer.MediaInfo(durationMs, 0),
        )
        val controller = AudioPlayerController(RuntimeEnvironment.getApplication())
        val track = AudioTrack(path = file.absolutePath, name = file.name, subtitle = "16 B", size = 16)
        return controller to track
    }

    @Test
    fun `shows the pending track before MediaPlayer is prepared`() {
        val (controller, track) = track()

        controller.playQueue(listOf(track), 0)

        val pending = controller.state.value
        assertEquals(track.path, pending?.track?.path)
        assertFalse(pending?.isPlaying == true)
        assertEquals(0, pending?.durationMs)
    }

    @Test
    fun `starts playback only after preparation`() {
        val (controller, track) = track()
        controller.playQueue(listOf(track), 0)

        shadowOf(Looper.getMainLooper()).idle()

        val playing = controller.state.value
        assertTrue(playing?.isPlaying == true)
        assertEquals(2_000, playing?.durationMs)

        controller.pause()
        assertFalse(controller.state.value?.isPlaying == true)

        controller.resume()
        assertTrue(controller.state.value?.isPlaying == true)
    }
}
