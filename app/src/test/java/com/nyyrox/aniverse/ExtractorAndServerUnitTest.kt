package com.nyyrox.aniverse

import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.data.movie.CloudStreamMovieProviders
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.pickOptimalAutoStream
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        val method = CloudStreamMovieProviders::class.java.getDeclaredMethod("titlesLooselyMatch", String::class.java, String::class.java)
        method.isAccessible = true
        val exactSeriesMatch = method.invoke(CloudStreamMovieProviders, "Farzi (Season 1) Hindi Amazon Original", "Farzi") as Boolean
        val wrongMovieMatch = method.invoke(CloudStreamMovieProviders, "Download Ek Farzi Love Story (2025) (Season 1)", "Farzi") as Boolean

        assertTrue(exactSeriesMatch)
        assertFalse(wrongMovieMatch)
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
