package com.lagradost.cloudstream3

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.lagradost.cloudstream3.network.CloudflareKiller
import com.lagradost.cloudstream3.network.DdosGuardKiller
import com.lagradost.cloudstream3.network.WebViewResolver
import com.lagradost.cloudstream3.syncproviders.SyncIdName
import com.lagradost.cloudstream3.utils.AppUtils
import com.lagradost.cloudstream3.utils.AppUtils.toJson
import com.lagradost.cloudstream3.utils.AtomicList
import com.lagradost.cloudstream3.utils.AtomicMutableList
import com.lagradost.cloudstream3.utils.DataStore
import com.lagradost.cloudstream3.utils.Event
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.ResponseParser
import com.lagradost.nicehttp.ignoreAllSSLErrors
import okhttp3.Cache
import okhttp3.OkHttpClient
import org.conscrypt.Conscrypt
import java.io.File
import java.lang.ref.WeakReference
import java.net.URI
import java.security.Security
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

var app: Requests = Requests(
    defaultHeaders = mapOf("user-agent" to USER_AGENT),
    responseParser = AppUtils
)
var insecureApp: Requests = Requests(
    baseClient = Requests.defaultOkHttpClient().newBuilder().ignoreAllSSLErrors().build(),
    defaultHeaders = mapOf("user-agent" to USER_AGENT),
    responseParser = AppUtils
)

private val sharedCloudflareKiller by lazy { CloudflareKiller() }
private val sharedDdosGuardKiller by lazy { DdosGuardKiller(false) }

@Volatile
private var clientInitialized = false

/**
 * Initializes the shared CloudStream [app] and [insecureApp] OkHttp clients the exact CloudStream way:
 * installs Conscrypt TLS provider, configures a 50 MiB disk HTTP cache, default Chrome user-agent,
 * and registers [CloudflareKiller] + [DdosGuardKiller].
 */
fun initClient(context: Context): OkHttpClient {
    CloudStreamApp.appContext = context.applicationContext ?: context
    runCatching {
        if (Security.getProvider("Conscrypt") == null) {
            Security.insertProviderAt(Conscrypt.newProvider(), 1)
        }
    }
    if (clientInitialized) {
        return app.baseClient
    }
    synchronized(CloudStreamApp::class.java) {
        if (clientInitialized) return app.baseClient
        val cacheDir = File(context.cacheDir, "cloudstream_http_cache")
        val cache = runCatching { Cache(cacheDir, 50L * 1024L * 1024L) }.getOrNull()
        val base = Requests.defaultOkHttpClient().newBuilder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .apply { if (cache != null) cache(cache) }
            .addInterceptor(sharedDdosGuardKiller)
            .addInterceptor(sharedCloudflareKiller)
            .build()

        val parser: ResponseParser = AppUtils
        app = Requests(
            baseClient = base,
            defaultHeaders = mapOf("user-agent" to USER_AGENT),
            responseParser = parser
        )
        insecureApp = Requests(
            baseClient = base.newBuilder().ignoreAllSSLErrors().build(),
            defaultHeaders = mapOf("user-agent" to USER_AGENT),
            responseParser = parser
        )
        runCatching { WebViewResolver.resolveDefaultUserAgent(context.applicationContext ?: context) }
        clientInitialized = true
        return base
    }
}

class ErrorLoadingException(message: String? = null) : RuntimeException(message)

typealias AcraApplication = CloudStreamApp

class CloudStreamApp {
    companion object {
        @Volatile
        var appContext: Context? = null

        @PublishedApi
        internal val memoryFallback = ConcurrentHashMap<String, Any?>()

        fun getContext(): Context {
            return appContext
                ?: CommonActivity.getActivity()?.applicationContext
                ?: throw IllegalStateException("CloudStreamApp context not initialized")
        }

        fun <T> setKey(path: String, value: T) {
            setKey("", path, value)
        }

        fun <T> setKey(folder: String, path: String, value: T) {
            val fullKey = DataStore.getFolderName(folder, path)
            if (value == null) {
                memoryFallback.remove(fullKey)
            } else {
                memoryFallback[fullKey] = value
            }
            val ctx = appContext ?: return
            DataStore.setKey(ctx, fullKey, value)
        }

        inline fun <reified T> getKey(path: String, defVal: T? = null): T? =
            getKey("", path, defVal)

        inline fun <reified T> getKey(folder: String, path: String, defVal: T? = null): T? {
            val fullKey = DataStore.getFolderName(folder, path)
            memoryFallback[fullKey]?.let { cached ->
                if (cached is T) return cached
            }
            val ctx = appContext ?: return defVal
            val prefs = DataStore.getSharedPrefs(ctx)
            if (!prefs.contains(fullKey)) return defVal
            val raw = prefs.all[fullKey] ?: return defVal
            return when {
                raw is T -> raw
                raw is String && T::class == String::class -> raw as T
                raw is String -> AppUtils.tryParseJson<T>(raw) ?: defVal
                else -> defVal
            }
        }

        fun removeKey(folder: String, path: String) {
            val fullKey = DataStore.getFolderName(folder, path)
            memoryFallback.remove(fullKey)
            appContext?.let { DataStore.removeKey(it, fullKey) }
        }

        fun removeKey(path: String) = removeKey("", path)

        fun removeKeys(folder: String): Int {
            val prefix = "$folder/"
            memoryFallback.keys.removeIf { it.startsWith(prefix) || it == folder }
            return appContext?.let { DataStore.removeKeys(it, folder) } ?: 0
        }

        fun containsKey(folder: String, path: String): Boolean {
            val fullKey = DataStore.getFolderName(folder, path)
            if (memoryFallback.containsKey(fullKey)) return true
            return appContext?.let { DataStore.containsKey(it, folder, path) } ?: false
        }

        fun getKeys(folder: String): List<String> =
            appContext?.let { DataStore.getKeys(it, folder) } ?: emptyList()

        // Accessed from inline reified getKey
        @PublishedApi
        internal fun readMemoryMap(): ConcurrentHashMap<String, Any?> = memoryFallback
    }
}

