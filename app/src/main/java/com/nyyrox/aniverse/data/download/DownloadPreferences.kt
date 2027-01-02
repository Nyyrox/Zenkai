package com.nyyrox.aniverse.data.download

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class DownloadStorageLocation {
    INTERNAL,        // App internal private storage: /data/user/0/.../files/downloads/anime
    EXTERNAL_PUBLIC  // Device public storage: /storage/emulated/0/Movies/Zenkai
}

enum class ExternalDownloaderMode {
    BUILTIN,
    ASK_EXTERNAL
}

data class DownloadSettings(
    val maxConcurrentDownloads: Int = 2,
    val storageLocation: DownloadStorageLocation = DownloadStorageLocation.INTERNAL,
    val notificationsEnabled: Boolean = true,
    val directThreadCount: Int = 4,
    val externalDownloaderMode: ExternalDownloaderMode = ExternalDownloaderMode.BUILTIN
)

object DownloadPreferences {
    private const val PREFS_NAME = "zenkai_download_prefs"
    private const val KEY_MAX_CONCURRENT = "max_concurrent_downloads"
    private const val KEY_STORAGE_LOCATION = "storage_location"
    private const val KEY_NOTIFICATIONS_ENABLED = "download_notifications_enabled"
    private const val KEY_DIRECT_THREADS = "direct_download_threads"
    private const val KEY_EXTERNAL_DOWNLOADER = "external_downloader_mode"

    private val _settings = MutableStateFlow(DownloadSettings())
    val settings: StateFlow<DownloadSettings> = _settings.asStateFlow()

    @Volatile
    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val maxConcurrent = prefs.getInt(KEY_MAX_CONCURRENT, 2).coerceIn(1, 5)
            val locStr = prefs.getString(KEY_STORAGE_LOCATION, DownloadStorageLocation.INTERNAL.name)
                ?: DownloadStorageLocation.INTERNAL.name
            val location = try {
                DownloadStorageLocation.valueOf(locStr)
            } catch (_: Exception) {
                DownloadStorageLocation.INTERNAL
            }
            val notifEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
            val directThreads = prefs.getInt(KEY_DIRECT_THREADS, 4).let { if (it in listOf(1, 4, 8)) it else 4 }
            val extModeStr = prefs.getString(KEY_EXTERNAL_DOWNLOADER, ExternalDownloaderMode.BUILTIN.name)
                ?: ExternalDownloaderMode.BUILTIN.name
            val extMode = try {
                ExternalDownloaderMode.valueOf(extModeStr)
            } catch (_: Exception) {
                ExternalDownloaderMode.BUILTIN
            }

