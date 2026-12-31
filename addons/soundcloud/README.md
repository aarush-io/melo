# SoundCloud add-on for Melo

A standalone HTTPS add-on server following [`docs/ADDONS.md`](../../docs/ADDONS.md) so you can search, stream, download, and import your SoundCloud tracks, playlists, and likes inside Melo.

## Endpoints

| Path | Description |
| --- | --- |
| `GET /manifest.json` | Melo add-on manifest (`id: com.melo.soundcloud`, `resources: ["search", "stream"]`). |
| `GET /search?q=...` | Search SoundCloud tracks, or paste a SoundCloud track, playlist, profile, or `/likes` URL to list its tracks. |
| `GET /stream/{id}` | Resolve a playable SoundCloud stream (progressive MP3 preferred for downloads, HLS fallback, `encrypted: false`). |
| `GET /export/csv?url=...` | Export any public SoundCloud track, playlist, or likes URL using Melo's `PlaylistCsv.HEADER` columns. |

## Run locally

Only Python 3's standard library is required (`yt-dlp` is used only as an optional stream fallback if installed).

```bash
export SOUNDCLOUD_CLIENT_ID="your-public-client-id" # optional; auto-discovered from soundcloud.com if omitted
python3 addons/soundcloud/server.py
```

By default it listens on `http://127.0.0.1:8795/manifest.json` (override with `SC_ADDON_HOST` and `SC_ADDON_PORT`).

## Connect in Melo

Melo requires an `https://` base address in **Settings → Add-ons**. Expose the server with an HTTPS tunnel (for example `cloudflared tunnel --url http://127.0.0.1:8795`) or deploy it behind HTTPS, then paste the resulting `https://...` URL in **Settings → Add-ons**.

## Tests

Contract tests use doubles (no live SoundCloud requests):

```bash
cd addons/soundcloud
python3 -m unittest test_addon.py
```

> Note: `PlaylistCsv.import` in the Android app currently accepts `spotify:track:`, `ytm://track/`, and local track IDs. Add-on rows exported by `/export/csv` use `addon://com.melo.soundcloud/track/{id}` so they follow Melo's add-on URI scheme. Live SoundCloud playback and playlist resolution depend on SoundCloud's public `api-v2` availability and a valid `client_id`.
