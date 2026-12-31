#!/usr/bin/env python3
"""SoundCloud add-on server for Melo (conforms to docs/ADDONS.md).

Supports:
  GET /manifest.json      - Add-on manifest for Settings -> Add-ons
  GET /search?q=...       - Search SoundCloud tracks, or paste a SoundCloud
                            track/playlist/likes/profile URL to list its tracks
  GET /stream/{id}        - Resolve a playable SoundCloud audio URL
                            (progressive MP3 preferred, HLS fallback)
  GET /export/csv?url=... - Export a SoundCloud URL as a Melo CSV file
                            using PlaylistCsv.HEADER columns

Only Python's standard library is required. Optionally uses yt-dlp when
installed as a fallback resolver.
"""

from __future__ import annotations

import csv
import io
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any

SC_API = "https://api-v2.soundcloud.com"
SC_WEB = "https://soundcloud.com"
DEFAULT_UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
)
HOST = os.environ.get("SC_ADDON_HOST", "127.0.0.1")
PORT = int(os.environ.get("SC_ADDON_PORT", "8795"))

MANIFEST: dict[str, Any] = {
    "id": "com.melo.soundcloud",
    "name": "SoundCloud",
    "version": "1.0.0",
    "description": "Search, stream, and import tracks, playlists, and likes from SoundCloud.",
    "resources": ["search", "stream"],
    "settings": [
        {
            "key": "quality",
            "default": "high",
            "options": [
                {"value": "high", "label": "High (progressive/HLS)"},
                {"value": "standard", "label": "Standard"},
            ],
        }
    ],
    "allowDownloads": 1,
    "checkValidLossless": 0,
}

CSV_HEADER = [
    "playlist",
    "source",
    "id",
    "title",
    "artists",
    "album",
    "duration_ms",
    "image_url",
    "url",
]

_cached_client_id: str | None = None
MAX_PLAYLIST_TRACKS = 200


def _clear_cached_client_id() -> None:
    global _cached_client_id
    _cached_client_id = None


def _http_get(url: str, timeout: int = 15, headers: dict[str, str] | None = None) -> bytes:
    hdrs = {"User-Agent": DEFAULT_UA, "Accept": "application/json, text/html;q=0.9"}
    if headers:
        hdrs.update(headers)
    req = urllib.request.Request(url, headers=hdrs, method="GET")
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


def _http_get_json(url: str, timeout: int = 15) -> dict[str, Any]:
    raw = _http_get(url, timeout=timeout)
    return json.loads(raw.decode("utf-8", errors="replace"))


def _with_client_id_retry(fn, client_id_override: str = ""):
    """Run fn(client_id); on upstream 401/403 with auto-discovered id, refresh once and retry."""
    cid = get_client_id(client_id_override)
    try:
        return fn(cid)
    except urllib.error.HTTPError as e:
        if e.code in (401, 403) and not client_id_override.strip() and not os.environ.get("SOUNDCLOUD_CLIENT_ID", "").strip():
            _clear_cached_client_id()
            return fn(get_client_id(""))
        raise


def get_client_id(override: str = "") -> str:
    """Return configured SOUNDCLOUD_CLIENT_ID, or scrape the public web client_id."""
    global _cached_client_id
    if override.strip():
        return override.strip()
    env_id = os.environ.get("SOUNDCLOUD_CLIENT_ID", "").strip()
    if env_id:
        return env_id
    if _cached_client_id:
        return _cached_client_id

    html = _http_get(f"{SC_WEB}/discover", timeout=15).decode("utf-8", errors="replace")
    script_urls = re.findall(r'src="(https://a-v2\.sndcdn\.com/assets/[^"]+\.js)"', html)
    for js_url in reversed(script_urls[-12:]):
        try:
            js = _http_get(js_url, timeout=15).decode("utf-8", errors="replace")
        except Exception:
            continue
        match = re.search(r'client_id["\']?\s*[:=]\s*["\']([a-zA-Z0-9]{20,40})["\']', js)
        if match:
            _cached_client_id = match.group(1)
            return _cached_client_id
    raise RuntimeError(
        "Could not discover a SoundCloud client_id. Set SOUNDCLOUD_CLIENT_ID in the environment."
    )