object CommonActivity {
    @SuppressLint("StaticFieldLeak")
    private var activityRef: WeakReference<Activity>? = null

    fun setActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
        if (activity != null && CloudStreamApp.appContext == null) {
            CloudStreamApp.appContext = activity.applicationContext
        }
    }

    fun setActivityInstance(activity: Activity?) {
        setActivity(activity)
    }

    fun getActivity(): Activity? = activityRef?.get()

    fun showToast(message: String?, duration: Int? = null) {
        showToast(getActivity(), message, duration)
    }

    fun showToast(act: Activity?, message: String?, duration: Int? = null) {
        val msg = message?.takeIf { it.isNotBlank() } ?: return
        val ctx = act ?: CloudStreamApp.appContext ?: return
        val toastDuration = duration ?: Toast.LENGTH_SHORT
        val mainHandler = Handler(Looper.getMainLooper())
        mainHandler.post {
            runCatching { Toast.makeText(ctx, msg, toastDuration).show() }
        }
        Log.d("CS3Toast", msg)
    }
}

data class Tracker(
    val malId: Int? = null,
    val kitsuId: String? = null,
    val aniId: String? = null,
    val image: String? = null,
    val cover: String? = null
)

enum class TrackerType {
    TV,
    TV_SHORT,
    MOVIE,
    SPECIAL,
    OVA,
    ONA,
    MUSIC
}

object APIHolder {
    val allProviders: AtomicMutableList<MainAPI> = AtomicMutableList()
    var apis: AtomicList<MainAPI> = AtomicList()
    var apiMap: Map<String, Int>? = null
    var uniqueId: Int = 1

    val unixTimeMS: Long
        get() = System.currentTimeMillis()

    val unixTime: Long
        get() = System.currentTimeMillis() / 1000L

    fun initAll() {
        allProviders.withLock {
            for (api in allProviders) {
                runCatching { api.init() }
            }
        }
        apiMap = null
    }

    fun addPluginMapping(plugin: MainAPI) {
        if (!allProviders.contains(plugin)) {
            allProviders.add(plugin)
        }
        apis.withLock {
            if (!apis.contains(plugin)) {
                apis = AtomicList(apis + plugin)
            }
        }
        initMap(true)
    }

    fun removePluginMapping(plugin: MainAPI) {
        allProviders.remove(plugin)
        apis.withLock {
            apis = AtomicList(apis.filter { it != plugin })
        }
        initMap(true)
    }

    private fun initMap(forcedUpdate: Boolean = false) {
        apis.withLock {
            if (apiMap == null || forcedUpdate) {
                apiMap = apis.mapIndexed { index, api -> api.name to index }.toMap()
            }
        }
    }

    fun getApiFromNameNull(apiName: String?): MainAPI? {
        if (apiName.isNullOrBlank()) return null
        return allProviders.withLock {
            initMap()
            apis.withLock {
                apiMap?.get(apiName)?.let { apis.getOrNull(it) }
                    ?: allProviders.firstOrNull { it.name.equals(apiName, ignoreCase = true) }
            }
        }
    }

    fun getApiFromName(apiName: String?): MainAPI {
        return getApiFromNameNull(apiName) ?: object : MainAPI() {}
    }

    fun getApiFromUrlNull(url: String?): MainAPI? {
        if (url.isNullOrBlank()) return null
        return allProviders.withLock {
            allProviders.firstOrNull { url.startsWith(it.mainUrl, ignoreCase = true) }
        }
    }

    fun String.capitalize(): String {
        return this.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }

    suspend fun getCaptchaToken(url: String, key: String, referer: String? = null): String? {
        return runCatching {
            val uri = URI(url)
            val originPort = "${uri.scheme ?: "https"}://${uri.host}:443"
            val domain = base64Encode(originPort.encodeToByteArray()).replace("\n", "").replace("=", ".")
            val vToken = app.get(
                "https://www.google.com/recaptcha/api.js?render=$key",
                referer = referer,
                cacheTime = 0
            ).text.substringAfter("releases/").substringBefore("/")
            val recapToken = app.get(
                "https://www.google.com/recaptcha/api2/anchor?ar=1&hl=en&size=invisible&cb=cs3&k=$key&co=$domain&v=$vToken"
            ).document.selectFirst("#recaptcha-token")?.attr("value") ?: return null
            app.post(
                "https://www.google.com/recaptcha/api2/reload?k=$key",
                data = mapOf(
                    "v" to vToken,
                    "k" to key,
                    "c" to recapToken,
                    "co" to domain,
                    "sa" to "",
                    "reason" to "q"
                ),
                cacheTime = 0
            ).text.substringAfter("rresp\",\"").substringBefore("\"")
        }.getOrNull()
    }

    suspend fun getTracker(
        titles: List<String>,
        types: Set<TrackerType>?,
        year: Int?,
        lessAccurate: Boolean = false
    ): Tracker? = null
}

class MainActivity {
    companion object {
        val reloadHomeEvent: Event<Boolean> = Event()
        val afterPluginsLoadedEvent: Event<Boolean> = Event()
        val reloadLibraryEvent: Event<Boolean> = Event()
        val bookmarksUpdatedEvent: Event<Boolean> = Event()
    }
}
