package com.nyyrox.aniverse.data.music

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.charts
import com.metrolist.innertubex.pages.home
import com.metrolist.innertubex.pages.moodsAndGenres
import com.metrolist.innertubex.pages.searchPage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeLiveTest {
    @Test
    fun verifyInnerTubeMusicAndStreamExtraction() = runBlocking {
        val client = HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 20_000
            }
        }
        val innerTube = InnerTube(httpClient = client)

        val home = innerTube.home()
        println("Home sections: ${home.sections.size}, chips: ${home.chips.size}")
        assertTrue("Expected home sections > 0", home.sections.isNotEmpty())

        val genres = innerTube.moodsAndGenres()
        println("Genres sections: ${genres.sections.size}")
        assertTrue("Expected moodsAndGenres sections > 0", genres.sections.isNotEmpty())

        val charts = innerTube.charts()
        println("Charts sections: ${charts.sections.size}")
        assertTrue("Expected charts sections > 0", charts.sections.isNotEmpty())

        val search = innerTube.searchPage("one piece", SearchFilter.SONGS)
        val firstSong = search.items.filterIsInstance<SongItem>().firstOrNull()
        println("Search first song: ${firstSong?.id} - ${firstSong?.title}")
        assertTrue("Expected at least one SongItem", firstSong != null)

        val cipher = YouTubeCipherService(httpClient = client)
        val configParser = YtConfigParserImpl(httpClient = client, innerTube = innerTube, cipherService = cipher)
        val extractor = InnerTubeExtractor(configParser = configParser, cipherService = cipher, innerTube = innerTube)

        val stream = extractor.extract(
            videoId = firstSong!!.id,
            hints = ContentHints(wantVideo = false).withStreamCapabilities(
                allowHls = true,
                allowSabr = false,
                allowBoundedRange = true,
                allowProgressive = true,
            ),
            audioQuality = AudioQuality.AUTO,
        )
        println("Extracted stream: client=${stream?.clientName}, urlPresent=${!stream?.audioUrl.isNullOrBlank()}")
        assertTrue("Expected non-blank audioUrl", !stream?.audioUrl.isNullOrBlank())

        // Verify track from user screenshot: "LET THE WORLD BURN" - Chris Grey (direct extraction diagnostics)
        val chrisSearch = innerTube.searchPage("LET THE WORLD BURN Chris Grey", SearchFilter.SONGS)
        val chrisSong = chrisSearch.items.filterIsInstance<SongItem>().firstOrNull()
        println("Chris Grey song: ${chrisSong?.id} - ${chrisSong?.title}, explicit=${chrisSong?.explicit}")
        assertTrue("Expected Chris Grey song in search", chrisSong != null)

        var directStream = runCatching {
            extractor.extract(
                videoId = chrisSong!!.id,
                hints = ContentHints(isExplicit = chrisSong.explicit, wantVideo = false).withStreamCapabilities(
                    allowHls = true,
                    allowSabr = false,
                    allowBoundedRange = true,
                    allowProgressive = true,
                ),
                audioQuality = AudioQuality.AUTO,
            )
        }.onFailure { ex ->
            println("Direct extract (allowSabr=false) failed: ${ex::class.simpleName} - ${ex.message}")
            if (ex is com.metrolist.innertubex.extraction.StreamResolveException) {
                ex.diagnostics?.attempts?.forEach { a ->
                    println("  Attempt client=${a.clientName}, profile=${a.profileId}, outcome=${a.outcome}")
                }
            }
        }.getOrNull()

        if (directStream == null) {
            directStream = runCatching {
                extractor.extract(
                    videoId = chrisSong!!.id,
                    hints = ContentHints(isExplicit = chrisSong.explicit, wantVideo = false, sabrFirst = false).withStreamCapabilities(
                        allowHls = true,
                        allowSabr = true,
                        allowBoundedRange = true,
                        allowProgressive = true,
                    ),
                    audioQuality = AudioQuality.AUTO,
                )
            }.onFailure { ex ->
                println("Direct extract (allowSabr=true) failed: ${ex::class.simpleName} - ${ex.message}")
            }.getOrNull()
        }
        println("Chris Grey direct stream: client=${directStream?.clientName}, urlPresent=${!directStream?.audioUrl.isNullOrBlank()}, sabr=${directStream?.sabrBootstrap != null}")
        assertTrue("Expected direct playable stream for LET THE WORLD BURN", directStream != null && (!directStream.audioUrl.isNullOrBlank() || directStream.sabrBootstrap != null))

        // Diagnose BTS 2.0 (ARIRANG) - YF4EN5YwjpA via AudioSourceResolver (320kbps JioSaavn + Direct IOS + InnerTubeX)
        val btsSong = SongItem(
            id = "YF4EN5YwjpA",
            title = "2.0",
            artists = listOf(com.metrolist.innertubex.pages.ArtistRef(id = null, name = "BTS")),
            thumbnail = null,
            durationSeconds = 170,
        )
        val btsCandidates = AudioSourceResolver.resolveCandidates(
            song = btsSong,
            quality = AudioQuality.HIGH,
            innerTubeExtractor = extractor,
            client = OkHttpClient(),
        )
        println("BTS 2.0 candidates (${btsCandidates.size}): " + btsCandidates.joinToString { "${it.source}:${it.bitrateKbps}kbps" })
        assertTrue("Expected at least 1 playable candidate for BTS 2.0", btsCandidates.isNotEmpty())
        assertTrue("Expected top candidate >= 128kbps", btsCandidates.first().bitrateKbps >= 128)

        var allLyrics: List<LyricsResult> = emptyList()
        LyricsRepository.fetchAll(
            innerTube = innerTube,
            httpClient = OkHttpClient(),
            videoId = firstSong.id,
            title = "Gurenge",
            artist = "LiSA",
            album = null,
            durationSeconds = 238,
        ) { updated ->
            allLyrics = updated
        }
        val lyricsRes = allLyrics.firstOrNull() ?: LyricsResult()
        println("Lyrics test: sources=${allLyrics.size}, best=${lyricsRes.source}, syncedLines=${lyricsRes.synced.size}, hasPlain=${!lyricsRes.plain.isNullOrBlank()}")
        assertTrue("Expected synced or plain lyrics from multi-source provider", lyricsRes.hasAny)
    }
}