def _is_soundcloud_url(text: str) -> bool:
    t = (text or "").strip().lower()
    return t.startswith(("https://soundcloud.com/", "http://soundcloud.com/", "https://on.soundcloud.com/", "https://m.soundcloud.com/"))


def _best_artwork(track: dict[str, Any]) -> str | None:
    art = track.get("artwork_url") or (track.get("user") or {}).get("avatar_url") or ""
    if not isinstance(art, str) or not art.startswith("http"):
        return None
    return art.replace("-large.", "-t500x500.")


def _normalize_track(raw: dict[str, Any], album: str = "") -> dict[str, Any] | None:
    tid = raw.get("id")
    title = (raw.get("title") or "").strip()
    if tid is None or not title:
        return None
    user = raw.get("user") or {}
    artist = (
        (raw.get("publisher_metadata") or {}).get("artist")
        or user.get("username")
        or user.get("full_name")
        or "Unknown Artist"
    )
    duration_ms = raw.get("duration") or 0
    duration_s = round(float(duration_ms) / 1000.0, 2) if duration_ms else 0
    row: dict[str, Any] = {
        "id": str(tid),
        "title": title,
        "artist": str(artist).strip(),
        "album": album or (raw.get("publisher_metadata") or {}).get("album_title") or "SoundCloud",
        "duration": duration_s,
        "format": "MP3",
        "audioQuality": "HIGH",
    }
    art = _best_artwork(raw)
    if art:
        row["artworkURL"] = art
    permalink = raw.get("permalink_url")
    if isinstance(permalink, str) and permalink.startswith("http"):
        row["permalinkURL"] = permalink
    return row


def _resolve_url(sc_url: str, client_id: str) -> tuple[str, list[dict[str, Any]]]:
    """Resolve a SoundCloud track, playlist/set, or user profile/likes URL."""
    qs = urllib.parse.urlencode({"url": sc_url.strip(), "client_id": client_id})
    data = _http_get_json(f"{SC_API}/resolve?{qs}")
    kind = str(data.get("kind") or "").lower()

    if kind == "track":
        item = _normalize_track(data)
        return (item["title"] if item else "SoundCloud"), ([item] if item else [])

    if kind == "playlist":
        pl_title = str(data.get("title") or "SoundCloud Playlist").strip()
        raw_tracks = data.get("tracks") or []
        tracks: list[dict[str, Any]] = []
        missing_ids: list[str] = []
        for t in raw_tracks:
            if t.get("title"):
                norm = _normalize_track(t, album=pl_title)
                if norm:
                    tracks.append(norm)
            elif t.get("id") is not None:
                missing_ids.append(str(t["id"]))
        # Hydrate stub track entries in batches of 50 (capped to prevent runaway upstream calls)
        missing_ids = missing_ids[:MAX_PLAYLIST_TRACKS]
        for i in range(0, len(missing_ids), 50):
            if len(tracks) >= MAX_PLAYLIST_TRACKS:
                break
            batch = ",".join(missing_ids[i : i + 50])
            bqs = urllib.parse.urlencode({"ids": batch, "client_id": client_id})
            try:
                hydrated = _http_get_json(f"{SC_API}/tracks?{bqs}")
                if isinstance(hydrated, list):
                    for ht in hydrated:
                        if len(tracks) >= MAX_PLAYLIST_TRACKS:
                            break
                        norm = _normalize_track(ht, album=pl_title)
                        if norm:
                            tracks.append(norm)
            except Exception:
                continue
        return pl_title, tracks[:MAX_PLAYLIST_TRACKS]

    if kind == "user":
        uid = data.get("id")
        uname = str(data.get("username") or "SoundCloud").strip()
        is_likes = "/likes" in sc_url.lower()
        endpoint = f"{SC_API}/users/{uid}/likes" if is_likes else f"{SC_API}/users/{uid}/tracks"
        uqs = urllib.parse.urlencode({"client_id": client_id, "limit": "50"})
        coll = _http_get_json(f"{endpoint}?{uqs}").get("collection") or []
        tracks = []
        for entry in coll:
            raw_t = entry.get("track") if isinstance(entry.get("track"), dict) else entry
            norm = _normalize_track(raw_t, album=f"{uname} ({'Likes' if is_likes else 'Tracks'})")
            if norm:
                tracks.append(norm)
        return (f"{uname} Likes" if is_likes else uname), tracks

    return "SoundCloud", []


