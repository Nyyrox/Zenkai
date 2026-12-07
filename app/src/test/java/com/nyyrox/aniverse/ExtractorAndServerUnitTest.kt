package com.nyyrox.aniverse

import androidx.media3.common.MimeTypes
import com.lagradost.cloudstream3.amapIndexed
import com.lagradost.cloudstream3.fixUrlNull
import com.lagradost.cloudstream3.newEpisode
import com.lagradost.cloudstream3.utils.fixUrl
import com.nyyrox.aniverse.data.config.ExtensionKind
import com.nyyrox.aniverse.data.config.ZenkaiJsEngine
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.download.AnimeStreamDownloader
import com.nyyrox.aniverse.data.download.DownloadAudioInspector
import com.nyyrox.aniverse.data.download.DownloadExporter
import com.nyyrox.aniverse.data.download.DownloadManager
import com.nyyrox.aniverse.data.download.DownloadSettings
import com.nyyrox.aniverse.data.download.ExternalDownloaderMode
import com.nyyrox.aniverse.data.extractor.ReAnimeResolver
import com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor
import com.nyyrox.aniverse.data.movie.CloudStreamMovieProviders
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.StremioAddonAdapter
import com.nyyrox.aniverse.data.movie.pickBestQualityStream
import com.nyyrox.aniverse.data.movie.pickOptimalAutoStream
import com.nyyrox.aniverse.data.update.GithubReleaseExtractor
import com.nyyrox.aniverse.player.LanCinePlayerHub
import com.nyyrox.aniverse.player.PlayerDoubleTapZone
import com.nyyrox.aniverse.player.PlayerDragMode
import com.nyyrox.aniverse.player.PlayerGesturePlugin
import com.nyyrox.aniverse.player.ProxyServerStats
import com.nyyrox.aniverse.player.StreamProxyServer
import com.nyyrox.aniverse.player.scoreAudioTrackFormatRank
import com.nyyrox.aniverse.player.shouldAutoSwitchQuality
import com.nyyrox.aniverse.player.shouldShowAnimeSubDubToggle
import com.nyyrox.aniverse.ui.components.buildMovieQualityOptions
import com.nyyrox.aniverse.ui.screens.isNewerVersion
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

    @Test
    fun `shouldAutoSwitchQuality switches automatically only in Auto mode without manual HLS lock`() {
        assertTrue(shouldAutoSwitchQuality(hasExternalQualities = true, isExternalAutoSelected = true, manualHlsHeight = 0))
        assertFalse(shouldAutoSwitchQuality(hasExternalQualities = true, isExternalAutoSelected = false, manualHlsHeight = 0))
        assertFalse(shouldAutoSwitchQuality(hasExternalQualities = true, isExternalAutoSelected = true, manualHlsHeight = 720))

        assertTrue(shouldAutoSwitchQuality(hasExternalQualities = false, isExternalAutoSelected = true, manualHlsHeight = 0))
        assertFalse(shouldAutoSwitchQuality(hasExternalQualities = false, isExternalAutoSelected = true, manualHlsHeight = 1080))
    }

    @Test
    fun `DownloadExporter detects containers without reading binary files and maps MIME types`() {
        val tempFiles = mutableListOf<java.io.File>()
        try {
            val mkv = java.io.File.createTempFile("test_", ".mkv").also { tempFiles += it }
            val mp4 = java.io.File.createTempFile("test_", ".mp4").also { tempFiles += it }
            val webm = java.io.File.createTempFile("test_", ".webm").also { tempFiles += it }
            val ts = java.io.File.createTempFile("test_", ".ts").also { tempFiles += it }
            val fmp4M3u8 = java.io.File.createTempFile("test_", ".m3u8").also {
                it.writeText("#EXTM3U\n#EXT-X-MAP:URI=\"init.mp4\"\n#EXTINF:4.0,\nseg0.m4s\n")
                tempFiles += it
            }

            assertEquals("mkv", DownloadExporter.containerFor(mkv))
            assertEquals("mp4", DownloadExporter.containerFor(mp4))
            assertEquals("webm", DownloadExporter.containerFor(webm))
            assertEquals("ts", DownloadExporter.containerFor(ts))
            assertEquals("mp4", DownloadExporter.containerFor(fmp4M3u8))

            assertEquals("video/x-matroska", DownloadExporter.mimeForContainer("mkv"))
            assertEquals("video/mp4", DownloadExporter.mimeForContainer("mp4"))
            assertEquals("video/webm", DownloadExporter.mimeForContainer("webm"))
            assertEquals("video/mp2t", DownloadExporter.mimeForContainer("ts"))
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    @Test
    fun `StreamProxyServer helpers enforce SSRF guard, Host rewriting, and SRT to VTT`() {
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("http://127.0.0.1:8765/health"))
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("http://localhost:3000/"))
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("http://192.168.1.1/"))
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("http://10.0.0.1/"))
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("http://172.16.0.1/"))
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("http://169.254.169.254/latest/meta-data"))
        assertFalse(StreamProxyServer.isSafePublicHttpUrl("file:///etc/passwd"))
        assertTrue(StreamProxyServer.isSafePublicHttpUrl("https://example.com/stream/master.m3u8"))

        assertEquals("http://192.168.1.42:8765", StreamProxyServer.resolveProxyBaseOrigin("192.168.1.42:8765", 8765))
        assertEquals("http://127.0.0.1:8765", StreamProxyServer.resolveProxyBaseOrigin(null, 8765))
        assertEquals("http://127.0.0.1:8765", StreamProxyServer.resolveProxyBaseOrigin("bad host/path", 8765))

        val vtt = StreamProxyServer.convertSrtToVtt("1\r\n00:00:01,250 --> 00:00:04,500\r\nHello World!\r\n")
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:01.250 --> 00:00:04.500"))
        assertTrue(vtt.contains("Hello World!"))

        val rewritten = StreamProxyServer.rewriteM3u8Playlist(
            rawText = "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"key.bin\"\nseg1.ts\n",
            baseUrl = java.net.URL("https://cdn.example.com/hls/master.m3u8"),
            proxyBaseOrigin = "http://192.168.1.42:8765",
            headersJson = "",
            castMode = true
        )
        assertTrue(rewritten.contains("http://192.168.1.42:8765/proxy?url=https%3A%2F%2Fcdn.example.com%2Fhls%2Fkey.bin"))
        assertTrue(rewritten.contains("http://192.168.1.42:8765/proxy?url=https%3A%2F%2Fcdn.example.com%2Fhls%2Fseg1.ts&is_hls=1&cast=1"))
    }

    @Test
    fun `pickOptimalAutoStream prefers seekable 8-bit mirrors over unseekable 10bit`() {
        val unseekable10bit = MovieStream(
            quality = "1080p · HEVC 10bit · Google",
            resolutionNum = 1080,
            format = "mkv",
            size = 1_290_000_000L,
            streamUrl = "https://video-downloads.googleusercontent.com/big.mkv",
            downloadUrl = "https://video-downloads.googleusercontent.com/big.mkv",
            isSeekable = false
        )
        val seekable8bit = MovieStream(
            quality = "1080p · BLURAY · FSL",
            resolutionNum = 1080,
            format = "mkv",
            size = 1_760_000_000L,
            streamUrl = "https://fsl.phaheg.workers.dev/file/abc.mkv",
            downloadUrl = "https://fsl.phaheg.workers.dev/file/abc.mkv",
            isSeekable = true
        )
        val seekable720 = MovieStream(
            quality = "720p · Direct",
            resolutionNum = 720,
            format = "mkv",
            size = 900_000_000L,
            streamUrl = "https://pixeldrain.com/api/file/xyz",
            downloadUrl = "https://pixeldrain.com/api/file/xyz",
            isSeekable = true
        )

        // Seekable 8-bit 1080p should beat unseekable 10bit 1080p
        val best = pickOptimalAutoStream(listOf(unseekable10bit, seekable8bit, seekable720))
        assertEquals("1080p · BLURAY · FSL", best?.quality)

        // Among only unseekable, still picks the available one
        val onlyUnseekable = pickOptimalAutoStream(listOf(unseekable10bit))
        assertNotNull(onlyUnseekable)

        // Among equal seekability, prefers 8-bit over HEVC 10bit at same resolution
        val seekable10bit = unseekable10bit.copy(isSeekable = true, quality = "1080p · HEVC 10bit · R2")
        val best2 = pickOptimalAutoStream(listOf(seekable10bit, seekable8bit))
        assertEquals("1080p · BLURAY · FSL", best2?.quality)

        // Among equal sizes/resolutions above heavy cap, prefers seekable 8-bit H.264 over 10bit HEVC
        val h264ThreeFiveGb = MovieStream(
            quality = "1080p · WEB-DL · Direct",
            resolutionNum = 1080,
            format = "mkv",
            size = 3_770_000_000L,
            streamUrl = "https://cloud-dl.example.workers.dev/dune_1080p.mkv",
            downloadUrl = "https://cloud-dl.example.workers.dev/dune_1080p.mkv",
            isSeekable = true
        )
        val hevcTenBitTwoFourGb = h264ThreeFiveGb.copy(
            quality = "1080p · 10bit · Direct",
            size = 2_410_000_000L
        )
        val unseekable720Google = MovieStream(
            quality = "720p · Instant",
            resolutionNum = 720,
            format = "mkv",
            size = 1_570_000_000L,
            streamUrl = "https://video-downloads.googleusercontent.com/dune_720p.mkv",
            downloadUrl = "https://video-downloads.googleusercontent.com/dune_720p.mkv",
            isSeekable = false
        )
        assertEquals(
            "1080p · WEB-DL · Direct",
            pickOptimalAutoStream(listOf(unseekable720Google, hevcTenBitTwoFourGb, h264ThreeFiveGb))?.quality
        )
    }

    @Test
    fun `TmdbSkipRepository parses TheIntroDB v2 and IntroDB app segments with null and EOF bounds`() {
        val v2Json = """
            {
              "tmdb_id": 66732,
              "type": "tv",
              "season": 1,
              "episode": 1,
              "intro": [{"start_ms": null, "end_ms": 52000}],
              "recap": [{"start_ms": 0, "end_ms": 0}],
              "credits": [{"start_ms": 2783450, "end_ms": null}]
            }
        """.trimIndent()
        val appJson = """
            {
              "imdb_id": "tt4574334",
              "intro": {"start_sec": 505, "end_sec": 555, "start_ms": 505000, "end_ms": 555000},
              "outro": {"start_ms": 2783450, "end_ms": 2840000}
            }
        """.trimIndent()

        val v2 = com.nyyrox.aniverse.data.skip.TmdbSkipRepository.parseTheIntroDbJson(v2Json)
        assertEquals(2, v2.size) // 0..0 recap ignored, null start_ms -> 0, null end_ms preserved for credits
        assertEquals(0L, v2[0].startMs)
        assertEquals(52000L, v2[0].endMs)
        assertEquals("op", v2[0].skipType)
        assertNull(v2[1].endMs)
        assertEquals("ed", v2[1].skipType)

        val app = com.nyyrox.aniverse.data.skip.TmdbSkipRepository.parseIntroDbAppJson(appJson)
        assertEquals(2, app.size)

        val merged = com.nyyrox.aniverse.data.skip.TmdbSkipRepository.mergeRawSegments(v2, app)
        // Before player duration loads, finite intro is emitted immediately
        val early = com.nyyrox.aniverse.data.skip.TmdbSkipRepository.materializeIntervals(merged, 0L)
        assertEquals(1, early.size)
        assertEquals(52000L, early[0].endTimeMs)

        // Once ExoPlayer duration is known, EOF credits resolves cleanly to episode duration
        val ready = com.nyyrox.aniverse.data.skip.TmdbSkipRepository.materializeIntervals(merged, 2850000L)
        assertEquals(2, ready.size)
        assertEquals("ed", ready[1].skipType)
        assertEquals(2850000L, ready[1].endTimeMs)
    }

    @Test
    fun `titlesLooselyMatch handles multi-season TV series pack years cleanly`() {
        assertTrue(
            CloudStreamMovieProviders.titlesLooselyMatch(
                candidateTitle = "Download Stranger Things (Season 1 – 5) [2025] Dual Audio",
                queryTitle = "Stranger Things",
                targetYear = 2016,
                isTv = true
            )
        )
        assertFalse(
            CloudStreamMovieProviders.titlesLooselyMatch(
                candidateTitle = "Stranger Things Tales From 85 (Season 1) (2025)",
                queryTitle = "Stranger Things",
                targetYear = 2016,
                isTv = true
            )
        )
    }

    @Test
    fun `pickBestQualityStream prioritizes 4K and 2K HDR with EAC3 5-1 audio cleanly`() {
        val fhdAac = MovieStream(
            quality = "1080p · WEB-DL x264 · CF",
            resolutionNum = 1080,
            format = "mp4",
            size = 1_800_000_000L,
            streamUrl = "https://cdn.example/1080p.mp4",
            downloadUrl = "https://cdn.example/1080p.mp4",
            isSeekable = true
        )
        val twoKHdrDdp51 = MovieStream(
            quality = "1440p · WEB-DL HEVC HDR10 DD+ 5.1 · R2",
            resolutionNum = 1440,
            format = "mkv",
            size = 3_900_000_000L,
            streamUrl = "https://r2.example/1440p.mkv",
            downloadUrl = "https://r2.example/1440p.mkv",
            isSeekable = true
        )
        val fourKSdr = MovieStream(
            quality = "2160p 4K · WEB-DL x264 · Direct",
            resolutionNum = 2160,
            format = "mkv",
            size = 6_200_000_000L,
            streamUrl = "https://cdn.example/4k_sdr.mkv",
            downloadUrl = "https://cdn.example/4k_sdr.mkv",
            isSeekable = true
        )
        val fourKDvAtmosUnseekable = MovieStream(
            quality = "2160p 4K · BluRay HEVC DV TrueHD Atmos · Instant",
            resolutionNum = 2160,
            format = "mkv",
            size = 14_500_000_000L,
            streamUrl = "https://video-downloads.googleusercontent.com/4k_dv.mkv",
            downloadUrl = "https://video-downloads.googleusercontent.com/4k_dv.mkv",
            isSeekable = false
        )
        val fourKDvAtmosSeekable = fourKDvAtmosUnseekable.copy(
            quality = "2160p 4K · BluRay HEVC DV TrueHD Atmos · CF",
            streamUrl = "https://cf.example/4k_dv.mkv",
            downloadUrl = "https://cf.example/4k_dv.mkv",
            isSeekable = true
        )
        assertEquals(
            "1440p · WEB-DL HEVC HDR10 DD+ 5.1 · R2",
            pickBestQualityStream(listOf(fhdAac, twoKHdrDdp51))?.quality
        )
        assertEquals(
            fourKDvAtmosSeekable.streamUrl,
            pickBestQualityStream(listOf(fhdAac, fourKSdr, fourKDvAtmosUnseekable, fourKDvAtmosSeekable))?.streamUrl
        )
    }

    @Test
    fun `extractSpecTag detects 2K HDR10 DV and EAC3 5-1 while preserving legacy tag format`() {
        assertEquals(
            "BluRay HEVC",
            CloudStreamLinkExtractor.extractSpecTag("Movie 2026 1080p BluRay x265 HEVC 10bit")
        )
        assertEquals(
            "WEB-DL HEVC HDR10 DD+ 5.1",
            CloudStreamLinkExtractor.extractSpecTag("Dune Part Two 2024 1440p 2K WEB-DL x265 10bit HDR10 DDP 5.1")
        )
        assertEquals(
            "REMUX HEVC DV TrueHD Atmos",
            CloudStreamLinkExtractor.extractSpecTag("Oppenheimer 2023 2160p UHD BluRay REMUX x265 HEVC 10bit DV HDR10+ TrueHD Atmos 7.1")
        )
    }

    @Test
    fun `thenaukriadda lp_go cookie and DriveSeed escaped JS redirect parse cleanly`() {
        val hop3Html = """
            <script>
            var goUrl = "https:\/\/en.thenaukriadda.in\/?lp_go=lp-6b09cd679fd32";
            sc("lp-6b09cd679fd32","eJyLDIkKSck==",60);
            </script>
        """.trimIndent()
        val parsed = CloudStreamLinkExtractor.parseThenaukriaddaGoCookieUrl(hop3Html)
        assertNotNull(parsed)
        assertEquals("https://en.thenaukriadda.in/?lp_go=lp-6b09cd679fd32", parsed!!.first)
        assertEquals("lp-6b09cd679fd32" to "eJyLDIkKSck==", parsed.second)

        val hop4Html = """<script>window.location.replace("https:\/\/driveseed.org\/r?key=abc123");</script>"""
        assertEquals(
            "https://driveseed.org/r?key=abc123",
            CloudStreamLinkExtractor.parseDriveSeedRedirectPath(hop4Html)
        )
    }

    @Test
    fun `MoveNerds JSON parser and surround audio ranking select highest quality options`() {
        val json = """
            {
              "primarySources": [
                {"id":"vidrock-vega","name":"VidRock • Vega","quality":"1080p Ultra FHD","url":"https://api.movenerds.space/api/proxy/master.m3u8?url=hi","language":"hindi","is4K":false},
                {"id":"vidrock-nova","name":"VidRock • Nova (2160p)","quality":"2160p Pure Master","url":"https://api.movenerds.space/api/proxy/master.m3u8?url=en","language":"english","is4K":true}
              ]
            }
        """.trimIndent()
        val parsed = CloudStreamMovieProviders.parseMoveNerdsResponseJson(json)
        assertEquals(2, parsed.size)
        assertEquals(2160, parsed[0].resolutionNum)
        assertEquals("English", parsed[0].specTag.substringAfterLast("· "))

        val aacStereo = scoreAudioTrackFormatRank(MimeTypes.AUDIO_AAC, 2, true)
        val eac3FiveOne = scoreAudioTrackFormatRank(MimeTypes.AUDIO_E_AC3, 6, true)
        val eac3JocFiveOne = scoreAudioTrackFormatRank(MimeTypes.AUDIO_E_AC3_JOC, 6, true)
        val trueHdSevenOne = scoreAudioTrackFormatRank(MimeTypes.AUDIO_TRUEHD, 8, true)
        val unsupported = scoreAudioTrackFormatRank(MimeTypes.AUDIO_TRUEHD, 8, false)
        assertTrue(eac3FiveOne > aacStereo)
        assertTrue(eac3JocFiveOne > eac3FiveOne)
        assertTrue(trueHdSevenOne > eac3JocFiveOne)
        assertTrue(aacStereo > unsupported)
    }

    @Test
    fun `MovieRepository exposes UHDMovies, 4KHDHub, StreamPlay, and DudeFilms servers`() {
        val ids = MovieRepository.getMovieServers(693134, "movie").map { it.id }.toSet()
        assertTrue("uhdmovies" in ids)
        assertTrue("4khdhub" in ids)
        assertTrue("streamplay" in ids)
        assertTrue("dudefilms" in ids)
    }

    @Test
    fun `beta version comparator handles stable, beta revisions, and prerelease tags cleanly`() {
        assertTrue(isNewerVersion("v1.7.5-beta.1", "1.7.4"))
        assertTrue(isNewerVersion("v1.7.5-beta.2", "1.7.5-beta.1"))
        assertTrue(isNewerVersion("v1.7.5", "1.7.5-beta.1"))
        assertTrue(isNewerVersion("v1.7.5", "1.7.5-beta.7"))
        assertTrue(isNewerVersion("v1.7.6", "1.7.5"))
        assertTrue(isNewerVersion("v1.7.6", "1.7.5-beta.7"))
        assertFalse(isNewerVersion("v1.7.5-beta.1", "1.7.5"))
        assertFalse(GithubReleaseExtractor.isBetaVersionTag("v1.7.6"))
        assertFalse(isNewerVersion("v1.7.5-beta.1", "1.7.5-beta.1"))
        assertTrue(GithubReleaseExtractor.isBetaVersionTag("v1.7.5-beta.1"))
        assertFalse(GithubReleaseExtractor.isBetaVersionTag("v1.7.5"))
    }

    @Test
    fun `Pingora Loki vs mis-tagged ECHO tt9140554 selects Loki Season 1 and rejects ECHO`() {
        val pingoraWithBoth = """
            {
              "hits": [
                {"document": {"post_title": "ECHO (Season 1) Hindi-English 720p [450MB/E]", "imdb_id": "tt9140554", "permalink": "https://old.site/echo-season-1/"}},
                {"document": {"post_title": "LOKi (Season 2) [Hindi-English] WEB-DL 1080p", "imdb_id": "tt9140554", "permalink": "https://old.site/loki-season-2/"}},
                {"document": {"post_title": "LOKi (Season 1) [Hindi-English] WEB-DL 1080p", "imdb_id": "tt9140554", "permalink": "https://old.site/loki-season-1/"}}
              ]
            }
        """.trimIndent()
        val pickedS1 = CloudStreamMovieProviders.selectBestPingoraPermalinks(
            jsonStr = pingoraWithBoth,
            imdbId = "tt9140554",
            cleanTitle = "Loki",
            targetYear = 2021,
            isTv = true,
            season = 1,
            baseUrl = "https://hdhub.test",
            requireTitleMatch = false
        )
        assertEquals(listOf("https://hdhub.test/loki-season-1/"), pickedS1)

        val pingoraEchoOnly = """
            {
              "hits": [
                {"document": {"post_title": "ECHO (Season 1) Hindi-English 720p", "imdb_id": "tt9140554", "permalink": "https://old.site/echo-season-1/"}}
              ]
            }
        """.trimIndent()
        val rejectedEcho = CloudStreamMovieProviders.selectBestPingoraPermalinks(
            jsonStr = pingoraEchoOnly,
            imdbId = "tt9140554",
            cleanTitle = "Loki",
            targetYear = 2021,
            isTv = true,
            season = 1,
            baseUrl = "https://hdhub.test",
            requireTitleMatch = false
        )
        assertTrue(rejectedEcho.isEmpty())
    }

    @Test
    fun `ZenkaiPluginManager parses hot-swappable manifests and CloudStream repo catalogs`() {
        val manifestJson = """
            {
              "multiDecryptAPI": "https://custom-decrypt.example/api",
              "urls": {
                "hdhub": "https://hdhub.mirror.example",
                "moviesmod": "https://moviesmod.mirror.example"
              },
              "plugins": {
                "hdhub4u": {
                  "baseUrl": "https://hdhub.override.example",
                  "articleSelector": "h1.custom-title",
                  "version": "2026.11"
                },
                "vaplayer": {
                  "baseUrl": "https://streamdata.vaplayer.ru",
                  "version": "1.2"
                }
              }
            }
        """.trimIndent()
        val parsedManifest = ZenkaiPluginManager.parseHotSwappableManifestJson(manifestJson, "CustomRepo")
        assertEquals("https://custom-decrypt.example/api", parsedManifest.multiDecryptApiBase)
        assertEquals("https://hdhub.override.example", parsedManifest.ruleOverrides["hdhub4u"]?.baseUrl)
        assertEquals("h1.custom-title", parsedManifest.ruleOverrides["hdhub4u"]?.articleSelector)
        assertEquals("https://moviesmod.mirror.example", parsedManifest.ruleOverrides["moviesmod"]?.baseUrl)
        assertEquals("https://streamdata.vaplayer.ru", parsedManifest.ruleOverrides["vaplayer"]?.baseUrl)

        val repoJson = """
            [
              {"name": "HDHub4u", "internalName": "HDHub4u", "version": 42, "status": 1, "authors": ["CSX"], "description": "Dual Audio"}
            ]
        """.trimIndent()
        val entries = ZenkaiPluginManager.parseCloudStreamPluginsRepoJson(repoJson, "CSX Repo")
        assertEquals(1, entries.size)
        assertEquals("hdhub4u", entries[0].mappedBuiltinId)
        assertEquals(42, entries[0].version)
    }

    @Test
    fun `CloudStream AES decryptors, GoFile SHA256 token, and VidLink JSON parser succeed cleanly`() {
        val b64Enc = java.util.Base64.getEncoder()

        // 1. VidZee AES-256-CBC
        val vidzeeSecret = "7kP9xM2Qv8Lr4Nz1Ht6Yc3Bw5Jf0DsU"
        val vzKey = vidzeeSecret.padEnd(32, '\u0000').toByteArray(Charsets.UTF_8)
        val vzIv = ByteArray(16) { it.toByte() }
        val vzCipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
        vzCipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(vzKey, "AES"),
            javax.crypto.spec.IvParameterSpec(vzIv)
        )
        val vzPlain = "https://cdn.vidzee.example/stream.m3u8"
        val vzCt = vzCipher.doFinal(vzPlain.toByteArray(Charsets.UTF_8))
        val vzCombined = "${b64Enc.encodeToString(vzIv)}:${b64Enc.encodeToString(vzCt)}"
        val vzPayload = b64Enc.encodeToString(vzCombined.toByteArray(Charsets.UTF_8))
        assertEquals(vzPlain, CloudStreamLinkExtractor.decryptVidzeeUrl(vzPayload, vidzeeSecret))

        // 2. VidRock AES-256-GCM
        val vrKeyBytes = "7f3e9c2a8b5d1f4e6a9c3b7d2e5f8a1c4b6d9e2f5a8c1b4d7e9f2a5c8b1d4e7f"
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val vrNonce = ByteArray(12) { (it + 3).toByte() }
        val vrCipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        vrCipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(vrKeyBytes, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, vrNonce)
        )
        val vrPlain = """{"stream":"https://vidrock.example/master.m3u8"}"""
        val vrCt = vrCipher.doFinal(vrPlain.toByteArray(Charsets.UTF_8))
        val vrB64Url = b64Enc.withoutPadding().encodeToString(vrNonce + vrCt).replace('+', '-').replace('/', '_')
        assertEquals(vrPlain, CloudStreamLinkExtractor.decryptVidrockUrl(vrB64Url))

        // 3. GoFile SHA-256 X-Website-Token
        val gfTok = CloudStreamLinkExtractor.generateGofileWebsiteToken("UA", "ACC_TOK", "en-GB", timeSlot = 12345L)
        assertEquals(64, gfTok.length)
        assertTrue(gfTok.all { it in '0'..'9' || it in 'a'..'f' })

        // 4. VidLink JSON multi-quality + captions
        val vlJson = """
            {
              "stream": {
                "qualities": {
                  "1080": {"url": "https://cdn.example/1080.mp4", "type": "mp4", "codecName": "hevc", "size": "1500000000"},
                  "720": {"url": "https://cdn.example/720.mp4", "type": "mp4", "codecName": "h264", "size": "700000000"}
                },
                "captions": [
                  {"url": "https://subs.example/en.vtt", "language": "English"}
                ]
              }
            }
        """.trimIndent()
        val (links, subs) = CloudStreamMovieProviders.parseVidLinkResponseJson(vlJson)
        assertEquals(2, links.size)
        assertEquals(1080, links[0].resolutionNum)
        assertTrue(links[0].specTag.contains("HEVC"))
        assertEquals(1, subs.size)
        assertEquals("https://subs.example/en.vtt", subs[0].url)

        // 5. MovieRepository exposes new direct + hybrid decrypt servers
        val servers = MovieRepository.getMovieServers(84958, "tv", 1, 1)
        val byId = servers.associateBy { it.id }
        assertTrue("vaplayer" in byId)
        assertTrue("moviesmod" in byId)
        assertTrue(byId["vidlink"]?.tags?.any { it.contains("Direct Decrypt") } == true)
    }

    @Test
    fun `DownloadAudioInspector parses HLS audio tracks, All Audio tokens, and MP4 multi-audio hints`() {
        val masterM3u8 = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="English",LANGUAGE="eng",DEFAULT=YES,CHANNELS="6",URI="audio/en.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Hindi",LANGUAGE="hin",DEFAULT=NO,CHANNELS="2",URI="audio/hi.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Japanese",LANGUAGE="jpn",DEFAULT=NO,CHANNELS="2",URI="audio/ja.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=6500000,RESOLUTION=1920x1080,AUDIO="aud"
            video/1080p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3200000,RESOLUTION=1280x720,AUDIO="aud"
            video/720p.m3u8
        """.trimIndent()
        val (quals, audios) = DownloadAudioInspector.parseHlsMasterContent(
            "https://cdn.example.com/hls/master.m3u8",
            masterM3u8
        )
        assertEquals(3, quals.size) // 1080p, 720p, Auto HD
        assertEquals("1080p", quals[0].id)
        assertEquals(3, audios.size)
        assertEquals("English", audios[0].name)
        assertEquals("5.1", audios[0].channels)
        assertEquals("https://cdn.example.com/hls/audio/hi.m3u8", audios[1].uri)

        val encAll = DownloadAudioInspector.encodeAllAudioSelection("SUB")
        assertTrue(DownloadAudioInspector.parseHlsAudioSelection(encAll)?.isAllAudio == true)
        assertNull(DownloadAudioInspector.stripHlsAudioTokenForMovieBox(encAll))
        assertEquals("All Audio", DownloadAudioInspector.formatDownloadAudioDisplay(encAll))

        val encHindi = DownloadAudioInspector.encodeHlsAudioSelection(audios[1], "SUB")
        val parsedHindi = DownloadAudioInspector.parseHlsAudioSelection(encHindi)
        assertNotNull(parsedHindi)
        assertFalse(parsedHindi!!.isAllAudio)
        assertEquals("Hindi", parsedHindi.name)
        assertEquals("https://cdn.example.com/hls/audio/hi.m3u8", parsedHindi.uri)
        assertNull(DownloadAudioInspector.stripHlsAudioTokenForMovieBox(encHindi))
        assertEquals("Hindi", DownloadAudioInspector.formatDownloadAudioDisplay(encHindi))
        assertEquals("mb_dub_42", DownloadAudioInspector.stripHlsAudioTokenForMovieBox("mb_dub_42"))

        val mp4Tracks = DownloadAudioInspector.parseAudioHintsFromSpec(
            "1080p · DD+ 5.1",
            "WEB-DL Dual Audio Hindi English",
            "https://cdn.example.com/Loki.S01E01.1080p.Dual.Audio.Hindi.English.DDP5.1.mkv"
        )
        assertTrue(mp4Tracks.size >= 2)
        assertEquals("Hindi", mp4Tracks[0].language)
        assertEquals("English", mp4Tracks[1].language)
        assertEquals("DD+ (EAC3)", mp4Tracks[0].codec)
        assertEquals("5.1", mp4Tracks[0].channels)
    }

    @Test
    fun `StreamProxyServer rewrites HLS audio renditions and LanCinePlayerHub serves full Web CinePlayer`() {
        val m3u8 = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Hindi",LANGUAGE="hin",URI="audio_hi.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,AUDIO="aud"
            video_1080.m3u8
        """.trimIndent()
        val rewritten = StreamProxyServer.rewriteM3u8Playlist(
            rawText = m3u8,
            baseUrl = java.net.URL("https://cdn.example.com/stream/master.m3u8"),
            proxyBaseOrigin = "http://192.168.1.50:8765",
            headersJson = "",
            castMode = true
        )
        assertTrue(rewritten.contains("http://192.168.1.50:8765/proxy?url="))
        assertTrue(rewritten.contains("audio_hi.m3u8"))
        assertTrue(rewritten.contains("video_1080.m3u8"))

        val html = LanCinePlayerHub.buildHtml(
            proxyBaseOrigin = "http://192.168.1.50:8765",
            stats = ProxyServerStats(running = true, port = 8765, lanUrl = "http://192.168.1.50:8765", requestCount = 12),
            nowPlayingJson = "null"
        )
        assertTrue(html.contains("ZENKAI CINEPLAYER · LAN HUB"))
        assertTrue(html.contains("zpStage"))
        assertTrue(html.contains("popSrv"))
        assertTrue(html.contains("sameOriginUrl"))
        assertTrue(html.contains("srvGrid"))
        assertTrue(html.contains("parseSubtitleCues"))
        assertTrue(html.contains("AUDIO_TRACKS_UPDATED"))
        assertTrue(html.contains("/api/movies/servers"))
        assertTrue(html.contains("/api/anime/servers"))
    }

    @Test
    fun `stremioAddonAdapter parses manifest, builds candidate IDs, and extracts streams and subtitles`() {
        assertEquals(
            "https://addon.example.com/manifest.json",
            StremioAddonAdapter.normalizeManifestUrl("stremio://addon.example.com")
        )
        assertEquals(
            "https://addon.example.com/sub/manifest.json?cfg=1",
            StremioAddonAdapter.normalizeManifestUrl("https://addon.example.com/sub/manifest.json?cfg=1")
        )

        val manifestJson = """
            {
              "id": "org.zenkai.webstreamr",
              "name": "WebStreamr Test",
              "version": "1.2.3",
              "description": "Multi-quality direct addon",
              "resources": ["stream", "subtitles"],
              "types": ["movie", "series"],
              "idPrefixes": ["tt", "tmdb"]
            }
        """.trimIndent()
        val addon = StremioAddonAdapter.parseManifest(manifestJson, "https://addon.example.com/manifest.json")
        assertNotNull(addon)
        assertEquals(ExtensionKind.STREMIO_ADDON, addon!!.kind)
        assertEquals("WebStreamr Test", addon.name)
        assertEquals("1.2.3", addon.version)
        assertTrue("subtitles_supported" in addon.types)

        val candidateIds = StremioAddonAdapter.buildCandidateMediaIds(
            addon = addon,
            tmdbId = 84958,
            type = "tv",
            season = 2,
            episode = 4,
            imdbId = "tt9140554"
        )
        assertEquals(listOf("tt9140554:2:4", "tmdb:84958:2:4"), candidateIds)

        val streamJson = """
            {
              "streams": [
                {
                  "name": "4K HDR",
                  "description": "Loki S02E04 2160p HEVC 10bit HDR10 [12.4 GB]",
                  "url": "https://cdn.example.com/loki_2160.mkv",
                  "behaviorHints": {
                    "filename": "Loki.S02E04.2160p.HEVC.mkv",
                    "videoSize": 13314398617,
                    "proxyHeaders": { "request": { "Referer": "https://cdn.example.com/" } }
                  }
                },
                {
                  "name": "HubCloud Mirror",
                  "url": "https://hubcloud.mov/video/abc123"
                }
              ]
            }
        """.trimIndent()
        val parsed = StremioAddonAdapter.parseStreamsResponse(streamJson, "WebStreamr Test", "Loki")
        assertEquals(2, parsed.size)
        assertEquals(2160, parsed[0].resolutionNum)
        assertEquals("mkv", parsed[0].format)
        assertEquals("https://cdn.example.com/", parsed[0].headers["Referer"])
        assertFalse(parsed[0].isHostPage)
        assertTrue(parsed[1].isHostPage)

        val subJson = """
            {
              "subtitles": [
                {"id": "en1", "url": "https://subs.example.com/loki_en.srt", "lang": "eng"}
              ]
            }
        """.trimIndent()
        val parsedSubs = StremioAddonAdapter.parseSubtitlesResponse(subJson, "WebStreamr Test")
        assertEquals(1, parsedSubs.size)
        assertEquals("https://subs.example.com/loki_en.srt", parsedSubs[0].url)
    }

    @Test
    fun `zenkaiJsEngine infers movie and novel JS plugin metadata and new host extractors parse helpers`() {
        val movieJs = """
            // @name Nuvio Stream Box
            // @id nuvio_box
            // @version 2.1.0
            // @description Direct scraper
            async function getStreams(ctx) { return []; }
        """.trimIndent()
        val movieMeta = ZenkaiJsEngine.inferJsPluginMetadata(movieJs, "https://plugins.example/nuvio_box.js")
        assertEquals("nuvio_box", movieMeta.id)
        assertEquals("Nuvio Stream Box", movieMeta.name)
        assertEquals("2.1.0", movieMeta.version)
        assertEquals(ExtensionKind.JS_MOVIE_PROVIDER, movieMeta.kind)

        val novelJs = """
            // @name LightNovel Hub
            // @version 1.0.5
            async function popularNovels(page) { return []; }
            async function parseNovel(path) { return {}; }
            async function parseChapter(path) { return ""; }
        """.trimIndent()
        val novelMeta = ZenkaiJsEngine.inferJsPluginMetadata(novelJs, "https://plugins.example/ln.js")
        assertEquals("lightnovel_hub", novelMeta.id)
        assertEquals(ExtensionKind.JS_NOVEL_PLUGIN, novelMeta.kind)

        // Dood, Wootly, Videostr host helpers
        assertEquals(
            "https://dood.re/pass_md5/xyzabcdefghij?token=tok123&expiry=99999",
            CloudStreamLinkExtractor.buildDoodPlayableUrl("https://dood.re/pass_md5/xyz", "tok123", "abcdefghij", 99999L)
        )
        val wootlyPair = CloudStreamLinkExtractor.extractWootlyParams("""<script>var vd = "vd_abc"; var tk = "tk_987";</script>""")
        assertEquals("vd_abc" to "tk_987", wootlyPair)
        assertEquals(
            "aaaa1111bbbb2222cccc3333dddd4444eeee5555ffff6666",
            CloudStreamLinkExtractor.extractVideostrNonce("""<script>_k="aaaa1111bbbb2222";_m="cccc3333dddd4444";_n="eeee5555ffff6666";</script>""")
        )
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef",
            CloudStreamLinkExtractor.extractVideostrNonce("""nonce: "0123456789abcdef0123456789abcdef0123456789abcdef"""")
        )
    }

    @Test
    fun `buildMovieQualityOptions preserves all distinct MKV encodes and DownloadManager matches exact variant`() {
        val mkvStreams = listOf(
            MovieStream("2160p 4K · HDR10 · R2", 2160, "mkv", 13_000_000_000L, "12.1 GB", streamUrl = "https://r2.example/4k.mkv", downloadUrl = "https://r2.example/4k.mkv"),
            MovieStream("1080p · HEVC 10bit · FSL", 1080, "mkv", 2_600_000_000L, "2.4 GB", streamUrl = "https://fsl.example/1080_hevc.mkv", downloadUrl = "https://fsl.example/1080_hevc.mkv"),
            MovieStream("1080p", 1080, "mkv", 1_900_000_000L, "1.8 GB", streamUrl = "https://hc.example/1080_x264.mkv", downloadUrl = "https://hc.example/1080_x264.mkv"),
            MovieStream("1080p", 1080, "mkv", 2_100_000_000L, "2.0 GB", streamUrl = "https://gf.example/1080_alt.mkv", downloadUrl = "https://gf.example/1080_alt.mkv"),
            MovieStream("720p · x264 · Instant", 720, "mkv", 920_000_000L, "877 MB", streamUrl = "https://inst.example/720.mkv", downloadUrl = "https://inst.example/720.mkv"),
            MovieStream("480p", 480, "mkv", 480_000_000L, "458 MB", streamUrl = "https://inst.example/480.mkv", downloadUrl = "https://inst.example/480.mkv")
        )

        val opts = buildMovieQualityOptions(mkvStreams, null)
        // Must contain all 6 MKV variants + Auto HD = 7 options (even duplicate "1080p" labels with distinct URLs)
        assertEquals(7, opts.size)
        assertTrue(opts.any { it.id == "1080p" && it.approxSize == "1.8 GB" })
        assertTrue(opts.any { it.id == "1080p #2" && it.approxSize == "2.0 GB" })
        assertTrue(opts.all { it.id == "Auto HD" || it.formatTag == "MKV" })

        assertEquals(
            "https://fsl.example/1080_hevc.mkv",
            DownloadManager.matchBestStreamForQuality(mkvStreams, "1080p · HEVC 10bit · FSL")?.streamUrl
        )
        assertEquals(
            "https://r2.example/4k.mkv",
            DownloadManager.matchBestStreamForQuality(mkvStreams, "Auto HD")?.streamUrl
        )
        assertEquals(
            "https://hc.example/1080_x264.mkv",
            DownloadManager.matchBestStreamForQuality(mkvStreams, "1080p")?.streamUrl
        )
        assertEquals(
            "https://gf.example/1080_alt.mkv",
            DownloadManager.matchBestStreamForQuality(mkvStreams, "1080p #2")?.streamUrl
        )
        assertEquals(
            "https://inst.example/720.mkv",
            DownloadManager.matchBestStreamForQuality(mkvStreams, "720p")?.streamUrl
        )

        // SemVer update comparisons + cross-kind extension key isolation
        assertTrue(ZenkaiPluginManager.isRemoteExtensionNewer("v1.0.2", "1.0.1"))
        assertFalse(ZenkaiPluginManager.isRemoteExtensionNewer("v1.0.1", "1.0.1"))
        assertFalse(ZenkaiPluginManager.isRemoteExtensionNewer("1.0.0", "1.0.1"))

        ZenkaiPluginManager.clearInstalledExtensionsForTest()
        ZenkaiPluginManager.upsertInstalledExtension(
            null,
            com.nyyrox.aniverse.data.config.InstalledExtensionPlugin(
                id = "shared",
                name = "Shared Video",
                kind = ExtensionKind.JS_MOVIE_PROVIDER
            )
        )
        ZenkaiPluginManager.upsertInstalledExtension(
            null,
            com.nyyrox.aniverse.data.config.InstalledExtensionPlugin(
                id = "shared",
                name = "Shared Stremio",
                kind = ExtensionKind.STREMIO_ADDON
            )
        )
        ZenkaiPluginManager.setInstalledExtensionEnabled(null, "js_shared", false)
        assertEquals(1, ZenkaiPluginManager.getInstalledMovieProviders().size)
        assertEquals("stremio_shared", ZenkaiPluginManager.getInstalledMovieProviders().first().serverId)
        ZenkaiPluginManager.clearInstalledExtensionsForTest()

        val directServers = MovieRepository.getDownloadDirectServers().map { it.first }
        assertTrue("uhdmovies" in directServers)
        assertTrue("4khdhub" in directServers)
        assertTrue("hdhub4u" in directServers)
    }

    @Test
    fun githubReleaseExtractorMatchesVersionTagsCleanly() {
        assertTrue(com.nyyrox.aniverse.data.update.GithubReleaseExtractor.matchesVersionTag("v1.7.5-beta.1", "1.7.5-beta.1"))
        assertTrue(com.nyyrox.aniverse.data.update.GithubReleaseExtractor.matchesVersionTag("1.7.5-beta.1", "v1.7.5-beta.1"))
        assertTrue(com.nyyrox.aniverse.data.update.GithubReleaseExtractor.matchesVersionTag("V1.7.5-BETA.1", "1.7.5-beta.1"))
        assertFalse(com.nyyrox.aniverse.data.update.GithubReleaseExtractor.matchesVersionTag("v1.7.4", "1.7.5-beta.1"))
        assertTrue(com.nyyrox.aniverse.data.update.GithubReleaseExtractor.isBetaVersionTag("v1.7.5-beta.1"))
    }

    @Test
    fun `beta3 download range helpers chunk boundaries and empty-stream guard`() {
        assertEquals(1048576L, AnimeStreamDownloader.parseContentRangeTotal("bytes 0-0/1048576"))
        assertNull(AnimeStreamDownloader.parseContentRangeTotal("bytes 0-10/*"))
        assertNull(AnimeStreamDownloader.parseContentRangeTotal(null))

        val single = AnimeStreamDownloader.computeChunkRanges(1000L, 1)
        assertEquals(listOf(0L..999L), single)

        val four = AnimeStreamDownloader.computeChunkRanges(1003L, 4)
        assertEquals(4, four.size)
        assertEquals(0L, four.first().first)
        assertEquals(1002L, four.last().last)
        for (i in 0 until four.size - 1) {
            assertEquals(four[i].last + 1L, four[i + 1].first)
        }

        val emptyOpts = buildMovieQualityOptions(emptyList(), null)
        assertTrue(emptyOpts.isEmpty())

        val defaults = DownloadSettings()
        assertEquals(4, defaults.directThreadCount)
        assertEquals(ExternalDownloaderMode.BUILTIN, defaults.externalDownloaderMode)
    }

    @Test
    fun `lan cineplayer exposes audio modes and unsupported codec notice`() {
        val html = LanCinePlayerHub.buildHtml(
            "http://192.168.1.10:8765",
            ProxyServerStats(port = 8765, lanUrl = "http://192.168.1.10:8765"),
            "null"
        )
        assertTrue(html.contains("audWarnBanner"))
        assertTrue(html.contains("setAudioMode"))
        assertTrue(html.contains("isAudioCodecSupported"))
        assertTrue(html.contains("6500"))
    }

    @Test
    fun `beta4 url normalization, catalog selection key, stremio diagnostics and device profile`() {
        assertEquals(
            "https://raw.githubusercontent.com/user/repo/main/plugins.json",
            ZenkaiPluginManager.normalizeRemoteUrl("https://github.com/user/repo/blob/main/plugins.json")
        )
        assertEquals(
            "https://example.com/repo.json",
            ZenkaiPluginManager.normalizeRemoteUrl("  https://example.com/repo.json  ")
        )

        val metaOnlyManifest = """
            {
              "id": "com.linvo.cinemeta",
              "name": "Cinemeta",
              "version": "3.0.14",
              "resources": ["catalog", "meta"],
              "types": ["movie", "series"]
            }
        """.trimIndent()
        val parsedCinemeta = StremioAddonAdapter.parseManifest(metaOnlyManifest, "https://v3-cinemeta.strem.io/manifest.json")
        assertNotNull(parsedCinemeta)
        assertTrue(parsedCinemeta!!.types.contains("no_stream"))
        assertFalse(parsedCinemeta.enabled)

        val pdmManifest = """
            {
              "id": "stremio.pdm",
              "name": "Public Domain Movies",
              "version": "1.0.0",
              "resources": [
                "catalog",
                { "name": "stream", "types": ["movie"], "idPrefixes": ["pd_"] }
              ],
              "catalogs": [
                { "type": "movie", "id": "top", "extra": [{ "name": "search", "isRequired": false }] }
              ],
              "types": ["movie"]
            }
        """.trimIndent()
        val parsedPdm = StremioAddonAdapter.parseManifest(pdmManifest, "https://pdm.example.com/manifest.json")
        assertNotNull(parsedPdm)
        assertTrue(parsedPdm!!.types.contains("stream_supported"))
        assertTrue("pd_" in parsedPdm.idPrefixes)
        assertTrue(parsedPdm.types.any { it == "stremio_cat:movie:top:1" })
        assertTrue(parsedPdm.enabled)

        val torrentOutcome = StremioAddonAdapter.parseStreamsResponseDetailed(
            """{"streams":[{"name":"Torrentio\n1080p","infoHash":"abcdef1234567890","title":"Movie 1080p"}]}""",
            "Torrentio"
        )
        assertEquals(0, torrentOutcome.streams.size)
        assertEquals(1, torrentOutcome.torrentInfoHashCount)

        val tvProf = com.nyyrox.aniverse.ui.adaptive.ZenkaiDeviceProfile(
            widthDp = 1280, heightDp = 720, isTv = true, isTablet = false, isLandscape = true
        )
        assertTrue(tvProf.usesRail)
        assertTrue(tvProf.adaptiveColumns >= 5)

        val phoneProf = com.nyyrox.aniverse.ui.adaptive.ZenkaiDeviceProfile(
            widthDp = 390, heightDp = 844, isTv = false, isTablet = false, isLandscape = false
        )
        assertFalse(phoneProf.usesRail)
        assertEquals(3, phoneProf.adaptiveColumns)
    }

    @Test
    fun `embed cleanup keeps hybrids, urls config cascades, stremio colons, js types, and cs3 shim work`() {
        // 1. Pure iframe embeds removed; direct anime servers & hybrid decryptors kept
        assertTrue(com.nyyrox.aniverse.data.DEFAULT_STATIC_PROVIDERS.none { it.isEmbedOnly })
        val movieServerIds = MovieRepository.getMovieServers(id = 550, type = "movie").map { it.id }
        listOf("vidup", "vidsrc-ru", "vidsrc-su", "cinesrc", "primesrc").forEach { removed ->
            assertFalse("Pure embed $removed should be removed", removed in movieServerIds)
        }
        listOf("vidlink", "vidzee", "vidcore", "vidfast").forEach { hybrid ->
            assertTrue("Hybrid decryptor $hybrid should stay enabled", hybrid in movieServerIds)
        }

        // 2. Worker /api/config/urls.json -> jsDelivr -> raw GitHub cascade
        val defaultEndpoints = CloudStreamLinkExtractor.urlsConfigEndpoints()
        assertTrue(defaultEndpoints.any { it.contains("cdn.jsdelivr.net/gh/SaurabhKaperwan/Utils") })
        assertTrue(defaultEndpoints.any { it.contains("raw.githubusercontent.com/SaurabhKaperwan/Utils") })
        if (com.nyyrox.aniverse.BuildConfig.STREAM_PROXY_URL.isNotBlank()) {
            assertTrue(defaultEndpoints.first().endsWith("/api/config/urls.json"))
        }
        val previousProxyWorker = com.nyyrox.aniverse.data.config.DynamicConfigManager.workerConfigs.value["zenkai_stream_proxy"] ?: ""
        try {
            com.nyyrox.aniverse.data.config.DynamicConfigManager.updateWorkerConfigs(
                mapOf("zenkai_stream_proxy" to "https://proxy.example.com")
            )
            val overrideEndpoints = CloudStreamLinkExtractor.urlsConfigEndpoints()
            assertEquals("https://proxy.example.com/api/config/urls.json", overrideEndpoints.first())
        } finally {
            com.nyyrox.aniverse.data.config.DynamicConfigManager.updateWorkerConfigs(
                mapOf("zenkai_stream_proxy" to previousProxyWorker)
            )
        }

        // 3. Stremio literal colon path preservation + anime ID candidates
        assertEquals("tt0137523%3A1%3A2".replace("%3A", ":"), StremioAddonAdapter.encodeStremioPathId("tt0137523:1:2"))
        assertEquals("kitsu:12345:1", StremioAddonAdapter.encodeStremioPathId("kitsu:12345:1"))
        val animeAddon = com.nyyrox.aniverse.data.config.InstalledExtensionPlugin(
            id = "anime_kitsu",
            name = "Kitsu Stream",
            kind = ExtensionKind.STREMIO_ADDON,
            types = listOf("anime", "stream_supported"),
            idPrefixes = listOf("kitsu:", "mal:")
        )
        val animeIds = StremioAddonAdapter.buildCandidateMediaIds(
            addon = animeAddon,
            tmdbId = 0,
            type = "anime",
            season = 1,
            episode = 3,
            imdbId = null,
            anilistId = 21,
            malId = 21,
            kitsuId = 12
        )
        assertTrue("kitsu:12:3" in animeIds)
        assertTrue("mal:21:3" in animeIds)
        assertTrue(animeAddon.supportsMediaType("anime"))
        assertFalse(animeAddon.supportsMediaType("movie"))

        // 4. JS @types & @tvTypes parsing + media-type isolation
        val jsAnimeMeta = ZenkaiJsEngine.inferJsPluginMetadata(
            scriptCode = "// @name HiAnime JS\n// @version 1.2.0\n// @tvTypes anime\nfunction getStreams(){return [];}",
            sourceUrl = "https://example.com/hianime.js"
        )
        assertEquals(listOf("anime"), jsAnimeMeta.supportedTypes)
        assertEquals(ExtensionKind.JS_MOVIE_PROVIDER, jsAnimeMeta.kind)

        // 5. CS3 plugin ZIP archive validation + TvType mapping + NiceHttp/MainAPI shim sanity
        val cs3Types = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.mapTvTypesToZenkaiTypes(
            listOf("Movie", "TvSeries", "Anime")
        )
        assertEquals(listOf("movie", "series", "anime"), cs3Types)

        val tmpValidCs3 = java.io.File.createTempFile("valid_test_", ".cs3")
        val tmpBadCs3 = java.io.File.createTempFile("bad_test_", ".cs3")
        try {
            java.util.zip.ZipOutputStream(tmpValidCs3.outputStream()).use { zos ->
                zos.putNextEntry(java.util.zip.ZipEntry("classes.dex"))
                zos.write(ByteArray(128) { 1 })
                zos.closeEntry()
                zos.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
                zos.write(
                    """{"name":"SampleCS3","internalName":"sample_cs3","version":3,"pluginClassName":"com.example.SamplePlugin","tvTypes":["Movie","Anime"]}"""
                        .toByteArray(Charsets.UTF_8)
                )
                zos.closeEntry()
            }
            val parsedCs3 = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.inspectCs3Archive(tmpValidCs3).getOrNull()
            assertNotNull(parsedCs3)
            assertEquals("sample_cs3", parsedCs3!!.id)
            assertEquals("com.example.SamplePlugin", parsedCs3.entryClassName)
            assertEquals(listOf("movie", "anime"), parsedCs3.types)

            java.util.zip.ZipOutputStream(tmpBadCs3.outputStream()).use { zos ->
                zos.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
                zos.write("""{"name":"Broken","pluginClassName":"com.example.Broken"}""".toByteArray())
                zos.closeEntry()
            }
            assertTrue(com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.inspectCs3Archive(tmpBadCs3).isFailure)
        } finally {
            tmpValidCs3.delete()
            tmpBadCs3.delete()
        }

        // Verify CloudStream DEX compatibility shim types & helpers
        val score = com.lagradost.cloudstream3.Score.from10("8.5")
        assertNotNull(score)
        assertEquals(8.5f, score!!.toFloat(10), 0.1f)
        val searchList = com.lagradost.cloudstream3.newSearchResponseList(
            listOf(
                com.lagradost.cloudstream3.MovieSearchResponse(
                    name = "Fight Club",
                    url = "https://example.com/fc",
                    apiName = "Sample"
                )
            ),
            hasNext = false
        )
        assertEquals(1, searchList.size)
        assertNotNull(com.lagradost.cloudstream3.utils.INFER_TYPE)
        assertNotNull(com.lagradost.cloudstream3.app.responseParser)

        // 6. Strict CS3 title matching rejects unrelated stop-word overlaps ("The Court" != "The Odyssey")
        val unrelatedOnly = listOf(
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "The Court",
                url = "https://example.com/the-court",
                apiName = "VegaMovies",
                year = 2026
            ),
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "The Secret Odyssey of Nowhere",
                url = "https://example.com/secret",
                apiName = "VegaMovies",
                year = 2019
            )
        )
        assertNull(
            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.selectBestSearchResponse(
                results = unrelatedOnly,
                targetTitle = "The Odyssey",
                targetType = "movie",
                targetYear = "2026"
            )
        )
        val withExact = unrelatedOnly + com.lagradost.cloudstream3.MovieSearchResponse(
            name = "The Odyssey",
            url = "https://example.com/the-odyssey-2026",
            apiName = "VegaMovies",
            year = 2026
        )
        val pickedExact = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.selectBestSearchResponse(
            results = withExact,
            targetTitle = "The Odyssey",
            targetType = "movie",
            targetYear = "2026"
        )
        assertNotNull(pickedExact)
        assertEquals("https://example.com/the-odyssey-2026", pickedExact!!.url)

        // 7. Embedded .cs3 manifest without tvTypes returns empty types so Anime repo tvTypes isn't masked
        val tmpNoTvCs3 = java.io.File.createTempFile("notv_test_", ".cs3")
        try {
            java.util.zip.ZipOutputStream(tmpNoTvCs3.outputStream()).use { zos ->
                zos.putNextEntry(java.util.zip.ZipEntry("classes.dex"))
                zos.write(ByteArray(128) { 2 })
                zos.closeEntry()
                zos.putNextEntry(java.util.zip.ZipEntry("manifest.json"))
                zos.write("""{"name":"Anichi","internalName":"Anichi","pluginClassName":"com.phisher98.AnichiPlugin"}""".toByteArray())
                zos.closeEntry()
            }
            val noTvMeta = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.inspectCs3Archive(tmpNoTvCs3).getOrNull()
            assertNotNull(noTvMeta)
            assertTrue(noTvMeta!!.types.isEmpty())
        } finally {
            tmpNoTvCs3.delete()
        }

        // 8. Nuvio "scrapers" + "tv"/"anime" type mapping + pre-installed vs distinct .cs3 mapping
        assertEquals(
            listOf("movie", "series", "anime"),
            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.mapTvTypesToZenkaiTypes(listOf("movie", "tv", "anime"))
        )
        val nuvioManifestJson = """
            {
              "name": "Test Nuvio",
              "scrapers": [
                {
                  "id": "yoru_hdhub",
                  "name": "HDRezka JS",
                  "filename": "providers/hdrezka.js",
                  "supportedTypes": ["movie", "tv", "anime"],
                  "logo": "icon.png",
                  "version": "1.2.0"
                }
              ]
            }
        """.trimIndent()
        val parsedNuvio = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.parseHotSwappableManifestJson(
            rawJson = nuvioManifestJson,
            repoName = "Yoru Nuvio",
            repoUrl = "https://raw.githubusercontent.com/yoruix/nuvio-providers/refs/heads/main/manifest.json"
        )
        assertEquals(1, parsedNuvio.repoPlugins.size)
        assertEquals(listOf("movie", "tv", "anime"), parsedNuvio.repoPlugins.first().tvTypes)
        assertEquals(ExtensionKind.JS_MOVIE_PROVIDER, parsedNuvio.repoPlugins.first().pluginKind)

        val csxRepoJson = """
            [
              {"name":"Bollyflix","internalName":"Bollyflix","url":"https://example.com/Bollyflix.cs3"},
              {"name":"VegaMovies","internalName":"VegaMovies","url":"https://example.com/VegaMovies.cs3"},
              {"name":"CineStream","internalName":"CineStream","url":"https://example.com/CineStream.cs3"}
            ]
        """.trimIndent()
        val csxEntries = com.nyyrox.aniverse.data.config.ZenkaiPluginManager.parseCloudStreamPluginsRepoJson(csxRepoJson, "CSX")
        assertEquals("bollyflix", csxEntries[0].mappedBuiltinId)
        assertNull(csxEntries[1].mappedBuiltinId)
        assertNull(csxEntries[2].mappedBuiltinId)

        // 9. Extended hoster recognition + JS ESM/CommonJS normalization
        assertTrue(com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.canHandleUrl("https://filemoon.sx/e/abc123"))
        assertTrue(com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.canHandleUrl("https://vidmoly.to/embed-abc.html"))
        assertTrue(com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.canHandleUrl("https://voe.sx/e/xyz"))
        assertTrue(com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.canHandleUrl("https://new10.gdflix.io/file/123"))
        assertTrue(com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.canHandleUrl("https://mixdrop.ag/f/456"))
        val normJs = com.nyyrox.aniverse.data.config.ZenkaiJsEngine.normalizeEsModuleSyntax(
            "import axios from \"axios\";\nimport cheerio from 'cheerio';\nexport default { getStreams };"
        )
        assertTrue(normJs.contains("var axios = require(\"axios\");"))
        assertTrue(normJs.contains("var cheerio = require(\"cheerio\");"))
        assertTrue(normJs.contains("module.exports = { getStreams };"))
    }

    @Test
    fun `cloudStreamCs3 pickBestEpisode never falls back across seasons or episodes`() {
        val s1OnlyEpisodes = listOf(
            com.lagradost.cloudstream3.Episode(data = "https://ep/s1e1", season = 1, episode = 1),
            com.lagradost.cloudstream3.Episode(data = "https://ep/s1e2", season = 1, episode = 2)
        )
        assertNull(com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickBestEpisode(s1OnlyEpisodes, season = 2, episode = 1))
        assertNull(com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickBestEpisode(s1OnlyEpisodes, season = 1, episode = 3))
        assertEquals(
            "https://ep/s1e2",
            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickBestEpisode(s1OnlyEpisodes, season = 1, episode = 2)?.data
        )

        val untaggedAnime = listOf(
            com.lagradost.cloudstream3.Episode(data = "https://anime/e5", season = null, episode = 5)
        )
        assertEquals(
            "https://anime/e5",
            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickBestEpisode(untaggedAnime, season = 2, episode = 5)?.data
        )

        val positionalEpisodes = listOf(
            com.lagradost.cloudstream3.Episode(data = "https://pos/1"),
            com.lagradost.cloudstream3.Episode(data = "https://pos/2")
        )
        assertEquals(
            "https://pos/2",
            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickBestEpisode(positionalEpisodes, season = 1, episode = 2)?.data
        )
        assertNull(com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickBestEpisode(positionalEpisodes, season = 2, episode = 1))
    }

    @Test
    fun `catalog installed check distinguishes kinds and mappedBuiltinId avoids substring collisions`() {
        val installed = listOf(
            com.nyyrox.aniverse.data.config.InstalledExtensionPlugin(
                id = "super_plugin",
                name = "Super Plugin",
                kind = ExtensionKind.CS3_PLUGIN,
                sourceUrl = "https://example.com/super.cs3"
            )
        )
        val sameIdDifferentKind = com.nyyrox.aniverse.data.config.ExternalRepoPluginEntry(
            name = "Super Stremio",
            internalName = "super_plugin",
            version = 1,
            description = "",
            downloadUrl = "https://addon.example.com/manifest.json",
            repoName = "Repo",
            pluginKind = ExtensionKind.STREMIO_ADDON
        )
        val sameKindAndId = com.nyyrox.aniverse.data.config.ExternalRepoPluginEntry(
            name = "Super Plugin",
            internalName = "super_plugin",
            version = 1,
            description = "",
            downloadUrl = "https://mirror.example.com/super.cs3",
            repoName = "Repo",
            pluginKind = ExtensionKind.CS3_PLUGIN
        )
        val sameKindAndUrl = com.nyyrox.aniverse.data.config.ExternalRepoPluginEntry(
            name = "Renamed Super",
            internalName = "other_internal",
            version = 1,
            description = "",
            downloadUrl = "https://example.com/super.cs3",
            repoName = "Repo",
            pluginKind = ExtensionKind.CS3_PLUGIN
        )

        assertFalse(com.nyyrox.aniverse.ui.components.isCatalogEntryInstalled(sameIdDifferentKind, installed))
        assertTrue(com.nyyrox.aniverse.ui.components.isCatalogEntryInstalled(sameKindAndId, installed))
        assertTrue(com.nyyrox.aniverse.ui.components.isCatalogEntryInstalled(sameKindAndUrl, installed))

        val repoJson = """
            [
              {"name":"StreamPlay Ultra","internalName":"StreamPlayUltra","url":"https://example.com/StreamPlayUltra.cs3"},
              {"name":"Super MovieBox","internalName":"SuperMovieBox","url":"https://example.com/SuperMovieBox.cs3"},
              {"name":"Bollyflix Provider","internalName":"BollyflixProvider","url":"https://example.com/Bollyflix.cs3"}
            ]
        """.trimIndent()
        val parsed = ZenkaiPluginManager.parseCloudStreamPluginsRepoJson(repoJson, "TestRepo")
        assertEquals(3, parsed.size)
        assertNull(parsed[0].mappedBuiltinId)
        assertNull(parsed[1].mappedBuiltinId)
        assertEquals("bollyflix", parsed[2].mappedBuiltinId)
    }

    @Test
    fun `stremioAddonAdapter formats season and episode for episodic anime while keeping anime movies unsplit`() {
        val addon = com.nyyrox.aniverse.data.config.InstalledExtensionPlugin(
            id = "multi_stremio",
            name = "Multi Stremio",
            kind = ExtensionKind.STREMIO_ADDON,
            idPrefixes = listOf("tt", "tmdb", "kitsu")
        )
        val courIds = StremioAddonAdapter.buildCandidateMediaIds(
            addon = addon,
            tmdbId = 12971,
            type = "anime",
            season = 1,
            episode = 13,
            imdbId = "tt13706018",
            anilistId = 142838,
            kitsuId = 46200,
            animeEpisode = 1
        )
        assertTrue("kitsu:46200:1" in courIds)
        assertTrue("tt13706018:1:13" in courIds)
        assertTrue("tmdb:12971:1:13" in courIds)
        assertFalse("tt13706018" in courIds)

        val movieIds = StremioAddonAdapter.buildCandidateMediaIds(
            addon = addon,
            tmdbId = 372058,
            type = "movie",
            season = 1,
            episode = 1,
            imdbId = "tt5311514"
        )
        assertTrue("tt5311514" in movieIds)
        assertTrue("tmdb:372058" in movieIds)
        assertFalse(movieIds.any { it.contains(":1:1") })
    }

    @Test
    fun `zenkaiJsEngine cheerio DOM traversal supports parent next prev siblings children and find`() {
        val html = """
            <html><body>
              <div class="wrap" data-id="root">
                <span class="first">PrevLabel</span>
                <h2 class="cur">Target <b class="inner">BoldText</b></h2>
                <p class="after">NextLabel</p>
              </div>
            </body></html>
        """.trimIndent()
        val selectedArr = org.json.JSONArray(ZenkaiJsEngine.jsoupSelectJson(html, "h2.cur"))
        assertEquals(1, selectedArr.length())
        val path = selectedArr.getJSONObject(0).getString("path")
        assertTrue(path.isNotBlank())
        val pathsArg = org.json.JSONArray().put(path).toString()

        val parentArr = org.json.JSONArray(ZenkaiJsEngine.jsoupTraverseJson(html, pathsArg, "parent", ""))
        assertEquals("root", parentArr.getJSONObject(0).getJSONObject("attrs").getString("data-id"))

        val nextArr = org.json.JSONArray(ZenkaiJsEngine.jsoupTraverseJson(html, pathsArg, "next", ""))
        assertEquals("NextLabel", nextArr.getJSONObject(0).getString("text"))

        val prevArr = org.json.JSONArray(ZenkaiJsEngine.jsoupTraverseJson(html, pathsArg, "prev", ""))
        assertEquals("PrevLabel", prevArr.getJSONObject(0).getString("text"))

        val sibArr = org.json.JSONArray(ZenkaiJsEngine.jsoupTraverseJson(html, pathsArg, "siblings", ""))
        assertEquals(2, sibArr.length())

        val findArr = org.json.JSONArray(ZenkaiJsEngine.jsoupTraverseJson(html, pathsArg, "find", ".inner"))
        assertEquals("BoldText", findArr.getJSONObject(0).getString("text"))

        val childArr = org.json.JSONArray(ZenkaiJsEngine.jsoupTraverseJson(html, pathsArg, "children", "b"))
        assertEquals("BoldText", childArr.getJSONObject(0).getString("text"))
    }

    @Test
    fun `cs3 BasePlugin subclasses initialize and register MainAPI and ExtractorApi`() {
        val owner = "AllMovieLandProvider"
        val apiName = "AllMovieLandTestApi"
        val extName = "AllMovieLandTestExtractor"

        val basePlugin = object : com.lagradost.cloudstream3.plugins.BasePlugin() {
            override fun load() {
                registerMainAPI(object : com.lagradost.cloudstream3.MainAPI() {
                    override var name = apiName
                    override var mainUrl = "https://allmovieland.example"
                })
                registerExtractorAPI(object : com.lagradost.cloudstream3.utils.ExtractorApi() {
                    override val name = extName
                    override val mainUrl = "https://cdn.example"
                })
            }
        }
        val legacyPlugin = object : com.lagradost.cloudstream3.plugins.Plugin() {
            override fun load(context: android.content.Context) {
                registerMainAPI(object : com.lagradost.cloudstream3.MainAPI() {
                    override var name = "${apiName}_legacy"
                })
            }
        }

        assertTrue(legacyPlugin is com.lagradost.cloudstream3.plugins.BasePlugin)

        com.lagradost.cloudstream3.plugins.PluginRegistrationBridge.beginLoad(owner)
        val (mains, exts) = try {
            basePlugin.load()
            com.lagradost.cloudstream3.plugins.PluginRegistrationBridge.endLoad(owner)
        } finally {
            com.lagradost.cloudstream3.plugins.PluginRegistrationBridge.unregisterOwner(owner)
        }

        assertEquals(1, mains.size)
        assertEquals(apiName, mains[0].name)
        assertEquals(1, exts.size)
        assertEquals(extName, exts[0].name)
    }

    @Test
    fun `storageManager clearContinueWatching clears anime and movie CW while cloud merges restore movies manga and novels`() {
        val store = mutableMapOf<String, Any?>()
        val mockPrefs = object : android.content.SharedPreferences {
            override fun getAll(): MutableMap<String, *> = store.toMutableMap()
            override fun getString(key: String?, defValue: String?): String? = (store[key] as? String) ?: defValue
            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
                @Suppress("UNCHECKED_CAST") ((store[key] as? Set<String>)?.toMutableSet() ?: defValues)
            override fun getInt(key: String?, defValue: Int): Int = (store[key] as? Int) ?: defValue
            override fun getLong(key: String?, defValue: Long): Long = (store[key] as? Long) ?: defValue
            override fun getFloat(key: String?, defValue: Float): Float = (store[key] as? Float) ?: defValue
            override fun getBoolean(key: String?, defValue: Boolean): Boolean = (store[key] as? Boolean) ?: defValue
            override fun contains(key: String?): Boolean = store.containsKey(key)
            override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
            override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) {}
            override fun edit(): android.content.SharedPreferences.Editor = object : android.content.SharedPreferences.Editor {
                private val pending = mutableMapOf<String, Any?>()
                private val removals = mutableSetOf<String>()
                private var clearAll = false

                override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
                override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values?.toSet() }
                override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
                override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
                override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
                override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
                override fun remove(key: String?) = apply { if (key != null) removals.add(key) }
                override fun clear() = apply { clearAll = true }
                override fun commit(): Boolean {
                    apply()
                    return true
                }
                override fun apply() {
                    if (clearAll) store.clear()
                    removals.forEach { store.remove(it) }
                    pending.forEach { (k, v) -> if (v == null) store.remove(k) else store[k] = v }
                }
            }
        }
        val mockCtx = object : android.content.ContextWrapper(null) {
            override fun getSharedPreferences(name: String?, mode: Int): android.content.SharedPreferences = mockPrefs
        }

        val storage = com.nyyrox.aniverse.data.StorageManager(mockCtx)
        storage.recordProgress(
            anime = com.nyyrox.aniverse.data.Anime(id = 20996, title = "Gintama", cover = "c", episodes = 51),
            episode = 24,
            positionMs = 339_000L,
            durationMs = 1_451_000L
        )
        storage.saveMovieProgress(
            id = 550,
            type = "movie",
            title = "Fight Club",
            poster = "/p.jpg",
            backdrop = "/b.jpg",
            season = 1,
            episode = 1,
            positionMs = 120_000L,
            durationMs = 5_000_000L
        )
        assertEquals(1, storage.getHistory().size)
        assertEquals(1, storage.getMovieHistory().size)

        // Logout cleanup wipes all CW + position keys
        storage.clearContinueWatching()
        assertTrue(storage.getHistory().isEmpty())
        assertTrue(storage.getMovieHistory().isEmpty())
        assertEquals(0L, storage.getEpisodePosition(20996, 24))
        assertEquals(0L, storage.getMoviePosition(550, 1, 1))

        // Login restores movies, manga history, manga bookmarks, and novel history
        storage.mergeMovieHistoryFromCloud(
            listOf(
                com.nyyrox.aniverse.data.movie.MovieHistoryItem(
                    id = 603,
                    type = "movie",
                    title = "The Matrix",
                    positionMs = 450_000L,
                    durationMs = 8_000_000L,
                    timestamp = 1_700_000_000_000L
                )
            )
        )
        assertEquals(1, storage.getMovieHistory().size)
        assertEquals(450_000L, storage.getMoviePosition(603, 1, 1))

        storage.mergeMangaHistoryFromCloud(
            listOf(
                com.nyyrox.aniverse.data.manga.MangaHistoryItem(
                    mangaId = "manga-123",
                    title = "Sakamoto Days",
                    chapterId = "ch-42",
                    chapterNumber = "42",
                    pageIndex = 7,
                    updatedAt = 1_700_000_000_000L
                )
            )
        )
        assertEquals(1, storage.getMangaHistory().size)
        assertEquals(7, storage.getMangaChapterPageProgress("manga-123", "ch-42"))

        storage.mergeMangaBookmarksFromCloud(
            listOf(
                com.nyyrox.aniverse.data.manga.MangaBookmarkItem(
                    mangaId = "manga-123",
                    title = "Sakamoto Days"
                )
            )
        )
        assertEquals(1, storage.getMangaBookmarks().size)

        storage.mergeNovelHistoryFromCloud(
            listOf(
                com.nyyrox.aniverse.data.novel.NovelHistoryItem(
                    slug = "shadow-slave",
                    title = "Shadow Slave",
                    cover = "",
                    lastChapterSlug = "chapter-10",
                    lastChapterTitle = "Chapter 10"
                )
            )
        )
        assertEquals(1, storage.getNovelHistory().size)
        assertEquals("chapter-10", storage.getNovelHistoryItem("shadow-slave")?.lastChapterSlug)
    }

    @Test
    fun `cloudstream compat APIs, AES helper, builtin extractors, and progressive streaming work end-to-end`() = kotlinx.coroutines.runBlocking {
        // 1. Enum coverage & MainAPIHelpers
        assertEquals(
            com.lagradost.cloudstream3.SearchQuality.HdCam,
            com.lagradost.cloudstream3.getQualityFromString("hdcam")
        )
        assertEquals(
            com.lagradost.cloudstream3.SearchQuality.Telecine,
            com.lagradost.cloudstream3.getQualityFromString("tc")
        )
        assertEquals(
            com.lagradost.cloudstream3.SearchQuality.HDR,
            com.lagradost.cloudstream3.getQualityFromString("hdr")
        )
        assertEquals(
            com.lagradost.cloudstream3.SearchQuality.SDR,
            com.lagradost.cloudstream3.getQualityFromString("sdr")
        )
        assertEquals(105, com.lagradost.cloudstream3.getDurationFromString("1h 45m"))
        assertEquals("tt1375666", com.lagradost.cloudstream3.imdbUrlToIdNullable("https://www.imdb.com/title/tt1375666/"))
        assertNotNull(com.lagradost.cloudstream3.TvType.Music)
        assertNotNull(com.lagradost.cloudstream3.TvType.AudioBook)
        assertNotNull(com.lagradost.cloudstream3.TvType.CustomMedia)
        assertNotNull(com.lagradost.cloudstream3.TvType.Video)

        // 2. Episode copy$default (9-param ctor), AnimeLoadResponse.synonyms, NiceHttp 9-arg ctor & Session
        val ep1 = com.lagradost.cloudstream3.Episode(data = "https://ep/1", season = 1, episode = 1)
        val ep2 = ep1.copy(data = "https://ep/2", episode = 2)
        assertEquals(1, ep2.season)
        assertEquals(2, ep2.episode)

        val animeResp = com.lagradost.cloudstream3.AnimeLoadResponse(
            name = "Attack on Titan",
            url = "https://ani.example/aot",
            apiName = "Aniworld"
        ).apply { synonyms = listOf("Shingeki no Kyojin") }
        assertEquals(listOf("Shingeki no Kyojin"), animeResp.synonyms)

        val niceReq = com.lagradost.nicehttp.Requests()
        val session = com.lagradost.nicehttp.Session(niceReq.baseClient)
        assertNotNull(session.baseClient)

        // 3. ParCollections: runAllAsync & List.amapIndexed
        val indexed = listOf("a", "b").amapIndexedCompatCheck()
        assertEquals(listOf("0:a", "1:b"), indexed)
        val batch = com.lagradost.cloudstream3.runAllAsync(
            { "ok" },
            { throw IllegalStateException("isolated") },
            { "ok2" }
        )
        assertEquals(listOf("ok", null, "ok2"), batch)

        // 4. ExtractorApi.fixUrl, pre-populated extractors, DrmExtractorLink & AesHelper
        val voe = com.lagradost.cloudstream3.extractors.Voe1()
        assertEquals("https://voe-unblock.com/e/xyz", voe.fixUrl("/e/xyz"))
        assertTrue(com.lagradost.cloudstream3.utils.extractorApis.any { it is com.lagradost.cloudstream3.extractors.OkRuSSL })
        assertTrue(com.lagradost.cloudstream3.utils.extractorApis.any { it is com.lagradost.cloudstream3.extractors.Vtbe })
        assertTrue(com.lagradost.cloudstream3.utils.extractorApis.any { it is com.lagradost.cloudstream3.extractors.ByseSX })

        val drmLink = com.lagradost.cloudstream3.utils.newDrmExtractorLink(
            source = "IPTV",
            name = "Stream",
            url = "https://cdn.example/manifest.mpd",
            type = com.lagradost.cloudstream3.utils.ExtractorLinkType.DASH,
            uuid = com.lagradost.cloudstream3.utils.CLEARKEY_UUID
        ) {
            kid = "kid123"
            key = "key456"
        }
        assertEquals("kid123", drmLink.kid)
        assertEquals("key456", drmLink.key)

        val secretPass = "my-secret-pass".toByteArray()
        val encrypted = com.lagradost.cloudstream3.extractors.helper.AesHelper.cryptoAESHandler(
            data = "https://stream.example/master.m3u8",
            pass = secretPass,
            encrypt = true
        )
        assertNotNull(encrypted)
        val decrypted = com.lagradost.cloudstream3.extractors.helper.AesHelper.cryptoAESHandler(
            data = encrypted!!,
            pass = secretPass,
            encrypt = false
        )
        assertEquals("https://stream.example/master.m3u8", decrypted)

        // 5. Progressive streaming emits the first playable stream immediately before slow mirrors finish
        val fastMirrorMs = java.util.concurrent.atomic.AtomicLong(0L)
        val fakeApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var name = "FastTest"
            override var mainUrl = "https://fast.example"
            override suspend fun loadLinks(
                data: String,
                isCasting: Boolean,
                subtitleCallback: (com.lagradost.cloudstream3.SubtitleFile) -> Unit,
                callback: (com.lagradost.cloudstream3.utils.ExtractorLink) -> Unit
            ): Boolean {
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = "DirectCDN",
                        name = "Direct 1080p",
                        url = "https://cdn.example.net/video.mp4",
                        referer = "https://example.net",
                        quality = com.lagradost.cloudstream3.utils.Qualities.P1080.value,
                        type = com.lagradost.cloudstream3.utils.ExtractorLinkType.VIDEO
                    )
                )
                kotlinx.coroutines.delay(2500L)
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = "SlowMirror",
                        name = "Mirror 720p",
                        url = "https://mirror.example.net/video720.m3u8",
                        referer = "https://example.net",
                        quality = com.lagradost.cloudstream3.utils.Qualities.P720.value,
                        type = com.lagradost.cloudstream3.utils.ExtractorLinkType.M3U8
                    )
                )
                return true
            }
        }
        val t0 = System.currentTimeMillis()
        val finalRes = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.streamAndExtractLinks(
            api = fakeApi,
            dataUrl = "https://fast.example/watch/1",
            pluginName = "FastTest",
            resolvedTitle = "Fast Test Movie",
            onPartialResult = { partial ->
                if (partial.streams.size == 1 && fastMirrorMs.get() == 0L) {
                    fastMirrorMs.set(System.currentTimeMillis() - t0)
                }
            }
        )
        assertTrue(finalRes.success)
        assertEquals(2, finalRes.streams.size)
        assertTrue("Expected immediate first-link emission < 1200ms, was ${fastMirrorMs.get()}ms", fastMirrorMs.get() in 1L..1200L)
    }

    @Test
    fun `CS3 universal matching, wildcard extractors, extensionless VIDEO links, and archive filtering work`() = runBlocking {
        // 1. Wildcard ExtractorApi mainUrl patterns like *.gdflix.* and vcloud.* must match subdomains/new TLDs
        val wildcardGd = object : com.lagradost.cloudstream3.utils.ExtractorApi() {
            override val name = "GdFlix2"
            override val mainUrl = "https://*.gdflix.*"
            override val requiresReferer = false
            override suspend fun getUrl(
                url: String,
                referer: String?,
                subtitleCallback: (com.lagradost.cloudstream3.SubtitleFile) -> Unit,
                callback: (com.lagradost.cloudstream3.utils.ExtractorLink) -> Unit
            ) {}
        }
        assertTrue(com.lagradost.cloudstream3.utils.apiMatchesUrl(wildcardGd, "https://new10.gdflix.io/file/5GlRs7fTEIXjSX5"))
        assertTrue(com.lagradost.cloudstream3.utils.apiMatchesUrl(wildcardGd, "https://gdflix.dad/file/xyz"))

        // 2. Release-tagged search headlines & single-word shows must match instead of throwing "no matching title found"
        val releaseResults = listOf(
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "Download Inception (2010) Dual Audio {Hindi-English} 480p 720p 1080p BluRay ESub [MoviesMod]",
                url = "https://example.test/inception",
                apiName = "Test",
                type = com.lagradost.cloudstream3.TvType.Movie
            ),
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "Inception documentary behind the scenes (2011)",
                url = "https://example.test/doc",
                apiName = "Test",
                type = com.lagradost.cloudstream3.TvType.Movie
            )
        )
        val pickedMovie = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.selectBestSearchResponse(
            releaseResults, "Inception", "movie", "2010"
        )
        assertEquals("https://example.test/inception", pickedMovie?.url)

        val singleWordShow = listOf(
            com.lagradost.cloudstream3.TvSeriesSearchResponse(
                name = "Wednesday (2022) Season 1-2 [Hindi-English] WEB-DL",
                url = "https://example.test/wednesday",
                apiName = "Test",
                type = com.lagradost.cloudstream3.TvType.TvSeries
            )
        )
        assertEquals(
            "https://example.test/wednesday",
            com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.selectBestSearchResponse(
                singleWordShow, "Wednesday", "tv", "2022"
            )?.url
        )

        // 3. Multiple Episode objects for same S/E (different qualities/hosts) & untagged name fallback are all preserved
        val eps = listOf(
            com.lagradost.cloudstream3.Episode(data = "https://h.test/s1e3-480", name = "S01E03 480p", season = null, episode = null),
            com.lagradost.cloudstream3.Episode(data = "https://h.test/s1e3-1080", season = 1, episode = 3),
            com.lagradost.cloudstream3.Episode(data = "https://h.test/s1e4", season = 1, episode = 4)
        )
        val pickedEps = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.pickMatchingEpisodes(eps, 1, 3)
        assertEquals(listOf("https://h.test/s1e3-480", "https://h.test/s1e3-1080"), pickedEps.map { it.data })

        // 4. Extensionless VIDEO streams & ?url= redirect wrappers survive, static Range is stripped, .mkv.zip is dropped
        val compatApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var name = "UniversalTest"
            override var mainUrl = "https://universal.example"
            override suspend fun loadLinks(
                data: String,
                isCasting: Boolean,
                subtitleCallback: (com.lagradost.cloudstream3.SubtitleFile) -> Unit,
                callback: (com.lagradost.cloudstream3.utils.ExtractorLink) -> Unit
            ): Boolean {
                // Wrapper URL + static Range header + extensionless CDN path
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = "DirectTokenCDN",
                        name = "1080p",
                        url = "https://fastdl-one.pages.dev/?url=https%3A%2F%2Fcdn.example.net%2Fdl%3Ftoken%3Dabc123",
                        referer = "https://universal.example/",
                        quality = com.lagradost.cloudstream3.utils.Qualities.P1080.value,
                        headers = mapOf("Range" to "bytes=0-", "Origin" to "https://universal.example"),
                        type = com.lagradost.cloudstream3.utils.ExtractorLinkType.VIDEO
                    )
                )
                // FAST CLOUD / ZIPDISK archive that must be rejected
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = "FastCloud",
                        name = "ZIPDISK",
                        url = "https://cloud-dl.example.workers.dev/hash/Inception.mkv.zip?bytes=500000",
                        referer = "",
                        quality = com.lagradost.cloudstream3.utils.Qualities.P720.value,
                        type = com.lagradost.cloudstream3.utils.ExtractorLinkType.VIDEO
                    )
                )
                return true
            }
        }
        val streamRes = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.streamAndExtractLinks(
            api = compatApi,
            dataUrls = listOf("https://universal.example/ep/1"),
            pluginName = "UniversalTest",
            resolvedTitle = "Test"
        )
        assertTrue(streamRes.success)
        assertEquals(1, streamRes.streams.size)
        assertEquals("https://cdn.example.net/dl?token=abc123", streamRes.streams.first().streamUrl)
        assertFalse(streamRes.streams.first().headers.keys.any { it.equals("range", ignoreCase = true) })
        assertEquals("https://universal.example", streamRes.streams.first().headers["Origin"])
    }

    @Test
    fun `SharedPluginCookieJar shares cookies across subdomains`() {
        val originUrl = "https://new10.gdflix.io/file/abc".toHttpUrl()
        val cookie = okhttp3.Cookie.Builder()
            .name("cf_clearance")
            .value("tok123")
            .domain("gdflix.io")
            .path("/")
            .build()
        com.lagradost.nicehttp.SharedPluginCookieJar.saveFromResponse(originUrl, listOf(cookie))
        val subCdnUrl = "https://cdn2.gdflix.io/stream/video.mkv".toHttpUrl()
        val loaded = com.lagradost.nicehttp.SharedPluginCookieJar.loadForRequest(subCdnUrl)
        assertTrue(loaded.any { it.name == "cf_clearance" && it.value == "tok123" })
    }

    @Test
    fun `FlixCloud and HLS audio selection defaults to single native sub audio instead of all or none`() {
        val flixCloudMaster = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="native",DEFAULT=NO,AUTOSELECT=YES,URI="https://cdn.example/native/index.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="english-2",LANGUAGE="en",DEFAULT=YES,AUTOSELECT=YES,URI="https://cdn.example/eng/index.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=3500000,RESOLUTION=1920x1080,AUDIO="audio"
            https://cdn.example/1080p/index.m3u8
        """.trimIndent()

        val (_, hlsAudios) = DownloadAudioInspector.parseHlsMasterContent(
            "https://enc-dec.app/api/parse-flixcloud?url=test",
            flixCloudMaster
        )
        assertEquals(2, hlsAudios.size)

        // Default single track for SUB picks "native" even when LANGUAGE is omitted and English is DEFAULT=YES
        val subPicked = DownloadAudioInspector.selectDefaultSingleHlsTrack(hlsAudios, "SUB")
        assertNotNull(subPicked)
        assertEquals("native", subPicked?.name)

        // Default single track for DUB picks "english-2"
        val dubPicked = DownloadAudioInspector.selectDefaultSingleHlsTrack(hlsAudios, "DUB")
        assertNotNull(dubPicked)
        assertEquals("english-2", dubPicked?.name)

        // Blank / Original / Default selects 1 single track, never null/All-Audio
        val origIdx = DownloadAudioInspector.selectBestSingleTrackIndex(
            hlsAudios.map { Triple(it.name, it.language, it.isDefault) },
            "Original"
        )
        assertNotNull(origIdx)

        // Only explicit MULTI or ALL_AUDIO returns null (signaling multi-track download)
        assertNull(
            DownloadAudioInspector.selectBestSingleTrackIndex(
                hlsAudios.map { Triple(it.name, it.language, it.isDefault) },
                DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN
            )
        )
        assertNull(
            DownloadAudioInspector.selectBestSingleTrackIndex(
                hlsAudios.map { Triple(it.name, it.language, it.isDefault) },
                "MULTI"
            )
        )
    }

    @Test
    fun `StorageManager update reminder snooze lasts exactly 24 hours and expires cleanly`() {
        val t0 = 1_700_000_000_000L
        assertFalse(com.nyyrox.aniverse.data.StorageManager.isUpdateSnoozeActive(0L, t0))
        assertTrue(com.nyyrox.aniverse.data.StorageManager.isUpdateSnoozeActive(t0, t0))
        assertTrue(com.nyyrox.aniverse.data.StorageManager.isUpdateSnoozeActive(t0, t0 + 12L * 3600L * 1000L))
        assertTrue(com.nyyrox.aniverse.data.StorageManager.isUpdateSnoozeActive(t0, t0 + com.nyyrox.aniverse.data.StorageManager.UPDATE_REMINDER_SNOOZE_DURATION_MS - 1L))
        assertFalse(com.nyyrox.aniverse.data.StorageManager.isUpdateSnoozeActive(t0, t0 + com.nyyrox.aniverse.data.StorageManager.UPDATE_REMINDER_SNOOZE_DURATION_MS))
        assertFalse(com.nyyrox.aniverse.data.StorageManager.isUpdateSnoozeActive(t0, t0 - 1000L))
    }

    @Test
    fun `AnimeStreamDownloader resume resource matching preserves partial files across token rotation and failed probes`() {
        val url1 = "https://cdn.example.com/media/ep01.mkv?id=42&token=abc111&expires=1700001000"
        val url2SameFile = "https://cdn.example.com/media/ep01.mkv?expires=1700009000&id=42&token=xyz999"
        val urlDifferentFile = "https://cdn.example.com/media/ep02.mkv?id=43&token=xyz999"

        assertEquals(
            com.nyyrox.aniverse.data.download.AnimeStreamDownloader.normalizedResourceKey(url1),
            com.nyyrox.aniverse.data.download.AnimeStreamDownloader.normalizedResourceKey(url2SameFile)
        )
        assertTrue(
            com.nyyrox.aniverse.data.download.AnimeStreamDownloader.isSameSavedResource(
                url = url2SameFile,
                savedUrl = url1,
                serverEtag = "",
                savedEtag = "",
                totalBytes = -1L,
                savedTotalBytes = 500_000_000L,
                probeSucceeded = true
            )
        )
        assertTrue(
            com.nyyrox.aniverse.data.download.AnimeStreamDownloader.isSameSavedResource(
                url = urlDifferentFile,
                savedUrl = url1,
                serverEtag = "",
                savedEtag = "",
                totalBytes = -1L,
                savedTotalBytes = 500_000_000L,
                probeSucceeded = false
            )
        )
        assertFalse(
            com.nyyrox.aniverse.data.download.AnimeStreamDownloader.isSameSavedResource(
                url = urlDifferentFile,
                savedUrl = url1,
                serverEtag = "\"v2\"",
                savedEtag = "\"v1\"",
                totalBytes = 600_000_000L,
                savedTotalBytes = 500_000_000L,
                probeSucceeded = true
            )
        )

        assertEquals(1_048_576L, com.nyyrox.aniverse.data.download.AnimeStreamDownloader.parseContentRangeStart("bytes 1048576-2097151/2097152"))
        assertNull(com.nyyrox.aniverse.data.download.AnimeStreamDownloader.parseContentRangeStart("bytes */2097152"))

        val tmpChunks = java.io.File.createTempFile("chunks_test_", ".json")
        try {
            tmpChunks.writeText("""[{"start":0,"cursor":500,"end":999},{"start":1000,"cursor":1250,"end":1999}]""")
            assertEquals(750L, com.nyyrox.aniverse.data.download.AnimeStreamDownloader.readChunkedProgressBytes(tmpChunks))
        } finally {
            tmpChunks.delete()
        }
    }

    @Test
    fun `urls config parser rejects Anivexa API metadata and normalizes Phisher domain keys`() {
        val anivexaPayload = """{"name":"Anivexa API 2.2.1","status":"ok","version":"2.2.1","endpoints":{"health":"/health"}}"""
        assertNull(CloudStreamLinkExtractor.parseNormalizedDomainMap(anivexaPayload))

        val repoParsed = ZenkaiPluginManager.parseHotSwappableManifestJson(anivexaPayload, "Zenkai Config Gateway Mirrors")
        assertTrue(repoParsed.ruleOverrides.isEmpty())

        val phisherDomains = """{"UHDMovies":"https://uhdmovies.ceo/","HDHUB4u":"https://new17.hdhub4u.cl/","vegamovies":"https://vegamovies.latino"}"""
        val normalized = CloudStreamLinkExtractor.parseNormalizedDomainMap(phisherDomains)
        assertNotNull(normalized)
        assertEquals("https://uhdmovies.ceo", normalized!!.optString("uhdmovies"))
        assertEquals("https://new17.hdhub4u.cl", normalized.optString("hdhub4u"))
        assertEquals("https://vegamovies.latino", normalized.optString("vegamovies"))
    }

    @Test
    fun `HubCloud search-recover params and resolution hits extract accurately`() {
        val sampleHtml = """
            <html><body><script>
            const Q_INITIAL = "Aavesham 2024";
            const FROM_AC_TOKEN = "tok_abc_123";
            </script></body></html>
        """.trimIndent()
        val params = CloudStreamLinkExtractor.parseHubCloudSearchRecoverParams(
            html = sampleHtml,
            targetUrl = "https://hubcloud.mov/drive/search-recover.php?from_ac=old&q=ignored"
        )
        assertNotNull(params)
        assertEquals("Aavesham 2024", params!!.first)
        assertEquals("tok_abc_123", params.second)

        val recoverJson = """
            {
              "hits": [
                {"file_name": "Aavesham.2024.480p.mkv", "url": "https://hubcloud.mov/drive/hit480"},
                {"file_name": "Aavesham.2024.1080p.mkv", "url": "https://hubcloud.mov/drive/hit1080"},
                {"file_name": "Self", "url": "https://hubcloud.mov/drive/search-recover.php?q=x"}
              ]
            }
        """.trimIndent()
        val matching1080 = CloudStreamLinkExtractor.parseHubCloudSearchRecoverHits(recoverJson, 1080)
        assertEquals(1, matching1080.size)
        assertEquals("https://hubcloud.mov/drive/hit1080", matching1080.first().url)
    }

    @Test
    fun `ExtractedVideoLink defaults isSeekable true and MoveNerds rejects mismatched movie titles`() {
        val defaultLink = com.nyyrox.aniverse.data.movie.ExtractedVideoLink(
            source = "CS3",
            label = "1080p",
            url = "https://cdn.example.com/movie.mkv",
            qualityLabel = "1080p",
            resolutionNum = 1080
        )
        assertTrue(defaultLink.isSeekable)

        val mismatchedJson = """
            {
              "success": true,
              "activeProvider": "vidrock",
              "title": "Mercy",
              "year": 2026,
              "streams": [
                {"url": "https://cdn.example.com/mercy.m3u8", "name": "VidRock", "quality": "1080p", "language": "English"}
              ]
            }
        """.trimIndent()
        assertTrue(
            CloudStreamMovieProviders.parseMoveNerdsResponseJson(
                rawJson = mismatchedJson,
                expectedTitle = "Aavesham",
                expectedYear = 2024,
                isTv = false
            ).isEmpty()
        )

        val validJson = """
            {
              "success": true,
              "title": "Aavesham",
              "year": 2024,
              "streams": [
                {"url": "https://cdn.example.com/aavesham.m3u8", "name": "Server1", "quality": "1080p", "language": "Malayalam"}
              ]
            }
        """.trimIndent()
        assertEquals(
            1,
            CloudStreamMovieProviders.parseMoveNerdsResponseJson(
                rawJson = validJson,
                expectedTitle = "Aavesham",
                expectedYear = 2024,
                isTv = false
            ).size
        )
    }

    @Test
    fun `CS3 search matcher distinguishes sequel numbers and matches compound titles`() {
        val duneCandidates = listOf(
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "Dune (2021)",
                url = "https://example.com/dune-1",
                apiName = "TestProvider",
                year = 2021
            ),
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "Dune: Part 2 (2024)",
                url = "https://example.com/dune-2",
                apiName = "TestProvider",
                year = 2024
            )
        )
        val rankedSequel = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.selectRankedSearchResponses(
            results = duneCandidates,
            targetTitle = "Dune: Part Two",
            targetType = "movie",
            targetYear = "2024"
        )
        assertEquals("https://example.com/dune-2", rankedSequel.firstOrNull()?.url)

        val compoundCandidates = listOf(
            com.lagradost.cloudstream3.MovieSearchResponse(
                name = "Spiderman (2002)",
                url = "https://example.com/spiderman-2002",
                apiName = "TestProvider",
                year = 2002
            )
        )
        val rankedCompound = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.selectRankedSearchResponses(
            results = compoundCandidates,
            targetTitle = "Spider-Man",
            targetType = "movie",
            targetYear = "2002"
        )
        assertEquals(1, rankedCompound.size)
    }

    @Test
    fun `ZenkaiPluginManager parses cloudstream repo metadata shortcodes sizes and languages`() {
        val (hiFlag, hiLabel) = ZenkaiPluginManager.languageDisplay("hi")
        assertTrue(hiFlag.isNotBlank())
        assertEquals("Hindi", hiLabel)
        assertEquals("English", ZenkaiPluginManager.languageDisplay("en").second)

        assertEquals("123 kB", ZenkaiPluginManager.formatFileSizeCompact(126_000L))
        assertEquals("1.5 MB", ZenkaiPluginManager.formatFileSizeCompact(1_572_864L))
        assertEquals("", ZenkaiPluginManager.formatFileSizeCompact(0L))

        val phisherResolved = ZenkaiPluginManager.resolveRepoShortcodeOrUrl("phisher")
        assertTrue(phisherResolved.contains("phisher98", ignoreCase = true))
        val csxResolved = ZenkaiPluginManager.resolveRepoShortcodeOrUrl("csx")
        assertTrue(csxResolved.startsWith("https://"))

        val samplePluginsJson = """
            [
              {
                "name": "AllMovieLand",
                "internalName": "AllMovieLand",
                "url": "https://cdn.example.com/AllMovieLand.cs3",
                "version": 25,
                "language": "hi",
                "fileSize": 126000,
                "repositoryUrl": "https://github.com/phisher98/cloudstream-extensions-phisher",
                "authors": ["phisher98"],
                "tvTypes": ["Movie", "TvSeries"],
                "status": 1,
                "description": "Indian MultiLanguage Provider"
              }
            ]
        """.trimIndent()
        val parsed = ZenkaiPluginManager.parseCloudStreamPluginsRepoJson(
            rawJson = samplePluginsJson,
            repoName = "phisher",
            repoUrl = phisherResolved
        )
        assertEquals(1, parsed.size)
        val entry = parsed.first()
        assertEquals(126_000L, entry.fileSizeBytes)
        assertEquals("https://github.com/phisher98/cloudstream-extensions-phisher", entry.repositoryUrl)
        assertEquals("hi", entry.lang)
        assertEquals(25, entry.version)
    }

    @Test
    fun `ExtensionBrowseRepository registers launch tokens produces negative synthetic ids and collects filters`() {
        val item = com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
            serverId = "ext_anikoto",
            pluginName = "AniKoto",
            title = "Naruto",
            url = "https://anikoto.example/naruto",
            type = "anime"
        )
        val token = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.registerLaunchRequest(
            item = item,
            season = 1,
            episode = 12,
            audio = "Sub",
            episodeDataUrl = "https://anikoto.example/ep12"
        )
        val restored = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(token)
        assertNotNull(restored)
        assertEquals("Naruto", restored?.item?.title)
        assertEquals("ext_anikoto", restored?.item?.serverId)
        assertEquals(12, restored?.episode)
        assertEquals("Sub", restored?.audio)
        assertEquals("https://anikoto.example/ep12", restored?.episodeDataUrl)

        val syntheticId1 = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.stableSyntheticMovieId(
            serverId = "ext_anikoto",
            itemUrl = "https://anikoto.example/naruto",
            title = "Naruto"
        )
        val syntheticId2 = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.stableSyntheticMovieId(
            serverId = "ext_anikoto",
            itemUrl = "https://anikoto.example/naruto",
            title = "Naruto"
        )
        assertTrue(syntheticId1 < 0)
        assertEquals(syntheticId1, syntheticId2)

        val categories = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.availableCategoryFilters(
            listOf(
                com.nyyrox.aniverse.data.movie.ExtensionSourceInfo(
                    serverId = "ext_1",
                    name = "Ext1",
                    iconUrl = "",
                    kindLabel = "CloudStream",
                    langCode = "en",
                    supportedCategories = listOf("Anime", "Movies"),
                    isInstalledExternal = true,
                    isCs3 = true,
                    isStremio = false,
                    supportsMainPageBrowse = true
                ),
                com.nyyrox.aniverse.data.movie.ExtensionSourceInfo(
                    serverId = "ext_2",
                    name = "Ext2",
                    iconUrl = "",
                    kindLabel = "Stremio",
                    langCode = "hi",
                    supportedCategories = listOf("TV Series", "Movies"),
                    isInstalledExternal = true,
                    isCs3 = false,
                    isStremio = true,
                    supportsMainPageBrowse = true
                )
            )
        )
        assertTrue(categories.contains("Anime"))
        assertTrue(categories.contains("Movies"))
        assertTrue(categories.contains("TV Series"))
    }

    @Test
    fun `ExtensionBrowseRepository buildLockedServerOption stays pinned to originating extension`() {
        val req = com.nyyrox.aniverse.data.movie.ExtensionLaunchRequest(
            token = "ext_lock_test",
            item = com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
                serverId = "cs3_anikoto",
                pluginName = "AniKoto",
                title = "Naruto",
                url = "https://anikoto.example/naruto",
                type = "anime"
            )
        )
        val locked = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.buildLockedServerOption(req)
        assertEquals("cs3_anikoto", locked.id)
        assertEquals("AniKoto", locked.label)
        assertTrue(locked.isDirect)

        val animeOnlyPlugin = com.nyyrox.aniverse.data.config.InstalledExtensionPlugin(
            id = "anikoto",
            name = "AniKoto",
            kind = com.nyyrox.aniverse.data.config.ExtensionKind.CS3_PLUGIN,
            types = listOf("anime")
        )
        assertTrue(animeOnlyPlugin.supportsMediaType("anime"))
        assertFalse(animeOnlyPlugin.supportsMediaType("movie"))
        assertTrue(animeOnlyPlugin.copy(types = listOf("live")).supportsMediaType("live"))
        assertTrue(animeOnlyPlugin.copy(types = listOf("torrent")).supportsMediaType("torrent"))
    }

    @Test
    fun `Extension types map Live Torrent Manga Novel strictly without built-in fallback`() {
        val mapped = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.mapTvTypesToZenkaiTypes(
            listOf("Anime", "AnimeMovie", "Movie", "TvSeries", "Live", "Torrent", "Manga", "Novel", "AsianDrama", "Cartoon")
        )
        assertTrue("anime" in mapped)
        assertTrue("movie" in mapped)
        assertTrue("series" in mapped)
        assertTrue("live" in mapped)
        assertTrue("torrent" in mapped)
        assertTrue("manga" in mapped)
        assertTrue("novel" in mapped)

        val defaultSources = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getActiveExtensionSources()
        assertFalse(defaultSources.any { !it.isInstalledExternal })

        val mangaMeta = com.nyyrox.aniverse.data.config.ZenkaiJsEngine.inferJsPluginMetadata(
            scriptCode = """
                // @name MangaTest
                async function popularManga(page) { return []; }
                async function getPageList(url) { return []; }
            """.trimIndent(),
            sourceUrl = "https://example.com/mangatest.js"
        )
        assertEquals(com.nyyrox.aniverse.data.config.ExtensionKind.JS_MANGA_PLUGIN, mangaMeta.kind)
        assertTrue("manga" in mangaMeta.supportedTypes)
        val rawMangaId = "jsmanga:mangatest::https://example.com/series/one-piece"
        assertEquals(rawMangaId, com.nyyrox.aniverse.data.manga.MangaRepository.cleanWeebId(rawMangaId))
        assertEquals("mangatest" to "https://example.com/series/one-piece", com.nyyrox.aniverse.data.config.ZenkaiJsEngine.parsePrefixedMangaPath(rawMangaId))

        val stremioTorrentRaw = """
            {
              "streams": [
                {
                  "name": "Torrentio",
                  "title": "Sample.Movie.2024.1080p.mkv",
                  "infoHash": "0123456789abcdef0123456789abcdef01234567",
                  "sources": ["tracker:udp://tracker.opentrackr.org:1337/announce"]
                }
              ]
            }
        """.trimIndent()
        val parsedTorrents = com.nyyrox.aniverse.data.movie.StremioAddonAdapter.parseStreamsResponseDetailed(stremioTorrentRaw, "Torrentio", "Sample Movie")
        assertEquals(1, parsedTorrents.torrentInfoHashCount)
        assertTrue(parsedTorrents.torrentUris.firstOrNull()?.startsWith("magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567") == true)
    }

    @Test
    fun `CloudStreamLinkExtractor recognizes HydraX NeoCDN VidSrc and modern hosters`() {
        val hosts = listOf(
            "https://hydrax.net/watch?v=abc123",
            "https://abysscdn.com/?v=xyz789",
            "https://iamcdn.net/embed/test",
            "https://neocdn.xyz/v/12345",
            "https://vidsrc.to/embed/movie/123",
            "https://cloudnestra.com/rcp/abc",
            "https://filelions.to/f/abc",
            "https://byse.sx/e/abc",
            "https://vidara.so/e/abc",
            "https://ok.ru/videoembed/12345",
            "https://megacloud.tv/embed-2/e-1/abc",
            "https://rpmshare.com/#abc"
        )
        hosts.forEach { u ->
            assertTrue("Expected canHandleUrl true for $u", CloudStreamLinkExtractor.canHandleUrl(u.lowercase()))
        }
    }

    @Test
    fun `CS3 streamAndExtractLinks wires getVideoInterceptor and Live HLS proxy flags`() = runBlocking {
        val customInterceptor = okhttp3.Interceptor { chain -> chain.proceed(chain.request()) }
        val dummyLiveApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var name = "LiveTest"
            override var mainUrl = "https://livetest.example"
            override val supportedTypes = setOf(com.lagradost.cloudstream3.TvType.Live)

            override fun getVideoInterceptor(extractorLink: com.lagradost.cloudstream3.utils.ExtractorLink): okhttp3.Interceptor =
                customInterceptor

            override suspend fun loadLinks(
                data: String,
                isCasting: Boolean,
                subtitleCallback: (com.lagradost.cloudstream3.SubtitleFile) -> Unit,
                callback: (com.lagradost.cloudstream3.utils.ExtractorLink) -> Unit
            ): Boolean {
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = name,
                        name = "Live Feed 1080p",
                        url = "https://cdn.example.com/live/stream.m3u8",
                        referer = "https://livetest.example/",
                        quality = com.lagradost.cloudstream3.utils.Qualities.P1080.value,
                        type = com.lagradost.cloudstream3.utils.ExtractorLinkType.M3U8
                    )
                )
                return true
            }
        }
        val result = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.streamAndExtractLinks(
            api = dummyLiveApi,
            dataUrls = listOf("https://livetest.example/match/1"),
            pluginName = "LiveTest",
            resolvedTitle = "Live Match",
            isLive = true
        )
        assertTrue(result.success)
        assertTrue(result.isLive)
        assertEquals(1, result.streams.size)
        val st = result.streams.first()
        assertEquals("hls", st.format)
        assertTrue(st.useProxy)
        assertFalse(st.isSeekable)
        assertTrue(st.headers.containsKey("X-Cs3-Int"))
        assertEquals("1", st.headers["X-Cs3-Stream"])
    }

    @Test
    fun `StreamProxyServer rewriteM3u8Playlist separates segment vs playlist lines`() {
        val raw = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1280000
            variant/720p/playlist
            #EXTINF:4.0,
            segment_001.jpg
            #EXTINF:4.0,
            segment_002
        """.trimIndent()
        val rewritten = com.nyyrox.aniverse.player.StreamProxyServer.rewriteM3u8Playlist(
            rawText = raw,
            baseUrl = java.net.URL("https://cdn.example.com/master/index.m3u8"),
            proxyBaseOrigin = "http://127.0.0.1:8765",
            headersJson = "",
            castMode = false
        )
        val lines = rewritten.lines()
        val variantLine = lines.first { it.contains("variant") }
        val segLine1 = lines.first { it.contains("segment_001.jpg") }
        val segLine2 = lines.first { it.contains("segment_002") }
        assertTrue(variantLine.contains("&is_hls=1"))
        assertFalse(variantLine.contains("&is_segment=1"))
        assertTrue(segLine1.contains("&is_hls=1"))
        assertTrue(segLine1.contains("&is_segment=1"))
        assertTrue(segLine2.contains("&is_hls=1"))
        assertTrue(segLine2.contains("&is_segment=1"))
    }

    @Test
    fun `MainAPI fixUrlNull preserves JSON arrays, objects, and stream schemes while fixing relative paths`() {
        val dummyApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var mainUrl = "https://www.animedubhindi.link"
            override var name = "Animedubhindi"
        }
        val jsonArr = """[{"name":"HubCloud [720p]","url":"https://hubcloud.foo/drive/abc"}]"""
        val jsonObj = """ { "title": "Channel 1", "url": "https://iptv.foo/live.mpd" } """
        val magnet = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567"
        val rtsp = "rtsp://live.example.com:554/stream"

        assertEquals(jsonArr, dummyApi.fixUrlNull(jsonArr))
        assertEquals(jsonObj.trim(), dummyApi.fixUrlNull(jsonObj))
        assertEquals(magnet, dummyApi.fixUrlNull(magnet))
        assertEquals(rtsp, dummyApi.fixUrlNull(rtsp))
        assertEquals("https://www.animedubhindi.link/episode/1", dummyApi.fixUrlNull("/episode/1"))
        assertEquals("https://cdn.example.com/v.mp4", dummyApi.fixUrlNull("//cdn.example.com/v.mp4"))
    }

    @Test
    fun `MainAPI newEpisode with serialized JSON array preserves raw JSON for loadLinks parsing`() {
        val dummyApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var mainUrl = "https://www.animedubhindi.link"
            override var name = "Animedubhindi"
        }
        val links = listOf(
            mapOf("name" to "HubCloud [Pixeldrain]", "url" to "https://hubcloud.foo/drive/xyz123"),
            mapOf("name" to "GDFlix", "url" to "https://gdflix.foo/file/abc456")
        )
        val serialized = com.lagradost.cloudstream3.utils.AppUtils.toJson(links)
        val ep = dummyApi.newEpisode(serialized) {
            this.name = "Episode 373"
            this.episode = 373
        }
        assertTrue("Episode data must stay raw JSON array, was: ${ep.data}", ep.data.startsWith("["))
        val parsed = com.lagradost.cloudstream3.utils.AppUtils.tryParseJson<List<Map<String, String>>>(ep.data)
        assertNotNull(parsed)
        assertEquals(2, parsed!!.size)
        assertEquals("https://hubcloud.foo/drive/xyz123", parsed[0]["url"])
    }

    @OptIn(kotlin.uuid.ExperimentalUuidApi::class)
    @Test
    fun `CloudStreamCs3Runtime preserves DrmExtractorLink ClearKey metadata and keeps DASH off local proxy`() = kotlinx.coroutines.runBlocking {
        val dummyIptvApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var mainUrl = "https://iptv.example.com"
            override var name = "IPTVPlayer"
            override val supportedTypes = setOf(com.lagradost.cloudstream3.TvType.Live)

            override suspend fun loadLinks(
                data: String,
                isCasting: Boolean,
                subtitleCallback: (com.lagradost.cloudstream3.SubtitleFile) -> Unit,
                callback: (com.lagradost.cloudstream3.utils.ExtractorLink) -> Unit
            ): Boolean {
                val drmLink = com.lagradost.cloudstream3.utils.newDrmExtractorLink(
                    source = name,
                    name = "Sports HD",
                    url = "https://cdn.iptv.example/live/manifest.mpd",
                    type = com.lagradost.cloudstream3.utils.INFER_TYPE,
                    uuid = java.util.UUID.randomUUID()
                ) {
                    quality = com.lagradost.cloudstream3.utils.Qualities.Unknown.value
                    kid = "00112233445566778899aabbccddeeff"
                    key = "ffeeddccbbaa99887766554433221100"
                    headers = mapOf("user-agent" to "CustomIPTV/2.0", "referer" to "https://iptv.example.com/")
                }
                callback(drmLink)
                return true
            }
        }
        val result = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.streamAndExtractLinks(
            api = dummyIptvApi,
            dataUrls = listOf("""{"title":"Sports HD","url":"https://cdn.iptv.example/live/manifest.mpd"}"""),
            pluginName = "IPTVPlayer",
            resolvedTitle = "Sports HD",
            isLive = true
        )
        assertTrue(result.success)
        assertTrue(result.isLive)
        val st = result.streams.first()
        assertEquals("dash", st.format)
        assertEquals("clearkey", st.drmScheme)
        assertEquals("00112233445566778899aabbccddeeff", st.drmKeyId)
        assertEquals("ffeeddccbbaa99887766554433221100", st.drmKey)
        assertFalse("DASH DRM manifests must not be proxied via 127.0.0.1", st.useProxy)
        assertFalse(st.isSeekable)
    }

    @Test
    fun `ZenkaiPlayerEngine buildClearKeyJwkJson encodes hex KID and Key to unpadded base64url`() {
        val jwk = com.nyyrox.aniverse.player.ZenkaiPlayerEngine.buildClearKeyJwkJson(
            kid = "00112233445566778899aabbccddeeff",
            key = "ffeeddccbbaa99887766554433221100"
        )
        assertTrue(jwk.contains(""""kty":"oct""""))
        assertTrue(jwk.contains(""""type":"temporary""""))
        assertTrue(jwk.contains(""""kid":"ABEiM0RVZneImaq7zN3u_w""""))
        assertTrue(jwk.contains(""""k":"_-7dzLuqmYh3ZlVEMyIRAA""""))
        assertFalse(jwk.contains("="))
    }

    @Test
    fun `CloudStreamLinkExtractor recognizes Animekhor and BasketballReplays host domains`() {
        listOf(
            "https://animekhor.p2pstream.vip/#abc123",
            "https://swhoi.com/e/xyz",
            "https://embedwish.com/e/xyz",
            "https://player.donghuaplanet.com/embed/12345",
            "https://player.donghuaworld.in/embed/67890",
            "https://filelions.live/v/abc",
            "https://vidhidevip.com/v/abc",
            "https://bysedikamoum.com/e/xyz",
            "https://f75s.com/e/xyz",
            "https://vidstack.io/#demo",
            "https://abysscdn.com/?v=test",
            "https://ok.ru/videoembed/123456"
        ).forEach { hostUrl ->
            assertTrue("Expected supported host: $hostUrl", com.nyyrox.aniverse.data.movie.CloudStreamLinkExtractor.canHandleUrl(hostUrl))
        }
    }

    @Test
    fun `CloudStreamLinkExtractor handles GoFile CDN bypass, GoFlix mirror parsing, and locker rejection`() {
        val cdnUrl = "https://store-eu-par-24.gofile.io/download/web/9911-uuid/Classroom.S04E01.mkv"
        assertFalse("GoFile direct CDN file should not route back to extractor", CloudStreamLinkExtractor.canHandleUrl(cdnUrl))
        assertTrue("GoFile folder URL should be extracted", CloudStreamLinkExtractor.canHandleUrl("https://gofile.io/d/cstH57fk"))

        val goflixHtml = """
            <div class="row">
              <div class="row">
                <a class="btn" href="https://gofile.io/d/cstH57fk" link="https://gofile.io/d/cstH57fk">Download</a>
              </div>
            </div>
        """.trimIndent()
        assertEquals(
            "https://gofile.io/d/cstH57fk",
            CloudStreamLinkExtractor.extractGoFileUrlFromMirrorHtml(goflixHtml, "https://goflix.sbs/en/mirror/123")
        )

        val linkAttrHtml = """<button data-link="https://gofile.io/d/AltCode99">GoFile</button>"""
        assertEquals(
            "https://gofile.io/d/AltCode99",
            CloudStreamLinkExtractor.extractGoFileUrlFromMirrorHtml(linkAttrHtml, "https://multiup.example/")
        )

        assertTrue(CloudStreamLinkExtractor.isNonVideoLockerUrl("https://transfer.it/t/DYLQPCg1WTBK"))
        assertTrue(CloudStreamLinkExtractor.isNonVideoLockerUrl("https://new10.gdflix.io/login"))
        assertFalse(CloudStreamLinkExtractor.isNonVideoLockerUrl("https://pub-1234.r2.dev/video.mkv"))
    }

    @Test
    fun `CloudStreamCs3Runtime serves GoFile CDN MKV directly without proxy and rejects locker links`() = runBlocking {
        val dummyApi = object : com.lagradost.cloudstream3.MainAPI() {
            override var name = "Animedubhindi"
            override var mainUrl = "https://adh.example.com"
            override suspend fun loadLinks(
                data: String,
                isCasting: Boolean,
                subtitleCallback: (com.lagradost.cloudstream3.SubtitleFile) -> Unit,
                callback: (com.lagradost.cloudstream3.utils.ExtractorLink) -> Unit
            ): Boolean {
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = "GoFile",
                        name = "GoFile 1080p",
                        url = "https://store-eu-par-24.gofile.io/download/web/abc/ep1.mkv",
                        referer = "https://gofile.io/",
                        quality = 1080,
                        headers = mapOf("Cookie" to "accountToken=tok123", "Referer" to "https://gofile.io/")
                    )
                )
                callback(
                    com.lagradost.cloudstream3.utils.ExtractorLink(
                        source = "GDFlix",
                        name = "GDFlix Direct",
                        url = "https://transfer.it/t/DYLQPCg1WTBK",
                        referer = "https://new10.gdflix.io/",
                        quality = 1080
                    )
                )
                return true
            }
        }
        val res = com.nyyrox.aniverse.data.config.CloudStreamCs3Runtime.streamAndExtractLinks(
            api = dummyApi,
            dataUrls = listOf("https://adh.example.com/ep/1"),
            pluginName = "Animedubhindi",
            resolvedTitle = "Classroom of the Elite S4",
            isLive = false
        )
        assertTrue(res.success)
        assertEquals(1, res.streams.size)
        val stream = res.streams.first()
        assertEquals("https://store-eu-par-24.gofile.io/download/web/abc/ep1.mkv", stream.streamUrl)
        assertFalse("GoFile direct progressive MKV must stream directly via OkHttpDataSource", stream.useProxy)
        assertTrue(stream.isSeekable)
    }

    @Test
    fun `ExtensionBrowseRepository filterItemsByCategories keeps specialty extension results on generic types`() {
        val animePluginMovieTypedItems = listOf(
            com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
                serverId = "adh",
                pluginName = "Animedubhindi",
                title = "Classroom of the Elite S4",
                url = "https://adh.example/cote-s4",
                type = "tv"
            )
        )
        val filteredAnime = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.filterItemsByCategories(
            items = animePluginMovieTypedItems,
            categories = setOf("Anime"),
            sourceSupportedCategories = listOf("Anime", "Movies")
        )
        assertEquals(1, filteredAnime.size)

        val livePluginItems = listOf(
            com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
                serverId = "damitv",
                pluginName = "Dami TV",
                title = "The Simpsons Live",
                url = "https://dami.example/simpsons",
                type = "movie"
            )
        )
        val filteredLive = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.filterItemsByCategories(
            items = livePluginItems,
            categories = setOf("Live TV"),
            sourceSupportedCategories = listOf("Live TV")
        )
        assertEquals(1, filteredLive.size)

        val mixedStremio = listOf(
            com.nyyrox.aniverse.data.movie.ExtensionCatalogItem("str", "Cinemeta", "Film A", "u1", type = "movie"),
            com.nyyrox.aniverse.data.movie.ExtensionCatalogItem("str", "Cinemeta", "Series B", "u2", type = "tv")
        )
        val strictMovies = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.filterItemsByCategories(
            items = mixedStremio,
            categories = setOf("Movies"),
            sourceSupportedCategories = listOf("Movies", "TV Series")
        )
        assertEquals(listOf("u1"), strictMovies.map { it.url })
    }

    @Test
    fun `ZenkaiPluginManager curated recommender prioritizes user language region and needs`() {
        val hindiAnimeRecs = ZenkaiPluginManager.getRecommendedRepos(
            primaryLang = "hi",
            secondaryLang = "en",
            countryCode = "IN",
            interests = setOf("Anime", "Movies", "Torrents")
        )
        assertTrue(hindiAnimeRecs.isNotEmpty())
        val top3Ids = hindiAnimeRecs.take(4).map { it.id }.toSet()
        assertTrue("Hindi/India should include Phisher or CSX in top recommendations", "curated_phisher" in top3Ids || "curated_csx" in top3Ids)
        assertTrue(hindiAnimeRecs.all { it.url.startsWith("https://") })

        val animeOnlyRecs = ZenkaiPluginManager.getRecommendedRepos(
            primaryLang = "ja",
            secondaryLang = "en",
            countryCode = "JP",
            interests = setOf("Anime")
        )
        assertTrue(animeOnlyRecs.any { "Anime" in it.categories })
    }

    @Test
    fun `ZenkaiPluginManager shortcode resolver and community repo directory parser work`() {
        assertEquals(
            ZenkaiPluginManager.PHISHER_RAW_REPO_JSON,
            ZenkaiPluginManager.resolveRepoShortcodeOrUrl("phisher")
        )
        assertEquals(
            "https://cdn.jsdelivr.net/gh/self-similarity/MegaRepo@builds/repo.json",
            ZenkaiPluginManager.resolveRepoShortcodeOrUrl("megarepo")
        )
        assertEquals(
            "https://torrentio.strem.fun/manifest.json",
            ZenkaiPluginManager.resolveRepoShortcodeOrUrl("torrentio")
        )
        assertEquals(
            "https://anime-kitsu.strem.fun/manifest.json",
            ZenkaiPluginManager.resolveRepoShortcodeOrUrl("kitsu")
        )

        val sampleDb = """
            [
              {"url":"https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/repo.json","verified":true},
              "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json",
              {"url":"https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/builds/repo.json","verified":true},
              "not-a-valid-url"
            ]
        """.trimIndent()
        val parsed = ZenkaiPluginManager.parseCommunityReposDbJson(sampleDb)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].verified)
        assertEquals("cloudstream-extensions-phisher (phisher98)", parsed[0].name)
        assertFalse(parsed[1].verified)
    }

    @Test
    fun `Zenka error expression classifier separates offline vs 404 errors`() {
        assertEquals(
            com.nyyrox.aniverse.ui.components.ZenkaExpression.NO_INTERNET,
            com.nyyrox.aniverse.ui.components.classifyZenkaErrorExpression("Unable to resolve host \"api.themoviedb.org\"")
        )
        assertEquals(
            com.nyyrox.aniverse.ui.components.ZenkaExpression.NO_INTERNET,
            com.nyyrox.aniverse.ui.components.classifyZenkaErrorExpression("SocketTimeoutException: timed out")
        )
        assertEquals(
            com.nyyrox.aniverse.ui.components.ZenkaExpression.ERROR_404,
            com.nyyrox.aniverse.ui.components.classifyZenkaErrorExpression("HTTP 404 Not Found")
        )
        assertEquals(
            com.nyyrox.aniverse.ui.components.ZenkaExpression.ERROR_404,
            com.nyyrox.aniverse.ui.components.classifyZenkaErrorExpression("No active stream sources returned")
        )
    }

    @Test
    fun `custom dual-color theme settings propagate primary secondary and contrast ink`() {
        val presetSettings = com.nyyrox.aniverse.ui.theme.ThemeSettings(
            theme = com.nyyrox.aniverse.ui.theme.AnimeTheme.GOJO_LIMITLESS,
            useCustomColors = false
        )
        assertEquals(
            com.nyyrox.aniverse.ui.theme.AnimeTheme.GOJO_LIMITLESS.previewPrimary,
            presetSettings.activePrimary
        )
        val presetColors = com.nyyrox.aniverse.ui.theme.appColorsFor(presetSettings, dark = true)
        assertEquals(presetSettings.activePrimary, presetColors.brand)
        assertEquals(presetSettings.activeSecondary, presetColors.brandSecondary)

        val customSettings = com.nyyrox.aniverse.ui.theme.ThemeSettings(
            useCustomColors = true,
            customPrimaryArgb = 0xFF14B8A6L,
            customSecondaryArgb = 0xFFF472B6L
        )
        val customAppColors = com.nyyrox.aniverse.ui.theme.appColorsFor(customSettings, dark = true)
        val customLegacy = com.nyyrox.aniverse.ui.theme.getThemeColors(customSettings, dark = true)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF14B8A6L), customAppColors.brand)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFF472B6L), customAppColors.brandSecondary)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF14B8A6L), customLegacy.primary)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFF472B6L), customLegacy.secondary)

        assertEquals(
            androidx.compose.ui.graphics.Color(0xFF0A0C12),
            com.nyyrox.aniverse.ui.components.contrastOnAccent(androidx.compose.ui.graphics.Color(0xFFE2E8F0L))
        )
        assertEquals(
            androidx.compose.ui.graphics.Color.White,
            com.nyyrox.aniverse.ui.components.contrastOnAccent(androidx.compose.ui.graphics.Color(0xFFFF1E27L))
        )
        assertEquals(
            com.nyyrox.aniverse.player.PlayerAccentColor.THEME_SYNC,
            com.nyyrox.aniverse.player.CinePlayerCustomizationSettings().accentColor
        )
    }

    @Test
    fun `MKV HLS MP4 multi-audio defaults, duplicate quality disambiguation, and candidate pinning work accurately`() {
        val multiHlsMaster = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="Hindi",LANGUAGE="hi",DEFAULT=YES,AUTOSELECT=YES,URI="https://cdn.example/hi_aac/audio.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aac",NAME="English",LANGUAGE="en",DEFAULT=NO,AUTOSELECT=YES,URI="https://cdn.example/en_aac/audio.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="ec3",NAME="English",LANGUAGE="en",CHANNELS="6",DEFAULT=NO,AUTOSELECT=YES,URI="https://cdn.example/en_ec3/audio.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=4200000,RESOLUTION=1920x1080,AUDIO="aac"
            https://cdn.example/1080p/video.m3u8
        """.trimIndent()

        val (_, parsedAudios) = DownloadAudioInspector.parseHlsMasterContent(
            "https://cdn.example/master.m3u8",
            multiHlsMaster
        )
        assertEquals(3, parsedAudios.size)

        // Movies/Series & generic multi-audio HLS should default to keeping all tracks unless an explicit single track is requested
        assertTrue(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, null))
        assertTrue(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, "Original"))
        assertTrue(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, "Multi-Audio"))
        assertTrue(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, DownloadAudioInspector.HLS_ALL_AUDIO_TOKEN))
        assertFalse(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, "SUB"))
        assertFalse(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, "DUB"))
        assertFalse(DownloadAudioInspector.shouldDefaultToAllHlsAudio(parsedAudios, parsedAudios.first().id))

        // Colliding same-resolution MKV vs MP4 streams must honor expectsMultiAudio + preferredFormat + preferredHostTag
        val streamsSameTitle = listOf(
            MovieStream(
                quality = "1080p",
                resolutionNum = 1080,
                format = "mp4",
                size = 1_400_000_000L,
                downloadFileName = "Show.S01E01.1080p.Hindi.Single.mp4",
                streamUrl = "https://cdn.example/single.mp4",
                downloadUrl = "https://cdn.example/single.mp4"
            ),
            MovieStream(
                quality = "1080p",
                resolutionNum = 1080,
                format = "mkv",
                size = 2_400_000_000L,
                downloadFileName = "Show.S01E01.1080p.Multi-Audio.HubCloud.mkv",
                streamUrl = "https://hub.example/multi.mkv",
                downloadUrl = "https://hub.example/multi.mkv"
            )
        )
        val pickedMultiMkv = DownloadManager.matchBestStreamForQuality(
            streams = streamsSameTitle,
            requestedQuality = "1080p",
            expectsMultiAudio = true,
            preferredFormat = "mkv",
            preferredHostTag = "1080p · Multi-Audio HubCloud"
        )
        assertEquals("https://hub.example/multi.mkv", pickedMultiMkv?.streamUrl)

        val pickedSingleMp4 = DownloadManager.matchBestStreamForQuality(
            streams = streamsSameTitle.reversed(),
            requestedQuality = "1080p",
            expectsMultiAudio = false,
            preferredFormat = "mp4",
            preferredHostTag = null
        )
        assertEquals("https://cdn.example/single.mp4", pickedSingleMp4?.streamUrl)

        // Manual candidate JSON persistence round-trip
        val cand = com.nyyrox.aniverse.data.movie.MovieManualCandidate(
            id = "cand_multi_1",
            title = "Same Name Show [Multi Audio]",
            url = "https://ext.example/item/multi-version",
            year = 2024,
            type = "tv",
            posterUrl = "https://ext.example/p.jpg",
            sourceServerId = "moviesdrive",
            tmdbId = 12345,
            imdbId = "tt1234567"
        )
        val roundTrip = DownloadManager.jsonToCandidate(DownloadManager.candidateToJson(cand))
        assertEquals(cand, roundTrip)

        // Pinning a candidate inside an extension creates an isolated request token pointing to the new release URL
        val baseItem = com.nyyrox.aniverse.data.movie.ExtensionCatalogItem(
            serverId = "cs3_demo",
            pluginName = "Demo CS3",
            title = "Same Name Show",
            url = "https://ext.example/item/single-audio",
            type = "tv"
        )
        val baseToken = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.registerLaunchRequest(baseItem, season = 1, episode = 1)
        val baseReq = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(baseToken)!!
        val pinnedReq = com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.pinCandidateRequest(baseReq, cand, "tv")
        assertNotEquals(baseReq.token, pinnedReq.token)
        assertEquals("https://ext.example/item/multi-version", pinnedReq.item.url)
        assertEquals("https://ext.example/item/single-audio", com.nyyrox.aniverse.data.movie.ExtensionBrowseRepository.getLaunchRequest(baseToken)?.item?.url)
    }

    @Test
    fun `tablet fullscreen gestures allow horizontal seek across full width and never minimize on vertical drag`() {
        val tabletWidth = 2560f
        val slop = 30f

        // Thumb starting on left side, center, or right side swiping horizontally must always seek
        listOf(tabletWidth * 0.12f, tabletWidth * 0.50f, tabletWidth * 0.88f).forEach { startX ->
            val forward = PlayerGesturePlugin.decideDragGesture(
                startX = startX,
                deltaX = 95f,
                deltaYUp = 15f,
                containerWidthPx = tabletWidth,
                touchSlopPx = slop,
                isFullscreen = true,
                canCollapseToMiniPlayer = true,
                masterEnabled = true,
                volumeEnabled = true,
                brightnessEnabled = true,
                swipeSeekEnabled = true
            )
            assertTrue("Expected horizontal seek to lock at x=$startX", forward.locked)
            assertEquals(PlayerDragMode.HORIZONTAL_SEEK, forward.mode)

            val backward = PlayerGesturePlugin.decideDragGesture(
                startX = startX,
                deltaX = -110f,
                deltaYUp = -20f,
                containerWidthPx = tabletWidth,
                touchSlopPx = slop,
                isFullscreen = true,
                canCollapseToMiniPlayer = true,
                masterEnabled = true,
                volumeEnabled = true,
                brightnessEnabled = true,
                swipeSeekEnabled = true
            )
            assertTrue(backward.locked)
            assertEquals(PlayerDragMode.HORIZONTAL_SEEK, backward.mode)
        }

        // Fullscreen vertical swipes (both up AND down) split cleanly 50/50 between Brightness & Volume and NEVER collapse
        val leftDown = PlayerGesturePlugin.decideDragGesture(
            startX = tabletWidth * 0.35f,
            deltaX = 8f,
            deltaYUp = -85f,
            containerWidthPx = tabletWidth,
            touchSlopPx = slop,
            isFullscreen = true,
            canCollapseToMiniPlayer = true,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = true
        )
        assertEquals(PlayerDragMode.BRIGHTNESS, leftDown.mode)

        val rightDown = PlayerGesturePlugin.decideDragGesture(
            startX = tabletWidth * 0.65f,
            deltaX = -5f,
            deltaYUp = -90f,
            containerWidthPx = tabletWidth,
            touchSlopPx = slop,
            isFullscreen = true,
            canCollapseToMiniPlayer = true,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = true
        )
        assertEquals(PlayerDragMode.VOLUME, rightDown.mode)
    }

    @Test
    fun `inline and tablet split mode keep left brightness and right volume vertical swipes working without hijacking to minimize`() {
        val splitWidth = 1080f
        val slop = 28f

        // Left side down lowers brightness instead of minimizing
        val leftBrightDown = PlayerGesturePlugin.decideDragGesture(
            startX = splitWidth * 0.20f,
            deltaX = 4f,
            deltaYUp = -75f,
            containerWidthPx = splitWidth,
            touchSlopPx = slop,
            isFullscreen = false,
            canCollapseToMiniPlayer = true,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = true
        )
        assertEquals(PlayerDragMode.BRIGHTNESS, leftBrightDown.mode)

        // Right side down lowers volume instead of minimizing
        val rightVolDown = PlayerGesturePlugin.decideDragGesture(
            startX = splitWidth * 0.80f,
            deltaX = -6f,
            deltaYUp = -75f,
            containerWidthPx = splitWidth,
            touchSlopPx = slop,
            isFullscreen = false,
            canCollapseToMiniPlayer = true,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = true
        )
        assertEquals(PlayerDragMode.VOLUME, rightVolDown.mode)

        // Center downward swipe collapses cleanly to mini-player
        val centerCollapse = PlayerGesturePlugin.decideDragGesture(
            startX = splitWidth * 0.50f,
            deltaX = 5f,
            deltaYUp = -80f,
            containerWidthPx = splitWidth,
            touchSlopPx = slop,
            isFullscreen = false,
            canCollapseToMiniPlayer = true,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = true
        )
        assertEquals(PlayerDragMode.COLLAPSE_TO_MINI, centerCollapse.mode)

        // Horizontal swipe on side zones still triggers Swipe-to-Seek even in split mode
        val sideSeek = PlayerGesturePlugin.decideDragGesture(
            startX = splitWidth * 0.85f,
            deltaX = -85f,
            deltaYUp = 10f,
            containerWidthPx = splitWidth,
            touchSlopPx = slop,
            isFullscreen = false,
            canCollapseToMiniPlayer = true,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = true
        )
        assertEquals(PlayerDragMode.HORIZONTAL_SEEK, sideSeek.mode)

        // Turning off swipeSeekEnabled stops horizontal drags from mutating volume/brightness accidentally
        val disabledSeek = PlayerGesturePlugin.decideDragGesture(
            startX = splitWidth * 0.85f,
            deltaX = -85f,
            deltaYUp = 10f,
            containerWidthPx = splitWidth,
            touchSlopPx = slop,
            isFullscreen = true,
            canCollapseToMiniPlayer = false,
            masterEnabled = true,
            volumeEnabled = true,
            brightnessEnabled = true,
            swipeSeekEnabled = false
        )
        assertTrue(disabledSeek.locked)
        assertEquals(PlayerDragMode.NONE, disabledSeek.mode)

        // Double tap zones on tablet split/fullscreen
        assertEquals(PlayerDoubleTapZone.LEFT, PlayerGesturePlugin.classifyDoubleTapZone(400f, 1000f))
        assertEquals(PlayerDoubleTapZone.CENTER, PlayerGesturePlugin.classifyDoubleTapZone(500f, 1000f))
        assertEquals(PlayerDoubleTapZone.RIGHT, PlayerGesturePlugin.classifyDoubleTapZone(600f, 1000f))
    }

    @Test
    fun `unwrapRedirectWrapperUrl preserves MoveNerds HLS proxy URLs while unwrapping file locker wrappers`() {
        val proxyUrl = "https://api.movenerds.space/api/proxy/master.m3u8?url=https%3A%2F%2Fimg1.hscow.com%2Fhls_mps%2Findex.m3u8&headers=%7B%22Referer%22%3A%22https%3A%2F%2Fvidrock.net%2F%22%7D&exp=1796685065&sig=abc123"
        assertEquals(proxyUrl, CloudStreamLinkExtractor.unwrapRedirectWrapperUrl(proxyUrl))

        val wrappedFile = "https://video-seed.pro/?url=https%3A%2F%2Fcdn.example.com%2Fvideo.mkv"
        assertEquals("https://cdn.example.com/video.mkv", CloudStreamLinkExtractor.unwrapRedirectWrapperUrl(wrappedFile))
    }

    @Test
    fun `MovieBox extractTokenFromResponseHeaders parses x-user JSON and set-cookie fallback`() {
        val fromXUser = MovieBoxResolver.extractTokenFromResponseHeaders(
            mapOf("x-user" to listOf("""{"token":"jwt_header_123","userId":"42"}"""))
        )
        assertEquals("jwt_header_123", fromXUser)

        val fromCookie = MovieBoxResolver.extractTokenFromResponseHeaders(
            mapOf("set-cookie" to listOf("foo=bar; Path=/", "token=jwt_cookie_456; Path=/; HttpOnly"))
        )
        assertEquals("jwt_cookie_456", fromCookie)
    }

    @Test
    fun `parseVidLinkResponseJson strips forbidden Referer on bcdn hakunaymatata and keeps Referer for bcdnxw`() {
        val rawJson = """
            {
              "stream": {
                "qualities": {
                  "1080": {
                    "url": "https://bcdn.hakunaymatata.com/resource/h265/ep1.mp4",
                    "type": "mp4",
                    "headers": {}
                  },
                  "720": {
                    "url": "https://bcdnxw.hakunaymatata.com/resource/h265/ep1.mp4",
                    "type": "mp4",
                    "headers": {}
                  },
                  "480": {
                    "url": "https://cdn.example.net/master.m3u8",
                    "type": "hls",
                    "headers": {}
                  }
                }
              }
            }
        """.trimIndent()
        val (links, _) = CloudStreamMovieProviders.parseVidLinkResponseJson(rawJson)
        val nativeBcdn = links.first { it.url.contains("bcdn.hakunaymatata.com") }
        assertNull(nativeBcdn.headers["Referer"])
        assertNull(nativeBcdn.headers["Origin"])
        assertEquals("ExoPlayerLib/2.19.1", nativeBcdn.headers["User-Agent"])

        val webBcdnxw = links.first { it.url.contains("bcdnxw.hakunaymatata.com") }
        assertEquals("https://123moviesfree.club/", webBcdnxw.headers["Referer"])

        val hlsOther = links.first { it.url.contains("cdn.example.net") }
        assertEquals("https://filmboom.top/", hlsOther.headers["Referer"])
    }

    @Test
    fun `parseEncDecStageJson handles two-stage VidFast and VidCore payloads cleanly`() {
        val s1Json = """{"status":200,"result":{"stage1":"https://vidfast.vc/p/muh/abc","token":"csrf_1"}}"""
        val s1 = CloudStreamMovieProviders.parseEncDecStageJson(s1Json)
        assertNotNull(s1)
        assertEquals("https://vidfast.vc/p/muh/abc", s1?.stage1Url)
        assertEquals("csrf_1", s1?.csrfToken)

        val s2Json = """{"status":200,"result":{"servers":"https://vidcore.io/s","stream":"https://vidcore.io/st","token":"csrf_2"}}"""
        val s2 = CloudStreamMovieProviders.parseEncDecStageJson(s2Json)
        assertNotNull(s2)
        assertEquals("https://vidcore.io/s", s2?.serversUrl)
        assertEquals("https://vidcore.io/st", s2?.streamBaseUrl)
        assertEquals("csrf_2", s2?.csrfToken)
    }

    @Test
    fun `thenaukriadda cookie step and driveseed redirect helpers parse real TV redirect chain`() {
        val step3Html = """
            <script>
            bg.setAttribute('href',"https:\/\/en.thenaukriadda.in\/?lp_go=lp-6b16e874c02df");
            sc("lp-6b16e874c02df","eJwNz91u\/test",60);
            </script>
        """.trimIndent()
        val parsedGo = CloudStreamLinkExtractor.parseThenaukriaddaGoCookieUrl(step3Html)
        assertNotNull(parsedGo)
        assertEquals("https://en.thenaukriadda.in/?lp_go=lp-6b16e874c02df", parsedGo?.first)
        assertEquals("lp-6b16e874c02df" to "eJwNz91u/test", parsedGo?.second)

        val step4Html = """<script>setTimeout(function(){window.location.replace("https:\/\/driveseed.org\/r?key=abc&id=xyz");},350);</script>"""
        assertEquals(
            "https://driveseed.org/r?key=abc&id=xyz",
            CloudStreamLinkExtractor.parseDriveSeedRedirectPath(step4Html)
        )
    }

    @Test
    fun `MoviesDrive zip exclusion and TV title matching handle Business Proposal patterns`() {
        assertTrue(
            CloudStreamMovieProviders.isMoviesDriveZipOnlyLabel(
                anchorText = "720p ZIP [5GB]",
                fullEntryText = "A Business Proposal [Season 1] Single Episodes 720p [5GB] 720p ZIP [5GB]",
                href = "https://mdrive.lol/archives/123"
            )
        )
        assertFalse(
            CloudStreamMovieProviders.isMoviesDriveZipOnlyLabel(
                anchorText = "720p",
                fullEntryText = "Ep1– 720p",
                href = "https://graph.moviesdrives-com.workers.dev/Download-A-Business-Proposal-2022-Season1Episode1-720p-430MB"
            )
        )
        assertTrue(
            CloudStreamMovieProviders.titlesLooselyMatch(
                candidateTitle = "Download Netflix K-Drama A Business Proposal (2022) Season 1 Hindi-Korean 720p",
                queryTitle = "Business Proposal",
                targetYear = 2022,
                isTv = true
            )
        )
        assertFalse(
            CloudStreamMovieProviders.titlesLooselyMatch(
                candidateTitle = "The Prosecutor's Proposal (2026) WEB-DL",
                queryTitle = "Business Proposal",
                targetYear = 2022,
                isTv = true
            )
        )
    }

    @Test
    fun `MovieBox dub extraction parses curly, square, and short codes accurately`() {
        assertEquals(listOf("Hindi"), MovieBoxResolver.extractMovieBoxDubLabels("Business Proposal {hindi}"))
        assertEquals(listOf("English"), MovieBoxResolver.extractMovieBoxDubLabels("Business Proposal [eng]"))
        assertEquals(listOf("Hindi", "English"), MovieBoxResolver.extractMovieBoxDubLabels("[HD] Business Proposal (2022) {Hindi} [Eng]"))
        assertEquals(listOf("Hindi", "English"), MovieBoxResolver.extractMovieBoxDubLabels("Squid Game [Hindi-Eng] S1"))
        assertEquals(listOf("Eng Sub"), MovieBoxResolver.extractMovieBoxDubLabels("Show [Eng Sub]"))
        assertTrue(MovieBoxResolver.extractMovieBoxDubLabels("Show (2022) [Trailers] (Spoilers)").isEmpty())

        assertEquals(
            "Hindi Dub",
            MovieBoxResolver.formatDubOptionLabel(MovieBoxResolver.extractMovieBoxDubLabels("Show {hindi}"))
        )
        assertEquals(
            "Hindi / English Dub",
            MovieBoxResolver.formatDubOptionLabel(MovieBoxResolver.extractMovieBoxDubLabels("Show [Hindi-Eng]"))
        )
        assertEquals("business proposal", MovieBoxResolver.normalizeTitle("Business Proposal {Hindi}"))
    }

    @Test
    fun `download-only archive helpers and pickers separate playable streams cleanly`() {
        assertTrue(CloudStreamLinkExtractor.isArchiveFileUrl("https://cdn.example.com/Show.S01.mkv.zip"))
        assertTrue(CloudStreamLinkExtractor.isArchiveFileUrl("https://cdn.example.com/pack.rar?token=1"))
        assertTrue(CloudStreamLinkExtractor.isArchiveFileUrl("https://cdn.example.com/pack.7z"))
        assertFalse(CloudStreamLinkExtractor.isArchiveFileUrl("https://cdn.example.com/Episode01.mkv"))

        assertEquals("zip", CloudStreamLinkExtractor.inferArchiveFormat("Show.S01.mkv.zip"))
        assertEquals("rar", CloudStreamLinkExtractor.inferArchiveFormat("Show.rar", contentType = "application/vnd.rar"))
        assertEquals("7z", CloudStreamLinkExtractor.inferArchiveFormat("Show.7z"))
        assertEquals("zip", com.nyyrox.aniverse.data.download.DownloadExporter.containerFor(java.io.File("video.zip")))
        assertEquals("application/zip", com.nyyrox.aniverse.data.download.DownloadExporter.mimeForContainer("zip"))

        val dlArchive = MovieStream(
            quality = "1080p · ZIP",
            resolutionNum = 1080,
            format = "zip",
            streamUrl = "https://cdn.example.com/season1.zip",
            downloadUrl = "https://cdn.example.com/season1.zip",
            isDownloadOnly = true
        )
        val playableMp4 = MovieStream(
            quality = "1080p · H264 · MP4",
            resolutionNum = 1080,
            format = "mp4",
            streamUrl = "https://cdn.example.com/ep1.mp4",
            downloadUrl = "https://cdn.example.com/ep1.mp4",
            isDownloadOnly = false
        )

        assertNull(pickOptimalAutoStream(listOf(dlArchive)))
        assertNull(pickBestQualityStream(listOf(dlArchive)))
        assertEquals(playableMp4, pickOptimalAutoStream(listOf(dlArchive, playableMp4)))

        val archiveOpts = com.nyyrox.aniverse.ui.components.buildMovieQualityOptions(listOf(dlArchive), null)
        assertEquals(1, archiveOpts.size)
        assertEquals("ZIP", archiveOpts.first().formatTag)

        val mp4Opts = com.nyyrox.aniverse.ui.components.buildMovieQualityOptions(listOf(playableMp4), null)
        assertTrue(mp4Opts.any { it.formatTag == "MP4" })
    }
}

private suspend fun <T> List<T>.amapIndexedCompatCheck(): List<String> =
    this.amapIndexed { idx, value -> "$idx:$value" }
