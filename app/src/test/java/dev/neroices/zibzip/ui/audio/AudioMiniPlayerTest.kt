package dev.neroices.zibzip.ui.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioMiniPlayerTest {

    @Test
    fun `dockToTrackPosition maps edges and center`() {
        assertEquals(0f, dockToTrackPosition(MiniPlayerDock.Left), 0.0001f)
        assertEquals(0.5f, dockToTrackPosition(MiniPlayerDock.Expanded), 0.0001f)
        assertEquals(1f, dockToTrackPosition(MiniPlayerDock.Right), 0.0001f)
    }

    @Test
    fun `resolveDockTarget minimizes expanded player toward slid edge`() {
        assertEquals(
            MiniPlayerDock.Expanded,
            resolveDockTarget(MiniPlayerDock.Expanded, currentTrack = 0.40f, velocityRatioPerSec = 0f),
        )
        assertEquals(
            MiniPlayerDock.Left,
            resolveDockTarget(MiniPlayerDock.Expanded, currentTrack = 0.22f, velocityRatioPerSec = 0f),
        )
        assertEquals(
            MiniPlayerDock.Right,
            resolveDockTarget(MiniPlayerDock.Expanded, currentTrack = 0.78f, velocityRatioPerSec = 0f),
        )
        assertEquals(
            MiniPlayerDock.Left,
            resolveDockTarget(MiniPlayerDock.Expanded, currentTrack = 0.36f, velocityRatioPerSec = -1.2f),
        )
    }

    @Test
    fun `resolveDockTarget restores docked player when slid or flicked toward center`() {
        assertEquals(
            MiniPlayerDock.Expanded,
            resolveDockTarget(MiniPlayerDock.Left, currentTrack = 0.35f, velocityRatioPerSec = 0f),
        )
        assertEquals(
            MiniPlayerDock.Expanded,
            resolveDockTarget(MiniPlayerDock.Left, currentTrack = 0.16f, velocityRatioPerSec = 2.8f),
        )
        assertEquals(
            MiniPlayerDock.Expanded,
            resolveDockTarget(MiniPlayerDock.Right, currentTrack = 0.65f, velocityRatioPerSec = 0f),
        )
        assertEquals(
            MiniPlayerDock.Expanded,
            resolveDockTarget(MiniPlayerDock.Right, currentTrack = 0.84f, velocityRatioPerSec = -2.8f),
        )
    }

    @Test
    fun `resolveDockTarget switches edges only when dragged past center`() {
        assertEquals(
            MiniPlayerDock.Right,
            resolveDockTarget(MiniPlayerDock.Left, currentTrack = 0.76f, velocityRatioPerSec = 0f),
        )
        assertEquals(
            MiniPlayerDock.Left,
            resolveDockTarget(MiniPlayerDock.Right, currentTrack = 0.24f, velocityRatioPerSec = 0f),
        )
    }
}
