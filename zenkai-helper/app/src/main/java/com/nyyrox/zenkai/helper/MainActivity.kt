package com.nyyrox.zenkai.helper

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusEndpoint: TextView
    private lateinit var lanEndpointText: TextView
    private lateinit var copyLanBtn: TextView
    private lateinit var bgBadge: TextView
    private lateinit var toggleBtn: TextView
    private lateinit var tokenStatusText: TextView
    private lateinit var statsText: TextView
    private lateinit var lastActivityText: TextView
    private lateinit var logsTextView: TextView
    private lateinit var logsScroll: ScrollView

    private val listener: (HelperServerStats) -> Unit = { stats ->
        runOnUiThread { renderStats(stats) }
    }
    private val logsListener: (List<HelperLogEntry>) -> Unit = { entries ->
        runOnUiThread { renderLogs(entries) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.parseColor("#08090D")
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        requestNotificationPermissionIfNeeded()
        setContentView(buildDashboard())
        handleIntent(intent)
        promptBatteryExemptionOnFirstRun()
        HelperHttpServer.addListener(listener)
        HelperLogBuffer.addListener(logsListener)
    }

    override fun onResume() {
        super.onResume()
        if (!HelperHttpServer.isServerRunning()) {
            HelperServerService.start(this)
        }
        updateBackgroundBadge()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data
        if (data?.scheme == "zenkaihelper" || !HelperHttpServer.isServerRunning()) {
            HelperServerService.start(this)
        }
    }

    override fun onDestroy() {
        HelperHttpServer.removeListener(listener)
        HelperLogBuffer.removeListener(logsListener)
        scope.cancel()
        super.onDestroy()
    }

    private fun isBatteryExempt(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    private fun promptBatteryExemptionOnFirstRun() {
        val prefs = getSharedPreferences("zenkai_helper", MODE_PRIVATE)
        if (!isBatteryExempt() && !prefs.getBoolean("battery_prompted", false)) {
            prefs.edit().putBoolean("battery_prompted", true).apply()
            requestBatteryExemption()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun pillDrawable(fill: Int, stroke: Int = Color.TRANSPARENT, radiusDp: Int = 18): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun buildDashboard(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#08090D"))
            isFillViewport = true
            clipToPadding = false
        }
        val basePadH = dp(18)
        val basePadTop = dp(16)
        val basePadBottom = dp(24)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(basePadH, basePadTop, basePadH, basePadBottom)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(
                basePadH + bars.left,
                basePadTop + bars.top,
                basePadH + bars.right,
                basePadBottom + bars.bottom
            )
            insets
        }

        // Brand Header Row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(2), 0, dp(16))
        }
        val logoBadge = TextView(this).apply {
            text = "Z"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#E50914"), radiusDp = 12)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) }
        }
        val headerTitles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        headerTitles.addView(TextView(this).apply {
            text = "ZENKAI HELPER"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.06f
        })
        headerTitles.addView(TextView(this).apply {
            text = "Local & Same-WiFi Direct Stream Bridge"
            setTextColor(Color.parseColor("#8A90A0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        })
        val versionPill = TextView(this).apply {
            text = "v${BuildConfig.VERSION_NAME}"
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#161923"), Color.parseColor("#2A3040"), 99)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        headerRow.addView(logoBadge)
        headerRow.addView(headerTitles)
        headerRow.addView(versionPill)
        root.addView(headerRow)

        // Status Card
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillDrawable(Color.parseColor("#12141C"), Color.parseColor("#232836"), 20)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusDot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(10) }
            background = pillDrawable(Color.parseColor("#34D399"), radiusDp = 50)
        }
        statusTitle = TextView(this).apply {
            text = "Starting local server..."
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusRow.addView(statusDot)
        statusRow.addView(statusTitle)
        statusCard.addView(statusRow)

        statusEndpoint = TextView(this).apply {
            text = "http://127.0.0.1:${HelperHttpServer.PRIMARY_PORT}"
            setTextColor(Color.parseColor("#B4BBC9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(6), 0, dp(10))
        }
        statusCard.addView(statusEndpoint)

        bgBadge = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(9), dp(12), dp(9))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
            setOnClickListener {
                if (!isBatteryExempt()) {
                    requestBatteryExemption()
                } else {
                    Toast.makeText(this@MainActivity, "Background activity is already unrestricted", Toast.LENGTH_SHORT).show()
                }
            }
        }
        statusCard.addView(bgBadge)

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        toggleBtn = TextView(this).apply {
            text = "Stop"
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.WHITE, radiusDp = 12)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f).apply { rightMargin = dp(8) }
            setOnClickListener {
                if (HelperHttpServer.isServerRunning()) HelperServerService.stop(this@MainActivity)
                else HelperServerService.start(this@MainActivity)
            }
        }
        val openWebBtn = TextView(this).apply {
            text = "Open Zenkai Movies"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#E50914"), radiusDp = 12)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/movies")))
            }
        }
        btnRow.addView(toggleBtn)
        btnRow.addView(openWebBtn)
        statusCard.addView(btnRow)
        root.addView(statusCard)

        // Same Wi-Fi / LAN Sharing Card
        val lanCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillDrawable(Color.parseColor("#12141C"), Color.parseColor("#232836"), 20)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        lanCard.addView(TextView(this).apply {
            text = "SAME WI-FI / OTHER DEVICES"
            setTextColor(Color.parseColor("#6EE7B7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
        })
        lanCard.addView(TextView(this).apply {
            text = "Laptops, TVs & other phones on the same Wi-Fi can connect using:"
            setTextColor(Color.parseColor("#9BA3B4"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(4), 0, dp(6))
        })
        lanEndpointText = TextView(this).apply {
            text = "Checking Wi-Fi IP..."
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
            background = pillDrawable(Color.parseColor("#0A0C12"), Color.parseColor("#1F2433"), 10)
            setPadding(dp(12), dp(9), dp(12), dp(9))
        }
        lanCard.addView(lanEndpointText)

        val lanBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }
        copyLanBtn = TextView(this).apply {
            text = "Copy Wi-Fi URL"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#1D212D"), Color.parseColor("#2E3446"), 10)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }
            setOnClickListener {
                val lan = HelperHttpServer.stats().lanUrl
                val clipVal = lan ?: "http://127.0.0.1:${HelperHttpServer.getPort()}"
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Zenkai Helper Bridge URL", clipVal))
                Toast.makeText(this@MainActivity, "Copied: $clipVal", Toast.LENGTH_SHORT).show()
            }
        }
        val openDashBtn = TextView(this).apply {
            text = "Open Local Dashboard"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#1D212D"), Color.parseColor("#2E3446"), 10)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f)
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://127.0.0.1:${HelperHttpServer.getPort()}/")))
            }
        }
        lanBtnRow.addView(copyLanBtn)
        lanBtnRow.addView(openDashBtn)
        lanCard.addView(lanBtnRow)
        root.addView(lanCard)

        // Auto-Token & Telemetry Card
        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillDrawable(Color.parseColor("#13151D"), Color.parseColor("#252936"), 20)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        tokenStatusText = TextView(this).apply {
            text = "MovieBox Auth Token: Auto-starting..."
            setTextColor(Color.parseColor("#E4E6EB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
        }
        statsText = TextView(this).apply {
            text = "Requests: 0 · Active Streams: 0"
            setTextColor(Color.parseColor("#8A90A0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(5), 0, dp(3))
        }
        lastActivityText = TextView(this).apply {
            text = "Last: Ready"
            setTextColor(Color.parseColor("#A3AAB8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, 0, 0, dp(10))
        }
        val refreshTokenBtn = TextView(this).apply {
            text = "Force Refresh Token Now"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#1E212B"), Color.parseColor("#323747"), 12)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            setOnClickListener {
                text = "Refreshing token..."
                scope.launch {
                    val ok = runCatching { HelperMovieBoxResolver.getTokenSnapshot(forceRefresh = true) }.isSuccess
                    text = "Force Refresh Token Now"
                    Toast.makeText(
                        this@MainActivity,
                        if (ok) "MovieBox auth token refreshed" else "Token refresh failed (check network)",
                        Toast.LENGTH_SHORT
                    ).show()
                    renderStats(HelperHttpServer.stats())
                }
            }
        }
        infoCard.addView(tokenStatusText)
        infoCard.addView(statsText)
        infoCard.addView(lastActivityText)
        infoCard.addView(refreshTokenBtn)
        root.addView(infoCard)

        // Live Logs Console Card
        val logsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillDrawable(Color.parseColor("#0F1117"), Color.parseColor("#252936"), 20)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
            }
        }
        val logsHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        logsHeader.addView(TextView(this).apply {
            text = "LIVE LOGS"
            setTextColor(Color.parseColor("#9BA3B4"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        logsHeader.addView(TextView(this).apply {
            text = "Copy"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#1D202A"), Color.parseColor("#2E3342"), 8)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = dp(6)
            }
            setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Zenkai Helper Logs", HelperLogBuffer.formatAll()))
                Toast.makeText(this@MainActivity, "Copied logs", Toast.LENGTH_SHORT).show()
            }
        })
        logsHeader.addView(TextView(this).apply {
            text = "Clear"
            setTextColor(Color.parseColor("#D4D8E2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.parseColor("#1D202A"), Color.parseColor("#2E3342"), 8)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { HelperLogBuffer.clear() }
        })
        logsCard.addView(logsHeader)

        logsScroll = ScrollView(this).apply {
            background = pillDrawable(Color.parseColor("#08090D"), Color.parseColor("#1C202B"), 12)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(230))
        }
        logsTextView = TextView(this).apply {
            text = "Waiting for events..."
            setTextColor(Color.parseColor("#B4BBC9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        logsScroll.addView(logsTextView)
        logsCard.addView(logsScroll)
        root.addView(logsCard)

        scroll.addView(root)
        updateBackgroundBadge()
        return scroll
    }

    private fun updateBackgroundBadge() {
        if (!::bgBadge.isInitialized) return
        if (isBatteryExempt()) {
            bgBadge.text = "Background Activity: Allowed (Auto Keep-Alive Active)"
            bgBadge.setTextColor(Color.parseColor("#6EE7B7"))
            bgBadge.background = pillDrawable(Color.parseColor("#132A22"), Color.parseColor("#225440"), 12)
        } else {
            bgBadge.text = "Tap to Allow Background Activity (Recommended)"
            bgBadge.setTextColor(Color.parseColor("#FDE68A"))
            bgBadge.background = pillDrawable(Color.parseColor("#2C2211"), Color.parseColor("#614718"), 12)
        }
    }

    private fun renderStats(stats: HelperServerStats) {
        statusDot.background = pillDrawable(
            if (stats.running) Color.parseColor("#34D399") else Color.parseColor("#71717A"),
            radiusDp = 50
        )
        statusTitle.text = if (stats.running) "Bridge Active & Listening" else "Bridge Stopped"
        statusEndpoint.text = if (stats.running) "http://127.0.0.1:${stats.port}  ·  MovieBox, HDHub4u, MoviesDrive, Bollyflix, RogMovies" else "Offline"
        lanEndpointText.text = when {
            !stats.running -> "Start bridge to expose Wi-Fi endpoint"
            !stats.lanUrl.isNullOrBlank() -> stats.lanUrl
            else -> "No Wi-Fi LAN IP detected (same-device localhost active)"
        }
        toggleBtn.text = if (stats.running) "Stop Server" else "Start Server"
        toggleBtn.background = pillDrawable(
            if (stats.running) Color.WHITE else Color.parseColor("#34D399"),
            radiusDp = 12
        )
        tokenStatusText.text = if (stats.tokenCached) {
            val minsLeft = ((stats.tokenExpiresAt - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
            "MovieBox Auth Token: Active & Auto-Refreshing (${minsLeft}m TTL)"
        } else {
            val err = HelperMovieBoxResolver.lastError()
            if (err != null) "MovieBox Auth Token: Retrying automatically..." else "MovieBox Auth Token: Warming up..."
        }
        statsText.text = "Requests: ${stats.requestsServed} · Active Streams: ${stats.activeStreams}"
        lastActivityText.text = "Last: ${stats.lastActivity}"
    }

    private fun renderLogs(entries: List<HelperLogEntry>) {
        if (!::logsTextView.isInitialized) return
        if (entries.isEmpty()) {
            logsTextView.text = "Logs cleared."
            return
        }
        val ssb = SpannableStringBuilder()
        entries.forEachIndexed { idx, e ->
            val start = ssb.length
            val line = "[${e.timestamp}] [${e.level.name}] ${e.tag}: ${e.message}"
            ssb.append(line)
            val color = when (e.level) {
                HelperLogLevel.OK -> Color.parseColor("#6EE7B7")
                HelperLogLevel.WARN -> Color.parseColor("#FCD34D")
                HelperLogLevel.ERR -> Color.parseColor("#FCA5A5")
                HelperLogLevel.INFO -> Color.parseColor("#CBD5E1")
            }
            ssb.setSpan(ForegroundColorSpan(color), start, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (idx < entries.lastIndex) ssb.append("\n")
        }
        logsTextView.text = ssb
        logsScroll.post { logsScroll.fullScroll(View.FOCUS_DOWN) }
    }
}
