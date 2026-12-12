<p align="center">
  <img src="assets/icon-rounded.png" width="104" alt="Ecchi icon">
</p>

<h1 align="center">Ecchi: Hentai Client</h1>

<p align="center">
  <b>Browse, watch and save hentai in a fast, clean Android app</b><br>
  <sub>An unofficial client for the watchhentai.net catalog — no account, no ads. 18+ only.</sub>
</p>

<p align="center">
  <a href="https://github.com/kalarina-bit/Ecchi/releases/latest"><img src="assets/badges/release.svg" alt="Latest release"></a>
  <img src="assets/badges/android.svg" alt="Android 8.0+">
  <a href="LICENSE"><img src="assets/badges/license.svg" alt="License: GPL-3.0"></a>
</p>

<p align="center">
  <img src="assets/screenshots/1-browse.jpg" width="160" alt="Home screen">
  <img src="assets/screenshots/2-details.jpg" width="160" alt="Title page">
  <img src="assets/screenshots/3-player.jpg" width="160" alt="Player">
  <img src="assets/screenshots/4-search.jpg" width="160" alt="Search by genre">
</p>

## Features

- **Catalog** — featured carousel, new releases and shelves by genre.
- **Title page** — synopsis, year, rating, genres and every episode.
- **Player** — episode switcher, auto-play next, fullscreen on rotate, pause in background.
- **Search** by title or genre, **favorites** and **playlists**.
- **Fast** — page cache, first episode prepared ahead, playback starts after ~1 s of buffer.
- **Seven languages** — English, Russian, German, Spanish, Japanese, Lithuanian and Chinese, picked from the device.

Ecchi hosts no videos: it shows the public catalog of watchhentai.net. Use it only where viewing such content is legal for you.

## Build

JDK 17 and Android Studio (AGP 8.7, Kotlin 2.1, Jetpack Compose):

```sh
./gradlew assembleRelease
```

Use a release build to judge smoothness — debug Compose builds are noticeably slower.

## Credits

Interface icons — [Remix Icon](https://remixicon.com) (Apache-2.0).

## License

[GPL-3.0-only](LICENSE)
