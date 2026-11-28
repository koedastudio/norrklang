package studio.koeda.norrklang.media

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

/**
 * Plays a station live again after a pause, instead of from where it was
 * paused.
 *
 * ExoPlayer plays an ICY stream as progressive media: a pause keeps the
 * connection and the sample queue, so play after a pause continues with
 * the audio from the moment of the pause, minutes behind the broadcast,
 * until the buffered data (the 180 s buffer plus the socket's backlog) runs
 * out and the repeat-one reconnect takes over (#26). A station restored
 * paused at service start is in the same position: prepared at boot,
 * played later.
 *
 * So play goes live once the station has been paused for
 * [RESUME_LIVE_AFTER_MS] or more since it last connected: an HLS station
 * seeks to its live edge, an ICY stream seeks anywhere, since a
 * progressive live period never seeks inside its buffer
 * (ProgressiveMediaPeriod.seekToUs) but drops what it has and reconnects,
 * and one that never played reopens its stream. Less than that is left
 * alone: a reconnect costs the station's pre-roll, which is worse than a
 * few seconds' lag. The pauses are summed, because every one of them puts
 * the station that much further behind.
 *
 * Paused covers more than the pause button: during a phone call the player
 * keeps playWhenReady and only reports a suppression reason.
 *
 * A station that is not live, a plain file or an on-demand playlist, has
 * nothing to catch up with and resumes where it was paused.
 */
internal class StationLiveResume(
    private val player: Player,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : Player.Listener {

    /** When the current station stopped playing, or null while it plays or no station is current. */
    private var pausedSince: Long? = null

    /** How long the current station has been paused since it last connected. */
    private var behindMs = 0L

    /** Whether the player was idle at its last state change. */
    private var idle = player.playbackState == Player.STATE_IDLE

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // A new item is a fresh connection, and so is the repeat that
        // reconnects a station; a restored queue arrives paused.
        behindMs = 0L
        pausedSince = if (isStation(mediaItem) && !isPlaying()) now() else null
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = onPlayingChanged()

    override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) =
        onPlayingChanged()

    override fun onPlaybackStateChanged(playbackState: Int) {
        val wasIdle = idle
        idle = playbackState == Player.STATE_IDLE
        if (!wasIdle || idle) return
        // Prepared after a stop or a failure: a fresh connection, and the
        // time spent idle put nothing in a buffer. A play button prepares
        // an idle player before it plays, so this comes ahead of that play.
        behindMs = 0L
        if (pausedSince != null) pausedSince = now()
    }

    private fun onPlayingChanged() {
        if (!isStation(player.currentMediaItem)) {
            pausedSince = null
            behindMs = 0L
            return
        }
        if (!isPlaying()) {
            if (pausedSince == null) pausedSince = now()
            return
        }
        val since = pausedSince ?: return
        pausedSince = null
        behindMs += now() - since
        // Idle means a failed load; PlaybackRecoveryListener prepares afresh.
        if (player.playbackState == Player.STATE_IDLE) return
        if (behindMs < RESUME_LIVE_AFTER_MS) return
        // Live is true for an ICY stream and for a live HLS playlist. It is
        // false too for a station still connecting, which has nothing
        // buffered: either way the time paused so far is not lag.
        val live = player.isCurrentMediaItemLive
        behindMs = 0L
        if (live) goLive()
    }

    /** Asked to play and not held back, as it is during a phone call. */
    private fun isPlaying(): Boolean =
        player.playWhenReady &&
            player.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE

    private fun goLive() {
        when {
            // A live HLS window keeps moving while paused, so its live edge is
            // never the current position.
            player.isCurrentMediaItemSeekable -> player.seekToDefaultPosition()
            // An unseekable window is an ICY stream: the period treats every
            // seek as one to 0 and reconnects.
            player.currentPosition > 0 -> player.seekTo(0)
            // Restored paused and never played: ExoPlayer drops a seek to the
            // current position, 0, so reopen the stream instead. stop() keeps
            // the queue and playWhenReady; prepare() connects afresh.
            else -> {
                player.stop()
                player.prepare()
            }
        }
    }

    private fun isStation(item: MediaItem?): Boolean =
        item?.mediaId?.let(MediaId::parse) is MediaId.RadioStation

    companion object {
        /** This much time paused since the last connect resumes live. */
        const val RESUME_LIVE_AFTER_MS = 30_000L
    }
}
