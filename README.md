<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/img/readme/melo-logo-dark.png" />
  <img src="docs/assets/img/readme/melo-logo-light.png" alt="Melo" width="340" />
</picture>

### Your music. Your space.

Spotify, YouTube Music and the music on your phone, in one native Android player.

<a href="https://github.com/Skandan-V/melo/releases/latest">
  <img src="https://img.shields.io/badge/Download_latest_APK-8FE3BC?style=for-the-badge&logo=android&logoColor=0B0B0C" alt="Download the latest APK" height="54" />
</a>

<br />

[![Latest release](https://img.shields.io/github/v/release/Skandan-V/melo?style=for-the-badge&label=release&color=8FE3BC&labelColor=0B0B0C)](https://github.com/Skandan-V/melo/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Skandan-V/melo/total?style=for-the-badge&label=downloads&color=8FE3BC&labelColor=0B0B0C)](https://github.com/Skandan-V/melo/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-8FE3BC?style=for-the-badge&labelColor=0B0B0C)](LICENSE)

[**Download**](#download) · [**Screenshots**](#screenshots) · [**Features**](#features) · [**Contribute**](#contribute) · [**Credits**](#credits) · [**Legal**](#disclaimer-and-legal)

<br />

<img src="docs/assets/img/readme/melo-hero.png" width="100%" alt="Melo: the artist dial, Now Playing and the Speed Dial on Home" />

</div>

> [!IMPORTANT]
> Melo is an independent project. It is not affiliated with, endorsed by or connected to Spotify, YouTube or Google.
>
> This is a fork of [aarush-io/melo](https://github.com/aarush-io/melo), maintained by [Skandan V](https://github.com/Skandan-V).

---

## Download

<div align="center">

[<img src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" alt="Get it on GitHub" height="80" />](https://github.com/Skandan-V/melo/releases/latest)
[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54" />](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Skandan-V/melo)

</div>

Melo runs on Android 8.0 and later. Download the latest APK from the [releases page](https://github.com/Skandan-V/melo/releases/latest).

**From GitHub.** Download the file on your phone, open it and approve the install. If Android asks, allow the app you downloaded it with to install unknown apps.

**With [Obtainium](https://github.com/ImranR98/Obtainium).** Tap the badge above on your phone, or add `https://github.com/Skandan-V/melo` in Obtainium. It installs each new release as it comes out.

Melo keeps its own sign-in, settings and downloads, apart from any other music app. It also checks for new releases itself and walks you through updating; see [how updates work](docs/FAQ.md#how-do-application-updates-work), and the [FAQ](docs/FAQ.md) for accounts, devices and playback.

<details>
<summary>Check a download</summary>

This fork's release APK is signed with the maintainer's key. Its certificate SHA-256 digest is:

```
7c716780ccfec298b83c1fc8cdc3deca5dac91b5db8f8206c74c8c87e94e92d3
```

To compare, run `apksigner verify --print-certs Melo-vX.Y.Z.apk` from the Android SDK build tools, or check the APK in an app such as [AppVerifier](https://github.com/soupslurpr/AppVerifier).

</details>

---

## Screenshots

<div align="center">

<img src="docs/assets/img/readme/home.png" width="100%" alt="Home: the Speed Dial, the artist dial, Explore and Podcasts" />

<img src="docs/assets/img/readme/library.png" width="100%" alt="Library and search: search results, the library and an artist page" />

<img src="docs/assets/img/readme/player.png" width="100%" alt="Player: Now Playing with colours from the artwork, and the queue" />

<img src="docs/assets/img/readme/customize.png" width="100%" alt="Make it yours: Appearance with app icons and Liquid Glass, and Settings" />

</div>

---

## Features

### Home
- **Speed Dial.** Your pinned songs, albums, playlists and artists in a grid, the first thing you see.
- **Artist dial and Mixes.** The artists you play most, and mixes from Spotify and YouTube Music, a swipe away.
- **I’m feeling lucky.** One tile that starts something you are likely to love.
- **Explore and Podcasts.** Moods, genres and shows, with your listening history close by.
- **Audiobooks.** Free public-domain books read by LibriVox volunteers, picked up where you stopped.

### Library and search
- **One library.** Spotify, YouTube Music, your downloads and the files on your phone, together.
- **Search everywhere at once**, or narrow it to a single source.
- **JioSaavn**, as an option for search and streams beside add-ons.
- **Add-ons.** Lossless catalogues for search, playback and downloads, matched to the track you are playing. Want to build one? See the [add-on developer guide](docs/ADDONS.md).

### Player
- **Colour from the cover.** The player, and every page behind it if you like, takes its colours from the artwork.
- **Lyrics, word by word.** Synced and immersive, translatable, and shareable as a still card or a video of the lines lighting up.
- **Canvas** loops behind the controls on songs that have one.
- **A queue you can reorder**, with history, a sleep timer and shuffle that stays on if you want it to.
- **Quality you choose.** Low, Normal, High or Lossless, set apart for Wi-Fi and mobile data.
- **8D audio.** A real-time binaural stage that circles your head, on every source, with width, reverb and one-turn speed.

### Sound
- **AutoMix.** Transitions timed and blended from each track's beats and vocals, or a plain crossfade of the length you choose.
- **Bit-perfect output.** Send audio to a USB DAC unchanged, at each track's own sample rate.

### Make it yours
- **Five app icons.** Mint, Ice Blue, Amethyst, Emerald and Monochrome. The splash screen opens in the colour you pick.
- **Liquid Glass.** Adjust transparency, blur, saturation and tint, or switch to a solid style.
- **Equalizer, volume normalization and gestures**, from swipe actions to the start tab.
- **8D, your way.** Tap 8D in the player to turn it on; long-press it for width, reverb and speed, or open it from Settings, under Audio. The first time, a short tip shows the way.
- **Discord presence.** Show what you are playing, with your choice of status, wording and buttons.
- **Scrobbling** to Last.fm, Libre.fm, ListenBrainz and sonosphere.fm.
- **Six languages.** English, French, German, Spanish, Italian and Brazilian Portuguese.

And more: downloads, offline mode, switching between Google accounts, Cast, Android Auto, home-screen widgets, backups, and updates from inside the app.

<div align="center">
<br />
<img src="docs/assets/img/readme/app-icons.png" width="100%" alt="Melo's app icons: Mint, Ice Blue, Amethyst, Emerald and Monochrome" />
</div>

---

## Contribute

Bug reports, device testing, documentation and code are all welcome. Start with the [contribution guide](CONTRIBUTING.md); to compile Melo yourself, see [building from source](docs/BUILDING.md); to write an add-on, see the [add-on developer guide](docs/ADDONS.md). When reporting a bug, include your Melo version, Android version, device model and the steps to reproduce it. For security issues, see [SECURITY.md](SECURITY.md).

---

## Credits

- [aarush-io/melo](https://github.com/aarush-io/melo) — the upstream Melo project this fork is based on.
- [BitChord](https://github.com/kushagrasinghx/BitChord) — inspiration and adapted features.
- Mornye — bit-perfect USB and AAudio exclusive output (LGPL v3), built on [libusb](https://libusb.info) (LGPL v2.1) and [Oboe](https://github.com/google/oboe) (Apache 2.0).
- Orchard by SFG545 and AutoMix by David Finnegan — AutoMix's audio engine (AGPL v3), with [Beat This!](https://github.com/CPJKU/beat_this), [open-unmix](https://github.com/sigsep/open-unmix-pytorch), [Signalsmith Stretch](https://github.com/Signalsmith-Audio/signalsmith-stretch) and [ONNX Runtime](https://onnxruntime.ai).
- [Resona](https://github.com/code-saksham-hash/Resona) — YouTube Music integration.
- [Kizzy](https://github.com/dead8309/Kizzy) — Discord Rich Presence.
- [Doto](https://github.com/google/fonts/tree/main/ofl/doto) — wordmark font (SIL Open Font License).
- [Skandan V](https://github.com/Skandan-V) — 8D audio, its player controls and customization.

## Disclaimer and legal

Melo is an independent, community-built player. It is not affiliated with, endorsed by or connected to Spotify, Google, YouTube, JioSaavn, Discord, Last.fm or any of their parent companies.

- **No music is hosted.** Melo has no servers holding music. It plays the files on your phone and streams from services your phone reaches directly, with your own accounts where a service needs one.
- **Nothing is unlocked.** Melo does not unlock anything your account does not have. Downloads stay inside Melo for offline listening.
- **Add-ons belong to their authors.** Melo does not run, host or vouch for any add-on.
- **Research, education and fair use.** Melo is made for personal research, educational and fair-use purposes. You are responsible for making sure the way you use it fits the copyright law where you live and the terms of the services you connect to, including YouTube’s Terms of Service.
- **No guarantees.** Services can change without notice and stop a feature from working. Melo is provided as is, without warranty, as set out in sections 15 and 16 of the license.
- **Copyleft.** Melo is free software under the [GNU General Public License v3](LICENSE). Anyone may share or sell copies, as long as they pass on the full source under the same license.

Third-party names and marks belong to their owners. For data and privacy, see [PRIVACY.md](PRIVACY.md). Melo sends crash reports so crashes can be fixed; they never hold account details, tracks or searches, and Settings → Privacy turns them off.
