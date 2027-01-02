package com.nyyrox.aniverse

import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.movie.MovieItem
import com.nyyrox.aniverse.data.movie.resolveMovieArtUrl
import com.nyyrox.aniverse.player.ZenkaiPlayerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class DohAndExtractorTest {

    @Test
    fun flagsRegionalSinkholeAndPrivateAddresses() {
        assertTrue(ZenkaiPlayerEngine.isBlockedOrSinkhole(InetAddress.getByName("49.44.79.236")))
        assertTrue(ZenkaiPlayerEngine.isBlockedOrSinkhole(InetAddress.getByName("127.0.0.1")))
        assertTrue(ZenkaiPlayerEngine.isBlockedOrSinkhole(InetAddress.getByName("0.0.0.0")))
        assertTrue(ZenkaiPlayerEngine.isBlockedOrSinkhole(InetAddress.getByName("192.168.1.10")))
        assertFalse(ZenkaiPlayerEngine.isBlockedOrSinkhole(InetAddress.getByName("104.16.4.81")))
        assertFalse(ZenkaiPlayerEngine.isBlockedOrSinkhole(InetAddress.getByName("88.80.24.7")))
    }

    @Test
    fun extractsSsrMp4AndPreloadHlsWhileSkippingThumbs() {
        val html = """
            <html>
              <head>
                <link rel="preload" href="https://video-nss-b.xhmediacdn.com/tok/multi=256x144:144p:,1920x1080:1080p:/031/_TPL_.av1.mp4.m3u8" as="fetch">
              </head>
              <body>
                <video src="https://thumb-v2.xhmediacdn.com/a/abc/526x298.94.t.mp4"></video>
                <script>
                  window.fallback = "https:\/\/video5.xhmediacdn.com\/key=xyz\/031\/480p.h264.mp4";
                </script>
              </body>
            </html>
        """.trimIndent()

        val links = CloudStreamLinkExtractor.extractDirectStreamsFromHtmlText(
            html = html,
            pageUrl = "https://vi.xhspot.com/videos/sample-video-xh123",
            sourceName = "Xhamster",
            referer = "https://vi.xhspot.com/videos/sample-video-xh123"
        )

        assertEquals(2, links.size)
        assertEquals("https://video5.xhmediacdn.com/key=xyz/031/480p.h264.mp4", links[0].url)
        assertEquals("mp4", links[0].format)
        assertEquals("480p", links[0].qualityLabel)
        assertEquals("https://vi.xhspot.com/", links[0].headers["Referer"])

        assertTrue(links[1].url.contains("_TPL_.av1.mp4.m3u8"))
        assertEquals("hls", links[1].format)
    }

    @Test
    fun movieBoxBracketRegexAndLocalMovieArtResolutionWork() {
        val dubs = MovieBoxResolver.extractMovieBoxDubLabels("Sample Movie [Hindi] {Dual Audio} (1080p)")
        assertTrue("Hindi" in dubs)
        assertTrue("Dual Audio" in dubs)

        assertEquals(
            "/data/user/0/com.nyyrox.aniverse/files/downloads/movies/1/s1_e1/thumbnail.jpg",
            resolveMovieArtUrl("/data/user/0/com.nyyrox.aniverse/files/downloads/movies/1/s1_e1/thumbnail.jpg", "w500")
        )
        assertEquals(
            "https://image.tmdb.org/t/p/w500/abc.jpg",
            resolveMovieArtUrl("/abc.jpg", "w500")
        )

        val released = MovieItem(1, "movie", "Old Movie", null, null, "2020", 8.0, "", emptyList(), "2020-05-01")
        val unreleased = MovieItem(2, "movie", "Future Movie", null, null, "2099", 0.0, "", emptyList(), "2099-12-25")
        assertFalse(released.isUnreleased())
        assertTrue(unreleased.isUnreleased())
    }
}
