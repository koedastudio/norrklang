package studio.koeda.norrklang.media

import studio.koeda.norrklang.data.model.Album
import java.text.Normalizer
import studio.koeda.norrklang.data.model.Artist
import studio.koeda.norrklang.data.model.Playlist
import studio.koeda.norrklang.data.model.RadioStation
import studio.koeda.norrklang.data.model.Track
import studio.koeda.norrklang.data.repo.MusicRepository

/**
 * Resolves an Assistant voice request ("Play <x>") into something playable.
 *
 * A voice request is one library search plus ranking: an exact title/name
 * match beats server result order, and the structured focus extras (artist/
 * album/title/playlist/genre/radio) pick the section when the assistant
 * provides them. Playlists are matched by name here; the server search
 * leaves them out. Two phrase families never reach the library search: the
 * favourites phrases ("my favourites", "liked songs") play the starred
 * tracks, and a radio station name plays that station. An empty query
 * ("play some music") is a random-mix queue; no match at all resolves to
 * null.
 *
 * Kept free of Android imports (the Bundle parsing lives in
 * [LibrarySessionCallback]) so it stays JVM-unit-testable.
 */
internal class VoiceSearchResolver(
    private val repository: MusicRepository,
    private val containerTracks: suspend (MediaId.Container) -> List<Track>,
) {

    /** One voice request, pre-parsed from the legacy search extras. */
    data class Request(
        val query: String,
        val focus: Focus = Focus.Unstructured,
        val artist: String? = null,
        val album: String? = null,
        val title: String? = null,
        val playlist: String? = null,
        val genre: String? = null,
        val radioChannel: String? = null,
    )

    enum class Focus { Unstructured, Artist, Album, Title, Playlist, Genre, Radio }

    /** What a request resolved to: a track queue or one radio station. */
    sealed interface Resolved

    /**
     * The queue to play. A single-track result relies on queue radio for
     * continuation; [container] carries resumption context where one exists.
     */
    data class Queue(
        val tracks: List<Track>,
        val container: MediaId.Container? = null,
    ) : Resolved

    /** A radio station to start; it plays amid the other stations ([StationQueue]). */
    data class Station(val id: String) : Resolved

    suspend fun resolve(request: Request): Resolved? {
        focused(request)?.let { return it }
        val term = (if (request.focus == Focus.Title) request.title ?: request.query else request.query)
            .trim()
        // "Play some music" — nothing to match, so play the random mix.
        if (term.isEmpty()) return containerQueue(MediaId.HomeRandomMix)
        if (FAVOURITES.matches(voiceKey(term))) return containerQueue(MediaId.HomeFavoriteSongs)
        // Generic resolution (also the fallback when a focused lookup missed):
        // exact matches first, broad-to-specific only after that. A station
        // name ranks like a library name: exact beats everything, a partial
        // match only beats the fuzzy library fallback. Playlists rank the same
        // way, with a misheard name as the last resort.
        val stations = repository.radioStations()
        exactStation(stations, term)?.let { return it }
        val results = repository.search(term)
        val key = voiceKey(term)
        results.tracks.firstOrNull { voiceKey(it.title) == key }?.let { return Queue(listOf(it)) }
        results.artists.firstOrNull { voiceKey(it.name) == key }
            ?.let { bestOf(it) }?.let { return it }
        results.albums.firstOrNull { voiceKey(it.title) == key }
            ?.let { albumTracks(it) }?.let { return it }
        val playlists = repository.playlists()
        exactPlaylist(playlists, term)?.let { playlistTracks(it) }?.let { return it }
        partialStation(stations, term)?.let { return it }
        partialPlaylist(playlists, term)?.let { playlistTracks(it) }?.let { return it }
        results.tracks.firstOrNull()?.let { return Queue(listOf(it)) }
        results.artists.firstOrNull()?.let { bestOf(it) }?.let { return it }
        results.albums.firstOrNull()?.let { albumTracks(it) }?.let { return it }
        return misheardPlaylist(playlists, term)?.let { playlistTracks(it) }
    }

    /** The focused lookup when the assistant structured the request; null when it missed. */
    private suspend fun focused(request: Request): Resolved? = when (request.focus) {
        Focus.Artist -> nameOrQuery(request.artist, request)?.let { artistQueue(it) }
        Focus.Album -> nameOrQuery(request.album, request)?.let { albumQueue(it, request.artist) }
        Focus.Playlist -> nameOrQuery(request.playlist, request)?.let { playlistQueue(it) }
        Focus.Genre -> nameOrQuery(request.genre, request)?.let { genreQueue(it) }
        Focus.Radio -> nameOrQuery(request.radioChannel, request)?.let { stationByName(it) }
        // Title focus resolves through the generic search, just with the
        // structured title as the term.
        Focus.Title, Focus.Unstructured -> null
    }

    /** The structured extra when present, else the spoken query; null when both are blank. */
    private fun nameOrQuery(name: String?, request: Request): String? =
        (name ?: request.query).trim().ifEmpty { null }

    private suspend fun artistQueue(name: String): Queue? {
        val artists = repository.search(name).artists
        val key = voiceKey(name)
        val artist = artists.firstOrNull { voiceKey(it.name) == key } ?: artists.firstOrNull()
        return artist?.let { bestOf(it) }
    }

    /**
     * "Best of <artist>" when the server has top-track data; otherwise the
     * artist's albums in listing order, capped so an exhaustive discography
     * doesn't turn one voice command into dozens of album fetches.
     */
    private suspend fun bestOf(artist: Artist): Queue? {
        containerQueue(MediaId.HomeBestOf(artist.id))?.let { return it }
        val tracks = repository.artist(artist.id).albums
            .take(ARTIST_ALBUM_LIMIT)
            .flatMap { repository.album(it.id).tracks }
        return tracks.ifEmpty { null }?.let { Queue(it) }
    }

    private suspend fun albumQueue(name: String, artistHint: String?): Queue? {
        val albums = repository.search(name).albums
        val key = voiceKey(name)
        val artistKey = artistHint?.let(::voiceKey)
        val album = albums.firstOrNull {
            voiceKey(it.title) == key &&
                (artistKey == null || it.artistName?.let(::voiceKey) == artistKey)
        } ?: albums.firstOrNull { voiceKey(it.title) == key } ?: albums.firstOrNull()
        return album?.let { albumTracks(it) }
    }

    private suspend fun albumTracks(album: Album): Queue? {
        val container = MediaId.Album(album.id)
        return repository.album(album.id).tracks.ifEmpty { null }?.let { Queue(it, container) }
    }

    private suspend fun playlistQueue(name: String): Queue? {
        val playlists = repository.playlists()
        val playlist = exactPlaylist(playlists, name)
            ?: partialPlaylist(playlists, name)
            ?: misheardPlaylist(playlists, name)
        return playlist?.let { playlistTracks(it) }
    }

    private suspend fun playlistTracks(playlist: Playlist): Queue? {
        val container = MediaId.Playlist(playlist.id)
        return repository.playlist(playlist.id).tracks.ifEmpty { null }?.let { Queue(it, container) }
    }

    private fun exactPlaylist(playlists: List<Playlist>, name: String): Playlist? {
        val key = voiceKey(name)
        return playlists.firstOrNull { voiceKey(it.name) == key }
    }

    /** The shortest playlist name holding every spoken word. */
    private fun partialPlaylist(playlists: List<Playlist>, name: String): Playlist? {
        val spoken = words(name).ifEmpty { return null }
        return playlists
            .map { it to words(it.name) }
            .filter { (_, words) -> words.containsAll(spoken) }
            .minByOrNull { (_, words) -> words.size }
            ?.first
    }

    /** The playlist sharing most spoken words, exact before typos; spoken numbers must match. */
    private fun misheardPlaylist(playlists: List<Playlist>, name: String): Playlist? {
        val spoken = words(name).ifEmpty { return null }
        val numbers = spoken.filter { it.isNumber() }
        return playlists
            .mapNotNull { playlist ->
                val words = words(playlist.name)
                if (!words.containsAll(numbers)) return@mapNotNull null
                val shared = spoken.count { word -> words.any { soundsLike(word, it) } }
                val enough = shared >= minOf(2, spoken.size) &&
                    shared >= spoken.size * MISHEARD_MIN_SHARE
                if (enough) Misheard(playlist, shared, spoken.count { it in words }, words.size) else null
            }
            .sortedWith(
                compareByDescending<Misheard> { it.shared }.thenByDescending { it.exact }.thenBy { it.length },
            )
            .firstOrNull()
            ?.playlist
    }

    private class Misheard(val playlist: Playlist, val shared: Int, val exact: Int, val length: Int)

    private suspend fun genreQueue(name: String): Queue? {
        val key = voiceKey(name)
        val genre = repository.genres().firstOrNull { voiceKey(it.name) == key } ?: return null
        return containerQueue(MediaId.GenreMix(genre.name))
    }

    private suspend fun stationByName(name: String): Station? {
        val stations = repository.radioStations()
        return exactStation(stations, name) ?: partialStation(stations, name)
    }

    /**
     * Exact station name; a bare "radio" (empty key) is the first station,
     * the same one the top of the Radio tab plays.
     */
    private fun exactStation(stations: List<RadioStation>, name: String): Station? {
        val key = stationKey(name)
        val station = if (key.isEmpty()) stations.firstOrNull()
        else stations.firstOrNull { stationKey(it.name) == key }
        return station?.let { Station(it.id) }
    }

    private fun partialStation(stations: List<RadioStation>, name: String): Station? {
        val key = stationKey(name).ifEmpty { return null }
        return stations.firstOrNull { stationKey(it.name).contains(key) }?.let { Station(it.id) }
    }

    private suspend fun containerQueue(container: MediaId.Container): Queue? =
        containerTracks(container).ifEmpty { null }?.let { Queue(it, container) }

    companion object {
        const val ARTIST_ALBUM_LIMIT = 5

        /** Share of the spoken words a misheard name must still match. */
        private const val MISHEARD_MIN_SHARE = 0.6

        private val WHITESPACE = Regex("\\s+")
        private val MARKS_AND_APOSTROPHES = Regex("[\\p{M}'’]")
        private val PUNCTUATION = Regex("[^\\p{L}\\p{N}]+")

        /** "my favourites", "liked songs", "starred tracks", "favourites playlist"… */
        private val FAVOURITES =
            Regex("(my |the )?(favou?rites?|liked|starred|loved)( (songs|tracks|music|playlist))?")

        private val RADIO_WORD = Regex("^radio\\b|\\bradio$")

        /**
         * Speech-tolerant comparison key: ignores case, accents, punctuation,
         * extra whitespace and a leading "the". A name of symbols only is kept.
         */
        fun voiceKey(raw: String): String {
            val spoken = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replace(MARKS_AND_APOSTROPHES, "")
                .replace(PUNCTUATION, " ")
                .trim()
                .ifEmpty { raw.trim().replace(WHITESPACE, " ") }
            return spoken.lowercase().removePrefix("the ")
        }

        private fun words(raw: String): List<String> =
            voiceKey(raw).split(' ').filter { it.isNotEmpty() }

        private fun String.isNumber() = all(Char::isDigit)

        /** Equal or a typo apart; short words and numbers must be equal. */
        private fun soundsLike(a: String, b: String): Boolean {
            if (a == b) return true
            if (a.isNumber() || b.isNumber()) return false
            val allowed = when (minOf(a.length, b.length)) {
                in 0..3 -> return false
                in 4..7 -> 1
                else -> 2
            }
            return editDistance(a, b) <= allowed
        }

        private fun editDistance(a: String, b: String): Int {
            var previous = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val current = IntArray(b.length + 1)
                current[0] = i
                for (j in 1..b.length) {
                    val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                    current[j] = minOf(substitution, previous[j] + 1, current[j - 1] + 1)
                }
                previous = current
            }
            return previous[b.length]
        }

        /** [voiceKey] minus a leading/trailing "radio", so "BBC radio" finds "Radio BBC". */
        fun stationKey(raw: String): String = voiceKey(raw).replace(RADIO_WORD, "").trim()
    }
}
