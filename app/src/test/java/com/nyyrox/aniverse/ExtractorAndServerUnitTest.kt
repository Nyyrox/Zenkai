package com.nyyrox.aniverse

import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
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
}