            _settings.value = DownloadSettings(
                maxConcurrentDownloads = maxConcurrent,
                storageLocation = location,
                notificationsEnabled = notifEnabled,
                directThreadCount = directThreads,
                externalDownloaderMode = extMode
            )
            isInitialized = true
        }
    }

    fun getMaxConcurrentDownloads(context: Context): Int {
        init(context)
        return _settings.value.maxConcurrentDownloads
    }

    fun setMaxConcurrentDownloads(context: Context, value: Int) {
        init(context)
        val clamped = value.coerceIn(1, 5)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_MAX_CONCURRENT, clamped).apply()
        _settings.value = _settings.value.copy(maxConcurrentDownloads = clamped)
    }

    fun getStorageLocation(context: Context): DownloadStorageLocation {
        init(context)
        return _settings.value.storageLocation
    }

    fun setStorageLocation(context: Context, location: DownloadStorageLocation) {
        init(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_STORAGE_LOCATION, location.name).apply()
        _settings.value = _settings.value.copy(storageLocation = location)
    }

    fun isNotificationsEnabled(context: Context): Boolean {
        init(context)
        return _settings.value.notificationsEnabled
    }

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        init(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(notificationsEnabled = enabled)
    }

    fun getDirectThreadCount(context: Context): Int {
        init(context)
        return _settings.value.directThreadCount
    }

    fun setDirectThreadCount(context: Context, threads: Int) {
        init(context)
        val valid = if (threads in listOf(1, 4, 8)) threads else 4
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_DIRECT_THREADS, valid).apply()
        _settings.value = _settings.value.copy(directThreadCount = valid)
    }

    fun getExternalDownloaderMode(context: Context): ExternalDownloaderMode {
        init(context)
        return _settings.value.externalDownloaderMode
    }

    fun setExternalDownloaderMode(context: Context, mode: ExternalDownloaderMode) {
        init(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_EXTERNAL_DOWNLOADER, mode.name).apply()
        _settings.value = _settings.value.copy(externalDownloaderMode = mode)
    }

    fun launchExternalDownloader(
        context: Context,
        url: String,
        title: String,
        headers: Map<String, String> = emptyMap()
    ): Boolean {
        if (!url.startsWith("http", ignoreCase = true)) return false
        runCatching {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            cb?.setPrimaryClip(android.content.ClipData.newPlainText(title, url))
        }
        val flatHeaders = headers.entries.flatMap { listOf(it.key, it.value) }.toTypedArray()
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(android.net.Uri.parse(url), "video/*")
            putExtra("title", title)
            if (flatHeaders.isNotEmpty()) putExtra("headers", flatHeaders)
            headers["Referer"]?.let { putExtra("referer", it) }
            headers["User-Agent"]?.let { putExtra("user-agent", it) }
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            val chooser = android.content.Intent.createChooser(intent, "Open in Downloader (1DM / ADM / Player)").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /**
     * Resolves the primary directory where anime downloads should be saved.
     * If EXTERNAL_PUBLIC is chosen, creates/uses Movies/Zenkai.
     * If external storage is unavailable/unwritable, safely falls back to app internal storage.
     */
    fun getAnimeDownloadDir(context: Context): File {
        init(context)
        return if (_settings.value.storageLocation == DownloadStorageLocation.EXTERNAL_PUBLIC) {
            getPublicMoviesDir(context)
        } else {
            getInternalAnimeDir(context)
        }
    }

    fun getInternalAnimeDir(context: Context): File {
        return File(context.filesDir, "downloads/anime").apply {
            if (!exists()) mkdirs()
        }
    }

    fun getPublicMoviesDir(context: Context): File {
        return try {
            val publicMovies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val zenkaiDir = File(publicMovies, "Zenkai")
            if (!zenkaiDir.exists()) zenkaiDir.mkdirs()
            if (zenkaiDir.canWrite()) {
                zenkaiDir
            } else {
                // Fallback to app-specific external files dir
                val extDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: File(context.filesDir, "downloads/anime")
                File(extDir, "Zenkai").apply { if (!exists()) mkdirs() }
            }
        } catch (_: Exception) {
            getInternalAnimeDir(context)
        }
    }

    /**
     * Returns all storage directories where downloaded anime might exist
     * so that the offline library discovers anime downloaded in internal or external storage.
     */
    fun getAllAnimeDownloadDirs(context: Context): List<File> {
        val list = mutableListOf<File>()
        val internal = getInternalAnimeDir(context)
        list.add(internal)

        try {
            val publicMovies = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Zenkai")
            if (publicMovies.exists() && publicMovies.isDirectory && publicMovies.absolutePath != internal.absolutePath) {
                list.add(publicMovies)
            }
        } catch (_: Exception) {}

        try {
            val extFiles = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            if (extFiles != null) {
                val zenkaiExt = File(extFiles, "Zenkai")
                if (zenkaiExt.exists() && zenkaiExt.isDirectory && !list.any { it.absolutePath == zenkaiExt.absolutePath }) {
                    list.add(zenkaiExt)
                }
            }
        } catch (_: Exception) {}

        return list
    }

    /**
     * Checks if the device has exempted Zenkai from Battery Optimization / Doze mode restrictions.
     */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        } catch (_: Exception) { true }
    }

    /**
     * Requests the system to exempt Zenkai from Battery Saver / Doze mode so downloads never stop in background.
     */
    fun requestIgnoreBatteryOptimizations(context: Context) {
        try {
            val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {}
        }
    }
}
