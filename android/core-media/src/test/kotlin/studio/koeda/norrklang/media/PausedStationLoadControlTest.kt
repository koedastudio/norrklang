package studio.koeda.norrklang.media

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.upstream.Allocator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PausedStationLoadControlTest {

    /** Answers [answer] and counts how often it was asked. */
    private class Delegate : LoadControl {
        var answer = true
        var asked = 0
        override fun getAllocator(playerId: PlayerId): Allocator = error("unused")
        override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
            asked++
            return answer
        }
    }

    /** Single-item timelines in a row, as a station queue is. */
    private class Queue(private val items: List<Timeline>) : Timeline() {
        override fun getWindowCount() = items.size
        override fun getWindow(windowIndex: Int, window: Window, defaultPositionProjectionUs: Long): Window =
            items[windowIndex].getWindow(0, window, defaultPositionProjectionUs)
        override fun getPeriodCount() = items.size
        override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period =
            items[periodIndex].getPeriod(0, period, setIds).also { it.windowIndex = periodIndex }
        override fun getIndexOfPeriod(uid: Any): Int =
            (uid as? Int)?.takeIf { it in items.indices } ?: C.INDEX_UNSET
        override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex
    }

    private val delegate = Delegate()
    private val loadControl = PausedStationLoadControl(delegate)

    /** An ICY stream: unseekable. */
    private val station = timeline(MediaId.RadioStation("rs-1"))
    /** A live HLS station, or a station that is a plain file: seekable. */
    private val hlsStation = timeline(MediaId.RadioStation("rs-2"), seekable = true)
    private val track = timeline(MediaId.Track("tr-1"), seekable = true)

    private fun timeline(id: MediaId, seekable: Boolean = false): Timeline = SinglePeriodTimeline(
        /* durationUs = */ C.TIME_UNSET,
        seekable,
        /* isDynamic = */ true,
        /* useLiveConfiguration = */ false,
        /* manifest = */ null,
        MediaItem.Builder().setMediaId(id.encode()).build(),
    )

    private fun parameters(
        timeline: Timeline,
        playWhenReady: Boolean,
        periodUid: Any = timeline.getUidOfPeriod(0),
        bufferedDurationUs: Long = 10_000_000L,
    ) = LoadControl.Parameters(
        PlayerId.UNSET,
        timeline,
        MediaPeriodId(periodUid),
        /* playbackPositionUs = */ 0L,
        bufferedDurationUs,
        /* playbackSpeed = */ 1f,
        playWhenReady,
        /* rebuffering = */ false,
        /* targetLiveOffsetUs = */ C.TIME_UNSET,
        /* lastRebufferRealtimeMs = */ C.TIME_UNSET,
    )

    private fun shouldContinueLoading(
        timeline: Timeline,
        playWhenReady: Boolean,
        periodUid: Any = timeline.getUidOfPeriod(0),
    ): Boolean = loadControl.shouldContinueLoading(parameters(timeline, playWhenReady, periodUid))

    @Test
    fun `a paused station stops loading`() {
        assertFalse(shouldContinueLoading(station, playWhenReady = false))
        assertEquals(0, delegate.asked)
    }

    @Test
    fun `a paused station with nothing buffered keeps loading as the delegate says`() {
        val empty = parameters(station, playWhenReady = false, bufferedDurationUs = 0L)
        assertTrue(loadControl.shouldContinueLoading(empty))
        assertEquals(1, delegate.asked)
    }

    @Test
    fun `a playing station loads as the delegate says`() {
        assertTrue(shouldContinueLoading(station, playWhenReady = true))
        delegate.answer = false
        assertFalse(shouldContinueLoading(station, playWhenReady = true))
        assertEquals(2, delegate.asked)
    }

    @Test
    fun `a paused HLS station keeps loading as the delegate says`() {
        assertTrue(shouldContinueLoading(hlsStation, playWhenReady = false))
        delegate.answer = false
        assertFalse(shouldContinueLoading(hlsStation, playWhenReady = false))
        assertEquals(2, delegate.asked)
    }

    @Test
    fun `a paused track keeps loading as the delegate says`() {
        assertTrue(shouldContinueLoading(track, playWhenReady = false))
        delegate.answer = false
        assertFalse(shouldContinueLoading(track, playWhenReady = false))
        assertEquals(2, delegate.asked)
    }

    @Test
    fun `a station stops loading during a phone call and resumes after it`() {
        loadControl.onPlaybackSuppressionReasonChanged(
            Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
        )
        assertFalse(shouldContinueLoading(station, playWhenReady = true))
        assertEquals(0, delegate.asked)

        loadControl.onPlaybackSuppressionReasonChanged(Player.PLAYBACK_SUPPRESSION_REASON_NONE)
        assertTrue(shouldContinueLoading(station, playWhenReady = true))
        assertEquals(1, delegate.asked)
    }

    @Test
    fun `a track keeps loading during a phone call`() {
        loadControl.onPlaybackSuppressionReasonChanged(
            Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
        )
        assertTrue(shouldContinueLoading(track, playWhenReady = true))
        assertEquals(1, delegate.asked)
    }

    @Test
    fun `a station queue is judged by the station being loaded`() {
        val queue = Queue(listOf(hlsStation, station))
        assertTrue(shouldContinueLoading(queue, playWhenReady = false, periodUid = 0))
        assertEquals(1, delegate.asked)
        assertFalse(shouldContinueLoading(queue, playWhenReady = false, periodUid = 1))
        assertEquals(1, delegate.asked)
    }

    @Test
    fun `a period the timeline does not know is left to the delegate`() {
        assertTrue(shouldContinueLoading(station, playWhenReady = false, periodUid = Any()))
        assertEquals(1, delegate.asked)
    }

    @Test
    fun `an empty timeline is left to the delegate`() {
        assertTrue(shouldContinueLoading(Timeline.EMPTY, playWhenReady = false, periodUid = Any()))
        assertEquals(1, delegate.asked)
    }

    /**
     * Every call ExoPlayer makes in a player's life reaches the real delegate.
     * LoadControl's own defaults throw, so a call not forwarded fails here.
     */
    @Test
    fun `the player's calls reach a real DefaultLoadControl`() {
        val loadControl = PausedStationLoadControl(DefaultLoadControl.Builder().build())
        val playerId = PlayerId.UNSET
        val playing = parameters(station, playWhenReady = true)

        assertNotNull(loadControl.getAllocator(playerId))
        assertEquals(0L, loadControl.getBackBufferDurationUs(playerId))
        assertFalse(loadControl.retainBackBufferFromKeyframe(playerId))
        loadControl.onPrepared(playerId)
        loadControl.onTracksSelected(playing, TrackGroupArray.EMPTY, arrayOfNulls(0))
        // 10 s buffered: below the 50 s minimum, above the 1 s to start.
        assertTrue(loadControl.shouldContinueLoading(playing))
        assertTrue(loadControl.shouldStartPlayback(playing))
        loadControl.shouldContinuePreloading(playerId, station, playing.mediaPeriodId, 0L)
        loadControl.onStopped(playerId)
        loadControl.onReleased(playerId)
    }
}
