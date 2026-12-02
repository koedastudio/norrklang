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
 * Refuses to load a station the player cannot seek in (an ICY stream) while
 * it is not playing: play after a long pause reconnects anyway
 * ([StationLiveResume]). A seekable station keeps loading, since a live HLS
 * buffer must follow its window or play fails behind it.
 *
 * Nothing is refused before something is buffered: a paused player with an
 * empty buffer never turns ready and polls every 10 ms.
 *
 * Also a listener: a phone call stops playback through a suppression reason,
 * which the load control is not told.
 *
 * Forwards call by call: Kotlin's `by` skips a Java interface's default
 * methods, and [LoadControl]'s defaults throw.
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
        if (!playing &&
            parameters.bufferedDurationUs > 0 &&
            isUnseekableStation(parameters.timeline, parameters.mediaPeriodId)
        ) {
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