def search_tracks(query: str, limit: int = 15, client_id_override: str = "") -> tuple[str, list[dict[str, Any]]]:
    q = (query or "").strip()
    if not q:
        return "SoundCloud", []

    def _run(cid: str) -> tuple[str, list[dict[str, Any]]]:
        if _is_soundcloud_url(q):
            return _resolve_url(q, cid)
        qs = urllib.parse.urlencode({"q": q, "client_id": cid, "limit": str(min(50, max(1, limit)))})
        data = _http_get_json(f"{SC_API}/search/tracks?{qs}")
        rows = []
        for raw in data.get("collection") or []:
            norm = _normalize_track(raw)
            if norm:
                rows.append(norm)
        return q, rows

    return _with_client_id_retry(_run, client_id_override)


def resolve_stream(track_id: str, client_id_override: str = "") -> dict[str, Any]:
    """Resolve a SoundCloud numeric track ID into a Melo /stream/{id} JSON response."""
    tid = urllib.parse.unquote(track_id).strip()
    if not re.fullmatch(r"\d+", tid):
        return {"error": f"Invalid SoundCloud track id: {tid}"}

    track = _with_client_id_retry(
        lambda cid: _http_get_json(f"{SC_API}/tracks/{tid}?client_id={urllib.parse.quote(cid)}"),
        client_id_override,
    )
    client_id = get_client_id(client_id_override)
    transcodings = ((track.get("media") or {}).get("transcodings")) or []

    # Prefer progressive (plain file -> supports downloads in Melo), fallback to HLS
    progressive = [t for t in transcodings if ((t.get("format") or {}).get("protocol") == "progressive")]
    hls = [t for t in transcodings if ((t.get("format") or {}).get("protocol") == "hls")]
    ordered = progressive + hls

    for tc in ordered:
        tc_url = tc.get("url")
        if not tc_url:
            continue
        sep = "&" if "?" in tc_url else "?"
        stream_meta = _http_get_json(f"{tc_url}{sep}client_id={urllib.parse.quote(client_id)}")
        audio_url = stream_meta.get("url")
        if not isinstance(audio_url, str) or not audio_url.startswith(("http://", "https://")):
            continue
        protocol = (tc.get("format") or {}).get("protocol", "")
        mime = (tc.get("format") or {}).get("mime_type", "")
        is_hls = protocol == "hls" or ".m3u8" in audio_url.lower()
        codec = "aac" if ("mp4" in mime or "aac" in mime) else ("opus" if "opus" in mime else "mp3")
        return {
            "url": audio_url,
            "format": f"{codec.upper()} {'HLS' if is_hls else '128 kbps'}",
            "codec": codec,
            "mimeType": mime or ("application/vnd.apple.mpegurl" if is_hls else "audio/mpeg"),
            "bitrate": 128,
            "manifest": "hls" if is_hls else "none",
            "encrypted": False,
        }

    # Optional yt-dlp fallback when available on host
    ytdlp = shutil.which("yt-dlp")
    permalink = track.get("permalink_url")
    if ytdlp and isinstance(permalink, str) and permalink.startswith("http"):
        proc = subprocess.run(
            [ytdlp, "-g", "-f", "bestaudio/best", permalink],
            capture_output=True,
            text=True,
            timeout=25,
        )
        line = proc.stdout.strip().splitlines()[0] if proc.stdout.strip() else ""
        if line.startswith(("http://", "https://")):
            is_hls = ".m3u8" in line.lower()
            return {
                "url": line,
                "format": "MP3 HLS" if is_hls else "MP3",
                "codec": "mp3",
                "manifest": "hls" if is_hls else "none",
                "encrypted": False,
            }

    return {"error": "No unencrypted SoundCloud stream found for this track."}


