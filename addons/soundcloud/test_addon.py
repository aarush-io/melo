#!/usr/bin/env python3
"""Contract unit tests for the Melo SoundCloud add-on (using doubles, no live network)."""

import csv
import io
import json
import sys
import threading
import unittest
import urllib.parse
import urllib.request
from http.server import ThreadingHTTPServer
from unittest import mock

import server


class SoundCloudAddonContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.httpd = ThreadingHTTPServer(("127.0.0.1", 0), server.SoundCloudAddonHandler)
        cls.port = cls.httpd.server_address[1]
        cls.base = f"http://127.0.0.1:{cls.port}"
        cls.thread = threading.Thread(target=cls.httpd.serve_forever, daemon=True)
        cls.thread.start()

    @classmethod
    def tearDownClass(cls) -> None:
        cls.httpd.shutdown()
        cls.httpd.server_close()

    def _get_json(self, path: str) -> dict:
        with urllib.request.urlopen(f"{self.base}{path}", timeout=5) as resp:
            return json.loads(resp.read().decode("utf-8"))

    def test_manifest_matches_docs_addons_contract(self) -> None:
        manifest = self._get_json("/manifest.json")
        self.assertEqual(manifest["id"], "com.melo.soundcloud")
        self.assertIn("search", manifest["resources"])
        self.assertIn("stream", manifest["resources"])
        self.assertEqual(manifest["allowDownloads"], 1)
        self.assertIn("settings", manifest)

    def test_search_normalizes_tracks(self) -> None:
        fake_resp = {
            "collection": [
                {
                    "id": 987654,
                    "title": "Night Drive",
                    "duration": 215400,
                    "artwork_url": "https://i1.sndcdn.com/artworks-abc-large.jpg",
                    "permalink_url": "https://soundcloud.com/artist/night-drive",
                    "user": {"username": "Synth Artist"},
                }
            ]
        }
        with mock.patch.object(server, "get_client_id", return_value="testclientid1234567890"), \
             mock.patch.object(server, "_http_get_json", return_value=fake_resp):
            data = self._get_json("/search?q=" + urllib.parse.quote("Night Drive"))

        self.assertEqual(len(data["tracks"]), 1)
        row = data["tracks"][0]
        self.assertEqual(row["id"], "987654")
        self.assertEqual(row["title"], "Night Drive")
        self.assertEqual(row["artist"], "Synth Artist")
        self.assertAlmostEqual(row["duration"], 215.4, places=1)
        self.assertIn("-t500x500.", row["artworkURL"])

    def test_stream_prefers_progressive_and_never_encrypted(self) -> None:
        fake_track = {
            "id": 12345,
            "media": {
                "transcodings": [
                    {
                        "url": "https://api-v2.soundcloud.com/media/hls",
                        "format": {"protocol": "hls", "mime_type": "audio/mpeg"},
                    },
                    {
                        "url": "https://api-v2.soundcloud.com/media/prog",
                        "format": {"protocol": "progressive", "mime_type": "audio/mpeg"},
                    },
                ]
            },
        }

        def fake_get(url: str, timeout: int = 15):
            if "/tracks/12345" in url:
                return fake_track
            if "/media/prog" in url:
                return {"url": "https://cf-media.sndcdn.com/track.mp3"}
            raise AssertionError(f"Unexpected URL: {url}")

        with mock.patch.object(server, "get_client_id", return_value="testclientid1234567890"), \
             mock.patch.object(server, "_http_get_json", side_effect=fake_get):
            out = self._get_json("/stream/12345")

        self.assertEqual(out["url"], "https://cf-media.sndcdn.com/track.mp3")
        self.assertEqual(out["manifest"], "none")
        self.assertFalse(out["encrypted"])

    def test_export_csv_uses_melo_header(self) -> None:
        sample = [
            {
                "id": "42",
                "title": "Echoes",
                "artist": "Test Artist",
                "album": "Likes",
                "duration": 180.0,
                "artworkURL": "https://i1.sndcdn.com/a.jpg",
                "permalinkURL": "https://soundcloud.com/test/echoes",
            }
        ]
        csv_text = server.export_csv("My Likes", sample)
        rows = list(csv.reader(io.StringIO(csv_text)))
        self.assertEqual(rows[0], server.CSV_HEADER)
        self.assertEqual(rows[1][0], "My Likes")
        self.assertEqual(rows[1][1], "addon")
        self.assertEqual(rows[1][6], "180000")


if __name__ == "__main__":
    unittest.main()
