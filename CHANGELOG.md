# Changelog

All notable changes to Norrklang, starting from the first public release.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/);
versions follow semver (`norrklang.version` in `android/gradle.properties`
is the single source of truth).

## [Unreleased]

### Fixed

- Radio: play after half a minute or more of pauses or phone calls, or after
  a start with the last station paused, reconnects and plays live instead of
  what was on air when the pause began (#26).
- Radio: a paused live stream station (not HLS, not a file) stops filling
  its three-minute buffer: it reads at most about a megabyte more, plus what
  the connection holds, instead of three minutes of audio that a later play
  throws away, both after a pause and after a start with the last station
  paused (#29).

## [1.6.0] — 2026-11-18
### Added

- Instant start: Home, Playlists, Library and its first lists show from the
  last drive, also without signal, then refresh in place.
- Favourites, New songs and Made for you tapped without a connection start
  when it returns; other taps show "No connection" and keep the queue.
- Random albums on Home: a random album start to end, then the next;
  autoplay continues it (#24).
- Genres and Decades under Library → Albums, each with a Shuffle tile.
- Made for you: three more Similar to mixes, seeded from random artists.
- Jellyfin Quick Connect sign-in; the password form stays as fallback.
- Try the demo on the sign-in page: one tap into the public demo server.
- Connection test in Settings → About and support: response time, library
  counts and radio station checks, saved to Diagnostics.

### Changed

- Home is Quick play, Radio and Made for you; "Random mix" is "Random songs"
  and the "Recently added" songs tile "New songs".
- Tapping an empty list leaves the current queue playing.
- The autoplay setting is "Autoplay", covering every continuation.
- Plex and Jellyfin sign-in codes expire after 30 minutes; Try again shows
  a new one.
- Privacy policy and the Plex link code show as in-app QR pages.
- Settings: About, Privacy policy and Diagnostics move to About and support.
- Privacy policy (effective 2026-11-17) covers stored listings, the
  connection test and the demo server; README, website and listing updated.

### Removed

- Genre and Decade mixes on Home (now under Library); Most played in Library.

### Fixed

- Jellyfin 12: capped-quality playback failed with 401 (#25).

## [1.5.0] — 2026-11-04

### Added

- Artist view in sections: Albums, Compilations and Singles & EPs when the
  server reports release types, plus Similar artists (#20).
- Radio plays HLS (`.m3u8`) stations, with the song from their ID3 tags
  where the stream carries one (#22).
- Assistant requests for a radio station ("play BBC World Service") and
  for favourites ("play my favourites", "play liked songs").
- Settings → About Norrklang: QR code to norrklang.app, with license and
  source link.

### Changed

- No playback-row heart while a radio station hasn't named a song, instead
  of a "Save song" button that did nothing.
- Privacy policy (effective 2026-11-03) covers HLS stations, assistant
  station requests and the About QR; README, website and listing updated.

### Fixed

- Plex: compilations, EPs and live albums were missing from an artist's
  releases (#20).

## [1.4.0] — 2026-10-18

### Added

- Plex Home: pick which profile to listen as after linking, with a PIN for
  protected ones; changing profile later means linking again (#15).
- Settings → Now playing: optional album next to the artist under the
  title, for cars that show only two lines (#10), and a radio layout with
  the station name first.

### Changed

- Next and previous switch radio station (#12).
- Shorter Settings: exclusions and now-playing choices grouped on own pages.
- A radio stream that ends reconnects instead of stopping.
- Privacy policy (effective 2026-10-18) covers the Plex Home profile switch
  and the now-playing settings; README, website and listing updated.

### Fixed

- Skipping past an item that failed to play left playback stopped.
- Some AAC radio stations took about 19 seconds to start (#11).
- Station logos missing for some homepage icons and `http://` redirects.

## [1.3.0] — 2026-09-25

### Added

- Library selection: choose which of the server's music libraries to show
  (Navidrome 0.58+ libraries, Plex music sections, Jellyfin music
  libraries) under Settings → Libraries; browsing, search, mixes and voice
  search follow the selection, playlists always show every library.
- Plex and Jellyfin sign-in asks which libraries to show when the server
  has several; existing sign-ins keep showing the one library they had
  until the selection is changed.
- Per-library play reporting exclusion next to the artist and playlist
  exclusions.
- Sign in to Subsonic servers that only accept the password itself, such as
  Nextcloud Music or LDAP-backed Subsonic: token auth is tried first, and
  the password is sent (and stored encrypted) only when the server rejects
  tokens.
- Internet radio for Navidrome/Subsonic servers: the server's stations
  under Library → Radio, and the most listened ones in a Radio section on
  Home; the now-playing title follows the stream's song metadata. Stations
  play as configured, plain `http://` streams included — only the server
  address itself must be `https://`.
- Save songs from radio with the playback heart; the list lives on the
  device under Settings → Saved from radio, with a QR code that opens it on
  your phone.
- The artist line in the now-playing view links to the artist on car hosts
  that support tappable subtitles (`KEY_SUBTITLE_LINK_MEDIA_ID`); other hosts
  show it as before.

### Changed

- Homepage, README and privacy policy updated for internet radio, library
  selection and password-only Subsonic sign-in; the policy (effective
  2026-09-25) now covers radio streams fetched from the station's own host
  and the radio data kept on the device.

### Fixed

- Tracks on a capped quality tier no longer restart from the beginning
  when a proxy or carrier NAT drops the idle connection; a dropped
  connection now resumes where it stopped (#9).
- Website: the problem-report and saved-songs pages' scripts are now served
  as files and allowed by the site's Content Security Policy, which had
  blocked them inline and left the report page empty.

## [1.2.1] — 2026-09-17

### Changed

- Add explicit exclusions for Android cloud backup and device-to-device
  transfer; privacy policy updated to say so.
- Update the README for Jellyfin, streaming quality and current limitations.
- Add regression coverage for playback account lifecycle, connectivity
  recovery, resumption, reporting and cache races.

### Fixed

- Keep each track's stream encoding stable across retries and seeks after a
  Wi-Fi/mobile-data handoff or a quality-setting change.
- Keep capped-bitrate (transcoded) tracks seekable with their real duration
  after a retry or seek, instead of ExoPlayer re-classifying them as live.
- Stop and clear playback when signing out or switching accounts; cancel
  the old account's background work and reject delayed reports, auth
  failures and resumption saves from that account.
- Count actual listening time for scrobbles, excluding seeks, pauses and
  buffering; submit completed repeat-one plays.
- Start at the beginning when a saved track has disappeared from its
  playlist or collection.
- Retry home mixes and eager queue restoration after connectivity returns,
  without replacing a queue the user has selected meanwhile.
- Prevent in-flight cache loads from undoing invalidation, and release
  per-key locks when their loads and waiters finish.

## [1.2.0] — 2026-09-06

### Added

- Jellyfin support: sign in with server address, username and password
  (only the access token is stored); browsing, mixes, favourites and play
  reporting on par with the other providers.
- Streaming quality tiers (Original / 320 / 192 / 128 kbps), set separately
  for Wi-Fi and mobile data. Defaults: Original on Wi-Fi, 320 kbps on
  mobile data. Replaces the "Stream original files" switch; an existing
  "off" setting carries over as 320 kbps.
- Assistant voice requests ("play <artist / album / song / playlist>")
  resolved against the library; "play some music" starts a random mix.

### Changed

- New launcher icon; browse and home tile icons switched to Material
  Symbols.
- Homepage and privacy policy updated for Jellyfin, streaming quality and
  the new icon.

## [1.1.0] — 2026-08-23

### Added

- Plex Media Server support: link a Plex account with a code or QR scan,
  direct-play streaming, favourites and play reporting.
- **Library** tab gathering artists, albums and the album collections;
  large lists split into alphabetical buckets.
- Decade and genre mixes, favourite artists and recently added tracks
  on the home tab.
- Autoplay: similar songs are appended when the queue runs out
  (on by default, toggle in Settings).
- Sectioned search results (artists / albums / tracks).
- Diagnostics screen with an on-device error log and QR problem reports.

### Changed

- Faster artwork loading (concurrent downloads).
- Tile artwork redesigned: collage covers show uncovered; icon-only tiles
  use a flat accent colour with an off-center faded icon motif.
- "Made for you" no longer repeats an artist across Best of and Similar to.
- Homepage and privacy policy updated for Plex and diagnostics.

### Fixed

- Crash loop on Android 12 cars (Polestar 4, Chevrolet Blazer EV):
  stream/artwork URLs were built with an Android 13+-only API.

### Security

- Diagnostic and crash logs strip server addresses and URL query strings,
  so auth tokens never appear on the diagnostics screen or in reports.

## [1.0.0] — 2026-08-06

Initial public release, on
[Google Play](https://play.google.com/store/apps/details?id=studio.koeda.norrklang)
as `studio.koeda.norrklang` (Android Automotive OS).

- Android Automotive OS media app for Navidrome: browse (home mixes, artists,
  albums, playlists), voice/keyboard search, ExoPlayer playback, favourites,
  scrobbling with exclusions, playback resumption and network recovery.
- Phone APK hosting Android Auto projection from the same codebase (built and
  tested, not part of the initial Play release).
- Project website [norrklang.app](https://norrklang.app) with the privacy policy.