def export_csv(playlist_name: str, tracks: list[dict[str, Any]]) -> str:
    """Serialize tracks using Melo's PlaylistCsv.HEADER column order."""
    buf = io.StringIO()
    writer = csv.writer(buf, lineterminator="\r\n")
    writer.writerow(CSV_HEADER)
    for t in tracks:
        dur_ms = int(round(float(t.get("duration") or 0) * 1000))
        writer.writerow([
            playlist_name,
            "addon",
            f"addon://com.melo.soundcloud/track/{t['id']}",
            t.get("title", ""),
            t.get("artist", ""),
            t.get("album", ""),
            str(dur_ms) if dur_ms > 0 else "",
            t.get("artworkURL", ""),
            t.get("permalinkURL", ""),
        ])
    return buf.getvalue()


class SoundCloudAddonHandler(BaseHTTPRequestHandler):
    def log_message(self, fmt: str, *args: Any) -> None:
        # Never log full paths that might contain personal tokens (docs/ADDONS.md Privacy).
        pass

    def _send_json(self, payload: Any, status: int = 200) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _send_text(self, text: str, content_type: str, filename: str | None = None, status: int = 200) -> None:
        body = text.encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        if filename:
            self.send_header("Content-Disposition", f'attachment; filename="{filename}"')
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self) -> None:  # noqa: N802
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path
        params = urllib.parse.parse_qs(parsed.query)

        def qp(name: str, default: str = "") -> str:
            vals = params.get(name)
            return vals[0] if vals else default

        try:
            if path == "/manifest.json" or path == "/":
                self._send_json(MANIFEST)
                return

            if path == "/search":
                q = qp("q") or f"{qp('title')} {qp('artist')}".strip()
                if not q:
                    self._send_json({"tracks": []})
                    return
                _, tracks = search_tracks(q, limit=15, client_id_override=qp("client_id"))
                self._send_json({"tracks": tracks})
                return

            if path.startswith("/stream/"):
                raw_id = path[len("/stream/") :]
                result = resolve_stream(raw_id, client_id_override=qp("client_id"))
                status = 200 if "url" in result else 404
                self._send_json(result, status=status)
                return

            if path == "/export/csv":
                url = qp("url")
                if not url or not _is_soundcloud_url(url):
                    self._send_json({"error": "Pass a valid SoundCloud ?url=... parameter."}, status=400)
                    return
                name, tracks = search_tracks(url, limit=50, client_id_override=qp("client_id"))
                csv_text = export_csv(name, tracks)
                self._send_text(csv_text, "text/csv; charset=utf-8", filename="soundcloud_playlist.csv")
                return

            self._send_json({"error": "Not found"}, status=404)
        except urllib.error.HTTPError as e:
            code = e.code if 400 <= e.code < 600 else 502
            self._send_json({"error": f"SoundCloud upstream HTTP {e.code}"}, status=code)
        except RuntimeError as exc:
            status = 503 if "client_id" in str(exc) else 502
            self._send_json({"error": str(exc)}, status=status)
        except Exception as exc:
            self._send_json({"error": str(exc)}, status=502)


def main() -> None:
    server = ThreadingHTTPServer((HOST, PORT), SoundCloudAddonHandler)
    print(f"Melo SoundCloud add-on listening on http://{HOST}:{PORT}/manifest.json", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
