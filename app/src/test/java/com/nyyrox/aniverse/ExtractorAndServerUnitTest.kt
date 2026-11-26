package com.nyyrox.aniverse

import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.data.movie.CloudStreamMovieProviders
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.pickOptimalAutoStream
import com.nyyrox.aniverse.player.shouldShowAnimeSubDubToggle
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtractorAndServerUnitTest {

    @Test
    fun `extractFlixCloudDataObject parses deeply nested data block accurately`() {
        val sampleHtml = """
            <html><head></head><body><script>
            const kit = {
                node_ids: [0, 2, 12],
                data: [null, null, {type:"data",data:{preconnect_origin:"https://fetch9.flixcloud.cc",video_id:"abc123",available_fonts:{"A-OTF-Jun":"https://font.ttf",Arial:"https://a.ttf"},intro_chapter:{start:90,end:180},subtitles:[{language:"English",url:"https://sub.vtt"}]},uses:{url:1}}]
            };
            </script></body></html>
        """.trimIndent()

        val method = ReAnimeResolver::class.java.getDeclaredMethod("extractFlixCloudDataObject", String::class.java)
        method.isAccessible = true
        val extracted = method.invoke(ReAnimeResolver, sampleHtml) as? String

        assertNotNull(extracted)
        assertTrue(extracted!!.startsWith("{"))
        assertTrue(extracted.endsWith("}"))
        assertTrue(extracted.contains("available_fonts"))
        assertTrue(extracted.contains("intro_chapter"))
        assertTrue(extracted.contains("subtitles"))
    }

    @Test
    fun `bollyflix index fallback selects matching episode and skips zip packs`() {
        val seasonHtml = """
            <article>
                <h3><a href="https://fastdl.example/zip-pack">Season 1 Complete Zip (1.2GB)</a></h3>
                <h3><a href="https://fastdl.example/ep1">Download 720p</a></h3>
                <h3><a href="https://fastdl.example/ep2">Download 720p</a></h3>
            </article>
        """.trimIndent()
        val doc = Jsoup.parse(seasonHtml, "https://example.com/")
        val ep2 = doc.select("h3 > a[href], article h3 a[href]")
            .filter { !it.text().contains("Zip", ignoreCase = true) }
            .getOrNull(2 - 1)
            ?.attr("abs:href")

        assertEquals("https://fastdl.example/ep2", ep2)
    }

    @Test
    fun `pickOptimalAutoStream avoids 4K and heavy rips on auto start while keeping lighter 1080p`() {
        val streams = listOf(
            MovieStream("360p", 360, "mp4", 190_000_000L, "181 MB", streamUrl = "https://cdn/360.mp4", downloadUrl = "https://cdn/360.mp4"),
            MovieStream("720p", 720, "mp4", 614_000_000L, "586 MB", streamUrl = "https://cdn/720.mp4", downloadUrl = "https://cdn/720.mp4"),
            MovieStream("1080p", 1080, "mp4", 3_500_000_000L, "3.3 GB", streamUrl = "https://cdn/1080_heavy.mp4", downloadUrl = "https://cdn/1080_heavy.mp4"),
            MovieStream("1080p", 1080, "mp4", 1_100_000_000L, "1.0 GB", streamUrl = "https://cdn/1080_light.mp4", downloadUrl = "https://cdn/1080_light.mp4"),
            MovieStream("2160p 4K", 2160, "mp4", 4_300_000_000L, "4.0 GB", streamUrl = "https://cdn/4k.mp4", downloadUrl = "https://cdn/4k.mp4")
        )
        val picked = pickOptimalAutoStream(streams)
        assertEquals("https://cdn/1080_light.mp4", picked?.streamUrl)

        val heavyOnly = listOf(
            MovieStream("720p", 720, "mp4", 614_000_000L, "586 MB", streamUrl = "https://cdn/720.mp4", downloadUrl = "https://cdn/720.mp4"),
            MovieStream("1080p", 1080, "mp4", 3_500_000_000L, "3.3 GB", streamUrl = "https://cdn/1080_heavy.mp4", downloadUrl = "https://cdn/1080_heavy.mp4"),
            MovieStream("2160p 4K", 2160, "mp4", 4_300_000_000L, "4.0 GB", streamUrl = "https://cdn/4k.mp4", downloadUrl = "https://cdn/4k.mp4")
        )
        val pickedHeavy = pickOptimalAutoStream(heavyOnly)
        assertEquals("720p", pickedHeavy?.quality)
    }

    @Test
    fun `parseSizeInfo and formatBytes extract CloudStream storage strings cleanly`() {
        val p1 = CloudStreamLinkExtractor.parseSizeInfo("Farzi (Season 1) Hindi 720p [450MB/E]")
        assertNotNull(p1)
        assertEquals("450 MB", p1?.second)

        val p2 = CloudStreamLinkExtractor.parseSizeInfo("Farzi S01E01 [ 1.86 GB ]")
        assertNotNull(p2)
        assertEquals("1.9 GB", p2?.second)
    }

    @Test
    fun `single word query matching prevents Farzi from matching unrelated compound titles`() {
        val exactSeriesMatch = CloudStreamMovieProviders.titlesLooselyMatch("Farzi (Season 1) Hindi Amazon Original", "Farzi", 2023, isTv = true)
        val wrongMovieMatch = CloudStreamMovieProviders.titlesLooselyMatch("Download Ek Farzi Love Story (2025) (Season 1)", "Farzi", 2023, isTv = true)

        assertTrue(exactSeriesMatch)
        assertFalse(wrongMovieMatch)
    }

    @Test
    fun `titlesLooselyMatch blocks stopword false positives like Motu Patlu for Heart of the Beast`() {
        assertFalse(
            CloudStreamMovieProviders.titlesLooselyMatch(
                "Motu Patlu and the Secret of Devils Heart (2022) Hindi 720p",
                "Heart of the Beast",
                2026
            )
        )
        assertFalse(
            CloudStreamMovieProviders.titlesLooselyMatch(
                "1920: Horrors of the Heart (2023) Hindi WEB-DL",
                "Heart of the Beast",
                2026
            )
        )
        assertTrue(
            CloudStreamMovieProviders.titlesLooselyMatch(
                "Download Heart of the Beast (2026) Dual Audio WEB-DL 1080p",
                "Heart of the Beast",
                2026
            )
        )
    }

    @Test
    fun `resolution normalization and size inference avoid false 1080p labels on 480p and CinemaScope links`() {
        assertNull(CloudStreamLinkExtractor.parseResolutionOrNull("https://hubcdn.club/file/QJYGPbxyz"))
        assertEquals(480, CloudStreamLinkExtractor.inferResolutionFromSize(419_430_400L))
        assertEquals(720, CloudStreamLinkExtractor.inferResolutionFromSize(950_000_000L))
        assertEquals(1080, CloudStreamLinkExtractor.inferResolutionFromSize(1_900_000_000L))
        assertEquals(1080, CloudStreamLinkExtractor.normalizeDimensionsToHeight(1920, 800))
        assertEquals(2160, CloudStreamLinkExtractor.normalizeDimensionsToHeight(3840, 1600))
        assertEquals(1887436800L, CloudStreamLinkExtractor.extractBytesParam("https://cdn.example/dl?bytes=1887436800"))
        assertEquals("BluRay HEVC", CloudStreamLinkExtractor.extractSpecTag("Movie 2026 1080p BluRay x265 HEVC 10bit"))
    }

    @Test
    fun `fake Sub Dub toggle is restricted strictly to MegaPlay and Vidstream anime servers`() {
        assertTrue(shouldShowAnimeSubDubToggle(true, false, "MegaPlay"))
        assertTrue(shouldShowAnimeSubDubToggle(true, false, "Vidstream"))
        assertTrue(
            shouldShowAnimeSubDubToggle(
                onSwitchAudioStreamPresent = true,
                hasExternalAudioTracks = false,
                serverName = "HD-2",
                availableServerIdsAndNames = listOf("megaplay-direct-sub" to "HD-2")
            )
        )
        assertFalse(shouldShowAnimeSubDubToggle(true, false, "ACDN"))
        assertFalse(shouldShowAnimeSubDubToggle(true, false, "FlixCloud"))
        assertFalse(shouldShowAnimeSubDubToggle(false, false, "MovieBox"))
        assertFalse(shouldShowAnimeSubDubToggle(false, false, "MegaPlay"))
        assertFalse(shouldShowAnimeSubDubToggle(true, true, "MegaPlay"))
    }

    @Test
    fun `rogmovies nexdrive episode regex matches colon and dash wrapped labels`() {
        val html = """
            <h4>-:Episodes: 1:-</h4>
            <p><a href="https://vcloud.my/abc123">V-Cloud [Resumable]</a> | <a href="https://fastdl.beer/xyz">G-Direct</a></p>
        """.trimIndent()
        val epRegex = Regex("""(?i)(?:\bEpisodes?|\bEp|\bE)\s*:?\s*-?\s*0*1\b""")
        val doc = Jsoup.parse(html, "https://nexdrive.beer/")
        val header = doc.select("h5, h4, h3, h2, p").firstOrNull { epRegex.containsMatchIn(it.text()) }
        assertNotNull(header)
        val link = header?.nextElementSibling()?.selectFirst("a[href*='vcloud']")?.attr("abs:href")
        assertEquals("https://vcloud.my/abc123", link)
    }
}
