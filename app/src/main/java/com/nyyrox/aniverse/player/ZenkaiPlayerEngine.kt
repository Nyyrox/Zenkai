package com.nyyrox.aniverse.player

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mkv.UpdatedMatroskaExtractor
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * CloudStream-grade ExoPlayer engine helpers:
 * - NextLib FFmpeg RenderersFactory with TextRenderer override (fixes AC-3 / E-AC3 / DTS / TrueHD / Opus)
 * - Pooled HTTP/2 OkHttpClient + OkHttpDataSource + SimpleCache (fast startup & instant seeking)
 * - UpdatedDefaultExtractorsFactory + UpdatedMatroskaExtractor (fast MKV seek & Cues-at-end support)
 */
@OptIn(UnstableApi::class)
object ZenkaiPlayerEngine {

    private const val MEDIA_CACHE_BYTES = 150L * 1024L * 1024L

    val sharedOkHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Volatile
    private var simpleCache: SimpleCache? = null

    fun getMediaCache(context: Context): SimpleCache? {
        simpleCache?.let { return it }
        return synchronized(this) {
            simpleCache?.let { return it }
            runCatching {
                val cacheDir = File(context.applicationContext.cacheDir, "zenkai_player_cache")
                if (!cacheDir.exists()) cacheDir.mkdirs()
                SimpleCache(
                    cacheDir,
                    LeastRecentlyUsedCacheEvictor(MEDIA_CACHE_BYTES),
                    StandaloneDatabaseProvider(context.applicationContext)
                ).also { simpleCache = it }
            }.getOrNull()
        }
    }

    fun createRenderersFactory(
        context: Context,
        preferSoftwareDecoding: Boolean = false
    ): DefaultRenderersFactory {
        return ZenkaiRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
            setExtensionRendererMode(
                if (preferSoftwareDecoding) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
        }
    }

    fun createExtractorsFactory(disableMatroskaCueSeek: Boolean = false): UpdatedDefaultExtractorsFactory {
        return UpdatedDefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setFragmentedMp4ExtractorFlags(FragmentedMp4Extractor.FLAG_MERGE_FRAGMENTED_SIDX)
            .apply {
                if (disableMatroskaCueSeek) {
                    setMatroskaExtractorFlags(UpdatedMatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
                }
            }
    }

    fun createDataSourceFactory(
        context: Context,
        headers: Map<String, String>,
        userAgent: String,
        useCache: Boolean = true
    ): DataSource.Factory {
        val httpFactory = OkHttpDataSource.Factory(sharedOkHttpClient)
            .setUserAgent(userAgent)
        if (headers.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(headers)
        }
        val baseFactory = DefaultDataSource.Factory(context, httpFactory)
        if (!useCache) return baseFactory
        val cache = getMediaCache(context) ?: return baseFactory
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(baseFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Standalone RenderersFactory matching CloudStream's FixedNextRenderersFactory:
     * keeps NextLib FFmpeg audio & video decoders active while falling back to Media3's
     * standard TextRenderer so subtitle tracks never trigger ERROR_CODE_FAILED_RUNTIME_CHECK.
     */
    class ZenkaiRenderersFactory(context: Context) : NextRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParameters: Boolean
        ): AudioSink {
            // Enable 32-bit float PCM output for E-AC-3 5.1 / TrueHD / DTS-HD decode headroom
            return DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(true)
                .setEnableAudioOutputPlaybackParameters(true)
                .build()
        }

        override fun buildTextRenderers(
            context: Context,
            output: TextOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>
        ) {
            out.add(TextRenderer(output, outputLooper))
        }
    }
}
