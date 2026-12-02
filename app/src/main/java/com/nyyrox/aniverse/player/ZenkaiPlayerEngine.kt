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
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.File
import java.net.InetAddress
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

    @Volatile
    var isDohEnabled: Boolean = true

    private val bootstrapDnsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .callTimeout(3000, TimeUnit.MILLISECONDS)
            .build()
    }

    @Volatile
    private var dohBackoffUntilMs: Long = 0L

    private val dohFailureCount = java.util.concurrent.atomic.AtomicInteger(0)

    private val cloudflareDoh: DnsOverHttps by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapDnsClient)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1")
            )
            .includeIPv6(false)
            .build()
    }

    private val quad9Doh: DnsOverHttps by lazy {
        DnsOverHttps.Builder()
            .client(bootstrapDnsClient)
            .url("https://dns.quad9.net/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("9.9.9.9"),
                InetAddress.getByName("149.112.112.112")
            )
            .includeIPv6(false)
            .build()
    }

    val dohDns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val now = System.currentTimeMillis()
            if (!isDohEnabled || now < dohBackoffUntilMs) {
                return Dns.SYSTEM.lookup(hostname)
            }
            runCatching {
                val res = cloudflareDoh.lookup(hostname)
                if (res.isNotEmpty()) {
                    dohFailureCount.set(0)
                    return res
                }
            }
            runCatching {
                val res = quad9Doh.lookup(hostname)
                if (res.isNotEmpty()) {
                    dohFailureCount.set(0)
                    return res
                }
            }
            // Circuit breaker: after 2 consecutive DoH misses, bypass blocked DoH for 2 minutes
            if (dohFailureCount.incrementAndGet() >= 2) {
                dohBackoffUntilMs = now + 120_000L
            }
            return Dns.SYSTEM.lookup(hostname)
        }
    }

    val sharedOkHttpClient: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        }
        val builder = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .dns(dohDns)
            .cookieJar(com.lagradost.nicehttp.SharedPluginCookieJar)
            .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
        runCatching {
            val trustAll = arrayOf<javax.net.ssl.TrustManager>(
                object : javax.net.ssl.X509TrustManager {
                    override fun checkClientTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                    override fun checkServerTrusted(c: Array<out java.security.cert.X509Certificate>?, a: String?) {}
                    override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
                }
            )
            val ssl = javax.net.ssl.SSLContext.getInstance("TLS").apply {
                init(null, trustAll, java.security.SecureRandom())
            }
            builder.sslSocketFactory(ssl.socketFactory, trustAll[0] as javax.net.ssl.X509TrustManager)
            builder.hostnameVerifier { _, _ -> true }
        }
        builder.build()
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
        val sanitizedHeaders = headers
            .filterKeys { k ->
                !k.equals("range", ignoreCase = true) &&
                    !k.equals("accept-encoding", ignoreCase = true) &&
                    !k.equals("user-agent", ignoreCase = true)
            } + ("Accept-Encoding" to "identity")
        val httpFactory = OkHttpDataSource.Factory(sharedOkHttpClient)
            .setUserAgent(userAgent)
        if (sanitizedHeaders.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(sanitizedHeaders)
        }
        val baseFactory = DefaultDataSource.Factory(context, httpFactory)
        if (!useCache) return baseFactory
        val cache = getMediaCache(context) ?: return baseFactory
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(baseFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun headerIgnoreCase(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private fun clearKeyToBase64Url(raw: String): String {
        val clean = raw.trim()
        val rawBytes = if (clean.length == 32 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            ByteArray(16) { idx -> clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte() }
        } else {
            val std = clean.replace('-', '+').replace('_', '/').let { s ->
                val pad = (4 - s.length % 4) % 4
                if (pad == 0) s else s + "=".repeat(pad)
            }
            runCatching { java.util.Base64.getDecoder().decode(std) }.getOrNull() ?: clean.toByteArray(Charsets.UTF_8)
        }
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes)
    }

    /** Builds an ExoPlayer ClearKey JWK JSON payload supporting both hex and base64/base64url KID+key pairs. */
    fun buildClearKeyJwkJson(kid: String, key: String): String {
        val b64Kid = clearKeyToBase64Url(kid)
        val b64Key = clearKeyToBase64Url(key)
        return """{"keys":[{"kty":"oct","k":"$b64Key","kid":"$b64Kid"}],"type":"temporary"}"""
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
