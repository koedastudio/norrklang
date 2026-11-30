package studio.koeda.norrklang.media

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlin.test.Test
import kotlin.test.assertEquals

class StationLiveResumeTest {

    private class ResumePlayer : FakePlayer() {
        var ready = false
        var seekable = false
        var live = true
        var suppression = Player.PLAYBACK_SUPPRESSION_REASON_NONE
        /** Player calls that would go live. */
        val calls = mutableListOf<String>()
        override fun getPlayWhenReady() = ready
        override fun getPlaybackSuppressionReason() = suppression
        override fun isCurrentMediaItemSeekable() = seekable
        override fun isCurrentMediaItemLive() = live
        override fun seekToDefaultPosition() {
            calls += "seekToDefaultPosition"
        }
        override fun seekTo(positionMs: Long) {
            calls += "seekTo($positionMs)"
        }
        override fun stop() {
            calls += "stop"
        }
        override fun prepare() {
            calls += "prepare"
        }
    }

    private val player = ResumePlayer().apply {
        state = Player.STATE_READY
        positionMs = 90_000L
    }
    private var clock = 0L
    private val resume = StationLiveResume(player) { clock }

    private val station = item(MediaId.RadioStation("rs-1"))
    private val track = item(MediaId.Track("tr-1"))

    private fun item(id: MediaId) = MediaItem.Builder().setMediaId(id.encode()).build()

    private fun play(item: MediaItem) {
        player.currentItem = item
        player.ready = true
        resume.onMediaItemTransition(item, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
    }

    private fun setPlayWhenReady(value: Boolean) {
        player.ready = value
        resume.onPlayWhenReadyChanged(value, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
    }

    /** A phone call: the player keeps playWhenReady and reports a suppression reason. */
    private fun setSuppressed(value: Boolean) {
        player.suppression = if (value) {
            Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
        } else {
            Player.PLAYBACK_SUPPRESSION_REASON_NONE
        }
        resume.onPlaybackSuppressionReasonChanged(player.suppression)
    }

    @Test
    fun `play after a long pause on a station seeks live`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setPlayWhenReady(true)

        assertEquals(listOf("seekTo(0)"), player.calls)
    }

    @Test
    fun `a short pause resumes in place`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS - 1
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `a track resumes where it was paused`() {
        play(track)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS * 10
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `a station restored paused and never played reopens its stream`() {
        player.currentItem = station
        player.ready = false
        player.positionMs = 0L
        resume.onMediaItemTransition(station, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setPlayWhenReady(true)

        assertEquals(listOf("stop", "prepare"), player.calls)
    }

    @Test
    fun `a seekable station, HLS, goes to its live edge`() {
        player.seekable = true
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setPlayWhenReady(true)

        assertEquals(listOf("seekToDefaultPosition"), player.calls)
    }

    @Test
    fun `a station skipped to while paused is a fresh connection`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        val other = item(MediaId.RadioStation("rs-2"))
        player.currentItem = other
        resume.onMediaItemTransition(other, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `an idle player is left to recovery`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        player.state = Player.STATE_IDLE
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `a pause on a track then a station does not seek on play`() {
        play(track)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        player.currentItem = station
        resume.onMediaItemTransition(station, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `a station resumes live after a long phone call`() {
        play(station)
        setSuppressed(true)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setSuppressed(false)

        assertEquals(listOf("seekTo(0)"), player.calls)
    }

    @Test
    fun `a pause during a phone call counts once, from where the call began`() {
        play(station)
        setSuppressed(true)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS / 2
        setPlayWhenReady(false)
        setSuppressed(false)
        assertEquals(emptyList(), player.calls)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS / 2
        setPlayWhenReady(true)

        assertEquals(listOf("seekTo(0)"), player.calls)
    }

    @Test
    fun `a station that is not live resumes where it was paused`() {
        player.seekable = true
        player.live = false
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS * 10
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `a wait before a station connected is not counted against a later pause`() {
        player.live = false
        player.state = Player.STATE_BUFFERING
        player.currentItem = station
        player.ready = false
        player.positionMs = 0L
        resume.onMediaItemTransition(station, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setPlayWhenReady(true)
        player.live = true
        setPlayWhenReady(false)
        clock += 1
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `short pauses add up to a live resume`() {
        play(station)
        repeat(2) {
            setPlayWhenReady(false)
            clock += StationLiveResume.RESUME_LIVE_AFTER_MS / 2 - 1
            setPlayWhenReady(true)
            clock += 60_000L
        }
        assertEquals(emptyList(), player.calls)
        setPlayWhenReady(false)
        clock += 2
        setPlayWhenReady(true)

        assertEquals(listOf("seekTo(0)"), player.calls)
    }

    @Test
    fun `the paused time starts over after a live resume`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setPlayWhenReady(true)
        player.calls.clear()
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS - 1
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `the paused time starts over when the station reconnects`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS - 1
        setPlayWhenReady(true)
        resume.onMediaItemTransition(station, Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS - 1
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    private fun setState(value: Int) {
        player.state = value
        resume.onPlaybackStateChanged(value)
    }

    @Test
    fun `time paused before a failure does not count after recovery`() {
        play(station)
        setPlayWhenReady(false)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS * 10
        setState(Player.STATE_IDLE)
        setState(Player.STATE_BUFFERING)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS - 1
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `play on a failed station does not reconnect what play just prepared`() {
        play(station)
        setPlayWhenReady(false)
        setState(Player.STATE_IDLE)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS * 10
        // The play button on an idle player: prepare, then play.
        setState(Player.STATE_BUFFERING)
        setPlayWhenReady(true)

        assertEquals(emptyList(), player.calls)
    }

    @Test
    fun `a pause after recovery counts from the reconnect`() {
        play(station)
        setPlayWhenReady(false)
        setState(Player.STATE_IDLE)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS * 10
        setState(Player.STATE_BUFFERING)
        clock += StationLiveResume.RESUME_LIVE_AFTER_MS
        setPlayWhenReady(true)

        assertEquals(listOf("seekTo(0)"), player.calls)
    }
}
