package com.nyyrox.aniverse

import androidx.media3.common.MimeTypes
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
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.movie.MovieStream
import com.nyyrox.aniverse.data.movie.StremioAddonAdapter
import com.nyyrox.aniverse.data.movie.pickBestQualityStream
import com.nyyrox.aniverse.data.movie.pickOptimalAutoStream
import com.nyyrox.aniverse.data.update.GithubReleaseExtractor
import com.nyyrox.aniverse.player.LanCinePlayerHub
import com.nyyrox.aniverse.player.ProxyServerStats
import com.nyyrox.aniverse.player.StreamProxyServer
import com.nyyrox.aniverse.player.scoreAudioTrackFormatRank
import com.nyyrox.aniverse.player.shouldAutoSwitchQuality
import com.nyyrox.aniverse.player.shouldShowAnimeSubDubToggle
import com.nyyrox.aniverse.ui.components.buildMovieQualityOptions
import com.nyyrox.aniverse.ui.screens.isNewerVersion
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
        assertFalse(isNewerVersion("v1.7.5-beta.1", "1.7.5"))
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
}
