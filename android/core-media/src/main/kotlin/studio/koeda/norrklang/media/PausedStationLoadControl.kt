package studio.koeda.norrklang.media

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator

/**
 * Stops a paused station from downloading.
 *
 * The player buffers three minutes ahead, which suits tracks: a paused track
 * keeps filling its buffer and plays on from there. A paused station gets the
 * same treatment and it is all waste: the stream keeps coming, the buffer
 * fills, then the socket's receive queue fills behind it, and on play after a
 * long pause [StationLiveResume] throws it all away to go live. It happens on
 * every pause and at every start with the last station restored paused.
 *
 * So while the period being loaded is a station the player cannot seek in
 * and the player is not playing, loading is refused. The progressive loader
 * checks that once per MB read, so a paused station reads at most about a MB
 * more, plus what the socket's receive queue takes before the server is held
 * back, instead of three minutes of audio plus the same queue. Pauses short
 * enough to resume in place keep working because that queued data is still
 * there to read.
 *
 * Unseekable is what makes that safe: an ICY stream has no window to fall
 * out of, and play after a long pause reconnects it anyway. A live HLS
 * station is seekable and keeps loading while paused, because its buffer has
 * to follow the live window: with nothing loaded past the window's start,
 * play fails behind it before the seek that would go live arrives. Its waste
 * is bounded by the buffer and it holds no connection open between segments.
 * A station that is a plain file is seekable too and resumes in place, as a
 * paused track does.
 *
 * Not playing covers more than the pause button: during a phone call the
 * player keeps playWhenReady and reports a suppression reason instead, which
 * the load control cannot see, so this is also a listener for it. The flag
 * crosses from the application thread to the playback thread, so it can lag
 * a call's end by a moment; the player asks again on its next pass, so no
 * nudge is needed.
 *
 * The rest of the player's calls are forwarded to the delegate, which still
 * decides when a playing station, or a track in any state, has buffered
 * enough. They are forwarded one by one: Kotlin's `by` does not forward a
 * Java interface's default methods, and [LoadControl]'s defaults throw.
 */
@UnstableApi
internal class PausedStationLoadControl(
    private val delegate: LoadControl,
) : LoadControl, Player.Listener {

    /** Set on the application thread, read on the playback thread. */
    @Volatile
    private var suppressed = false

    private val window = Timeline.Window()
    private val period = Timeline.Period()

    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
        suppressed = playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE
    }

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val playing = parameters.playWhenReady && !suppressed
        if (!playing && isUnseekableStation(parameters.timeline, parameters.mediaPeriodId)) {
            return false
        }
        return delegate.shouldContinueLoading(parameters)
    }

    private fun isUnseekableStation(timeline: Timeline, id: MediaPeriodId): Boolean {
        val periodIndex = timeline.getIndexOfPeriod(id.periodUid)
        if (periodIndex == C.INDEX_UNSET) return false
        val windowIndex = timeline.getPeriod(periodIndex, period).windowIndex
        timeline.getWindow(windowIndex, window)
        if (window.isSeekable) return false
        return MediaId.parse(window.mediaItem.mediaId) is MediaId.RadioStation
    }

    override fun onPrepared(playerId: PlayerId) = delegate.onPrepared(playerId)

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<out ExoTrackSelection?>,
    ) = delegate.onTracksSelected(parameters, trackGroups, trackSelections)

    override fun onStopped(playerId: PlayerId) = delegate.onStopped(playerId)

    override fun onReleased(playerId: PlayerId) = delegate.onReleased(playerId)

    override fun getAllocator(playerId: PlayerId): Allocator = delegate.getAllocator(playerId)

    override fun getBackBufferDurationUs(playerId: PlayerId): Long =
        delegate.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
        delegate.retainBackBufferFromKeyframe(playerId)

    override fun shouldContinuePreloading(
        playerId: PlayerId,
        timeline: Timeline,
        mediaPeriodId: MediaPeriodId,
        bufferedDurationUs: Long,
    ): Boolean = delegate.shouldContinuePreloading(playerId, timeline, mediaPeriodId, bufferedDurationUs)

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
        delegate.shouldStartPlayback(parameters)
}
