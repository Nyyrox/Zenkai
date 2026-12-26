package com.nyyrox.aniverse.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nyyrox.aniverse.BuildConfig
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.update.GithubReleaseExtractor
import com.nyyrox.aniverse.ui.theme.ZenkaiFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

data class ZenkaiRelease(
    val tag: String,
    val name: String,
    val body: String,
    val date: String,
    val downloadUrl: String?,
    val htmlUrl: String? = null,
    val assetName: String? = "ZENKAI.apk",
    val assetSizeBytes: Long = 0L,
    val isPrerelease: Boolean = false,
)

private fun comparePrereleaseSuffix(latestPre: String?, currentPre: String?): Int {
    if (latestPre.isNullOrBlank() && currentPre.isNullOrBlank()) return 0
    if (latestPre.isNullOrBlank()) return 1
    if (currentPre.isNullOrBlank()) return -1

    fun rankStage(s: String): Int = when {
        s.startsWith("alpha", ignoreCase = true) -> 0
        s.startsWith("beta", ignoreCase = true) -> 1
        s.startsWith("rc", ignoreCase = true) -> 2
        else -> 3
    }
    val lClean = latestPre.lowercase().trim()
    val cClean = currentPre.lowercase().trim()
    val lStage = rankStage(lClean)
    val cStage = rankStage(cClean)
    if (lStage != cStage) return lStage.compareTo(cStage)

    val lNums = Regex("""\d+""").findAll(lClean).map { it.value.toIntOrNull() ?: 0 }.toList()
    val cNums = Regex("""\d+""").findAll(cClean).map { it.value.toIntOrNull() ?: 0 }.toList()
    val maxN = maxOf(lNums.size, cNums.size)
    for (i in 0 until maxN) {
        val ln = lNums.getOrElse(i) { 0 }
        val cn = cNums.getOrElse(i) { 0 }
        if (ln != cn) return ln.compareTo(cn)
    }
    return lClean.compareTo(cClean)
}

fun isNewerVersion(latest: String, current: String): Boolean {
    return try {
        val cleanLatest = latest.trim().removePrefix("v").removePrefix("V").substringBefore("+")
        val cleanCurrent = current.trim().removePrefix("v").removePrefix("V").substringBefore("+")
        val latestCoreStr = cleanLatest.substringBefore("-")
        val latestPre = cleanLatest.substringAfter("-", "").takeIf { it.isNotBlank() }
        val currentCoreStr = cleanCurrent.substringBefore("-")
        val currentPre = cleanCurrent.substringAfter("-", "").takeIf { it.isNotBlank() }

        val latestParts = latestCoreStr.split(".").map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val currentParts = currentCoreStr.split(".").map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val l = latestParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        comparePrereleaseSuffix(latestPre, currentPre) > 0
    } catch (_: Exception) {
        false
    }
}

/**
 * Zenkai Video Splash Screen.
 * Plays the intro animation centered on solid black background with RESIZE_MODE_FIT
 * (preventing overzooming) and smoothly navigates into the main app when finished or tapped.
 */
@OptIn(UnstableApi::class)
private fun splashPoly(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}

@Composable
fun ZenkaiSplashScreen(
    onSplashFinished: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("zenkai", Context.MODE_PRIVATE) }
    val firstRun = remember { !prefs.getBoolean("flashbang_seen", false) }

    if (firstRun) {
        FlashbangIntro {
            prefs.edit().putBoolean("flashbang_seen", true).apply()
            onSplashFinished()
        }
        return
    }

    val t = remember { Animatable(0f) }
    val z = remember { splashPoly(411f, 340f, 716f, 340f, 336f, 637f, 638f, 637f, 747f, 565f, 636f, 684f, 205f, 684f, 590f, 387f, 410f, 387f, 315f, 450f) }
    val stripe = remember { splashPoly(753f, 340f, 820f, 340f, 450f, 620f, 387f, 620f) }
    val measure = remember { PathMeasure() }
    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        t.animateTo(2600f, tween(2600, easing = LinearEasing))
        onSplashFinished()
    }
    Canvas(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSplashFinished
            )
    ) {
        val ms = t.value
        fun c(a: Float, b: Float) = FastOutSlowInEasing.transform(((ms - a) / (b - a)).coerceIn(0f, 1f))
        val exit = c(2300f, 2600f)
        val fade = 1f - exit
        val zoom = size.width / 1024f * (1.05f - .05f * c(100f, 1900f) + .08f * exit)

        withTransform({
            translate(center.x, center.y)
            scale(zoom, zoom, Offset.Zero)
            translate(-512f, -480f)
        }) {
            val q = c(100f, 1300f) / 2
            val line = (1f - c(1600f, 1900f)) * fade
            if (ms > 100) for (shape in listOf(z, stripe)) {
                measure.setPath(shape, false)
                val len = measure.length
                for (from in listOf(0f, .5f)) {
                    val part = Path()
                    measure.getSegment(from * len, (from + q) * len, part, true)
                    drawPath(part, Color.White, alpha = line, style = Stroke(4f))
                }
            }
            val o = Offset(568f, 480f)
            val u = Offset(.794f, -.608f)
            val n = Offset(.608f, .794f) * 2000f
            val a = o - u * 2000f
            val b = o + u * (-450f + 900f * c(1150f, 1750f))
            clipPath(splashPoly(a.x - n.x, a.y - n.y, b.x - n.x, b.y - n.y, b.x + n.x, b.y + n.y, a.x + n.x, a.y + n.y)) {
                drawPath(z, Color(0xFFF0F0F0), alpha = fade)
                drawPath(stripe, Color(0xFFA3A3A3), alpha = fade)
            }
        }
    }
}

