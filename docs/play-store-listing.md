# Google Play store listing

The canonical copy for the `studio.koeda.norrklang` listing (Android
Automotive OS form factor). When the listing changes, edit it **here first**,
then paste into Play Console → **Grow users → Store presence → Main store
listing**. Keep this file and the live listing in sync.

Play's limits: app name ≤ 30 characters, short description ≤ 80, full
description ≤ 4000. All three are indexed for search, so Navidrome/Plex/
Jellyfin/Subsonic should stay spelled out.

## App name

```
Norrklang - Navidrome & Plex
```

## Short description

```
Play your self-hosted Navidrome, Plex or Jellyfin library, in your car.
```

## Full description

```
Norrklang is a music player for Navidrome, Plex and Jellyfin, built for the
screen in your car.

You need your own server. Norrklang connects to a Navidrome server — or any
server speaking Subsonic API 1.16.1 — to a Plex Media Server with a music
library, or to a Jellyfin server. It is not a streaming service and ships
with no music of its own.

In the car
• Browse your library: artists, albums, playlists, favourites, and albums by
genre or decade
• Artist pages in sections — Albums, Compilations, Singles & EPs — with
similar artists below
• Home screen with Quick play — favourites, new songs, random songs,
a random album — the radio stations you play most, and mixes made for you:
Best of and Similar to
• Full playback: queue, shuffle, seek, cover art
• Autoplay keeps the music going when the queue runs out: similar songs, or
more random songs or albums after a random tile (can be turned off)
• Add albums and songs as favourites while listening
• Internet radio: the stations set up on your Navidrome server, HLS streams
included, with the ones you listen to most on Home, and next/previous to
switch station. Heart
a song you hear to note it — the list stays in the car, with a QR code to
open it on your phone
• Voice and keyboard search across artists, albums and tracks
• Ask the car's assistant to play an artist, album, song, playlist, radio
station or your favourites
• Streaming quality per connection: original files on Wi-Fi, a capped
bitrate on mobile data — or pick your own tiers
• Choose which of your server's music libraries to show — the rest stay
out of browsing, search and mixes
• Play counts reported to your own server, with per-artist, per-playlist and
per-library exclusions — or turned off entirely
• Starts at once: Home and your lists show from the last drive, even in a
garage without signal, and music you tap there starts when the connection
returns
• Picks up where you left off after the car restarts

Navidrome and Subsonic
• Sign in with your server address and account. Only a token is stored,
encrypted on the device; the password itself is kept (encrypted) only for
servers such as Nextcloud Music that cannot verify tokens
• HTTPS required for the server address; radio stations stream straight from
their own address, plain http included

Plex
• Link your Plex account with a short code or QR scan — no password typed in
the car
• Plex Home: pick which profile to listen as, with a PIN for protected ones
• Streams from your own Plex Media Server

Jellyfin
• Sign in with Quick Connect — approve a code in another Jellyfin app — or
with your account. The password is never stored — only an access token,
encrypted on the device
• HTTPS required for the server address

Private by design
No ads, no analytics, no crash reporting, no third-party services. The app
talks only to your server (plus plex.tv to link a Plex account, and the radio
stations you choose to play or test). Credentials
are encrypted and stay on the device. Diagnostics stay on the device too and
are shared only if you choose to submit a problem report.

Norrklang is open source (GPL-3.0-or-later):
https://github.com/koedastudio/norrklang
Privacy policy: https://norrklang.app/privacy
```

## Release notes ("What's new", ≤ 500 characters)

For the 1.6.2 release:

```
Fixes:
• Voice: playlists are found by name, also partial or misheard
```

For the 1.6.1 release:

```
Fixes:
• Voice commands from Google Assistant and Gemini work again — play
requests, pause and next were ignored in 1.6.0
• Radio: play after a long pause or a phone call is live again, not what
was on air when you paused
• Radio: a paused station stops downloading (HLS stations excepted)
```

For the 1.6.0 release:

```
• Instant start: Home and your lists appear at once, even without signal,
then refresh in the background
• Music tapped without a connection starts when it returns
• Random albums: a random album start to end, then the next
• Albums by genre and by decade, each with a Shuffle tile
• Jellyfin: sign in with Quick Connect
• Try the demo server from the sign-in page
```

For the 1.5.0 release:

```
• Artist pages in sections: Albums, Compilations, Singles & EPs, with
similar artists below
• Radio: HLS (.m3u8) stations now play, with the song title where the
stream carries one
• Ask the car's assistant for a radio station or your favourites
• About page in Settings with a QR code to norrklang.app
• Fixed: Plex artist pages were missing compilations, EPs and live albums
```

For the 1.4.0 release:

```
• Plex Home: pick which profile to listen as, with a PIN for protected ones
• Radio stations that took up to 20 seconds to start now play right away
• Next and previous switch radio station
• Optional album next to the artist under the title, for cars that show
only two lines
• Shorter, better grouped Settings
```

For the 1.3.0 release:

```
• Internet radio: your Navidrome server's stations in Library, the ones you
play most on Home. Heart a song to save it, then open the list on your phone
with a QR code
• Libraries: choose which of your server's music libraries to show (Navidrome
0.58+, Plex, Jellyfin), with a per-library "don't report plays" option
• Sign in to servers that only accept the password itself, such as Nextcloud
Music
• Capped-quality tracks no longer restart after a dropped connection
```

For the 1.2.1 release:

```
Stability fixes:
• Switching between Wi-Fi and mobile data, or changing the quality tier, no
longer breaks the track that is playing
• Capped-bitrate tracks keep a proper duration and stay seekable
• Signing out or switching accounts stops playback cleanly
• Scrobbles count real listening time, not seeks, pauses or buffering; songs
on repeat are reported every time
• Home mixes and your saved queue reload on their own once the network is
back
```

For the 1.2.0 release:

```
• Jellyfin support — sign in with your server address and account
• Streaming quality per connection — pick your own tiers in Settings
• Ask the car's assistant to play an artist, album, song or playlist
• New app icon and refreshed browse icons
```

For the 1.1.0 release:

```
• Plex support — link your Plex account and play from your own Plex Media Server
• New Library tab gathering artists, albums and your collections
• Favourite artists, recently added tracks, genre and decade mixes on Home
• Autoplay keeps playing similar songs when the queue runs out
• Search results grouped by artists, albums and tracks
• Faster artwork loading
• On-device diagnostics with QR problem reports — nothing leaves the car
• Fixed a crash loop on Android 12 cars
```
