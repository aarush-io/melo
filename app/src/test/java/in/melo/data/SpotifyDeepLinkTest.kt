/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpotifyDeepLinkTest {

    @Test
    fun shazamSearchUriIsDecoded() {
        assertEquals(
            "Blinding Lights The Weeknd",
            spotifySearchQuery("spotify:search:Blinding%20Lights%20The%20Weeknd"),
        )
        assertEquals(
            "(I'm A) Road Runner Junior Walker & The All Stars",
            spotifySearchQuery("spotify:search:%28I%27m%20A%29%20Road%20Runner%20Junior%20Walker%20%26%20The%20All%20Stars"),
        )
        assertEquals(
            "Zumbi Jorge Ben",
            spotifySearchQuery("Open in Spotify: spotify:search:Zumbi%20Jorge%20Ben"),
        )
    }

    @Test
    fun emptyOrUnknownSearchUriIsIgnored() {
        assertNull(spotifySearchQuery("spotify:search:"))
        assertNull(spotifySearchQuery("spotify:search:%20"))
        assertNull(spotifySearchQuery("spotify:track:0VjIjW4GlUZAMYd2vXMi3b"))
        assertNull(spotifySearchQuery("https://open.spotify.com/track/0VjIjW4GlUZAMYd2vXMi3b"))
        assertNull(spotifySearchQuery("not a link"))
    }

    @Test
    fun trackUriStillResolvesToMusic() = runTest {
        val track = checkNotNull(resolveSpotifyDeepLink("spotify:track:0VjIjW4GlUZAMYd2vXMi3b"))
        assertEquals("spotify:track:0VjIjW4GlUZAMYd2vXMi3b", track.id)
        assertEquals(MusicKind.Track, track.kind)
    }

    @Test
    fun openSpotifyUrlStillResolvesToMusic() = runTest {
        val album = checkNotNull(resolveSpotifyDeepLink("https://open.spotify.com/album/4oktVvRuO1In9B7Hz0xm0a"))
        assertEquals("spotify:album:4oktVvRuO1In9B7Hz0xm0a", album.id)
        assertEquals(MusicKind.Album, album.kind)
    }

    @Test
    fun searchUriDoesNotResolveAsCatalogueMusic() = runTest {
        assertNull(resolveSpotifyDeepLink("spotify:search:Blinding%20Lights%20The%20Weeknd"))
    }
}