private val MonoObsidian = Color(0xFF09090B)
private val MonoSurface = Color(0xFF111114)
private val MonoRecessed = Color(0xFF0C0C0F)
private val MonoBorder = Color(0x28FFFFFF)
private val MonoBorderSubtle = Color(0x16FFFFFF)
private val MonoMuted = Color(0xFF8E8E98)
private val MonoSilver = Color(0xFFD4D4DC)

/**
 * Formats inline GitHub markdown bold (`**...**`) and inline code (`` `...` ``) into clean monochrome spans.
 */
private fun formatReleaseInlineMarkdown(raw: String, baseColor: Color = MonoSilver): AnnotatedString =
    buildAnnotatedString {
        var i = 0
        while (i < raw.length) {
            when {
                raw.startsWith("**", i) -> {
                    val end = raw.indexOf("**", i + 2)
                    if (end > i + 2) {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                            append(raw.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        withStyle(SpanStyle(color = baseColor)) { append("**") }
                        i += 2
                    }
                }
                raw[i] == '`' -> {
                    val end = raw.indexOf('`', i + 1)
                    if (end > i + 1) {
                        withStyle(
                            SpanStyle(
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                background = Color(0x1EFFFFFF)
                            )
                        ) {
                            append(" ${raw.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        withStyle(SpanStyle(color = baseColor)) { append('`') }
                        i++
                    }
                }
                else -> {
                    val nextBold = raw.indexOf("**", i).let { if (it < 0) raw.length else it }
                    val nextCode = raw.indexOf('`', i).let { if (it < 0) raw.length else it }
                    val nextSpecial = minOf(nextBold, nextCode).coerceAtLeast(i + 1)
                    withStyle(SpanStyle(color = baseColor)) {
                        append(raw.substring(i, nextSpecial))
                    }
                    i = nextSpecial
                }
            }
        }
    }

/**
 * Structured, scannable Markdown release notes renderer for pure monochrome update UI.
 */
@Composable
private fun ReleaseNotesMarkdownView(
    rawNotes: String,
    modifier: Modifier = Modifier,
) {
    val lines = remember(rawNotes) {
        val text = rawNotes.ifBlank { "New performance improvements, stability fixes, and streaming upgrades." }
        text.lines().map { it.trimEnd() }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    Spacer(Modifier.height(2.dp))
                }
                trimmed == "---" || trimmed == "***" -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .height(0.7.dp)
                            .background(MonoBorderSubtle)
                    )
                }
                trimmed.startsWith("#") -> {
                    val hashes = trimmed.takeWhile { it == '#' }.length
                    val heading = trimmed.drop(hashes).trim()
                    if (heading.isNotBlank()) {
                        Spacer(Modifier.height(if (hashes <= 2) 2.dp else 4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                Modifier
                                    .width(if (hashes <= 2) 3.dp else 6.dp)
                                    .height(if (hashes <= 2) 13.dp else 2.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White)
                            )
                            Text(
                                text = formatReleaseInlineMarkdown(heading, Color.White),
                                fontSize = if (hashes <= 2) 13.sp else 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val bulletBody = trimmed.drop(2).trim()
                    if (bulletBody.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier
                                    .padding(top = 6.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF9F9FA9))
                            )
                            Text(
                                text = formatReleaseInlineMarkdown(bulletBody, MonoSilver),
                                fontSize = 11.8.sp,
                                lineHeight = 16.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = formatReleaseInlineMarkdown(trimmed, MonoSilver),
                        fontSize = 11.8.sp,
                        lineHeight = 16.5.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Startup Update Notification Dialog — Minimalist Monochrome Design with GitHub APK Extractor.
 * Offers direct in-app APK download + auto package installer ("Download Now") and browser fallback ("Download via Web").
 */
@Composable
fun ZenkaiUpdateDialog(
    release: ZenkaiRelease,
    onDontRemindToday: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cachedApkFile by remember(release.tag) {
        mutableStateOf(GithubReleaseExtractor.getCachedApkFile(context, release))
    }
    var isDownloading by remember(release.tag) { mutableStateOf(false) }
    var downloadedBytes by remember(release.tag) { mutableLongStateOf(0L) }
    var totalBytes by remember(release.tag) { mutableLongStateOf(release.assetSizeBytes) }
    var errorMessage by remember(release.tag) { mutableStateOf<String?>(null) }
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }
    var needsInstallPerm by remember { mutableStateOf(false) }

    val progressFraction = remember(downloadedBytes, totalBytes) {
        if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    val apkSizeLabel = remember(release.assetSizeBytes, totalBytes) {
        GithubReleaseExtractor.formatBytes(if (totalBytes > 0L) totalBytes else release.assetSizeBytes)
    }

    fun installOrRequestPermission(file: File) {
        if (!GithubReleaseExtractor.canInstallPackages(context)) {
            needsInstallPerm = true
            GithubReleaseExtractor.openUnknownAppsSettings(context)
            Toast.makeText(context, "Allow 'Install unknown apps' for Zenkai, then tap Install APK", Toast.LENGTH_LONG).show()
            return
        }
        needsInstallPerm = false
        val launched = GithubReleaseExtractor.launchApkInstaller(context, file)
        if (!launched) {
            errorMessage = "Could not open package installer. Try Download via Web."
        }
    }

    fun startDirectApkDownload() {
        cachedApkFile?.let { ready ->
            installOrRequestPermission(ready)
            return
        }
        if (isDownloading) return
        errorMessage = null
        needsInstallPerm = false
        isDownloading = true
        downloadedBytes = 0L
        activeDownloadJob = scope.launch {
            val result = GithubReleaseExtractor.downloadApk(
                context = context,
                release = release,
                onProgress = { dl, tot ->
                    downloadedBytes = dl
                    if (tot > 0L) totalBytes = tot
                }
            )
            isDownloading = false
            result.onSuccess { apkFile ->
                cachedApkFile = apkFile
                installOrRequestPermission(apkFile)
            }.onFailure { err ->
                if (err.message?.contains("cancel", ignoreCase = true) != true) {
                    errorMessage = err.message ?: "Direct APK download failed"
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(25.dp))
                .background(MonoObsidian)
                .border(1.dp, MonoBorder, RoundedCornerShape(25.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Subtle monochrome top metallic accent line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    // ── Header Row ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MonoSurface)
                                .border(1.dp, MonoBorder, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (cachedApkFile != null) Icons.Default.CheckCircle else Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (release.isPrerelease) "BETA UPDATE AVAILABLE" else "UPDATE AVAILABLE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                    color = if (release.isPrerelease) Color(0xFFF59E0B) else MonoMuted
                                )
                                if (release.isPrerelease) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0x28F59E0B))
                                            .border(0.7.dp, Color(0x88F59E0B), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "BETA",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                            color = Color(0xFFF59E0B)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = release.name.ifBlank { "Zenkai ${release.tag}" },
                                fontFamily = ZenkaiFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isDownloading) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MonoSurface)
                                    .border(0.7.dp, MonoBorderSubtle, CircleShape)
                                    .clickable { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = MonoMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // ── Version & APK Asset Metadata Strip ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoSurface)
                            .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = MonoMuted
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MonoMuted,
                                modifier = Modifier.size(12.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = release.tag,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MonoObsidian
                                )
                            }
                        }

                        val metaParts = buildList {
                            if (apkSizeLabel.isNotBlank()) add(apkSizeLabel)
                            if (release.date.isNotBlank()) add(release.date)
                        }.joinToString(" · ")
                        if (metaParts.isNotBlank()) {
                            Text(
                                text = metaParts,
                                fontSize = 11.sp,
                                color = MonoMuted,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = if (release.isPrerelease) "BETA RELEASE NOTES" else "WHAT'S NEW",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = if (release.isPrerelease) Color(0xFFF59E0B) else MonoMuted
                    )

                    Spacer(Modifier.height(6.dp))

                    // ── Scrollable Cleanly Formatted Release Notes ──
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp, max = 260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoRecessed)
                            .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 13.dp, vertical = 12.dp)
                    ) {
                        ReleaseNotesMarkdownView(
                            rawNotes = release.body,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        )
                    }

                    // ── Live Direct APK Download Progress Card ──
                    if (isDownloading) {
                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MonoSurface)
                                .border(0.7.dp, MonoBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Extracting ${release.assetName ?: "ZENKAI.apk"}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val dlLabel = buildString {
                                    if (totalBytes > 0L) {
                                        append("${(progressFraction * 100).toInt()}% · ")
                                        append("${GithubReleaseExtractor.formatBytes(downloadedBytes)} / ${GithubReleaseExtractor.formatBytes(totalBytes)}")
                                    } else {
                                        append(GithubReleaseExtractor.formatBytes(downloadedBytes).ifBlank { "Connecting..." })
                                    }
                                }
                                Text(
                                    text = dlLabel,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    color = MonoSilver
                                )
                            }
                            if (totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = Color.White,
                                    trackColor = Color(0x22FFFFFF),
                                    strokeCap = StrokeCap.Round
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = Color.White,
                                    trackColor = Color(0x22FFFFFF),
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MonoSurface)
                                .border(0.8.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = errorMessage!!,
                                fontSize = 11.5.sp,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // ── Primary Action: Download Now (Direct APK) or Cancel ──
                    if (isDownloading) {
                        OutlinedButton(
                            onClick = {
                                activeDownloadJob?.cancel()
                                activeDownloadJob = null
                                isDownloading = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MonoBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("Cancel Download", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = { startDirectApkDownload() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = MonoObsidian
                            )
                        ) {
                            Icon(
                                imageVector = if (cachedApkFile != null) Icons.Default.SystemUpdate else Icons.Default.Download,
                                contentDescription = null,
                                tint = MonoObsidian,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    needsInstallPerm && cachedApkFile != null -> "Install APK Now"
                                    cachedApkFile != null -> "Install Now"
                                    else -> "Download Now"
                                },
                                color = MonoObsidian,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // ── Secondary Actions: Download via Web & Don't remind today ──
                        OutlinedButton(
                            onClick = {
                                GithubReleaseExtractor.openWebDownload(context, release)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MonoBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MonoSurface,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MonoSilver,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Download via Web",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = {
                                com.nyyrox.aniverse.data.StorageManager(context).snoozeUpdateReminderForOneDay()
                                Toast.makeText(context, "Update reminder paused for 24 hours", Toast.LENGTH_SHORT).show()
                                onDontRemindToday?.invoke()
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MonoBorderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MonoMuted)
                        ) {
                            Text(
                                text = "Don't remind today",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * In-App Changelogs Overlay modal — Aligned Minimalist Monochrome Design & GitHub APK Extractor.
 */
@Composable
fun ZenkaiWhatsNewDialog(
    release: ZenkaiRelease,
    onOpenAllChangelogs: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(25.dp))
                .background(MonoObsidian)
                .border(1.dp, MonoBorder, RoundedCornerShape(25.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MonoSurface)
                                .border(1.dp, MonoBorder, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "UPDATED · WHAT'S NEW",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                    color = if (release.isPrerelease) Color(0xFFF59E0B) else MonoMuted
                                )
                                if (release.isPrerelease) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0x28F59E0B))
                                            .border(0.7.dp, Color(0x88F59E0B), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "BETA",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                            color = Color(0xFFF59E0B)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = release.name.ifBlank { "Zenkai ${release.tag}" },
                                fontFamily = ZenkaiFontFamily,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MonoSurface)
                                .border(0.7.dp, MonoBorderSubtle, CircleShape)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = MonoMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoSurface)
                            .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MonoObsidian
                            )
                        }
                        Text(
                            text = if (release.date.isNotBlank()) "Installed · ${release.date}" else "Installed Build #${BuildConfig.VERSION_CODE}",
                            fontSize = 11.sp,
                            color = MonoMuted,
                            maxLines = 1
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = if (release.isPrerelease) "BETA RELEASE NOTES" else "CHANGELOG",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = if (release.isPrerelease) Color(0xFFF59E0B) else MonoMuted
                    )

                    Spacer(Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 300.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MonoRecessed)
                            .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                            .padding(horizontal = 13.dp, vertical = 12.dp)
                    ) {
                        ReleaseNotesMarkdownView(
                            rawNotes = release.body,
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenAllChangelogs()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MonoBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("All Changelogs", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = MonoObsidian
                            )
                        ) {
                            Text("Got It", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MonoObsidian)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ZenkaiChangelogsOverlay(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val storage = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var releases by remember { mutableStateOf<List<ZenkaiRelease>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var betaChannelEnabled by remember { mutableStateOf(storage.isBetaUpdatesEnabled()) }
    var selectedInstallRelease by remember { mutableStateOf<ZenkaiRelease?>(null) }

    LaunchedEffect(Unit) {
        releases = GithubReleaseExtractor.fetchRecentReleases(8)
        isLoading = false
    }

    selectedInstallRelease?.let { targetRel ->
        ZenkaiUpdateDialog(
            release = targetRel,
            onDismiss = { selectedInstallRelease = null }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true, usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxSize(0.84f)
                .clip(RoundedCornerShape(20.dp))
                .background(MonoObsidian)
                .border(1.dp, MonoBorder, RoundedCornerShape(20.dp))
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "ZENKAI CHANGELOGS",
                            fontFamily = ZenkaiFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                        Text(
                            "Stable & Beta release notes · Direct APK builds",
                            fontSize = 11.sp,
                            color = MonoMuted
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (betaChannelEnabled) Color(0x28F59E0B) else MonoSurface)
                                .border(
                                    width = 0.8.dp,
                                    color = if (betaChannelEnabled) Color(0x99F59E0B) else MonoBorderSubtle,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    val next = !betaChannelEnabled
                                    betaChannelEnabled = next
                                    storage.setBetaUpdatesEnabled(next)
                                    Toast.makeText(
                                        context,
                                        if (next) "Beta updates & release notes enabled" else "Switched to Stable updates",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (betaChannelEnabled) "Beta: ON" else "Beta: OFF",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (betaChannelEnabled) Color(0xFFF59E0B) else MonoMuted
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MonoSurface)
                                .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(14.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(MonoBorderSubtle))
                Spacer(Modifier.height(10.dp))

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Loading releases...", color = MonoMuted, fontSize = 13.sp)
                    }
                } else if (releases.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                        Text("No release history available offline.", color = MonoMuted, fontSize = 13.sp)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        releases.forEach { rel ->
                            val isCurrentTag = rel.tag.removePrefix("v").equals(BuildConfig.VERSION_NAME, ignoreCase = true)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MonoSurface)
                                    .border(
                                        width = if (rel.isPrerelease) 1.dp else 0.7.dp,
                                        color = if (rel.isPrerelease) Color(0x55F59E0B) else MonoBorderSubtle,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (rel.isPrerelease) Color(0xFFF59E0B) else Color.White)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                rel.tag,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MonoObsidian
                                            )
                                        }
                                        if (rel.isPrerelease) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(Color(0x22F59E0B))
                                                    .border(0.6.dp, Color(0x77F59E0B), RoundedCornerShape(5.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    "BETA",
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFFF59E0B)
                                                )
                                            }
                                        }
                                        if (isCurrentTag) {
                                            Text(
                                                "Installed",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF34D399)
                                            )
                                        }
                                        Text(
                                            rel.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (rel.date.isNotBlank()) {
                                        Text(rel.date, fontSize = 10.5.sp, color = MonoMuted)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                ReleaseNotesMarkdownView(rawNotes = rel.body)
                                if (!rel.downloadUrl.isNullOrBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0x18FFFFFF))
                                                .border(0.7.dp, MonoBorderSubtle, RoundedCornerShape(8.dp))
                                                .clickable { selectedInstallRelease = rel }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Download,
                                                    contentDescription = null,
                                                    tint = if (rel.isPrerelease) Color(0xFFF59E0B) else Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (rel.isPrerelease) "Download Beta APK" else "Download APK",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(MonoBorderSubtle))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "GitHub Releases",
                        fontFamily = ZenkaiFontFamily,
                        fontSize = 11.5.sp,
                        color = MonoMuted,
                        modifier = Modifier.clickable {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Nyyrox/Zenkai/releases"))
                            context.startActivity(intent)
                        }
                    )
                    Text(
                        "Download Latest APK",
                        fontFamily = ZenkaiFontFamily,
                        fontSize = 11.5.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val latest = releases.firstOrNull()
                            if (latest != null) {
                                GithubReleaseExtractor.openWebDownload(context, latest)
                            } else {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Nyyrox/Zenkai/releases/latest/download/ZENKAI.apk"))
                                context.startActivity(intent)
                            }
                        }
                    )
                }
            }
        }
    }
}
